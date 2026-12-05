package com.maxi.paths.fate;

import com.maxi.Config;
import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Skills;
import com.maxi.magic.Targeting;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Zeitschleife (fate_loop), the Zuendung mastery (plan 2026-12-04-bomb-path).
 * <ol>
 *   <li><b>First press:</b> you raise a hand and touch a creature in sight (fate_loop_range, a spark line): the <b>anchor</b> (Totenuhr: a second one, the
 *   nearest other creature by it). For fate_loop_ticks the world round the walker is recorded every tick: position, motion, look,
 *   health, fire and effects of the walker and of every living thing within fate_loop_radius, a ring buffer of
 *   fate_loop_buffer_ticks (Totenuhr: fate_loop_buffer_ticks_clock). The walker alone sees a pale ghost where each of them will
 *   land, a slow ember clock over each anchor and hears a quiet tick.</li>
 *   <li><b>Second press or death</b> (death is cancelled once, like a totem; /kill and the void still kill): everything recorded
 *   jumps back to the oldest frame: positions, health, fire, effects; the dead walker stands again with the health they had. The
 *   walker's screen runs a clock backwards over a grey flash (client BombLoopClient), everyone caught sees a lighter grey.
 *   Then every mark of the walker goes off (nearest first) and every anchor, a NORMAL blast each.</li>
 *   <li>The second press costs nothing (MagicServer.cast asks {@link #free}); the long cooldown starts when the loop is over
 *   (rewound or run out).</li>
 * </ol>
 * The Time path's Rewind (TimeControl.PAST) keeps only each player's position and health, not other creatures: this records its own.
 */
public final class BombLoop {
	private BombLoop() {}

	public static final String ID = "fate_loop";

	// ---------------------------------------------------------------- the screen effect message (client BombLoopClient)

	/** START: the loop begins (a short tick of the clock). REWIND: the walker's time runs back. CAUGHT: someone else's did. */
	public static final int OP_START = 0, OP_REWIND = 1, OP_CAUGHT = 2;

	/** The loop's screen effect for one client: op (OP_*) and how long it runs in ticks. */
	public record LoopFxS2C(int op, int ticks) implements CustomPacketPayload {
		public static final Type<LoopFxS2C> TYPE = new Type<>(Maxi.id("bomb_loop"));
		public static final StreamCodec<ByteBuf, LoopFxS2C> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, LoopFxS2C::op, ByteBufCodecs.VAR_INT, LoopFxS2C::ticks, LoopFxS2C::new);
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	// ---------------------------------------------------------------- state

	/** One creature at one tick. */
	private record Frame(long t, double x, double y, double z, double vx, double vy, double vz, float yRot, float xRot, float head,
						 float health, int fire, List<MobEffectInstance> effects) {
		static Frame of(long t, LivingEntity e) {
			List<MobEffectInstance> fx;
			if (e.getActiveEffects().isEmpty()) fx = List.of();
			else {
				fx = new ArrayList<>(e.getActiveEffects().size());
				for (MobEffectInstance m : e.getActiveEffects()) fx.add(new MobEffectInstance(m));
			}
			Vec3 v = e.getDeltaMovement();
			return new Frame(t, e.getX(), e.getY(), e.getZ(), v.x, v.y, v.z, e.getYRot(), e.getXRot(), e.getYHeadRot(), e.getHealth(),
					e.getRemainingFireTicks(), fx);
		}
	}

	private static final class Loop {
		final UUID owner;
		final ResourceKey<Level> level;
		final long start, end;
		final int buffer;
		final List<UUID> anchors = new ArrayList<>();
		/** Every creature recorded, oldest frame first. */
		final Map<UUID, ArrayDeque<Frame>> tracks = new HashMap<>();
		/** Death was cancelled: the rewind runs next tick (until then nothing hurts the walker). */
		boolean saved;

		Loop(UUID owner, ResourceKey<Level> level, long start, long end, int buffer) {
			this.owner = owner;
			this.level = level;
			this.start = start;
			this.end = end;
			this.buffer = buffer;
		}
	}

	private static final Map<UUID, Loop> LOOPS = new HashMap<>();
	/** Most creatures one loop records (the nearest win). */
	private static final int MAX_TRACKED = 96;

	private static final DustParticleOptions GHOST = new DustParticleOptions(new Vector3f(0.80f, 0.82f, 0.88f), 1.1f);
	private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1f, 0.42f, 0.13f), 1.0f);
	private static final DustParticleOptions BRASS = new DustParticleOptions(new Vector3f(0.96f, 0.84f, 0.54f), 1.3f);

	static double v(String k) { return Fate.v(k); }
	static int ti(String k) { return Fate.ti(k); }

	// ---------------------------------------------------------------- life cycle

	public static void init() {
		PayloadTypeRegistry.playS2C().register(LoopFxS2C.TYPE, LoopFxS2C.CODEC);
		ServerTickEvents.END_SERVER_TICK.register(BombLoop::tick);
		// death is cancelled once while a loop runs (registered in Skills.init, before ServerEvents: it comes before Druid's cocoon and
		// the lich veil, which then stay for a later death)
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> !(e instanceof ServerPlayer p && saveFromDeath(p, src)));
		// the one tick between the cancelled death and the rewind: nothing hurts the walker
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !(e instanceof ServerPlayer p && pending(p) && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)));
		// a loop lost to a real death (/kill, the void) or a logout still costs its cooldown
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> { if (e instanceof ServerPlayer p && LOOPS.remove(p.getUUID()) != null) cooldown(p, p.serverLevel().getGameTime()); });
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> { if (LOOPS.remove(h.player.getUUID()) != null) cooldown(h.player, h.player.serverLevel().getGameTime()); });
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> { Loop l = LOOPS.get(p.getUUID()); if (l != null) end(p, l, false); });
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> LOOPS.clear());
	}

	/** A loop of this walker is running (the HUD, the demos). */
	public static boolean active(ServerPlayer p) { return LOOPS.containsKey(p.getUUID()); }

	/** MagicServer.cast: the second press of a running loop is free (no cost, no cooldown check): it is the rewind. */
	public static boolean free(ServerPlayer p, String skill) {
		if (!ID.equals(skill)) return false;
		Loop l = LOOPS.get(p.getUUID());
		return l != null && !l.saved;
	}

	private static boolean pending(ServerPlayer p) {
		Loop l = LOOPS.get(p.getUUID());
		return l != null && l.saved;
	}

	// ---------------------------------------------------------------- cast

	/** The skill: start a loop on the creature in sight, or (running) rewind it. */
	public static boolean cast(ServerPlayer p, MagicData d, float power) {
		Loop running = LOOPS.get(p.getUUID());
		if (running != null) {
			if (running.saved) return false;
			rewind(p, running, false);
			return true; // free (see free): nothing is paid, the pose plays
		}
		ServerLevel l = p.serverLevel();
		LivingEntity a = Targeting.lookEntity(p, v("fate_loop_range"));
		if (a == null || a == p) {
			MagicServer.tell(p, "msg.maxi.fate.no_target");
			return false;
		}
		boolean clock = d.unlocked.contains("fate_clock");
		long now = l.getGameTime();
		Loop loop = new Loop(p.getUUID(), l.dimension(), now, now + ti("fate_loop_ticks"),
				ti(clock ? "fate_loop_buffer_ticks_clock" : "fate_loop_buffer_ticks"));
		loop.anchors.add(a.getUUID());
		LivingEntity b = clock ? secondAnchor(p, l, a) : null;
		if (b != null) loop.anchors.add(b.getUUID());
		LOOPS.put(p.getUUID(), loop);
		record(l, p, loop, now);

		// your raised hand flares and a spark line touches the anchor (Totenuhr: then the second one)
		Vec3 rh = FateSkills.raisedHand(p);
		FateSkills.handFlash(l, rh, 0.7f);
		FateSkills.touchFx(l, rh, FateSkills.mid(a), FateSkills.ring(a));
		anchorFx(l, a);
		if (b != null) Scheduler.after(18, () -> {
			if (!p.isAlive() || !b.isAlive() || LOOPS.get(p.getUUID()) != loop) return;
			FateSkills.touch(p, b, false);
			anchorFx(l, b);
		});
		// the slot looks ready again while the loop runs (the second press is the rewind); the cooldown starts when it is over
		UUID id = p.getUUID();
		Scheduler.after(1, () -> {
			ServerPlayer o = p.server.getPlayerList().getPlayer(id);
			if (o == null || LOOPS.get(id) != loop) return;
			MagicData od = MagicState.get(o);
			od.cooldowns.remove(ID);
			od.dirty = true;
		});
		Vec3 c = p.position().add(0, 1, 0);
		Sfx.play(l, c, ModSounds.BOMB_LOOP, 1.0f, 1.25f);
		l.playSound(null, c.x, c.y, c.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.6f, 1.6f);
		Fx.ring(l, p.position().add(0, 0.1, 0), 1.6, 0xFFB45A, 24, 0.22f, 0.06);
		Fx.send(l, ParticleTypes.REVERSE_PORTAL, c, 18, 0.5, 0.05);
		ServerPlayNetworking.send(p, new LoopFxS2C(OP_START, 10));
		return true;
	}

	/** Totenuhr's second anchor: the nearest other creature within 12 blocks of the first (foes first). */
	private static LivingEntity secondAnchor(ServerPlayer p, ServerLevel l, LivingEntity a) {
		List<LivingEntity> near = l.getEntitiesOfClass(LivingEntity.class, a.getBoundingBox().inflate(12),
				x -> x != a && x != p && x.isAlive() && !x.isSpectator() && !(x instanceof ArmorStand) && SpellDamage.canHit(p, x) && !SpellDamage.ally(p, x));
		near.sort(Comparator.comparingDouble((LivingEntity x) -> x instanceof Enemy ? 0 : 1).thenComparingDouble(x -> x.distanceToSqr(a)));
		return near.isEmpty() ? null : near.get(0);
	}

	// ---------------------------------------------------------------- recording

	private static void tick(MinecraftServer server) {
		if (LOOPS.isEmpty()) return;
		for (Loop loop : new ArrayList<>(LOOPS.values())) {
			ServerPlayer p = server.getPlayerList().getPlayer(loop.owner);
			if (p == null) { LOOPS.remove(loop.owner); continue; }
			if (loop.saved) continue; // the rewind is on its way
			ServerLevel l = p.serverLevel();
			if (!p.isAlive() || p.isSpectator() || l.dimension() != loop.level || !MagicState.get(p).has(PathType.FATE)) { end(p, loop, false); continue; }
			long now = l.getGameTime();
			if (now >= loop.end || now < loop.start) { end(p, loop, true); continue; }
			record(l, p, loop, now);
			if ((now - loop.start) % 3 == 0) ghosts(l, p, loop, now);
			if ((now - loop.start) % 10 == 0) for (UUID id : loop.anchors) if (l.getEntity(id) instanceof LivingEntity a && a.isAlive()) clockFx(l, p, a, now - loop.start);
			// a quiet clock ticks for the walker, faster in the last five seconds
			long left = loop.end - now;
			if ((now - loop.start) % (left <= 100 ? 10 : 20) == 0)
				p.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.35f, left <= 100 ? 1.9f : 1.5f);
			// the action bar counts down (and says how to close the loop)
			if ((now - loop.start) % 20 == 0)
				p.displayClientMessage(net.minecraft.network.chat.Component.translatable("msg.maxi.fate.loop", (left + 19) / 20).withColor(PathType.FATE.color), true);
		}
	}

	/** One frame of every creature round the walker; frames older than the buffer fall out. */
	private static void record(ServerLevel l, ServerPlayer p, Loop loop, long now) {
		double r = v("fate_loop_radius");
		List<LivingEntity> near = l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
				x -> x.isAlive() && !x.isSpectator() && !(x instanceof ArmorStand) && x.distanceToSqr(p) <= r * r);
		if (near.size() > MAX_TRACKED) {
			near.sort(Comparator.comparingDouble(x -> x.distanceToSqr(p)));
			near = near.subList(0, MAX_TRACKED);
		}
		if (!near.contains(p)) near.add(p);
		for (LivingEntity e : near) {
			ArrayDeque<Frame> q = loop.tracks.get(e.getUUID());
			if (q == null) {
				if (loop.tracks.size() >= MAX_TRACKED * 2) continue;
				q = new ArrayDeque<>();
				loop.tracks.put(e.getUUID(), q);
			}
			q.addLast(Frame.of(now, e));
		}
		long oldest = now - loop.buffer;
		loop.tracks.values().removeIf(q -> {
			while (!q.isEmpty() && q.peekFirst().t() < oldest) q.removeFirst();
			return q.isEmpty();
		});
	}

	/** The frame a track jumps back to: the oldest one kept. */
	private static Frame back(ArrayDeque<Frame> q) { return q == null ? null : q.peekFirst(); }

	/** For the walker only: a pale ghost where they and each anchor will land when the loop closes. */
	private static void ghosts(ServerLevel l, ServerPlayer p, Loop loop, long now) {
		ghost(l, p, back(loop.tracks.get(p.getUUID())), p.getBbHeight());
		for (UUID id : loop.anchors) {
			if (l.getEntity(id) instanceof LivingEntity a && a.isAlive()) ghost(l, p, back(loop.tracks.get(id)), a.getBbHeight());
		}
	}

	private static void ghost(ServerLevel l, ServerPlayer viewer, Frame f, float height) {
		if (f == null) return;
		for (int i = 0; i < 3; i++) {
			double y = f.y() + height * (0.15 + i * 0.35);
			l.sendParticles(viewer, GHOST, true, f.x(), y, f.z(), 1, 0.12, 0.08, 0.12, 0);
		}
	}

	/** For the walker only: a slow ember clock over an anchor, its one brass hand turning backwards. */
	private static void clockFx(ServerLevel l, ServerPlayer viewer, LivingEntity a, long age) {
		double r = a.getBbWidth() * 0.5 + 0.55;
		Vec3 c = a.position().add(0, a.getBbHeight() + 0.35, 0);
		for (int i = 0; i < 12; i++) {
			double ang = i * Mth.TWO_PI / 12;
			l.sendParticles(viewer, EMBER, true, c.x + Math.cos(ang) * r, c.y, c.z + Math.sin(ang) * r, 1, 0, 0, 0, 0);
		}
		double hand = -age * 0.12;
		for (int i = 1; i <= 3; i++) {
			double k = r * i / 3.5;
			l.sendParticles(viewer, BRASS, true, c.x + Math.cos(hand) * k, c.y, c.z + Math.sin(hand) * k, 1, 0, 0, 0, 0);
		}
	}

	/** The touch that makes an anchor: a brass ring round it, reverse portal sparks, a soft bell. */
	private static void anchorFx(ServerLevel l, LivingEntity a) {
		Vec3 c = a.position().add(0, a.getBbHeight() * 0.5, 0);
		Fx.ring(l, a.position().add(0, 0.1, 0), a.getBbWidth() * 0.5 + 0.8, 0xF4D68A, 20, 0.2f, 0.04);
		Fx.send(l, ParticleTypes.REVERSE_PORTAL, c, 14, 0.4, 0.04);
		Fx.send(l, ParticleTypes.ELECTRIC_SPARK, c, 6, 0.3, 0.08);
		Sfx.play(l, c, ModSounds.BOMB_MARK, 0.8f, 0.7f);
	}

	// ---------------------------------------------------------------- the end of a loop

	/** Death was about to take the walker: cancel it (once) and rewind next tick. */
	private static boolean saveFromDeath(ServerPlayer p, DamageSource src) {
		Loop loop = LOOPS.get(p.getUUID());
		if (loop == null || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || p.serverLevel().dimension() != loop.level) return false;
		p.setHealth(1f);
		if (!loop.saved) {
			loop.saved = true;
			UUID id = p.getUUID();
			Scheduler.after(1, () -> {
				ServerPlayer o = p.server.getPlayerList().getPlayer(id);
				if (o != null && LOOPS.get(id) == loop) rewind(o, loop, true);
				else LOOPS.remove(id, loop);
			});
		}
		return true;
	}

	/** Everything recorded jumps back to its oldest frame; then the marks and the anchors go off. */
	static void rewind(ServerPlayer p, Loop loop, boolean died) {
		LOOPS.remove(p.getUUID(), loop);
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		if (l.dimension() != loop.level) { cooldown(p, now); return; }
		Vec3 before = p.position().add(0, 1, 0);
		Sfx.play(l, before, ModSounds.BOMB_LOOP, 1.4f, 0.7f);
		List<ServerPlayer> caught = new ArrayList<>();
		for (Map.Entry<UUID, ArrayDeque<Frame>> en : loop.tracks.entrySet()) {
			Frame f = back(en.getValue());
			if (f == null) continue;
			Entity e = l.getEntity(en.getKey());
			if (!(e instanceof LivingEntity le) || le.isRemoved()) continue;
			if (le != p && !le.isAlive()) continue; // the dead stay dead; only the walker comes back
			Vec3 from = le.position().add(0, le.getBbHeight() * 0.5, 0);
			apply(l, le, f, died && le == p);
			Vec3 to = le.position().add(0, le.getBbHeight() * 0.5, 0);
			trail(l, from, to);
			if (le instanceof ServerPlayer sp && sp != p) caught.add(sp);
		}
		Vec3 after = p.position().add(0, 1, 0);
		Sfx.play(l, after, ModSounds.BOMB_LOOP, 1.4f, 0.6f);
		l.playSound(null, after.x, after.y, after.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.5f);
		l.playSound(null, after.x, after.y, after.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0f, 0.8f);
		Fx.ring(l, p.position().add(0, 0.1, 0), 2.2, 0xC9CED8, 32, 0.3f, 0.12);
		Fx.ring(l, p.position().add(0, 0.9, 0), 1.6, 0xFF8A3A, 24, 0.25f, 0.08);
		ServerPlayNetworking.send(p, new LoopFxS2C(OP_REWIND, 24));
		for (ServerPlayer sp : caught) ServerPlayNetworking.send(sp, new LoopFxS2C(OP_CAUGHT, 14));

		cooldown(p, now);
		// your hand goes up and flares (back from death the pose plays here; a press plays it through the cast)
		if (died) com.maxi.net.Net.pose(p, com.maxi.magic.Pose.RAISE.ordinal(), 14, ID);
		FateSkills.handFlash(l, FateSkills.raisedHand(p), 0.9f);

		// then everything that is marked goes off, nearest first, and every anchor last
		List<BombMarks.Mark> marks = new ArrayList<>();
		for (BombMarks.Mark m : BombMarks.all(p)) if (m.level == l.dimension() && m.pos(l) != null) marks.add(m);
		Vec3 me = p.position();
		marks.sort(Comparator.comparingDouble(m -> m.pos(l).distanceToSqr(me)));
		UUID id = p.getUUID();
		int gap = 3, t = 10;
		for (BombMarks.Mark m : marks) {
			BombMarks.later(p.server, t, () -> {
				ServerPlayer o = p.server.getPlayerList().getPlayer(id);
				if (o != null && o.isAlive() && BombMarks.has(o, m)) BombMarks.detonate(o, m);
			});
			t += gap;
		}
		for (UUID aid : loop.anchors) {
			BombMarks.later(p.server, t, () -> {
				ServerPlayer o = p.server.getPlayerList().getPlayer(id);
				if (o == null || !o.isAlive() || o.serverLevel() != l) return;
				if (!(l.getEntity(aid) instanceof LivingEntity a) || !a.isAlive()) return;
				Vec3 at = a.position().add(0, a.getBbHeight() * 0.5, 0);
				BombBlast.explode(o, l, at, (float) v("fate_mark_radius"), (float) v("fate_mark_damage"), BombBlast.Kind.NORMAL, a, false);
			});
			t += gap;
		}
	}

	/** One creature back to its frame. revive: the walker whose death was cancelled (health at least the frame's). */
	private static void apply(ServerLevel l, LivingEntity e, Frame f, boolean revive) {
		e.teleportTo(l, f.x(), f.y(), f.z(), Set.of(), f.yRot(), f.xRot());
		e.setYHeadRot(f.head());
		e.setDeltaMovement(f.vx(), f.vy(), f.vz());
		e.hurtMarked = true;
		e.fallDistance = 0;
		e.setHealth(Mth.clamp(f.health(), 1f, e.getMaxHealth()));
		if (f.fire() > 0) e.setRemainingFireTicks(f.fire());
		else e.clearFire();
		e.removeAllEffects();
		for (MobEffectInstance m : f.effects()) e.addEffect(new MobEffectInstance(m));
		if (e instanceof Mob m) m.getNavigation().stop();
		if (revive) e.invulnerableTime = 20;
	}

	/** A grey thread from where a creature was to where the loop put it, reverse portal sparks at both ends. */
	private static void trail(ServerLevel l, Vec3 from, Vec3 to) {
		Fx.send(l, ParticleTypes.REVERSE_PORTAL, from, 10, 0.3, 0.05);
		Fx.send(l, Fx.opt(ModParticles.GLOW, 0xC9CED8, 0.18f, 14, 0f), to, 6, 0.3, 0.02);
		double len = from.distanceTo(to);
		if (len < 0.5 || len > 64) return;
		int n = Math.min(24, (int) (len * 1.5));
		for (int i = 0; i <= n; i++) {
			Vec3 at = from.lerp(to, i / (double) n);
			Fx.send(l, Fx.opt(ModParticles.GLOW, i % 3 == 0 ? 0xFF8A3A : 0xC9CED8, 0.12f, 8 + i / 2, 0f), at, 1, 0.03, 0);
		}
	}

	/** The loop is over without a rewind (it ran out, the world changed, the path was dropped): a fizzle, the cooldown. */
	private static void end(ServerPlayer p, Loop loop, boolean ranOut) {
		LOOPS.remove(p.getUUID(), loop);
		ServerLevel l = p.serverLevel();
		cooldown(p, l.getGameTime());
		if (!ranOut) return;
		Vec3 c = p.position().add(0, 1, 0);
		l.playSound(null, c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 0.8f);
		l.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.5f, 1.4f);
		Fx.send(l, ParticleTypes.SMOKE, c, 12, 0.4, 0.02);
	}

	/** The long cooldown, from now (Kurze Lunte applies). */
	private static void cooldown(ServerPlayer p, long now) {
		var s = Skills.get(ID);
		if (s == null) return;
		MagicData d = MagicState.get(p);
		int cd = FatePassives.cooldown(p, PathType.FATE, Config.cooldown(s));
		if (cd > 0) d.cooldowns.put(ID, now + cd);
		d.dirty = true;
	}

	/** Dev: forget every loop (the demo stage). */
	public static void clear(ServerPlayer p) { LOOPS.remove(p.getUUID()); }
}
