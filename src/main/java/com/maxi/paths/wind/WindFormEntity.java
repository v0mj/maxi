package com.maxi.paths.wind;

import com.maxi.fx.GlowOptions;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * Sturmgestalt's marker (wind_form): an invisible entity that rides on the walker while the body is jade wind. It carries the
 * look to every client that sees the walker (no packet of its own): when it began and when it ends, in game time, so a viewer
 * who comes into range late sees the body whole and not forming again. The client draws the body from it
 * (client/render/WindBodyLayer via WindBodyClient) and it sheds the wind's particles: the air spiral from the feet up while the
 * body forms, threads of air off the body while it lasts, and the body dispersing into wisps at the end.
 * Not saved; the server (WindForm) keeps it alive and puts a new one on the walker after a change of world.
 */
public class WindFormEntity extends Entity {
	/** Ticks the body takes to form (the spiral climbs from the feet) and to disperse at the end. */
	public static final int FORM_TICKS = 20, FADE_TICKS = 16;

	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(WindFormEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(WindFormEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> END = SynchedEntityData.defineId(WindFormEntity.class, EntityDataSerializers.LONG);

	/** Client only: the marker riding on each walker (entity id of the walker). Filled by the markers' own client ticks. */
	public static final Map<Integer, WindFormEntity> CLIENT = new HashMap<>();

	public WindFormEntity(EntityType<? extends WindFormEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** A marker on owner from start to end (game time). start in the past: the body is already whole (a new world). */
	static WindFormEntity spawn(ServerLevel l, Entity owner, long start, long end) {
		WindFormEntity e = new WindFormEntity(ModEntities.WIND_FORM, l);
		e.setPos(owner.position());
		e.entityData.set(OWNER, owner.getId());
		e.entityData.set(START, start);
		e.entityData.set(END, end);
		l.addFreshEntity(e);
		return e;
	}

	public int ownerId() { return entityData.get(OWNER); }
	public long start() { return entityData.get(START); }
	public long end() { return entityData.get(END); }

	/** Ends the body soon: it disperses over FADE_TICKS. */
	void fadeOut() {
		long now = level().getGameTime();
		if (end() > now + FADE_TICKS) entityData.set(END, now + FADE_TICKS);
	}

	/** 0..1: how much of the body is wind (forms over FORM_TICKS from the start, disperses over FADE_TICKS before the end). */
	public float life(float pt) {
		float t = (float) (level().getGameTime() - start()) + pt;
		float left = (float) (end() - level().getGameTime()) - pt;
		return Math.min(Mth.clamp(t / FORM_TICKS, 0f, 1f), Mth.clamp(left / FADE_TICKS, 0f, 1f));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1);
		b.define(START, 0L);
		b.define(END, 0L);
	}

	@Override
	public void tick() {
		super.tick();
		Entity o = ownerId() < 0 ? null : level().getEntity(ownerId());
		if (o != null) setPos(o.position());
		long now = level().getGameTime();
		if (!level().isClientSide) {
			if (o == null || !o.isAlive() || now > end() + 1) discard();
			return;
		}
		if (o != null) {
			CLIENT.put(ownerId(), this);
			shed(o, now);
		}
	}

	@Override
	public void onClientRemoval() {
		CLIENT.remove(ownerId(), this);
	}

	/** Client: the wind's particles round the walker's body. */
	private void shed(Entity o, long now) {
		Level l = level();
		var r = random;
		long age = now - start();
		long left = end() - now;
		double x = o.getX(), y = o.getY(), z = o.getZ();
		if (age >= 0 && age < FORM_TICKS) {
			// the air spiral climbs from the feet to the crown in one second: three threads, a leaf now and then
			double h = 2.1 * age / FORM_TICKS;
			for (int k = 0; k < 3; k++) {
				double a = age * 0.75 + k * Math.PI * 2 / 3;
				double rad = 0.85 - 0.25 * (age / (double) FORM_TICKS);
				double cx = Math.cos(a), cz = Math.sin(a);
				l.addParticle(new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.3f, 16, -0.01f),
						x + cx * rad, y + h, z + cz * rad, -cz * 0.22, 0.09, cx * 0.22);
			}
			if (age % 4 == 0) l.addParticle(new GlowOptions(ModParticles.WIND_LEAF, WindFxEntity.PAINTED, 1.1f, 36, -0.02f),
					x + (r.nextDouble() - 0.5), y + h, z + (r.nextDouble() - 0.5), (r.nextDouble() - 0.5) * 0.2, 0.12, (r.nextDouble() - 0.5) * 0.2);
			if (age == 0) l.addParticle(ParticleTypes.GUST, x, y + 0.2, z, 0, 0, 0);
		} else if (age == FORM_TICKS) {
			// whole: a ring of puffs bursts off the body at the chest
			l.addParticle(new GlowOptions(ModParticles.WIND_RING, WindFxEntity.PAINTED, 2.2f, 12, 0f), x, y + 1.1, z, 0, 1, 0);
			for (int i = 0; i < 10; i++) {
				double a = i * Math.PI / 5;
				l.addParticle(new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.3f, 14, 0f), x, y + 1.1, z, Math.cos(a) * 0.3, 0.01, Math.sin(a) * 0.3);
			}
		} else if (left > FADE_TICKS) {
			// threads of air come off the body and stay behind as it moves; under the feet while it flies
			if (age % 2 == 0) {
				Vec3 v = o.getDeltaMovement();
				double a = r.nextDouble() * Math.PI * 2;
				l.addParticle(new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.1f, 14, -0.005f),
						x + Math.cos(a) * 0.35, y + 0.2 + r.nextDouble() * 1.4, z + Math.sin(a) * 0.35, -v.x * 0.4 - Math.sin(a) * 0.06, 0.02, -v.z * 0.4 + Math.cos(a) * 0.06);
			}
			if (!o.onGround() && age % 3 == 0) l.addParticle(new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.PALE_JADE, 1.0f, 12, 0f),
					x + (r.nextDouble() - 0.5) * 0.4, y - 0.1, z + (r.nextDouble() - 0.5) * 0.4, 0, -0.05, 0);
		} else if (left >= 0) {
			// it disperses: wisps fly off the whole body outward, a few leaves tumble away
			for (int i = 0; i < 3; i++) {
				double a = r.nextDouble() * Math.PI * 2, h = r.nextDouble() * 1.9;
				double cx = Math.cos(a), cz = Math.sin(a);
				l.addParticle(new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.3f, 18, -0.01f),
						x + cx * 0.3, y + h, z + cz * 0.3, cx * 0.18 - cz * 0.1, 0.03, cz * 0.18 + cx * 0.1);
			}
			if (left % 4 == 0) l.addParticle(new GlowOptions(ModParticles.WIND_LEAF, WindFxEntity.PAINTED, 1.0f, 30, -0.02f),
					x, y + 1, z, (r.nextDouble() - 0.5) * 0.4, 0.1, (r.nextDouble() - 0.5) * 0.4);
		}
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
