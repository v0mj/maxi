package com.maxi.paths.nature;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A great hand of living wood that grows out of its owner's back on a vine arm. It hovers behind
 * the shoulder, reaches out to grab whatever the owner points at, holds it up beside them, and
 * hurls it where they look. Driven by repeated casts of Grass Hand.
 */
public class NatureHandEntity extends Entity {
	public static final int GROW = 0, IDLE = 1, REACH = 2, HOLD = 3, THROW = 4, RETURN = 5, WITHER = 6;
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(NatureHandEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(NatureHandEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(NatureHandEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> CURL = SynchedEntityData.defineId(NatureHandEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ROLL = SynchedEntityData.defineId(NatureHandEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> GROWTH = SynchedEntityData.defineId(NatureHandEntity.class, EntityDataSerializers.FLOAT);
	public static final float SCALE = 1.35f;

	private int stateAge;
	private float power = 1;
	/** How far in front of the owner a grabbed creature is held (scroll wheel changes it). */
	private double reach = 2.6, reachGoal = 2.6;
	private boolean released;
	private Vec3 windFrom;

	public NatureHandEntity(EntityType<? extends NatureHandEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static NatureHandEntity summon(ServerPlayer p, float power) {
		NatureHandEntity h = new NatureHandEntity(ModEntities.NATURE_HAND, p.serverLevel());
		h.setPos(back(p));
		h.setYRot(p.getYRot());
		h.entityData.set(OWNER, p.getId());
		h.power = power;
		p.serverLevel().addFreshEntity(h);
		return h;
	}

	public int owner() { return entityData.get(OWNER); }
	public int state() { return entityData.get(STATE); }
	public int target() { return entityData.get(TARGET); }
	public float curl() { return entityData.get(CURL); }
	public float roll() { return entityData.get(ROLL); }
	public float growth() { return entityData.get(GROWTH); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1);
		b.define(STATE, GROW);
		b.define(TARGET, -1);
		b.define(CURL, 0.3f);
		b.define(ROLL, 0f);
		b.define(GROWTH, 0f);
	}

	static Vec3 fwd(Entity o) { return Targeting.flat(o.getLookAngle()); }
	static Vec3 right(Entity o) { Vec3 f = fwd(o); return new Vec3(-f.z, 0, f.x); }

	/** Where the vine arm leaves the owner's back (between the shoulder blades). */
	public static Vec3 back(Entity o) {
		return o.position().add(0, o.getBbHeight() * 0.78, 0).subtract(fwd(o).scale(0.3));
	}

	private void state(int s) { entityData.set(STATE, s); stateAge = 0; }

	private static float smooth(float k) { k = Math.max(0, Math.min(1, k)); return k * k * (3 - 2 * k); }

	public boolean busy() { int s = state(); return s == REACH || s == THROW || s == GROW; }
	public boolean holding() { return state() == HOLD; }
	public boolean ready() { int s = state(); return s == IDLE || s == RETURN; }

	public void reach(LivingEntity t) {
		entityData.set(TARGET, t.getId());
		state(REACH);
		level().playSound(null, blockPosition(), SoundEvents.BIG_DRIPLEAF_TILT_UP, SoundSource.PLAYERS, 1.5f, 0.7f);
	}

	public void hurl() { if (holding()) state(THROW); }

	/** Scroll wheel while holding: push the grabbed creature further out or pull it closer. */
	public void adjustReach(int dir, boolean longGrip) {
		if (!holding()) return;
		double max = longGrip ? com.maxi.Config.dmg("nature_hand_reach_max_grip") : com.maxi.Config.dmg("nature_hand_reach_max");
		reachGoal = Mth.clamp(reachGoal + dir * 0.6, 1.6, max);
	}

	public void dismiss() {
		releaseTarget(null);
		state(WITHER);
	}

	private void moveToward(Vec3 goal, double k, double max) {
		Vec3 d = goal.subtract(position()).scale(k);
		if (d.length() > max) d = d.normalize().scale(max);
		setPos(position().add(d));
	}

	private void face(Vec3 dir) {
		double h = Math.sqrt(dir.x * dir.x + dir.z * dir.z);
		setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
		setXRot((float) -Math.toDegrees(Math.atan2(dir.y, h)));
	}

	private void ease(EntityDataAccessor<Float> a, float to, float rate) {
		float v = entityData.get(a);
		entityData.set(a, v + Mth.clamp(to - v, -rate, rate));
	}

	/** Centre of the palm (where a grabbed creature sits). */
	public Vec3 palm() {
		Vec3 look = Vec3.directionFromRotation(getXRot(), getYRot());
		return position().add(look.scale(0.55 * SCALE));
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel l)) return;
		stateAge++;
		Entity oe = l.getEntity(owner());
		if (!(oe instanceof ServerPlayer o) || !o.isAlive() || o.level() != l || !MagicState.get(o).has(PathType.NATURE)) { discard(); return; }
		MagicData d = MagicState.get(o);
		if (state() != WITHER && tickCount % 10 == 0 && !MagicServer.upkeep(o, d, PathType.NATURE, (float) com.maxi.Config.dmg("nature_hand_upkeep_per_half_second"))) { MagicServer.tell(o, "msg.maxi.cost.nature"); dismiss(); }
		Vec3 f = fwd(o), r = right(o);
		double h = o.getBbHeight();
		// idle: hovering behind and above the head, out of the owner's view
		Vec3 idle = o.position().add(0, h + 0.55 + Math.sin(tickCount * 0.08) * 0.08, 0).subtract(f.scale(1.15)).add(r.scale(0.55));
		Entity te = target() >= 0 ? l.getEntity(target()) : null;
		LivingEntity t = te instanceof LivingEntity le && le.isAlive() ? le : null;
		switch (state()) {
			case GROW -> {
				ease(GROWTH, 1, 0.1f);
				moveToward(idle, 0.3, 0.6);
				face(f.add(0, 0.45, 0));
				ease(CURL, 0.35f, 0.1f);
				if (stateAge == 1) {
					l.playSound(null, o.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
					l.playSound(null, o.blockPosition(), SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.PLAYERS, 1.2f, 0.7f);
				}
				if (stateAge >= 12) state(IDLE);
			}
			case IDLE, RETURN -> {
				moveToward(idle, 0.25, 0.9);
				face(o.getLookAngle().add(0, 0.35, 0));
				ease(ROLL, 0, 15);
				ease(CURL, 0.35f + Mth.sin(tickCount * 0.1f) * 0.05f, 0.08f);
				if (state() == RETURN && position().distanceTo(idle) < 0.3) state(IDLE);
			}
			case REACH -> {
				if (t == null || t.distanceTo(o) > 20 || stateAge > 40) { entityData.set(TARGET, -1); state(RETURN); break; }
				Vec3 c = t.position().add(0, t.getBbHeight() * 0.5, 0);
				Vec3 dir = c.subtract(position());
				Vec3 goal = c.subtract(dir.normalize().scale(0.45 * SCALE)).subtract(0, t.getBbHeight() * 0.35, 0);
				if (stateAge < 6) goal = goal.add(r.scale(1.2 * (1 - stateAge / 6.0)));
				moveToward(goal, 0.45, 1.3);
				face(c.subtract(position()));
				ease(ROLL, 180, 30);
				ease(CURL, 0, 0.25f);
				if (position().distanceTo(goal) < 0.45) {
					reach = reachGoal = Mth.clamp(t.distanceTo(o), 1.6, 7);
					state(HOLD);
					l.playSound(null, t.blockPosition(), SoundEvents.BIG_DRIPLEAF_TILT_DOWN, SoundSource.PLAYERS, 1.5f, 0.6f);
					Fx.send(l, ParticleTypes.HAPPY_VILLAGER, c, 6, 0.4, 0);
				}
			}
			case HOLD -> {
				if (t == null) { state(RETURN); break; }
				reach += (reachGoal - reach) * 0.25;
				moveToward(holdPoint(o, t), 0.35, 1.2);
				face(o.getLookAngle().add(0, 0.15, 0));
				ease(ROLL, 180, 30);
				ease(CURL, 1, 0.2f);
				holdTarget(t);
				int max = d.unlocked.contains("nature_p_grip") ? (int) com.maxi.Config.dmg("nature_hand_hold_ticks_grip") : (int) com.maxi.Config.dmg("nature_hand_hold_ticks");
				if (stateAge > max) state(THROW);
			}
			case THROW -> {
				// baseball pitch: wind up behind the shoulder, whip over the top, release in front, follow through
				final int WIND = 9, SWING = 5, FOLLOW = 7;
				if (stateAge == 1) { windFrom = position(); released = false; l.playSound(null, o.blockPosition(), SoundEvents.BIG_DRIPLEAF_TILT_UP, SoundSource.PLAYERS, 1.5f, 0.5f); }
				Vec3 sh = shoulder(o);
				Vec3 pos;
				double deg;
				if (stateAge <= WIND) {
					float k = smooth(stateAge / (float) WIND);
					pos = (windFrom == null ? position() : windFrom).lerp(arc(o, sh, 155), k);
					deg = 155;
				} else if (stateAge <= WIND + SWING) {
					float k = (stateAge - WIND) / (float) SWING;
					deg = 155 - 175 * k * k;          // accelerating whip from behind-up to in front
					pos = arc(o, sh, deg);
					if (stateAge == WIND + 1) {
						l.playSound(null, o.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.5f, 0.6f);
						com.maxi.net.Net.pose(o, com.maxi.magic.Pose.THRUST.ordinal(), 10);
					}
					if (!released && deg <= 30) {
						if (t != null) { holdTarget(t, pos); releaseTarget(o); }
						released = true;
					}
				} else {
					float k = smooth((stateAge - WIND - SWING) / (float) FOLLOW);
					deg = -20 - 40 * k;
					pos = arc(o, sh, deg);
				}
				setPos(pos);
				Vec3 tangent = arc(o, sh, deg - 10).subtract(pos);
				face(released ? o.getLookAngle() : tangent);
				ease(ROLL, released ? 0 : 180, 40);
				ease(CURL, released ? 0 : 1, released ? 0.5f : 0.3f);
				if (!released && t != null) holdTarget(t);
				if (stateAge >= WIND + SWING + FOLLOW) { released = false; state(RETURN); }
			}
			case WITHER -> {
				ease(GROWTH, 0, 0.1f);
				ease(CURL, 0.6f, 0.1f);
				moveToward(back(o), 0.3, 0.6);
				if (stateAge == 1) l.playSound(null, o.blockPosition(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 1.2f, 0.6f);
				if (growth() <= 0.01f) discard();
			}
			default -> {}
		}
	}

	/** Right shoulder: the pivot of the throwing arc, kept to the side of the owner's head. */
	private static Vec3 shoulder(Entity o) {
		return o.getEyePosition().add(right(o).scale(1.0)).subtract(0, 0.2, 0);
	}

	/** A point on the overhand arc: deg 180 = straight behind, 90 = overhead, 0 = straight ahead. */
	private static Vec3 arc(Entity o, Vec3 shoulder, double deg) {
		double a = Math.toRadians(deg);
		Vec3 look = o.getLookAngle();
		Vec3 up = new Vec3(0, 1, 0);
		return shoulder.add(look.scale(Math.cos(a) * 2.4)).add(up.scale(Math.sin(a) * 2.2)).add(right(o).scale(0.35));
	}

	/** Where a grabbed creature hangs: out along your view but off to the right, never in the crosshair. */
	private Vec3 holdPoint(Entity o, LivingEntity t) {
		Vec3 look = o.getLookAngle();
		double side = 1.0 + t.getBbWidth() * 0.6 + reach * 0.14;
		return o.getEyePosition().add(look.scale(reach)).add(right(o).scale(side)).subtract(0, 0.25 + t.getBbHeight() * 0.3, 0);
	}

	private void holdTarget(LivingEntity t) { holdTarget(t, null); }

	private void holdTarget(LivingEntity t, Vec3 at) {
		Vec3 p = (at != null ? at : palm()).add(0, 0.12, 0).subtract(0, t.getBbHeight() * 0.25, 0);
		t.setDeltaMovement(Vec3.ZERO);
		t.fallDistance = 0;
		if (t instanceof ServerPlayer sp) sp.teleportTo(p.x, p.y, p.z);
		else t.moveTo(p.x, p.y, p.z, t.getYRot(), t.getXRot());
		t.hurtMarked = true;
	}

	private void releaseTarget(ServerPlayer o) {
		Entity te = target() >= 0 ? level().getEntity(target()) : null;
		entityData.set(TARGET, -1);
		if (!(te instanceof LivingEntity t) || !(level() instanceof ServerLevel l) || o == null) return;
		MagicData d = MagicState.get(o);
		double force = d.unlocked.contains("nature_p_grip") ? (float) com.maxi.Config.dmg("nature_hand_throw_force_grip") : (float) com.maxi.Config.dmg("nature_hand_throw_force");
		t.setDeltaMovement(o.getLookAngle().scale(force).add(0, 0.25, 0));
		t.hurtMarked = true;
		l.playSound(null, t.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 2f, 0.6f);
		l.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.5f, 0.6f);
		// the hand never hurts: no impact damage and no fall damage until the throw has landed
		Scheduler.repeat(1, 1, 100, i -> {
			if (!t.isAlive()) return false;
			t.fallDistance = 0;
			if (i > 2 && (t.onGround() || t.horizontalCollision || t.isInWater())) {
				Fx.debris(l, t.position(), Blocks.AZALEA_LEAVES.defaultBlockState(), 10, 0.4);
				l.playSound(null, t.blockPosition(), SoundEvents.AZALEA_LEAVES_FALL, SoundSource.PLAYERS, 1.2f, 0.8f);
				return false;
			}
			return true;
		});
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double dist) { return dist < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}

	@SuppressWarnings("unused")
	private static BlockPos unused() { return null; }
}
