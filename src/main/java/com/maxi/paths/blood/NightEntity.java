package com.maxi.paths.blood;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
 * One entity for every visible piece of the vampire lord. kind picks the Blockbench model (MODELS)
 * and the server behaviour (Vampire.tickEffect); owner is the caster, target the foe a chain holds
 * or a servant hunts.
 */
public class NightEntity extends Entity implements GeoEntity {
	public static final int WAVE = 0, SLASH = 1, BATS = 2, MOON = 3, CHAINS = 4, CLOAK = 5, WINGS = 6, SERVANT = 7, CLOUD = 8, STREAM = 9;
	/** Model file (geo/ and animations/) per kind. */
	public static final String[] MODELS = {"night_wave", "night_slash", "night_bats", "night_moon", "night_chains", "night_wings", "night_wings", "night_servant", "night_cloud", "night_stream"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(NightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(NightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(NightEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(NightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(NightEntity.class, EntityDataSerializers.INT);
	/** Slash: 1 = mirrored (the back swing). Servant: 1 = striking. */
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(NightEntity.class, EntityDataSerializers.INT);

	/** Server-only state. */
	public boolean follow;
	public float power = 1f;
	public Vec3 velocity = Vec3.ZERO, offset = Vec3.ZERO;
	public int nextStrike;
	public final Set<Integer> hit = new HashSet<>();

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public NightEntity(EntityType<? extends NightEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static NightEntity spawn(ServerLevel l, int kind, Entity owner, Vec3 at, float size, int life) {
		NightEntity e = new NightEntity(ModEntities.NIGHT, l);
		e.setPos(at);
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		e.entityData.set(OWNER, owner == null ? -1 : owner.getId());
		// chains and the blood stream are aimed by the renderer, which needs them unturned
		if (owner != null && kind != STREAM && kind != CHAINS) e.setYRot(owner instanceof LivingEntity le ? le.yBodyRot : owner.getYRot());
		e.yRotO = e.getYRot();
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
	public int phase() { return entityData.get(PHASE); }
	public void setPhase(int phase) { entityData.set(PHASE, phase); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, WAVE);
		b.define(LIFE, 40);
		b.define(SIZE, 1f);
		b.define(OWNER, -1);
		b.define(TARGET, -1);
		b.define(PHASE, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		Entity o = owner();
		if (tickCount > life() || (ownerId() >= 0 && (o == null || !o.isAlive()))) { Vampire.onEnd((ServerLevel) level(), this, o); discard(); return; }
		if (follow && o != null) {
			setPos(o.position().add(offset));
			setYRot(o instanceof LivingEntity le ? le.yBodyRot : o.getYRot());
		}
		Vampire.tickEffect((ServerLevel) level(), this, o);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 2, s -> s.setAndContinue(kind() == CLOAK ? WRAP : kind() == SERVANT && phase() == 1 ? STRIKE : LOOP)));
	}

	private static final RawAnimation LOOP = RawAnimation.begin().then("loop", Animation.LoopType.DEFAULT);
	private static final RawAnimation WRAP = RawAnimation.begin().thenPlayAndHold("wrap");
	private static final RawAnimation STRIKE = RawAnimation.begin().thenPlay("strike");

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
