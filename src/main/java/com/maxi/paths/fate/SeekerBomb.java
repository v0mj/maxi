package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * Suchbombe (fate_seeker): a small bomb beetle (model bomb_seeker, clips walk / idle) that skitters along the ground after the
 * <b>hottest</b> creature within fate_seeker_range (burning first, then in lava or beside fire, then the most health; players
 * count), explodes on touching it (a NORMAL blast), rolls back to its owner, waits fate_seeker_wait_ticks and hunts again.
 * fate_seeker_blasts blasts or fate_seeker_ticks in all. No flying: gravity, steps up one block, hops a step it bumps into.
 * Not saved. Can be marked like any entity (it is pickable), never hurt.
 */
public class SeekerBomb extends Entity implements GeoEntity {
	public static final int HUNT = 0, RETURN = 1, WAIT = 2;
	private static final EntityDataAccessor<Boolean> MOVING = SynchedEntityData.defineId(SeekerBomb.class, EntityDataSerializers.BOOLEAN);

	private UUID owner;
	private int state = HUNT, blasts, waitLeft, life, targetId = -1, retarget;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public SeekerBomb(EntityType<? extends SeekerBomb> type, Level level) {
		super(type, level);
	}

	/** Rolls out at at (the walker's hand). */
	public static SeekerBomb spawn(ServerPlayer owner, Vec3 at) {
		ServerLevel l = owner.serverLevel();
		SeekerBomb s = new SeekerBomb(ModEntities.BOMB_SEEKER, l);
		s.owner = owner.getUUID();
		s.moveTo(at.x, at.y, at.z, owner.getYRot(), 0);
		s.setDeltaMovement(Vec3.directionFromRotation(0, owner.getYRot()).scale(0.25).add(0, 0.2, 0));
		l.addFreshEntity(s);
		return s;
	}

	public boolean moving() { return entityData.get(MOVING); }

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			clientTick();
			return;
		}
		Vec3 v = getDeltaMovement();
		if (!onGround()) v = v.add(0, -0.08, 0);
		ServerLevel l = (ServerLevel) level();
		ServerPlayer o = owner == null ? null : l.getServer().getPlayerList().getPlayer(owner);
		if (o == null || !o.isAlive() || o.level() != l || !com.maxi.magic.MagicState.get(o).has(com.maxi.magic.PathType.FATE) || ++life > Fate.ti("fate_seeker_ticks") || getY() < l.getMinBuildHeight() - 8) {
			fizzle(l);
			return;
		}

		Vec3 goal = null;
		double speed = 0.24;
		switch (state) {
			case HUNT -> {
				LivingEntity t = target(l, o);
				if (t == null) { goal = o.position(); speed = 0.14; if (distanceTo(o) < 2.2) goal = null; }
				else {
					goal = t.position();
					if (getBoundingBox().inflate(0.35).intersects(t.getBoundingBox())) {
						blast(l, o, t);
						return;
					}
				}
			}
			case RETURN -> {
				goal = o.position();
				speed = 0.3;
				if (distanceTo(o) < 1.8) { state = WAIT; waitLeft = Fate.ti("fate_seeker_wait_ticks"); goal = null; }
			}
			case WAIT -> {
				if (--waitLeft <= 0) { state = HUNT; Sfx.play(l, position(), ModSounds.BOMB_SEEKER, 0.6f, 1.4f); }
				if (distanceTo(o) > 3) goal = o.position();
			}
		}

		Vec3 flat = goal == null ? Vec3.ZERO : new Vec3(goal.x - getX(), 0, goal.z - getZ());
		if (flat.lengthSqr() > 0.04) {
			Vec3 want = flat.normalize().scale(speed);
			v = new Vec3(Mth.lerp(0.35, v.x, want.x), v.y, Mth.lerp(0.35, v.z, want.z));
			float yaw = (float) (Mth.atan2(flat.z, flat.x) * Mth.RAD_TO_DEG) - 90f;
			setYRot(Mth.approachDegrees(getYRot(), yaw, 25f));
		} else {
			v = new Vec3(v.x * 0.6, v.y, v.z * 0.6);
		}
		// bumped into a step higher than one block's stride: hop it
		if (horizontalCollision && onGround()) v = new Vec3(v.x, 0.42, v.z);
		setDeltaMovement(v);
		move(MoverType.SELF, getDeltaMovement());
		if (onGround()) setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));

		boolean mov = getDeltaMovement().horizontalDistanceSqr() > 0.004;
		if (mov != moving()) entityData.set(MOVING, mov);
		if (mov && tickCount % 5 == 0) Sfx.play(l, position(), ModSounds.BOMB_SEEKER, 0.35f, 1.2f + random.nextFloat() * 0.3f);
	}

	/** The hottest creature within range of the beetle (re-picked every 10 ticks, kept while it lives and stays in range). */
	private LivingEntity target(ServerLevel l, ServerPlayer o) {
		double range = Fate.v("fate_seeker_range");
		LivingEntity cur = targetId >= 0 && l.getEntity(targetId) instanceof LivingEntity le && le.isAlive() && le.distanceTo(this) <= range ? le : null;
		if (cur != null && --retarget > 0) return cur;
		retarget = 10;
		LivingEntity best = null;
		double bestScore = -1;
		for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range),
				x -> x.isAlive() && !x.isSpectator() && SpellDamage.canHit(o, x) && !SpellDamage.ally(o, x) && x.distanceTo(this) <= range)) {
			double score = Math.min(x.getHealth(), 500);
			if (x.isOnFire()) score += 2000;
			if (x.isInLava() || nearFire(l, x.blockPosition())) score += 1000;
			if (score > bestScore) { bestScore = score; best = x; }
		}
		targetId = best == null ? -1 : best.getId();
		return best;
	}

	private static boolean nearFire(ServerLevel l, BlockPos at) {
		for (BlockPos b : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1)))
			if (l.getBlockState(b).is(BlockTags.FIRE) || l.getBlockState(b).is(net.minecraft.world.level.block.Blocks.LAVA)
					|| l.getBlockState(b).is(BlockTags.CAMPFIRES)) return true;
		return false;
	}

	private void blast(ServerLevel l, ServerPlayer o, LivingEntity t) {
		BombBlast.explode(o, l, position().add(0, 0.3, 0), (float) Fate.v("fate_mark_radius"), (float) Fate.v("fate_mark_damage"), BombBlast.Kind.NORMAL, t, false);
		setDeltaMovement(getDeltaMovement().add(0, 0.35, 0)); // it is tossed up by its own bang
		if (++blasts >= Fate.ti("fate_seeker_blasts")) { discard(); return; }
		state = RETURN;
		targetId = -1;
	}

	/** Out of time (or its owner gone): the fuse fizzles out, a puff of smoke. */
	private void fizzle(ServerLevel l) {
		Vec3 at = position().add(0, 0.3, 0);
		l.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 4, 0.15, 0.1, 0.15, 0.01);
		l.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
		Fx.send(l, Fate.EMBER, at, 4, 0.2, 0.02);
		Sfx.play(l, at, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, 0.5f, 1.5f);
		discard();
	}

	/** The lit fuse sparks, a wisp of smoke, dust under the running legs. */
	private void clientTick() {
		Vec3 fuse = position().add(0, 0.62, 0);
		if (tickCount % 3 == 0) level().addParticle(ParticleTypes.SMALL_FLAME, fuse.x, fuse.y, fuse.z, 0, 0.01, 0);
		if (random.nextInt(4) == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, fuse.x, fuse.y, fuse.z,
				(random.nextDouble() - 0.5) * 0.1, 0.06, (random.nextDouble() - 0.5) * 0.1);
		if (random.nextInt(8) == 0) level().addParticle(ParticleTypes.SMOKE, fuse.x, fuse.y + 0.1, fuse.z, 0, 0.02, 0);
		if (moving() && random.nextInt(3) == 0) level().addParticle(ParticleTypes.POOF, getX(), getY() + 0.05, getZ(), 0, 0.01, 0);
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar c) {
		c.add(new AnimationController<>(this, "main", 3, s -> s.setAndContinue(s.getAnimatable().moving() ? WALK : IDLE)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	// ---------------------------------------------------------------- plain entity

	@Override protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(MOVING, false); }
	@Override public float maxUpStep() { return 1.0f; }
	@Override public boolean isPickable() { return true; } // Erste Bombe can mark it
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
