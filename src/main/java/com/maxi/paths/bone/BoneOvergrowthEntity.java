package com.maxi.paths.bone;

import com.maxi.Maxi;
import com.maxi.net.Net;
import com.maxi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Skeletal overgrowth (bone_armor): the foe's skeleton is forced to grow out of its body until it is a hulking bone
 * monstrosity. One entity follows the victim and runs the whole thing on its own clock (tickCount), so the caster, the
 * victim and everyone near see the same phase at the same time; the server decides every step.
 *
 *    0 ..  14  ACTIVATION  seized: the body twitches, the posture goes wrong, bone dust and a pale glow
 *   14 ..  34  GROWTH      the spine swells, bone pushes out of the shoulders and the upper back, ribs break out
 *   34 ..  58  MUTATION    spikes along the spine, shoulders, elbows and legs, plates over chest and limbs, the head encased
 *   58 ..  80  ROAR        the finished monster roars, fragments settle; from ROAR on the overgrowth protects it
 *   80 ..                  FORMED: heavy and slow, takes REDUCTION less damage, for bone_overgrowth_ticks
 *   SHED (30 ticks)        the bone cracks, breaks away and crumbles; the body is its own again
 * Body poses (rig clips ovg_*) and the bone geometry (geo/bone_overgrowth) are drawn by the client from this clock
 * (client fx/OvergrowthClient, render/OvergrowthRenderer). Damage is cut in LivingEntityMixin through reduction(), on
 * the server only, once per hit (after armour, before absorption).
 */
public class BoneOvergrowthEntity extends Entity {
	public static final int GROW = 14, MUTATE = 34, ROAR = 58, FORMED = 80, SHED = 30;

	private static final EntityDataAccessor<Integer> CASTER = SynchedEntityData.defineId(BoneOvergrowthEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> VICTIM = SynchedEntityData.defineId(BoneOvergrowthEntity.class, EntityDataSerializers.INT);
	/** Tick of the clock at which the bone starts to break away (FORMED + duration, or earlier when cut short). */
	private static final EntityDataAccessor<Integer> SHED_AT = SynchedEntityData.defineId(BoneOvergrowthEntity.class, EntityDataSerializers.INT);

	/** Running overgrowths by victim id (server): one body grows one monster at a time. */
	private static final Map<Integer, BoneOvergrowthEntity> BY_VICTIM = new HashMap<>();

	static final DustParticleOptions CRIMSON = new DustParticleOptions(new Vector3f(0.55f, 0.06f, 0.08f), 0.8f);
	static final DustParticleOptions PALE = new DustParticleOptions(new Vector3f(0.86f, 0.9f, 1f), 0.7f);

	private static final ResourceLocation SPEED = Maxi.id("bone_overgrowth_speed"), KNOCK = Maxi.id("bone_overgrowth_knockback"),
			PUNCH = Maxi.id("bone_overgrowth_punch"), SWING = Maxi.id("bone_overgrowth_swing");

	// server only
	private boolean heavy;
	private double lastWalk;
	private int lastHitFx;

	public BoneOvergrowthEntity(EntityType<? extends BoneOvergrowthEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Whether this entity is overgrown (or turning) right now. */
	public static boolean overgrown(Entity e) {
		BoneOvergrowthEntity o = BY_VICTIM.get(e.getId());
		return o != null && !o.isRemoved();
	}

	/**
	 * Damage multiplier for a hit on e (server): 1 - bone_overgrowth_reduction while the overgrowth protects it (from the
	 * roar until the bone starts to break away), else 1. Called once per hit, from LivingEntity.getDamageAfterMagicAbsorb.
	 */
	public static float reduction(LivingEntity e, DamageSource src, float amount) {
		BoneOvergrowthEntity o = BY_VICTIM.get(e.getId());
		if (o == null || o.isRemoved() || !o.protecting()) return 1f;
		if (amount > 0 && e.level() instanceof ServerLevel l && o.tickCount - o.lastHitFx > 4) {
			// the blow lands on bone: a dull crack, chips fly
			o.lastHitFx = o.tickCount;
			Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
			l.sendParticles(Ossuary.BONE_BITS, c.x, c.y, c.z, 6, 0.3, 0.4, 0.3, 0.1);
			Ossuary.sound(l, c, SoundEvents.BONE_BLOCK_HIT, 1.2f, 0.6f);
			Ossuary.sound(l, c, SoundEvents.SKELETON_HURT, 0.6f, 0.5f);
		}
		return 1f - Ossuary.v("bone_overgrowth_reduction");
	}

	/** Starts the overgrowth of victim by p, lasting ticks once formed. */
	static BoneOvergrowthEntity start(ServerLevel l, ServerPlayer p, LivingEntity v, int ticks) {
		BoneOvergrowthEntity e = new BoneOvergrowthEntity(ModEntities.BONE_OVERGROWTH, l);
		e.setPos(v.position());
		e.entityData.set(CASTER, p.getId());
		e.entityData.set(VICTIM, v.getId());
		e.entityData.set(SHED_AT, FORMED + Math.max(20, ticks));
		l.addFreshEntity(e);
		BY_VICTIM.put(v.getId(), e);
		// held while the bone takes it: it can still look round, but not walk off
		v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FORMED, 5, false, false, false));
		Vec3 c = v.position().add(0, v.getBbHeight() * 0.6, 0);
		Ossuary.sound(l, c, SoundEvents.WARDEN_HEARTBEAT, 1.6f, 0.55f);
		Ossuary.sound(l, c, SoundEvents.SKELETON_AMBIENT, 1.4f, 0.45f);
		Ossuary.sound(l, p.position(), SoundEvents.SOUL_ESCAPE.value(), 1.2f, 0.5f);
		Net.beam(l, p.position().add(0, 1.3, 0), c, 0xE8E0C8, 3);
		return e;
	}

	/** For the dev damage test (LightDemo): starts it without the spell. */
	public static BoneOvergrowthEntity debugStart(ServerLevel l, ServerPlayer p, LivingEntity v, int ticks) { return start(l, p, v, ticks); }

	public int casterId() { return entityData.get(CASTER); }
	public int victimId() { return entityData.get(VICTIM); }
	public Entity victim() { return level().getEntity(victimId()); }
	public int shedAt() { return entityData.get(SHED_AT); }
	public boolean shedding() { return tickCount >= shedAt(); }
	/** Whether the bone protects the victim now: from the roar until it starts to break away. */
	public boolean protecting() { return tickCount >= ROAR && tickCount < shedAt(); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(CASTER, -1);
		b.define(VICTIM, -1);
		b.define(SHED_AT, FORMED + 300);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) return;
		ServerLevel l = (ServerLevel) level();
		int t = tickCount;
		LivingEntity v = victim() instanceof LivingEntity le && le.isAlive() && !le.isRemoved() ? le : null;
		if (v == null) { discard(); return; } // dead or gone: nothing left to grow on (the corpse keeps nothing)
		setPos(v.position());
		// cut short before it is over (changed dimension): break away now
		if (!shedding() && v.level() != l) entityData.set(SHED_AT, t);
		if (t >= shedAt() + SHED) { discard(); return; }
		if (t == ROAR) heavy(v, true);
		if (t == shedAt()) { heavy(v, false); shed(l, v); }
		fx(l, t, v);
	}

	/** The weight of the bone: slow and hard to shove, slow heavy blows that throw foes back. */
	private void heavy(LivingEntity v, boolean on) {
		heavy = on;
		mod(v, Attributes.MOVEMENT_SPEED, SPEED, on ? -Ossuary.v("bone_overgrowth_slow") : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		mod(v, Attributes.KNOCKBACK_RESISTANCE, KNOCK, on ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
		mod(v, Attributes.ATTACK_KNOCKBACK, PUNCH, on ? 1.0 : 0, AttributeModifier.Operation.ADD_VALUE);
		mod(v, Attributes.ATTACK_SPEED, SWING, on ? -0.3 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	private static void mod(LivingEntity v, Holder<Attribute> a, ResourceLocation id, double amount, AttributeModifier.Operation op) {
		AttributeInstance inst = v.getAttribute(a);
		if (inst == null) return;
		inst.removeModifier(id);
		if (amount != 0) inst.addTransientModifier(new AttributeModifier(id, amount, op));
	}

	/** The bone breaks away: chunks fall off and crumble to dust. */
	private void shed(ServerLevel l, LivingEntity v) {
		Vec3 c = v.position().add(0, v.getBbHeight() * 0.6, 0);
		l.sendParticles(Ossuary.BONE_BLOCK, c.x, c.y, c.z, 30, 0.45, 0.6, 0.45, 0.12);
		l.sendParticles(Ossuary.BONE_BITS, c.x, c.y, c.z, 16, 0.4, 0.6, 0.4, 0.15);
		Ossuary.sound(l, c, SoundEvents.BONE_BLOCK_BREAK, 1.6f, 0.5f);
		Ossuary.sound(l, c, SoundEvents.SKELETON_DEATH, 0.9f, 0.6f);
	}

	/** Sounds and particles along the clock, from the victim's body. */
	private void fx(ServerLevel l, int t, LivingEntity v) {
		double h = v.getBbHeight();
		Vec3 feet = v.position(), chest = feet.add(0, h * 0.62, 0), back = chest.add(Ossuary.flatOr(v.getLookAngle(), new Vec3(0, 0, 1)).scale(-0.3));
		if (t < FORMED) {
			// activation: twitches and pale energy; growth and mutation: bone pushes through, every growth with a crack
			if (t % 2 == 0) l.sendParticles(PALE, chest.x, chest.y, chest.z, 2, 0.35, 0.5, 0.35, 0);
			if (t < GROW && t % 4 == 0) {
				l.sendParticles(ParticleTypes.WHITE_ASH, chest.x, chest.y, chest.z, 6, 0.4, 0.5, 0.4, 0.02);
				Ossuary.sound(l, chest, SoundEvents.SKELETON_STEP, 1.2f, 0.5f + random.nextFloat() * 0.3f);
			}
			int[] cracks = {14, 19, 24, 29, 34, 38, 42, 46, 50, 54};
			for (int k = 0; k < cracks.length; k++) if (t == cracks[k]) {
				Vec3 at = k < 4 ? back.add(0, 0.25, 0) : chest.add((random.nextDouble() - 0.5) * 0.6, (random.nextDouble() - 0.4) * h * 0.5, (random.nextDouble() - 0.5) * 0.6);
				l.sendParticles(Ossuary.BONE_BITS, at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.12);
				l.sendParticles(Ossuary.BONE_BLOCK, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.08);
				if (k % 3 == 1) l.sendParticles(CRIMSON, at.x, at.y, at.z, 3, 0.15, 0.15, 0.15, 0);
				Ossuary.sound(l, at, SoundEvents.BONE_BLOCK_BREAK, 1.1f, 0.45f + k * 0.03f);
				Ossuary.sound(l, at, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.35f, 1.5f);
				if (k == 0 || k == 4) Ossuary.sound(l, at, SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.6f);
			}
			if (t == ROAR + 2) {
				// the roar: a blast of dust and fragments, the ground shakes
				Ossuary.sound(l, chest, SoundEvents.RAVAGER_ROAR, 1.4f, 0.6f);
				Ossuary.sound(l, chest, SoundEvents.WARDEN_ROAR, 0.7f, 0.9f);
				Ossuary.sound(l, chest, SoundEvents.SKELETON_HORSE_DEATH, 0.8f, 0.5f);
				l.sendParticles(ParticleTypes.WHITE_ASH, chest.x, chest.y, chest.z, 40, 1.2, 0.8, 1.2, 0.05);
				l.sendParticles(Ossuary.BONE_BITS, chest.x, chest.y + 0.3, chest.z, 24, 0.6, 0.5, 0.6, 0.25);
				BlockState under = l.getBlockState(BlockPos.containing(feet.x, feet.y - 0.5, feet.z));
				if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), feet.x, feet.y + 0.1, feet.z, 30, 1.0, 0.1, 1.0, 0.15);
				Net.shake(l, chest, 14, 0.5f, 10);
			}
			// fragments settle round the feet
			if (t > ROAR + 6 && t % 3 == 0) l.sendParticles(Ossuary.BONE_BITS, feet.x, feet.y + 0.6, feet.z, 2, 0.6, 0.3, 0.6, 0.02);
		} else if (!shedding()) {
			// formed: a pale breath round the bone, creaks now and then, heavy steps
			if (t % 6 == 0) l.sendParticles(PALE, chest.x, chest.y + 0.2, chest.z, 1, 0.45, 0.6, 0.45, 0);
			if (t % 50 == 0) Ossuary.sound(l, chest, SoundEvents.SKELETON_AMBIENT, 0.7f, 0.4f);
			if (v.onGround() && v.walkDist - lastWalk > 0.75) {
				lastWalk = v.walkDist;
				Ossuary.sound(l, feet, SoundEvents.WARDEN_STEP, 0.9f, 0.8f + random.nextFloat() * 0.15f);
				Ossuary.sound(l, feet, SoundEvents.BONE_BLOCK_STEP, 1.2f, 0.5f);
				BlockState under = l.getBlockState(BlockPos.containing(feet.x, feet.y - 0.5, feet.z));
				if (!under.isAir()) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), feet.x, feet.y + 0.05, feet.z, 5, 0.3, 0.02, 0.3, 0.05);
			}
		} else if (t < shedAt() + SHED) {
			// the bone breaks away piece by piece
			if ((t - shedAt()) % 3 == 0) {
				Vec3 at = chest.add((random.nextDouble() - 0.5) * 0.8, (random.nextDouble() - 0.5) * h * 0.6, (random.nextDouble() - 0.5) * 0.8);
				l.sendParticles(Ossuary.BONE_BLOCK, at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.05);
				l.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y, at.z, 4, 0.3, 0.3, 0.3, 0.01);
				Ossuary.sound(l, at, SoundEvents.BONE_BLOCK_BREAK, 0.8f, 0.7f + random.nextFloat() * 0.3f);
			}
		}
		if (t < shedAt() && v.walkDist < lastWalk) lastWalk = v.walkDist;
	}

	/** A blow by an overgrown body lands: bone grinds on bone. */
	public static void onMelee(LivingEntity attacker, LivingEntity hit) {
		BoneOvergrowthEntity o = BY_VICTIM.get(attacker.getId());
		if (o == null || !o.protecting() || !(hit.level() instanceof ServerLevel l)) return;
		Vec3 c = hit.position().add(0, hit.getBbHeight() * 0.55, 0);
		l.sendParticles(Ossuary.BONE_BITS, c.x, c.y, c.z, 10, 0.25, 0.3, 0.25, 0.15);
		l.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 8, 0.3, 0.3, 0.3, 0.3);
		Ossuary.sound(l, c, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 0.7f, 0.6f);
		Ossuary.sound(l, c, SoundEvents.BONE_BLOCK_BREAK, 1f, 0.5f);
		Net.shake(l, c, 6, 0.25f, 4);
	}

	@Override
	public void remove(RemovalReason reason) {
		BY_VICTIM.values().removeIf(r -> r == this);
		if (heavy && victim() instanceof LivingEntity v) heavy(v, false);
		super.remove(reason);
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}

	/** Server stop: per-player and per-entity state keyed by game time or entity id must not leak into the next world. */
	public static void clearState() { BY_VICTIM.clear(); }
}
