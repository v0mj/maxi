package com.maxi.paths.decay;

import com.maxi.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
 * One entity for every visible piece of the Decay path's spells, each a Blockbench model (tools/gen_decay_models.js, client
 * DecayRenderer): kind picks the model and what it does on the server (DecaySkills.tickEffect). Animations: "rise" once,
 * then "loop"; the last END ticks of its life play "end" (it sinks, crumbles, closes). Purely visual on the client.
 */
public class DecayEntity extends Entity implements GeoEntity {
	public static final int GROUND = 0, ROOTS = 1, CLOUD = 2, WAVE = 3, HAND = 4, BLIGHT = 5, VERDICT = 6;
	/** Model file (geo/decay_<model>.geo.json) per kind. */
	public static final String[] MODEL = {"ground", "roots", "cloud", "wave", "hand", "blight", "verdict"};
	/** Ticks at the end of its life the "end" clip takes. */
	public static final int END = 12;

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(DecayEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(DecayEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(DecayEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(DecayEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(DecayEntity.class, EntityDataSerializers.INT);

	/** Server-only state. */
	public float power = 1f;
	public Vec3 velocity = Vec3.ZERO, anchor = Vec3.ZERO;
	public final Set<Integer> hit = new HashSet<>();

	private static final RawAnimation RISE = RawAnimation.begin().thenPlay("rise").thenLoop("loop");
	private static final RawAnimation ENDING = RawAnimation.begin().thenPlayAndHold("end");
	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public DecayEntity(EntityType<? extends DecayEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static DecayEntity spawn(ServerLevel l, int kind, ServerPlayer owner, Vec3 at, float size, int life) {
		DecayEntity e = new DecayEntity(ModEntities.DECAY, l);
		e.setPos(at);
		e.anchor = at;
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
	/** Ends it END ticks from now (lets the "end" clip play). */
	public void close() { if (tickCount < life() - END) entityData.set(LIFE, tickCount + END); }
	public boolean ending() { return tickCount >= life() - END; }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, GROUND);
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
		if (tickCount > life() || !(o instanceof ServerPlayer p) || !p.isAlive()) { discard(); return; }
		DecaySkills.tickEffect((ServerLevel) level(), this, p);
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 2, s -> s.setAndContinue(ending() ? ENDING : RISE))
				.setSoundKeyframeHandler(ev -> keyframeSound(ev.getKeyframeData().getSound()))
				.setParticleKeyframeHandler(ev -> keyframeParticles(ev.getKeyframeData().getEffect())));
	}

	/** Client: a sound keyframe of the clip (tools/gen_decay_models.js events), played quietly where the piece is. */
	private void keyframeSound(String id) {
		net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
		if (rl == null) return;
		net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getOptional(rl).ifPresent(snd ->
				level().playLocalSound(getX(), getY() + 0.5, getZ(), snd, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 0.9f + random.nextFloat() * 0.2f, false));
	}

	/** Client: maxi:spores = a few spores drifting up off the piece and a couple of toxic motes. */
	private void keyframeParticles(String effect) {
		if ("maxi:verdict".equals(effect)) {
			// the Verdict lands: embers spray from the edge, ash falls from where it cut
			double r = 0.8 * size();
			for (int i = 0; i < 10; i++)
				level().addParticle(Decay.SICK, getX() + (random.nextDouble() - 0.5) * 2 * r, getY() + 0.1 + random.nextDouble() * 0.5, getZ() + (random.nextDouble() - 0.5) * 0.4,
						(random.nextDouble() - 0.5) * 0.12, 0.05 + random.nextDouble() * 0.08, (random.nextDouble() - 0.5) * 0.12);
			for (int i = 0; i < 8; i++)
				level().addParticle(Decay.FLAKES, getX() + (random.nextDouble() - 0.5) * r, getY() + 0.4 + random.nextDouble() * 1.4 * size(), getZ() + (random.nextDouble() - 0.5) * r, 0, -0.01, 0);
			return;
		}
		if (!"maxi:spores".equals(effect)) return;
		double r = 1.2 * size();
		for (int i = 0; i < 6; i++)
			level().addParticle(Decay.FLAKES, getX() + (random.nextDouble() - 0.5) * 2 * r, getY() + 0.2 + random.nextDouble() * 1.2, getZ() + (random.nextDouble() - 0.5) * 2 * r, 0, 0.01, 0);
		for (int i = 0; i < 2; i++)
			level().addParticle(Decay.SICK, getX() + (random.nextDouble() - 0.5) * r, getY() + 0.3, getZ() + (random.nextDouble() - 0.5) * r, 0, 0.02, 0);
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
