package com.maxi.paths.time;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Real time zones for the Time path. A zone is a sphere (or one entity, for Stasis) with a rate: 0 = stopped, 0 < rate < 1 = slow.
 * What is inside does not get its tick at all (stopped) or only the ticks its rate allows (an accumulator per entity, so it averages
 * exactly the rate): AI, fuses, arrows, burning, animations, block entities all stop or crawl because their tick does. Nothing is
 * written to the entity (no NoAI, no NoGravity, no tag), so there is nothing to give back after a zone, an unload or a server stop.
 * <p>
 * Server side: {@link #SERVER}, read by the mixins ServerLevelTimeMixin (entities) and LevelTimeMixin (block entities).
 * Client side: {@link #CLIENT}, a copy kept by client TimeZonesClient from {@link Net.TimeZonesS2C}, read by the same rules in
 * ClientLevelTimeMixin, ParticleEngineMixin and the renderer (a stopped entity is drawn at partial tick 1, a slow one with the partial
 * tick stretched over its tick interval). Both lists are empty almost always: every query starts with an emptiness check.
 * <p>
 * Hits on a stopped creature are stored (multiplied: 1.0 for Time Stop, the stasis multiplier for Stasis) and dealt in one blow when it
 * is let go; knock-back adds up in its delta movement, which it does not use up while it does not tick.
 */
public final class TimeZones {
	private TimeZones() {}

	public static final class Zone {
		public final int id;
		public final Level level;
		/** Centre; moves with the followed entity (follow) or with the single entity. */
		public double x, y, z;
		/** Sphere radius; single zones have 0 and test the entity id instead. */
		public final double radius, r2;
		public final float rate;
		/** Game time the zone ends. */
		public long end;
		/** Entity ids: the exempt caster, the entity the centre follows, the one entity of a single zone (-1 = none). */
		public final int caster, follow, single;
		// server only
		final Entity owner;
		final float storeMult;
		final boolean stasis;
		final Set<UUID> known = new HashSet<>();

		public Zone(int id, Level level, double x, double y, double z, double radius, float rate, long end, int caster, int follow, int single,
					Entity owner, float storeMult, boolean stasis) {
			this.id = id; this.level = level;
			this.x = x; this.y = y; this.z = z;
			this.radius = radius; this.r2 = radius * radius;
			this.rate = rate; this.end = end;
			this.caster = caster; this.follow = follow; this.single = single;
			this.owner = owner; this.storeMult = storeMult; this.stasis = stasis;
		}
	}

	public static final List<Zone> SERVER = new ArrayList<>();
	public static final List<Zone> CLIENT = new ArrayList<>();
	private static int nextId = 1;

	/** Damage a stopped creature has taken and what was done to it, until it is let go. */
	private static final class Stored {
		float damage;
		int hits;
		boolean stasis, pushed;
		Entity owner;
	}

	private static final Map<Entity, Stored> STORED = new IdentityHashMap<>();
	private static final Map<UUID, Vec3> HOLD = new HashMap<>();
	private static final Long2FloatOpenHashMap SERVER_BLOCK_ACC = new Long2FloatOpenHashMap(), CLIENT_BLOCK_ACC = new Long2FloatOpenHashMap();

	// ---------------------------------------------------------------- the rule (both sides)

	private static boolean carries(Entity b, int id) {
		if (b.getId() == id) return true;
		if (b.isVehicle()) for (Entity p : b.getPassengers()) if (carries(p, id)) return true;
		return false;
	}

	/** The caster is exempt, and what carries them. Their projectiles are exempt from slow zones; in a stop they fly on for 3 ticks, then hang. */
	private static boolean exempt(Zone z, Entity e, Entity b) {
		if (z.single >= 0 || z.caster < 0) return false;
		if (carries(b, z.caster)) return true;
		if (e instanceof Projectile pr) {
			Entity o = pr.getOwner();
			if (o != null && o.getId() == z.caster) return z.rate > 0f || pr.tickCount < 3; // tickCount is still the old value when the tick is asked for: 3 ticks of flight
		}
		return false;
	}

	/** The zone that rules this entity (the slowest), or null. A rider follows what it rides. */
	private static Zone find(List<Zone> zs, Entity e) {
		Entity b = e instanceof Player ? e : e.getRootVehicle();
		Level lv = b.level();
		double bx = b.getX(), by = b.getY(), bz = b.getZ();
		int eid = e.getId(), bid = b.getId();
		Zone best = null;
		float rate = 1f;
		for (int i = 0, n = zs.size(); i < n; i++) {
			Zone z = zs.get(i);
			if (z.rate >= rate || z.level != lv) continue;
			if (z.single >= 0) {
				if (z.single != eid && z.single != bid) continue;
			} else {
				double dx = bx - z.x, dy = by - z.y, dz = bz - z.z;
				if (dx * dx + dy * dy + dz * dz > z.r2) continue;
			}
			if (exempt(z, e, b)) continue;
			best = z;
			rate = z.rate;
		}
		return best;
	}

	/** The rate of time an entity lives in: 1 = normal, 0 = stopped. Creative and spectating players are outside time magic. */
	public static float rate(Entity e) {
		List<Zone> zs = e.level().isClientSide ? CLIENT : SERVER;
		if (zs.isEmpty() || e instanceof TimeFxEntity) return 1f;
		if (e instanceof Player p && (p.isSpectator() || p.isCreative())) return 1f;
		Zone z = find(zs, e);
		return z == null ? 1f : z.rate;
	}

	public static boolean stopped(Entity e) { return rate(e) <= 0f; }

	/** The rate at a bare point, for particles and block entities (sphere zones only; nobody is exempt). */
	public static float rateAt(List<Zone> zs, double x, double y, double z) {
		float rate = 1f;
		for (int i = 0, n = zs.size(); i < n; i++) {
			Zone zn = zs.get(i);
			if (zn.rate >= rate || zn.single >= 0) continue;
			double dx = x - zn.x, dy = y - zn.y, dz = z - zn.z;
			if (dx * dx + dy * dy + dz * dz <= zn.r2) rate = zn.rate;
		}
		return rate;
	}

	/**
	 * Does this entity get its tick now? Entities in a stopped zone never do, in a slow zone every 1/rate ticks (accumulator). Players
	 * always tick (their ticks are driven by the client; a stopped player is held in place instead), and so do the time effects.
	 */
	public static boolean shouldTick(Entity e) {
		List<Zone> zs = e.level().isClientSide ? CLIENT : SERVER;
		if (zs.isEmpty() || e instanceof Player || e instanceof TimeFxEntity) return true;
		Zone z = find(zs, e);
		TimeAccess a = (TimeAccess) e;
		if (z == null) { a.maxi$acc(0f); a.maxi$since(0); return true; }
		float r = z.rate;
		if (r <= 0f) return false;
		float acc = a.maxi$acc() + r;
		if (acc >= 1f) {
			acc -= 1f;
			a.maxi$acc(acc);
			a.maxi$since(0);
			a.maxi$interval(Math.max(1, (int) Math.ceil((1f - acc) / r - 1e-4)));
			return true;
		}
		a.maxi$acc(acc);
		a.maxi$since(a.maxi$since() + 1);
		return false;
	}

	/** A passenger is ticked with its vehicle; it only misses that when it is held alone (a Stasis on the rider). */
	public static boolean passengerHeld(Entity passenger) {
		List<Zone> zs = passenger.level().isClientSide ? CLIENT : SERVER;
		if (zs.isEmpty() || passenger instanceof Player || passenger instanceof TimeFxEntity) return false;
		Zone z = find(zs, passenger);
		return z != null && z.rate <= 0f && z.single >= 0;
	}

	/** The partial tick to draw an entity with. Stopped: 1, so body, limbs and position hold exactly where its last tick left them. Slow: stretched over its tick interval. */
	public static float renderPartial(Entity e, float pt) {
		if (CLIENT.isEmpty() || e instanceof Player || e instanceof TimeFxEntity) return pt;
		Zone z = find(CLIENT, e);
		if (z == null) return pt;
		if (z.rate <= 0f) return 1f;
		TimeAccess a = (TimeAccess) e;
		int iv = a.maxi$interval();
		if (iv <= 0) iv = Math.max(1, Math.round(1f / z.rate));
		return Math.min(1f, (a.maxi$since() + pt) / iv);
	}

	/** Block entities (furnaces, hoppers, brewing stands, spawners, campfires, bells, chests) run at the rate of the sphere they stand in. */
	public static boolean skipBlock(Level lv, BlockPos pos) {
		boolean client = lv.isClientSide;
		List<Zone> zs = client ? CLIENT : SERVER;
		if (zs.isEmpty()) return false;
		float r = rateAt(zs, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
		if (r >= 1f) return false;
		if (r <= 0f) return true;
		Long2FloatOpenHashMap accs = client ? CLIENT_BLOCK_ACC : SERVER_BLOCK_ACC;
		long k = pos.asLong();
		float acc = accs.get(k) + r;
		if (acc >= 1f) { accs.put(k, acc - 1f); return false; }
		accs.put(k, acc);
		return true;
	}

	// ---------------------------------------------------------------- zones (server)

	/** A sphere of changed time. follow = the centre travels with the caster. */
	public static Zone sphere(ServerLevel l, Vec3 c, double radius, float rate, int ticks, Entity caster, boolean follow, float storeMult) {
		Zone z = new Zone(nextId++, l, c.x, c.y, c.z, radius, rate, l.getGameTime() + ticks, caster == null ? -1 : caster.getId(),
				follow && caster != null ? caster.getId() : -1, -1, caster, storeMult, false);
		SERVER.add(z);
		sync(z, l, true);
		return z;
	}

	/** One entity held alone in changed time (Stasis; the statues of the mirror bloom). A second hold on it only lengthens the first. */
	public static Zone single(ServerLevel l, Entity e, float rate, int ticks, Entity caster, boolean stasis, float storeMult) {
		long end = l.getGameTime() + ticks;
		for (Zone z : SERVER) if (z.single == e.getId() && z.level == l && z.rate == rate) {
			if (end > z.end) { z.end = end; sync(z, l, true); }
			return z;
		}
		Zone z = new Zone(nextId++, l, e.getX(), e.getY(), e.getZ(), 0, rate, end, caster == null ? -1 : caster.getId(), -1, e.getId(), caster, storeMult, stasis);
		SERVER.add(z);
		sync(z, l, true);
		return z;
	}

	private static final double NEAR = 96, FAR = 120;

	private static void send(ServerPlayer p, Zone z, boolean remove) {
		if (!ServerPlayNetworking.canSend(p, Net.TimeZonesS2C.TYPE)) return;
		ServerPlayNetworking.send(p, new Net.TimeZonesS2C(z.id, remove, z.x, z.y, z.z, (float) z.radius, z.rate, z.end, z.caster, z.follow, z.single));
	}

	/** Tells the players who can feel the zone (96 blocks, plus its radius) about it, and the ones who walked away that it is gone. */
	private static void sync(Zone z, ServerLevel l, boolean force) {
		for (ServerPlayer p : l.players()) {
			double d = Math.sqrt(p.distanceToSqr(z.x, z.y, z.z));
			if (d <= NEAR + z.radius) {
				boolean fresh = z.known.add(p.getUUID());
				if (fresh || force) send(p, z, false);
			} else if (d > FAR + z.radius && z.known.remove(p.getUUID())) send(p, z, true);
		}
	}

	/** A player left the world, died or changed dimension: their client lost its copy of the zones, so tell it again. */
	public static void forget(ServerPlayer p) {
		for (Zone z : SERVER) z.known.remove(p.getUUID());
		HOLD.remove(p.getUUID());
	}

	// ---------------------------------------------------------------- hits on stopped things

	/** A blow on a stopped creature is stored, not dealt (returns true when it was). Its knock-back is added to its motion, which it keeps until it moves again. */
	public static boolean absorb(LivingEntity e, DamageSource src, float amount) {
		if (SERVER.isEmpty() || e.level().isClientSide || amount <= 0f || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		if (e instanceof Player p && (p.isSpectator() || p.isCreative())) return false;
		Zone z = find(SERVER, e);
		if (z == null || z.rate > 0f || !(e.level() instanceof ServerLevel l)) return false;
		Stored s = STORED.computeIfAbsent(e, k -> new Stored());
		s.damage += amount * z.storeMult;
		s.hits++;
		s.stasis |= z.stasis;
		if (s.owner == null) s.owner = z.owner;
		if (!(e instanceof Player)) {
			knock(e, src);
			s.pushed = true;
		}
		Vec3 mid = e.position().add(0, e.getBbHeight() * 0.5, 0);
		Fx.send(l, Fx.opt(ModParticles.TIME_CRACKLE, PathType.TIME.color, 1.1f, 12, 0), mid, 4, e.getBbWidth() * 0.4, 0.02);
		l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, Math.min(2f, 1.1f + s.hits * 0.1f));
		return true;
	}

	private static void knock(LivingEntity e, DamageSource src) {
		Vec3 from = src.getSourcePosition();
		if (from == null) return;
		double res = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		if (res <= 0) return;
		double dx = e.getX() - from.x, dz = e.getZ() - from.z, len = Math.sqrt(dx * dx + dz * dz);
		if (len < 1e-3) return;
		Vec3 v = e.getDeltaMovement();
		double nx = v.x + dx / len * 0.4 * res, nz = v.z + dz / len * 0.4 * res;
		double h = Math.sqrt(nx * nx + nz * nz);
		if (h > 3.0) { nx *= 3.0 / h; nz *= 3.0 / h; }
		e.setDeltaMovement(nx, Math.min(0.6, v.y + 0.12), nz);
		e.hasImpulse = true;
		e.hurtMarked = true;
	}

	/** The stored blow lands, all at once. */
	private static void release(Entity e, Stored s, boolean fx) {
		if (s.pushed) e.hurtMarked = true;
		if (!(e instanceof LivingEntity le) || !(e.level() instanceof ServerLevel l) || !le.isAlive()) return;
		if (s.damage > 0) SpellDamage.hurt(le, s.owner, s.owner, PathType.TIME, s.damage);
		if (!fx || s.damage <= 0) return;
		Vec3 mid = e.position().add(0, e.getBbHeight() * 0.5, 0);
		Fx.burst(l, mid, PathType.TIME.color, 20, 0.5, 0.4f);
		TimeFx.send(l, TimeFx.SHATTER, mid, s.stasis ? 1f : 0.7f);
		l.playSound(null, e.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, s.stasis ? 1.5f : 1f, 0.6f);
		l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, s.stasis ? 1.5f : 1.1f, 0.8f);
	}

	// ---------------------------------------------------------------- the server tick

	public static void tickServer(MinecraftServer server) {
		if (SERVER.isEmpty() && STORED.isEmpty() && HOLD.isEmpty()) return;
		for (int i = SERVER.size() - 1; i >= 0; i--) {
			Zone z = SERVER.get(i);
			ServerLevel l = (ServerLevel) z.level;
			long now = l.getGameTime();
			boolean over = now >= z.end;
			if (z.follow >= 0) {
				Entity f = l.getEntity(z.follow);
				if (f == null || f.isRemoved()) over = true;
				else { z.x = f.getX(); z.y = f.getY(); z.z = f.getZ(); }
			}
			if (z.single >= 0) {
				Entity s = l.getEntity(z.single);
				if (s == null || s.isRemoved()) over = true;
				else { z.x = s.getX(); z.y = s.getY(); z.z = s.getZ(); }
			}
			if (over) {
				SERVER.remove(i);
				endZone(z, l);
				continue;
			}
			if (now % 10 == 0) sync(z, l, false);
			if (z.rate <= 0f ? now % 8 == 0 : now % 6 == 0) effects(z, l);
		}
		if (SERVER.isEmpty()) { SERVER_BLOCK_ACC.clear(); }
		releaseStored();
		holdPlayers(server);
	}

	private static void endZone(Zone z, ServerLevel l) {
		for (UUID id : z.known) {
			ServerPlayer p = l.getServer().getPlayerList().getPlayer(id);
			if (p != null) send(p, z, true);
		}
		z.known.clear();
		if (z.stasis && z.single >= 0) {
			Entity e = l.getEntity(z.single);
			Stored s = e == null ? null : STORED.get(e);
			// nothing stored: the crystal still breaks open
			if (e != null && !e.isRemoved() && (s == null || s.damage <= 0)) {
				TimeFx.send(l, TimeFx.SHATTER, e.position().add(0, e.getBbHeight() * 0.5, 0), 0.6f);
				l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.2f, 1.1f);
			}
		}
	}

	/** The look of changed time: frozen things crackle, slowed things shed faint periwinkle shards so you can see who is caught. */
	private static void effects(Zone z, ServerLevel l) {
		List<Entity> in = new ArrayList<>();
		if (z.single >= 0) {
			Entity e = l.getEntity(z.single);
			if (e != null) in.add(e);
		} else {
			AABB box = new AABB(z.x - z.radius, z.y - z.radius, z.z - z.radius, z.x + z.radius, z.y + z.radius, z.z + z.radius);
			in = l.getEntities((Entity) null, box, e -> !(e instanceof TimeFxEntity) && (e instanceof LivingEntity || e instanceof Projectile)
					&& e.distanceToSqr(z.x, z.y, z.z) <= z.r2);
		}
		int n = 0;
		for (Entity e : in) {
			if (n >= 24) break;
			if (rate(e) != z.rate) continue; // the caster, or ruled by a slower zone
			n++;
			Vec3 mid = e.position().add(0, e.getBbHeight() * (z.rate <= 0f ? 0.5 : 0.6), 0);
			if (z.rate <= 0f) Fx.send(l, Fx.opt(ModParticles.TIME_CRACKLE, PathType.TIME.color, 1.0f, 10, 0), mid, 2, e.getBbWidth() * 0.6, 0);
			else Fx.send(l, Fx.opt(ModParticles.TIME_SHARD, 0xC2CEFF, 0.9f, 18, -0.01f), mid, 1, e.getBbWidth() * 0.5, 0);
		}
	}

	/** Whatever is no longer held lets its stored blows land. */
	private static void releaseStored() {
		if (STORED.isEmpty()) return;
		List<Map.Entry<Entity, Stored>> out = null;
		for (Iterator<Map.Entry<Entity, Stored>> it = STORED.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<Entity, Stored> en = it.next();
			Entity e = en.getKey();
			if (e.isRemoved()) { it.remove(); continue; }
			if (rate(e) > 0f) {
				if (out == null) out = new ArrayList<>();
				out.add(Map.entry(e, en.getValue()));
				it.remove();
			}
		}
		if (out != null) for (Map.Entry<Entity, Stored> en : out) release(en.getKey(), en.getValue(), true);
	}

	/** A stopped player cannot move (their movement is driven by their client): back to where time caught them, every tick. */
	private static void holdPlayers(MinecraftServer server) {
		if (SERVER.isEmpty() && HOLD.isEmpty()) return;
		boolean any = false;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (SERVER.isEmpty() || p.isPassenger() || rate(p) > 0f) { HOLD.remove(p.getUUID()); continue; }
			any = true;
			Vec3 h = HOLD.computeIfAbsent(p.getUUID(), k -> p.position());
			p.fallDistance = 0;
			p.setDeltaMovement(Vec3.ZERO);
			if (p.position().distanceToSqr(h) > 1e-4) p.teleportTo(h.x, h.y, h.z);
		}
		if (!any) HOLD.clear();
	}

	/** Ends every zone of a level at once (the dev demos start from a still world). */
	public static void endAll(ServerLevel l) {
		for (int i = SERVER.size() - 1; i >= 0; i--) {
			Zone z = SERVER.get(i);
			if (z.level == l) { SERVER.remove(i); endZone(z, l); }
		}
	}

	/** Server stopping: everything is let go (stored blows land), nothing is left on any entity. */
	public static void clear() {
		SERVER.clear();
		for (Map.Entry<Entity, Stored> en : new ArrayList<>(STORED.entrySet())) if (!en.getKey().isRemoved()) release(en.getKey(), en.getValue(), false);
		STORED.clear();
		HOLD.clear();
		SERVER_BLOCK_ACC.clear();
	}

	// ---------------------------------------------------------------- stopped players cannot strike or use

	private static boolean held(Player p, Level level) {
		return !level.isClientSide && !SERVER.isEmpty() && rate(p) <= 0f;
	}

	/** Fabric callbacks: a player held in a stopped zone cannot attack, use items, place or use blocks. */
	public static void initEvents() {
		AttackEntityCallback.EVENT.register((p, l, h, e, hit) -> held(p, l) ? InteractionResult.FAIL : InteractionResult.PASS);
		AttackBlockCallback.EVENT.register((p, l, h, pos, dir) -> held(p, l) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseBlockCallback.EVENT.register((p, l, h, hit) -> held(p, l) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseEntityCallback.EVENT.register((p, l, h, e, hit) -> held(p, l) ? InteractionResult.FAIL : InteractionResult.PASS);
		UseItemCallback.EVENT.register((p, l, h) -> held(p, l) ? InteractionResultHolder.fail(p.getItemInHand(h)) : InteractionResultHolder.pass(p.getItemInHand(h)));
	}

	/** Exposed for the config: how hard a stored Stasis hit lands (kept in one place). */
	static float stasisMult() { return (float) Config.dmg("time_stasis_release_multiplier"); }
}
