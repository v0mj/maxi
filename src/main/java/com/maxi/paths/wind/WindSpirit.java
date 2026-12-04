package com.maxi.paths.wind;

import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Windgeist (wind_spirit, scroll secret; plan 2026-12-03-wind-path): a being of jade wind (geo/wind_spirit.geo.json: a body with
 * head, mask and two arms over a tapering swirl of tail, no legs) that floats at the walker's shoulder for 30 s and every 1.5 s
 * throws a wind sickle at their target (the creature they last struck) or else the nearest hostile it can see.
 * <p>
 * Not living, not saved, no physics: the server flies it and throws for it; the sickle is a SICKLE wind effect flying to the target,
 * the damage lands when it arrives (only if the target is still where the sickle is). Clips: {@code form} as it gathers,
 * {@code idle} (loop), {@code throw} (triggered), {@code fade} as it disperses. One per walker (a new cast lets the old one go);
 * gone on logout, death, path reset and server stop.
 */
public class WindSpirit extends Entity implements GeoEntity {
	/** Ticks it gathers at the start and disperses at the end (the clips form / fade are 0.6 s). */
	public static final int FORM_TICKS = 12, FADE_TICKS = 12;
	/** The sickle flies this fast (blocks a tick) and is released this many ticks into the throw clip. */
	private static final double SICKLE_SPEED = 1.2;
	private static final int RELEASE = 5;

	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(WindSpirit.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(WindSpirit.class, EntityDataSerializers.INT);

	private static final RawAnimation START = RawAnimation.begin().thenPlay("form").thenLoop("idle");
	private static final RawAnimation FADE = RawAnimation.begin().thenPlayAndHold("fade");
	private static final RawAnimation THROW = RawAnimation.begin().thenPlay("throw");

	/** The spirit of each walker (server), and the creature each walker's combo last struck (WindForm.onComboHit) with when. */
	private static final Map<UUID, WindSpirit> BY_OWNER = new HashMap<>();
	private static final Map<UUID, LivingEntity> LAST_STRUCK = new HashMap<>();
	private static final Map<UUID, Long> LAST_STRUCK_AT = new HashMap<>();

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	/** Server: next throw, the throw being wound up (release tick, target) and the sickles in flight. */
	private int nextThrow = FORM_TICKS + 8, releaseAt = -1;
	private LivingEntity winding;
	private final List<Flight> flights = new ArrayList<>();
	private float pw = 1f;

	private record Flight(WindFxEntity fx, LivingEntity target, int hitAt) {}

	public WindSpirit(EntityType<? extends WindSpirit> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	// ---------------------------------------------------------------- the cast

	static boolean cast(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		WindSpirit old = BY_OWNER.remove(p.getUUID());
		if (old != null && !old.isRemoved()) old.fadeOut();
		WindSpirit s = new WindSpirit(ModEntities.WIND_SPIRIT, l);
		Vec3 at = s.place(p, 0);
		s.setPos(at);
		s.setYRot(p.getYRot());
		s.yRotO = p.getYRot();
		s.entityData.set(OWNER, p.getId());
		s.entityData.set(LIFE, (int) Wind.v("wind_spirit_ticks"));
		s.pw = pw;
		l.addFreshEntity(s);
		BY_OWNER.put(p.getUUID(), s);
		// it gathers out of a gust beside you
		Wind.sound(l, at, ModSounds.WIND_GUST, 0.9f, 1.1f);
		Wind.sound(l, at, SoundEvents.BREEZE_CHARGE, 0.7f, 1.5f);
		Wind.sound(l, at, SoundEvents.BREEZE_IDLE_AIR, 0.6f, 1.3f);
		Fx.send(l, ParticleTypes.GUST, at.add(0, 1, 0), 1, 0, 0);
		for (int i = 0; i < 12; i++) {
			double a = i * Math.PI / 6;
			Vec3 from = at.add(Math.cos(a) * 1.4, 0.4 + i * 0.12, Math.sin(a) * 1.4);
			Fx.moving(l, new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.3f, 14, 0f), from, at.add(0, 1.2, 0).subtract(from).scale(0.07));
		}
		return true;
	}

	/** Removes this walker's spirit at once (logout; dev demos). */
	public static void removeAll(ServerPlayer p) {
		WindSpirit s = BY_OWNER.remove(p.getUUID());
		if (s != null) s.discard();
		LAST_STRUCK.remove(p.getUUID());
		LAST_STRUCK_AT.remove(p.getUUID());
	}

	static void clear() {
		for (WindSpirit s : BY_OWNER.values()) s.discard();
		BY_OWNER.clear();
		LAST_STRUCK.clear();
		LAST_STRUCK_AT.clear();
	}

	/** The walker's combo struck this creature (WindForm.onComboHit): the spirit takes it as their target. */
	static void noteTarget(ServerPlayer p, LivingEntity target) {
		if (!BY_OWNER.containsKey(p.getUUID())) return;
		LAST_STRUCK.put(p.getUUID(), target);
		LAST_STRUCK_AT.put(p.getUUID(), p.serverLevel().getGameTime());
	}

	// ---------------------------------------------------------------- state

	public int ownerId() { return entityData.get(OWNER); }
	public int life() { return entityData.get(LIFE); }

	/** Ends it soon: the fade clip plays and the wind disperses. */
	public void fadeOut() { entityData.set(LIFE, Math.min(life(), tickCount + FADE_TICKS)); }

	/** 0..1: gathers over the first ticks, disperses over the last ones (the renderer's vertex alpha). */
	public float lifeAlpha(float pt) {
		float t = tickCount + pt;
		return Math.min(Mth.clamp(t / FORM_TICKS, 0, 1), Mth.clamp((life() - t) / FADE_TICKS, 0, 1));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(OWNER, -1);
		b.define(LIFE, 600);
	}

	/** Where it floats: behind the walker's right shoulder, bobbing slowly (its feet are the tail tip). */
	private Vec3 place(Entity o, float t) {
		double yaw = Math.toRadians(o.getYRot());
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		return o.position().add(right.scale(1.3)).add(fwd.scale(-0.9)).add(0, 0.9 + Math.sin(t * 0.08) * 0.15, 0);
	}

	// ---------------------------------------------------------------- every tick

	@Override
	public void tick() {
		super.tick();
		Entity o = ownerId() < 0 ? null : level().getEntity(ownerId());
		if (level().isClientSide) { shed(); return; }
		ServerLevel l = (ServerLevel) level();
		boolean ownerOk = o instanceof ServerPlayer sp && sp.isAlive() && !sp.isRemoved() && MagicState.get(sp).has(PathType.WIND);
		if (tickCount > life() || (o == null && tickCount > 1)) { done(); return; }
		if (!ownerOk && life() - tickCount > FADE_TICKS) fadeOut();
		if (o != null) follow(o);
		if (ownerOk) fight(l, (ServerPlayer) o);
		land(l);
		if (tickCount % 60 == 30) Wind.sound(l, position().add(0, 1.2, 0), SoundEvents.BREEZE_IDLE_AIR, 0.25f, 1.4f);
		if (tickCount == life() - FADE_TICKS) {
			Wind.sound(l, position().add(0, 1.2, 0), ModSounds.WIND_GUST, 0.7f, 0.7f);
			Fx.send(l, ParticleTypes.CLOUD, position().add(0, 1.2, 0), 8, 0.4, 0.03);
		}
	}

	private void done() {
		for (Flight f : flights) if (!f.fx.isRemoved()) f.fx.fadeOut();
		flights.clear();
		if (level() instanceof ServerLevel && ownerId() >= 0) BY_OWNER.values().remove(this);
		discard();
	}

	/** Glides to its place beside the walker; turns to its target while it throws, else the way the walker looks. */
	private void follow(Entity o) {
		Vec3 want = place(o, tickCount);
		Vec3 now = position();
		if (want.distanceToSqr(now) > 24 * 24) setPos(want);
		else setPos(now.add(want.subtract(now).scale(0.22)));
		float yaw = o.getYRot();
		if (winding != null && winding.isAlive()) {
			Vec3 to = winding.position().subtract(position());
			yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		}
		yRotO = getYRot();
		setYRot(Mth.rotLerp(0.3f, getYRot(), yaw));
	}

	/** The throws: wind one up at the target, release the sickle a few ticks into the clip. */
	private void fight(ServerLevel l, ServerPlayer owner) {
		if (life() - tickCount <= FADE_TICKS) return;
		if (releaseAt >= 0 && tickCount >= releaseAt) {
			releaseAt = -1;
			LivingEntity t = winding;
			winding = null;
			if (t != null && t.isAlive() && t.level() == l) release(l, owner, t);
		}
		if (tickCount < nextThrow || releaseAt >= 0) return;
		LivingEntity t = target(l, owner);
		if (t == null) { nextThrow = tickCount + 5; return; }
		winding = t;
		releaseAt = tickCount + RELEASE;
		nextThrow = tickCount + (int) Wind.v("wind_spirit_throw_ticks");
		triggerAnim("act", "throw");
		Wind.sound(l, position().add(0, 1.4, 0), SoundEvents.BREEZE_INHALE, 0.4f, 1.8f);
	}

	private void release(ServerLevel l, ServerPlayer owner, LivingEntity t) {
		Vec3 from = handPos();
		Vec3 aim = t.getBoundingBox().getCenter();
		double dist = aim.distanceTo(from);
		int ticks = Math.max(2, (int) Math.ceil(dist / SICKLE_SPEED));
		// lead the target a little: where it will be when the sickle arrives
		aim = aim.add(t.getDeltaMovement().multiply(ticks, 0, ticks));
		Vec3 v = aim.subtract(from).normalize().scale(SICKLE_SPEED);
		float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
		WindFxEntity fx = WindFxEntity.spawn(l, WindFxEntity.Kind.SICKLE, from, 0.45f, ticks + 6, owner).facing(yaw, 0).motion(v);
		flights.add(new Flight(fx, t, tickCount + ticks));
		Wind.sound(l, from, ModSounds.WIND_WHOOSH, 0.7f, 1.4f);
		Wind.sound(l, from, SoundEvents.PLAYER_ATTACK_SWEEP, 0.5f, 1.6f);
	}

	/** The sickles that arrive: damage if the target is still where the sickle is. */
	private void land(ServerLevel l) {
		for (Iterator<Flight> it = flights.iterator(); it.hasNext(); ) {
			Flight f = it.next();
			if (tickCount < f.hitAt) continue;
			it.remove();
			if (!f.fx.isRemoved()) f.fx.fadeOut();
			LivingEntity t = f.target;
			if (!t.isAlive() || t.level() != l) continue;
			Vec3 at = f.fx.position();
			if (!t.getBoundingBox().inflate(1.2).contains(at)) continue; // it moved out of the way
			Entity o = level().getEntity(ownerId());
			if (!(o instanceof ServerPlayer owner) || !SpellDamage.hurt(t, this, owner, PathType.WIND, (float) (Wind.v("wind_spirit_damage") * pw))) continue;
			Vec3 push = f.fx.getDeltaMovement().normalize();
			double k = 0.4 * (t instanceof Player ? Wind.v("wind_pvp_knockback_multiplier") : 1.0);
			t.push(push.x * k, 0.12, push.z * k);
			t.hurtMarked = true;
			Fx.send(l, new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.3f, 12, 0f), t.getBoundingBox().getCenter(), 3, 0.2, 0.04);
			Fx.send(l, ParticleTypes.SWEEP_ATTACK, t.getBoundingBox().getCenter(), 1, 0, 0);
			Wind.sound(l, at, ModSounds.WIND_GUST, 0.6f, 1.5f);
		}
	}

	/** Its right hand, roughly (the model's arm_r at the shoulder, reaching out). */
	private Vec3 handPos() {
		double yaw = Math.toRadians(getYRot());
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		return position().add(fwd.scale(0.5)).add(right.scale(0.3)).add(0, 1.6, 0);
	}

	/** The walker's target (the creature they last struck, a few seconds ago), else what hunts them, else the nearest hostile in sight. */
	private LivingEntity target(ServerLevel l, ServerPlayer owner) {
		double range = Wind.v("wind_spirit_range");
		LivingEntity struck = LAST_STRUCK.get(owner.getUUID());
		Long at = LAST_STRUCK_AT.get(owner.getUUID());
		if (struck != null && at != null && l.getGameTime() - at < 200 && valid(l, owner, struck, range)) return struck;
		LivingEntity last = owner.getLastHurtMob();
		if (last != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 200 && valid(l, owner, last, range)) return last;
		LivingEntity best = null;
		double bd = Double.MAX_VALUE;
		boolean bestHunts = false;
		for (Mob m : l.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(range), x -> x instanceof Enemy || x.getTarget() == owner)) {
			if (!valid(l, owner, m, range)) continue;
			boolean hunts = m.getTarget() == owner;
			double dd = m.distanceToSqr(this);
			if ((hunts && !bestHunts) || (hunts == bestHunts && dd < bd)) { best = m; bd = dd; bestHunts = hunts; }
		}
		return best;
	}

	private boolean valid(ServerLevel l, ServerPlayer owner, LivingEntity e, double range) {
		if (!e.isAlive() || e.level() != l || e.distanceToSqr(this) > range * range || !SpellDamage.canHit(owner, e) || SpellDamage.ally(owner, e)) return false;
		Vec3 from = handPos(), to = e.getBoundingBox().getCenter();
		return l.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
	}

	/** Client: threads of air trail off its tail, a leaf now and then. */
	private void shed() {
		if (lifeAlpha(0) < 0.2f) return;
		var r = random;
		if (tickCount % 2 == 0) level().addParticle(new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 1.0f, 14, -0.005f),
				getX() + (r.nextDouble() - 0.5) * 0.4, getY() + 0.2 + r.nextDouble() * 0.6, getZ() + (r.nextDouble() - 0.5) * 0.4,
				(r.nextDouble() - 0.5) * 0.05, -0.03, (r.nextDouble() - 0.5) * 0.05);
		if (tickCount % 14 == 0) level().addParticle(new GlowOptions(ModParticles.WIND_LEAF, WindFxEntity.PAINTED, 0.9f, 30, -0.01f),
				getX(), getY() + 1.0, getZ(), (r.nextDouble() - 0.5) * 0.15, 0.04, (r.nextDouble() - 0.5) * 0.15);
	}

	// ---------------------------------------------------------------- GeckoLib

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "main", 3, s -> s.setAndContinue(life() - tickCount <= FADE_TICKS ? FADE : START)));
		// the throw over the idle (only while it plays)
		controllers.add(new AnimationController<>(this, "act", 2, s -> PlayState.STOP).triggerableAnim("throw", THROW));
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public boolean isPickable() { return false; }
	@Override public boolean isAttackable() { return false; }
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 96 * 96; }
	@Override protected void readAdditionalSaveData(CompoundTag tag) {}
	@Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
