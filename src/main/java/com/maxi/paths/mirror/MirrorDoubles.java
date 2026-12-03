package com.maxi.paths.mirror;

import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.Skill;
import com.maxi.magic.Skills;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The server side of Spiegelbilder (plan 2026-12-03-mirror-path, "Doubles"): the cast, the registry, what the doubles do while they
 * stand (echo the owner's blows, catch or throw back what is shot at them) and the juice (splashes and the layered chrome sounds).
 * The doubles themselves are {@link MirrorDouble}.
 *
 * <h3>Echo of spells (for Task 4: shards and lance)</h3>
 * At the end of the cast function of an echo-able skill call
 * <pre>
 *     if (!MirrorDoubles.echoing()) MirrorDoubles.echo(p, "mirror_shards", power);
 * </pre>
 * Every standing double then casts the skill "from its own position" at {@code mirror_double_skill_multiplier} (35 %) of that power,
 * 2 ticks apart, aimed at the owner's aim point as it was at the call. How it casts, in this order:
 * <ol>
 *   <li>If the skill registered an {@link EchoCast} ({@link #registerEcho}), that is called with the double, the origin it fires
 *       from (the double's chest, a little towards the target), the aim point and the power. Prefer this: it is the clean way.</li>
 *   <li>Otherwise, for the echo-able skills (mirror_shards, mirror_lance), the skill's own cast function is run with the owner
 *       temporarily put at the double's place, looking at the aim point (position and rotation are restored right after, in the same
 *       tick, so nothing is seen of it). Whatever the function spawns or reads at once (eye, look, hand) is then the double's.</li>
 * </ol>
 * While a double casts, {@link #echoing()} is true: a skill must not do the parts that belong to the owner alone then (the reel
 * of the lance pulls only the real caster, the cost, the cast sound at the owner, the owner's pose). Damage of an echoed spell
 * against players should be multiplied by {@link #pvpFactor()}. Echoed casts never echo again.
 */
public final class MirrorDoubles {
	private MirrorDoubles() {}

	/** Skills whose cast function can be run from a double's place without a registered EchoCast. */
	private static final Set<String> ECHOABLE = Set.of("mirror_shards", "mirror_lance");
	private static final Map<String, EchoCast> ECHOES = new HashMap<>();
	private static final Map<UUID, List<MirrorDouble>> BY_OWNER = new HashMap<>();
	private static int echoDepth;

	/** A skill's own way to fire from a double (see the class comment). */
	@FunctionalInterface
	public interface EchoCast {
		/**
		 * @param owner  the real caster (damage credit, owner of what is spawned)
		 * @param from   the double that fires
		 * @param origin where it fires from (the double's chest, a little towards the aim point)
		 * @param aim    the point the owner was aiming at
		 * @param power  the already scaled power (owner's power times the echo multiplier)
		 */
		void cast(ServerPlayer owner, MirrorDouble from, Vec3 origin, Vec3 aim, float power);
	}

	// ---------------------------------------------------------------- hooks

	/** Called once from Maxi.onInitialize. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(MirrorDoubles::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
			if (taken > 0 && echoDepth == 0 && src.getEntity() instanceof ServerPlayer p && src.getDirectEntity() == p && !src.is(SpellDamage.SPELL))
				onMelee(p, e, taken);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> clear(h.player));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> BY_OWNER.clear());
	}

	// ---------------------------------------------------------------- the spell

	/** How many doubles the walker has: 2, 3 with Dritter Spiegel, 4 with Vierter Spiegel. */
	public static int wanted(MagicData d) {
		int n = Mirror.ti("mirror_doubles_base");
		if (d.unlocked.contains("mirror_p_third")) n = Math.max(n, Mirror.ti("mirror_doubles_third"));
		if (d.unlocked.contains("mirror_p_fourth")) n = Math.max(n, Mirror.ti("mirror_doubles_fourth"));
		return Mth.clamp(n, 1, 4);
	}

	/** mirror_doubles: the doubles rise out of puddles at their places; cast again and the time starts anew (the standing ones stay). */
	public static boolean cast(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		long end = l.getGameTime() + Math.max(20, Mirror.ti("mirror_doubles_ticks"));
		List<MirrorDouble> list = BY_OWNER.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		list.removeIf(Entity::isRemoved);
		boolean[] have = new boolean[4];
		for (MirrorDouble m : list) if (!m.ending()) { have[m.slot()] = true; m.endAt = end; }
		int want = wanted(d);
		Vec3 hand = Mirror.hand(p);
		for (int s = 0; s < want; s++) {
			if (have[s]) continue;
			MirrorDouble m = MirrorDouble.spawn(p, s, end);
			list.add(m);
			fxForm(l, m.position());
			// the chrome that makes it flies from the hand to its place
			Vec3 to = m.position().add(0, 0.3, 0);
			for (int i = 0; i < 5; i++) {
				Vec3 v = to.subtract(hand).scale(0.07).add(l.random.nextGaussian() * 0.02, 0.05 + l.random.nextDouble() * 0.03, l.random.nextGaussian() * 0.02);
				Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f, 16, 0.35f), hand, v);
			}
		}
		Mirror.sound(l, hand, SoundEvents.BUCKET_EMPTY_LAVA, 0.8f, 1.4f);
		Mirror.sound(l, hand, SoundEvents.HONEY_BLOCK_SLIDE, 0.8f, 1.2f);
		Mirror.sound(l, hand, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 1.8f);
		Fx.send(l, ParticleTypes.END_ROD, hand, 3, 0.12, 0.04);
		return true;
	}

	/** Every double of this walker that is alive (rising, standing, sinking or flowing, ending ones too). */
	public static List<MirrorDouble> all(ServerPlayer p) {
		List<MirrorDouble> list = BY_OWNER.get(p.getUUID());
		if (list == null) return List.of();
		list.removeIf(Entity::isRemoved);
		return new ArrayList<>(list);
	}

	/** The doubles that copy the owner right now. */
	public static List<MirrorDouble> standing(ServerPlayer p) {
		List<MirrorDouble> out = new ArrayList<>();
		for (MirrorDouble m : all(p)) if (m.standing()) out.add(m);
		return out;
	}

	/** Ends all doubles of this walker at once, without the flow home (the demos, a reset). */
	public static void clear(ServerPlayer p) {
		List<MirrorDouble> list = BY_OWNER.remove(p.getUUID());
		if (list != null) for (MirrorDouble m : list) m.discard();
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(MinecraftServer server) {
		if (BY_OWNER.isEmpty()) return;
		BY_OWNER.values().removeIf(list -> { list.removeIf(Entity::isRemoved); return list.isEmpty(); });
		for (var en : BY_OWNER.entrySet()) {
			ServerPlayer owner = server.getPlayerList().getPlayer(en.getKey());
			if (owner == null) continue;
			for (MirrorDouble m : en.getValue()) if ((m.mode() == MirrorDouble.STAND || m.mode() == MirrorDouble.FORM) && !m.ending()) catchShots(owner, m);
		}
	}

	/** Shots that fly into a double splash on it. With the owner's parry window open they are thrown back, otherwise they are swallowed. */
	private static void catchShots(ServerPlayer owner, MirrorDouble m) {
		ServerLevel l = owner.serverLevel();
		Vec3 p = m.position();
		AABB box = new AABB(p.x - 0.45, p.y, p.z - 0.45, p.x + 0.45, p.y + 1.9, p.z + 0.45).inflate(0.2);
		for (Projectile pr : l.getEntitiesOfClass(Projectile.class, box, x -> catchable(owner, x))) {
			m.struck(pr.position());
			if (MirrorParry.active(owner)) throwBack(owner, m, pr);
			else pr.discard();
		}
	}

	private static boolean catchable(ServerPlayer owner, Projectile pr) {
		if (!pr.isAlive()) return false;
		Entity o = pr.getOwner();
		if (o == owner || (o != null && SpellDamage.ally(o, owner))) return false;
		if (pr instanceof AbstractArrow ar && (ar.onGround() || ar.isNoPhysics())) return false;
		return pr instanceof AbstractArrow || pr instanceof AbstractHurtingProjectile || pr instanceof ShulkerBullet || pr instanceof Snowball
				|| pr instanceof ThrownPotion || pr instanceof LlamaSpit
				|| (pr instanceof com.maxi.paths.SpellProjectile sp && sp.mode() == com.maxi.paths.SpellProjectile.FLY);
	}

	private static void throwBack(ServerPlayer owner, MirrorDouble m, Projectile pr) {
		ServerLevel l = owner.serverLevel();
		Entity shooter = pr.getOwner();
		Vec3 at = pr.position();
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 1.5f);
		Mirror.sound(l, at, SoundEvents.SHIELD_BLOCK, 0.9f, 1.35f);
		Mirror.sound(l, at, SoundEvents.TRIDENT_HIT, 0.55f, 1.25f);
		if (pr instanceof ShulkerBullet) { pr.discard(); return; }
		Vec3 vel = pr.getDeltaMovement();
		Vec3 aim = shooter != null && shooter.isAlive() && shooter.level() == l ? shooter.position().add(0, shooter.getBbHeight() * 0.6, 0) : null;
		Vec3 dir = aim != null ? aim.subtract(at).normalize() : (vel.lengthSqr() > 1e-4 ? vel.normalize().scale(-1) : owner.getLookAngle());
		pr.setOwner(owner);
		pr.setDeltaMovement(dir.scale(Math.max(vel.length() * 1.1, 0.9)));
		pr.hurtMarked = true;
		if (pr instanceof AbstractArrow ar) ar.pickup = AbstractArrow.Pickup.DISALLOWED;
		pr.addTag(MirrorParry.TAG);
		MirrorParry.boost(pr, Mirror.v("mirror_parry_projectile_multiplier"), Mirror.v("mirror_pvp_reflect_multiplier"));
	}

	// ---------------------------------------------------------------- echo of blows

	/** The owner landed a melee blow: each standing double strikes the nearest living thing within reach of itself. */
	private static void onMelee(ServerPlayer p, LivingEntity hit, float taken) {
		List<MirrorDouble> ds = standing(p);
		if (ds.isEmpty()) return;
		ServerLevel l = p.serverLevel();
		float mult = Mirror.v("mirror_double_melee_multiplier");
		double range = Mirror.v("mirror_double_melee_range");
		int i = 0;
		for (MirrorDouble m : ds) {
			LivingEntity target = nearest(p, m, range, hit);
			if (target == null) continue;
			int delay = 3 + 2 * i++;
			Scheduler.after(delay, () -> {
				if (!p.isAlive() || !m.standing() || !target.isAlive() || target.level() != l) return;
				if (target.position().distanceTo(m.position()) > range + 1.5) return;
				float dmg = taken * mult * (target instanceof Player ? Mirror.v("mirror_pvp_double_multiplier") : 1f);
				Vec3 from = m.position().add(0, 1.3, 0), to = target.position().add(0, target.getBbHeight() * 0.6, 0);
				SpellDamage.hurt(target, m, p, PathType.MIRROR, dmg);
				SpellDamage.knock(target, m.position(), 0.25, 0.04);
				fxStrike(l, from, to);
			});
		}
	}

	/** The nearest living thing the double could strike (the one the owner hit counts, as long as it is near the double). */
	private static LivingEntity nearest(ServerPlayer p, MirrorDouble m, double range, LivingEntity hit) {
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		Vec3 c = m.position().add(0, 0.9, 0);
		for (LivingEntity e : Targeting.around(p, c, range)) {
			double d = e.position().distanceToSqr(m.position());
			if (d < bd) { bd = d; best = e; }
		}
		return best;
	}

	// ---------------------------------------------------------------- echo of spells

	/** Registers a skill's own echo (preferred over running its cast function from the double's place). */
	public static void registerEcho(String skillId, EchoCast c) { ECHOES.put(skillId, c); }

	/** True while a double is casting (see the class comment: skip what belongs to the owner alone). */
	public static boolean echoing() { return echoDepth > 0; }

	/** Damage factor of an echoed spell against players (the plan's PvP halving of the doubles). */
	public static float pvpFactor() { return Mirror.v("mirror_pvp_double_multiplier"); }

	/**
	 * The owner has cast skillId at this power: every standing double casts it too, from its own place, at 35 % (see the class
	 * comment). Returns how many doubles will echo. Does nothing for skills that are not echo-able, inside an echo, or without doubles.
	 */
	public static int echo(ServerPlayer owner, String skillId, float power) {
		if (echoing() || (!ECHOABLE.contains(skillId) && !ECHOES.containsKey(skillId))) return 0;
		List<MirrorDouble> ds = standing(owner);
		if (ds.isEmpty()) return 0;
		Vec3 aim = Targeting.lookPoint(owner, 40);
		float scaled = power * Mirror.v("mirror_double_skill_multiplier");
		int i = 0;
		for (MirrorDouble m : ds) {
			int delay = 2 * (++i);
			Scheduler.after(delay, () -> runEcho(owner, m, skillId, scaled, aim));
		}
		return ds.size();
	}

	private static void runEcho(ServerPlayer owner, MirrorDouble m, String skillId, float power, Vec3 aim) {
		if (!owner.isAlive() || !m.standing()) return;
		ServerLevel l = owner.serverLevel();
		Vec3 body = m.position().add(0, 1.2, 0);
		Vec3 toward = aim.subtract(body);
		Vec3 origin = toward.lengthSqr() < 1e-4 ? body : body.add(toward.normalize().scale(0.6));
		echoDepth++;
		try {
			EchoCast c = ECHOES.get(skillId);
			if (c != null) c.cast(owner, m, origin, aim, power);
			else runAsDouble(owner, m, skillId, power, aim, origin);
		} catch (Exception e) {
			Maxi.LOG.error("Echoed spell {} failed", skillId, e);
		} finally {
			echoDepth--;
		}
		Mirror.sound(l, origin, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.35f, 1.9f);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f, 14, 0.4f), origin, 4, 0.12, 0.05);
		Fx.send(l, ParticleTypes.END_ROD, origin, 2, 0.08, 0.03);
	}

	/** Runs the skill's own cast function with the owner put at the double (eye, look and hand are the double's), then puts the owner back. */
	private static void runAsDouble(ServerPlayer owner, MirrorDouble m, String skillId, float power, Vec3 aim, Vec3 origin) {
		Skill s = Skills.get(skillId);
		if (s == null) return;
		MagicData d = MagicState.get(owner);
		Vec3 pos = owner.position();
		float yr = owner.getYRot(), xr = owner.getXRot(), yh = owner.getYHeadRot();
		Vec3 eye = m.position().add(0, owner.getEyeHeight(), 0);
		Vec3 dir = aim.subtract(eye);
		if (dir.lengthSqr() < 1e-4) dir = owner.getLookAngle();
		dir = dir.normalize();
		float ny = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z)), nx = (float) -Math.toDegrees(Math.asin(Mth.clamp(dir.y, -1, 1)));
		try {
			owner.setPos(m.getX(), m.getY(), m.getZ());
			owner.setYRot(ny);
			owner.setXRot(nx);
			owner.setYHeadRot(ny);
			s.fn().cast(owner, d, power);
		} finally {
			owner.setPos(pos.x, pos.y, pos.z);
			owner.setYRot(yr);
			owner.setXRot(xr);
			owner.setYHeadRot(yh);
		}
	}

	// ---------------------------------------------------------------- juice

	private static ServerLevel server(Level l) { return l instanceof ServerLevel s ? s : null; }

	private static Vec3 up(Vec3 at, double dy) { return at.add(0, dy, 0); }

	/** Metal rises out of a puddle: the lava pour and the honey slide, a small crown at the foot. */
	static void fxForm(Level lv, Vec3 at) {
		ServerLevel l = server(lv);
		if (l == null) return;
		Mirror.sound(l, at, SoundEvents.BUCKET_EMPTY_LAVA, 0.55f, 1.4f);
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.7f, 1.2f);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 2.2f, 12, 0), up(at, 0.05), 1, 0, 0);
		Fx.send(l, ParticleTypes.END_ROD, up(at, 0.2), 2, 0.2, 0.02);
	}

	/** The metal sets: quiet and high. */
	static void fxHarden(Level lv, Vec3 at) {
		ServerLevel l = server(lv);
		if (l == null) return;
		Mirror.sound(l, at, SoundEvents.ANVIL_PLACE, 0.18f, 1.9f);
		Mirror.sound(l, at, SoundEvents.TRIDENT_RETURN, 0.4f, 1.8f);
		Fx.send(l, ParticleTypes.ELECTRIC_SPARK, up(at, 1.0), 3, 0.3, 0.05);
	}

	/** The metal runs back into the floor: the low wet note. */
	static void fxMelt(Level lv, Vec3 at, float vol) {
		ServerLevel l = server(lv);
		if (l == null) return;
		Mirror.sound(l, at, SoundEvents.SLIME_SQUISH, 0.6f * vol, 0.6f);
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_BREAK, 0.8f * vol, 1.1f);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 2.0f, 12, 0), up(at, 0.05), 1, 0, 0);
		for (int i = 0; i < 5; i++)
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.9f, 20, 1f), up(at, 0.6 + l.random.nextDouble() * 0.9),
					new Vec3(l.random.nextGaussian() * 0.05, 0.05, l.random.nextGaussian() * 0.05));
	}

	/** A hit splashes on a double: crown, beads thrown off, the wet sounds. */
	static void fxSplash(Level lv, Vec3 at) {
		ServerLevel l = server(lv);
		if (l == null) return;
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_BREAK, 0.8f, 1.1f);
		Mirror.sound(l, at, SoundEvents.SLIME_SQUISH, 0.6f, 0.6f);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.4f, 10, 0), at, 1, 0, 0);
		for (int i = 0; i < 6; i++)
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f, 20, 1f), at,
					new Vec3(l.random.nextGaussian() * 0.1, 0.05 + l.random.nextDouble() * 0.1, l.random.nextGaussian() * 0.1));
		Fx.send(l, ParticleTypes.ELECTRIC_SPARK, at, 3, 0.15, 0.1);
	}

	/** An echoed blow: a glint trail from the double to the target and a splash where it lands. */
	static void fxStrike(ServerLevel l, Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		int n = Math.max(2, (int) (d.length() / 0.35));
		for (int i = 0; i <= n; i++) Fx.send(l, ParticleTypes.END_ROD, from.add(d.scale(i / (double) n)), 1, 0.02, 0);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.3f, 10, 0), to, 1, 0, 0);
		Mirror.sound(l, to, SoundEvents.TRIDENT_HIT, 0.45f, 1.5f);
		Mirror.sound(l, to, SoundEvents.SHIELD_BLOCK, 0.5f, 1.6f);
	}

	/** A double ran back into its owner: the chrome splashes against the feet and its beads fly into the chest. */
	static void fxArrive(ServerLevel l, ServerPlayer o) {
		Vec3 at = o.position();
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.2f);
		Mirror.sound(l, at, SoundEvents.SLIME_SQUISH, 0.5f, 0.7f);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.6f, 10, 0), up(at, 0.05), 1, 0, 0);
		for (int i = 0; i < 4; i++)
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f, 16, 0.3f), up(at, 0.2), new Vec3(l.random.nextGaussian() * 0.03, 0.12 + l.random.nextDouble() * 0.06, l.random.nextGaussian() * 0.03));
	}
}
