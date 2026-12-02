package com.maxi.paths.illusion;

import com.maxi.Config;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/**
 * An illusory double of a player (Illusion path). A real, server-side living entity, so mobs can be made to chase and strike it
 * and every client sees it in the same place; it is never a fake player. The client CloneRenderer draws it with its owner's skin
 * (wide or slim), armour and held items, which the server copies onto it; other players see a solid double with its owner's
 * name, the owner sees it translucent. It deals no damage of its own: the server decides every real hit. One blow and it shatters.
 *
 * <p>Synced for the client: owner (whose skin), mode (behaviour, see below), life (ticks until it shatters by itself), alpha
 * (how solid it is drawn for others, 0..1; afterimages are faint) and frozen (an afterimage: the pose does not animate).
 *
 * <p>All behaviour runs on the server and is steered by velocity, so the legs walk by themselves on the client. It has no goals.
 */
public class CloneEntity extends PathfinderMob {
	/** MIMIC: follows the owner's moves with a delay from an offset (Mirror Doubles). MOMENTUM: carries on the owner's last
	 *  motion, then stops (Phantom Step decoy). ASSAULT: rushes a target and strikes (False Assault). PHANTOM: walks the
	 *  mirror ring and lunges out of it (Mirror Prison). DECOY: stands beside the owner as the false self (Reality
	 *  Misdirection). ORBIT: circles the owner (Infinite Reflections). AFTERIMAGE: a frozen, fading copy of the owner's pose. */
	public static final int MIMIC = 0, MOMENTUM = 1, ASSAULT = 2, PHANTOM = 3, DECOY = 4, ORBIT = 5, AFTERIMAGE = 6;
	/** How it breaks: LOUD (a blow: shards, glass, sound), SOFT (it runs out or is spent: small shards, a whisper), SILENT. */
	public static final int LOUD = 0, SOFT = 1, SILENT = 2;

	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> ALPHA = SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(CloneEntity.class, EntityDataSerializers.BOOLEAN);

	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static final int LUNGE_TICKS = 22;

	// ---- server-side state (never saved, never synced)
	/** The cast that made it (mirage cap per cast); may be null. */
	public Illusion.Cast cast;
	private int age, remaining, total, delay = 6;
	private boolean shattered;
	private float fHead, fBody, fPitch, startAlpha = 0.45f;
	private Vec3 offset = Vec3.ZERO, anchor, momentum = Vec3.ZERO;
	private int momentumTicks;
	private LivingEntity target;
	private int arriveTicks, arrivedAt = -1;
	private Vec3 ringCenter;
	private double ringRadius, ringAngle, ringSpeed, orbitAngle;
	private LivingEntity lungeTarget;
	private int lunge;

	public CloneEntity(EntityType<? extends CloneEntity> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder attributes() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 2).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 16);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(OWNER, Optional.empty());
		b.define(MODE, MIMIC);
		b.define(LIFE, 200);
		b.define(ALPHA, 1f);
		b.define(FROZEN, false);
	}

	public UUID owner() { return entityData.get(OWNER).orElse(null); }
	public void setOwner(UUID id) { entityData.set(OWNER, Optional.ofNullable(id)); }
	public int mode() { return entityData.get(MODE); }
	public void setMode(int m) { entityData.set(MODE, m); }
	public int life() { return entityData.get(LIFE); }
	public void setLife(int t) { entityData.set(LIFE, t); }
	public float alpha() { return entityData.get(ALPHA); }
	public void setAlpha(float a) { entityData.set(ALPHA, a); }
	public boolean frozen() { return entityData.get(FROZEN); }
	public void setFrozen(boolean f) { entityData.set(FROZEN, f); }

	// ---------------------------------------------------------------- spawning and set-up

	/**
	 * A double of owner at at: owner's look, name, armour and both hands, no drops. Modes that need more (an offset, a motion, a
	 * target, a ring) are set up by the setters below right after.
	 */
	public static CloneEntity spawn(ServerLevel l, ServerPlayer owner, Vec3 at, int mode, int life) {
		CloneEntity c = new CloneEntity(ModEntities.CLONE, l);
		c.moveTo(at.x, at.y, at.z, owner.getYRot(), owner.getXRot());
		c.setOwner(owner.getUUID());
		c.setMode(mode);
		c.setLife(life);
		c.remaining = c.total = Math.max(1, life);
		c.fHead = owner.yHeadRot;
		c.fBody = owner.yBodyRot;
		c.fPitch = owner.getXRot();
		c.applyFace();
		c.yRotO = c.getYRot();
		c.yHeadRotO = c.yHeadRot;
		c.yBodyRotO = c.yBodyRot;
		c.setCustomName(owner.getName());
		c.setCustomNameVisible(true);
		AttributeInstance hp = c.getAttribute(Attributes.MAX_HEALTH);
		if (hp != null) hp.setBaseValue(Math.max(1, Config.dmg("illusion_clone_health")));
		c.setHealth(c.getMaxHealth());
		c.copyLook(owner);
		if (mode == MIMIC) {
			boolean repl = com.maxi.magic.MagicState.get(owner).unlocked.contains("illusion_p_replication");
			c.delay = (int) Config.dmg(repl ? "illusion_mimic_delay_ticks_replication" : "illusion_mimic_delay_ticks");
		}
		if (mode == AFTERIMAGE) {
			c.setFrozen(true);
			c.setNoGravity(true);
			c.setNoAi(true);
			c.setAlpha(c.startAlpha);
			c.setPose(owner.isShiftKeyDown() ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING);
			c.setSprinting(owner.isSprinting());
		}
		l.addFreshEntity(c);
		Illusion.register(owner, c);
		return c;
	}

	/** The cast it belongs to (its mirage cap). */
	public CloneEntity cast(Illusion.Cast c) { cast = c; return this; }

	/** MIMIC: where it stands relative to the owner, local (right, forward), turned with the owner's body. */
	public CloneEntity offset(double right, double forward) { offset = new Vec3(right, 0, forward); return this; }

	/** MOMENTUM: runs on at this horizontal velocity (blocks per tick) for ticks, then stands. */
	public CloneEntity momentum(Vec3 v, int ticks) {
		momentum = new Vec3(v.x, 0, v.z);
		momentumTicks = ticks;
		if (momentum.lengthSqr() > 1e-6) fBody = fHead = Illusion.yawOf(momentum.x, momentum.z);
		return this;
	}

	/** ASSAULT: rushes the target and stands before it exactly ticks after it was made. */
	public CloneEntity assault(LivingEntity t, int ticks) { target = t; arriveTicks = Math.max(2, ticks); return this; }

	/** PHANTOM: walks the ring round c (radius, start angle, angular speed in radians per tick). */
	public CloneEntity ring(Vec3 c, double radius, double angle, double speed) {
		ringCenter = c; ringRadius = radius; ringAngle = angle; ringSpeed = speed;
		return this;
	}

	/** ORBIT: where on its circle it starts (radians). */
	public CloneEntity orbit(double angle) { orbitAngle = angle; return this; }

	/** PHANTOM: a feint out of the ring at t and back (no damage: glass sparks and a swing). */
	public void lunge(LivingEntity t) {
		if (mode() != PHANTOM || lunge > 0 || shattered) return;
		lungeTarget = t;
		lunge = LUNGE_TICKS;
	}

	public boolean lunging() { return lunge > 0; }
	public boolean shattered() { return shattered; }

	/** Pulls the owner's armour and both hands onto the double (the client draws them). */
	private void copyLook(ServerPlayer owner) {
		for (EquipmentSlot s : SLOTS) {
			ItemStack st = owner.getItemBySlot(s);
			if (!ItemStack.matches(st, getItemBySlot(s))) setItemSlot(s, st.copy());
			setDropChance(s, 0f);
		}
	}

	// ---------------------------------------------------------------- breaking

	/** Breaks it: the SHATTER effect and glass, or only a few small shards, or nothing. Server only, once. */
	public void shatter(int style) {
		if (shattered || !(level() instanceof ServerLevel l)) return;
		shattered = true;
		Vec3 c = position().add(0, 0.9, 0);
		if (style != SILENT && mode() != AFTERIMAGE) {
			if (style == LOUD) {
				IllusionFxEntity.spawn(l, IllusionFxEntity.SHATTER, position(), 14, 1f, -1).collapse(10);
				Illusion.glass(l, c, 14, 0.4);
				Illusion.sound(l, c, SoundEvents.GLASS_BREAK, 1f, 1.2f + l.random.nextFloat() * 0.3f);
				Illusion.sound(l, c, SoundEvents.AMETHYST_BLOCK_BREAK, 1f, 1.3f);
			} else {
				IllusionFxEntity.spawn(l, IllusionFxEntity.SHATTER, position(), 10, 0.6f, -1).collapse(7);
				Illusion.glass(l, c, 6, 0.3);
				Illusion.sound(l, c, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.5f, 1.9f);
			}
		}
		Illusion.unregister(this);
		discard();
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		if (level().isClientSide || isRemoved() || shattered) return false;
		if (mode() == AFTERIMAGE) return false;
		if (src.is(DamageTypeTags.IS_FALL) || src.is(DamageTypes.IN_WALL) || src.is(DamageTypes.CRAMMING) || src.is(DamageTypes.DROWN)) return false;
		// the owner's own spells pass through his doubles; his blade does not
		Entity cause = src.getEntity();
		if (src.is(SpellDamage.SPELL) && cause != null && cause.getUUID().equals(owner())) return false;
		Illusion.cloneStruck(this, src);
		shatter(LOUD);
		return true;
	}

	// ---------------------------------------------------------------- behaviour

	@Override
	public void tick() {
		if (level().isClientSide) { super.tick(); return; }
		ServerLevel l = (ServerLevel) level();
		ServerPlayer owner = owner() == null ? null : l.getServer().getPlayerList().getPlayer(owner());
		if (owner == null || !owner.isAlive() || owner.serverLevel() != l) { Illusion.unregister(this); discard(); return; }
		age++;
		if (--remaining <= 0) {
			if (mode() == AFTERIMAGE) { Illusion.unregister(this); discard(); } else shatter(SOFT);
			return;
		}
		if (mode() == AFTERIMAGE) setAlpha(startAlpha * remaining / (float) total);
		else if (remaining <= 12 || age % 5 == 0) setLife(remaining);
		if (age % 10 == 1) copyLook(owner);
		if (mode() != AFTERIMAGE) drive(l, owner);
		if (shattered) return;
		super.tick();
		applyFace();
	}

	private void applyFace() {
		setYRot(fBody);
		yBodyRot = fBody;
		yHeadRot = fHead;
		setXRot(fPitch);
	}

	private void drive(ServerLevel l, ServerPlayer owner) {
		switch (mode()) {
			case MIMIC -> {
				Illusion.Sample s = Illusion.sample(owner.getUUID(), delay);
				if (s == null) s = Illusion.live(owner);
				Vec3 want = new Vec3(s.x(), s.y(), s.z()).add(Illusion.local(offset, s.bodyYaw()));
				follow(want, 0.55);
				fHead = s.headYaw();
				fBody = s.bodyYaw();
				fPitch = s.pitch();
				setSprinting(s.sprint());
				setPose(s.sneak() ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING);
				if (s.swing()) swing(InteractionHand.MAIN_HAND);
			}
			case MOMENTUM -> {
				Vec3 v = getDeltaMovement();
				if (age <= momentumTicks && !(horizontalCollision && age > 3)) setDeltaMovement(momentum.x, v.y, momentum.z);
				else setDeltaMovement(0, v.y, 0);
				if (age <= momentumTicks && horizontalCollision && onGround()) getJumpControl().jump();
			}
			case ASSAULT -> assaultTick();
			case PHANTOM -> phantomTick(l);
			case DECOY -> {
				if (anchor == null) anchor = position();
				follow(anchor, 0.18);
				fBody = owner.yBodyRot;
				fHead = owner.yHeadRot + Mth.sin(age * 0.09f) * 18f;
				fPitch = owner.getXRot() * 0.5f;
				if (age % 90 == 45) swing(InteractionHand.MAIN_HAND);
			}
			case ORBIT -> {
				double a = orbitAngle + age * 0.045;
				Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
				follow(owner.position().add(out.scale(2.5)), 0.5);
				fBody = fHead = Illusion.yawOf(out.x, out.z);
				fPitch = 0;
			}
			default -> {}
		}
	}

	/** Walks toward want (blocks per tick at most), hops a block that is in the way, teleports when far behind. */
	private void follow(Vec3 want, double maxSpeed) {
		Vec3 to = want.subtract(position());
		double dh = Math.hypot(to.x, to.z);
		if (dh > 8 || Math.abs(to.y) > 6) {
			if (level().noCollision(this, getBoundingBox().move(to))) {
				moveTo(want.x, want.y, want.z, getYRot(), getXRot());
				setDeltaMovement(Vec3.ZERO);
			}
			return;
		}
		double sp = Math.min(maxSpeed, dh * 0.45);
		Vec3 v = dh < 0.08 ? Vec3.ZERO : new Vec3(to.x / dh * sp, 0, to.z / dh * sp);
		setDeltaMovement(v.x, getDeltaMovement().y, v.z);
		if (onGround() && (to.y > 0.45 || (horizontalCollision && dh > 0.5))) getJumpControl().jump();
	}

	private void stand() {
		Vec3 v = getDeltaMovement();
		setDeltaMovement(0, v.y, 0);
	}

	private void assaultTick() {
		if (target == null || !target.isAlive() || target.level() != level()) { shatter(SOFT); return; }
		Vec3 to = target.position().subtract(position());
		double dist = Math.hypot(to.x, to.z);
		if (arrivedAt >= 0) {
			stand();
			if (age >= arrivedAt + 3) shatter(SOFT);
		} else {
			int left = arriveTicks - age;
			if (left <= 0 || dist < 1.1) {
				arrivedAt = age;
				swing(InteractionHand.MAIN_HAND);
				stand();
			} else {
				double sp = Mth.clamp((dist - 0.9) / left, 0.2, 0.9);
				setDeltaMovement(to.x / dist * sp, getDeltaMovement().y, to.z / dist * sp);
				if (onGround() && (to.y > 0.45 || horizontalCollision)) getJumpControl().jump();
			}
		}
		if (dist > 0.05) { fBody = fHead = Illusion.yawOf(to.x, to.z); fPitch = 0; }
	}

	private void phantomTick(ServerLevel l) {
		if (ringCenter == null) return;
		if (lunge > 0 && lungeTarget != null && lungeTarget.isAlive() && lungeTarget.level() == level()) {
			int el = LUNGE_TICKS - lunge;
			lunge--;
			Vec3 tp = lungeTarget.position();
			Vec3 flat = new Vec3(tp.x - getX(), 0, tp.z - getZ());
			double d = flat.length();
			Vec3 dir = d < 1e-3 ? Vec3.ZERO : flat.scale(1 / d);
			if (el < 9) follow(tp.subtract(dir.scale(1.1)), 0.42);
			else stand();
			if (el == 9) {
				swing(InteractionHand.MAIN_HAND);
				Vec3 at = tp.add(0, lungeTarget.getBbHeight() * 0.55, 0);
				Illusion.glass(l, at, 8, 0.3);
				Illusion.glow(l, at, Illusion.SILVER, 4, 0.25, 0.04);
				Illusion.sound(l, at, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8f, 1.5f);
				Illusion.sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7f, 1.8f);
			}
			if (d > 0.05) { fBody = fHead = Illusion.yawOf(dir.x, dir.z); fPitch = 0; }
			return;
		}
		lunge = 0;
		lungeTarget = null;
		Vec3 want = ringCenter.add(Math.cos(ringAngle) * ringRadius, 0, Math.sin(ringAngle) * ringRadius);
		double d = Math.hypot(want.x - getX(), want.z - getZ());
		if (d < 1.2) ringAngle += ringSpeed;
		follow(want, d > 1.5 ? 0.32 : 0.22);
		Vec3 v = getDeltaMovement();
		if (v.x * v.x + v.z * v.z > 4e-4) { fBody = fHead = Illusion.yawOf(v.x, v.z); fPitch = 0; }
	}

	// ---------------------------------------------------------------- the rest of the entity

	@Override public boolean removeWhenFarAway(double d) { return false; }
	@Override public boolean shouldDropExperience() { return false; }
	@Override protected boolean shouldDropLoot() { return false; }
	@Override public boolean isPushable() { return mode() != AFTERIMAGE; }
	@Override public boolean isPickable() { return mode() != AFTERIMAGE && super.isPickable(); }
	/** An illusion neither shoves nor is shoved. */
	@Override public void push(Entity other) {}
	@Override protected void pushEntities() {}
	@Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }
	@Override protected void playStepSound(BlockPos pos, BlockState state) {}
	@Override public void addAdditionalSaveData(CompoundTag tag) {}
	@Override public void readAdditionalSaveData(CompoundTag tag) {}
}
