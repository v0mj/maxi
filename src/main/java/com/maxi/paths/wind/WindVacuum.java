package com.maxi.paths.wind;

import com.maxi.boss.BossBase;
import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.registry.ModParticles;
import com.maxi.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Vakuum (wind_vacuum, scroll secret), held: the air is sucked out of a creature's mouth and a bubble without air closes round its head.
 * <ul>
 *   <li>Aim at a creature and hold (up to 5 s). For the first 0.9 s its breath streams out of its mouth into the caster's hand
 *       (its air bubbles drain fast); then a bubble closes round it and rides along with it.</li>
 *   <li>Everything inside the bubble suffocates: held (slowed hard), its air runs out, damage rising from 1 to 4 per second. The same
 *       exceptions as Atemraub: undead, golems and what does not breathe are only held; bosses take half, players half.</li>
 *   <li>Fire goes out inside it; projectiles inside lose their speed and drop.</li>
 *   <li>Letting go, looking away behind a wall, or the target dying or getting out of reach bursts the bubble.</li>
 * </ul>
 * Visual: VacuumFx (client) draws the breath stream and the bubble from the VACUUM wind effect, which sits on the target.
 */
public final class WindVacuum {
	private WindVacuum() {}

	/** Ticks of sucking before the bubble closes (VacuumFx.BUBBLE_AT, in ticks). */
	public static final int FORM = 18;

	private static final class Vac {
		final ServerPlayer owner;
		final ServerLevel level;
		final LivingEntity target;
		final double r;
		final int start;
		final float pw;
		final WindFxEntity fx;
		final Set<Integer> gained = new HashSet<>();
		long last;
		int demoUntil = -1, demoT;
		Vac(ServerPlayer owner, ServerLevel level, LivingEntity target, double r, int start, float pw, WindFxEntity fx) {
			this.owner = owner; this.level = level; this.target = target; this.r = r; this.start = start; this.pw = pw; this.fx = fx;
		}
	}

	private static final Map<UUID, Vac> ACTIVE = new HashMap<>();

	static void clear() { ACTIVE.clear(); }

	// ---------------------------------------------------------------- who breathes

	/** Undead, golems and creatures that need no air (water breathers, blazes, breezes, vexes, allays, slimes) are only held. */
	public static boolean breathes(LivingEntity e) {
		EntityType<?> t = e.getType();
		if (t.is(EntityTypeTags.UNDEAD) || e instanceof AbstractGolem || e instanceof Slime || e.canBreatheUnderwater()) return false;
		return t != EntityType.BLAZE && t != EntityType.BREEZE && t != EntityType.VEX && t != EntityType.ALLAY && t != EntityType.ENDER_DRAGON;
	}

	/** Bosses (and anything with boss-like health) suffer the wind only by half. */
	public static boolean bossLike(LivingEntity e) {
		EntityType<?> t = e.getType();
		return e instanceof BossBase || t == EntityType.WITHER || t == EntityType.ENDER_DRAGON || t == EntityType.WARDEN || e.getMaxHealth() > 150f;
	}

	/** The bubble sits round the head (a fishbowl): half the body's width and a little room. */
	static double radius(LivingEntity e) {
		return e.getBbWidth() * 0.5 + Wind.v("wind_vacuum_margin");
	}

	static int holdTicks() { return (int) Wind.v("wind_vacuum_ticks"); }

	// ---------------------------------------------------------------- the channel

	/** Every tick while held (t from 0). False ends the channel. */
	static boolean tick(ServerPlayer p, MagicData d, float pw, int t) {
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		Vac v = ACTIVE.get(p.getUUID());
		if (t == 0 && v != null && v.demoUntil < 0) { burst(v); v = null; }
		if (v == null) {
			LivingEntity x = Targeting.lookEntity(p, Wind.v("wind_vacuum_range"));
			if (x == null || x.isSpectator()) {
				// nobody aimed at yet: the hand pulls at empty air for a moment, then lets go
				if (t % 3 == 0) Fx.moving(l, WindCombat.glow(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 0.6f, 8, 0),
						WindBreath.hand(p).add(p.getLookAngle().scale(1.2)), p.getLookAngle().scale(-0.12));
				return t < 10;
			}
			double r = radius(x);
			WindFxEntity fx = WindFxEntity.spawn(l, WindFxEntity.Kind.VACUUM, x.position(), (float) r, holdTicks() + FORM + 60, p).on(x);
			v = new Vac(p, l, x, r, t, pw, fx);
			ACTIVE.put(p.getUUID(), v);
			if (x instanceof ServerPlayer vp) { MagicServer.stopChannel(vp); vp.setSprinting(false); }
			Vec3 m = WindBreath.mouth(x);
			Wind.sound(l, WindBreath.hand(p), SoundEvents.BREEZE_INHALE, 1.0f, 0.6f);
			Wind.sound(l, m, ModSounds.WIND_CHOKE, 0.9f, 1f + l.random.nextFloat() * 0.15f);
			Fx.send(l, ParticleTypes.SMALL_GUST, m, 1, 0, 0);
		}
		v.last = now;
		int age = t - v.start;
		LivingEntity e = v.target;
		boolean gone = !e.isAlive() || e.isRemoved() || e.level() != l || e.distanceTo(p) > Wind.v("wind_vacuum_range") + 4
				|| (age % 5 == 0 && !sees(p, e));
		if (gone) { burst(v); return false; }
		Vec3 c = e.getEyePosition();
		if (age < FORM) suck(v, age);
		else {
			if (age == FORM) closes(v, c);
			step(v, c, age - FORM);
			if (age % 10 == 5) douse(l, c, v.r);
		}
		if (age % 30 == 15) Wind.sound(l, WindBreath.hand(p), SoundEvents.BREEZE_INHALE, 0.35f, 1.3f);
		if (age >= holdTicks() + FORM) { burst(v); return false; }
		return true;
	}

	/** The first moments: the breath is drawn out of the mouth (the stream is VacuumFx's), the target is held where it stands. */
	private static void suck(Vac v, int age) {
		LivingEntity e = v.target;
		hold(e, bossLike(e));
		if (breathes(e)) {
			e.setAirSupply(Math.max(0, e.getAirSupply() - 12));
			if (age % 3 == 0) Fx.send(v.level, ParticleTypes.BUBBLE_POP, WindBreath.mouth(e), 2, 0.08, 0.02);
		}
		if (age % 6 == 0) Wind.sound(v.level, WindBreath.mouth(e), ModSounds.WIND_WHOOSH, 0.3f, 1.6f + age * 0.02f);
	}

	/** The bubble closes: a deep, sucking thump. */
	private static void closes(Vac v, Vec3 c) {
		Wind.sound(v.level, c, SoundEvents.BREEZE_INHALE, 1.2f, 0.45f);
		Wind.sound(v.level, c, ModSounds.WIND_WHOOSH, 0.9f, 0.5f);
		Wind.sound(v.level, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 0.8f, 0.7f);
		Fx.send(v.level, ParticleTypes.SMALL_GUST, c, 3, v.r * 0.5, 0);
	}

	private static void hold(LivingEntity e, boolean boss) {
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, boss ? 1 : 3, false, false, false));
		if (!boss) {
			Vec3 d = e.getDeltaMovement();
			e.setDeltaMovement(d.x * 0.3, Math.min(d.y, 0.05), d.z * 0.3);
			e.hurtMarked = true;
		}
	}

	/** Inside the bubble, every tick: fire out, projectiles drop, every living thing chokes. */
	private static void step(Vac v, Vec3 c, int t) {
		ServerLevel l = v.level;
		AABB box = new AABB(c, c).inflate(v.r + 1);
		double r2 = v.r * v.r;
		float frac = (float) Math.min(1.0, t / Math.max(1.0, (double) holdTicks()));
		double dps = Wind.v("wind_breath_damage_start") + (Wind.v("wind_breath_damage_end") - Wind.v("wind_breath_damage_start")) * frac;
		for (Entity e : l.getEntities((Entity) null, box, x -> x.isAlive() && !(x instanceof WindFxEntity) && x != v.owner)) {
			// the target always (its head is in the bubble); anything else whose head or middle is in it
			Vec3 mid = e.getBoundingBox().getCenter();
			if (e != v.target && mid.distanceToSqr(c) > r2 && e.getEyePosition().distanceToSqr(c) > r2) continue;
			if (e.isOnFire()) {
				e.clearFire();
				Fx.send(l, ParticleTypes.SMOKE, mid, 6, 0.2, 0.02);
				Wind.sound(l, mid, SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.2f);
			}
			if (e instanceof Projectile pr) {
				Vec3 d = pr.getDeltaMovement();
				pr.setDeltaMovement(0, Math.min(d.y, 0) - 0.04, 0);
				pr.hasImpulse = true;
				if (t % 4 == 0) Fx.send(l, new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.PALE_JADE, 1.0f, 10, 0f), pr.position(), 1, 0.05, 0);
				continue;
			}
			if (!(e instanceof LivingEntity le) || (le != v.target && !SpellDamage.canHit(v.owner, le))) continue;
			choke(v, le, t, dps);
		}
	}

	/** One tick of suffocation: held, air out, the damage every half second. */
	private static void choke(Vac v, LivingEntity e, int t, double dps) {
		ServerLevel l = v.level;
		boolean boss = bossLike(e);
		hold(e, boss);
		if (e instanceof ServerPlayer vp) vp.setSprinting(false);
		if (!breathes(e)) return;
		e.setAirSupply(Math.max(-19, e.getAirSupply() - 14));
		Vec3 mouth = WindBreath.mouth(e);
		if (t % 8 == 0) Fx.send(l, ParticleTypes.BUBBLE_POP, mouth, 2, 0.15, 0.02);
		if (t % 10 != 9) return;
		double dmg = dps / 2.0 * v.pw;
		if (boss) dmg *= 0.5;
		if (e instanceof Player) dmg *= Wind.v("wind_pvp_breath_multiplier");
		Vec3 keep = e.getDeltaMovement();
		if (SpellDamage.hurt(e, null, v.owner, PathType.WIND, (float) dmg)) {
			if (t % 20 == 9) Wind.sound(l, mouth, ModSounds.WIND_CHOKE, 0.7f, 0.9f + l.random.nextFloat() * 0.2f);
			if (v.gained.add(e.getId())) Wind.gainMomentum(v.owner, (float) Wind.v("wind_momentum_per_skill_hit"));
		}
		e.setDeltaMovement(keep); // the blow does not knock it out of the bubble
	}

	/** Fire blocks inside the bubble go out. */
	private static void douse(ServerLevel l, Vec3 c, double r) {
		BlockPos lo = BlockPos.containing(c.x - r, c.y - r, c.z - r), hi = BlockPos.containing(c.x + r, c.y + r, c.z + r);
		double r2 = (r + 0.5) * (r + 0.5);
		boolean any = false;
		for (BlockPos b : BlockPos.betweenClosed(lo, hi)) {
			if (b.distToCenterSqr(c) > r2 || !l.getBlockState(b).is(BlockTags.FIRE)) continue;
			l.removeBlock(b, false);
			Fx.send(l, ParticleTypes.SMOKE, Vec3.atCenterOf(b), 4, 0.2, 0.01);
			any = true;
		}
		if (any) Wind.sound(l, c, SoundEvents.FIRE_EXTINGUISH, 0.8f, 1.0f);
	}

	/** It ends: the bubble bursts, the air rushes back in (a soft boom, a ring of puffs, the target gasps). */
	private static void burst(Vac v) {
		ACTIVE.remove(v.owner.getUUID());
		if (!v.fx.isRemoved()) v.fx.fadeOut();
		ServerLevel l = v.level;
		Vec3 c = v.fx.position();
		Wind.sound(l, c, ModSounds.WIND_BOOM, 0.6f, 1.5f);
		Wind.sound(l, c, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 1.0f, 0.6f);
		Fx.send(l, ParticleTypes.GUST, c, 1, 0, 0);
		for (int i = 0; i < 12; i++) {
			double a = i * Math.PI / 6;
			Vec3 dir = new Vec3(Math.cos(a), (i % 3 - 1) * 0.4, Math.sin(a)).normalize();
			Fx.moving(l, new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.2f, 12, 0f), c.add(dir.scale(v.r)), dir.scale(0.12));
		}
		if (v.target.isAlive() && breathes(v.target)) Wind.sound(l, WindBreath.mouth(v.target), ModSounds.WIND_GUST, 0.4f, 1.6f);
	}

	private static boolean sees(ServerPlayer p, LivingEntity e) {
		Vec3 a = p.getEyePosition(), b = e.getEyePosition();
		return p.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	// ---------------------------------------------------------------- every server tick

	/** A channel that was let go (or broke) bursts its bubble; demo casts hold themselves. */
	static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		for (Vac v : new ArrayList<>(ACTIVE.values())) {
			long now = v.level.getGameTime();
			if (v.owner.isRemoved() || v.owner.level() != v.level) { burst(v); continue; }
			if (v.demoUntil >= 0) {
				if (++v.demoT >= v.demoUntil || !tick(v.owner, MagicState.get(v.owner), v.pw, v.demoT)) { if (ACTIVE.get(v.owner.getUUID()) == v) burst(v); }
				continue;
			}
			if (v.last < now - 1 || !MagicServer.channelling(v.owner)) burst(v);
		}
	}

	/** The demo (WindSecretsDemo): as if the key were held for `ticks`, on what the player looks at. */
	static void demo(ServerPlayer p, int ticks) {
		MagicData d = MagicState.get(p);
		if (!tick(p, d, d.power(PathType.WIND), 0)) return;
		Vac v = ACTIVE.get(p.getUUID());
		if (v != null) { v.demoUntil = ticks; v.demoT = 0; }
	}
}
