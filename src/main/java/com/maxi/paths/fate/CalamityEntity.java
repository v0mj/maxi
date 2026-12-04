package com.maxi.paths.fate;

import com.maxi.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One piece of a Fate calamity (Calamity.java): a tiny plane, a falling icicle, a trunk toppling over, the wave, the funnel, or
 * (kind SHADOW) the dark disc on the ground that warns of a drop. Not living, not saved. The server owns the path and moves it
 * every tick (a kind's own curve between start and end over t0..t1, or a path function Calamity hands it); the client only reads
 * the synced kind / model / start / end / times / scale to draw it (CalamityRenderer, geo/calamity_<model>.geo.json) and to leave
 * its trail of vanilla particles. Position and rotation travel with the normal entity tracking.
 *
 * Model frames (Blockbench, 16 px = 1 block): every model but the trunk is centred on its origin; the trunk stands on it (its
 * base is the pivot it topples over). Nose / front / gear axle point to -z. Container and beam lie along x.
 */
public class CalamityEntity extends Entity implements GeoEntity {
	/** How it moves between start and end (t0..t1): STATIC stays, LINE flies straight (ease = speed-up), FALL is gravity-like, ARC a parabola, RISE comes out of the ground, TOPPLE falls over its base, SHADOW is the ground disc. */
	public static final int STATIC = 0, LINE = 1, FALL = 2, ARC = 3, RISE = 4, TOPPLE = 5, SHADOW = 6;
	/** Models: index into MODELS (geo/calamity_<name>.geo.json). NONE is for the shadow disc. */
	public static final int NONE = -1, PLANE = 0, METEOR = 1, CONTAINER = 2, NAIL = 3, ICICLE = 4, SHARD = 5, BEAM = 6, BOULDER = 7, TRUNK = 8, GEAR = 9, LEAF = 10, WAVE = 11, TORNADO = 12, HEART = 13;
	public static final String[] MODELS = {"plane", "meteor", "container", "nail", "icicle", "shard", "beam", "boulder", "trunk", "gear", "leaf", "wave", "tornado", "heart"};
	/** Blocks from a model's centre down to its lowest point at scale 1 (to stand it on the ground). The trunk stands on its origin. */
	public static final float[] BELOW = {0.22f, 0.40f, 0.38f, 0.16f, 0.31f, 0.13f, 0.22f, 0.34f, 0f, 0.34f, 0.01f, 0.75f, 1.3f, 0.23f};

	private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> MODEL = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Vector3f> START = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Vector3f> END = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.VECTOR3);
	/** Game time at which the motion starts and ends. */
	private static final EntityDataAccessor<Long> T0 = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> T1 = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.FLOAT);
	/** Ticks it takes to grow from nothing to full size after it appears. */
	private static final EntityDataAccessor<Integer> GROW = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.INT);
	/** Degrees per tick it turns about its up axis (drawn by the client only). */
	private static final EntityDataAccessor<Float> SPIN = SynchedEntityData.defineId(CalamityEntity.class, EntityDataSerializers.FLOAT);

	// server only
	private Vec3 from = Vec3.ZERO, to = Vec3.ZERO;
	private double ease = 1, arcH;
	private boolean face, ended;
	private int linger;
	private LivingEntity follow;
	private boolean feet;
	private int lock;
	private Vec3 offset = Vec3.ZERO;
	private Function<Float, Vec3> path;
	private Consumer<CalamityEntity> tickFn;
	private Consumer<CalamityEntity> endFn;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public CalamityEntity(EntityType<? extends CalamityEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/**
	 * Makes one piece (not in the world yet: set it up with the chainable setters, then go()): it waits delay ticks at start, then
	 * moves for ticks (up to end), and is gone then (or after linger). scale is the model's size factor (a shadow's radius in blocks).
	 */
	public static CalamityEntity create(ServerLevel l, int kind, int model, Vec3 start, Vec3 end, int delay, int ticks, float scale) {
		CalamityEntity e = new CalamityEntity(ModEntities.CALAMITY, l);
		long now = l.getGameTime();
		e.from = start;
		e.to = end;
		e.ease = kind == FALL ? 2.0 : 1.0;
		e.face = kind == LINE || kind == ARC || kind == RISE;
		e.entityData.set(KIND, (byte) kind);
		e.entityData.set(MODEL, (byte) model);
		e.entityData.set(START, new Vector3f((float) start.x, (float) start.y, (float) start.z));
		e.entityData.set(END, new Vector3f((float) end.x, (float) end.y, (float) end.z));
		e.entityData.set(T0, now + delay);
		e.entityData.set(T1, now + delay + Math.max(1, ticks));
		e.entityData.set(SCALE, scale);
		e.setPos(start);
		if (e.face) e.aim(start, end);
		e.xRotO = e.getXRot();
		e.yRotO = e.getYRot();
		return e;
	}

	/** Puts it into the world (last call of the chain). */
	public CalamityEntity go() {
		((ServerLevel) level()).addFreshEntity(this);
		return this;
	}

	// ---------------------------------------------------------------- setters for the server side (chainable)

	/** Grows from nothing to full size over ticks after appearing. */
	public CalamityEntity grow(int ticks) { entityData.set(GROW, ticks); return this; }
	/** Turns about its up axis by deg per tick (the client draws it). */
	public CalamityEntity spin(float deg) { entityData.set(SPIN, deg); return this; }
	/** Fixed facing (yaw, pitch in degrees): it no longer turns the way it moves. */
	public CalamityEntity rot(float yaw, float pitch) { face = false; setYRot(yaw); setXRot(pitch); yRotO = yaw; xRotO = pitch; return this; }
	/** Whether it turns the way it moves (default for LINE, ARC and RISE). */
	public CalamityEntity faceMotion(boolean on) { face = on; return this; }
	/** Speed curve: position runs along p^ease (FALL: 2 = gravity-like, LINE: more than 1 speeds up). */
	public CalamityEntity ease(double e) { ease = e; return this; }
	/** Height of the arc's peak above the straight line (ARC). */
	public CalamityEntity arc(double h) { arcH = h; return this; }
	/** Stays ticks after it arrived (a boulder lying where it fell), then goes in a puff. */
	public CalamityEntity linger(int ticks) { linger = ticks; return this; }
	/** Its end follows the creature (chest height plus offset) until lock ticks before it arrives, then holds still: a last chance to dodge. */
	public CalamityEntity track(LivingEntity v, int lockTicks, Vec3 off) { follow = v; lock = lockTicks; offset = off; return this; }
	/** Like track, but aimed at the floor under the creature plus off (something that strikes the ground where it stands). */
	public CalamityEntity trackFeet(LivingEntity v, int lockTicks, Vec3 off) { feet = true; return track(v, lockTicks, off); }
	/** Moves along p -> position (p 0..1 over t0..t1) instead of the kind's curve. */
	public CalamityEntity path(Function<Float, Vec3> f) { path = f; return this; }
	/** Called every server tick until it arrives. */
	public CalamityEntity onTick(Consumer<CalamityEntity> f) { tickFn = f; return this; }
	/** Called once when it arrives (t1). */
	public CalamityEntity onEnd(Consumer<CalamityEntity> f) { endFn = f; return this; }

	// ---------------------------------------------------------------- state (both sides)

	public int kind() { return entityData.get(KIND); }
	public int model() { return entityData.get(MODEL); }
	public float scale() { return entityData.get(SCALE); }
	public int growTicks() { return entityData.get(GROW); }
	public float spin() { return entityData.get(SPIN); }
	public long t0() { return entityData.get(T0); }
	public long t1() { return entityData.get(T1); }
	public Vec3 start() { Vector3f v = entityData.get(START); return new Vec3(v.x, v.y, v.z); }
	public Vec3 end() { Vector3f v = entityData.get(END); return new Vec3(v.x, v.y, v.z); }

	/** 0..1 through its motion; before it starts 0, after it arrived 1. pt is the render partial tick (the drawn position is one tick behind the game time). */
	public float progress(float pt) { return Mth.clamp(raw(pt), 0f, 1f); }

	/** Like progress but not clamped: negative while it waits (in motion lengths). */
	public float raw(float pt) {
		double t0 = t0(), t1 = t1();
		return (float) ((level().getGameTime() - 1 + pt - t0) / Math.max(1.0, t1 - t0));
	}

	/** 0..1 growth in over its first growTicks (smooth). */
	public float growth(float pt) {
		int g = growTicks();
		if (g <= 0) return 1f;
		float t = Mth.clamp((tickCount + pt) / g, 0f, 1f);
		return t * t * (3 - 2 * t);
	}

	/** The heart: it has arrived at its time, so it bursts. */
	public boolean bursting() { return model() == HEART && level().getGameTime() >= t1(); }

	/** It has arrived and lies still (a rock that landed): no more turning, its own clip stops where it is. The heart, the wave and the funnel keep going. */
	public boolean landed(float pt) {
		int m = model();
		return m != HEART && m != WAVE && m != TORNADO && kind() != STATIC && raw(pt) >= 1f;
	}

	/** Ticks since it arrived (0 before). */
	public float sinceLanding(float pt) { return (float) Math.max(0.0, level().getGameTime() - 1 + pt - t1()); }

	private Vec3 pathAt(double p) {
		return switch (kind()) {
			case LINE, FALL -> from.lerp(to, Math.pow(p, ease));
			case ARC -> from.lerp(to, p).add(0, arcH * 4 * p * (1 - p), 0);
			case RISE -> from.lerp(to, 1 - (1 - p) * (1 - p));
			default -> from;
		};
	}

	/** Turns to look along a to b (Minecraft yaw / pitch: it faces its -z model front the way it goes). */
	private void aim(Vec3 a, Vec3 b) {
		Vec3 d = b.subtract(a);
		double h = Math.sqrt(d.x * d.x + d.z * d.z);
		if (d.lengthSqr() < 1e-6) return;
		if (h > 1e-4) setYRot((float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG));
		setXRot((float) (-Mth.atan2(d.y, h) * Mth.RAD_TO_DEG));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) { clientTick(); return; }
		if (tickCount > 600) { discard(); return; }
		ServerLevel l = (ServerLevel) level();
		long now = l.getGameTime(), t0 = t0(), t1 = t1();
		if (!ended) {
			if (follow != null && follow.isAlive() && follow.level() == l && now < t1 - lock)
				to = (feet ? new Vec3(follow.getX(), Calamity.floorY(l, follow), follow.getZ()) : Fate.mid(follow)).add(offset);
			if (kind() != SHADOW) {
				double p = Mth.clamp((now - t0) / (double) Math.max(1, t1 - t0), 0, 1);
				Vec3 np = path != null ? path.apply((float) p) : pathAt(p);
				if (np != null && np.distanceToSqr(position()) > 1e-8) {
					Vec3 old = position();
					setPos(np);
					if (face) aim(old, np);
				}
			}
			if (tickFn != null) tickFn.accept(this);
			if (now >= t1) {
				ended = true;
				if (endFn != null) endFn.accept(this);
			}
		}
		if (ended && now >= t1 + linger && !isRemoved()) {
			if (linger > 0 && kind() != SHADOW) l.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 6, 0.3 * scale(), 0.2 * scale(), 0.3 * scale(), 0.02);
			discard();
		}
	}

	/** The trail of a flying piece, drawn by the client only (so the server sends nothing for it). */
	private void clientTick() {
		if (tickCount < 2 || kind() == SHADOW) return;
		long now = level().getGameTime();
		boolean moving = now >= t0() && now <= t1();
		RandomSource r = random;
		float sc = scale();
		double x = getX(), y = getY(), z = getZ();
		switch (model()) {
			case METEOR -> {
				if (!moving) { if (now <= t1() + 30 && tickCount % 2 == 0) level().addParticle(ParticleTypes.FLAME, x + r.nextGaussian() * 0.3, y + 0.2, z + r.nextGaussian() * 0.3, 0, 0.04, 0); break; }
				Vec3 d = end().subtract(start()).normalize();
				for (int i = 0; i < 3; i++) {
					double k = 0.4 + i * 0.7;
					double px = x - d.x * k + r.nextGaussian() * 0.15, py = y - d.y * k + r.nextGaussian() * 0.15, pz = z - d.z * k + r.nextGaussian() * 0.15;
					level().addParticle(i == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.FLAME, px, py, pz, -d.x * 0.1, -d.y * 0.1, -d.z * 0.1);
				}
				if (r.nextInt(3) == 0) level().addParticle(ParticleTypes.LAVA, x, y, z, 0, 0, 0);
			}
			case PLANE -> {
				if (!moving) break;
				Vec3 d = end().subtract(start()).normalize();
				level().addParticle(ParticleTypes.SMOKE, x - d.x * 0.7, y - d.y * 0.7, z - d.z * 0.7, 0, 0.01, 0);
				if (progress(0) > 0.55f) {
					level().addParticle(ParticleTypes.LARGE_SMOKE, x - d.x * 0.6, y - d.y * 0.6 + 0.1, z - d.z * 0.6, 0, 0.02, 0);
					if (tickCount % 2 == 0) level().addParticle(ParticleTypes.FLAME, x - d.x * 0.4, y - d.y * 0.4, z - d.z * 0.4, 0, 0, 0);
				}
			}
			case WAVE -> {
				if (!moving) break;
				float yaw = getYRot() * Mth.DEG_TO_RAD;
				double px = Mth.cos(yaw), pz = Mth.sin(yaw), fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
				for (int i = 0; i < 4; i++) {
					double s = (r.nextDouble() - 0.5) * 3.0 * sc;
					level().addParticle(ParticleTypes.SPLASH, x + px * s + fx * 0.6, y + 0.5 * sc + r.nextDouble() * 0.6, z + pz * s + fz * 0.6, fx * 0.1, 0.25, fz * 0.1);
				}
				level().addParticle(ParticleTypes.FALLING_WATER, x + px * (r.nextDouble() - 0.5) * 3 * sc, y + 0.7 * sc, z + pz * (r.nextDouble() - 0.5) * 3 * sc, 0, 0, 0);
			}
			case TORNADO -> {
				float g = growth(0);
				for (int i = 0; i < 4; i++) {
					double f = r.nextDouble();
					double h = (f - 0.5) * 2.5 * sc * g, rad = (0.15 + 0.85 * f) * 1.45 * sc * g;
					double a = r.nextDouble() * Mth.TWO_PI;
					double ca = Math.cos(a), sa = Math.sin(a);
					level().addParticle(i == 0 ? ParticleTypes.ASH : ParticleTypes.CLOUD, x + ca * rad, y + h, z + sa * rad, -sa * 0.25, 0.04, ca * 0.25);
				}
			}
			case ICICLE -> {
				if (moving && tickCount % 2 == 0) level().addParticle(ParticleTypes.SNOWFLAKE, x, y + 0.3, z, 0, 0.02, 0);
			}
			default -> {}
		}
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation BURST = RawAnimation.begin().thenPlayAndHold("burst");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> {
			CalamityEntity e = s.getAnimatable();
			if (e.model() == HEART) {
				if (e.bursting()) return s.setAndContinue(BURST);
				// the beat slows toward the end
				s.getController().setAnimationSpeed(1.7 - 1.1 * e.progress((float) s.getPartialTick()));
			}
			// a piece that has landed lies still (its rest pose; the snap hides in the impact)
			if (e.landed((float) s.getPartialTick())) return PlayState.STOP;
			return s.setAndContinue(IDLE);
		}));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	// ---------------------------------------------------------------- plain entity

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, (byte) STATIC);
		b.define(MODEL, (byte) NONE);
		b.define(START, new Vector3f());
		b.define(END, new Vector3f());
		b.define(T0, 0L);
		b.define(T1, 1L);
		b.define(SCALE, 1f);
		b.define(GROW, 0);
		b.define(SPIN, 0f);
	}

	/** The funnel and the wave are big: the culling box must hold them. */
	@Override
	public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(Math.max(1.5, 3.2 * scale())); }

	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
