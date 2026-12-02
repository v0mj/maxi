package com.maxi.magic;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

import java.util.Comparator;
import java.util.List;

public final class Targeting {
	private Targeting() {}

	/** Where the entity is looking: the first block hit, or the point at range. */
	public static Vec3 lookPoint(Entity e, double range) {
		Vec3 eye = e.getEyePosition();
		Vec3 end = eye.add(e.getLookAngle().scale(range));
		BlockHitResult hit = e.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
		LivingEntity t = lookEntity(e, range);
		Vec3 bp = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
		if (t != null && t.position().distanceTo(eye) < bp.distanceTo(eye)) return t.position().add(0, t.getBbHeight() * 0.5, 0);
		return bp;
	}

	/** The living entity under the crosshair (generous hitbox), or null. */
	public static LivingEntity lookEntity(Entity e, double range) {
		Vec3 eye = e.getEyePosition();
		Vec3 look = e.getLookAngle();
		Vec3 end = eye.add(look.scale(range));
		BlockHitResult block = e.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e));
		if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
		AABB box = e.getBoundingBox().expandTowards(look.scale(range)).inflate(1.5);
		EntityHitResult r = ProjectileUtil.getEntityHitResult(e, eye, end, box,
				x -> x instanceof LivingEntity && x.isAlive() && SpellDamage.canHit(e, x) && !x.isSpectator(), range * range);
		if (r != null) return (LivingEntity) r.getEntity();
		// aim assist: nearest target within a narrow cone
		LivingEntity best = null;
		double bestDot = 0.97;
		for (LivingEntity l : e.level().getEntitiesOfClass(LivingEntity.class, box, x -> x.isAlive() && SpellDamage.canHit(e, x))) {
			Vec3 to = l.position().add(0, l.getBbHeight() * 0.5, 0).subtract(eye);
			if (to.length() > range) continue;
			double dot = to.normalize().dot(look);
			if (dot > bestDot && e.level().clip(new ClipContext(eye, eye.add(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS) {
				bestDot = dot;
				best = l;
			}
		}
		return best;
	}

	public static List<LivingEntity> around(Entity owner, Vec3 c, double r) {
		return owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
				x -> x.isAlive() && x.position().distanceTo(c) <= r + x.getBbWidth() * 0.5 && SpellDamage.canHit(owner, x));
	}

	/**
	 * The same entities as around(owner, c, r), searched for in box only: for a long thin shape (a beam, a dash) pass a box
	 * round the shape instead of the cube round its centre. box must touch the bounding box of every target that is wanted.
	 */
	public static List<LivingEntity> around(Entity owner, Vec3 c, double r, AABB box) {
		return owner.level().getEntitiesOfClass(LivingEntity.class, box,
				x -> x.isAlive() && x.position().distanceTo(c) <= r + x.getBbWidth() * 0.5 && SpellDamage.canHit(owner, x));
	}

	public static LivingEntity nearest(Entity owner, Vec3 c, double r) {
		return around(owner, c, r).stream().min(Comparator.comparingDouble(x -> x.distanceToSqr(c))).orElse(null);
	}

	/** The top solid block of the ground column near y (searching a little up and down), or null. */
	public static BlockPos ground(Level level, double x, double y, double z) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(Math.floor(x), Math.floor(y) + 2, Math.floor(z));
		for (int i = 0; i < 7; i++) {
			BlockState s = level.getBlockState(m);
			BlockState above = level.getBlockState(m.above());
			if (!s.isAir() && s.isSolidRender(level, m) && (above.isAir() || above.canBeReplaced())) return m.immutable();
			m.move(0, -1, 0);
		}
		return null;
	}

	public static Vec3 flat(Vec3 v) {
		Vec3 f = new Vec3(v.x, 0, v.z);
		return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
	}
}
