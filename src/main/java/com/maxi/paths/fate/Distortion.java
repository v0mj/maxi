package com.maxi.paths.fate;

import com.maxi.magic.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Probability distortion: a passive of every Fate walker (stronger with Glück des Gejagten, fate_p_luck).
 * Near Miss: a projectile on a collision course bends in its last few blocks and misses by one block; if it then stops
 * (block or creature) close to the walker, debris flies back at whoever shot it. Miscalculation: a melee hit simply
 * misses and the attacker stumbles. The projectile scan runs every server tick (Distortion.tick, called by ServerEvents);
 * the melee roll and a fallback for projectiles that slip through are in luck (Fate.luck delegates here).
 */
public final class Distortion {
	private Distortion() {}

	// chances (base / with fate_p_luck)
	static final float NEAR_MISS = 0.15f, NEAR_MISS_LUCK = 0.40f;
	static final float MISCALC = 0.08f, MISCALC_LUCK = 0.20f;
	/** How far (blocks) from the walker a bent projectile may stop and still send debris back, and the debris damage. */
	static final double RETURN_RADIUS = 3.5, RETURN_RANGE = 32;
	static final float RETURN_DAMAGE = 2f;
	/** The lateral distance, centre line to flight path, a bent projectile passes at. */
	static final double MISS_DISTANCE = 1.0;
	static final int STUMBLE_TICKS = 10, STUMBLE_AMP = 2;

	/** Projectile entity id -> clock tick until which its roll stands (true: it was decided to miss). */
	private static final Map<Integer, Decision> DECIDED = new HashMap<>();
	private static final List<Miss> MISSES = new ArrayList<>();
	private static long clock;

	private record Decision(long until, boolean miss) {}

	/** A projectile that was bent aside; watched until it stops. */
	private static final class Miss {
		final ServerLevel level; final Projectile pr; final UUID walker, shooter; Vec3 last, vel; int age;
		Miss(ServerLevel l, Projectile pr, UUID walker, UUID shooter, Vec3 vel) { level = l; this.pr = pr; this.walker = walker; this.shooter = shooter; last = pr.position(); this.vel = vel; }
	}

	private static boolean lucky(MagicData d) { return d.unlocked.contains("fate_p_luck"); }

	// ---------------------------------------------------------------- hurt hook (via Fate.luck)

	/** A Fate walker is about to be hurt (allow-damage): true cancels it. Handles melee misses and projectiles that got through. */
	static boolean luck(ServerPlayer p, DamageSource src) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.FATE) || src.is(SpellDamage.SPELL)) return false;
		ServerLevel l = p.serverLevel();
		Entity direct = src.getDirectEntity();
		if (direct instanceof Projectile pr) {
			if (!src.is(DamageTypeTags.IS_PROJECTILE)) return false;
			Decision dec = DECIDED.get(pr.getId());
			boolean miss;
			if (dec != null) miss = dec.miss();          // already rolled by the scan (and bent, but it still reached them)
			else {                                        // never scanned (shot point blank): roll now
				miss = l.random.nextFloat() < (lucky(d) ? NEAR_MISS_LUCK : NEAR_MISS);
				DECIDED.put(pr.getId(), new Decision(clock + 400, miss));
			}
			if (!miss) return false;
			Vec3 at = pr.position();
			flick(l, at);
			Fate.sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.45f, 1.7f);
			return true;
		}
		// melee: someone swings at the walker and misses
		if (!(direct instanceof LivingEntity att) || att != src.getEntity() || att == p) return false;
		if (!(src.is(DamageTypes.PLAYER_ATTACK) || src.is(DamageTypes.MOB_ATTACK) || src.is(DamageTypes.MOB_ATTACK_NO_AGGRO))) return false;
		if (SpellDamage.ally(att, p) || l.random.nextFloat() >= (lucky(d) ? MISCALC_LUCK : MISCALC)) return false;
		Vec3 mid = p.position().add(0, p.getBbHeight() * 0.5, 0);
		Vec3 am = att.position().add(0, att.getBbHeight() * 0.6, 0);
		Vec3 m = mid.add(am).scale(0.5);
		flick(l, m);
		l.sendParticles(ParticleTypes.POOF, att.getX(), att.getY() + 0.1, att.getZ(), 3, 0.2, 0.05, 0.2, 0.02);
		Fate.sound(l, mid, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1f, 1f);
		Fate.sound(l, mid, SoundEvents.AMETHYST_BLOCK_CHIME, 0.35f, 1.9f);
		SpellDamage.knock(att, p.position(), 0.5, 0.12);
		att.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUMBLE_TICKS, STUMBLE_AMP, false, false));
		return true;
	}

	/** The small mark of a miss: a gold flick and an enchanted hit. */
	private static void flick(ServerLevel l, Vec3 at) {
		l.sendParticles(ParticleTypes.ENCHANTED_HIT, at.x, at.y, at.z, 5, 0.15, 0.15, 0.15, 0.1);
		l.sendParticles(Fate.GOLD, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.02);
	}

	// ---------------------------------------------------------------- every tick

	public static void tick(MinecraftServer server) {
		clock++;
		if (clock % 200 == 0) DECIDED.values().removeIf(dec -> dec.until() < clock);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (!p.isAlive() || p.isSpectator()) continue;
			MagicData d = MagicState.get(p);
			if (d.has(PathType.FATE)) scan(p, d);
		}
		if (!MISSES.isEmpty()) watch();
	}

	public static void clearState() {
		DECIDED.clear();
		MISSES.clear();
		clock = 0;
	}

	/** Looks for projectiles on a collision course with the walker and rolls Near Miss once for each. */
	private static void scan(ServerPlayer p, MagicData d) {
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
		AABB box = p.getBoundingBox().inflate(0.6);
		for (Projectile pr : l.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(14), e -> e.isAlive())) {
			if (DECIDED.containsKey(pr.getId())) continue;
			Entity owner = pr.getOwner();
			if (owner == p || (owner != null && SpellDamage.ally(owner, p)) || pr.getTags().contains(Fate.TAG)) continue;
			if (pr instanceof com.maxi.paths.earth.FlyingBlockEntity fb && fb.orbiting()) continue;
			if (pr instanceof com.maxi.paths.SpellProjectile sp && sp.mode() != com.maxi.paths.SpellProjectile.FLY) continue;
			Vec3 v = pr.getDeltaMovement();
			double speed = v.length();
			if (speed < 0.05) continue;
			Vec3 pos = pr.position(), rel = c.subtract(pos);
			double dist = rel.length();
			if (rel.dot(v) <= 0 || dist > 3.5 + speed) continue;
			Vec3 dir = v.scale(1 / speed);
			if (!box.contains(pos) && box.clip(pos, pos.add(dir.scale(dist + 2))).isEmpty()) continue; // not going to hit
			boolean miss = l.random.nextFloat() < (lucky(d) ? NEAR_MISS_LUCK : NEAR_MISS);
			DECIDED.put(pr.getId(), new Decision(clock + 400, miss));
			if (miss) bend(l, p, pr, dir, speed, c, pos);
		}
	}

	/** Bends pr sideways so that it passes MISS_DISTANCE from the walker's centre line. */
	private static void bend(ServerLevel l, ServerPlayer p, Projectile pr, Vec3 dir, double speed, Vec3 c, Vec3 pos) {
		Vec3 side = dir.cross(new Vec3(0, 1, 0));
		if (side.lengthSqr() < 1e-4) side = dir.cross(new Vec3(1, 0, 0));
		side = side.normalize();
		Vec3 onLine = pos.add(dir.scale(c.subtract(pos).dot(dir)));   // the flight line at the walker's depth
		double lat = onLine.subtract(c).dot(side);                    // which side of the walker it is on now
		double target = (Math.abs(lat) < 0.01 ? (l.random.nextBoolean() ? 1 : -1) : Math.signum(lat)) * MISS_DISTANCE;
		Vec3 aim = onLine.add(side.scale(target - lat));
		Vec3 nv = aim.subtract(pos).normalize().scale(speed);
		pr.setDeltaMovement(nv);
		pr.hurtMarked = true;
		flick(l, pos);
		flick(l, aim);
		Fate.sound(l, aim, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 1.7f);
		Entity owner = pr.getOwner();
		MISSES.add(new Miss(l, pr, p.getUUID(), owner == null ? null : owner.getUUID(), nv));
	}

	/** Watches bent projectiles; one that stops near its walker sends debris back at the shooter. */
	private static void watch() {
		for (Iterator<Miss> it = MISSES.iterator(); it.hasNext(); ) {
			Miss m = it.next();
			if (++m.age > 100) { it.remove(); continue; }
			Vec3 now = m.pr.position();
			boolean stopped = m.pr.isRemoved() || now.distanceToSqr(m.last) < 0.0004;
			if (!stopped) { m.last = now; m.vel = m.pr.getDeltaMovement(); continue; }
			it.remove();
			if (m.age > 1) rebound(m, now);
		}
	}

	private static void rebound(Miss m, Vec3 at) {
		ServerLevel l = m.level;
		ServerPlayer p = l.getServer().getPlayerList().getPlayer(m.walker);
		if (p == null || !p.isAlive() || p.serverLevel() != l) return;
		if (at.distanceTo(p.position().add(0, p.getBbHeight() * 0.5, 0)) > RETURN_RADIUS) return;
		if (m.shooter == null || !(l.getEntity(m.shooter) instanceof LivingEntity s) || !s.isAlive() || s == p || s.position().distanceTo(at) > RETURN_RANGE) return;
		BlockState st = hitBlock(l, at, m.vel);
		BlockParticleOption crack = new BlockParticleOption(ParticleTypes.BLOCK, st);
		Vec3 to = s.position().add(0, s.getBbHeight() * 0.6, 0).subtract(at);
		Vec3 dir = to.normalize();
		// debris at the impact, thrown towards the shooter, with a thin gold trail behind it
		for (int i = 0; i < 12; i++) {
			Vec3 j = dir.add((l.random.nextDouble() - 0.5) * 0.25, (l.random.nextDouble() - 0.3) * 0.25, (l.random.nextDouble() - 0.5) * 0.25);
			l.sendParticles(crack, at.x, at.y, at.z, 0, j.x, j.y, j.z, 0.7);
		}
		for (int i = 0; i < 4; i++) l.sendParticles(Fate.GOLD, at.x + dir.x * i * 0.5, at.y + dir.y * i * 0.5, at.z + dir.z * i * 0.5, 1, 0.05, 0.05, 0.05, 0);
		l.sendParticles(crack, s.getX(), s.getY() + s.getBbHeight() * 0.6, s.getZ(), 14, 0.3, 0.3, 0.3, 0.1);
		var snd = st.getSoundType().getBreakSound();
		Fate.sound(l, at, snd, 0.9f, 0.9f);
		Fate.sound(l, s.position(), snd, 0.8f, 1.2f);
		SpellDamage.hurt(s, m.pr, p, PathType.FATE, RETURN_DAMAGE);
	}

	/** The block a projectile stopped in or against (stone if it hit a creature in the open). */
	private static BlockState hitBlock(ServerLevel l, Vec3 at, Vec3 vel) {
		BlockPos here = BlockPos.containing(at);
		Vec3 ahead = vel.lengthSqr() > 1e-4 ? at.add(vel.normalize().scale(0.4)) : at;
		BlockPos[] tries = { BlockPos.containing(ahead), here };
		for (BlockPos t : tries) { BlockState s = l.getBlockState(t); if (!s.isAir() && !s.liquid()) return s; }
		for (Direction dir : Direction.values()) { BlockState s = l.getBlockState(here.relative(dir)); if (!s.isAir() && !s.liquid()) return s; }
		return Blocks.STONE.defaultBlockState();
	}
}
