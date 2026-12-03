package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Spiegelkabinett (mirror_prison): four chrome panels (MirrorFormEntity PANEL) rise round the creature under the crosshair and close into a
 * box for 4 s. Inside, its shots and blows turn on itself (shots it looses are re-aimed at it, a blow it strikes is struck back at it),
 * it cannot leave, and from each panel a chrome reflection of the prisoner (CLONE: its own model, mirrored, drawn by the renderer the
 * way the doubles are) steps out and punches it, one after another. Then the panels melt into the ground.
 */
final class MirrorPrison {
	private MirrorPrison() {}

	private static final class Prison {
		final UUID owner, target; final Vec3 center; final double half; final long start, end;
		final List<MirrorFormEntity> panels = new ArrayList<>(), clones = new ArrayList<>();
		final long[] nextPunch = new long[4];
		boolean closed;
		float power = 1f;
		Prison(UUID owner, UUID target, Vec3 center, double half, long start, long end) {
			this.owner = owner; this.target = target; this.center = center; this.half = half; this.start = start; this.end = end;
		}
	}

	private static final Map<UUID, Prison> BY_TARGET = new HashMap<>();
	private static boolean inited;
	/** Ticks the panels need to rise and close (the client's clip and slide). */
	private static final int CLOSE = 8;
	/** The model is 1.19 blocks wide and 2.7 high. */
	private static final double MODEL_W = 1.19, MODEL_H = 2.7;

	static void init() {
		if (inited) return;
		inited = true;
		ServerTickEvents.END_SERVER_TICK.register(MirrorPrison::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> BY_TARGET.clear());
		// a blow the prisoner strikes is turned back on it
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, src, amount) -> {
			if (BY_TARGET.isEmpty()) return true;
			if (!(src.getEntity() instanceof LivingEntity att) || src.getDirectEntity() != att || att == victim) return true;
			Prison pr = BY_TARGET.get(att.getUUID());
			if (pr == null || !pr.closed) return true;
			if (src.is(SpellDamage.SPELL)) return true;
			var owner = att.level().getServer() == null ? null : att.level().getServer().getPlayerList().getPlayer(pr.owner);
			float back = amount * Mirror.v("mirror_prison_reflect");
			Scheduler.after(1, () -> {
				if (!att.isAlive()) return;
				SpellDamage.hurt(att, null, owner, PathType.MIRROR, back);
				if (att.level() instanceof ServerLevel l) {
					Vec3 at = att.position().add(0, att.getBbHeight() * 0.6, 0);
					MirrorFx.splash(l, at, Vec3.ZERO, 12);
					MirrorFx.splashSound(l, at, 0.9f);
					Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.6f, 10, 0), at, 1, 0, 0);
				}
			});
			return false;
		});
	}

	static boolean cast(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, Mirror.v("mirror_prison_range"));
		if (t == null) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_target"); return false; }
		if (BY_TARGET.containsKey(t.getUUID())) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_target"); return false; }
		long now = l.getGameTime();
		double half = Math.max(1.15, t.getBbWidth() * 0.5 + 0.85);
		Vec3 c = t.position();
		int ticks = Math.max(30, Mirror.ti("mirror_prison_ticks"));
		Prison pr = new Prison(p.getUUID(), t.getUUID(), c, half, now, now + ticks);
		float hs = (float) Math.max(1.0, (t.getBbHeight() + 1.0) / MODEL_H);
		for (int k = 0; k < 4; k++) {
			// panel k stands on side u (east, south, west, north) and faces the prisoner
			double a = k * Math.PI / 2;
			Vec3 u = new Vec3(Math.cos(a), 0, Math.sin(a));
			Vec3 at = c.add(u.scale(half));
			float yaw = (float) Math.toDegrees(Math.atan2(u.x, -u.z));
			pr.panels.add(MirrorFormEntity.spawn(l, MirrorFormEntity.PANEL, at, yaw, 0, p.getId(), ticks + MirrorFormEntity.MELT_TICKS)
					.target(t.getId()).size((float) half).height(hs).aux(k));
			// each panel rises out of a chrome puddle at its foot
			MirrorFormEntity.spawn(l, MirrorFormEntity.FLOW, at, yaw, 0, -1, 12).size((float) (half * 1.5)).mode(MirrorFormEntity.FOOT);
			MirrorFx.crown(l, at, 0.6, 8);
			MirrorFx.crownModel(l, at, 0.9f);
			Fx.send(l, ParticleTypes.END_ROD, at.add(0, 1.2, 0), 3, 0.4, 0.03);
		}
		// the reflections wait behind the panels; each steps out (client) and starts to punch a moment after the box has closed
		for (int k = 0; k < 4; k++) {
			double a = k * Math.PI / 2;
			Vec3 u = new Vec3(Math.cos(a), 0, Math.sin(a));
			float yaw = (float) Math.toDegrees(Math.atan2(u.x, -u.z));
			pr.clones.add(MirrorFormEntity.spawn(l, MirrorFormEntity.CLONE, c, yaw, 0, p.getId(), ticks + 4)
					.target(t.getId()).size((float) half).aux(k));
			pr.nextPunch[k] = now + CLOSE + 8 + k * 4L;
		}
		pr.power = power;
		BY_TARGET.put(t.getUUID(), pr);
		MirrorFx.form(l, c, 1.4f);
		Mirror.sound(l, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7f, 1.4f);
		Mirror.sound(l, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 1.8f);
		Net.shake(l, c, 12, 0.2f, 6);
		return true;
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(MinecraftServer server) {
		if (BY_TARGET.isEmpty()) return;
		for (Iterator<Prison> it = BY_TARGET.values().iterator(); it.hasNext(); ) {
			Prison pr = it.next();
			ServerPlayer owner = server.getPlayerList().getPlayer(pr.owner);
			if (pr.panels.isEmpty() || pr.panels.get(0).isRemoved()) { release(pr); it.remove(); continue; }
			ServerLevel l = (ServerLevel) pr.panels.get(0).level();
			Entity te = l.getEntity(pr.target);
			if (!(te instanceof LivingEntity t) || !t.isAlive() || owner == null || !owner.isAlive() || l.getGameTime() >= pr.end) {
				release(pr);
				it.remove();
				continue;
			}
			long now = l.getGameTime();
			if (!pr.closed && now - pr.start >= CLOSE) {
				pr.closed = true;
				MirrorFx.harden(l, pr.center, 1.2f);
				Mirror.sound(l, pr.center, SoundEvents.ANVIL_PLACE, 0.7f, 1.7f);
				Mirror.sound(l, pr.center, SoundEvents.IRON_DOOR_CLOSE, 0.6f, 1.4f);
				Net.shake(l, pr.center, 10, 0.25f, 5);
			}
			if (!pr.closed) continue;
			confine(pr, t);
			turnShots(pr, t, owner, l);
			punches(pr, t, owner, l, now);
			if (now % 6 == 0) {
				// the panels shimmer: a bead runs down a face
				MirrorFormEntity pe = pr.panels.get(l.random.nextInt(4));
				Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.6f, 18, 1f), pe.position().add(0, 0.6 + l.random.nextDouble() * 1.4, 0), Vec3.ZERO);
			}
		}
	}

	/** The prisoner stays in the box. */
	private static void confine(Prison pr, LivingEntity t) {
		double lim = pr.half - 0.3 - t.getBbWidth() * 0.5;
		if (lim < 0.15) lim = 0.15;
		Vec3 p = t.position();
		double dx = Mth.clamp(p.x - pr.center.x, -lim, lim), dz = Mth.clamp(p.z - pr.center.z, -lim, lim);
		double nx = pr.center.x + dx, nz = pr.center.z + dz;
		if (Math.abs(nx - p.x) < 1e-3 && Math.abs(nz - p.z) < 1e-3) return;
		if (t instanceof ServerPlayer sp) sp.connection.teleport(nx, p.y, nz, sp.getYRot(), sp.getXRot());
		else t.setPos(nx, p.y, nz);
		Vec3 v = t.getDeltaMovement();
		t.setDeltaMovement(v.x * 0.2, v.y, v.z * 0.2);
		t.hurtMarked = true;
	}

	/** Shots the prisoner looses inside the box turn on it. */
	private static void turnShots(Prison pr, LivingEntity t, ServerPlayer owner, ServerLevel l) {
		AABB box = new AABB(pr.center.x - pr.half - 1, pr.center.y - 0.5, pr.center.z - pr.half - 1, pr.center.x + pr.half + 1, pr.center.y + t.getBbHeight() + 2.5, pr.center.z + pr.half + 1);
		for (Projectile s : l.getEntitiesOfClass(Projectile.class, box, x -> x.isAlive() && x.getOwner() == t && !x.getTags().contains(MirrorParry.TAG) && MirrorParry.reflectable(x))) {
			Vec3 at = s.position();
			Vec3 aim = t.position().add(0, t.getBbHeight() * 0.6, 0);
			Vec3 dir = aim.subtract(at);
			if (dir.lengthSqr() < 0.04) dir = at.subtract(pr.center).add(0, 0.01, 0);
			dir = dir.normalize();
			double speed = Math.max(s.getDeltaMovement().length(), 0.9);
			s.setOwner(owner);
			s.setDeltaMovement(dir.scale(speed));
			s.hurtMarked = true;
			if (s instanceof AbstractArrow ar) ar.pickup = AbstractArrow.Pickup.DISALLOWED;
			s.addTag(MirrorParry.TAG);
			MirrorParry.boost(s, 1f, Mirror.v("mirror_pvp_reflect_multiplier"));
			MirrorFx.reflect(l, at, 0.9f);
			MirrorFx.splash(l, at, dir.scale(-1), 8);
		}
	}

	/** Each reflection strikes in its turn. */
	private static void punches(Prison pr, LivingEntity t, ServerPlayer owner, ServerLevel l, long now) {
		long every = Math.max(6, Mirror.ti("mirror_prison_punch_interval_ticks"));
		for (int k = 0; k < 4; k++) {
			if (now < pr.nextPunch[k]) continue;
			pr.nextPunch[k] = now + every;
			MirrorFormEntity clone = pr.clones.get(k);
			if (clone.isRemoved()) continue;
			clone.struck();
			// the fist lands a third of a second after it is drawn
			final int slot = k;
			Scheduler.after(3, () -> {
				if (!t.isAlive() || !owner.isAlive()) return;
				float dmg = Mirror.v("mirror_prison_punch_damage") * pr.power * (t instanceof Player ? MirrorDoubles.pvpFactor() : 1f);
				SpellDamage.hurt(t, clone, owner, PathType.MIRROR, dmg);
				Vec3 body = t.position().add(0, t.getBbHeight() * 0.6, 0);
				Vec3 out = new Vec3(Math.cos(slot * Math.PI / 2), 0, Math.sin(slot * Math.PI / 2));
				SpellDamage.knock(t, t.position().add(out.scale(2)), 0.12, 0.03);
				MirrorFx.splash(l, body.add(out.scale(t.getBbWidth() * 0.5)), out.scale(-1), 10);
				Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.4f, 10, 0), body, 1, 0, 0);
				Fx.send(l, ParticleTypes.CRIT, body, 4, 0.2, 0.25);
				Mirror.sound(l, body, SoundEvents.TRIDENT_HIT, 0.5f, 1.45f);
				Mirror.sound(l, body, SoundEvents.SHIELD_BLOCK, 0.5f, 1.55f);
				Mirror.sound(l, body, SoundEvents.PLAYER_ATTACK_STRONG, 0.4f, 1.7f);
			});
		}
	}

	/** The end: the panels melt back into the ground, the reflections run down into it. */
	private static void release(Prison pr) {
		for (MirrorFormEntity pe : pr.panels) {
			if (pe.isRemoved()) continue;
			if (pe.level() instanceof ServerLevel l) { MirrorDoubles.fxMelt(l, pe.position(), 0.9f); MirrorFx.crown(l, pe.position(), 0.6, 8); }
			pe.endIn(MirrorFormEntity.MELT_TICKS);
		}
		for (MirrorFormEntity c : pr.clones) if (!c.isRemoved()) c.endIn(6);
	}
}
