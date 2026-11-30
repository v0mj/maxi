package com.maxi.paths.light;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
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
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * One light effect, drawn on the client as glowing light. Server behaviour of lasting effects runs
 * in {@link LightSkills#tickEffect}.
 * <ul>
 * <li>BEAM: a laser through the synced points</li>
 * <li>FLASH: a blinding burst</li>
 * <li>BOLT: one light bullet flying from points[0] to points[1] in size() ticks</li>
 * <li>DASH: the streak left by moving at the speed of light</li>
 * <li>MIRROR: a mirror of light flashing up where you vanish and appear</li>
 * <li>SWORD: a sword of light sweeping round the owner</li>
 * <li>DAWN: warm light rising round the owner</li>
 * <li>CHANNEL: the held laser from the owner's finger</li>
 * <li>SUN: a sun of light above the owner raining bullets</li>
 * <li>HALO: a ring of light round the owner</li>
 * <li>BLAST: the explosion where light hits</li>
 * <li>SLASH: one quick cut of the light sword on an empty-hand swing (size &lt; 0 cuts the other way)</li>
 * <li>FORM: the owner turned into pure light, flying</li>
 * <li>SCORCH: glowing cracks burnt into the ground where light hit</li>
 * <li>DOMAIN: a crisp lens of light on the ground, filled with branching glowing veins</li>
 * </ul>
 */
public class LightEntity extends Entity implements GeoEntity {
	public static final int BEAM = 0, FLASH = 1, BOLT = 2, DASH = 3, MIRROR = 4, SWORD = 5, DAWN = 6, CHANNEL = 7, SUN = 8, HALO = 9, BLAST = 10, SLASH = 11, FORM = 12, SCORCH = 13, DOMAIN = 14;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(LightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(LightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(LightEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(LightEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<CompoundTag> PTS = SynchedEntityData.defineId(LightEntity.class, EntityDataSerializers.COMPOUND_TAG);

	private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
	public float power = 1;
	/** Server only: who the sword already struck. */
	public final java.util.Set<Integer> swept = new java.util.HashSet<>();
	public boolean follow;

	public LightEntity(EntityType<? extends LightEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static LightEntity spawn(ServerLevel l, int kind, Entity owner, Vec3 at, float size, int life, List<Vec3> pts) {
		LightEntity e = new LightEntity(ModEntities.LIGHT, l);
		e.setPos(at);
		e.setYRot(owner.getYRot());
		e.setXRot(owner.getXRot());
		e.entityData.set(KIND, kind);
		e.entityData.set(OWNER, owner.getId());
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		if (pts != null) {
			ListTag lt = new ListTag();
			for (Vec3 v : pts) { lt.add(DoubleTag.valueOf(v.x)); lt.add(DoubleTag.valueOf(v.y)); lt.add(DoubleTag.valueOf(v.z)); }
			CompoundTag t = new CompoundTag();
			t.put("p", lt);
			e.entityData.set(PTS, t);
		}
		l.addFreshEntity(e);
		return e;
	}

	public int kind() { return entityData.get(KIND); }
	public int ownerId() { return entityData.get(OWNER); }
	public int life() { return entityData.get(LIFE); }
	public float size() { return entityData.get(SIZE); }
	public void setLife(int v) { entityData.set(LIFE, v); }
	public Entity owner() { return level().getEntity(ownerId()); }

	public List<Vec3> points() {
		ListTag lt = entityData.get(PTS).getList("p", Tag.TAG_DOUBLE);
		List<Vec3> out = new ArrayList<>();
		for (int i = 0; i + 2 < lt.size(); i += 3) out.add(new Vec3(lt.getDouble(i), lt.getDouble(i + 1), lt.getDouble(i + 2)));
		return out;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, BEAM);
		b.define(OWNER, -1);
		b.define(LIFE, 20);
		b.define(SIZE, 1f);
		b.define(PTS, new CompoundTag());
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		Entity o = owner();
		if (tickCount > life() || o == null || !o.isAlive()) { discard(); return; }
		if (follow) setPos(o.position());
		LightSkills.tickEffect((ServerLevel) level(), this, o);
	}

	/** The kinds drawn with a Blockbench model (GeckoLib) on top of the light cubes, or null. */
	public String modelName() {
		return switch (kind()) {
			case SWORD -> "light_sword";
			case MIRROR -> "light_mirror";
			default -> null;
		};
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "idle", 0, state -> {
			String m = modelName();
			return m == null ? PlayState.STOP : state.setAndContinue(RawAnimation.begin().thenLoop("animation." + m + ".idle"));
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
