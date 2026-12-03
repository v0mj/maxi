package com.maxi.paths.mirror;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The parry disc (MirrorParry): a round plate of liquid chrome held up in front of the caster while the reflection window is open
 * (model geo/mirror_disc.geo.json, clips form / idle). Not living, not saved. The server only keeps it next to its owner and
 * tells the client when it was struck (hit time, perfect or not); the client draws it from the owner's own view every frame
 * (MirrorDiscRenderer), so it never lags behind a turn of the head. The window itself lives in MirrorParry.
 * <p>
 * The disc's centre is the same point on both sides ({@link #center}): a little to the left of the line of sight, below it and a
 * good block ahead, so it reads as held on the forearm and does not hide the picture in first person. Projectiles that are
 * reflected snap onto that point.
 */
public class MirrorDiscEntity extends Entity implements GeoEntity {
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(MirrorDiscEntity.class, EntityDataSerializers.INT);
	/** Ticks the disc stays (the length of the parry window). */
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(MirrorDiscEntity.class, EntityDataSerializers.INT);
	/** Game time of the last strike on it, and whether that one was a perfect parry. */
	private static final EntityDataAccessor<Long> HIT = SynchedEntityData.defineId(MirrorDiscEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Boolean> PERFECT = SynchedEntityData.defineId(MirrorDiscEntity.class, EntityDataSerializers.BOOLEAN);

	/** Blocks ahead of the eye, to the right (negative = left) and up (negative = down) of the line of sight. */
	public static final double AHEAD = 1.2, RIGHT = -0.72, UP = -0.5; // front-left and low: it must not hide the picture

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public MirrorDiscEntity(EntityType<? extends MirrorDiscEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Makes the disc of p's window (not for longer than life ticks) and puts it in the world. */
	public static MirrorDiscEntity spawn(ServerPlayer p, int life) {
		ServerLevel l = p.serverLevel();
		MirrorDiscEntity e = new MirrorDiscEntity(ModEntities.MIRROR_DISC, l);
		e.entityData.set(OWNER, p.getId());
		e.entityData.set(LIFE, life);
		e.entityData.set(HIT, -1000L);
		e.setPos(center(p.getEyePosition(), p.getLookAngle()));
		e.setYRot(p.getYRot());
		e.setXRot(p.getXRot());
		l.addFreshEntity(e);
		return e;
	}

	/** Where the disc hangs for a caster whose eyes are at eye and who looks along look. */
	public static Vec3 center(Vec3 eye, Vec3 look) {
		Vec3 right = new Vec3(-look.z, 0, look.x);
		if (right.lengthSqr() < 1e-4) return eye.add(look.scale(AHEAD));
		right = right.normalize();
		Vec3 up = right.cross(look).normalize();
		return eye.add(look.scale(AHEAD)).add(right.scale(RIGHT)).add(up.scale(UP));
	}

	public Entity owner() { return level().getEntity(entityData.get(OWNER)); }
	public int life() { return entityData.get(LIFE); }
	public long hitTime() { return entityData.get(HIT); }
	public boolean perfect() { return entityData.get(PERFECT); }

	/** The disc was struck (a projectile or a blow was thrown back): the client lets it flare and ring. */
	public void struck(boolean perfect) {
		entityData.set(HIT, level().getGameTime());
		entityData.set(PERFECT, perfect);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		Entity o = owner();
		if (o == null || !o.isAlive() || o.level() != level() || tickCount > life() + 8) { discard(); return; }
		Vec3 c = center(o.getEyePosition(), o.getLookAngle());
		if (c.distanceToSqr(position()) > 1e-6) setPos(c);
		setYRot(o.getYRot());
		setXRot(o.getXRot());
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation FORM = RawAnimation.begin().thenPlay("form").thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(FORM)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	// ---------------------------------------------------------------- plain entity

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1);
		b.define(LIFE, 7);
		b.define(HIT, -1000L);
		b.define(PERFECT, false);
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
