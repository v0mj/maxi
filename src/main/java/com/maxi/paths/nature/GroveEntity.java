package com.maxi.paths.nature;

import com.maxi.fx.GlowOptions;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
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
 * One entity for every visible piece of the druid. kind picks the Blockbench model (MODELS) and the
 * server behaviour (Druid.tickEffect); owner is the caster's id, target the entity a root or hand holds.
 */
public class GroveEntity extends Entity implements GeoEntity {
	public static final int SEED = 0, THORNS = 1, ROOTS = 2, TREE = 3, FRUIT = 4, WALL = 5, BLOSSOM = 6, GIANT = 7, GROVE = 8, COCOON = 9, SPRING = 10;
	/** Model file (geo/ and animations/) per kind. */
	public static final String[] MODELS = {"grove_orb", "grove_thorns", "grove_roots", "grove_tree", "grove_orb", "grove_wall",
			"grove_blossom", "grove_giant", "grove_circle", "grove_cocoon", "grove_circle"};

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);
	/** Rebirth cocoon: 0 = closed (wrap, pulse), 1 = blooming open. */
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(GroveEntity.class, EntityDataSerializers.INT);

	/** Server-only state. */
	public boolean follow, part;
	public float power = 1f;
	public Vec3 velocity = Vec3.ZERO;
	public double reach;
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
	public int phase() { return entityData.get(PHASE); }
	public void setPhase(int phase) { entityData.set(PHASE, phase); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, SEED);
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
		if (tickCount > life() || (ownerId() >= 0 && (o == null || !o.isAlive()))) { Druid.onEnd((ServerLevel) level(), this, o); discard(); return; }
		if (follow && o != null) { setPos(o.position()); setYRot(o.getYRot()); }
		Druid.tickEffect((ServerLevel) level(), this, o);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 2, s -> {
			// every piece (docs/life-style.md): grow, then idle; wither over its last ticks (the tree over 24, the rest
			// over 12, as long as the renderer's sap fade). Life is synced, so every client switches on its own
			if (kind() != COCOON) return s.setAndContinue(life() - tickCount <= (kind() == TREE ? WITHER_TICKS : WITHER_TICKS_SMALL) ? WITHER : GROW);
			// the rebirth cocoon: petals close round the fallen player, a heartbeat of light, then it blooms open
			return s.setAndContinue(phase() == 1 ? COCOON_BLOOM : COCOON_HOLD);
		}).setSoundKeyframeHandler(ev -> keyframeSound(ev.getKeyframeData().getSound()))
				.setParticleKeyframeHandler(ev -> keyframeParticles(ev.getKeyframeData().getEffect())));
	}

	/** Ticks of life left when a tree starts to wither (the wither clip is 1.2 s). */
	public static final int WITHER_TICKS = 24;
	/** Ticks of life left when any other piece (not the cocoon) starts to wither (its wither clip is 0.6 s). */
	public static final int WITHER_TICKS_SMALL = 12;
	private static final RawAnimation GROW = RawAnimation.begin().thenPlay("grow").thenLoop("idle");
	private static final RawAnimation WITHER = RawAnimation.begin().thenPlayAndHold("wither");
	private static final RawAnimation COCOON_HOLD = RawAnimation.begin().thenPlay("wrap").thenLoop("pulse");
	private static final RawAnimation COCOON_BLOOM = RawAnimation.begin().thenPlayAndHold("bloom");

	/** Client: a sound keyframe of the clip (maxi:life.grow, ...), played where the piece stands. Unknown ids are skipped. */
	private void keyframeSound(String id) {
		ResourceLocation rl = id == null ? null : ResourceLocation.tryParse(id);
		if (rl == null) return;
		BuiltInRegistries.SOUND_EVENT.getOptional(rl).ifPresent(snd ->
				com.maxi.fx.Sfx.playKey(level(), getX(), getY() + 1, getZ(), snd, SoundSource.PLAYERS, 0.8f, 0.95f + random.nextFloat() * 0.1f));
	}

	/** Leaf tint: the painted life_leaf sprites carry their own green. */
	static final int LEAF_TINT = 0xFFFFFF;

	/**
	 * Client: a particle keyframe. maxi:life_leaf = leaves tumbling from the crown, life_petal = petals drifting off it,
	 * life_pollen = pollen rising along the trunk, life_splinter = bark splinters flying off the foot. Any other plain
	 * particle id puffs a few at mid height; unknown ids are skipped.
	 */
	private void keyframeParticles(String effect) {
		ResourceLocation rl = effect == null ? null : ResourceLocation.tryParse(effect.contains(":") ? effect : "maxi:" + effect);
		ParticleType<?> type = rl == null ? null : BuiltInRegistries.PARTICLE_TYPE.getOptional(rl).orElse(null);
		if (type == null) return;
		float s = size(), h = kind() == TREE ? 4f * s : 1.2f * s;
		if (type == ModParticles.LIFE_LEAF || type == ModParticles.LIFE_PETAL) {
			boolean leaf = type == ModParticles.LIFE_LEAF;
			GlowOptions o = new GlowOptions(leaf ? ModParticles.LIFE_LEAF : ModParticles.LIFE_PETAL, leaf ? LEAF_TINT : 0xFFFFFF, 1.2f, leaf ? 60 : 50, 0);
			for (int i = 0; i < (leaf ? 5 : 4); i++)
				spawn(o, 1.4 * s, h * (0.6 + 0.35 * random.nextDouble()), (random.nextDouble() - 0.5) * 0.04, 0, (random.nextDouble() - 0.5) * 0.04);
		} else if (type == ModParticles.LIFE_POLLEN) {
			GlowOptions o = new GlowOptions(ModParticles.LIFE_POLLEN, 0xFFFFFF, 0.6f, 40, -0.03f);
			for (int i = 0; i < 5; i++) spawn(o, 0.7 * s, h * (0.1 + 0.6 * random.nextDouble()), 0, 0.02, 0);
		} else if (type == ModParticles.LIFE_SPLINTER) {
			GlowOptions o = new GlowOptions(ModParticles.LIFE_SPLINTER, 0xFFFFFF, 1.2f, 14, 1.6f);
			for (int i = 0; i < 6; i++) {
				double a = random.nextDouble() * Math.PI * 2, v = 0.12 + random.nextDouble() * 0.1;
				spawn(o, 0.6 * s, 0.2, Math.cos(a) * v, 0.18 + random.nextDouble() * 0.12, Math.sin(a) * v);
			}
		} else if (type instanceof SimpleParticleType simple) {
			for (int i = 0; i < 3; i++) spawn(simple, 0.8 * s, h * 0.5, 0, 0.02, 0);
		}
	}

	/** One particle within a square of the given half-width around the piece, at the given height. */
	private void spawn(ParticleOptions o, double spread, double y, double vx, double vy, double vz) {
		level().addParticle(o, getX() + (random.nextDouble() - 0.5) * 2 * spread, getY() + y, getZ() + (random.nextDouble() - 0.5) * 2 * spread, vx, vy, vz);
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
