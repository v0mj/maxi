package com.maxi.paths.fate;

import com.maxi.boss.BossBase;
import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Skills;
import com.maxi.net.Net;
import com.maxi.registry.ModSounds;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Zuendung path's six hidden secrets (Skills.HIDDEN, plan 2026-12-04-bomb-path). They show as "???" in the tree and awaken
 * through a deed the server sees ({@link #awaken}: a title, bomb.secret, an ember ring with sparks and a small pop). Once awake they
 * work by themselves:
 * <ul>
 *   <li><b>Stille Zuendung</b> (fate_silent). Deed: one blast kills fate_silent_kills. Effect: every blast but the Grossbombe is SILENT
 *   (BombBlast turns the kind: no boom, no smoke, fate_silent_multiplier damage).</li>
 *   <li><b>Creeper-Fluesterer</b> (fate_creeper). Deed: a marked creeper goes off (BombMarks.DETONATED). Effect: creepers never keep
 *   the walker as their target; a creeper the walker marks walks to the walker's nearest foe and goes off there as the mark's blast
 *   (it never swells to a vanilla explosion: no broken blocks).</li>
 *   <li><b>Pulverherz</b> (fate_heart). Deed: eat the powder_heart item (PowderHeartItem). Effect: the Grossbombe heals the walker
 *   fate_heart_heal.</li>
 *   <li><b>Totenuhr</b> (fate_clock). Deed: a blast kills a boss. Effect: Zeitschleife records longer and holds two anchors (BombLoop).</li>
 *   <li><b>Glutnacht</b> (fate_ember). Deed: heat held at 100 in the Nether for fate_ember_deed_ticks. Effect: the heat floor and the
 *   burning blasts (Fate.tick, BombBlast).</li>
 *   <li><b>Lebende Lunte</b> (fate_fuse). Deed: carry a contact mark on yourself for fate_fuse_deed_ticks. Effect: whoever strikes the
 *   walker in melee explodes (a NORMAL blast at them, at most every fate_fuse_cooldown_ticks per attacker).</li>
 * </ul>
 */
public final class BombSecrets {
	private BombSecrets() {}

	public static final List<String> IDS = List.of("fate_silent", "fate_creeper", "fate_heart", "fate_clock", "fate_ember", "fate_fuse");

	private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1f, 0.42f, 0.13f), 1.4f);
	private static final DustParticleOptions BRASS = new DustParticleOptions(new Vector3f(0.96f, 0.84f, 0.54f), 1.0f);

	/** Deed clocks: ticks in a row with heat at 100 in the Nether, with a contact mark carried on yourself. */
	private static final Map<UUID, Integer> EMBER_T = new HashMap<>(), FUSE_T = new HashMap<>();
	/** Lebende Lunte: per walker, per attacker, the game time of the last blast. */
	private static final Map<UUID, Map<UUID, Long>> FUSE_LAST = new HashMap<>();
	/** Creeper-Fluesterer: the foe each marked creeper walks to (creeper UUID to foe UUID). */
	private static final Map<UUID, UUID> SENT = new HashMap<>();

	static double v(String k) { return Fate.v(k); }
	static int ti(String k) { return Fate.ti(k); }

	static boolean has(ServerPlayer p, String id) {
		MagicData d = MagicState.get(p);
		return d.has(PathType.FATE) && d.unlocked.contains(id);
	}

	// ---------------------------------------------------------------- awakening

	/**
	 * Awakens a hidden secret: unlock, sync, a title on screen, the secret bell over a primed fuse, an ember ring with brass sparks and a
	 * small pop over the head. Only for walkers of the path; nothing happens when it is already known.
	 */
	public static void awaken(ServerPlayer p, String id) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.FATE) || d.unlocked.contains(id) || Skills.node(id) == null) return;
		d.unlocked.add(id);
		if (Skills.get(id) != null) for (int i = 0; i < 5; i++) if (d.bar[i] == null) { d.bar[i] = id; break; }
		d.dirty = true;
		MagicState.sync(p);
		com.maxi.magic.MaxiAdvancements.award(p, id);

		p.connection.send(new ClientboundSetTitlesAnimationPacket(8, 50, 20));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.maxi.fate.secret").withColor(PathType.FATE.color)));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("skill.maxi." + id).withStyle(ChatFormatting.WHITE)));
		p.sendSystemMessage(Component.translatable("msg.maxi.fate.secret", Component.translatable("skill.maxi." + id)).withColor(PathType.FATE.color));
		fx(p.serverLevel(), p.position());
	}

	/** The awakening's look and sound at c (the walker's feet). */
	static void fx(ServerLevel l, Vec3 c) {
		Sfx.play(l, c.add(0, 1, 0), ModSounds.BOMB_SECRET, 1f, 1f);
		Sfx.play(l, c.add(0, 1, 0), ModSounds.BOMB_FUSE, 0.6f, 0.7f);
		// embers spiral up round the body, three rings widen at the feet, chest and head, sparks fly
		for (int i = 0; i < 18; i++) {
			double a = i * Mth.TWO_PI / 18, h = i * 0.12;
			Fx.moving(l, Fate.EMBER, c.add(Math.cos(a) * 1.0, h, Math.sin(a) * 1.0), new Vec3(-Math.sin(a) * 0.12, 0.1, Math.cos(a) * 0.12));
		}
		for (int ring = 0; ring < 3; ring++) {
			double r = 0.9 + ring * 0.6, y = 0.1 + ring * 0.7;
			for (int i = 0; i < 28; i++) {
				double a = i * Mth.TWO_PI / 28;
				Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
				Fx.moving(l, ring == 1 ? BRASS : EMBER, c.add(dir.scale(r)).add(0, y, 0), new Vec3(dir.x * 0.1 - dir.z * 0.05, 0.03, dir.z * 0.1 + dir.x * 0.05));
			}
		}
		Fx.send(l, ParticleTypes.ELECTRIC_SPARK, c.add(0, 1.2, 0), 16, 0.6, 0.15);
		Fx.send(l, ParticleTypes.FIREWORK, c.add(0, 1.4, 0), 10, 0.4, 0.12);
		Fx.send(l, ParticleTypes.LAVA, c.add(0, 1.0, 0), 4, 0.4, 0);
		// a small pop over the head: the bomb look without a blast (no damage, no heat)
		Net.bombFx(l, c.add(0, 2.6, 0), BombBlast.Kind.SMALL.ordinal(), 1.2f);
	}

	// ---------------------------------------------------------------- life cycle

	public static void init() {
		BombBlast.listen(BombSecrets::afterBlast);
		BombMarks.DETONATED.add(BombSecrets::afterDetonate);
		ServerTickEvents.END_SERVER_TICK.register(BombSecrets::tick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
			if (e instanceof ServerPlayer p && !blocked && base > 0) livingFuse(p, src);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> forget(h.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> { EMBER_T.clear(); FUSE_T.clear(); FUSE_LAST.clear(); SENT.clear(); });
	}

	private static void forget(UUID id) { EMBER_T.remove(id); FUSE_T.remove(id); FUSE_LAST.remove(id); }

	// ---------------------------------------------------------------- deeds and effects on every blast

	private static void afterBlast(ServerPlayer owner, ServerLevel l, BombBlast.Result r) {
		if (!MagicState.get(owner).has(PathType.FATE)) return;
		// Stille Zuendung: one blast, three bodies
		if (r.killed().size() >= ti("fate_silent_kills")) awaken(owner, "fate_silent");
		// Totenuhr: a boss falls to a blast
		for (LivingEntity k : r.killed()) if (boss(k)) { awaken(owner, "fate_clock"); break; }
		// Pulverherz: the Grossbombe heals
		if (r.kind() == BombBlast.Kind.BIG && has(owner, "fate_heart") && owner.isAlive()) heal(owner);
	}

	/** A boss: one of Maxi's (not a minion copy) or a vanilla one. */
	static boolean boss(LivingEntity e) {
		if (e instanceof BossBase b) return !b.isMinion();
		EntityType<?> t = e.getType();
		return t == EntityType.WITHER || t == EntityType.ENDER_DRAGON || t == EntityType.WARDEN || t == EntityType.ELDER_GUARDIAN;
	}

	/** Pulverherz: fate_heart_heal at once, hearts and embers rising for a second, a warm crackle. */
	private static void heal(ServerPlayer p) {
		p.heal((float) v("fate_heart_heal"));
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position().add(0, 1, 0);
		l.playSound(null, c.x, c.y, c.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6f, 1.4f);
		l.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.8f);
		UUID id = p.getUUID();
		Scheduler.repeat(0, 4, 5, i -> {
			ServerPlayer o = l.getServer().getPlayerList().getPlayer(id);
			if (o == null || o.serverLevel() != l) return false;
			Vec3 at = o.position().add(0, 1, 0);
			Fx.send(l, ParticleTypes.HEART, at, 2, 0.4, 0.02);
			Fx.send(l, Fate.EMBER, at, 4, 0.45, 0.02);
			Fx.send(l, ParticleTypes.SMALL_FLAME, at, 2, 0.35, 0.01);
			return true;
		});
	}

	/** A mark went off: Creeper-Fluesterer's deed when it sat on a creeper. */
	private static void afterDetonate(ServerPlayer owner, BombMarks.Mark m) {
		SENT.remove(m.entity);
		if (has(owner, "fate_creeper")) return;
		ServerLevel l = owner.server.getLevel(m.level);
		if (l != null && m.entity != null && l.getEntity(m.entity) instanceof Creeper) awaken(owner, "fate_creeper");
	}

	// ---------------------------------------------------------------- every tick

	private static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			MagicData d = MagicState.get(p);
			if (!d.has(PathType.FATE) || !p.isAlive()) { forget(p.getUUID()); continue; }
			UUID id = p.getUUID();
			// Glutnacht: heat held at 100 in the Nether
			if (!d.unlocked.contains("fate_ember")) {
				if (p.level().dimension() == Level.NETHER && d.bigReady && d.heat >= d.maxHeat()) {
					int t = EMBER_T.merge(id, 1, Integer::sum);
					if (t % 40 == 0) Fx.send(p.serverLevel(), ParticleTypes.LAVA, p.position().add(0, 1, 0), 2, 0.3, 0);
					if (t >= ti("fate_ember_deed_ticks")) { EMBER_T.remove(id); awaken(p, "fate_ember"); }
				} else EMBER_T.remove(id);
			}
			// Lebende Lunte: a contact mark carried on yourself
			if (!d.unlocked.contains("fate_fuse")) {
				boolean carried = false;
				for (BombMarks.Mark m : BombMarks.all(p)) if (m.contact && id.equals(m.entity)) { carried = true; break; }
				if (carried) {
					int t = FUSE_T.merge(id, 1, Integer::sum);
					if (t % 20 == 0) {
						Vec3 at = p.position().add(0, p.getBbHeight() * 0.6, 0);
						p.serverLevel().sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 1, 0.2, 0.3, 0.2, 0.005);
					}
					if (t >= ti("fate_fuse_deed_ticks")) { FUSE_T.remove(id); awaken(p, "fate_fuse"); }
				} else FUSE_T.remove(id);
			}
			if (d.unlocked.contains("fate_creeper")) whisper(p);
		}
	}

	// ---------------------------------------------------------------- Creeper-Fluesterer

	/** Creepers near the walker let go of them; creepers they marked walk to the walker's nearest foe and go off there. */
	private static void whisper(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		double range = v("fate_creeper_range");
		// the marked ones
		List<UUID> sent = new ArrayList<>();
		for (BombMarks.Mark m : BombMarks.all(p)) {
			if (m.entity == null || m.level != l.dimension() || !(l.getEntity(m.entity) instanceof Creeper c) || !c.isAlive()) continue;
			sent.add(c.getUUID());
			send(p, l, c, m, range);
		}
		// every other creeper near: never the walker as a target
		if (p.tickCount % 2 != 0) return;
		for (Creeper c : l.getEntitiesOfClass(Creeper.class, p.getBoundingBox().inflate(range), x -> x.isAlive() && x.getTarget() == p)) {
			if (sent.contains(c.getUUID())) continue;
			c.setTarget(null);
			if (c.getSwellDir() > 0) c.setSwellDir(-1);
		}
	}

	/** One marked creeper: its target is the walker's nearest foe; close to it (or swelling) the mark goes off and the creeper is spent. */
	private static void send(ServerPlayer p, ServerLevel l, Creeper c, BombMarks.Mark m, double range) {
		LivingEntity foe = SENT.containsKey(c.getUUID()) && l.getEntity(SENT.get(c.getUUID())) instanceof LivingEntity f && f.isAlive() ? f : null;
		if (foe == null || p.tickCount % 20 == 0) {
			LivingEntity n = BombScrolls.nearestFoe(p, l, c.position(), range, x -> x instanceof Creeper); // creepers do not hunt creepers
			if (n != null) { foe = n; SENT.put(c.getUUID(), n.getUUID()); }
		}
		if (foe == null) {
			if (c.getTarget() == p) c.setTarget(null);
			if (c.getSwellDir() > 0) c.setSwellDir(-1);
			return;
		}
		if (c.getTarget() != foe) c.setTarget(foe);
		if (p.tickCount % 10 == 0) {
			Vec3 at = c.position().add(0, c.getBbHeight() + 0.2, 0);
			l.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.01);
		}
		double gap = Math.sqrt(BombBlast.boxDistSqr(foe.getBoundingBox(), c.position().add(0, c.getBbHeight() * 0.5, 0)));
		// close enough, or it began to swell on its own: the mark goes off before the creeper's own blast could break a block
		if (gap <= 1.6 || c.getSwelling(1f) > 0.4f) {
			Vec3 at = c.position().add(0, c.getBbHeight() * 0.5, 0);
			SENT.remove(c.getUUID());
			BombMarks.detonate(p, m);
			l.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 12, 0.3, 0.5, 0.3, 0.05);
			c.discard();
		}
	}

	// ---------------------------------------------------------------- Lebende Lunte

	/** Somebody struck the walker in melee: if Lebende Lunte is awake, they explode (a fuse hiss first, then the blast at them). */
	private static void livingFuse(ServerPlayer p, DamageSource src) {
		Entity a = src.getEntity();
		if (!(a instanceof LivingEntity att) || att == p || src.getDirectEntity() != a || src.is(SpellDamage.SPELL)) return;
		if (!has(p, "fate_fuse") || !SpellDamage.canHit(p, att)) return;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		Map<UUID, Long> last = FUSE_LAST.computeIfAbsent(p.getUUID(), k -> new HashMap<>());
		Long t = last.get(att.getUUID());
		if (t != null && now - t < ti("fate_fuse_cooldown_ticks") && now >= t) return;
		last.put(att.getUUID(), now);
		if (last.size() > 32) last.values().removeIf(x -> now - x > 200);
		Vec3 at0 = att.position().add(0, att.getBbHeight() * 0.5, 0);
		Sfx.play(l, at0, ModSounds.BOMB_FUSE, 0.8f, 1.6f);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at0.x, at0.y, at0.z, 8, 0.25, 0.3, 0.25, 0.1);
		UUID id = p.getUUID();
		// never inside the blow itself: a few ticks of fuse, then the blast
		Scheduler.after(4, () -> {
			ServerPlayer o = l.getServer().getPlayerList().getPlayer(id);
			if (o == null || !o.isAlive() || o.serverLevel() != l || !att.isAlive() || att.level() != l) return;
			BombBlast.explode(o, l, att.position().add(0, att.getBbHeight() * 0.5, 0), (float) v("fate_mark_radius"), (float) v("fate_mark_damage"),
					BombBlast.Kind.NORMAL, att, true);
		});
	}
}
