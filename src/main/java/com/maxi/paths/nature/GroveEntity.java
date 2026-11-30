package com.maxi.paths.nature;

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
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;

/**
 * One entity for every visible piece of the druid. kind picks the Blockbench model (MODELS) and the
 * server behaviour (Druid.tickEffect); owner is the caster's id, target the entity a root or hand holds.
 */
public class GroveEntity extends Entity implements GeoEntity {
	public static final int SEED = 0, THORNS = 1, ROOTS = 2, TREE = 3, FRUIT = 4, WALL = 5, BLOSSOM = 6, GIANT = 7, GROVE = 8, HAND = 9, SPRING = 10;
	/** Model file (geo/ and animations/) per kind. */
	public static final String[] MODELS = {"grove_orb", "grove_thorns", "grove_roots", "grove_tree", "grove_orb", "grove_wall",
			"grove_blossom", "grove_giant", "grove_circle", "grove_hand", "grove_circle"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);

	/** Server-only state. */
	public boolean follow, part;
	public float power = 1f;
	public Vec3 velocity = Vec3.ZERO;
	public double reach;
	public int lastHeld;
	public final Set<Integer> hit = new HashSet<>();

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public GroveEntity(EntityType<? extends GroveEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static GroveEntity spawn(ServerLevel l, int kind, Entity owner, Vec3 at, float size, int life) {
		GroveEntity e = new GroveEntity(ModEntities.GROVE, l);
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
	public int targetId() { return entityData.get(TARGET); }
	public Entity owner() { return level().getEntity(ownerId()); }
	public Entity target() { return targetId() < 0 ? null : level().getEntity(targetId()); }
	public void setTarget(Entity t) { entityData.set(TARGET, t == null ? -1 : t.getId()); }
	public void setLife(int life) { entityData.set(LIFE, life); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, SEED);
		b.define(LIFE, 40);
		b.define(SIZE, 1f);
		b.define(OWNER, -1);
		b.define(TARGET, -1);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		Entity o = owner();
		if (tickCount > life() || (ownerId() >= 0 && (o == null || !o.isAlive()))) { Druid.onEnd((ServerLevel) level(), this, o); discard(); return; }
		if (follow && o != null) { setPos(o.position()); setYRot(o.getYRot()); }
		Druid.tickEffect((ServerLevel) level(), this, o);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(RawAnimation.begin().then("loop", Animation.LoopType.DEFAULT))));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
