package com.maxi.paths.alchemy;

import com.maxi.Config;
import com.maxi.boss.BossBase;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The Alchemist's core. Resource: reagents (MagicData.reagents). Every creature carries at most one element mark (acid, flame,
 * frost, volatile) put there by a vial, the elixir, the rain or the homunculus; a second, different element sets off a reaction
 * at the creature: acid+flame burning slime, acid+frost brittle, flame+frost steam burst, volatile+anything detonation.
 * Also here: the transmutation (a mob becomes a sheep for a while, players and bosses turn to stone), the elixir, the
 * Philosopher's Stone (mastery) and the hooks ServerEvents calls (onMelee, damageTaken, onHurt, onKill, ownSplash).
 * Everything is server-side; clients only see the AlchemyFxEntity / VialEntity models and ordinary particles.
 */
public final class Alchemy {
	private Alchemy() {}

	public static final int ACID = 0, FLAME = 1, FROST = 2, VOLATILE = 3;
	public static final int[] COLOR = {0x8CE03A, 0xFF7A2A, 0x8FE8FF, 0xB060FF};
	/** Tag on the sheep (or chicken) a transmuted mob is turned into. */
	public static final String SHEEP_TAG = "maxi_alchemy_sheep";

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }
	static int el(int e) { return Math.floorMod(e, 4); }

	static ParticleOptions liquid(int element) { return ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xFF000000 | COLOR[el(element)]); }

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) { l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch); }

	static Vec3 mid(Entity e) { return e.position().add(0, e.getBbHeight() * 0.5, 0); }

	/** The ground under a point (the top solid block near it), or the point itself. */
	static Vec3 ground(ServerLevel l, Vec3 at) {
		BlockPos g = Targeting.ground(l, at.x, at.y + 1, at.z);
		return g == null ? at : new Vec3(at.x, g.getY() + 1.0, at.z);
	}

	static boolean valid(ServerPlayer owner, LivingEntity e) {
		return e != null && e != owner && e.isAlive() && SpellDamage.canHit(owner, e) && !SpellDamage.ally(owner, e);
	}

	static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
		List<LivingEntity> out = new ArrayList<>(Targeting.around(p, c, r));
		out.removeIf(e -> e == p || SpellDamage.ally(p, e));
		return out;
	}

	// ---------------------------------------------------------------- resource

	/** Every second: reagents seep back. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.ALCHEMY)) return;
		float rate = v(d.unlocked.contains("alchemy_p_regen") ? "alchemy_reagents_regen_upgraded" : "alchemy_reagents_regen");
		d.reagents = Math.min(d.maxReagents(), d.reagents + rate * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	/** Reagents per second window: [window start, gained in it]. */
	private static final Map<UUID, double[]> GAIN = new HashMap<>();
	private static final Map<UUID, Long> LAST_MSG = new HashMap<>();

	/** Reagents from a reaction, capped per second (alchemy_gain_cast_cap) so nothing can be farmed. */
	static void gain(ServerPlayer p, float amount) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.ALCHEMY) || amount <= 0) return;
		long now = p.serverLevel().getGameTime();
		double[] w = GAIN.computeIfAbsent(p.getUUID(), k -> new double[]{now, 0});
		if (now - w[0] >= 20) { w[0] = now; w[1] = 0; }
		float add = Math.min(amount, Math.max(0f, v("alchemy_gain_cast_cap") - (float) w[1]));
		if (add <= 0) return;
		w[1] += add;
		d.reagents = Math.min(d.maxReagents(), d.reagents + add);
		d.dirty = true;
	}

	private static void tellReaction(ServerPlayer p, String kind) {
		long now = p.serverLevel().getGameTime();
		Long last = LAST_MSG.get(p.getUUID());
		if (last != null && now - last < 10) return;
		LAST_MSG.put(p.getUUID(), now);
		MagicServer.tell(p, "msg.maxi.alchemy.reaction." + kind);
	}

	// ---------------------------------------------------------------- damage

	private static int hurting;
	private static Entity hurtOwner;

	/** All alchemy damage: base x the owner's power x the stone while it runs x the victim's brittleness. */
	public static boolean hurt(ServerPlayer owner, LivingEntity target, Entity direct, float base) {
		float amount = base * MagicState.get(owner).power(PathType.ALCHEMY) * (stone(owner) ? v("alchemy_stone_multiplier") : 1f) * damageFactor(target);
		Entity prev = hurtOwner;
		hurting++;
		hurtOwner = owner;
		try {
			return SpellDamage.hurt(target, direct, owner, PathType.ALCHEMY, amount);
		} finally {
			hurting--;
			hurtOwner = hurting == 0 ? null : prev;
		}
	}

	/**
	 * Cancels (true) damage that comes from the victim's own vial or reaction: the direct entity is a vial thrown by e, or an
	 * alchemy hit by e is being dealt right now. Called from ServerEvents.allowDamage for every hit, so it stays cheap.
	 */
	public static boolean ownSplash(LivingEntity e, DamageSource src) {
		Entity direct = src.getDirectEntity();
		if (direct instanceof VialEntity v) return v.getOwner() == e;
		return hurting > 0 && hurtOwner == e && src.getEntity() == e;
	}

	// ---------------------------------------------------------------- marks and reactions

	private static final class Mark {
		final ServerLevel level;
		int element;
		UUID owner;
		long expires;
		Mark(ServerLevel level, int element, UUID owner, long expires) { this.level = level; this.element = element; this.owner = owner; this.expires = expires; }
	}

	private static final Map<Integer, Mark> MARKS = new HashMap<>();

	/** The element on e now, or -1. */
	public static int markOf(Entity e) {
		Mark m = MARKS.get(e.getId());
		return m == null || m.expires <= m.level.getGameTime() || m.level != e.level() ? -1 : m.element;
	}

	/** Puts an element on e from owner: first mark, refresh of the same one, or a reaction with a different one. */
	public static void apply(ServerPlayer owner, LivingEntity e, int element) {
		if (owner == null || !valid(owner, e) || !(e.level() instanceof ServerLevel l)) return;
		element = el(element);
		long now = l.getGameTime();
		Mark m = MARKS.get(e.getId());
		if (m != null && (m.level != l || m.expires <= now)) { MARKS.remove(e.getId()); m = null; }
		if (m != null && m.element != element) {
			MARKS.remove(e.getId());
			react(owner, e, m.element, element);
			return;
		}
		long until = now + ti("alchemy_mark_ticks");
		if (m == null) MARKS.put(e.getId(), new Mark(l, element, owner.getUUID(), until));
		else { m.expires = until; m.owner = owner.getUUID(); }
		smallEffect(owner, e, l, element);
	}

	/** What an element does by itself to a creature that already bears it (or has just been marked). */
	private static void smallEffect(ServerPlayer owner, LivingEntity e, ServerLevel l, int element) {
		Vec3 c = mid(e);
		switch (element) {
			case ACID -> {
				hurt(owner, e, null, v("alchemy_acid_tick"));
				Fx.send(l, ParticleTypes.COMPOSTER, c, 3, 0.3, 0.02);
			}
			case FLAME -> {
				if (!e.fireImmune()) e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), ti("alchemy_flame_fire_ticks")));
				Fx.send(l, ParticleTypes.FLAME, c, 3, 0.25, 0.02);
			}
			case FROST -> {
				int amp = Math.max(0, Math.round(v("alchemy_frost_slow") / 0.15f) - 1);
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, amp, false, true, true));
				Fx.send(l, ParticleTypes.SNOWFLAKE, c, 4, 0.3, 0.02);
			}
			default -> Fx.send(l, ParticleTypes.WITCH, c, 4, 0.3, 0.02);
		}
	}

	/** Reaction multiplier of this owner: the potent passive and the Philosopher's Stone. */
	static float reactionMult(ServerPlayer owner) {
		float k = MagicState.get(owner).unlocked.contains("alchemy_p_potent") ? v("alchemy_reaction_multiplier_potent") : 1f;
		return stone(owner) ? k * 2f : k;
	}

	/** The element that reacts with another (the Catalyst's partner for a mark). */
	static int partner(int element) {
		return switch (element) { case ACID -> FLAME; case FLAME -> FROST; case FROST -> ACID; default -> FLAME; };
	}

	/** Sets off the reaction between two different elements at e. */
	static void react(ServerPlayer owner, LivingEntity e, int a, int b) {
		if (!(e.level() instanceof ServerLevel l)) return;
		float mult = reactionMult(owner);
		int lo = Math.min(a, b), hi = Math.max(a, b);
		String kind;
		if (hi == VOLATILE) { detonation(owner, e, l, mult); kind = "detonation"; }
		else if (lo == ACID && hi == FLAME) { slime(owner, e, l, mult); kind = "slime"; }
		else if (lo == ACID && hi == FROST) { brittle(owner, e, l, mult); kind = "brittle"; }
		else { steam(owner, e, l, mult); kind = "steam"; }
		gain(owner, v("alchemy_gain_reaction"));
		tellReaction(owner, kind);
	}

	/** Victims already hit by a reaction burst this tick (one burst hurts a creature once per tick). */
	private static final Map<Integer, Long> LAST_BURST = new HashMap<>();

	private static boolean burstHit(ServerPlayer owner, LivingEntity t, float dmg) {
		long now = t.level().getGameTime();
		Long last = LAST_BURST.put(t.getId(), now);
		if (last != null && last == now) return false;
		return hurt(owner, t, null, dmg);
	}

	private static void detonation(ServerPlayer owner, LivingEntity e, ServerLevel l, float mult) {
		Vec3 c = mid(e);
		float r = v("alchemy_detonation_radius");
		for (LivingEntity t : foes(owner, c, r)) {
			if (burstHit(owner, t, v("alchemy_detonation") * mult)) SpellDamage.knock(t, c, 0.9, 0.35);
		}
		Fx.send(l, ParticleTypes.EXPLOSION, c, 2, 0.4, 0);
		Fx.burst(l, c, COLOR[VOLATILE], 16, 0.4, 0.3f);
		Fx.ring(l, c.subtract(0, e.getBbHeight() * 0.3, 0), r * 0.5, COLOR[VOLATILE], 18, 0.25f, 0.12);
		sound(l, c, SoundEvents.GENERIC_EXPLODE.value(), 0.45f, 1.3f);
		sound(l, c, SoundEvents.BREWING_STAND_BREW, 1.2f, 0.6f);
	}

	private static void steam(ServerPlayer owner, LivingEntity e, ServerLevel l, float mult) {
		Vec3 c = mid(e);
		float r = v("alchemy_steam_radius");
		for (LivingEntity t : foes(owner, c, r)) {
			burstHit(owner, t, v("alchemy_steam") * mult);
			if (t.isAlive()) t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ti("alchemy_steam_blind_ticks"), 0, false, false, true));
		}
		Fx.send(l, ParticleTypes.CLOUD, c, 16, r * 0.3, 0.07);
		Fx.send(l, ParticleTypes.POOF, c, 5, r * 0.25, 0.04);
		sound(l, c, SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.8f);
		sound(l, c, SoundEvents.BREWING_STAND_BREW, 0.7f, 1.4f);
	}

	// ---- brittle

	private static final class Brittle {
		final ServerLevel level;
		long until;
		float factor;
		Brittle(ServerLevel level, long until, float factor) { this.level = level; this.until = until; this.factor = factor; }
	}

	private static final Map<Integer, Brittle> BRITTLE = new HashMap<>();

	/** How much more damage e takes now (brittle: acid and frost). Melee and the rest may use it too. */
	public static float damageFactor(LivingEntity e) {
		if (BRITTLE.isEmpty()) return 1f;
		Brittle b = BRITTLE.get(e.getId());
		return b != null && b.level == e.level() && b.until > b.level.getGameTime() ? b.factor : 1f;
	}

	private static void brittle(ServerPlayer owner, LivingEntity e, ServerLevel l, float mult) {
		float factor = 1f + (v("alchemy_brittle_multiplier") - 1f) * mult;
		BRITTLE.put(e.getId(), new Brittle(l, l.getGameTime() + ti("alchemy_brittle_ticks"), factor));
		Vec3 c = mid(e);
		Fx.send(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), c, 14, 0.35, 0.1);
		Fx.send(l, ParticleTypes.SNOWFLAKE, c, 6, 0.3, 0.03);
		Fx.send(l, Fx.opt(ModParticles.GLOW, COLOR[FROST], 0.3f, 14, 0f), c, 5, 0.3, 0.03);
		sound(l, c, SoundEvents.GLASS_BREAK, 0.8f, 1.2f);
		sound(l, c, SoundEvents.AMETHYST_BLOCK_BREAK, 1f, 0.7f);
	}

	// ---- burning slime

	private static final class Puddle {
		ServerLevel level;
		Vec3 at;
		float radius, mult;
		long start, until;
		UUID owner;
		AlchemyFxEntity fx;
	}

	private static final List<Puddle> PUDDLES = new ArrayList<>();

	private static void slime(ServerPlayer owner, LivingEntity e, ServerLevel l, float mult) {
		Puddle p = new Puddle();
		p.level = l;
		p.at = ground(l, e.position());
		p.radius = v("alchemy_slime_radius");
		p.mult = mult;
		p.start = l.getGameTime();
		p.until = p.start + ti("alchemy_slime_ticks");
		p.owner = owner.getUUID();
		p.fx = AlchemyFxEntity.spawn(l, AlchemyFxEntity.PUDDLE, p.at, ti("alchemy_slime_ticks") + 10, p.radius, -1);
		p.fx.setElement(FLAME);
		PUDDLES.add(p);
		Fx.send(l, ParticleTypes.FLAME, p.at.add(0, 0.2, 0), 8, p.radius * 0.35, 0.03);
		Fx.send(l, ParticleTypes.COMPOSTER, p.at.add(0, 0.3, 0), 8, p.radius * 0.35, 0.04);
		sound(l, p.at, SoundEvents.SLIME_SQUISH, 1f, 0.6f);
		sound(l, p.at, SoundEvents.LAVA_POP, 1f, 0.8f);
	}

	private static void tickPuddles(MinecraftServer server) {
		for (Iterator<Puddle> it = PUDDLES.iterator(); it.hasNext(); ) {
			Puddle p = it.next();
			long now = p.level.getGameTime();
			ServerPlayer owner = server.getPlayerList().getPlayer(p.owner);
			if (owner == null || !owner.isAlive() || now >= p.until || p.fx == null || !p.fx.isAlive()) {
				if (p.fx != null && p.fx.isAlive()) p.fx.fadeOut();
				it.remove();
				continue;
			}
			long age = now - p.start;
			if (age % 20 == 0) {
				for (LivingEntity t : foes(owner, p.at, p.radius)) {
					hurt(owner, t, null, v("alchemy_slime_tick") * p.mult);
					if (t.isAlive() && !t.fireImmune()) t.setRemainingFireTicks(Math.max(t.getRemainingFireTicks(), 40));
				}
				sound(p.level, p.at, SoundEvents.LAVA_POP, 0.4f, 1f + p.level.random.nextFloat() * 0.3f);
			}
			if (age % 6 == 0) {
				double a = p.level.random.nextDouble() * Math.PI * 2, r = Math.sqrt(p.level.random.nextDouble()) * p.radius;
				Vec3 at = p.at.add(Math.cos(a) * r, 0.15, Math.sin(a) * r);
				Fx.send(p.level, p.level.random.nextBoolean() ? ParticleTypes.FLAME : ParticleTypes.COMPOSTER, at, 1, 0.05, 0.01);
			}
		}
	}

	// ---------------------------------------------------------------- vial impacts

	/** A vial lands (VialEntity.onHit): the splash, or the Catalyst's blast for the big flask. */
	static void impact(VialEntity v, Vec3 at, LivingEntity direct) {
		if (!(v.level() instanceof ServerLevel l)) return;
		ServerPlayer owner = v.getOwner() instanceof ServerPlayer sp && sp.isAlive() ? sp : null;
		if (v.big()) catalystImpact(l, owner, v, at);
		else splash(l, owner, v, at, direct);
	}

	private static void splash(ServerLevel l, ServerPlayer owner, VialEntity v, Vec3 at, LivingEntity direct) {
		int element = el(v.element());
		float r = owner != null && MagicState.get(owner).unlocked.contains("alchemy_p_splash") ? v("alchemy_vial_splash_upgraded") : v("alchemy_vial_splash");
		if (owner != null) {
			LinkedHashSet<LivingEntity> hit = new LinkedHashSet<>(foes(owner, at, r));
			if (direct != null && valid(owner, direct)) hit.add(direct);
			for (LivingEntity t : hit) {
				apply(owner, t, element);
				if (t.isAlive()) hurt(owner, t, v, v("alchemy_vial"));
			}
		}
		Fx.send(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), at, 12, r * 0.25, 0.15);
		Fx.send(l, liquid(element), at, 12, r * 0.3, 0.05);
		Fx.send(l, Fx.opt(ModParticles.GLOW, COLOR[element], 0.3f, 14, 0.01f), at, 5, r * 0.3, 0.04);
		switch (element) {
			case ACID -> Fx.send(l, ParticleTypes.COMPOSTER, at, 5, r * 0.3, 0.03);
			case FLAME -> Fx.send(l, ParticleTypes.FLAME, at, 5, r * 0.3, 0.04);
			case FROST -> Fx.send(l, ParticleTypes.SNOWFLAKE, at, 6, r * 0.3, 0.04);
			default -> Fx.send(l, ParticleTypes.WITCH, at, 6, r * 0.3, 0.04);
		}
		sound(l, at, SoundEvents.SPLASH_POTION_BREAK, 1f, 0.9f + l.random.nextFloat() * 0.2f);
	}

	/** The Catalyst: every marked creature in reach reacts with the element that pairs with its mark; the others take the blast. */
	private static void catalystImpact(ServerLevel l, ServerPlayer owner, VialEntity v, Vec3 at) {
		float r = v("alchemy_catalyst_radius");
		AlchemyFxEntity.spawn(l, AlchemyFxEntity.CIRCLE, ground(l, at), 20, r, -1);
		if (owner != null) {
			List<LivingEntity> hit = foes(owner, at, r);
			for (LivingEntity t : hit) {
				if (!t.isAlive()) continue;
				int mark = markOf(t);
				if (mark < 0) { hurt(owner, t, v, v("alchemy_catalyst")); continue; }
				MARKS.remove(t.getId());
				react(owner, t, mark, partner(mark));
			}
		}
		Fx.ring(l, at, r * 0.5, PathType.ALCHEMY.color, 24, 0.3f, 0.14);
		Fx.send(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), at, 18, r * 0.2, 0.2);
		Fx.send(l, liquid(el(v.element())), at, 14, r * 0.25, 0.06);
		Fx.flash(l, at, PathType.ALCHEMY.color, 3f);
		sound(l, at, SoundEvents.SPLASH_POTION_BREAK, 1.3f, 0.6f);
		sound(l, at, SoundEvents.BREWING_STAND_BREW, 1.2f, 0.5f);
		sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 0.3f, 1.5f);
	}

	// ---------------------------------------------------------------- elixir

	private static final class Elixir {
		final ServerLevel level;
		final int element;
		final long until;
		Elixir(ServerLevel level, int element, long until) { this.level = level; this.element = element; this.until = until; }
	}

	private static final Map<UUID, Elixir> ELIXIRS = new HashMap<>();

	public static void startElixir(ServerPlayer p, int element, int ticks) {
		ELIXIRS.put(p.getUUID(), new Elixir(p.serverLevel(), el(element), p.serverLevel().getGameTime() + ticks));
	}

	public static int elixirOf(Entity p) {
		if (ELIXIRS.isEmpty()) return -1;
		Elixir x = ELIXIRS.get(p.getUUID());
		return x == null || x.until <= x.level.getGameTime() ? -1 : x.element;
	}

	/** The acid (and volatile) elixir: a melee hit marks the target. Called from ServerEvents after a melee hit. */
	public static void onMelee(ServerPlayer attacker, LivingEntity target) {
		if (hurting > 0 || ELIXIRS.isEmpty()) return;
		int x = elixirOf(attacker);
		if (x == ACID || x == VOLATILE) apply(attacker, target, x);
	}

	/** The frost elixir: you take less damage. */
	public static float damageTaken(LivingEntity victim) {
		if (ELIXIRS.isEmpty() || !(victim instanceof ServerPlayer)) return 1f;
		return elixirOf(victim) == FROST ? 1f - v("alchemy_elixir_frost_reduction") : 1f;
	}

	/** The frost elixir: whoever hurts you gets the frost mark. Called after a creature took damage. */
	public static void onHurt(LivingEntity victim, DamageSource src) {
		if (hurting > 0 || ELIXIRS.isEmpty() || !(victim instanceof ServerPlayer p) || elixirOf(p) != FROST) return;
		if (src.getEntity() instanceof LivingEntity a && a != p) apply(p, a, FROST);
	}

	private static void tickElixirs(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, Elixir>> it = ELIXIRS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, Elixir> en = it.next();
			Elixir x = en.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			long now = x.level.getGameTime();
			if (p == null || !p.isAlive() || p.level() != x.level || now >= x.until) { it.remove(); continue; }
			// a swirl in the element's colour round the drinker
			if (now % 3 == 0) {
				double a = now * 0.35, h = (now % 24) / 24.0 * p.getBbHeight();
				Vec3 at = p.position().add(Math.cos(a) * 0.7, h, Math.sin(a) * 0.7);
				Fx.send(x.level, liquid(x.element), at, 1, 0.02, 0);
				if (now % 9 == 0) Fx.send(x.level, Fx.opt(ModParticles.GLOW, COLOR[x.element], 0.2f, 14, -0.005f), p.position().add(Math.cos(a + 3) * 0.6, h, Math.sin(a + 3) * 0.6), 1, 0, 0);
			}
			if (x.element == FLAME && now % 20 == 0) {
				p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, false, false, true));
				int fire = ti("alchemy_flame_fire_ticks");
				for (LivingEntity t : foes(p, p.position(), v("alchemy_elixir_flame_radius"))) {
					if (!t.fireImmune()) t.setRemainingFireTicks(Math.max(t.getRemainingFireTicks(), fire));
					Fx.send(x.level, ParticleTypes.FLAME, mid(t), 3, 0.25, 0.02);
				}
				sound(x.level, p.position(), SoundEvents.FIRE_AMBIENT, 0.4f, 1.2f);
			}
		}
	}

	// ---------------------------------------------------------------- Philosopher's Stone (mastery)

	private static final class Stone {
		final ServerLevel level;
		final long until;
		final AlchemyFxEntity stone, circle;
		Stone(ServerLevel level, long until, AlchemyFxEntity stone, AlchemyFxEntity circle) { this.level = level; this.until = until; this.stone = stone; this.circle = circle; }
	}

	private static final Map<UUID, Stone> STONES = new HashMap<>();

	/** Whether this player's Philosopher's Stone is running. */
	public static boolean stone(Entity p) { return !STONES.isEmpty() && STONES.containsKey(p.getUUID()); }

	static void startStone(ServerPlayer p, int ticks, AlchemyFxEntity stone, AlchemyFxEntity circle) {
		endStone(p.getUUID(), false);
		STONES.put(p.getUUID(), new Stone(p.serverLevel(), p.serverLevel().getGameTime() + ticks, stone, circle));
	}

	private static void endStone(UUID id, boolean tell) {
		Stone s = STONES.remove(id);
		if (s == null) return;
		if (s.stone != null && s.stone.isAlive()) s.stone.collapse(10);
		if (s.circle != null && s.circle.isAlive()) s.circle.fadeOut();
		if (tell && s.level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer p) {
			MagicServer.tell(p, "msg.maxi.alchemy.stone_end");
			sound(s.level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.5f);
		}
	}

	private static void tickStones(MinecraftServer server) {
		for (UUID id : new ArrayList<>(STONES.keySet())) {
			Stone s = STONES.get(id);
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			if (p == null || !p.isAlive() || p.level() != s.level) { endStone(id, false); continue; }
			long now = s.level.getGameTime();
			if (now >= s.until) { endStone(id, true); continue; }
			if (now % 10 == 0) {
				double a = now * 0.2;
				Fx.send(s.level, Fx.opt(ModParticles.GLOW, 0xFFD060, 0.22f, 16, -0.004f), p.position().add(Math.cos(a) * 0.9, 0.2 + (now % 40) / 40.0 * 1.8, Math.sin(a) * 0.9), 1, 0, 0);
			}
		}
	}

	/** A foe killed by alchemy while the stone runs drops a few gold nuggets. Called after a death with the credited killer. */
	public static void onKill(LivingEntity dead, ServerPlayer killer) {
		if (killer == null || !stone(killer) || dead instanceof Player || dead.getTags().contains(SHEEP_TAG) || !(dead.level() instanceof ServerLevel l)) return;
		SpellDamage.Credit c = SpellDamage.credit(dead);
		if (c == null || c.path() != PathType.ALCHEMY || !c.player().equals(killer.getUUID())) return;
		Vec3 at = mid(dead);
		ItemEntity ie = new ItemEntity(l, at.x, at.y, at.z, new ItemStack(Items.GOLD_NUGGET, 1 + l.random.nextInt(3)));
		l.addFreshEntity(ie);
		Fx.send(l, Fx.opt(ModParticles.GLOW, 0xFFD060, 0.3f, 16, -0.005f), at, 5, 0.3, 0.04);
		sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8f, 1.5f);
	}

	// ---------------------------------------------------------------- transmutation

	/** A mob turned into a sheep: what is needed to bring it back. */
	private static final class Trans {
		ServerLevel level;
		UUID sheep, owner;
		CompoundTag tag;
		long until;
		Vec3 pos;
		float yaw;
		float threshold;
	}

	private static final List<Trans> TRANS = new ArrayList<>();

	/** A turned-to-stone creature. */
	private static final class Stoned {
		ServerLevel level;
		long until;
		boolean wasNoAi;
		AlchemyFxEntity fx;
	}

	private static final Map<Integer, Stoned> STONED = new HashMap<>();

	public static boolean transmuted(Entity e) { return e.getTags().contains(SHEEP_TAG) || STONED.containsKey(e.getId()); }

	static boolean bossLike(LivingEntity e) {
		EntityType<?> t = e.getType();
		return e instanceof Player || e instanceof BossBase || t == EntityType.WITHER || t == EntityType.ENDER_DRAGON || t == EntityType.WARDEN || e.getMaxHealth() > 150f;
	}

	/** Transmutes e: a mob becomes a sheep for alchemy_transmute_ticks, a player or boss turns to stone. False if it could not be. */
	static boolean transmute(ServerPlayer owner, LivingEntity e) {
		if (!valid(owner, e) || transmuted(e) || !(e.level() instanceof ServerLevel l)) return false;
		Vec3 g = ground(l, e.position());
		AlchemyFxEntity.spawn(l, AlchemyFxEntity.CIRCLE, g, 30, 1.5f, -1);
		sound(l, e.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 1f, 0.6f);
		sound(l, e.position(), SoundEvents.STONE_PLACE, 1f, 0.8f);
		if (e instanceof Mob m && !bossLike(e)) return polymorph(owner, m, l);
		petrify(e, l);
		return true;
	}

	private static boolean polymorph(ServerPlayer owner, Mob m, ServerLevel l) {
		m.ejectPassengers();
		m.stopRiding();
		boolean small = m.getBbWidth() < 0.9f && m.getBbHeight() < 0.9f;
		EntityType<? extends Mob> type = small ? EntityType.CHICKEN : EntityType.SHEEP;
		Mob s = type.create(l);
		if (s == null) return false;
		CompoundTag tag = new CompoundTag();
		m.saveWithoutId(tag);
		tag.putString("id", EntityType.getKey(m.getType()).toString());
		Vec3 pos = m.position();
		float yaw = m.getYRot();
		s.moveTo(pos.x, pos.y, pos.z, yaw, 0);
		s.yHeadRot = yaw;
		s.yBodyRot = yaw;
		s.setPersistenceRequired();
		s.addTag(SHEEP_TAG);
		// a pool of health so it never dies (nothing to drop): what it loses is the "kill" that sends the mob back
		s.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
		s.setHealth(1000);
		CompoundTag st = new CompoundTag();
		s.saveWithoutId(st);
		st.putString("DeathLootTable", "minecraft:empty");
		s.load(st);
		m.discard();
		l.addFreshEntity(s);
		Trans t = new Trans();
		t.level = l;
		t.sheep = s.getUUID();
		t.owner = owner.getUUID();
		t.tag = tag;
		t.until = l.getGameTime() + ti("alchemy_transmute_ticks");
		t.pos = pos;
		t.yaw = yaw;
		t.threshold = small ? 4f : 8f;
		TRANS.add(t);
		Fx.send(l, ParticleTypes.POOF, pos.add(0, 0.6, 0), 8, 0.35, 0.05);
		Fx.send(l, ParticleTypes.WITCH, pos.add(0, 0.6, 0), 8, 0.4, 0.05);
		return true;
	}

	/** Brings the mob back at the sheep's spot (health as it was). Returns it, or null. */
	private static Entity restore(Trans t, boolean hurtIt, MinecraftServer server) {
		Entity sheep = t.level.getEntity(t.sheep);
		if (sheep != null) { t.pos = sheep.position(); t.yaw = sheep.getYRot(); sheep.discard(); }
		Entity back = EntityType.create(t.tag, t.level).orElse(null);
		if (back == null) return null;
		back.moveTo(t.pos.x, t.pos.y, t.pos.z, t.yaw, back.getXRot());
		back.setDeltaMovement(Vec3.ZERO);
		if (!t.level.addFreshEntity(back)) {
			// a stale entity still holds its id: come back as a copy
			t.tag.remove("UUID");
			back = EntityType.create(t.tag, t.level).orElse(null);
			if (back == null) return null;
			back.moveTo(t.pos.x, t.pos.y, t.pos.z, t.yaw, back.getXRot());
			t.level.addFreshEntity(back);
		}
		Vec3 c = t.pos.add(0, 0.6, 0);
		Fx.send(t.level, ParticleTypes.POOF, c, 8, 0.35, 0.05);
		Fx.send(t.level, ParticleTypes.WITCH, c, 8, 0.4, 0.05);
		sound(t.level, c, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f, 1.3f);
		if (hurtIt && back instanceof LivingEntity le && server != null && server.getPlayerList().getPlayer(t.owner) instanceof ServerPlayer o && o.isAlive()) {
			hurt(o, le, null, v("alchemy_transmute_return_damage"));
		}
		return back;
	}

	private static void tickTransmutations(MinecraftServer server) {
		for (Trans t : new ArrayList<>(TRANS)) {
			Entity s = t.level.getEntity(t.sheep);
			long now = t.level.getGameTime();
			if (s != null && s.isAlive()) {
				t.pos = s.position();
				t.yaw = s.getYRot();
				boolean killed = s instanceof LivingEntity le && 1000f - le.getHealth() >= t.threshold;
				if (killed) { TRANS.remove(t); restore(t, true, server); }
				else if (now >= t.until) { TRANS.remove(t); restore(t, false, server); }
			} else if (s != null) {
				// died anyway (void, /kill): back with the return damage
				TRANS.remove(t);
				restore(t, true, server);
			} else if (t.level.hasChunkAt(BlockPos.containing(t.pos))) {
				// gone from a loaded chunk
				TRANS.remove(t);
				restore(t, false, server);
			}
			// else: its chunk is unloaded, wait for it to come back
		}
	}

	// ---- petrify (players and bosses)

	private static void petrify(LivingEntity e, ServerLevel l) {
		int ticks = ti("alchemy_transmute_ticks");
		if (e instanceof Player) ticks = Math.min(ticks, 60);
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 255, false, false, true));
		e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 3, false, false, true));
		e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, ticks, 3, false, false, true));
		Stoned s = new Stoned();
		s.level = l;
		s.until = l.getGameTime() + ticks;
		if (e instanceof Mob m) { s.wasNoAi = m.isNoAi(); m.setNoAi(true); }
		s.fx = AlchemyFxEntity.spawn(l, AlchemyFxEntity.STATUE, e.position(), ticks + 10, e.getBbHeight(), e.getId());
		STONED.put(e.getId(), s);
		Vec3 c = mid(e);
		Fx.send(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), c, 14, e.getBbWidth() * 0.4, 0.1);
	}

	private static void endPetrify(int id, Stoned s, Entity e) {
		STONED.remove(id);
		if (e instanceof Mob m) m.setNoAi(s.wasNoAi);
		if (s.fx != null && s.fx.isAlive()) s.fx.collapse(8);
		if (e != null) {
			Fx.send(s.level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), mid(e), 12, e.getBbWidth() * 0.4, 0.15);
			sound(s.level, e.position(), SoundEvents.STONE_BREAK, 1f, 0.8f);
		}
	}

	private static void tickPetrified() {
		for (Map.Entry<Integer, Stoned> en : new ArrayList<>(STONED.entrySet())) {
			Stoned s = en.getValue();
			Entity e = s.level.getEntity(en.getKey());
			if (!(e instanceof LivingEntity le) || !le.isAlive() || s.level.getGameTime() >= s.until) { endPetrify(en.getKey(), s, e); continue; }
			Vec3 v = le.getDeltaMovement();
			le.setDeltaMovement(0, Math.min(0, v.y), 0);
			if (le instanceof ServerPlayer) le.hurtMarked = true;
		}
	}

	// ---------------------------------------------------------------- every tick and clean-up

	public static void tick(MinecraftServer server) {
		int tc = server.getTickCount();
		if (!MARKS.isEmpty()) {
			for (Iterator<Map.Entry<Integer, Mark>> it = MARKS.entrySet().iterator(); it.hasNext(); ) {
				Map.Entry<Integer, Mark> en = it.next();
				Mark m = en.getValue();
				long now = m.level.getGameTime();
				if (!(m.level.getEntity(en.getKey()) instanceof LivingEntity le) || !le.isAlive() || m.expires <= now) { it.remove(); continue; }
				if ((now + en.getKey()) % 10 == 0 && m.level.random.nextInt(3) == 0) {
					RandomSourceHelper.sparkle(m.level, le, COLOR[m.element]);
				}
			}
		}
		if (!BRITTLE.isEmpty()) {
			for (Iterator<Map.Entry<Integer, Brittle>> it = BRITTLE.entrySet().iterator(); it.hasNext(); ) {
				Map.Entry<Integer, Brittle> en = it.next();
				Brittle b = en.getValue();
				long now = b.level.getGameTime();
				if (!(b.level.getEntity(en.getKey()) instanceof LivingEntity le) || !le.isAlive() || b.until <= now) { it.remove(); continue; }
				if ((now + en.getKey()) % 12 == 0)
					Fx.send(b.level, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), mid(le), 2, le.getBbWidth() * 0.3, 0.02);
			}
		}
		if (!PUDDLES.isEmpty()) tickPuddles(server);
		if (!TRANS.isEmpty()) tickTransmutations(server);
		if (!STONED.isEmpty()) tickPetrified();
		if (!ELIXIRS.isEmpty()) tickElixirs(server);
		if (!STONES.isEmpty()) tickStones(server);
		if (tc % 200 == 0) { LAST_BURST.clear(); GAIN.clear(); LAST_MSG.clear(); }
	}

	/** Server stop: everyone transmuted comes back, everything else is dropped. */
	static void shutdown(MinecraftServer server) {
		for (Trans t : new ArrayList<>(TRANS)) {
			try { restore(t, false, null); } catch (Exception ex) { com.maxi.Maxi.LOG.error("Alchemy restore failed", ex); }
		}
		TRANS.clear();
		for (Map.Entry<Integer, Stoned> en : new ArrayList<>(STONED.entrySet())) {
			Stoned s = en.getValue();
			Entity e = s.level.getEntity(en.getKey());
			if (e instanceof Mob m) m.setNoAi(s.wasNoAi);
			if (s.fx != null) s.fx.discard();
		}
		STONED.clear();
		for (Puddle p : PUDDLES) if (p.fx != null) p.fx.discard();
		PUDDLES.clear();
		for (Stone s : STONES.values()) { if (s.stone != null) s.stone.discard(); if (s.circle != null) s.circle.discard(); }
		STONES.clear();
		MARKS.clear();
		BRITTLE.clear();
		ELIXIRS.clear();
		GAIN.clear();
		LAST_MSG.clear();
		LAST_BURST.clear();
	}

	/** Small helper kept apart so tick() reads clean. */
	private static final class RandomSourceHelper {
		static void sparkle(ServerLevel l, LivingEntity e, int color) {
			double w = e.getBbWidth() * 0.5;
			Vec3 at = e.position().add((l.random.nextDouble() - 0.5) * w * 2, e.getBbHeight() * (0.3 + l.random.nextDouble() * 0.7), (l.random.nextDouble() - 0.5) * w * 2);
			Fx.send(l, Fx.opt(ModParticles.GLOW, color, 0.16f, 14, -0.003f), at, 1, 0, 0);
		}
	}

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() { GAIN.clear(); LAST_MSG.clear(); MARKS.clear(); LAST_BURST.clear(); BRITTLE.clear(); ELIXIRS.clear(); STONES.clear(); STONED.clear(); }
}
