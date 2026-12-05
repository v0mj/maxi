package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Luftblasen (fate_bubbles): a floating bubble bomb (model bomb_bubble: a near see-through shell, an ember spark inside, clip
 * idle). Drifts the way it was blown, slowly homes on the nearest foe inside a fate_bubbles_cone_degrees cone ahead and bursts
 * into a SMALL blast on touching one. Stops against walls and hovers there. Pops harmlessly after fate_bubbles_ticks.
 * Unsichtbare Blasen (fate_p_bubbles): never sent to anyone but the owner ({@link #broadcastToPlayer}).
 */
public class BubbleBomb extends Entity implements GeoEntity {
	private static final EntityDataAccessor<Integer> SEED = SynchedEntityData.defineId(BubbleBomb.class, EntityDataSerializers.INT);

	private UUID owner;
	private boolean hidden;
	private int life;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public BubbleBomb(EntityType<? extends BubbleBomb> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	public static BubbleBomb spawn(ServerPlayer owner, Vec3 at, Vec3 motion, boolean hidden) {
		ServerLevel l = owner.serverLevel();
		BubbleBomb b = new BubbleBomb(ModEntities.BOMB_BUBBLE, l);
		b.owner = owner.getUUID();
		b.hidden = hidden;
		b.moveTo(at.x, at.y, at.z, owner.getYRot(), 0);
		b.setDeltaMovement(motion);
		b.entityData.set(SEED, l.random.nextInt(1000));
		l.addFreshEntity(b);
		return b;
	}

	/** A per-bubble number the renderer uses to wobble each one a little differently. */
	public int seed() { return entityData.get(SEED); }

	@Override
	public boolean broadcastToPlayer(ServerPlayer p) {
		if (hidden && owner != null && !owner.equals(p.getUUID())) return false;
		return super.broadcastToPlayer(p);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) { clientTick(); return; }
		ServerLevel l = (ServerLevel) level();
		ServerPlayer o = owner == null ? null : l.getServer().getPlayerList().getPlayer(owner);
		if (o == null || !o.isAlive() || o.level() != l || !com.maxi.magic.MagicState.get(o).has(com.maxi.magic.PathType.FATE)) { discard(); return; }
		if (++life > Fate.ti("fate_bubbles_ticks")) { pop(l); return; }

		Vec3 v = getDeltaMovement();
		// homing: the nearest foe inside the cone ahead pulls the bubble its way, a little each tick
		double cos = Math.cos(Math.toRadians(Fate.v("fate_bubbles_cone_degrees")));
		Vec3 dir = v.lengthSqr() < 1e-4 ? o.getLookAngle() : v.normalize();
		LivingEntity best = null;
		double bestD = 16;
		for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(16),
				x -> x.isAlive() && !x.isSpectator() && SpellDamage.canHit(o, x) && !SpellDamage.ally(o, x))) {
			Vec3 to = x.position().add(0, x.getBbHeight() * 0.5, 0).subtract(position());
			double d = to.length();
			if (d < bestD && (d < 1.2 || to.normalize().dot(dir) >= cos)) { bestD = d; best = x; }
			if (getBoundingBox().inflate(0.1).intersects(x.getBoundingBox())) {
				BombBlast.explode(o, l, position(), (float) Fate.v("fate_small_radius"), (float) Fate.v("fate_small_damage"), BombBlast.Kind.SMALL, x, false);
				discard();
				return;
			}
		}
		double speed = Math.max(0.06, Math.min(0.22, v.length()));
		if (best != null) {
			Vec3 want = best.position().add(0, best.getBbHeight() * 0.5, 0).subtract(position()).normalize().scale(Math.max(speed, 0.14));
			v = v.add(want.subtract(v).scale(0.08));
		} else {
			v = v.scale(0.985); // slows to a lazy drift
			if (v.length() < 0.05) v = v.normalize().scale(0.05);
		}
		// a soft bob
		v = v.add(0, Math.sin((tickCount + seed()) * 0.15) * 0.004, 0);
		setDeltaMovement(v);
		move(MoverType.SELF, v);
		if (horizontalCollision || verticalCollision) setDeltaMovement(getDeltaMovement().scale(0.2));
		if (!hidden && tickCount % 30 == seed() % 30) Sfx.play(l, position(), ModSounds.BOMB_BUBBLE, 0.15f, 1.6f + random.nextFloat() * 0.3f);
	}

	/** Its time is up: a harmless pop, a puff and a couple of embers. */
	private void pop(ServerLevel l) {
		Vec3 at = position().add(0, 0.2, 0);
		Sfx.play(l, at, ModSounds.BOMB_BUBBLE, 0.6f, 1.3f);
		l.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.05);
		l.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.01);
		Fx.send(l, Fate.EMBER, at, 3, 0.15, 0.02);
		discard();
	}

	private void clientTick() {
		Vec3 c = position().add(0, 0.22, 0);
		if (random.nextInt(5) == 0) level().addParticle(ParticleTypes.BUBBLE_POP, c.x + (random.nextDouble() - 0.5) * 0.3, c.y + (random.nextDouble() - 0.5) * 0.3, c.z + (random.nextDouble() - 0.5) * 0.3, 0, 0, 0);
		if (random.nextInt(7) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, c.x, c.y, c.z, 0, 0.005, 0);
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar c) {
		c.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(IDLE)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	// ---------------------------------------------------------------- plain entity

	@Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(SEED, 0); }
	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
