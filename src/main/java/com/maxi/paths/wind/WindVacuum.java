package com.maxi.paths.wind;

import com.maxi.boss.BossBase;
import com.maxi.fx.Fx;
import com.maxi.fx.GlowOptions;
import com.maxi.magic.MagicData;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vakuum (wind_vacuum, scroll secret; plan 2026-12-03-wind-path): a sphere without air (radius 4) at the aimed spot for 5 s.
 * <ul>
 *   <li>Everything inside suffocates like under Atemraub: its air runs out, it is held (slowed, drawn to the middle), the damage
 *       rises from 1 to 4 per second. The same exceptions: undead, golems and what does not breathe are only held; bosses take
 *       half, players half.</li>
 *   <li>Fire goes out: burning creatures are put out, fire blocks inside are removed (fire is not a block a player builds).</li>
 *   <li>Projectiles inside lose their speed and drop.</li>
 * </ul>
 * Visual: the VACUUM wind effect (form, inward pull, collapse) and air dragged out of the mouths of those inside.
 */
public final class WindVacuum {
	private WindVacuum() {}

	private static final class Vac {
		final ServerPlayer owner;
		final ServerLevel level;
		final Vec3 c;
		final double r;
		final long start, end;
		final float pw;
		final WindFxEntity fx;
		final Set<Integer> gained = new HashSet<>();
		Vac(ServerPlayer owner, ServerLevel level, Vec3 c, double r, long start, long end, float pw, WindFxEntity fx) {
			this.owner = owner; this.level = level; this.c = c; this.r = r; this.start = start; this.end = end; this.pw = pw; this.fx = fx;
		}
	}

	private static final List<Vac> ACTIVE = new ArrayList<>();
	/** The vacuum model is about 4.5 blocks across at scale 1. */
	private static final double MODEL_WIDTH = 4.5;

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

	// ---------------------------------------------------------------- the cast

	static boolean cast(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		double range = Wind.v("wind_vacuum_range"), r = Wind.v("wind_vacuum_radius");
		Vec3 look = p.getLookAngle();
		Vec3 c = Targeting.lookPoint(p, range).subtract(look.scale(0.8));
		// not buried: the middle stands a little above the ground it was aimed at
		BlockPos g = Targeting.ground(l, c.x, c.y, c.z);
		if (g != null && c.y < g.getY() + 2.0) c = new Vec3(c.x, g.getY() + 2.0, c.z);
		int ticks = (int) Wind.v("wind_vacuum_ticks");
		long now = l.getGameTime();
		WindFxEntity fx = WindFxEntity.spawn(l, WindFxEntity.Kind.VACUUM, c, (float) (2 * r / MODEL_WIDTH), ticks, p);
		ACTIVE.add(new Vac(p, l, c, r, now, now + ticks, pw, fx));
		// the air is pulled out with a long inward breath; the hand pushes it away
		Wind.sound(l, c, SoundEvents.BREEZE_INHALE, 1.2f, 0.5f);
		Wind.sound(l, c, ModSounds.WIND_WHOOSH, 0.8f, 0.6f);
		Wind.sound(l, Wind.hand(p), ModSounds.WIND_GUST, 0.6f, 1.2f);
		Fx.send(l, ParticleTypes.SMALL_GUST, Wind.hand(p).add(look.scale(0.5)), 2, 0.1, 0);
		douse(l, c, r);
		return true;
	}

	// ---------------------------------------------------------------- every tick

	static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		for (Vac v : new ArrayList<>(ACTIVE)) {
			long now = v.level.getGameTime();
			boolean gone = v.owner.isRemoved() || v.owner.level() != v.level; // logout, another world: no vacuum without its caster
			if (now >= v.end || gone) {
				ACTIVE.remove(v);
				if (gone && !v.fx.isRemoved()) v.fx.fadeOut();
				collapse(v);
				continue;
			}
			long t = now - v.start;
			step(v, t);
			if (t % 10 == 5) douse(v.level, v.c, v.r);
		}
	}

	private static void step(Vac v, long t) {
		ServerLevel l = v.level;
		AABB box = new AABB(v.c, v.c).inflate(v.r + 1);
		double r2 = v.r * v.r;
		float frac = (float) Math.min(1.0, t / Math.max(1.0, (double) (v.end - v.start)));
		double dps = Wind.v("wind_breath_damage_start") + (Wind.v("wind_breath_damage_end") - Wind.v("wind_breath_damage_start")) * frac;
		for (Entity e : l.getEntities((Entity) null, box, x -> x.isAlive() && !(x instanceof WindFxEntity))) {
			Vec3 mid = e.getBoundingBox().getCenter();
			if (mid.distanceToSqr(v.c) > r2) continue;
			// fire goes out, for friend and foe
			if (e.isOnFire()) {
				e.clearFire();
				Fx.send(l, ParticleTypes.SMOKE, mid, 6, 0.2, 0.02);
				Wind.sound(l, mid, SoundEvents.FIRE_EXTINGUISH, 0.6f, 1.2f);
			}
			// projectiles lose their speed and drop
			if (e instanceof Projectile pr) {
				Vec3 d = pr.getDeltaMovement();
				pr.setDeltaMovement(0, Math.min(d.y, 0) - 0.04, 0);
				pr.hasImpulse = true;
				if (t % 4 == 0) Fx.send(l, new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.PALE_JADE, 1.0f, 10, 0f), pr.position(), 1, 0.05, 0);
				continue;
			}
			if (!(e instanceof LivingEntity le) || !SpellDamage.canHit(v.owner, le)) continue;
			choke(v, le, t, dps);
		}
	}

	/** One tick of suffocation: air out, held, the damage every half second. */
	private static void choke(Vac v, LivingEntity e, long t, double dps) {
		ServerLevel l = v.level;
		boolean breathes = breathes(e), boss = bossLike(e);
		// held: slowed hard and drawn to the middle (a boss only slowed)
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, boss ? 1 : 3, false, false, false));
		if (!boss && !(e instanceof Player)) {
			Vec3 to = v.c.subtract(e.position()).scale(0.03);
			Vec3 d = e.getDeltaMovement();
			e.setDeltaMovement(d.x * 0.6 + to.x, d.y * 0.6 + Math.max(to.y, -0.02), d.z * 0.6 + to.z);
			e.hurtMarked = true;
		}
		if (!breathes) return;
		// the air bubbles run out (vanilla gives back 4 a tick out of water)
		e.setAirSupply(Math.max(-19, e.getAirSupply() - 14));
		Vec3 mouth = e.getEyePosition();
		if (t % 3 == 0) {
			Vec3 out = v.c.subtract(mouth);
			Vec3 dir = out.lengthSqr() < 1e-4 ? new Vec3(0, 0.1, 0) : out.normalize().scale(0.2);
			Fx.moving(l, new GlowOptions(ModParticles.WIND_WISP, WindFxEntity.AIR_WHITE, 0.9f, 14, 0f), mouth, dir);
		}
		if (t % 8 == 0) Fx.send(l, ParticleTypes.BUBBLE_POP, mouth, 2, 0.15, 0.02);
		if (t % 10 != 9) return;
		double dmg = dps / 2.0 * v.pw;
		if (boss) dmg *= 0.5;
		if (e instanceof Player) dmg *= Wind.v("wind_pvp_breath_multiplier");
		if (SpellDamage.hurt(e, null, v.owner, PathType.WIND, (float) dmg)) {
			if (t % 20 == 9) Wind.sound(l, mouth, ModSounds.WIND_CHOKE, 0.7f, 0.9f + l.random.nextFloat() * 0.2f);
			if (v.gained.add(e.getId())) Wind.gainMomentum(v.owner, (float) Wind.v("wind_momentum_per_skill_hit"));
		}
	}

	/** Fire blocks inside the sphere go out. */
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

	/** The air rushes back in: a soft boom and a ring of puffs. */
	private static void collapse(Vac v) {
		ServerLevel l = v.level;
		Wind.sound(l, v.c, ModSounds.WIND_BOOM, 0.7f, 1.4f);
		Wind.sound(l, v.c, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.8f, 0.8f);
		Fx.send(l, ParticleTypes.GUST, v.c, 1, 0, 0);
		for (int i = 0; i < 12; i++) {
			double a = i * Math.PI / 6;
			Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
			Fx.moving(l, new GlowOptions(ModParticles.WIND_PUFF, WindFxEntity.AIR_WHITE, 1.4f, 14, 0f), v.c.add(dir.scale(v.r)), dir.scale(-0.3));
		}
	}
}
