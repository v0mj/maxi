package com.maxi.paths.shadow;

import com.maxi.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One Shadow Step from start to finish, on one clock (its age). It stands at the start; the destination is an offset.
 * Timeline in seconds (clips from blockbench/shadow_step.bbmodel, animations/shadow_step.animation.json):
 * <pre>
 *   0 .. outEnd              shadow_step_out    (2.0 s clip at outSpeed): the body dissolves into the galaxy (player rig),
 *                                               the galaxy, veils and fragments form (this entity's travel pass)
 *   outEnd .. outEnd + 0.6   shadow_step_travel (as authored): the galaxy flies off along the step, its trail behind it
 *   arrive = outEnd + sw     the travel galaxy reaches the point 2.875 blocks before the destination, where the arriving
 *                            galaxy of shadow_step_in starts: it is hidden there and the arrival pass begins
 *   arrive .. arrive + inLen shadow_step_in     (1.8 s clip at inSpeed): arrival, the body re-forms (player rig)
 * </pre>
 * The owner is held at the start until just before arrive (while hidden), then the server teleports them to the destination.
 */
public class ShadowStepEntity extends Entity {
	public static final float OUT_LEN = 2.0f, TRAVEL_LEN = 0.6f, IN_LEN = 1.8f;

	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(ShadowStepEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> DX = SynchedEntityData.defineId(ShadowStepEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DY = SynchedEntityData.defineId(ShadowStepEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> DZ = SynchedEntityData.defineId(ShadowStepEntity.class, EntityDataSerializers.FLOAT);
	/** Seconds into the travel clip at which the travelling galaxy hands over to the arriving one. */
	private static final EntityDataAccessor<Float> SWITCH = SynchedEntityData.defineId(ShadowStepEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> OUT_SPEED = SynchedEntityData.defineId(ShadowStepEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> IN_SPEED = SynchedEntityData.defineId(ShadowStepEntity.class, EntityDataSerializers.FLOAT);

	public ShadowStepEntity(EntityType<? extends ShadowStepEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static ShadowStepEntity spawn(ServerLevel l, ServerPlayer owner, Vec3 dest, float sw, float outSpeed, float inSpeed) {
		ShadowStepEntity e = new ShadowStepEntity(ModEntities.SHADOW_STEP, l);
		Vec3 from = owner.position(), d = dest.subtract(from);
		e.setPos(from);
		e.entityData.set(OWNER, owner.getId());
		e.entityData.set(DX, (float) d.x);
		e.entityData.set(DY, (float) d.y);
		e.entityData.set(DZ, (float) d.z);
		e.entityData.set(SWITCH, sw);
		e.entityData.set(OUT_SPEED, outSpeed);
		e.entityData.set(IN_SPEED, inSpeed);
		// faces along the step; pitch (Minecraft: + is down) tilts the flight towards a higher or lower destination
		double h = Math.sqrt(d.x * d.x + d.z * d.z);
		e.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
		e.setXRot((float) -Math.toDegrees(Math.atan2(d.y, h)));
		e.yRotO = e.getYRot();
		e.xRotO = e.getXRot();
		l.addFreshEntity(e);
		return e;
	}

	public int ownerId() { return entityData.get(OWNER); }
	public Vec3 offset() { return new Vec3(entityData.get(DX), entityData.get(DY), entityData.get(DZ)); }
	public float outSpeed() { return entityData.get(OUT_SPEED); }
	public float inSpeed() { return entityData.get(IN_SPEED); }
	public float outEnd() { return OUT_LEN / outSpeed(); }
	public float travelSwitch() { return entityData.get(SWITCH); }
	public float arrive() { return outEnd() + travelSwitch(); }
	public float travelEnd() { return outEnd() + TRAVEL_LEN; }
	public float end() { return Math.max(arrive() + IN_LEN / inSpeed(), travelEnd()); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1).define(DX, 0f).define(DY, 0f).define(DZ, 0f).define(SWITCH, 0.2f).define(OUT_SPEED, 1f).define(IN_SPEED, 1f);
	}

	/** The server tick at which the owner is moved to the destination: while they are hidden, a tick before arrival. */
	public int teleportTick() { return Math.max((int) Math.ceil(outEnd() * 20), (int) Math.floor(arrive() * 20) - 1); }

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel l)) return;
		int t = tickCount;
		if (t > end() * 20 + 5) { discard(); return; }
		Entity o = l.getEntity(ownerId());
		if (!(o instanceof ServerPlayer p) || !p.isAlive()) { if (t < teleportTick()) discard(); return; }
		Vec3 dest = position().add(offset());
		if (t < teleportTick()) {
			// dissolving and in flight: the body stays where it was
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
			if (p.position().distanceToSqr(position()) > 0.04) p.teleportTo(getX(), getY(), getZ());
		} else if (t == teleportTick()) {
			p.teleportTo(dest.x, dest.y, dest.z);
			p.fallDistance = 0;
			p.setDeltaMovement(Vec3.ZERO);
			p.hurtMarked = true;
		}
		int outEnd = Math.round(outEnd() * 20), arrive = Math.round(arrive() * 20);
		if (t == outEnd) sound(l, position().add(0, 1, 0), SoundEvents.ENDER_EYE_LAUNCH, 1f, 0.7f);
		if (t == arrive) {
			sound(l, dest.add(0, 1, 0), SoundEvents.ENDERMAN_TELEPORT, 0.9f, 0.75f);
			sound(l, dest.add(0, 1, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.8f);
			l.sendParticles(ParticleTypes.REVERSE_PORTAL, dest.x, dest.y + 1.2, dest.z, 30, 0.6, 0.6, 0.6, 0.15);
			l.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.2, dest.z, 6, 0.4, 0.4, 0.4, 0.05);
		}
		if (t == arrive + Math.round(1.45f / inSpeed() * 20)) {
			sound(l, dest.add(0, 1.6, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.4f);
			l.sendParticles(ParticleTypes.END_ROD, dest.x, dest.y + 1.6, dest.z, 8, 0.45, 0.5, 0.45, 0.04);
		}
	}

	static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
		l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
	}

	@Override protected void readAdditionalSaveData(CompoundTag t) {}
	@Override protected void addAdditionalSaveData(CompoundTag t) {}
	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
}
