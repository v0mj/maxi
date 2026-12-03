package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicServer;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Spiegelwand (mirror_wall): liquid chrome surges out of the ground ahead of the caster into a curved mirror wall (MirrorFormEntity WALL,
 * 5 wide, 3 high, bulging towards the foe). For 8 s every shot that flies into it is turned round at its shooter, and creatures that
 * touch it are pushed off. Then it melts back into the ground. Nothing is damaged: the only harm is what the reflected shots do.
 */
final class MirrorWall {
	private MirrorWall() {}

	private static final class Wall {
		final UUID owner; final MirrorFormEntity e; final Vec3 base, fwd, right; final double half, height; final long end;
		long lastCopy;
		Wall(UUID owner, MirrorFormEntity e, Vec3 base, Vec3 fwd, double width, double height, long end) {
			this.owner = owner; this.e = e; this.base = base; this.fwd = fwd; this.right = new Vec3(-fwd.z, 0, fwd.x);
			this.half = width / 2; this.height = height; this.end = end;
		}
	}

	private static final List<Wall> WALLS = new ArrayList<>();
	/** entity id -> game time it was last pushed (so the splash and the sound do not repeat every tick). */
	private static final Map<Integer, Long> PUSHED = new HashMap<>();
	private static boolean inited;

	/** The model is 4.94 blocks wide and 3.2 high. */
	private static final double MODEL_W = 4.94, MODEL_H = 3.22;

	static void init() {
		if (inited) return;
		inited = true;
		ServerTickEvents.END_SERVER_TICK.register(MirrorWall::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(s -> { WALLS.clear(); PUSHED.clear(); });
	}

	static boolean cast(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 fwd = Targeting.flat(p.getLookAngle());
		double range = Mirror.v("mirror_wall_range");
		Vec3 aim = Targeting.lookPoint(p, range + 4);
		double dist = Mth.clamp(Math.sqrt((aim.x - p.getX()) * (aim.x - p.getX()) + (aim.z - p.getZ()) * (aim.z - p.getZ())), 3.0, range);
		Vec3 spot = p.position().add(fwd.scale(dist));
		double fy = MirrorDouble.floorY(l, spot.x, p.getY() + 1.5, spot.z, 6.0);
		if (Double.isNaN(fy)) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_ground"); return false; }
		Vec3 base = new Vec3(spot.x, fy, spot.z);
		float width = Mirror.v("mirror_wall_width"), height = Mirror.v("mirror_wall_height");
		int ticks = Math.max(20, Mirror.ti("mirror_wall_ticks"));
		float yaw = (float) Math.toDegrees(Math.atan2(-fwd.x, fwd.z));
		MirrorFormEntity e = MirrorFormEntity.spawn(l, MirrorFormEntity.WALL, base, yaw, 0, p.getId(), ticks + MirrorFormEntity.MELT_TICKS)
				.size(width).height(height);
		WALLS.add(new Wall(p.getUUID(), e, base, fwd, width, height, l.getGameTime() + ticks));

		// the surge: both arms turn to chrome, palms down, and run into the ground: the wall rises out of a puddle along its foot (three
		// puddles, they follow the wall's curve), with a crown
		MirrorArm.both(p, 22);
		Vec3 hand = Mirror.hand(p);
		MirrorFx.form(l, base, 1.3f);
		Vec3 rt = new Vec3(-fwd.z, 0, fwd.x);
		for (int i = -1; i <= 1; i++) {
			double r = i * width * 0.33;
			Vec3 at = base.add(rt.scale(r)).subtract(fwd.scale(back(r, width / 2.0)));
			MirrorFormEntity.spawn(l, MirrorFormEntity.FLOW, at, yaw, 0, -1, 14).size(width * 0.36f).mode(MirrorFormEntity.FOOT);
		}
		MirrorFx.crownModel(l, base.add(fwd.scale(0.2)), Math.max(1f, width * 0.45f));
		Mirror.sound(l, hand, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.6f);
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		for (int i = -2; i <= 2; i++) {
			double side = i * width / 5.0;
			Vec3 at = base.add(right.scale(side)).add(fwd.scale(0.9 * Math.min(1.0, 1 - Math.abs(side) / (width * 0.5 + 0.01) * 0.5)));
			MirrorFx.crown(l, at.subtract(fwd.scale(0.5)), 0.5, 7);
			for (int k = 0; k < 4; k++)
				Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.9f, 22, 0.5f), at.add(0, 0.2 + l.random.nextDouble() * 1.2, 0), new Vec3(l.random.nextGaussian() * 0.04, 0.1 + l.random.nextDouble() * 0.15, l.random.nextGaussian() * 0.04));
		}
		for (int i = 0; i < 6; i++)
			Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.8f, 16, 0.4f), hand, base.add(0, 0.3, 0).subtract(hand).scale(0.07).add(l.random.nextGaussian() * 0.02, 0.05, l.random.nextGaussian() * 0.02));
		Fx.send(l, ParticleTypes.END_ROD, base.add(0, height * 0.5, 0), 6, 1.4, 0.03);
		com.maxi.net.Net.shake(l, base, 10, 0.2f, 6);
		return true;
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(MinecraftServer server) {
		if (WALLS.isEmpty()) { if (!PUSHED.isEmpty()) PUSHED.clear(); return; }
		for (Iterator<Wall> it = WALLS.iterator(); it.hasNext(); ) {
			Wall w = it.next();
			if (w.e.isRemoved()) { it.remove(); continue; }
			ServerLevel l = (ServerLevel) w.e.level();
			ServerPlayer owner = server.getPlayerList().getPlayer(w.owner);
			long now = l.getGameTime();
			if (now >= w.end || owner == null || !owner.isAlive()) {
				// the end: the metal runs back into the ground
				w.e.endIn(MirrorFormEntity.MELT_TICKS);
				MirrorDoubles.fxMelt(l, w.base, 1.1f);
				MirrorFx.crown(l, w.base, 1.4, 12);
				it.remove();
				continue;
			}
			if (w.e.tickCount < 4) continue; // still rising
			reflect(owner, w, l, now);
			push(owner, w, l, now);
			if (now % 8 == 0 && l.random.nextInt(2) == 0) {
				// a bead runs down the face now and then
				Vec3 at = w.base.add(w.right.scale((l.random.nextDouble() - 0.5) * w.half * 1.6)).add(w.fwd.scale(0.3)).add(0, w.height * (0.4 + l.random.nextDouble() * 0.5), 0);
				Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.7f, 20, 1f), at, new Vec3(0, -0.02, 0));
			}
		}
	}

	/** How far back from the middle line the wall's face lies at lateral offset r (the ends curve in towards the caster). */
	private static double back(double r, double half) {
		double k = r / Math.max(0.5, half);
		return 0.9 * k * k;
	}

	private static AABB box(Wall w) {
		Vec3 c = w.base;
		double r = w.half + 1.2;
		return new AABB(c.x - r, c.y - 0.2, c.z - r, c.x + r, c.y + w.height + 0.4, c.z + r);
	}

	/** Shots flying into the wall are turned round at their shooter. */
	private static void reflect(ServerPlayer owner, Wall w, ServerLevel l, long now) {
		for (Projectile pr : l.getEntitiesOfClass(Projectile.class, box(w), MirrorParry::reflectable)) {
			Entity o = pr.getOwner();
			if (o == owner || (o != null && SpellDamage.ally(o, owner))) continue;
			Vec3 rel = pr.position().subtract(w.base);
			double f = rel.dot(w.fwd), r = rel.dot(w.right);
			if (Math.abs(r) > w.half + 0.25 || rel.y < -0.2 || rel.y > w.height + 0.3) continue;
			double face = f + back(r, w.half); // distance in front of the face (negative: behind it)
			Vec3 vel = pr.getDeltaMovement();
			double speed = vel.length();
			if (Math.abs(face) > 0.5 + speed * 0.6) continue;
			int side = face >= 0 ? 1 : -1;
			if (vel.dot(w.fwd) * side >= 0) continue; // flying away from the face
			turn(owner, w, pr, side, l, now);
		}
	}

	private static void turn(ServerPlayer owner, Wall w, Projectile pr, int side, ServerLevel l, long now) {
		Entity shooter = pr.getOwner();
		Vec3 at = pr.position();
		Vec3 vel = pr.getDeltaMovement();
		String kind = MirrorCopies.kindOfProjectile(pr);
		ItemStack stack = pr instanceof ThrownPotion tp ? tp.getItem().copy() : ItemStack.EMPTY;
		Vec3 out = at.add(w.fwd.scale(0.7 * side));
		Vec3 aim = shooter != null && shooter.isAlive() && shooter.level() == l ? shooter.position().add(0, shooter.getBbHeight() * 0.6, 0) : null;
		Vec3 dir = aim != null ? aim.subtract(out).normalize() : (vel.lengthSqr() > 1e-4 ? vel.normalize().scale(-1) : w.fwd.scale(side));
		w.e.struck();
		MirrorFx.reflect(l, at, 1f);
		MirrorFx.splash(l, at, w.fwd.scale(side), 14);
		Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.6f, 10, 0), at, 1, 0, 0);
		Fx.ring(l, at, 0.7, Mirror.SILVER, 14, 0.14f, 0.08);
		if (pr instanceof ShulkerBullet) { pr.discard(); return; }
		pr.setOwner(owner);
		pr.setPos(out);
		pr.setDeltaMovement(dir.scale(Math.max(vel.length() * 1.1, 0.9)));
		pr.hurtMarked = true;
		if (pr instanceof net.minecraft.world.entity.projectile.AbstractArrow ar) ar.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
		pr.addTag(MirrorParry.TAG);
		MirrorParry.boost(pr, 1f, Mirror.v("mirror_pvp_reflect_multiplier"));
		MirrorCopies.trail(pr, 100);
		Mirror.gain(owner, Mirror.v("mirror_mercury_per_reflection") * 0.5f);
		if (now - w.lastCopy > 30) { w.lastCopy = now; MirrorCopies.store(owner, kind, stack, false); }
	}

	/** Creatures that touch the wall are pushed off it, to the side they stand on. */
	private static void push(ServerPlayer owner, Wall w, ServerLevel l, long now) {
		float strength = Mirror.v("mirror_wall_push");
		for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, box(w), x -> x != owner && x.isAlive() && SpellDamage.canHit(owner, x))) {
			Vec3 rel = t.position().subtract(w.base);
			double f = rel.dot(w.fwd), r = rel.dot(w.right);
			double hw = t.getBbWidth() * 0.5;
			if (Math.abs(r) > w.half + hw || rel.y > w.height || rel.y + t.getBbHeight() < 0) continue;
			double face = f + back(r, w.half);
			if (Math.abs(face) > 0.55 + hw) continue;
			int side = face >= 0 ? 1 : -1;
			Vec3 dir = w.fwd.scale(side);
			t.push(dir.x * strength, 0.12, dir.z * strength);
			t.hurtMarked = true;
			Long last = PUSHED.get(t.getId());
			if (last == null || now - last >= 8) {
				PUSHED.put(t.getId(), now);
				w.e.struck();
				Vec3 at = t.position().add(0, t.getBbHeight() * 0.5, 0).subtract(dir.scale(hw));
				MirrorFx.splash(l, at, dir, 8);
				MirrorFx.splashSound(l, at, 0.7f);
				Fx.send(l, Fx.opt(ModParticles.MERCURY_SPLASH, 0xFFFFFF, 1.2f, 10, 0), at, 1, 0, 0);
			}
		}
	}
}
