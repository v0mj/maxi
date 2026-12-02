package com.maxi.paths.illusion;

import com.maxi.Config;
import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Illusion (Infinite Reflections): the resource, the deception and everything the abilities share.
 *
 * <p>Mirage comes from deceiving, never from standing about: a foe that strikes or chases an illusion, a real hit landed soon after
 * a Phantom Step, a blow that struck the false self. Every (caster, foe) pair pays each kind of deception only now and then
 * (illusion_deceive_cooldown_ticks) and one cast pays at most illusion_gain_cast_cap, so doubles cannot be farmed.
 * The server decides everything: clones deal no damage, a feint never hurts, and nothing here is saved.
 */
public final class Illusion {
	private Illusion() {}

	public static final int VIOLET = 0x6A3FC8, SILVER = 0xD8DCE8, LAVENDER = 0xC8B8F0, INDIGO = 0x2E2470, CYAN = 0x7FE8FF;
	private static final BlockParticleOption GLASS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState());
	private static final BlockParticleOption PURPLE_GLASS = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PURPLE_STAINED_GLASS.defaultBlockState());
	/** Most doubles one caster may have at once (the oldest fade when there are more). */
	private static final int MAX_CLONES = 24;

	static float v(String k) { return (float) Config.dmg(k); }
	static int ti(String k) { return (int) Config.dmg(k); }
	static boolean has(ServerPlayer p, String node) { return MagicState.get(p).unlocked.contains(node); }

	// ---------------------------------------------------------------- state

	/** One cast of one ability: what it has paid out so far and whom it has already paid for. */
	public static final class Cast {
		final Set<Integer> hits = new HashSet<>();
		float gained;
	}

	public static Cast cast() { return new Cast(); }

	/** What the owner did on one tick (the doubles replay it a moment later). */
	public record Sample(double x, double y, double z, float headYaw, float bodyYaw, float pitch, boolean swing, boolean sneak, boolean sprint, boolean ground) {}

	private static final class Hist { final Sample[] buf = new Sample[48]; long n; }

	private static final class Deceived {
		final Mob mob; final CloneEntity clone; final UUID owner; final long until; final boolean wasOwner;
		Deceived(Mob mob, CloneEntity clone, UUID owner, long until, boolean wasOwner) { this.mob = mob; this.clone = clone; this.owner = owner; this.until = until; this.wasOwner = wasOwner; }
	}

	private static final class Prison {
		UUID owner; ServerLevel level; Vec3 c; float r, power; long end, nextLunge;
		IllusionFxEntity fx; List<CloneEntity> phantoms = new ArrayList<>(); Cast cast; final Set<Integer> captured = new HashSet<>();
	}

	private static final class Infinite {
		UUID owner; ServerLevel level; long end; IllusionFxEntity crown; List<CloneEntity> orbiters = new ArrayList<>(); Vec3 lastAfter;
	}

	private static final class Misdirect {
		UUID owner; ServerLevel level; long until; boolean mastery; CloneEntity decoy; final Map<UUID, IllusionFxEntity> marks = new LinkedHashMap<>();
	}

	private static final Map<UUID, Hist> HIST = new HashMap<>();
	private static final Map<UUID, List<CloneEntity>> CLONES = new HashMap<>();
	private static final Map<UUID, Deceived> DECEIVED = new HashMap<>();
	private static final Map<UUID, Map<String, Long>> PAIRS = new HashMap<>();
	private static final Map<UUID, Long> TELL = new HashMap<>();
	/** Phantom Momentum: until when the next real hit is stronger. Phantom Step: until when a real hit pays mirage. */
	private static final Map<UUID, Long> MOMENTUM = new HashMap<>(), REPOSITION = new HashMap<>();
	private static final List<Prison> PRISONS = new ArrayList<>();
	private static final Map<UUID, Infinite> INFINITE = new HashMap<>();
	private static final Map<UUID, Misdirect> MISDIRECT = new HashMap<>();

	public static void clear() {
		HIST.clear(); CLONES.clear(); DECEIVED.clear(); PAIRS.clear(); TELL.clear(); MOMENTUM.clear(); REPOSITION.clear();
		PRISONS.clear(); INFINITE.clear(); MISDIRECT.clear();
		IllusionSkills.clear();
	}

	/** Infinite Reflections (the mastery) is running for p. */
	public static boolean infinite(ServerPlayer p) {
		return INFINITE.containsKey(p.getUUID());
	}

	// ---------------------------------------------------------------- small helpers

	public static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, BlockPos.containing(at), s, SoundSource.PLAYERS, vol, pitch);
	}

	/** A spray of glass shards (clear and violet). */
	public static void glass(ServerLevel l, Vec3 at, int n, double spread) {
		Fx.send(l, GLASS, at, Math.max(1, n / 2), spread, 0.12);
		Fx.send(l, PURPLE_GLASS, at, Math.max(1, n - n / 2), spread, 0.12);
	}

	public static void glow(ServerLevel l, Vec3 at, int color, int n, double spread, double speed) {
		Fx.send(l, Fx.opt(ModParticles.GLOW, color, 0.18f, 14, 0), at, n, spread, speed);
	}

	/** Facing (degrees) of a horizontal direction. */
	public static float yawOf(double dx, double dz) {
		return (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
	}

	/** A local offset (x right, z forward) turned to face yaw (degrees), as a world offset. */
	public static Vec3 local(Vec3 off, float yaw) {
		float r = yaw * Mth.DEG_TO_RAD;
		double fx = -Mth.sin(r), fz = Mth.cos(r), rx = -Mth.cos(r), rz = -Mth.sin(r);
		return new Vec3(rx * off.x + fx * off.z, off.y, rz * off.x + fz * off.z);
	}

	private static ServerPlayer player(MinecraftServer s, UUID id) { return s.getPlayerList().getPlayer(id); }

	/** The player a damage source really comes from, also when it comes through one of his doubles. */
	private static ServerPlayer attackerPlayer(DamageSource src) {
		if (src.getEntity() instanceof ServerPlayer sp) return sp;
		if (src.getDirectEntity() instanceof ServerPlayer dp) return dp;
		if (src.getDirectEntity() instanceof CloneEntity c && c.level() instanceof ServerLevel l && c.owner() != null) return l.getServer().getPlayerList().getPlayer(c.owner());
		return null;
	}

	/** The foe under the crosshair, never one of the caster's doubles. */
	public static LivingEntity lookFoe(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), end = eye.add(look.scale(range));
		BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
		AABB box = p.getBoundingBox().expandTowards(look.scale(range)).inflate(1.5);
		EntityHitResult r = ProjectileUtil.getEntityHitResult(p, eye, end, box, x -> foe(p, x), range * range);
		if (r != null) return (LivingEntity) r.getEntity();
		LivingEntity best = null;
		double bestDot = 0.97;
		for (LivingEntity l : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> foe(p, x))) {
			Vec3 to = l.position().add(0, l.getBbHeight() * 0.5, 0).subtract(eye);
			if (to.length() > range) continue;
			double dot = to.normalize().dot(look);
			if (dot > bestDot && p.level().clip(new ClipContext(eye, eye.add(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) { bestDot = dot; best = l; }
		}
		return best;
	}

	private static boolean foe(ServerPlayer p, Entity x) {
		return x instanceof LivingEntity && x.isAlive() && !(x instanceof CloneEntity) && !x.isSpectator() && SpellDamage.canHit(p, x);
	}

	/** Every foe within r of c (doubles excluded). */
	public static List<LivingEntity> foes(ServerPlayer p, Vec3 c, double r) {
		return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r, Math.max(r, 3), r),
				x -> foe(p, x) && Math.hypot(x.getX() - c.x, x.getZ() - c.z) <= r + x.getBbWidth() * 0.5);
	}

	// ---------------------------------------------------------------- resource

	/** Every second: mirage trickles back. */
	public static void passive(ServerPlayer p, MagicData d) {
		if (!d.has(PathType.ILLUSION)) return;
		d.mirage = Math.min(d.maxMirage(), d.mirage + v("illusion_mirage_regen") * (float) Config.D.resources.regenMultiplier);
		d.dirty = true;
	}

	static void addMirage(ServerPlayer p, float amount) {
		MagicData d = MagicState.get(p);
		d.mirage = Math.min(d.maxMirage(), d.mirage + amount);
		d.dirty = true;
	}

	/** True when this (caster, foe) pair may pay mirage for this kind of deception now; then starts the wait. */
	private static boolean pairReady(UUID owner, String kind, LivingEntity foe, long now) {
		Map<String, Long> m = PAIRS.computeIfAbsent(owner, k -> new HashMap<>());
		String key = kind + '#' + foe.getId();
		Long until = m.get(key);
		if (until != null && until > now) return false;
		m.put(key, now + ti("illusion_deceive_cooldown_ticks"));
		return true;
	}

	/**
	 * Pays mirage for key. deception: Endless Reflections adds its bonus. foe (when not null): each foe pays each kind only now
	 * and then. cast (when not null): the cast's mirage cap.
	 */
	static float gain(ServerPlayer p, String key, LivingEntity foe, Cast cast, boolean deception) {
		if (!MagicState.get(p).has(PathType.ILLUSION)) return 0;
		long now = p.serverLevel().getGameTime();
		if (foe != null && !pairReady(p.getUUID(), key, foe, now)) return 0;
		float amount = v(key);
		if (deception && has(p, "illusion_p_endless")) amount += v("illusion_gain_endless");
		if (cast != null) {
			amount = Math.min(amount, v("illusion_gain_cast_cap") - cast.gained);
			if (amount <= 0) return 0;
			cast.gained += amount;
		}
		addMirage(p, amount);
		return amount;
	}

	private static void tellDeceived(ServerPlayer p) {
		long now = p.serverLevel().getGameTime();
		Long last = TELL.get(p.getUUID());
		if (last != null && now - last < 40) return;
		TELL.put(p.getUUID(), now);
		MagicServer.tell(p, "msg.maxi.illusion.deceived");
	}

	/** An illusion's real hit landed on t: the first one of this cast pays mirage; Shattered Perception slows and weakens. */
	public static void strike(ServerPlayer p, LivingEntity t, Cast cast) {
		if (cast != null && cast.hits.add(t.getId())) gain(p, "illusion_gain_hit", null, cast, false);
		if (has(p, "illusion_p_shatter") && t.isAlive()) {
			int tk = ti("illusion_shatter_ticks");
			t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, tk, 0, false, true, true));
			t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, tk, 0, false, true, true));
		}
	}

	// ---------------------------------------------------------------- the owner's past (the doubles replay it)

	/** What owner did ago ticks back (the oldest we have when it is not far enough back yet); null when nothing is recorded. */
	public static Sample sample(UUID owner, int ago) {
		Hist h = HIST.get(owner);
		if (h == null || h.n == 0) return null;
		long i = Math.max(0, h.n - 1 - ago);
		i = Math.max(i, h.n - h.buf.length);
		return h.buf[(int) (i % h.buf.length)];
	}

	public static Sample live(ServerPlayer p) {
		return new Sample(p.getX(), p.getY(), p.getZ(), p.yHeadRot, p.yBodyRot, p.getXRot(), false, p.isShiftKeyDown(), p.isSprinting(), p.onGround());
	}

	/** The owner's real horizontal velocity in blocks per tick (from where he was, not from the server's motion). */
	public static Vec3 velocity(ServerPlayer p) {
		Sample a = sample(p.getUUID(), 0), b = sample(p.getUUID(), 1);
		if (a == null || b == null) return Vec3.ZERO;
		return new Vec3(a.x() - b.x(), 0, a.z() - b.z());
	}

	// ---------------------------------------------------------------- clones: bookkeeping, spawning, deceiving

	static void register(ServerPlayer owner, CloneEntity c) {
		List<CloneEntity> l = CLONES.computeIfAbsent(owner.getUUID(), k -> new ArrayList<>());
		l.removeIf(x -> x.isRemoved());
		l.add(c);
		int solid = 0;
		for (CloneEntity x : l) if (x.mode() != CloneEntity.AFTERIMAGE) solid++;
		for (Iterator<CloneEntity> it = l.iterator(); it.hasNext() && solid > MAX_CLONES; ) {
			CloneEntity x = it.next();
			if (x.mode() == CloneEntity.AFTERIMAGE || x == c) continue;
			it.remove();
			solid--;
			x.shatter(CloneEntity.SOFT);
		}
	}

	static void unregister(CloneEntity c) {
		if (c.owner() == null) return;
		List<CloneEntity> l = CLONES.get(c.owner());
		if (l != null) l.remove(c);
	}

	/**
	 * count MIMIC doubles round center (or the caster), spread evenly, each with its own look: they copy the caster a moment late.
	 * The caller deceives; this builds, shows and returns them.
	 */
	static List<CloneEntity> spawnMimics(ServerPlayer p, int count, int life, Vec3 center, Cast cast) {
		ServerLevel l = p.serverLevel();
		float spread = v("illusion_doubles_spread");
		List<CloneEntity> out = new ArrayList<>();
		double start = l.random.nextDouble() * Math.PI * 2;
		for (int i = 0; i < count; i++) {
			double a = start + i * Math.PI * 2 / count;
			double rx = Math.cos(a) * spread, rz = Math.sin(a) * spread;
			Vec3 want = center.add(local(new Vec3(rx, 0, rz), p.yBodyRot));
			Vec3 at = standable(l, p, want, center);
			CloneEntity c = CloneEntity.spawn(l, p, at, CloneEntity.MIMIC, life).offset(rx, rz).cast(cast);
			IllusionFxEntity.spawn(l, IllusionFxEntity.SHARDS, at, 14, 1f, -1);
			sound(l, at, SoundEvents.GLASS_BREAK, 0.45f, 1.6f + l.random.nextFloat() * 0.3f);
			sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.2f + i * 0.12f);
			out.add(c);
		}
		return out;
	}

	/** A place to put a double: the ground at want, or the fallback when want is inside a wall or over a pit. */
	static Vec3 standable(ServerLevel l, ServerPlayer p, Vec3 want, Vec3 fallback) {
		BlockPos g = Targeting.ground(l, want.x, fallback.y, want.z);
		if (g == null) return fallback;
		Vec3 at = new Vec3(want.x, g.getY() + 1, want.z);
		if (Math.abs(at.y - fallback.y) > 2.5) return fallback;
		return l.noCollision(p.getBoundingBox().move(at.x - p.getX(), at.y - p.getY(), at.z - p.getZ())) ? at : fallback;
	}

	/** Chance that a foe is fooled by the caster's illusions now (Deceptive Presence raises it). */
	public static double chance(ServerPlayer p) {
		return Config.dmg(has(p, "illusion_p_presence") ? "illusion_retarget_chance_presence" : "illusion_retarget_chance");
	}

	/** Foes near the caster that hunt him (or are hostile) may turn on clone instead. */
	public static int deceive(ServerPlayer owner, CloneEntity clone, double chance) {
		return deceive(owner, List.of(clone), chance, clone.cast, false);
	}

	/**
	 * Each foe near the caster that chases him (chasersOnly) or is hostile and nearby takes the chance to turn on one of
	 * clones (the nearest) instead; it is held on it while that double lives (illusion_deceived_ticks at most).
	 */
	public static int deceive(ServerPlayer owner, List<CloneEntity> clones, double chance, Cast cast, boolean chasersOnly) {
		if (clones.isEmpty()) return 0;
		double r = Config.dmg(has(owner, "illusion_p_presence") ? "illusion_retarget_radius_presence" : "illusion_retarget_radius");
		List<Mob> mobs = owner.level().getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(r),
				m -> m.isAlive() && !(m instanceof CloneEntity) && m.distanceToSqr(owner) <= r * r && SpellDamage.canHit(owner, m)
						&& (m.getTarget() == owner || (!chasersOnly && m instanceof Enemy)));
		return deceiveMobs(owner, mobs, clones, chance, cast, false);
	}

	/** Turns each of mobs (by chance) onto the nearest of clones; force also takes foes already fooled by another double. Returns how many. */
	static int deceiveMobs(ServerPlayer owner, List<? extends Mob> mobs, List<CloneEntity> clones, double chance, Cast cast, boolean force) {
		long now = owner.serverLevel().getGameTime();
		int n = 0;
		for (Mob m : mobs) {
			Deceived old = DECEIVED.get(m.getUUID());
			if (!force && old != null && !old.clone.isRemoved() && old.clone.isAlive() && old.until > now) continue;
			if (owner.getRandom().nextDouble() >= chance) continue;
			CloneEntity best = null;
			for (CloneEntity c : clones) if (c.isAlive() && (best == null || c.distanceToSqr(m) < best.distanceToSqr(m))) best = c;
			if (best == null) continue;
			DECEIVED.put(m.getUUID(), new Deceived(m, best, owner.getUUID(), now + ti("illusion_deceived_ticks"), m.getTarget() == owner));
			m.setTarget(best);
			if (gain(owner, "illusion_gain_retarget", m, cast, true) > 0) tellDeceived(owner);
			n++;
		}
		return n;
	}

	/** A double was struck by some creature: a foe that fell for it pays mirage (once in a while per foe). Called by the clone. */
	static void cloneStruck(CloneEntity c, DamageSource src) {
		if (c.shattered() || c.owner() == null || !(c.level() instanceof ServerLevel l)) return;
		ServerPlayer owner = l.getServer().getPlayerList().getPlayer(c.owner());
		Entity at = src.getEntity();
		if (owner == null || !(at instanceof LivingEntity foe) || at == owner || at instanceof CloneEntity || SpellDamage.ally(owner, foe)) return;
		if (c.mode() == CloneEntity.AFTERIMAGE) return;
		if (foe instanceof Mob m) {
			Deceived dc = DECEIVED.remove(m.getUUID());
			if (dc != null && m.getTarget() == c) m.setTarget(null);
		}
		if (gain(owner, "illusion_gain_decoy_struck", foe, c.cast, true) > 0) tellDeceived(owner);
	}

	// ---------------------------------------------------------------- hooks (ServerEvents / the mixin)

	/** After every damage: a real hit soon after a Phantom Step pays mirage (once per step). */
	public static void afterDamage(LivingEntity e, DamageSource src, float taken) {
		if (e instanceof CloneEntity c) { cloneStruck(c, src); return; }
		if (REPOSITION.isEmpty()) return;
		ServerPlayer p = attackerPlayer(src);
		if (p == null || p == e) return;
		Long until = REPOSITION.get(p.getUUID());
		if (until == null) return;
		if (until < p.serverLevel().getGameTime()) { REPOSITION.remove(p.getUUID()); return; }
		if (SpellDamage.ally(p, e)) return;
		REPOSITION.remove(p.getUUID());
		gain(p, "illusion_gain_reposition_hit", e, null, false);
	}

	/**
	 * Every damage in the game is scaled by this (server side, from the mixin): Phantom Momentum makes the caster's next real
	 * hit after a Phantom Step stronger, once. Nothing else changes damage.
	 */
	public static float damageFactor(LivingEntity target, DamageSource src) {
		if (MOMENTUM.isEmpty()) return 1f;
		ServerPlayer p = attackerPlayer(src);
		if (p == null || p == target || target instanceof CloneEntity) return 1f;
		Long until = MOMENTUM.get(p.getUUID());
		if (until == null) return 1f;
		ServerLevel l = p.serverLevel();
		if (SpellDamage.ally(p, target)) return 1f;
		MOMENTUM.remove(p.getUUID());
		if (until < l.getGameTime()) return 1f;
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.55, 0);
		Fx.flash(l, at, SILVER, 1.2f);
		sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 1.6f);
		return v("illusion_momentum_multiplier");
	}

	/** Reality Misdirection: a marked foe's blow in the window strikes the false self. false = the damage is cancelled. */
	public static boolean allowDamage(LivingEntity e, DamageSource src, float amount) {
		if (MISDIRECT.isEmpty() || !(e instanceof ServerPlayer p)) return true;
		Misdirect m = MISDIRECT.get(p.getUUID());
		Entity cause = src.getEntity();
		if (m == null || cause == null || !m.marks.containsKey(cause.getUUID()) || p.serverLevel().getGameTime() > m.until) return true;
		misdirected(p, m, cause);
		return false;
	}

	/** Phantom Step happened: the next real hit is stronger (with the passive) and, soon enough, pays mirage. */
	static void markStep(ServerPlayer p) {
		long now = p.serverLevel().getGameTime();
		if (has(p, "illusion_p_momentum")) MOMENTUM.put(p.getUUID(), now + ti("illusion_momentum_ticks"));
		REPOSITION.put(p.getUUID(), now + ti("illusion_reposition_window_ticks"));
	}

	// ---------------------------------------------------------------- per tick

	public static void tick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!MagicState.get(p).has(PathType.ILLUSION)) { HIST.remove(p.getUUID()); continue; }
			Hist h = HIST.computeIfAbsent(p.getUUID(), k -> new Hist());
			h.buf[(int) (h.n % h.buf.length)] = new Sample(p.getX(), p.getY(), p.getZ(), p.yHeadRot, p.yBodyRot, p.getXRot(),
					p.swinging && p.swingTime <= 1, p.isShiftKeyDown(), p.isSprinting(), p.onGround());
			h.n++;
		}
		if (!DECEIVED.isEmpty()) tickDeceived();
		if (!PRISONS.isEmpty()) tickPrisons(server);
		if (!INFINITE.isEmpty()) tickInfinite(server);
		if (!MISDIRECT.isEmpty()) tickMisdirect(server);
		if (server.getTickCount() % 100 == 0) cleanup(server);
	}

	private static void cleanup(MinecraftServer server) {
		long now = server.overworld().getGameTime();
		MOMENTUM.values().removeIf(t -> t < now);
		REPOSITION.values().removeIf(t -> t < now);
		for (Iterator<Map.Entry<UUID, Map<String, Long>>> it = PAIRS.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			e.getValue().values().removeIf(t -> t < now);
			if (e.getValue().isEmpty() || player(server, e.getKey()) == null) it.remove();
		}
		TELL.keySet().removeIf(id -> player(server, id) == null);
		MOMENTUM.keySet().removeIf(id -> player(server, id) == null);
		REPOSITION.keySet().removeIf(id -> player(server, id) == null);
		HIST.keySet().removeIf(id -> player(server, id) == null);
		for (Iterator<Map.Entry<UUID, List<CloneEntity>>> it = CLONES.entrySet().iterator(); it.hasNext(); ) {
			var e = it.next();
			e.getValue().removeIf(CloneEntity::isRemoved);
			if (e.getValue().isEmpty()) it.remove();
		}
	}

	private static void tickDeceived() {
		for (Iterator<Deceived> it = DECEIVED.values().iterator(); it.hasNext(); ) {
			Deceived dc = it.next();
			Mob m = dc.mob;
			CloneEntity c = dc.clone;
			if (m.isRemoved() || !m.isAlive()) { it.remove(); continue; }
			if (c.isRemoved() || !c.isAlive() || m.level().getGameTime() > dc.until) {
				// it sees through the trick: back to the caster it was after, or to whatever it likes next
				if (m.getTarget() == c) {
					ServerPlayer o = m.getServer() == null ? null : player(m.getServer(), dc.owner);
					m.setTarget(dc.wasOwner && o != null && o.isAlive() && o.level() == m.level() ? o : null);
				}
				it.remove();
				continue;
			}
			if (m.getTarget() != c) m.setTarget(c);
		}
	}

	// ---------------------------------------------------------------- Mirror Prison

	/** Opens the prison the skill has built (the effect, the phantoms); this keeps its foes in and ends it. */
	static void openPrison(ServerPlayer p, Vec3 c, float radius, int ticks, IllusionFxEntity fx, List<CloneEntity> phantoms, Cast cast, float power) {
		Prison pr = new Prison();
		pr.owner = p.getUUID();
		pr.level = p.serverLevel();
		pr.c = c;
		pr.r = radius;
		pr.power = power;
		pr.end = pr.level.getGameTime() + ticks;
		pr.nextLunge = pr.level.getGameTime() + ti("illusion_prison_lunge_ticks") / 2;
		pr.fx = fx;
		pr.phantoms = phantoms;
		pr.cast = cast;
		for (LivingEntity f : foes(p, c, radius)) pr.captured.add(f.getId());
		PRISONS.add(pr);
	}

	private static void tickPrisons(MinecraftServer server) {
		for (Iterator<Prison> it = PRISONS.iterator(); it.hasNext(); ) {
			Prison pr = it.next();
			ServerPlayer owner = player(server, pr.owner);
			ServerLevel l = pr.level;
			long now = l.getGameTime();
			boolean gone = owner == null || !owner.isAlive() || owner.serverLevel() != l || pr.fx == null || pr.fx.isRemoved();
			if (gone || now >= pr.end) {
				endPrison(pr, owner, !gone);
				it.remove();
				continue;
			}
			List<LivingEntity> in = new ArrayList<>();
			for (LivingEntity f : foes(owner, pr.c, pr.r + 3)) {
				double dx = f.getX() - pr.c.x, dz = f.getZ() - pr.c.z, dist = Math.hypot(dx, dz);
				if (Math.abs(f.getY() - pr.c.y) > 6) continue;
				if (!pr.captured.contains(f.getId())) {
					if (dist < pr.r - 0.6) pr.captured.add(f.getId()); else continue;
				}
				in.add(f);
				if (dist < 1e-3) continue;
				Vec3 out = new Vec3(dx / dist, 0, dz / dist);
				if (dist > pr.r + 2.5) {
					// far out (knocked, ridden, blinked): back to the edge
					Vec3 back = pr.c.add(out.scale(pr.r - 1));
					if (f instanceof ServerPlayer sp) sp.teleportTo(back.x, f.getY(), back.z);
					else { f.moveTo(back.x, f.getY(), back.z); if (f instanceof Mob fm) fm.getNavigation().stop(); }
					f.setDeltaMovement(Vec3.ZERO);
					f.hurtMarked = true;
				} else if (dist > pr.r - 0.7) {
					Vec3 vel = f.getDeltaMovement();
					double outward = vel.x * out.x + vel.z * out.z;
					if (outward > 0) vel = vel.subtract(out.scale(outward));
					if (dist > pr.r - 0.4) vel = vel.subtract(out.scale(0.12 + (dist - (pr.r - 0.4)) * 0.5));
					f.setDeltaMovement(vel);
					f.hurtMarked = true;
				}
				if (now % 10 == 0) f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1, true, false, true));
			}
			if (now % 40 == 0) {
				for (LivingEntity f : in) {
					SpellDamage.hurt(f, owner, owner, PathType.ILLUSION, v("illusion_prison_tick") * pr.power);
					strike(owner, f, pr.cast);
					glass(l, f.position().add(0, f.getBbHeight() * 0.5, 0), 4, 0.25);
				}
			}
			// a feint: a phantom steps out of the ring at a captive, strikes, and goes back
			if (now >= pr.nextLunge && !in.isEmpty()) {
				pr.nextLunge = now + ti("illusion_prison_lunge_ticks");
				pr.phantoms.removeIf(CloneEntity::isRemoved);
				if (!pr.phantoms.isEmpty()) {
					CloneEntity ph = pr.phantoms.get(l.random.nextInt(pr.phantoms.size()));
					ph.lunge(in.get(l.random.nextInt(in.size())));
				}
			}
		}
	}

	private static void endPrison(Prison pr, ServerPlayer owner, boolean burst) {
		ServerLevel l = pr.level;
		if (pr.fx != null && !pr.fx.isRemoved()) pr.fx.collapse(16);
		for (CloneEntity ph : pr.phantoms) if (!ph.isRemoved()) ph.shatter(CloneEntity.SOFT);
		if (!burst || owner == null) return;
		IllusionFxEntity.spawn(l, IllusionFxEntity.SHATTER, pr.c, 24, pr.r, -1).collapse(18);
		for (LivingEntity f : foes(owner, pr.c, pr.r + 0.6)) {
			SpellDamage.hurt(f, owner, owner, PathType.ILLUSION, v("illusion_prison_burst") * pr.power);
			SpellDamage.knock(f, pr.c, 0.7, 0.3);
			strike(owner, f, pr.cast);
		}
		// a rain of glass over the whole floor
		for (int i = 0; i < 14; i++) {
			double a = l.random.nextDouble() * Math.PI * 2, d = Math.sqrt(l.random.nextDouble()) * pr.r;
			glass(l, pr.c.add(Math.cos(a) * d, 2.5 + l.random.nextDouble() * 1.5, Math.sin(a) * d), 4, 0.35);
		}
		Fx.ring(l, pr.c.add(0, 0.2, 0), pr.r * 0.9, LAVENDER, 28, 0.3f, 0.12);
		sound(l, pr.c, SoundEvents.GLASS_BREAK, 2f, 0.8f);
		sound(l, pr.c, SoundEvents.GLASS_BREAK, 1.6f, 1.3f);
		sound(l, pr.c, SoundEvents.AMETHYST_BLOCK_BREAK, 1.8f, 0.9f);
		sound(l, pr.c, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.4f, 0.7f);
		com.maxi.net.Net.shake(l, pr.c, 16, 0.25f, 6);
	}

	// ---------------------------------------------------------------- Infinite Reflections (the mastery)

	static void openInfinite(ServerPlayer p, IllusionFxEntity crown, List<CloneEntity> orbiters, int ticks) {
		closeInfinite(p, false);
		Infinite in = new Infinite();
		in.owner = p.getUUID();
		in.level = p.serverLevel();
		in.end = in.level.getGameTime() + ticks;
		in.crown = crown;
		in.orbiters = orbiters;
		INFINITE.put(p.getUUID(), in);
	}

	/** Ends the mastery now. */
	static void closeInfinite(ServerPlayer p, boolean announce) {
		Infinite in = INFINITE.remove(p.getUUID());
		if (in == null) return;
		endInfinite(in, p, announce);
	}

	private static void endInfinite(Infinite in, ServerPlayer p, boolean announce) {
		if (in.crown != null && !in.crown.isRemoved()) in.crown.collapse(16);
		for (CloneEntity o : in.orbiters) if (!o.isRemoved()) o.shatter(CloneEntity.LOUD);
		if (p != null && announce) {
			MagicServer.tell(p, "msg.maxi.illusion.infinite_end");
			sound(in.level, p.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 1.2f, 0.8f);
			sound(in.level, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1f, 0.8f);
		}
	}

	private static void tickInfinite(MinecraftServer server) {
		for (Iterator<Infinite> it = INFINITE.values().iterator(); it.hasNext(); ) {
			Infinite in = it.next();
			ServerPlayer p = player(server, in.owner);
			ServerLevel l = in.level;
			boolean gone = p == null || !p.isAlive() || p.serverLevel() != l;
			if (gone || l.getGameTime() >= in.end) {
				it.remove();
				endInfinite(in, gone ? null : p, true);
				continue;
			}
			// your shape keeps splitting: a faint, frozen afterimage of how you stood, every half second while you move or strike
			if (l.getGameTime() % 10 == 0) {
				Vec3 at = p.position();
				boolean moved = in.lastAfter == null || in.lastAfter.distanceToSqr(at) > 0.06;
				if (moved || p.swinging) {
					in.lastAfter = at;
					CloneEntity.spawn(l, p, at, CloneEntity.AFTERIMAGE, 10);
				}
			}
		}
	}

	// ---------------------------------------------------------------- Reality Misdirection

	/** Marks targets for the window: a sigil on each, and the decoy they are sent to. The skill has made the decoy. */
	static void openMisdirect(ServerPlayer p, List<LivingEntity> targets, CloneEntity decoy, int window, boolean mastery) {
		closeMisdirect(MISDIRECT.remove(p.getUUID()));
		ServerLevel l = p.serverLevel();
		Misdirect m = new Misdirect();
		m.owner = p.getUUID();
		m.level = l;
		m.until = l.getGameTime() + window;
		m.mastery = mastery;
		m.decoy = decoy;
		for (LivingEntity t : targets) {
			IllusionFxEntity sigil = IllusionFxEntity.spawn(l, IllusionFxEntity.SIGIL, t.position(), window, 1f, t.getId(), t.getBbHeight() + 0.4f, 0, 0, Vec3.ZERO);
			m.marks.put(t.getUUID(), sigil);
		}
		MISDIRECT.put(p.getUUID(), m);
	}

	private static void closeMisdirect(Misdirect m) {
		if (m == null) return;
		for (IllusionFxEntity s : m.marks.values()) if (!s.isRemoved()) s.fadeOut();
		m.marks.clear();
		if (m.decoy != null && !m.decoy.isRemoved()) m.decoy.shatter(CloneEntity.SOFT);
	}

	private static void tickMisdirect(MinecraftServer server) {
		for (Iterator<Misdirect> it = MISDIRECT.values().iterator(); it.hasNext(); ) {
			Misdirect m = it.next();
			ServerPlayer p = player(server, m.owner);
			m.marks.values().removeIf(IllusionFxEntity::isRemoved);
			if (p == null || !p.isAlive() || p.serverLevel() != m.level || m.level.getGameTime() > m.until || m.marks.isEmpty()) {
				closeMisdirect(m);
				it.remove();
			}
		}
	}

	/** A marked foe struck at p: the blow lands on the false self, p is already elsewhere. */
	private static void misdirected(ServerPlayer p, Misdirect m, Entity attacker) {
		ServerLevel l = m.level;
		IllusionFxEntity sigil = m.marks.remove(attacker.getUUID());
		if (sigil != null && !sigil.isRemoved()) sigil.fadeOut();
		Vec3 from = p.position();
		Vec3 to = reposition(p, attacker);
		if (m.decoy != null && !m.decoy.isRemoved()) { m.decoy.shatter(CloneEntity.LOUD); }
		m.decoy = null;
		if (to != null) {
			float yaw = yawOf(to.x - from.x, to.z - from.z);
			IllusionFxEntity.spawn(l, IllusionFxEntity.FOLD, from, 22, 1f, -1, 0, yaw, 0, Vec3.ZERO);
			p.teleportTo(to.x, to.y, to.z);
			p.fallDistance = 0;
			IllusionFxEntity.spawn(l, IllusionFxEntity.FOLD, to, 22, 1f, -1, 0, yaw, 0, Vec3.ZERO);
			sound(l, from, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.5f);
			sound(l, to, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.2f, 1.9f);
		}
		sound(l, to != null ? to : from, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.7f);
		LivingEntity foe = attacker instanceof LivingEntity le ? le : null;
		gain(p, "illusion_gain_misdirect", foe, null, true);
		MagicServer.tell(p, "msg.maxi.illusion.misdirect");
		if (attacker instanceof Mob am) {
			DECEIVED.remove(am.getUUID());
			am.setTarget(null);
		}
		if (m.mastery) {
			int n = ti("illusion_misdirect_clones_infinite");
			int life = (int) (ti("illusion_doubles_ticks") * (has(p, "illusion_p_replication") ? v("illusion_replication_life_multiplier") : 1f));
			Cast cast = cast();
			List<CloneEntity> made = spawnMimics(p, n, life, p.position(), cast);
			deceive(p, made, 1.0, cast, false);
		}
		if (!m.mastery || m.marks.isEmpty()) {
			closeMisdirect(m);
			MISDIRECT.remove(p.getUUID());
		}
	}

	/** A safe spot a few blocks to the side or behind p, as far from the attacker as possible; null when there is none. */
	private static Vec3 reposition(ServerPlayer p, Entity attacker) {
		double dist = Config.dmg("illusion_misdirect_reposition");
		float r = p.getYRot() * Mth.DEG_TO_RAD;
		Vec3 f = new Vec3(-Mth.sin(r), 0, Mth.cos(r)), side = new Vec3(-Mth.cos(r), 0, -Mth.sin(r));
		Vec3[] dirs = {side, side.scale(-1), f.scale(-1), side.add(f.scale(-1)).normalize(), side.scale(-1).add(f.scale(-1)).normalize()};
		Vec3 best = null;
		double bestD = -1;
		for (Vec3 d : dirs) {
			Vec3 c = validSpot(p, p.position().add(d.scale(dist)));
			if (c == null) continue;
			double dd = c.distanceToSqr(attacker.position());
			if (dd > bestD) { bestD = dd; best = c; }
		}
		return best;
	}

	private static Vec3 validSpot(ServerPlayer p, Vec3 at) {
		ServerLevel l = p.serverLevel();
		BlockPos g = Targeting.ground(l, at.x, p.getY(), at.z);
		if (g == null) return null;
		double y = g.getY() + 1;
		if (Math.abs(y - p.getY()) > 1.6) return null;
		if (l.getBlockState(g).is(Blocks.MAGMA_BLOCK) || l.getBlockState(g).is(Blocks.CACTUS) || l.getBlockState(g).is(Blocks.CAMPFIRE)) return null;
		Vec3 c = new Vec3(at.x, y, at.z);
		if (!l.noCollision(p, p.getBoundingBox().move(c.x - p.getX(), y - p.getY(), c.z - p.getZ()))) return null;
		BlockPos feet = BlockPos.containing(c);
		if (!l.getFluidState(feet).isEmpty() || !l.getFluidState(feet.below()).isEmpty()) return null;
		return c;
	}
}
