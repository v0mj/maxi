package com.maxi.paths.mirror;

import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import com.maxi.fx.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A chrome double of a Mirror walker (Spiegelbild). Not living, not saved, no AI: it is the walker's mirror image. It stands in a
 * ring round its owner at one of four slots (+-60, +-120 degrees off the facing, 2.2 blocks) and is the owner reflected across the
 * vertical plane half way between them, so left and right are swapped and every move is copied. The client draws it as the owner's
 * own model (vanilla player or player rig, items and armour included) in liquid chrome (MirrorDoubleRenderer), from exactly that
 * reflection every frame; the entity itself only carries the state (what it is doing and since when) and the three numbers that
 * make the plane (smoothed facing, distance, height step).
 * <p>
 * The life of a double: FORM (it rises out of a puddle, 8 ticks) - STAND (it copies the owner; here it can echo) - SINK (the metal runs
 * back into a puddle) - FLOW (the puddle runs along the ground to where the double belongs, or, at the end of its time, to the owner)
 * - FORM again. A double that is left behind by more than a block (a teleport, a long jump) sinks and flows after its owner; one that
 * reaches the end of its time sinks, flows into the owner and is gone with a splash. Doubles take no damage: what hits them splashes
 * (a hole that closes again) and, while the owner's parry window is open, is thrown back.
 * <p>
 * The server logic around them (casting, the echo of blows and spells, the registry) is MirrorDoubles.
 */
public class MirrorDouble extends Entity implements GeoEntity {
	public static final int FORM = 0, STAND = 1, SINK = 2, FLOW = 3;
	/** Slot angles off the owner's facing in degrees, positive = to the right: two in front, then two behind (third, fourth). */
	public static final float[] SLOT_DEG = {60f, -60f, 120f, -120f};
	public static final int SINK_TICKS = 6;
	/** A double that is more than this far from its place sinks and flows after it (teleports, blinks). */
	static final double JUMP = 1.6;
	/** Most the ring may turn per tick (degrees): a flick of the camera swings the doubles round instead of throwing them. */
	static final float MAX_TURN = 24f;

	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Boolean> ENDING = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> RING_YAW = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> REACH = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DY = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.FLOAT);
	/** Game time of the last hit it took (it splashed) and where, relative to its feet. */
	private static final EntityDataAccessor<Long> HIT_TIME = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Vector3f> HIT_AT = SynchedEntityData.defineId(MirrorDouble.class, EntityDataSerializers.VECTOR3);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	// server
	long endAt;
	private float ringYaw, reach, dy;
	private long lastEcho;

	// client: the synched numbers, one tick apart, so the renderer can interpolate
	public float ringYawO, ringYawC, reachO, reachC, dyO, dyC;
	private boolean clientInit;

	public MirrorDouble(EntityType<? extends MirrorDouble> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	// ---------------------------------------------------------------- creating

	/** A double of p at slot, rising out of a puddle at its place; it lives until game time endAt. */
	static MirrorDouble spawn(ServerPlayer p, int slot, long endAt) {
		ServerLevel l = p.serverLevel();
		MirrorDouble m = new MirrorDouble(ModEntities.MIRROR_DOUBLE, l);
		m.entityData.set(OWNER, p.getId());
		m.entityData.set(SLOT, slot);
		m.endAt = endAt;
		m.ringYaw = Mth.wrapDegrees(p.getYRot());
		m.reach = m.clippedReach(p);
		m.dy = m.floorStep(p);
		m.entityData.set(RING_YAW, m.ringYaw);
		m.entityData.set(REACH, m.reach);
		m.entityData.set(DY, m.dy);
		m.entityData.set(MODE, FORM);
		m.entityData.set(SINCE, l.getGameTime());
		m.entityData.set(HIT_TIME, -1000L);
		Vec3 at = m.target(p);
		m.setPos(at);
		m.xo = at.x; m.yo = at.y; m.zo = at.z;
		l.addFreshEntity(m);
		return m;
	}

	// ---------------------------------------------------------------- reading

	public int ownerId() { return entityData.get(OWNER); }
	public int slot() { return entityData.get(SLOT) & 3; }
	public int mode() { return entityData.get(MODE); }
	/** Game time the current mode began. */
	public long since() { return entityData.get(SINCE); }
	/** The end of its time has come: it is on its way back into the owner. */
	public boolean ending() { return entityData.get(ENDING); }
	public long hitTime() { return entityData.get(HIT_TIME); }
	public Vector3f hitAt() { return entityData.get(HIT_AT); }
	/** It copies the owner right now (can echo a blow or a spell). */
	public boolean standing() { return mode() == STAND && !ending() && !isRemoved(); }

	public Entity owner() { return level().getEntity(ownerId()); }

	/** The horizontal unit vector from the owner towards this slot (the normal of the mirror plane). */
	public static Vec3 slotNormal(float ringYawDeg, int slot) {
		double y = Math.toRadians(ringYawDeg), a = Math.toRadians(SLOT_DEG[slot & 3]);
		double fx = -Math.sin(y), fz = Math.cos(y), rx = -Math.cos(y), rz = -Math.sin(y);
		return new Vec3(fx * Math.cos(a) + rx * Math.sin(a), 0, fz * Math.cos(a) + rz * Math.sin(a));
	}

	/** Where the owner's mirror image stands: reflect the owner's feet across the plane. */
	private Vec3 target(Entity o) {
		Vec3 n = slotNormal(ringYaw, slot());
		return new Vec3(o.getX() + n.x * reach, o.getY() + dy, o.getZ() + n.z * reach);
	}

	/** Exact image position for the client (from its own smoothed numbers). */
	public Vec3 imagePos(Entity o, float pt) {
		Vec3 n = slotNormal(Mth.rotLerp(pt, ringYawO, ringYawC), slot());
		float r = Mth.lerp(pt, reachO, reachC);
		Vec3 p = o.getPosition(pt);
		return new Vec3(p.x + n.x * r, p.y + Mth.lerp(pt, dyO, dyC), p.z + n.z * r);
	}

	/** The normal of the mirror plane for the client. */
	public Vec3 imageNormal(float pt) { return slotNormal(Mth.rotLerp(pt, ringYawO, ringYawC), slot()); }

	// ---------------------------------------------------------------- the ring

	/** The distance to the image, shortened where a wall stands in between. */
	private float clippedReach(Entity o) {
		float want = Mirror.v("mirror_doubles_ring");
		Vec3 n = slotNormal(ringYaw, slot());
		Vec3 from = o.position().add(0, 1.0, 0), to = from.add(n.scale(want + 0.4));
		var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, o));
		if (hit.getType() == HitResult.Type.MISS) return want;
		return Mth.clamp((float) hit.getLocation().distanceTo(from) - 0.5f, 0.8f, want);
	}

	/** How much higher or lower than the owner the ground is at the image's place (the image walks on the ground, but jumps with the owner). */
	private float floorStep(Entity o) {
		Vec3 n = slotNormal(ringYaw, slot());
		double fo = floorY(level(), o.getX(), o.getY() + 0.6, o.getZ(), 3.5);
		double ft = floorY(level(), o.getX() + n.x * reach, o.getY() + 1.2, o.getZ() + n.z * reach, 4.8);
		if (Double.isNaN(fo) || Double.isNaN(ft)) return 0f;
		return (float) Mth.clamp(ft - fo, -2.5, 1.3);
	}

	/** The top of the highest solid shape in the column of (x, z), searching down from y; NaN if there is none within down blocks. */
	static double floorY(Level l, double x, double y, double z, double down) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int top = Mth.floor(y), bottom = Mth.floor(y - down);
		for (int by = top; by >= bottom; by--) {
			m.set(Mth.floor(x), by, Mth.floor(z));
			BlockState s = l.getBlockState(m);
			VoxelShape sh = s.getCollisionShape(l, m);
			if (!sh.isEmpty()) return by + sh.max(Direction.Axis.Y);
		}
		return Double.NaN;
	}

	// ---------------------------------------------------------------- the server's tick

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) clientTick();
		else serverTick();
	}

	private void serverTick() {
		ServerLevel l = (ServerLevel) level();
		Entity oe = owner();
		if (!(oe instanceof ServerPlayer o) || !o.isAlive() || o.isSpectator() || o.level() != l || !MagicState.get(o).has(PathType.MIRROR)) {
			MirrorDoubles.fxMelt(l, position(), 0.8f);
			discard();
			return;
		}
		long now = l.getGameTime();

		// the ring: the facing is followed with a turn limit, so a flick of the camera swings the doubles round
		float diff = Mth.wrapDegrees(o.getYRot() - ringYaw);
		ringYaw = Mth.wrapDegrees(ringYaw + Mth.clamp(diff * 0.3f, -MAX_TURN, MAX_TURN));
		reach += (clippedReach(o) - reach) * (reach > clippedReach(o) ? 0.6f : 0.25f);
		dy += (floorStep(o) - dy) * 0.4f;
		entityData.set(RING_YAW, ringYaw);
		entityData.set(REACH, reach);
		entityData.set(DY, dy);

		if (!ending() && now >= endAt) {
			entityData.set(ENDING, true);
			if (mode() == STAND || mode() == FORM) sink(now);
		}
		Vec3 target = target(o);
		switch (mode()) {
			case FORM -> {
				follow(target);
				if (now - since() >= Math.max(2, Mirror.ti("mirror_doubles_form_ticks"))) {
					setMode(STAND, now);
					MirrorDoubles.fxHarden(l, position());
				}
			}
			case STAND -> {
				if (ending() || position().distanceToSqr(target) > JUMP * JUMP) { sink(now); return; }
				follow(target);
			}
			case SINK -> { if (now - since() >= SINK_TICKS) setMode(FLOW, now); }
			default -> flow(l, o, target, now);
		}
	}

	private void setMode(int m, long now) {
		entityData.set(MODE, m);
		entityData.set(SINCE, now);
	}

	private void sink(long now) {
		setMode(SINK, now);
		MirrorDoubles.fxMelt(level(), position(), 0.7f);
	}

	private void follow(Vec3 t) {
		if (t.distanceToSqr(position()) > 1e-8) setPos(t);
	}

	/** The puddle runs along the ground to where the double belongs (or to the owner when its time is up) and re-forms (or splashes away). */
	private void flow(ServerLevel l, ServerPlayer o, Vec3 target, long now) {
		Vec3 goal = ending() ? o.position() : target;
		Vec3 d = goal.subtract(position());
		double dist = d.horizontalDistance();
		double leash = Math.max(2.0, Mirror.v("mirror_doubles_leash"));
		double speed = Mth.clamp(0.8 + Math.max(0, dist - leash) * 0.12, 0.8, 3.0);
		if (!ending() && dist > leash * 4) {
			// too far to flow after: it comes up again where it belongs
			setPos(target);
			setMode(FORM, now);
			MirrorDoubles.fxForm(l, position());
			return;
		}
		if (dist <= Math.max(0.9, speed) && Math.abs(d.y) < 2.5) {
			if (ending()) {
				MirrorDoubles.fxArrive(l, o);
				discard();
				return;
			}
			setPos(target);
			setMode(FORM, now);
			MirrorDoubles.fxForm(l, position());
			return;
		}
		Vec3 dir = new Vec3(d.x, 0, d.z).normalize();
		double nx = getX() + dir.x * speed, nz = getZ() + dir.z * speed;
		double fy = floorY(l, nx, getY() + 1.5, nz, 4.0);
		double ny = Double.isNaN(fy) ? getY() + Mth.clamp(goal.y - getY(), -0.3, 0.3) : fy;
		setPos(nx, ny, nz);
		// the stream leaves drops behind it
		if (tickCount % 2 == 0) {
			Fx.send(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f, 18, 1f), position().add(0, 0.12, 0), 1, 0.15, 0.02);
		}
	}

	/** A blow, a shot or a spell hit it: it splashes (a hole at the spot that closes again), takes no harm. */
	void struck(Vec3 at) {
		long now = level().getGameTime();
		if (now - entityData.get(HIT_TIME) < 3) return;
		entityData.set(HIT_TIME, now);
		Vec3 rel = at.subtract(position());
		entityData.set(HIT_AT, new Vector3f((float) rel.x, (float) rel.y, (float) rel.z));
		MirrorDoubles.fxSplash(level(), at);
	}

	/** Ends it now: the metal runs back into the owner (a recast does not call this; the end of the time does it by itself). */
	void end() {
		endAt = Math.min(endAt, level().getGameTime());
	}

	/** Game time at which it last echoed a blow (the owner's rhythm: no double strikes twice for one hit). */
	long lastEcho() { return lastEcho; }
	void echoed(long now) { lastEcho = now; }

	// ---------------------------------------------------------------- the client's tick

	private void clientTick() {
		float ry = entityData.get(RING_YAW), re = entityData.get(REACH), d = entityData.get(DY);
		if (!clientInit) {
			ringYawO = ringYawC = ry; reachO = reachC = re; dyO = dyC = d;
			clientInit = true;
		} else {
			ringYawO = ringYawC; reachO = reachC; dyO = dyC;
			ringYawC = ry; reachC = re; dyC = d;
		}
		// metal runs off the body: a bead now and then while it stands, a stream of them while it climbs out of the puddle
		Entity o = owner();
		Vec3 base = o != null ? imagePos(o, 1f) : position();
		int mode = mode();
		if (mode == STAND && random.nextInt(16) == 0) drip(base.add((random.nextDouble() - 0.5) * 0.5, 0.65 + random.nextDouble() * 0.4, (random.nextDouble() - 0.5) * 0.5));
		else if (mode == FORM && random.nextInt(2) == 0) {
			double k = Mth.clamp((level().getGameTime() - since()) / 8.0, 0.0, 1.0);
			drip(base.add((random.nextDouble() - 0.5) * 0.6, 0.1 + 1.7 * k * random.nextDouble(), (random.nextDouble() - 0.5) * 0.6));
		}
	}

	private void drip(Vec3 at) {
		level().addParticle(new com.maxi.fx.GlowOptions(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f + random.nextFloat() * 0.5f, 26, 1f), at.x, at.y, at.z, 0, 0, 0);
	}

	// ---------------------------------------------------------------- GeckoLib (the puddle)

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(IDLE)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	// ---------------------------------------------------------------- plain entity

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1);
		b.define(SLOT, 0);
		b.define(MODE, FORM);
		b.define(SINCE, 0L);
		b.define(ENDING, false);
		b.define(RING_YAW, 0f);
		b.define(REACH, 2.2f);
		b.define(DY, 0f);
		b.define(HIT_TIME, -1000L);
		b.define(HIT_AT, new Vector3f(0, 1, 0));
	}

	/** The renderer draws the image from the owner's place, which can be a little way from where this entity is. */
	@Override
	public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2.5, 1.0, 2.5); }

	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean hurt(DamageSource source, float amount) { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
