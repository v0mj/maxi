package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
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

import java.util.HashSet;
import java.util.Set;

/**
 * Quecksilberklinge (mirror_shards): a droplet of liquid chrome thrown from the hand that stretches into a blade as it flies
 * (geo/mirror_blade, clip stretch). It hits the first creature in its way, or it hits a block and glances off it once (a true
 * reflection about the face's normal, a little slower) and then, on the second block, splashes. No block is ever harmed.
 * The shot carries MirrorParry.TAG like every chrome shot of the path.
 * <p>
 * Chrome attacks (plan 2026-12-03-mirror-chrome-attacks, Task B): a walker's fan is made on the arm first: the blades are entities from the
 * start, but they hang in a fan in front of the walker (spread +-35 degrees, wobbling and stretching, they follow the walker) for
 * {@link #HANG_TICKS} ticks (a tick more each) before they fly: while they hang they neither move nor hit.
 */
public class MirrorShard extends Projectile implements GeoEntity {
	private float damage = 4f;
	private int bounces = 1;
	private int life = 24;
	/** Fired by a double: it hurts players at half (MirrorDoubles.pvpFactor). */
	private boolean echo;
	private final Set<Integer> hit = new HashSet<>();
	/** Ticks the blade still hangs in the fan (server side; the client reads the synced value). */
	private int hang;
	private int fanK, fanN;
	private HumanoidArm arm = HumanoidArm.RIGHT;
	private double speed = 1.6, range = 20;
	/** Ticks a blade hangs in the fan before it flies (the stretch clip takes the same). */
	public static final int HANG_TICKS = 5;
	private static final EntityDataAccessor<Integer> HANG = SynchedEntityData.defineId(MirrorShard.class, EntityDataSerializers.INT);
	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public MirrorShard(EntityType<? extends MirrorShard> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Throws one blade from from along dir (any length) at speed blocks a tick; it lives for the range in blocks. */
	public static MirrorShard shoot(ServerLevel l, Entity owner, Vec3 from, Vec3 dir, double speed, float damage, double range, int bounces, boolean echo) {
		MirrorShard s = new MirrorShard(ModEntities.MIRROR_SHARD, l);
		s.setOwner(owner);
		s.setPos(from);
		s.damage = damage;
		s.bounces = bounces;
		s.echo = echo;
		s.life = (int) Math.ceil(range / Math.max(0.2, speed)) + 2;
		Vec3 d = dir.normalize();
		s.setDeltaMovement(d.scale(speed));
		s.addTag(MirrorParry.TAG);
		ProjectileUtil.rotateTowardsMovement(s, 1f);
		s.xRotO = s.getXRot();
		s.yRotO = s.getYRot();
		l.addFreshEntity(s);
		return s;
	}

	/**
	 * Makes blade k of n of a walker's fan: it hangs in front of the arm for hangTicks, then flies at what the walker looks at (a fan 7 degrees
	 * apart, a little up and down). The blade is there from the start: the client draws it forming out of the arm.
	 */
	public static MirrorShard hanging(ServerLevel l, ServerPlayer owner, int k, int n, float damage, double speed, double range, int bounces, int hangTicks) {
		MirrorShard s = new MirrorShard(ModEntities.MIRROR_SHARD, l);
		s.setOwner(owner);
		s.damage = damage;
		s.bounces = bounces;
		s.fanK = k;
		s.fanN = n;
		s.arm = owner.getMainArm();
		s.speed = speed;
		s.range = range;
		s.hang = Math.max(1, hangTicks);
		s.entityData.set(HANG, s.hang);
		s.addTag(MirrorParry.TAG);
		s.place(owner);
		s.xRotO = s.getXRot();
		s.yRotO = s.getYRot();
		s.xo = s.getX(); s.yo = s.getY(); s.zo = s.getZ();
		l.addFreshEntity(s);
		return s;
	}

	/** True while the blade hangs in the fan (synced). */
	public boolean hanging() { return entityData.get(HANG) > 0; }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) { b.define(HANG, 0); }

	// ---------------------------------------------------------------- the fan

	private static Vec3 turn(Vec3 v, double deg) {
		double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
		return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
	}

	/** Puts the blade at its place in the fan: out of the walker's shoulder along its own direction, pointing along it. */
	private void place(ServerPlayer o) {
		Vec3 look = o.getLookAngle();
		double span = 35.0;
		double off = fanN > 1 ? (fanK - (fanN - 1) / 2.0) * (2 * span / (fanN - 1)) : 0;
		Vec3 dir = turn(look, off);
		// the fan rises a little in the middle, like a hand of cards
		dir = new Vec3(dir.x, dir.y + 0.12 * (1 - Math.abs(off) / span), dir.z).normalize();
		Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
		Vec3 root = o.getEyePosition().add(look.scale(0.15)).add(right.scale(arm == HumanoidArm.RIGHT ? 0.3 : -0.3)).add(0, -0.35, 0);
		setPos(root.add(dir.scale(0.65)));
		setYRot(MirrorFx.yawOf(dir));
		setXRot(MirrorFx.pitchOf(dir));
	}

	/** The fan flies: each blade at the point the walker looks at, a little apart. */
	private void launch(ServerLevel l, ServerPlayer o) {
		Vec3 aim = Targeting.lookPoint(o, range);
		Vec3 base = aim.subtract(position());
		if (base.lengthSqr() < 2.25) base = o.getLookAngle();
		base = base.normalize();
		double off = fanN > 1 ? (fanK - (fanN - 1) / 2.0) * 7.0 : 0;
		Vec3 dir = turn(base, off);
		dir = new Vec3(dir.x, dir.y + (fanK % 2 == 0 ? 1 : -1) * 0.025 * (1 + fanK / 2), dir.z).normalize();
		hang = 0;
		entityData.set(HANG, 0);
		life = (int) Math.ceil(range / Math.max(0.2, speed)) + 2;
		setDeltaMovement(dir.scale(speed));
		hurtMarked = true;
		ProjectileUtil.rotateTowardsMovement(this, 1f);
		xRotO = getXRot();
		yRotO = getYRot();
		Fx.send(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f, 14, 1f), position(), 2, 0.06, 0.02);
		Mirror.sound(l, position(), SoundEvents.TRIDENT_RETURN, 0.18f, 1.9f + 0.05f * fanK);
		Mirror.sound(l, position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.12f, 1.9f);
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !hit.contains(e.getId()) && SpellDamage.canHit(getOwner(), e);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (level() instanceof ServerLevel l) {
			if (hang > 0) {
				// in the fan: it follows the walker, forming; it neither moves on nor hits
				if (!(getOwner() instanceof ServerPlayer o) || !o.isAlive() || o.level() != l) { discard(); return; }
				place(o);
				if (--hang <= 0) launch(l, o);
				else {
					entityData.set(HANG, hang);
					if (tickCount % 4 == 0) Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f, 18, 1f), position().add(0, -0.1, 0), new Vec3(0, -0.02, 0));
				}
				return;
			}
			if (--life <= 0) { fizzle(l); return; }
			HitResult r = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (r instanceof EntityHitResult er) { onHitEntity(er); if (isRemoved()) return; }
			else if (r instanceof BlockHitResult br && r.getType() == HitResult.Type.BLOCK) { onHitBlock(br, v); return; }
			// a thin glint trail now and then (the real trail is the client's)
			if (tickCount % 3 == 0) MirrorFx.glint(l, position());
		} else {
			if (hanging()) return;
			trail(v);
		}
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
		ProjectileUtil.rotateTowardsMovement(this, 1f);
	}

	/** The metal it leaves behind: a bead every third tick (each splashes where it lands, five blades make a carpet otherwise) (they fall and splash), and a thin glint now and then. */
	private void trail(Vec3 v) {
		if (tickCount % 3 == 0) {
			Vec3 at = position().add(random.nextGaussian() * 0.03, random.nextGaussian() * 0.03, random.nextGaussian() * 0.03);
			level().addParticle(new GlowOptions(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.55f + random.nextFloat() * 0.45f, 16, 1f), at.x, at.y, at.z,
					random.nextGaussian() * 0.01, random.nextGaussian() * 0.01 - 0.005, random.nextGaussian() * 0.01);
		}
		if (random.nextInt(2) == 0) level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, 0, 0);
	}

	@Override
	protected void onHitEntity(EntityHitResult r) {
		if (!(r.getEntity() instanceof LivingEntity t) || !(level() instanceof ServerLevel l)) return;
		hit.add(t.getId());
		float dmg = damage * (t instanceof Player && echo ? MirrorDoubles.pvpFactor() : 1f);
		SpellDamage.hurt(t, this, getOwner(), PathType.MIRROR, dmg);
		Vec3 v = getDeltaMovement();
		SpellDamage.knock(t, position().subtract(v), 0.25, 0.08);
		Vec3 at = r.getLocation();
		MirrorFx.splash(l, at, v.normalize().scale(-0.4), 8);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.3f, 10, 0), at, 1, 0, 0);
		Fx.send(l, ParticleTypes.CRIT, at, 3, 0.15, 0.2);
		Mirror.sound(l, at, SoundEvents.TRIDENT_HIT, 0.5f, 1.5f);
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_BREAK, 0.5f, 1.4f);
		discard();
	}

	/** A block: the first time the blade glances off (reflection about the normal of the face it struck), the second time it splashes. */
	private void onHitBlock(BlockHitResult r, Vec3 v) {
		ServerLevel l = (ServerLevel) level();
		Direction face = r.getDirection();
		Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
		Vec3 at = r.getLocation();
		if (bounces > 0 && v.lengthSqr() > 1e-4) {
			bounces--;
			Vec3 out = v.subtract(n.scale(2 * v.dot(n))).scale(0.92);
			setPos(at.add(n.scale(0.1)));
			setDeltaMovement(out);
			ProjectileUtil.rotateTowardsMovement(this, 1f);
			xRotO = getXRot();
			yRotO = getYRot();
			hurtMarked = true;
			// the glance: a ring of chrome off the face, a bright ping
			MirrorFx.splash(l, at.add(n.scale(0.05)), n, 6);
			MirrorFx.crownModel(l, at.add(n.scale(0.03)), n, 0.5f); // a small chrome crown where it glanced off
			Fx.send(l, ParticleTypes.ELECTRIC_SPARK, at.add(n.scale(0.05)), 5, 0.1, 0.25);
			Fx.send(l, ParticleTypes.END_ROD, at.add(n.scale(0.05)), 2, 0.05, 0.05);
			Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7f, 1.9f);
			Mirror.sound(l, at, SoundEvents.SHIELD_BLOCK, 0.35f, 1.7f);
			life += 8;
			hit.clear();
			return;
		}
		setPos(at.add(n.scale(0.05)));
		splashOut(l, at, n);
		discard();
	}

	private void fizzle(ServerLevel l) {
		MirrorFx.splash(l, position(), Vec3.ZERO, 4);
		discard();
	}

	private void splashOut(ServerLevel l, Vec3 at, Vec3 n) {
		MirrorFx.splash(l, at.add(n.scale(0.05)), n, 10);
		MirrorFx.crownModel(l, at.add(n.scale(0.03)), n, 1.0f); // the last splash: a bigger crown
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.1f, 10, 0), at.add(n.scale(0.04)), 1, 0, 0);
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_BREAK, 0.45f, 1.5f);
		Mirror.sound(l, at, SoundEvents.SLIME_SQUISH, 0.3f, 0.8f);
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 1.8f);
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation STRETCH = RawAnimation.begin().thenPlay("stretch").thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 0, s -> s.setAndContinue(STRETCH)));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
