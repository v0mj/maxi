package com.maxi.paths.earth;

import com.maxi.fx.Fx;
import com.maxi.fx.FxBlockEntity;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.net.Net;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Earth mastery: a boulder pulled together from the land crashes down on the target. */
public class MeteorEntity extends Projectile {
	private Vec3 target;
	private float power = 1;
	private float damage = 30;

	public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static void call(ServerLevel level, Entity owner, Vec3 target, float power, float damage) {
		MeteorEntity m = new MeteorEntity(ModEntities.METEOR, level);
		m.setOwner(owner);
		Vec3 back = Targeting.flat(owner.getLookAngle()).scale(-16);
		Vec3 start = target.add(back.x, 38, back.z);
		m.setPos(start);
		m.target = target;
		m.power = power;
		m.damage = damage;
		m.setDeltaMovement(target.subtract(start).scale(1 / 30.0));
		level.addFreshEntity(m);
		level.playSound(null, target.x, target.y, target.z, SoundEvents.WITHER_SHOOT, SoundSource.PLAYERS, 3f, 0.4f);
	}

	@Override
	protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (level() instanceof ServerLevel l) {
			if (target == null || tickCount > 80) { discard(); return; }
			Vec3 next = position().add(v);
			BlockHitResult hit = l.clip(new ClipContext(position().add(0, 1.5, 0), next.add(0, 1.5, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			if (hit.getType() != HitResult.Type.MISS || position().distanceTo(target) < v.length() + 0.5) {
				impact(l, hit.getType() != HitResult.Type.MISS ? hit.getLocation() : target);
				return;
			}
			if (tickCount % 6 == 0) l.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 2f, 0.5f);
		} else trail(v);
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
	}

	private void trail(Vec3 v) {
		RandomSource r = random;
		Vec3 c = position().add(0, 1.5, 0);
		for (int i = 0; i < 8; i++) {
			Vec3 at = c.add(r.nextGaussian() * 1.2, r.nextGaussian() * 1.2, r.nextGaussian() * 1.2);
			level().addParticle(new GlowOptions(ModParticles.GLOW, i % 2 == 0 ? 0xFF8A2A : 0xFFD070, 1.2f + r.nextFloat(), 14, 0), at.x, at.y, at.z, -v.x * 0.1, -v.y * 0.1, -v.z * 0.1);
		}
		level().addParticle(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 0, 0.05, 0);
		level().addParticle(new GlowOptions(ModParticles.FLASH, 0xFF7020, 9f, 3, 0), c.x, c.y, c.z, 0, 0, 0);
	}

	private void impact(ServerLevel l, Vec3 at) {
		Entity owner = getOwner();
		for (LivingEntity t : Targeting.around(owner == null ? this : owner, at, 8)) {
			float f = (float) (1 - t.position().distanceTo(at) / 9);
			SpellDamage.hurt(t, this, owner, PathType.EARTH, damage * power * Math.max(0.25f, f));
			SpellDamage.knock(t, at, 1.6 * f, 0.9 * f + 0.3);
			t.igniteForSeconds(3);
		}
		TerrainHealer h = TerrainHealer.get(l);
		BlockPos c = BlockPos.containing(at);
		for (int dx = -4; dx <= 4; dx++)
			for (int dz = -4; dz <= 4; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 4.2) continue;
				int depth = d < 2 ? 2 : 1;
				for (int dy = 0; dy < depth + 2; dy++) {
					BlockPos p = c.offset(dx, 1 - dy, dz);
					BlockState s = h.rip(l, p, 300 + (int) (d * 10));
					if (s != null && dy == 0 && d > 3.4 && l.random.nextInt(3) == 0)
						FxBlockEntity.spike(l, Vec3.atBottomCenterOf(p).add(dx * 0.2, 0, dz * 0.2), com.maxi.paths.earth.EarthSkills.spikeLook(s), 40, 1.8f, 0.4f);
				}
			}
		Fx.burst(l, at.add(0, 1, 0), 0xFF8A2A, 80, 1.1, 0.8f);
		Fx.flash(l, at.add(0, 1, 0), 0xFFD070, 18f);
		Fx.ring(l, at.add(0, 0.3, 0), 1, 0xFFB060, 48, 0.8f, 0.9);
		com.maxi.paths.earth.EarthSkills.waveRing(l, this, at, 11, 2, 0.9f);
		Fx.send(l, ParticleTypes.EXPLOSION_EMITTER, at, 1, 0, 0);
		Fx.send(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, at.add(0, 1, 0), 30, 2.5, 0.05);
		l.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 4f, 0.5f);
		l.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 2f, 0.3f);
		Net.shake(l, at, 48, 1.6f, 30);
		discard();
	}

	@Override public boolean isPickable() { return false; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 256 * 256; }
}
