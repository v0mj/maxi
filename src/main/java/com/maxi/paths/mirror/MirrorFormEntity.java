package com.maxi.paths.mirror;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * One piece of liquid chrome that a Mirror skill leaves standing (plan 2026-12-03-mirror-path, Task 4). Not living, not saved. It only
 * carries state; the rules (what a wall reflects, what the prison does) live in MirrorWall, MirrorLance, MirrorPrison and MirrorFlow,
 * which move and end it. MirrorFormRenderer draws it in chrome. The kinds:
 * <ul>
 *   <li>WALL: the curved mirror wall (geo/mirror_wall, clips rise / melt / idle). size = width in blocks, height = height in blocks.</li>
 *   <li>LANCE: the arm run out into a spike (geo/mirror_lance, clips grow / idle). size = its length in blocks, drawn along yaw / pitch;
 *       height = how thick (1 = a lance's own, less for the sonic boom and the beam); mode RUN = it reels (a ripple runs along it).</li>
 *   <li>PANEL: one wall of the cabinet (geo/mirror_panel, clips rise / melt / idle). size = half the width of the box, height = the height scale.</li>
 *   <li>FLOW: the puddle a walker melts into and flows as (geo/mirror_puddle); mode MELT / FLOW / FORM, owner = the walker.</li>
 *   <li>CLONE: a chrome reflection of the cabinet's prisoner, stepping out of a panel (target = the prisoner); size = half the box, aux = the slot.</li>
 *   <li>CROWN: a splash crown (geo/mirror_splash, clips burst / idle). size = its scale.</li>
 * </ul>
 */
public class MirrorFormEntity extends Entity implements GeoEntity {
	public static final int WALL = 0, LANCE = 1, PANEL = 2, FLOW = 3, CLONE = 4, CROWN = 5;
	/** FLOW modes (FOOT: the short-lived puddle a wall or panel rises out of, size = how wide; the LANCE uses RUN for 'reeling'). */
	public static final int MELT = 0, RUN = 1, FORM = 2, FOOT = 3;
	/** Ticks of the melt clips (rise 0.6 s, wall melt 0.7 s, panel melt 0.5 s): a wall or panel is told to melt this long before its end. */
	public static final int MELT_TICKS = 14;

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> AUX = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.FLOAT);
	/** Game time of the last strike on it (a reflection, a punch) for the client's flare. */
	private static final EntityDataAccessor<Long> HIT = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.LONG);
	/** Game time the current mode began. */
	private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(MirrorFormEntity.class, EntityDataSerializers.LONG);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public MirrorFormEntity(EntityType<? extends MirrorFormEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Makes a piece and puts it in the world. life = ticks until it is gone (a wall or panel melts in the last {@link #MELT_TICKS}). */
	public static MirrorFormEntity spawn(ServerLevel l, int kind, Vec3 at, float yaw, float pitch, int ownerId, int life) {
		MirrorFormEntity e = new MirrorFormEntity(ModEntities.MIRROR_FORM, l);
		e.entityData.set(KIND, kind);
		e.entityData.set(OWNER, ownerId);
		e.entityData.set(LIFE, life);
		e.entityData.set(HIT, -1000L);
		e.entityData.set(SINCE, l.getGameTime());
		e.setPos(at);
		e.xo = at.x; e.yo = at.y; e.zo = at.z;
		e.setYRot(yaw);
		e.setXRot(pitch);
		e.yRotO = yaw;
		e.xRotO = pitch;
		l.addFreshEntity(e);
		return e;
	}

	// ---------------------------------------------------------------- reading and setting

	public int kind() { return entityData.get(KIND); }
	public int ownerId() { return entityData.get(OWNER); }
	public int targetId() { return entityData.get(TARGET); }
	public int life() { return entityData.get(LIFE); }
	public int mode() { return entityData.get(MODE); }
	public float size() { return entityData.get(SIZE); }
	public float height() { return entityData.get(HEIGHT); }
	public float aux() { return entityData.get(AUX); }
	public long hitTime() { return entityData.get(HIT); }
	public long since() { return entityData.get(SINCE); }
	/** Ticks left of its life (never below 0). */
	public int remaining() { return Math.max(0, life() - tickCount); }
	/** A wall or panel in its last ticks: it melts back into the ground. */
	public boolean melting() { return remaining() <= MELT_TICKS; }

	public Entity owner() { return level().getEntity(ownerId()); }
	public Entity target() { return level().getEntity(targetId()); }

	public MirrorFormEntity target(int id) { entityData.set(TARGET, id); return this; }
	public MirrorFormEntity size(float v) { entityData.set(SIZE, v); return this; }
	public MirrorFormEntity height(float v) { entityData.set(HEIGHT, v); return this; }
	public MirrorFormEntity aux(float v) { entityData.set(AUX, v); return this; }
	public void mode(int m) { entityData.set(MODE, m); entityData.set(SINCE, level().getGameTime()); }
	/** It was struck: the client lets it flare. */
	public void struck() { entityData.set(HIT, level().getGameTime()); }
	/** Ends it in n ticks from now (the melt of a wall or panel starts MELT_TICKS before the end, so pass at least that for a clean melt). */
	public void endIn(int n) { entityData.set(LIFE, tickCount + Math.max(1, n)); }

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && tickCount > life()) discard();
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation RISE = RawAnimation.begin().thenPlay("rise").thenLoop("idle");
	private static final RawAnimation MELT_ANIM = RawAnimation.begin().thenPlay("melt");
	private static final RawAnimation GROW = RawAnimation.begin().thenPlay("grow").thenLoop("idle");
	private static final RawAnimation BURST = RawAnimation.begin().thenPlay("burst").thenLoop("idle");
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(switch (kind()) {
			case WALL, PANEL -> melting() ? MELT_ANIM : RISE;
			case LANCE -> GROW;
			case CROWN -> BURST;
			default -> IDLE;
		})));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	// ---------------------------------------------------------------- plain entity

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, WALL);
		b.define(OWNER, -1);
		b.define(TARGET, -1);
		b.define(LIFE, 20);
		b.define(MODE, MELT);
		b.define(SIZE, 1f);
		b.define(HEIGHT, 1f);
		b.define(AUX, 0f);
		b.define(HIT, -1000L);
		b.define(SINCE, 0L);
	}

	/** The wall and the lance are big, the clone stands off to the side of the entity: a wide box so none of them is culled early. */
	@Override
	public AABB getBoundingBoxForCulling() {
		double r = switch (kind()) {
			case LANCE -> size() + 2;
			case WALL -> size() * 0.5 + 2;
			case FLOW -> 3;
			default -> 4;
		};
		return getBoundingBox().inflate(r, 3.5, r);
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean hurt(DamageSource source, float amount) { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
