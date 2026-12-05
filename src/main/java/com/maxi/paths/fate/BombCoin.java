package com.maxi.paths.fate;

import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Splittermuenze (fate_coin): a flicked brass coin (model bomb_coin, clip spin). Flies fast and nearly straight for
 * fate_coin_range blocks; on hitting a creature or a block it bursts into a shrapnel cloud ({@link Shrapnel}). Gone without a
 * burst when it flies too far. Not saved.
 */
public class BombCoin extends ThrowableProjectile implements GeoEntity {
	private Vec3 start;
	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public BombCoin(EntityType<? extends BombCoin> type, Level level) {
		super(type, level);
	}

	public static BombCoin throwFrom(ServerPlayer owner, Vec3 at, Vec3 dir) {
		ServerLevel l = owner.serverLevel();
		BombCoin c = new BombCoin(ModEntities.BOMB_COIN, l);
		c.setOwner(owner);
		c.setPos(at);
		c.start = at;
		c.shoot(dir.x, dir.y, dir.z, 2.0f, 0f);
		l.addFreshEntity(c);
		return c;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			if (tickCount % 2 == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.1, getZ(), 0, 0, 0);
			return;
		}
		if (start == null) start = position();
		if (isAlive() && position().distanceTo(start) > Fate.v("fate_coin_range")) {
			((ServerLevel) level()).sendParticles(ParticleTypes.SMOKE, getX(), getY(), getZ(), 3, 0.05, 0.05, 0.05, 0.01);
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !(e instanceof BubbleBomb) && !(e instanceof SeekerBomb)
				&& (getOwner() == null || SpellDamage.canHit(getOwner(), e) && !SpellDamage.ally(getOwner(), e));
	}

	@Override
	protected void onHit(HitResult r) {
		super.onHit(r);
		if (level().isClientSide || !isAlive()) return;
		Vec3 at = r.getLocation();
		if (r instanceof BlockHitResult b) at = at.add(Vec3.atLowerCornerOf(b.getDirection().getNormal()).scale(0.3));
		if (r instanceof EntityHitResult e) at = e.getEntity().position().add(0, e.getEntity().getBbHeight() * 0.5, 0);
		if (getOwner() instanceof ServerPlayer o)
			Shrapnel.cloud(o, (ServerLevel) level(), at, Fate.v("fate_coin_cloud_radius"), Fate.ti("fate_coin_cloud_ticks"), true);
		discard();
	}

	@Override protected double getDefaultGravity() { return 0.006; }
	@Override protected void defineSynchedData(SynchedEntityData.Builder b) {}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation SPIN = RawAnimation.begin().thenLoop("spin");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar c) {
		c.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(SPIN)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
