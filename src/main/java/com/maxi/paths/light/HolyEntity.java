package com.maxi.paths.light;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;

/**
 * One entity for every visible piece of the Light paladin. kind picks the Blockbench model and the
 * server behaviour (Paladin.tickEffect); owner is the caster's entity id; target is a world point
 * (the throw's turning point, the judgement's strike point).
 */
public class HolyEntity extends Entity implements GeoEntity {
	public static final int CRACKS = 0, CONSECRATE = 1, HAMMER = 2, JUDGEMENT = 3, BASTION = 4, AVATAR = 5, AEGIS = 6, AWAKEN = 7;
	public static final String[] NAMES = {"cracks", "consecrate", "hammer", "judgement", "bastion", "avatar", "aegis", "awaken"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(HolyEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(HolyEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(HolyEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(HolyEntity.class, EntityDataSerializers.INT);

	/** Server-only state. */
	public boolean follow;
	public float power = 1f;
	public Vec3 target = Vec3.ZERO;
	public boolean returning;
	/** A judgement called by another effect (avatar, double strike): never calls further ones. */
	public boolean echo;
	public final Set<Integer> hit = new HashSet<>();

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public HolyEntity(EntityType<? extends HolyEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static HolyEntity spawn(ServerLevel l, int kind, Entity owner, Vec3 at, float size, int life) {
		HolyEntity e = new HolyEntity(ModEntities.HOLY, l);
		e.setPos(at);
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		e.entityData.set(OWNER, owner == null ? -1 : owner.getId());
		if (owner != null) e.setYRot(owner.getYRot());
		l.addFreshEntity(e);
		return e;
	}

	public int kind() { return entityData.get(KIND); }
	public int life() { return entityData.get(LIFE); }
	public float size() { return entityData.get(SIZE); }
	public int ownerId() { return entityData.get(OWNER); }
	public Entity owner() { return level().getEntity(ownerId()); }
	public void setLife(int life) { entityData.set(LIFE, life); }
	/** 0..1 through its life. */
	public float progress(float pt) { return Math.min(1f, (tickCount + pt) / Math.max(1, life())); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, CRACKS);
		b.define(LIFE, 40);
		b.define(SIZE, 1f);
		b.define(OWNER, -1);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		Entity o = owner();
		if (tickCount > life() || (ownerId() >= 0 && (o == null || !o.isAlive()))) { discard(); return; }
		if (follow && o != null) { setPos(o.position()); setYRot(o.getYRot()); }
		Paladin.tickEffect((ServerLevel) level(), this, o);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// every model has one looping clip named "loop" in its .animation.json
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(RawAnimation.begin().then("loop", Animation.LoopType.DEFAULT))));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
