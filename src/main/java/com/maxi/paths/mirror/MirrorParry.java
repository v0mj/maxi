package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Spiegeln, the parry (plan 2026-12-03-mirror-path, "Reflection"): mirror_parry opens a short window (7 ticks, 10 with Perfekte
 * Parade) with a chrome disc held up in front of the caster. Inside it:
 * <ul>
 *   <li>projectiles in the cone (70 degrees to either side of the line of sight) are caught by a scan every server tick, snap onto the
 *       disc and fly back at their shooter (a little homing), owned by the caster, with 1.5 x damage (PvP: halved). Arrows that were
 *       too close to be scanned are caught at the hurt hook instead (allow) and re-pointed a tick later, because vanilla bounces a
 *       shot that did not hurt;</li>
 *   <li>melee blows in the cone are cancelled in the hurt hook, before any damage, and the attacker takes the blow back with a heavy
 *       knockback and a chrome splash;</li>
 *   <li>beams, sonic booms, fangs, explosions and Maxi spell hits are cancelled and stored, not returned.</li>
 * </ul>
 * Every success gives mercury and stores an Abbild (MirrorCopies). The first ticks of the window are the perfect parry: everything
 * is doubled and the client gets a short slow-motion, an FOV pull and a pale flash (MirrorParryClient, Net.MirrorS2C op 1).
 * Chrome is the look only: reflected shots carry TAG, which the explosion and fire mixins read, so nothing here breaks a block.
 */
public final class MirrorParry {
	private MirrorParry() {}

	/** Entity tag of every shot the Mirror walker owns (reflected or copied): no block damage, no fire. */
	public static final String TAG = "maxi_mirror";

	private static final class Window {
		final long start, end, perfectEnd;
		final MirrorDiscEntity disc;
		boolean success;
		Window(long start, long end, long perfectEnd, MirrorDiscEntity disc) { this.start = start; this.end = end; this.perfectEnd = perfectEnd; this.disc = disc; }
	}

	/** Damage scale of a shot, read by LivingEntityMixin: mult for creatures, mult x pvp for players. */
	private record Boost(float mult, float pvp, long until) {}

	private static final class Homing {
		final Projectile pr; final UUID target; int left;
		Homing(Projectile pr, UUID target, int left) { this.pr = pr; this.target = target; this.left = left; }
	}

	private static final Map<UUID, Window> WINDOWS = new HashMap<>();
	private static final Map<Integer, Boost> BOOST = new HashMap<>();
	private static final List<Homing> HOMING = new ArrayList<>();
	private static final Set<UUID> FORCE = new HashSet<>();
	private static long clock;

	// ---------------------------------------------------------------- the spell

	/** mirror_parry: opens the window. Always succeeds (a parry with nothing coming melts back, no refund). */
	public static boolean open(ServerPlayer p, MagicData d) {
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		boolean up = d.unlocked.contains("mirror_p_window");
		int win = Math.max(2, Mirror.ti(up ? "mirror_parry_window_ticks_upgraded" : "mirror_parry_window_ticks"));
		int perf = Math.min(win, Math.max(1, Mirror.ti(up ? "mirror_parry_perfect_ticks_upgraded" : "mirror_parry_perfect_ticks")));
		Window old = WINDOWS.remove(p.getUUID());
		if (old != null) old.disc.discard();
		MirrorDiscEntity disc = MirrorDiscEntity.spawn(p, win);
		WINDOWS.put(p.getUUID(), new Window(now, now + win, now + perf, disc));
		Vec3 c = MirrorDiscEntity.center(p.getEyePosition(), p.getLookAngle());
		MirrorFx.form(l, c, 1f);
		Mirror.chromeBurst(l, c, 8, 0.25); // TODO mercury_drop
		Fx.ring(l, c, 0.55, Mirror.SILVER, 14, 0.1f, 0.05);
		return true;
	}

	public static boolean active(ServerPlayer p) {
		Window w = WINDOWS.get(p.getUUID());
		return w != null && p.serverLevel().getGameTime() < w.end;
	}

	/** The demos: the next success of this walker is a perfect parry whatever the timing. */
	public static void forcePerfect(ServerPlayer p) { FORCE.add(p.getUUID()); }

	public static void forget(ServerPlayer p) {
		Window w = WINDOWS.remove(p.getUUID());
		if (w != null) w.disc.discard();
		FORCE.remove(p.getUUID());
	}

	public static void clearState() {
		for (Window w : WINDOWS.values()) w.disc.discard();
		WINDOWS.clear();
		BOOST.clear();
		HOMING.clear();
		FORCE.clear();
		clock = 0;
	}

	// ---------------------------------------------------------------- damage scale

	/** Marks a shot's damage: creatures take mult x, players mult x pvp (the plan's PvP halving). */
	public static void boost(Entity e, float mult, float pvp) {
		BOOST.put(e.getId(), new Boost(mult, pvp, clock + 1800));
	}

	/** LivingEntityMixin: the factor a reflected or copied shot's damage is scaled with (1 for everything else). */
	public static float damageFactor(LivingEntity self, DamageSource src) {
		if (BOOST.isEmpty()) return 1f;
		Entity direct = src.getDirectEntity();
		Boost b = direct == null ? null : BOOST.get(direct.getId());
		if (b == null) return 1f;
		return b.mult() * (self instanceof Player ? b.pvp() : 1f);
	}

	// ---------------------------------------------------------------- every tick

	public static void tick(MinecraftServer server) {
		clock++;
		if (clock % 200 == 0) BOOST.values().removeIf(b -> b.until() < clock);
		if (!HOMING.isEmpty()) home();
		if (WINDOWS.isEmpty()) return;
		for (Iterator<Map.Entry<UUID, Window>> it = WINDOWS.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
			Window w = en.getValue();
			if (p == null || !p.isAlive()) { w.disc.discard(); it.remove(); continue; }
			long now = p.serverLevel().getGameTime();
			if (now >= w.end) {
				if (!w.success) { // nothing came: the disc melts back, quiet
					Vec3 c = MirrorDiscEntity.center(p.getEyePosition(), p.getLookAngle());
					MirrorFx.harden(p.serverLevel(), c, 1f);
					Mirror.chromeBurst(p.serverLevel(), c, 5, 0.3); // TODO mercury_drop
				}
				it.remove();
				continue;
			}
			scan(p, w, now);
		}
	}

	static boolean reflectable(Projectile pr) { // package-private: the wall uses it too
		if (!pr.isAlive() || pr instanceof FishingHook || pr instanceof ThrownEnderpearl || pr instanceof ThrownExperienceBottle || pr instanceof ThrownEgg || pr instanceof FireworkRocketEntity) return false;
		if (pr instanceof AbstractArrow ar && (ar.onGround() || ar.isNoPhysics())) return false;
		if (pr instanceof com.maxi.paths.earth.FlyingBlockEntity) return false;
		return pr instanceof AbstractArrow || pr instanceof AbstractHurtingProjectile || pr instanceof ShulkerBullet || pr instanceof Snowball
				|| pr instanceof ThrownPotion || pr instanceof LlamaSpit || (pr instanceof com.maxi.paths.SpellProjectile sp && sp.mode() == com.maxi.paths.SpellProjectile.FLY);
	}

	private static boolean foe(ServerPlayer p, Projectile pr) {
		Entity o = pr.getOwner();
		return o != p && (o == null || !SpellDamage.ally(o, p));
	}

	/** Looks for shots flying at the disc and turns them round. */
	private static void scan(ServerPlayer p, Window w, long now) {
		ServerLevel l = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		double range = Mirror.v("mirror_parry_range");
		double cos = Math.cos(Math.toRadians(Mirror.v("mirror_parry_cone_degrees")));
		for (Projectile pr : l.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(range + 6), MirrorParry::reflectable)) {
			if (!foe(p, pr)) continue;
			Vec3 vel = pr.getDeltaMovement();
			double speed = vel.length();
			Vec3 rel = pr.position().subtract(eye);
			double dist = rel.length();
			if (dist > range + speed || vel.dot(rel) >= 0) continue; // too far, or flying away
			if (dist > 0.4 && rel.normalize().dot(look) < cos) continue; // outside the cone
			reflect(p, w, pr, now);
		}
	}

	// ---------------------------------------------------------------- reflecting

	/** A success: the disc rings, mercury comes in, the attack is kept as a copy, the client gets its flash. */
	private static boolean perfect(ServerPlayer p, Window w, long now) {
		return FORCE.remove(p.getUUID()) || now < w.perfectEnd;
	}

	private static void success(ServerPlayer p, Window w, boolean perfect, int what, Vec3 at, String kind, net.minecraft.world.item.ItemStack stack) {
		ServerLevel l = p.serverLevel();
		w.success = true;
		w.disc.struck(perfect);
		Mirror.gain(p, Mirror.v("mirror_mercury_per_reflection"));
		MirrorFx.reflect(l, at, 1f);
		MirrorFx.splash(l, at, p.getLookAngle().scale(-1), perfect ? 22 : 12);
		Fx.flash(l, at, Mirror.BRIGHT, perfect ? 3.5f : 2f);
		Fx.ring(l, at, perfect ? 1.3 : 0.8, perfect ? Mirror.BRIGHT : Mirror.SILVER, perfect ? 28 : 16, 0.16f, 0.1);
		if (perfect) {
			MirrorFx.perfect(l, at);
			l.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			Net.shake(l, at, 12, 0.35f, 6);
		}
		MirrorCopies.store(p, kind, stack, true);
		if (ServerPlayNetworking.canSend(p, Net.MirrorS2C.TYPE)) {
			ServerPlayNetworking.send(p, new Net.MirrorS2C(1, (perfect ? 1 : 0) | (what << 1), new String[] {""}, new int[] {perfect ? Mirror.ti("mirror_parry_slowmo_ticks") : 0}));
		}
	}

	/** A projectile is turned round: onto the disc, then back at whoever sent it. */
	private static void reflect(ServerPlayer p, Window w, Projectile pr, long now) {
		ServerLevel l = p.serverLevel();
		boolean perf = perfect(p, w, now);
		Entity shooter = pr.getOwner();
		String kind = MirrorCopies.kindOfProjectile(pr);
		net.minecraft.world.item.ItemStack stack = pr instanceof ThrownPotion tp ? tp.getItem().copy() : net.minecraft.world.item.ItemStack.EMPTY;
		Vec3 vel = pr.getDeltaMovement();
		double speed = Math.max(vel.length() * 1.1, 0.9);
		Vec3 disc = MirrorDiscEntity.center(p.getEyePosition(), p.getLookAngle());
		Vec3 aim = shooter != null && shooter.isAlive() && shooter.level() == l ? shooter.position().add(0, shooter.getBbHeight() * 0.6, 0) : null;
		Vec3 dir = aim != null ? aim.subtract(disc).normalize() : (vel.lengthSqr() > 1e-4 ? vel.normalize().scale(-1) : p.getLookAngle());
		float mult = Mirror.v("mirror_parry_projectile_multiplier") * (perf ? Mirror.v("mirror_parry_perfect_multiplier") : 1f);

		Projectile out = pr;
		if (pr instanceof ShulkerBullet) {
			// a shulker bullet tracks its own target: it is replaced by one owned by the walker that tracks the shooter
			LivingEntity target = shooter instanceof LivingEntity le ? le : null;
			pr.discard();
			if (target == null) { success(p, w, perf, 0, disc, kind, stack); return; }
			ShulkerBullet nb = new ShulkerBullet(l, p, target, net.minecraft.core.Direction.Axis.Y);
			nb.setPos(disc);
			l.addFreshEntity(nb);
			out = nb;
		} else {
			pr.setOwner(p);
			pr.setPos(disc);
			pr.setDeltaMovement(dir.scale(speed));
			pr.hurtMarked = true;
			if (pr instanceof AbstractArrow ar) ar.pickup = AbstractArrow.Pickup.DISALLOWED;
		}
		out.addTag(TAG);
		boost(out, mult, Mirror.v("mirror_pvp_reflect_multiplier"));
		MirrorCopies.trail(out, 100);
		if (shooter != null && Mirror.v("mirror_parry_homing") > 0) HOMING.add(new Homing(out, shooter.getUUID(), 60));
		success(p, w, perf, 0, disc, kind, stack);
	}

	/** Slight homing: a reflected shot bends toward its shooter for three seconds. */
	private static void home() {
		float b = Mirror.v("mirror_parry_homing") * 0.4f;
		for (Iterator<Homing> it = HOMING.iterator(); it.hasNext(); ) {
			Homing h = it.next();
			if (!h.pr.isAlive() || --h.left <= 0 || !(h.pr.level() instanceof ServerLevel l)) { it.remove(); continue; }
			Entity t = l.getEntity(h.target);
			Vec3 v = h.pr.getDeltaMovement();
			double sp = v.length();
			if (t == null || !t.isAlive() || sp < 0.1 || (h.pr instanceof AbstractArrow ar && ar.onGround())) { it.remove(); continue; }
			Vec3 want = t.position().add(0, t.getBbHeight() * 0.6, 0).subtract(h.pr.position());
			if (want.lengthSqr() < 1) { it.remove(); continue; }
			Vec3 nd = v.normalize().scale(1 - b).add(want.normalize().scale(b)).normalize().scale(sp);
			h.pr.setDeltaMovement(nd);
			h.pr.hurtMarked = true;
		}
	}

	// ---------------------------------------------------------------- the hurt hook

	private static boolean inCone(ServerPlayer p, Vec3 at) {
		Vec3 rel = at.subtract(p.getEyePosition());
		if (rel.lengthSqr() < 0.16) return true;
		return rel.normalize().dot(p.getLookAngle()) >= Math.cos(Math.toRadians(Mirror.v("mirror_parry_cone_degrees")));
	}

	/**
	 * ServerEvents.allowDamage, first thing for a player: true cancels the hit (it was thrown back, or caught and stored).
	 * Only called with the window open is cheap: one map lookup.
	 */
	public static boolean allow(ServerPlayer p, DamageSource src, float amount) {
		Window w = WINDOWS.get(p.getUUID());
		if (w == null) return false;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		if (now >= w.end || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypeTags.IS_FALL) || src.is(DamageTypes.STARVE)) return false;
		Entity direct = src.getDirectEntity(), cause = src.getEntity();
		Vec3 disc = MirrorDiscEntity.center(p.getEyePosition(), p.getLookAngle());

		// a shot that was too close for the scan: turned round now, and re-aimed after vanilla's bounce
		if (direct instanceof Projectile pr && reflectable(pr)) {
			if (!foe(p, pr) || !inCone(p, pr.position())) return false;
			Vec3 before = pr.getDeltaMovement();
			reflect(p, w, pr, now);
			if (pr.isAlive()) {
				Vec3 v = pr.getDeltaMovement();
				Scheduler.after(1, () -> {
					if (!pr.isAlive()) return;
					pr.setOwner(p);
					pr.setPos(disc);
					pr.setDeltaMovement(v.lengthSqr() > 1e-4 ? v : before.scale(-1));
					pr.hurtMarked = true;
				});
			}
			return true;
		}
		if (src.is(SpellDamage.SPELL)) return false; // Maxi spells: spell() below, called by SpellDamage.hurt

		// melee: the blow goes back to the one who struck
		if (direct instanceof LivingEntity att && att == cause && att != p && !SpellDamage.ally(att, p)
				&& (src.is(DamageTypes.PLAYER_ATTACK) || src.is(DamageTypes.MOB_ATTACK) || src.is(DamageTypes.MOB_ATTACK_NO_AGGRO))) {
			if (!inCone(p, att.position().add(0, att.getBbHeight() * 0.5, 0)) || att.distanceToSqr(p) > 36) return false;
			blow(p, w, att, amount, now);
			return true;
		}

		// beams, sonic booms, fangs, explosions: caught and stored, not returned
		boolean area = src.is(DamageTypes.SONIC_BOOM) || src.is(DamageTypeTags.IS_EXPLOSION) || direct instanceof EvokerFangs
				|| (src.is(DamageTypes.INDIRECT_MAGIC) && (cause instanceof Guardian || direct instanceof Guardian));
		if (area && (cause == null || !SpellDamage.ally(cause, p))) {
			Entity who = cause != null ? cause : direct;
			Vec3 at = p.position().add(0, p.getBbHeight() * 0.6, 0);
			success(p, w, perfect(p, w, now), 2, MirrorDiscEntity.center(p.getEyePosition(), p.getLookAngle()), who == null ? "blow" : MirrorCopies.kindOf(who), net.minecraft.world.item.ItemStack.EMPTY);
			Mirror.chromeBurst(l, at, 8, 0.3); // TODO mercury_drop
			return true;
		}
		return false;
	}

	/** SpellDamage.hurt, before the hit: a Maxi spell on a parrying walker is caught and stored (true cancels it). */
	public static boolean spell(ServerPlayer p, Entity direct, Entity owner) {
		Window w = WINDOWS.get(p.getUUID());
		if (w == null || owner == p || (owner != null && SpellDamage.ally(owner, p))) return false;
		long now = p.serverLevel().getGameTime();
		if (now >= w.end) return false;
		String id = owner instanceof ServerPlayer sp ? MirrorCopies.lastCast(sp) : null;
		String kind = id != null ? "spell:" + id : owner != null ? MirrorCopies.kindOf(owner) : "blow";
		success(p, w, perfect(p, w, now), 2, MirrorDiscEntity.center(p.getEyePosition(), p.getLookAngle()), kind, net.minecraft.world.item.ItemStack.EMPTY);
		return true;
	}

	/** A melee blow thrown back: the attacker takes it again (doubled on a perfect parry), flies off and is splashed in chrome. */
	private static void blow(ServerPlayer p, Window w, LivingEntity att, float amount, long now) {
		ServerLevel l = p.serverLevel();
		boolean perf = perfect(p, w, now);
		Vec3 disc = MirrorDiscEntity.center(p.getEyePosition(), p.getLookAngle());
		Vec3 body = att.position().add(0, att.getBbHeight() * 0.6, 0);
		float dmg = amount * Mirror.v("mirror_parry_melee_multiplier") * (perf ? Mirror.v("mirror_parry_perfect_multiplier") : 1f) * (att instanceof Player ? Mirror.v("mirror_pvp_reflect_multiplier") : 1f);
		String kind = MirrorCopies.kindOf(att);
		success(p, w, perf, 1, disc, kind, net.minecraft.world.item.ItemStack.EMPTY);
		// the blow lands on them one tick later, so the parry's own sounds come first
		Scheduler.after(1, () -> {
			if (!att.isAlive()) return;
			SpellDamage.hurt(att, p, p, PathType.MIRROR, dmg);
			SpellDamage.knock(att, p.position(), Mirror.v("mirror_parry_melee_knockback") * (perf ? 1.4 : 1.0), 0.32);
			Vec3 out = body.subtract(p.position()).normalize();
			MirrorFx.splash(l, body, out, 20); // chrome on the attacker's body
			MirrorFx.splashSound(l, body, 1f);
			Fx.ring(l, body, 0.9, Mirror.SILVER, 18, 0.14f, 0.1);
			l.sendParticles(ParticleTypes.CRIT, body.x, body.y, body.z, 8, 0.25, 0.3, 0.25, 0.25);
			Net.shake(l, body, 10, 0.3f, 5);
		});
	}
}
