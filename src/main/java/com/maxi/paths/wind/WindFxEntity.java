package com.maxi.paths.wind;

import com.maxi.fx.GlowOptions;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Visual-only wind effects (plan 2026-12-03-wind-path), one GeckoLib model each (geo/wind_&lt;kind&gt;.geo.json, drawn by the
 * client WindRenderer in the air material). Not living, never saved. Synced: kind, scale (1 = the model's own size), life
 * in ticks, owner and whether it follows the owner (yOff above the owner's feet).
 * <p>
 * Clips: the start clip ({@code form} where the model has one) then its loop; over the last ticks the end clip
 * ({@code fade}, the vacuum's {@code collapse}). The renderer disperses the air by the same life. While alive each kind
 * sheds a few of its own particles on the client (wisps, leaves, puffs).
 * <p>
 * Use: {@link #spawn}, {@link #follow}, then optionally {@link #motion} (it drifts by that every tick), {@link #facing},
 * {@link #fadeOut}, {@link #flash} (cloud).
 */
public class WindFxEntity extends Entity implements GeoEntity {
	/** Palette (plan "Feel"): air white, pale jade, jade, deep jade (shadow only), storm grey (Sturmkrone cloud only). */
	public static final int AIR_WHITE = 0xF2FFFA, PALE_JADE = 0xA8F0D8, JADE = 0x3FCFA0, DEEP_JADE = 0x1F7A63, STORM_GREY = 0x5A6670;
	/** Tint for the painted wind particles (tools/wind_particles_art.js): white keeps their own jade. */
	public static final int PAINTED = 0xFFFFFF;

	public enum Kind {
		/** Wirbelsturm: rings of curved cards, wider at the top. */
		TORNADO("wind_tornado", "form", "spin", "fade", 12, 1f, 1f),
		/** Windsichel: a big jade crescent (fly it with {@link #motion}). */
		SICKLE("wind_sickle", null, "spin", null, 0, 1f, 0.45f),
		/** Wirbelwand: tilted ribbon bands round the player (follow the owner). */
		WARD("wind_ward", "form", "spin", "fade", 8, 0.8f, 1f),
		/** Vakuum: sits on its target (scale = the bubble's radius); drawn in code by VacuumFx, not from its model. */
		VACUUM("wind_vacuum", null, "idle", "collapse", 9, 0f, 1f),
		/** Sturmkrone: the storm cloud (follow the owner, yOff ~3). {@link #flash} plays its lightning flash. */
		CLOUD("wind_cloud", null, "idle", null, 0, 0.3f, 0f),
		/** Druckwelle: the stomp ring, expands once and holds; it disperses by life. */
		RING("wind_ring", "expand", null, null, 0, 0.9f, 0.9f),
		/** The palm-blast ball / combo projectile (fly it with {@link #motion}). */
		GUST("wind_gust", null, "spin", null, 0, 1f, 0.6f);

		/** Model, texture and animation file name. */
		public final String model;
		/** Flow speed (vertex green) and Fresnel strength (vertex blue) of the air material for this kind. */
		public final float flow, fresnel;
		/** Ticks the end clip needs (0: no end clip, the air only disperses). */
		public final int endTicks;
		final RawAnimation start;
		@Nullable final RawAnimation end;

		Kind(String model, @Nullable String form, @Nullable String loop, @Nullable String end, int endTicks, float flow, float fresnel) {
			this.model = model;
			this.endTicks = endTicks;
			this.flow = flow;
			this.fresnel = fresnel;
			RawAnimation s = RawAnimation.begin();
			if (form != null) s = loop != null ? s.thenPlay(form) : s.thenPlayAndHold(form);
			if (loop != null) s = s.thenLoop(loop);
			this.start = s;
			this.end = end != null ? RawAnimation.begin().thenPlayAndHold(end) : null;
		}

		public static Kind of(int i) { Kind[] v = values(); return v[Mth.clamp(i, 0, v.length - 1)]; }
	}

	/** Ticks over which the air forms at the start and disperses at the end (at least the end clip's length). */
	public static final int FORM_TICKS = 6, FADE_TICKS = 10;

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(WindFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(WindFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SCALE = SynchedEntityData.defineId(WindFxEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(WindFxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> FOLLOW = SynchedEntityData.defineId(WindFxEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> YOFF = SynchedEntityData.defineId(WindFxEntity.class, EntityDataSerializers.FLOAT);
	/** The creature it sits on (the vacuum's bubble), -1 = none. */
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(WindFxEntity.class, EntityDataSerializers.INT);

	private static final RawAnimation FLASH = RawAnimation.begin().thenPlay("flash");

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public WindFxEntity(EntityType<? extends WindFxEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/**
	 * A wind effect standing (or, with {@link #motion}, drifting) at pos.
	 *
	 * @param scale     1 = the model's own size (storm versions: 2)
	 * @param lifeTicks how long it lives, end clip and dispersing included
	 * @param owner     the caster (may be null); only used to follow and by the skills
	 */
	public static WindFxEntity spawn(ServerLevel l, Kind kind, Vec3 pos, float scale, int lifeTicks, @Nullable Entity owner) {
		WindFxEntity e = new WindFxEntity(ModEntities.WIND_FX, l);
		e.setPos(pos);
		e.entityData.set(KIND, kind.ordinal());
		e.entityData.set(LIFE, Math.max(1, lifeTicks));
		e.entityData.set(SCALE, scale);
		e.entityData.set(OWNER, owner == null ? -1 : owner.getId());
		if (owner != null) e.facing(owner.getYRot(), 0);
		l.addFreshEntity(e);
		return e;
	}

	/** A wind effect that stays on its owner (ward round the body, the cloud overhead), yOff blocks above the feet. */
	public static WindFxEntity follow(ServerLevel l, Kind kind, Entity owner, float yOff, float scale, int lifeTicks) {
		WindFxEntity e = new WindFxEntity(ModEntities.WIND_FX, l);
		e.setPos(owner.position().add(0, yOff, 0));
		e.entityData.set(KIND, kind.ordinal());
		e.entityData.set(LIFE, Math.max(1, lifeTicks));
		e.entityData.set(SCALE, scale);
		e.entityData.set(OWNER, owner.getId());
		e.entityData.set(FOLLOW, true);
		e.entityData.set(YOFF, yOff);
		e.facing(owner.getYRot(), 0);
		l.addFreshEntity(e);
		return e;
	}

	/** Sits on this creature's head from now on (the vacuum's bubble). */
	public WindFxEntity on(Entity target) {
		entityData.set(TARGET, target.getId());
		setPos(target.getEyePosition());
		return this;
	}

	/** Drifts by v every tick (server and client alike, so it flies smoothly). */
	public WindFxEntity motion(Vec3 v) { setDeltaMovement(v); return this; }

	/** Turns the model: yaw like an entity's, pitch tilts it nose down (+) or up (-). */
	public WindFxEntity facing(float yaw, float pitch) {
		setYRot(yaw); yRotO = yaw;
		setXRot(pitch); xRotO = pitch;
		return this;
	}

	public Kind kind() { return Kind.of(entityData.get(KIND)); }
	public int life() { return entityData.get(LIFE); }
	public float scale() { return entityData.get(SCALE); }
	public int ownerId() { return entityData.get(OWNER); }
	public boolean follows() { return entityData.get(FOLLOW); }
	public float yOff() { return entityData.get(YOFF); }
	@Nullable public Entity owner() { int id = ownerId(); return id < 0 ? null : level().getEntity(id); }
	@Nullable public Entity target() { int id = entityData.get(TARGET); return id < 0 ? null : level().getEntity(id); }

	/** Ends the effect soon: the end clip plays and the air disperses. */
	public void fadeOut() { entityData.set(LIFE, Math.min(life(), tickCount + Math.max(FADE_TICKS, kind().endTicks))); }

	/** The cloud's lightning flash (no effect on other kinds). */
	public void flash() { if (kind() == Kind.CLOUD) triggerAnim("main", "flash"); }

	/** 0..1: forms over the first ticks, disperses over the last ones (the renderer's vertex alpha). */
	public float lifeAlpha(float pt) {
		float t = tickCount + pt;
		float in = Mth.clamp(t / FORM_TICKS, 0, 1);
		float out = Mth.clamp((life() - t) / Math.max(FADE_TICKS, kind().endTicks), 0, 1);
		return Math.min(in, out);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, Kind.GUST.ordinal());
		b.define(LIFE, 100);
		b.define(SCALE, 1f);
		b.define(OWNER, -1);
		b.define(FOLLOW, false);
		b.define(YOFF, 0f);
		b.define(TARGET, -1);
	}

	@Override
	public void tick() {
		super.tick();
		if (entityData.get(TARGET) >= 0) {
			Entity t = target();
			if (t != null) setPos(t.getEyePosition());
			else if (!level().isClientSide && tickCount < life() - FADE_TICKS) fadeOut();
		} else if (follows()) {
			Entity o = owner();
			if (o != null) setPos(o.position().add(0, yOff(), 0));
			else if (!level().isClientSide) { discard(); return; }
		} else {
			Vec3 v = getDeltaMovement();
			if (v.lengthSqr() > 1e-8) setPos(position().add(v));
		}
		if (level().isClientSide) { shed(); return; }
		if (tickCount > life()) discard();
		else if (follows() && owner() != null && !owner().isAlive()) fadeOut();
	}

	/** Client: the particles each kind sheds while alive (they go through the Maxi particle budget). */
	private void shed() {
		float a = lifeAlpha(0);
		if (a < 0.2f && kind() != Kind.RING) return; // the ring bursts on its first tick
		float s = scale();
		Level l = level();
		var r = random;
		switch (kind()) {
			case TORNADO -> {
				// leaves and wisps spiral up the funnel; a small gust kicks up dust at the foot now and then
				if (tickCount % 2 == 0) {
					double ang = r.nextDouble() * Math.PI * 2, h = r.nextDouble() * 5.5 * s, rad = (0.6 + h * 0.35) * s;
					double cx = Math.cos(ang), cz = Math.sin(ang);
					l.addParticle(new GlowOptions(ModParticles.WIND_LEAF, PAINTED, 1.2f, 40, -0.02f), getX() + cx * rad, getY() + h, getZ() + cz * rad, -cz * 0.25, 0.08, cx * 0.25);
					l.addParticle(new GlowOptions(ModParticles.WIND_WISP, AIR_WHITE, 1.6f * s, 18, -0.01f), getX() + cx * rad * 1.1, getY() + h, getZ() + cz * rad * 1.1, -cz * 0.3, 0.05, cx * 0.3);
				}
				// the ground it stands on is torn up and whirled round the foot
				var ground = l.getBlockState(blockPosition().below());
				if (!ground.isAir() && tickCount % 2 == 1) {
					double ang = r.nextDouble() * Math.PI * 2, rad = (0.8 + r.nextDouble() * 1.2) * s;
					double cx = Math.cos(ang), cz = Math.sin(ang);
					l.addParticle(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), getX() + cx * rad, getY() + 0.1, getZ() + cz * rad,
							-cz * 0.5 - cx * 0.1, 0.35 + r.nextDouble() * 0.3, cx * 0.5 - cz * 0.1);
				}
				if (tickCount % 10 == 0) l.addParticle(ParticleTypes.SMALL_GUST, getX() + (r.nextDouble() - 0.5) * 2 * s, getY() + 0.2, getZ() + (r.nextDouble() - 0.5) * 2 * s, 0, 0, 0);
				// the funnel howls by itself while it stands (the skill need not loop the howl)
				if (tickCount % 30 == 2) com.maxi.fx.Sfx.playLocal(l, getX(), getY() + 2 * s, getZ(), com.maxi.registry.ModSounds.WIND_HOWL, SoundSource.PLAYERS, 0.8f, 0.9f + r.nextFloat() * 0.15f);
			}
			case WARD -> {
				if (tickCount % 3 == 0) {
					double ang = r.nextDouble() * Math.PI * 2, rad = 1.3 * s, h = 0.2 + r.nextDouble() * 1.8 * s;
					double cx = Math.cos(ang), cz = Math.sin(ang);
					l.addParticle(new GlowOptions(ModParticles.WIND_WISP, AIR_WHITE, 1.2f, 14, 0f), getX() + cx * rad, getY() + h - yOff(), getZ() + cz * rad, -cz * 0.35, 0.02, cx * 0.35);
				}
			}
			case VACUUM -> {
				// once the bubble has closed (its scale is its radius): now and then a glint runs over its skin
				if (tickCount > 18 && tickCount % 4 == 0) {
					Vec3 dir = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
					Vec3 tan = dir.cross(new Vec3(0, 1, 0)).normalize().scale(0.06);
					l.addParticle(new GlowOptions(ModParticles.WIND_WISP, AIR_WHITE, 0.7f, 12, 0f), getX() + dir.x * s, getY() + dir.y * s, getZ() + dir.z * s, tan.x, tan.y, tan.z);
				}
			}
			case CLOUD -> {
				if (tickCount % 6 == 0) l.addParticle(new GlowOptions(ModParticles.WIND_PUFF, STORM_GREY, 2.5f * s, 30, 0f),
						getX() + (r.nextDouble() - 0.5) * 3 * s, getY() - 0.3, getZ() + (r.nextDouble() - 0.5) * 3 * s, 0, -0.01, 0);
			}
			case RING -> {
				if (tickCount == 1) {
					l.addParticle(new GlowOptions(ModParticles.WIND_RING, PAINTED, 2.6f * s, 14, 0f), getX(), getY() + 0.15, getZ(), 0, 1, 0);
					for (int i = 0; i < 12; i++) {
						double ang = i * Math.PI / 6;
						l.addParticle(new GlowOptions(ModParticles.WIND_PUFF, AIR_WHITE, 1.5f, 16, 0f), getX(), getY() + 0.2, getZ(), Math.cos(ang) * 0.45 * s, 0.02, Math.sin(ang) * 0.45 * s);
					}
					// dust of the ground thrown flat outward with the ring
					var ground = l.getBlockState(blockPosition().below());
					if (!ground.isAir()) for (int i = 0; i < 18; i++) {
						double ang = r.nextDouble() * Math.PI * 2, sp = (0.3 + r.nextDouble() * 0.35) * s;
						l.addParticle(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), getX() + Math.cos(ang) * 0.6, getY() + 0.1, getZ() + Math.sin(ang) * 0.6,
								Math.cos(ang) * sp, 0.12 + r.nextDouble() * 0.15, Math.sin(ang) * sp);
					}
				}
			}
			case SICKLE, GUST -> {
				// a thread of air behind it
				Vec3 v = getDeltaMovement();
				l.addParticle(new GlowOptions(ModParticles.WIND_WISP, AIR_WHITE, 1.3f * s, 10, 0f), getX() - v.x * 0.5, getY(), getZ() - v.z * 0.5, -v.x * 0.1, 0.01, -v.z * 0.1);
			}
		}
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 3, s -> {
			Kind k = kind();
			if (k.end != null && life() - tickCount <= k.endTicks) return s.setAndContinue(k.end);
			return s.setAndContinue(k.start);
		}).triggerableAnim("flash", FLASH)
				.setSoundKeyframeHandler(ev -> keyframeSound(ev.getKeyframeData().getSound())));
	}

	/** Client: a sound keyframe of a clip (maxi:wind.howl, ...), played where the effect is. Unknown ids are skipped. */
	private void keyframeSound(String id) {
		ResourceLocation rl = id == null ? null : ResourceLocation.tryParse(id);
		if (rl == null) return;
		BuiltInRegistries.SOUND_EVENT.getOptional(rl).ifPresent(snd ->
				com.maxi.fx.Sfx.playKey(level(), getX(), getY() + 1, getZ(), snd, SoundSource.PLAYERS, 0.8f, 0.95f + random.nextFloat() * 0.1f));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
