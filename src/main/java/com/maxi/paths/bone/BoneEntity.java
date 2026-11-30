package com.maxi.paths.bone;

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
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Set;

/**
 * One entity for every visible piece of the Bone path, each a Blockbench model (tools/gen_bone_models.js, client
 * BoneRenderer). kind picks model and server behaviour (Ossuary.tickEffect); owner is the caster's entity id; target the
 * entity a prison or armour sits on. Purely visual on the client: everything that hurts is decided on the server.
 */
public class BoneEntity extends Entity implements GeoEntity {
	public static final int PILLAR = 0, CRACKS = 1, PRISON = 2, ARMOR = 3, SHARD = 4, WINGS = 5, SOVEREIGN = 6, SENTINEL = 7;
	/** Model file (geo/bone_<model>.geo.json) per kind. */
	public static final String[] MODEL = {"pillar", "cracks", "prison", "armor", "shard", "wings", "sovereign", "sentinel"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(BoneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(BoneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(BoneEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(BoneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(BoneEntity.class, EntityDataSerializers.INT);

	/** Server-only state. */
	public boolean follow;
	public float power = 1f;
	public Vec3 velocity = Vec3.ZERO;
	/** A shard's prey (homes in on it), a pillar's victim. */
	public int prey = -1;
	/** Ticks a shard still circles before it fires; ticks until a sentinel's next shot. */
	public int wait;
	/** A shard's place in the ring it circles in before it fires; plates left on bone armour. */
	public int slot;
	/** A pillar raised by another effect (echo of the sovereign, the glaive's lunge): never splinters. */
	public boolean echo;
	public final Set<Integer> hit = new HashSet<>();

	private static final RawAnimation LOOP = RawAnimation.begin().thenLoop("loop");
	private static final RawAnimation RISE = RawAnimation.begin().thenPlay("rise").thenLoop("loop");
	private static final RawAnimation ASSEMBLE = RawAnimation.begin().thenPlay("assemble").thenLoop("loop");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public BoneEntity(EntityType<? extends BoneEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static BoneEntity spawn(ServerLevel l, int kind, Entity owner, Vec3 at, float size, int life) {
		BoneEntity e = new BoneEntity(ModEntities.BONE, l);
		e.setPos(at);
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		e.entityData.set(OWNER, owner == null ? -1 : owner.getId());
		if (owner != null) { e.setYRot(owner.getYRot()); e.yRotO = e.getYRot(); }
		l.addFreshEntity(e);
		return e;
	}

	public int kind() { return entityData.get(KIND); }
	public int life() { return entityData.get(LIFE); }
	public float size() { return entityData.get(SIZE); }
	public int ownerId() { return entityData.get(OWNER); }
	public Entity owner() { return level().getEntity(ownerId()); }
	public int targetId() { return entityData.get(TARGET); }
	public Entity target() { return level().getEntity(targetId()); }
	public void setTarget(Entity t) { entityData.set(TARGET, t == null ? -1 : t.getId()); }
	public void setLife(int life) { entityData.set(LIFE, life); }
	/** Ends the effect a few ticks from now (lets it sink or shatter away). */
	public void fadeOut(int ticks) { setLife(Math.min(life(), tickCount + ticks)); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, PILLAR);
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
		if (tickCount > life() || (ownerId() >= 0 && (o == null || !o.isAlive()))) {
			Ossuary.onEnd((ServerLevel) level(), this, o);
			discard();
			return;
		}
		if (follow && o != null) {
			setPos(o.position());
			float yaw = o instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : o.getYRot();
			setYRot(yaw);
		}
		Ossuary.tickEffect((ServerLevel) level(), this, o);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(switch (kind()) {
			case PRISON, WINGS, SOVEREIGN, SENTINEL -> RISE;
			case ARMOR -> ASSEMBLE;
			default -> LOOP;
		})));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
