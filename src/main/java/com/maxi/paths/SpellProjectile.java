package com.maxi.paths;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.paths.blood.BloodSkills;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import com.maxi.fx.GlowOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

import java.util.HashSet;
import java.util.Set;

/** Particle-only spell projectiles: blood lances and homing souls (also used by bosses). */
public class SpellProjectile extends Projectile {
	public static final int BLOOD_LANCE = 0, SOUL_BOLT = 1, THORN = 2;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SpellProjectile.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(SpellProjectile.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SLOT = SynchedEntityData.defineId(SpellProjectile.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> SIDE = SynchedEntityData.defineId(SpellProjectile.class, EntityDataSerializers.FLOAT);
	public static final int FLY = 0, IDLE = 1, CHARGE = 2;

	private float damage = 6;
	private int pierce;
	private int life = 60;
	private LivingEntity homing;
	private final Set<Integer> hit = new HashSet<>();
	private int modeAge, chargeTicks;
	private double pendingSpeed;
	private Vec3 chargeFrom;

	public SpellProjectile(EntityType<? extends SpellProjectile> type, Level level) {
		super(type, level);
	}

	public static SpellProjectile shoot(ServerLevel level, Entity owner, int kind, Vec3 from, Vec3 dir, double speed, float damage, int pierce) {
		SpellProjectile p = new SpellProjectile(ModEntities.SPELL, level);
		p.setOwner(owner);
		p.setPos(from);
		p.entityData.set(KIND, kind);
		p.damage = damage;
		p.pierce = pierce;
		p.setDeltaMovement(dir.normalize().scale(speed));
		level.addFreshEntity(p);
		return p;
	}

	/** A familiar: hangs in the fan behind its owner until it is used. */
	public static SpellProjectile familiar(ServerLevel level, Entity owner, int kind, Vec3 from, float slot) {
		SpellProjectile p = new SpellProjectile(ModEntities.SPELL, level);
		p.setOwner(owner);
		p.setPos(from);
		p.entityData.set(KIND, kind);
		p.entityData.set(MODE, IDLE);
		p.entityData.set(SLOT, slot);
		level.addFreshEntity(p);
		return p;
	}

	/** Swings over the owner's shoulder, hangs there for ticks, then fires where the owner aims. */
	public void charge(int ticks, float side, double speed, float damage, int pierce) {
		entityData.set(MODE, CHARGE);
		entityData.set(SIDE, side);
		chargeTicks = ticks;
		pendingSpeed = speed;
		this.damage = damage;
		this.pierce = pierce;
		chargeFrom = position();
		modeAge = 0;
		life = 60;
	}

	public int kind() { return entityData.get(KIND); }
	public int mode() { return entityData.get(MODE); }
	public float slot() { return entityData.get(SLOT); }
	public float side() { return entityData.get(SIDE); }

	/** Fan of familiars behind and above the owner's shoulders (shared by server and renderer). */
	public static Vec3 fanPos(Vec3 owner, float yawDeg, float ownerHeight, double time, float slot) {
		double yaw = Math.toRadians(yawDeg);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		double a = Math.toRadians((slot - 0.5) * 120);
		Vec3 dir = fwd.scale(-Math.cos(a)).add(right.scale(Math.sin(a)));
		return owner.add(dir.scale(0.75)).add(0, ownerHeight + 0.2 + Math.cos(a) * 0.2 + Math.sin(time * 0.06 + slot * 9) * 0.06, 0);
	}

	public static Vec3 shoulder(Entity owner, float side) {
		Vec3 fwd = com.maxi.magic.Targeting.flat(owner.getLookAngle());
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		return owner.position().add(right.scale(side * 0.75)).subtract(fwd.scale(0.25)).add(0, owner.getBbHeight() + 0.25, 0);
	}

	private static float smooth(float k) {
		k = Math.max(0, Math.min(1, k));
		return k * k * (3 - 2 * k);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(KIND, 0);
		b.define(MODE, FLY);
		b.define(SLOT, 0f);
		b.define(SIDE, 1f);
	}

	@Override
	public void tick() {
		super.tick();
		if (mode() != FLY) {
			modeAge++;
			if (!level().isClientSide) {
				Entity o = getOwner();
				if (o == null || !o.isAlive() || o.level() != level()) { discard(); return; }
				if (mode() == IDLE) setPos(fanPos(o.position(), o.getYRot(), o.getBbHeight(), level().getGameTime(), slot()));
				else {
					Vec3 from = chargeFrom == null ? position() : chargeFrom;
					setPos(from.lerp(shoulder(o, side()), smooth(modeAge / 5f)));
					if (modeAge >= chargeTicks) {
						Vec3 dir = com.maxi.magic.Targeting.lookPoint(o, 64).subtract(position()).normalize();
						entityData.set(MODE, FLY);
						setDeltaMovement(dir.scale(pendingSpeed));
						level().playSound(null, blockPosition(), kind() == BLOOD_LANCE ? SoundEvents.TRIDENT_THROW.value() : SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, kind() == BLOOD_LANCE ? 0.6f : 1.4f);
					}
				}
				setDeltaMovement(mode() == FLY ? getDeltaMovement() : Vec3.ZERO);
			}
			return;
		}
		Vec3 v = getDeltaMovement();
		if (!level().isClientSide) {
			if (--life <= 0) { discard(); return; }
			if (kind() == SOUL_BOLT) home();
			HitResult r = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (r.getType() != HitResult.Type.MISS) onHit(r);
			if (isRemoved()) return;
		} else trail(v);
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
		ProjectileUtil.rotateTowardsMovement(this, 1f);
	}

	private void home() {
		if (homing == null || !homing.isAlive()) {
			if (tickCount % 4 != 0) return;
			Vec3 dir = getDeltaMovement().normalize();
			double best = 0.6;
			homing = null;
			for (LivingEntity l : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16), e -> SpellDamage.canHit(getOwner(), e))) {
				Vec3 to = l.position().add(0, l.getBbHeight() * 0.5, 0).subtract(position());
				double dot = to.normalize().dot(dir);
				if (dot > best) { best = dot; homing = l; }
			}
		}
		if (homing != null) {
			Vec3 to = homing.position().add(0, homing.getBbHeight() * 0.5, 0).subtract(position()).normalize();
			Vec3 v = getDeltaMovement();
			double s = v.length();
			setDeltaMovement(v.normalize().lerp(to, 0.18).normalize().scale(s));
		}
	}

	private void trail(Vec3 v) {
		RandomSource r = random;
		Vec3 p = position();
		if (kind() == THORN) {
			if (r.nextInt(3) == 0) level().addParticle(ParticleTypes.FALLING_SPORE_BLOSSOM, p.x, p.y, p.z, 0, 0, 0);
			return;
		}
		if (kind() == BLOOD_LANCE) {
			for (int i = 0; i < 2; i++) {
				Vec3 at = p.subtract(v.scale(i / 2.0));
				level().addParticle(new GlowOptions(ModParticles.GLOW, 0xFF1A2A, 0.45f, 8, 0), at.x, at.y, at.z, 0, 0, 0);
				level().addParticle(new GlowOptions(ModParticles.SPARK, 0xFFB0B0, 0.12f, 6, 0), at.x, at.y, at.z, 0, 0, 0);
			}
			if (r.nextInt(2) == 0) level().addParticle(new GlowOptions(ModParticles.BLOOD, 0x8A0010, 0.12f, 20, 1f), p.x, p.y, p.z, v.x * 0.1, 0, v.z * 0.1);
		} else {
			for (int i = 0; i < 2; i++) {
				Vec3 at = p.subtract(v.scale(i / 2.0)).add(r.nextGaussian() * 0.05, r.nextGaussian() * 0.05, r.nextGaussian() * 0.05);
				level().addParticle(new GlowOptions(ModParticles.SOUL, 0x5CFFB4, 0.5f, 14, -0.02f), at.x, at.y, at.z, 0, 0.01, 0);
			}
			level().addParticle(new GlowOptions(ModParticles.GLOW, 0xD0FFF0, 0.35f, 4, 0), p.x, p.y, p.z, 0, 0, 0);
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !hit.contains(e.getId()) && SpellDamage.canHit(getOwner(), e);
	}

	@Override
	protected void onHitEntity(EntityHitResult r) {
		if (!(r.getEntity() instanceof LivingEntity t) || !(level() instanceof ServerLevel l)) return;
		hit.add(t.getId());
		PathType path = kind() == BLOOD_LANCE ? PathType.BLOOD : kind() == THORN ? PathType.NATURE : PathType.NECRO;
		SpellDamage.hurt(t, this, getOwner(), path, damage);
		Vec3 at = r.getLocation();
		if (kind() == THORN) {
			t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 40, 0));
			l.playSound(null, t.blockPosition(), SoundEvents.SWEET_BERRY_BUSH_PLACE, SoundSource.PLAYERS, 1f, 1.2f);
		} else if (kind() == BLOOD_LANCE) {
			BloodSkills.bleed(t, getOwner(), 2, 120);
			Fx.bloodSplash(l, at, 14, 0.3);
			Fx.flash(l, at, 0xFF2236, 1.5f);
		} else {
			Fx.souls(l, at, 8, 0.4);
			Fx.flash(l, at, 0x5CFFB4, 1.8f);
			l.playSound(null, t.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1f, 1.2f);
		}
		if (pierce-- <= 0) discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult r) {
		if (level() instanceof ServerLevel l) {
			Vec3 at = r.getLocation();
			if (kind() == THORN) { discard(); return; }
			if (kind() == BLOOD_LANCE) Fx.bloodSplash(l, at, 10, 0.25);
			else Fx.souls(l, at, 6, 0.3);
			Fx.flash(l, at, kind() == BLOOD_LANCE ? 0xFF2236 : 0x5CFFB4, 1.2f);
		}
		discard();
	}

	@Override public boolean isPickable() { return false; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
}
