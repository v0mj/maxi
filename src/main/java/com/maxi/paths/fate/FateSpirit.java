package com.maxi.paths.fate;

import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import com.maxi.net.Net;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * "Der Unausweichliche": the Fate path's spirit (plan docs/superpowers/plans/2026-12-03-fate-path.md). One per player who
 * walks the path. Calm and polite: it never walks, it flickers (2 ticks gone, then standing elsewhere), keeps 1.6 blocks
 * behind-left of its owner and does not attack anyone itself. Not living, not saved, no physics, cannot be pushed or hit.
 *
 * Modes: FOLLOW (stand beside the owner), TARGET (stand in front of a creature and gaze at it: fate_send, mastery hops) and
 * SPOT (stand at a fixed place for a while: fate_send at a block, fate_swap). Synced to the client: owner, who it gazes at,
 * the flicker counter and an action byte (point / cast) that the renderer's animation controller plays.
 *
 * Spirit mode (fate_possess): POSSESSED is set, FOLLOW / TARGET / SPOT are bypassed and the spirit flies where the owner's
 * client input (Net.PossessInputC2S) steers it, never through solid blocks and never farther than fate_possess_range from
 * the body. The body stays put (speed and jump strength frozen, FREEZE) and takes damage as usual: any damage ends it.
 */
public class FateSpirit extends Entity implements GeoEntity {
	/** Flicker counter: set to TOTAL when a flicker begins, one less per tick. Above SHOWN_AT the spirit is gone; at JUMP_AT it stands at its new place. */
	public static final int FLICKER_TOTAL = 7, SHOWN_AT = 5, JUMP_AT = 6;
	/** Actions the renderer plays as a clip (FateSpirit.act): 1 point, 2 cast. */
	public static final int ACT_POINT = 1, ACT_CAST = 2;
	/** GAZE value for "looking at a place, not a creature". */
	private static final int GAZE_SPOT = -2, GAZE_NONE = -1;
	/** Farther than this from its place the spirit flickers instead of floating over. */
	private static final double FLICKER_DIST = 4.0;
	/** Quiet time after a flicker in which following only floats (an owner on elytra must not make it flicker every tick). */
	private static final int FLICKER_COOLDOWN = 10;
	private static final int FOLLOW = 0, TARGET = 1, SPOT = 2;
	private static final double[] UPS = {0, 0.5, 1.0, 1.5};

	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(FateSpirit.class, EntityDataSerializers.OPTIONAL_UUID);
	/** Entity id of the creature it gazes at, GAZE_SPOT while it gazes at a place, GAZE_NONE otherwise. */
	private static final EntityDataAccessor<Integer> GAZE = SynchedEntityData.defineId(FateSpirit.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FLICKER = SynchedEntityData.defineId(FateSpirit.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> ACTION = SynchedEntityData.defineId(FateSpirit.class, EntityDataSerializers.BYTE);
	/** The owner flies the spirit (spirit mode). */
	private static final EntityDataAccessor<Boolean> POSSESSED = SynchedEntityData.defineId(FateSpirit.class, EntityDataSerializers.BOOLEAN);
	/** Marks the two attribute modifiers that hold the body still while its owner is the spirit. */
	private static final ResourceLocation FREEZE = Maxi.id("fate_possess");
	private static final String POSSESS_SKILL = "fate_possess";

	/**
	 * Client hook (PossessClient): while the local player steers this spirit, the camera looks where the player looks, every
	 * frame (the spirit's own rotation only arrives with the server's tick).
	 */
	public interface ViewHook {
		boolean controls(FateSpirit s);
		float yaw(FateSpirit s, float pt);
		float pitch(FateSpirit s, float pt);
	}
	public static volatile ViewHook VIEW;

	/** Where a cast starts while the spirit is flown: its eye, the way it looks, and the entity to aim from (Targeting takes any Entity). */
	public record Origin(Vec3 eye, Vec3 look, Entity entity) {}

	/** The one spirit of each player (server only). */
	private static final Map<UUID, FateSpirit> SPIRITS = new HashMap<>();
	private static long stamp;

	// server only
	private int mode = FOLLOW, targetId = -1, holdLeft, arriveAct, actionLeft, pendingAct, pendingIn, cooldown;
	private boolean forceFlicker;
	// spirit mode (server only): ticks left, the owner's latest input, the speed it flies at, the gaze it keeps meanwhile
	private int possessLeft, gazeLeft;
	private float inFwd, inStr, inYaw, inPitch;
	private boolean inJump, inSneak;
	private long lastInput;
	private Vec3 pvel = Vec3.ZERO;
	private Vec3 spot = Vec3.ZERO;
	private float spotYaw;
	private long seen;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	public FateSpirit(EntityType<? extends FateSpirit> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	// ---------------------------------------------------------------- life cycle

	/** Registers the spirit's own events and hooks; called once from Maxi.onInitialize. */
	public static void init() {
		Fate.GAZE = p -> {
			FateSpirit s = SPIRITS.get(p.getUUID());
			return s == null || s.isRemoved() ? null : s.gazeTarget();
		};
		Fate.FLICKER_TO = (p, e) -> {
			FateSpirit s = ensure(p);
			if (s != null && e != null && e.isAlive()) s.sendTo(e, Fate.ti("fate_inevitable_hop_ticks") + 20);
		};
		ServerTickEvents.END_SERVER_TICK.register(FateSpirit::reconcile);
		// any damage to the body ends spirit mode
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, src, base, taken, blocked) -> {
			if (taken > 0 && e instanceof ServerPlayer p) {
				FateSpirit s = SPIRITS.get(p.getUUID());
				if (s != null && s.possessed()) s.endPossession(p, false);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			FateSpirit s = SPIRITS.remove(h.player.getUUID());
			if (s != null) s.discard();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			for (FateSpirit s : SPIRITS.values()) s.discard();
			SPIRITS.clear();
		});
	}

	/** Every tick: each living player on the Fate path has exactly one spirit in their world; everyone else's is gone (path reset, death, world change). */
	private static void reconcile(MinecraftServer server) {
		stamp++;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			FateSpirit s = SPIRITS.get(p.getUUID());
			// a body is only held still while its spirit is flown (the spirit is gone: world change, death, path reset)
			if (s == null || s.isRemoved() || !s.possessed()) thaw(p);
			if (!wants(p)) continue;
			if (s == null || s.isRemoved() || s.level() != p.level()) {
				if (s != null) s.discard();
				s = spawn(p);
				SPIRITS.put(p.getUUID(), s);
			}
			s.seen = stamp;
		}
		if (!SPIRITS.isEmpty()) SPIRITS.values().removeIf(s -> {
			if (s.seen == stamp) return false;
			s.discard();
			return true;
		});
	}

	private static boolean wants(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && MagicState.get(p).has(PathType.FATE);
	}

	private static FateSpirit spawn(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		FateSpirit s = new FateSpirit(ModEntities.FATE_SPIRIT, l);
		s.entityData.set(OWNER, Optional.of(p.getUUID()));
		Vec3 at = s.followSpot(p);
		s.setPos(at);
		s.xo = at.x; s.yo = at.y; s.zo = at.z;
		s.setYRot(p.getYHeadRot());
		s.yRotO = s.getYRot();
		s.entityData.set(FLICKER, FLICKER_TOTAL); // it flickers into being
		l.addFreshEntity(s);
		s.seen = stamp;
		return s;
	}

	/** The owner's spirit, or null if they have none (not on the Fate path, dead). */
	public static FateSpirit of(ServerPlayer p) {
		FateSpirit s = SPIRITS.get(p.getUUID());
		return s == null || s.isRemoved() ? null : s;
	}

	/** The owner's spirit, made on the spot if the tick that makes it has not run yet (a skill cast the very tick the path awakened). */
	public static FateSpirit ensure(ServerPlayer p) {
		FateSpirit s = of(p);
		if (s != null || !wants(p)) return s;
		s = spawn(p);
		SPIRITS.put(p.getUUID(), s);
		return s;
	}

	/** Plays a clip on the owner's spirit: ACT_POINT or ACT_CAST. */
	public static void act(ServerPlayer owner, int action) {
		FateSpirit s = of(owner);
		if (s != null) s.setAction(action);
	}

	// ---------------------------------------------------------------- state

	public UUID ownerId() { return entityData.get(OWNER).orElse(null); }
	public int flicker() { return entityData.get(FLICKER); }
	public int action() { return entityData.get(ACTION); }
	public int gazeId() { return entityData.get(GAZE); }
	/** Looking at a creature or at a place (the gaze clip plays). */
	public boolean gazing() { return gazeId() != GAZE_NONE; }
	/** The owner flies the spirit. */
	public boolean possessed() { return entityData.get(POSSESSED); }

	/** The creature it gazes at, or null. */
	public LivingEntity gazeTarget() {
		int id = gazeId();
		return id >= 0 && level().getEntity(id) instanceof LivingEntity le && le.isAlive() ? le : null;
	}

	/** Where it stands once a flicker in progress is over (so a swap never takes the place of a spirit that is just flickering away). */
	public Vec3 restingPos() {
		UUID oid = ownerId();
		if (flicker() <= SHOWN_AT || oid == null || !(level().getPlayerByUUID(oid) instanceof ServerPlayer owner)) return position();
		return spotFor(owner, gazeTarget());
	}

	private void setAction(int a) {
		if (action() != 0) {
			// stop the clip first so the client restarts it, then start it two ticks later
			pendingAct = a;
			pendingIn = 2;
			actionLeft = 0;
			entityData.set(ACTION, (byte) 0);
		} else applyAction(a);
	}

	private void applyAction(int a) {
		entityData.set(ACTION, (byte) a);
		actionLeft = a == ACT_POINT ? 34 : 22; // a little past the clip (1.6 s / 1.0 s)
	}

	/** Hinsehen at a creature: flicker next to it and gaze at it for ticks. */
	public void sendTo(LivingEntity t, int ticks) {
		if (possessed()) { gazeAt(t, ticks); return; } // flown: it does not leave its owner's hands, it only looks
		boolean same = mode == TARGET && targetId == t.getId();
		mode = TARGET;
		targetId = t.getId();
		holdLeft = ticks;
		entityData.set(GAZE, t.getId());
		if (!same) { forceFlicker = true; arriveAct = ACT_POINT; }
	}

	/**
	 * Flicker to a place (back is the way it was aimed: if the place is inside a wall it is pulled back along it) and stand there
	 * for ticks. gaze: play the gaze clip (it looks at the place) and point once it arrived.
	 */
	public void holdAt(Vec3 at, Vec3 back, float yaw, int ticks, boolean gaze) {
		if (possessed()) return;
		ServerLevel l = (ServerLevel) level();
		Vec3 b = back.lengthSqr() < 1e-6 ? Vec3.ZERO : back.normalize();
		Vec3 p = pick(l, at, at.subtract(b.scale(0.7)), at.subtract(b.scale(1.4)), at);
		mode = SPOT;
		spot = gaze ? drop(l, p) : p;
		spotYaw = yaw;
		holdLeft = ticks;
		targetId = -1;
		entityData.set(GAZE, gaze ? GAZE_SPOT : GAZE_NONE);
		forceFlicker = true;
		arriveAct = gaze ? ACT_POINT : 0;
	}

	private void endHold() {
		mode = FOLLOW;
		targetId = -1;
		arriveAct = 0;
		entityData.set(GAZE, GAZE_NONE);
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) { clientTick(); return; }
		UUID oid = ownerId();
		if (oid == null || !(level().getPlayerByUUID(oid) instanceof ServerPlayer owner) || !owner.isAlive()) { discard(); return; }
		ServerLevel l = (ServerLevel) level();

		// clips
		if (actionLeft > 0 && --actionLeft == 0) entityData.set(ACTION, (byte) 0);
		if (pendingAct != 0 && --pendingIn <= 0) { applyAction(pendingAct); pendingAct = 0; }

		if (possessed()) { tickPossessed(l, owner); return; }

		LivingEntity tgt = null;
		if (mode == TARGET) {
			tgt = level().getEntity(targetId) instanceof LivingEntity le && le.isAlive() ? le : null;
			if (tgt == null) endHold();
		}
		if (mode != FOLLOW && --holdLeft <= 0) { endHold(); tgt = null; }

		// flicker: gone for two ticks, then standing at its place; the clip plays from the first tick
		int f = flicker();
		if (f > 0) {
			entityData.set(FLICKER, --f);
			if (f == JUMP_AT) {
				Vec3 at = spotFor(owner, tgt);
				setPos(at);
				xo = at.x; yo = at.y; zo = at.z;
				setYRot(yawFor(owner, tgt, at));
				yRotO = getYRot();
				flickerFx(l, at);
				cooldown = FLICKER_COOLDOWN;
			}
		}
		if (cooldown > 0) cooldown--;

		Vec3 spotNow = spotFor(owner, tgt);
		float want = yawFor(owner, tgt, spotNow);
		float d = Mth.wrapDegrees(want - getYRot());
		setYRot(getYRot() + Mth.clamp(d * 0.2f, -12f, 12f));

		if (f <= SHOWN_AT) {
			Vec3 pos = position();
			double dist = pos.distanceTo(spotNow);
			if (f == 0 && (forceFlicker || (dist > FLICKER_DIST && cooldown == 0))) {
				forceFlicker = false;
				entityData.set(FLICKER, FLICKER_TOTAL);
				flickerFx(l, pos);
			} else if (dist > 0.02) {
				setPos(pos.add(spotNow.subtract(pos).scale(dist > FLICKER_DIST ? 0.3 : 0.22)));
			}
			if (f == 0 && arriveAct != 0 && !forceFlicker && dist < 1.0) { setAction(arriveAct); arriveAct = 0; }
		}

		if (random.nextInt(600) == 0) l.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.NEUTRAL, 0.12f, 0.5f);
	}

	// ---------------------------------------------------------------- spirit mode

	/** Cast origin of the owner's spells while the spirit is flown (eye and look of the spirit), else null. */
	public static Origin castOrigin(ServerPlayer p) {
		FateSpirit s = of(p);
		return s != null && s.possessed() ? new Origin(s.getEyePosition(), s.getLookAngle(), s) : null;
	}

	/** The entity a spell aims from: the spirit while it is flown (Targeting.lookEntity / lookPoint take any Entity), else the player. */
	public static Entity aimer(ServerPlayer p) {
		FateSpirit s = of(p);
		return s != null && s.possessed() ? s : p;
	}

	public static boolean possessed(ServerPlayer p) {
		FateSpirit s = of(p);
		return s != null && s.possessed();
	}

	/** Casting fate_possess again ends it: no cost, no cooldown check (MagicServer.cast asks before it looks at either). True if it did. */
	public static boolean toggleOff(ServerPlayer p, String skillId) {
		if (!POSSESS_SKILL.equals(skillId)) return false;
		FateSpirit s = of(p);
		if (s == null || !s.possessed()) return false;
		s.endPossession(p, false);
		return true;
	}

	/** The owner's client input for this tick (Net.PossessInputC2S). Ignored unless their spirit is flown. */
	public static void onInput(ServerPlayer p, Net.PossessInputC2S in) {
		FateSpirit s = of(p);
		if (s == null || !s.possessed()) return;
		s.inFwd = clean(in.forward(), 1f);
		s.inStr = clean(in.strafe(), 1f);
		s.inJump = in.jump();
		s.inSneak = in.sneak();
		s.inYaw = Float.isFinite(in.yaw()) ? Mth.wrapDegrees(in.yaw()) : s.inYaw;
		s.inPitch = Float.isFinite(in.pitch()) ? Mth.clamp(in.pitch(), -90f, 90f) : s.inPitch;
		s.lastInput = s.level().getGameTime();
	}

	private static float clean(float v, float max) { return Float.isFinite(v) ? Mth.clamp(v, -max, max) : 0f; }

	/** Spirit mode begins: the spirit stays where it is (or comes to its owner if it is out of range) and the owner's input flies it. */
	public boolean beginPossession(ServerPlayer owner, int ticks) {
		if (possessed()) return false;
		ServerLevel l = (ServerLevel) level();
		endHold();
		forceFlicker = false;
		pvel = Vec3.ZERO;
		gazeLeft = 0;
		Vec3 here = restingPos();
		if (here.distanceTo(owner.position()) > Fate.v("fate_possess_range")) here = followSpot(owner);
		setPos(here);
		xo = here.x; yo = here.y; zo = here.z;
		inYaw = owner.getYRot();
		inPitch = owner.getXRot();
		setYRot(inYaw);
		setXRot(inPitch);
		yRotO = inYaw;
		entityData.set(FLICKER, 0);
		entityData.set(POSSESSED, true);
		possessLeft = ticks;
		lastInput = l.getGameTime();
		freeze(owner);
		l.playSound(null, here.x, here.y + 1, here.z, SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 0.5f, 0.5f);
		l.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.6f, 0.5f);
		l.sendParticles(ParticleTypes.ASH, owner.getX(), owner.getY() + 1, owner.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
		Fx.send(l, Fx.opt(ModParticles.GLOW, PathType.FATE.color, 0.16f, 16, -0.004f), here.add(0, 1.2, 0), 6, 0.35, 0.02);
		return true;
	}

	/** Spirit mode ends: the body is free, the spirit goes back to its place at the owner's side (flickering if that is far). */
	public void endPossession(ServerPlayer owner, boolean quiet) {
		if (!possessed()) return;
		ServerLevel l = (ServerLevel) level();
		entityData.set(POSSESSED, false);
		entityData.set(GAZE, GAZE_NONE);
		thaw(owner);
		pvel = Vec3.ZERO;
		gazeLeft = 0;
		forceFlicker = position().distanceTo(followSpot(owner)) > 2.0;
		if (!quiet) {
			l.playSound(null, getX(), getY() + 1, getZ(), SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 0.4f, 0.45f);
			l.sendParticles(ParticleTypes.ASH, getX(), getY() + 1.2, getZ(), 6, 0.3, 0.8, 0.3, 0.02);
		}
	}

	/** While flown: it only looks at a creature (the gaze clip, Fate.GAZE for the misfortune multiplier) for ticks. */
	private void gazeAt(LivingEntity t, int ticks) {
		entityData.set(GAZE, t.getId());
		gazeLeft = ticks;
	}

	private void tickPossessed(ServerLevel l, ServerPlayer owner) {
		if (--possessLeft <= 0) { endPossession(owner, false); return; }
		freeze(owner); // idempotent: the body stays put
		if (gazeLeft > 0 && (--gazeLeft == 0 || gazeTarget() == null)) { gazeLeft = 0; entityData.set(GAZE, GAZE_NONE); }

		// the owner's input, or none if it stopped coming (a lagging or closed client must not let it drift on)
		boolean fresh = l.getGameTime() - lastInput <= 5;
		float fwd = fresh ? inFwd : 0, str = fresh ? inStr : 0;
		setYRot(inYaw);
		setXRot(inPitch);
		float yr = inYaw * Mth.DEG_TO_RAD;
		Vec3 wish = new Vec3(-Mth.sin(yr), 0, Mth.cos(yr)).scale(fwd).add(new Vec3(Mth.cos(yr), 0, Mth.sin(yr)).scale(str));
		wish = wish.add(0, (fresh && inJump ? 1 : 0) - (fresh && inSneak ? 1 : 0), 0);
		if (wish.lengthSqr() > 1) wish = wish.normalize();
		// floats: it eases into its speed and out of it
		pvel = pvel.scale(0.5).add(wish.scale(Fate.v("fate_possess_speed") * 0.5));

		Vec3 old = position();
		boolean stuck = !free(l, bodyBox(old)); // started inside a block (a crawl space): it may drift out, no more
		Vec3 mv = stuck ? pvel : collide(l, pvel);
		if (Math.abs(mv.x - pvel.x) > 1e-4) pvel = new Vec3(0, pvel.y, pvel.z);
		if (Math.abs(mv.y - pvel.y) > 1e-4) pvel = new Vec3(pvel.x, 0, pvel.z);
		if (Math.abs(mv.z - pvel.z) > 1e-4) pvel = new Vec3(pvel.x, pvel.y, 0);
		Vec3 np = old.add(mv);
		// never farther from the body than fate_possess_range, never out of the world border
		Vec3 off = np.subtract(owner.position());
		double range = Fate.v("fate_possess_range"), len = off.length();
		if (len > range) np = owner.position().add(off.scale(range / len));
		if (!l.getWorldBorder().isWithinBounds(np) || (!stuck && !free(l, bodyBox(np)))) np = old;
		if (np.distanceToSqr(old) > 1e-8) setPos(np);
	}

	/** The part of a move the blocks allow: down/up first, then each horizontal axis, so it slides along walls. */
	private Vec3 collide(ServerLevel l, Vec3 d) {
		AABB box = bodyBox(position());
		List<VoxelShape> hits = new ArrayList<>();
		for (VoxelShape s : l.getBlockCollisions(null, box.expandTowards(d))) hits.add(s);
		double dy = Shapes.collide(Direction.Axis.Y, box, hits, d.y);
		box = box.move(0, dy, 0);
		double dx = Shapes.collide(Direction.Axis.X, box, hits, d.x);
		box = box.move(dx, 0, 0);
		double dz = Shapes.collide(Direction.Axis.Z, box, hits, d.z);
		return new Vec3(dx, dy, dz);
	}

	/** No solid block in the box (entities such as boats do not hold the spirit). */
	private static boolean free(ServerLevel l, AABB box) { return !l.getBlockCollisions(null, box).iterator().hasNext(); }

	/** What the flown spirit bumps into: 0.6 wide, 1.9 high (its camera sits 1.7 up), so it fits through a two-block door. */
	private static AABB bodyBox(Vec3 c) {
		return new AABB(c.x - 0.3, c.y, c.z - 0.3, c.x + 0.3, c.y + 1.9, c.z + 0.3);
	}

	/** Holds the body still: no walking (speed 0) and no jumping (jump strength 0); transient, so nothing of it is ever saved. */
	private static void freeze(ServerPlayer p) {
		hold(p.getAttribute(Attributes.MOVEMENT_SPEED));
		hold(p.getAttribute(Attributes.JUMP_STRENGTH));
	}

	private static void hold(AttributeInstance a) {
		if (a != null && !a.hasModifier(FREEZE)) a.addTransientModifier(new AttributeModifier(FREEZE, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	private static void thaw(ServerPlayer p) {
		AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED), j = p.getAttribute(Attributes.JUMP_STRENGTH);
		if (a != null && a.hasModifier(FREEZE)) a.removeModifier(FREEZE);
		if (j != null && j.hasModifier(FREEZE)) j.removeModifier(FREEZE);
	}

	/** Quiet gold dust and ash falling from the hem, only while it can be seen. */
	private void clientTick() {
		if (flicker() > SHOWN_AT) return;
		ViewHook h = VIEW;
		if (h != null && h.controls(this)) return; // dust right at the owner's own camera would only be in the way
		if (tickCount % 6 == 0) {
			level().addParticle(Fx.opt(ModParticles.GLOW, PathType.FATE.color, 0.08f + random.nextFloat() * 0.05f, 22, -0.002f),
					getX() + (random.nextDouble() - 0.5) * 0.7, getY() + 0.5 + random.nextDouble() * 2.0, getZ() + (random.nextDouble() - 0.5) * 0.7, 0, 0.004, 0);
		}
		if (random.nextInt(12) == 0) {
			level().addParticle(ParticleTypes.ASH, getX() + (random.nextDouble() - 0.5) * 0.8, getY() + 0.4, getZ() + (random.nextDouble() - 0.5) * 0.8, 0, -0.01, 0);
		}
	}

	/** SOUL_ESCAPE low and six ash particles (plus a little gold) where it leaves and where it arrives. */
	public static void flickerFx(ServerLevel l, Vec3 at) {
		Vec3 c = at.add(0, 1.2, 0);
		l.playSound(null, c.x, c.y, c.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.NEUTRAL, 0.5f, 0.55f);
		l.sendParticles(ParticleTypes.ASH, c.x, c.y, c.z, 6, 0.3, 0.8, 0.3, 0.02);
		Fx.send(l, Fx.opt(ModParticles.GLOW, PathType.FATE.color, 0.14f, 16, -0.004f), c, 5, 0.35, 0.01);
	}

	// ---------------------------------------------------------------- where it stands and looks

	private Vec3 spotFor(ServerPlayer owner, LivingEntity tgt) {
		return switch (mode) {
			case TARGET -> tgt != null ? nearTarget(owner, tgt) : followSpot(owner);
			case SPOT -> spot;
			default -> followSpot(owner);
		};
	}

	/** At the owner's left shoulder, half a step back: beside you, never between a third-person camera and you. */
	private Vec3 followSpot(ServerPlayer owner) {
		float y = owner.yBodyRot * Mth.DEG_TO_RAD;
		Vec3 fwd = new Vec3(-Mth.sin(y), 0, Mth.cos(y)), left = new Vec3(Mth.cos(y), 0, Mth.sin(y));
		Vec3 o = owner.position();
		return pick((ServerLevel) level(), o.subtract(fwd.scale(0.4)).add(left.scale(1.5)), o.subtract(fwd.scale(0.4)).subtract(left.scale(1.5)),
				o.subtract(fwd.scale(1.6)), o);
	}

	/** On the owner's side of the creature, close enough to look it in the face. */
	private Vec3 nearTarget(ServerPlayer owner, LivingEntity t) {
		Vec3 to = owner.position().subtract(t.position());
		Vec3 dir = new Vec3(to.x, 0, to.z);
		dir = dir.lengthSqr() < 0.04 ? new Vec3(1, 0, 0) : dir.normalize();
		double r = t.getBbWidth() * 0.5 + 1.7;
		Vec3 c = t.position();
		ServerLevel l = (ServerLevel) level();
		return drop(l, pick(l, c.add(dir.scale(r)), c.add(dir.yRot(0.9f).scale(r)), c.add(dir.yRot(-0.9f).scale(r)),
				c.add(dir.yRot(1.8f).scale(r)), c.add(dir.yRot(-1.8f).scale(r)), c.add(dir.scale(r))));
	}

	private float yawFor(ServerPlayer owner, LivingEntity tgt, Vec3 from) {
		if (mode == TARGET && tgt != null) return yawTo(from, tgt.position());
		if (mode == SPOT) return spotYaw;
		return owner.getYHeadRot();
	}

	/** Yaw (Minecraft degrees) of the way from a to b. */
	public static float yawTo(Vec3 a, Vec3 b) {
		return (float) (Mth.atan2(b.z - a.z, b.x - a.x) * (180.0 / Math.PI)) - 90f;
	}

	/** The first of the candidates it fits at (also up to 1.5 blocks higher); the last one if none is free. */
	private static Vec3 pick(ServerLevel l, Vec3... c) {
		for (Vec3 v : c) {
			for (double up : UPS) {
				Vec3 p = v.add(0, up, 0);
				if (clear(l, p)) return p;
			}
		}
		return c[c.length - 1];
	}

	/** The spirit's ghostly body is a slim box, not its whole 2.6 blocks: a low ceiling does not push it away. */
	private static boolean clear(ServerLevel l, Vec3 c) {
		return l.noCollision(new AABB(c.x - 0.3, c.y + 0.1, c.z - 0.3, c.x + 0.3, c.y + 1.8, c.z + 0.3));
	}

	/** Down to just above the floor (at most 4 blocks). */
	private static Vec3 drop(ServerLevel l, Vec3 c) {
		for (int i = 0; i < 8 && clear(l, c.add(0, -0.5, 0)); i++) c = c.add(0, -0.5, 0);
		return c;
	}

	// ---------------------------------------------------------------- GeckoLib

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
	private static final RawAnimation GAZE_ANIM = RawAnimation.begin().thenLoop("gaze");
	private static final RawAnimation FLICKER_ANIM = RawAnimation.begin().thenPlay("flicker").thenLoop("idle");
	private static final RawAnimation POINT = RawAnimation.begin().thenPlay("point").thenLoop("idle");
	private static final RawAnimation CAST = RawAnimation.begin().thenPlay("cast").thenLoop("idle");

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 3, s -> {
			FateSpirit e = s.getAnimatable();
			if (e.flicker() > 0) return s.setAndContinue(FLICKER_ANIM);
			return s.setAndContinue(switch (e.action()) {
				case ACT_POINT -> POINT;
				case ACT_CAST -> CAST;
				default -> e.gazing() ? GAZE_ANIM : IDLE;
			});
		}));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

	// ---------------------------------------------------------------- plain entity

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, Optional.empty());
		b.define(GAZE, GAZE_NONE);
		b.define(FLICKER, 0);
		b.define(ACTION, (byte) 0);
		b.define(POSSESSED, false);
	}

	/** The camera of the player who flies this spirit follows that player's own look, every frame (see ViewHook). */
	@Override
	public float getViewYRot(float pt) {
		ViewHook h = VIEW;
		return h != null && h.controls(this) ? h.yaw(this, pt) : super.getViewYRot(pt);
	}

	@Override
	public float getViewXRot(float pt) {
		ViewHook h = VIEW;
		return h != null && h.controls(this) ? h.pitch(this, pt) : super.getViewXRot(pt);
	}

	@Override public boolean isPickable() { return false; }
	@Override public boolean isPushable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean isInvulnerableTo(DamageSource source) { return true; }
	@Override public boolean canUsePortal(boolean allowPassengers) { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
