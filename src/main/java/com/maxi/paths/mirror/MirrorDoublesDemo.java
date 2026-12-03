package com.maxi.paths.mirror;

import com.maxi.magic.Scheduler;
import com.maxi.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The dev demos of the chrome material and the doubles (hooked into LightDemo.show, one line each):
 * <ul>
 *   <li>{@code /maxi demo show mirror_chrome}: an arc of test pieces six blocks in front of you on the stage, to judge the metal: the
 *       eight Mirror models (puddle, disc, blade, panel, wall, lance, arm blade, crown) in a row that steps from a hard blade to
 *       flowing metal, and in the middle your own image in a mirror. Every piece cycles forming (the cyan front), whole, melting.</li>
 *   <li>{@code /maxi demo show mirror_chrome_hole}: only your image, with spheres opening in it one after another and closing again
 *       (the mastery body, ChromeState hole API).</li>
 *   <li>{@code /maxi demo show mirror_doubles}: the real skill casts (the Skills branch of LightDemo.show), then {@link #hits} makes
 *       you strike a foe three times and echo a spell, so the doubles can be seen copying, forming and echoing.</li>
 * </ul>
 */
public final class MirrorDoublesDemo {
	private MirrorDoublesDemo() {}

	private static final double RADIUS = MirrorShowEntity.MIRROR_DISTANCE;

	/** mirror_chrome, mirror_chrome_hole. stage is where the player stands, yaw the way they face. */
	public static void chrome(ServerPlayer p, ServerLevel l, Vec3 stage, float stageYaw, boolean holes) {
		clear(p, l);
		for (Mob m : l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(stage, stage).inflate(48), x -> x instanceof net.minecraft.world.entity.monster.Enemy)) m.discard();
		if (holes) {
			piece(p, l, stage, stageYaw, 0, MirrorShowEntity.PLAYER, 0f, 0.55f, true);
			return;
		}
		// nine places on an arc, the player's image in the middle, the models either side
		int[] shapes = {0, 1, 2, 3, MirrorShowEntity.PLAYER, 4, 5, 6, 7};
		for (int i = 0; i < shapes.length; i++) {
			float angle = (i - 4) * 18f;
			// from a hard blade (left) to flowing metal (right)
			float liquid = 0.05f + 0.95f * i / (shapes.length - 1);
			piece(p, l, stage, stageYaw, angle, shapes[i], (i * 0.11f) % 1f, liquid, false);
		}
	}

	private static void piece(ServerPlayer p, ServerLevel l, Vec3 stage, float stageYaw, float angleDeg, int shape, float phase, float liquid, boolean holes) {
		double yaw = Math.toRadians(stageYaw), a = Math.toRadians(angleDeg);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		Vec3 at = stage.add(fwd.scale(RADIUS * Math.cos(a))).add(right.scale(RADIUS * Math.sin(a)));
		// the platform's top: the stage point itself is where the player's feet are
		MirrorShowEntity e = new MirrorShowEntity(ModEntities.MIRROR_SHOW, l).setup(shape, p.getId(), phase, liquid, holes);
		e.setPos(at);
		Vec3 to = stage.subtract(at);
		float ey = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
		e.setYRot(ey);
		e.yRotO = ey;
		l.addFreshEntity(e);
	}

	/** Removes the test pieces and the doubles of this player (reset, cleanup, a new show). */
	public static void clear(ServerPlayer p, ServerLevel l) {
		for (MirrorShowEntity e : l.getEntitiesOfClass(MirrorShowEntity.class, p.getBoundingBox().inflate(90))) e.discard();
		MirrorDoubles.clear(p);
	}

	/**
	 * After the doubles have formed: the player strikes the middle foe three times (the doubles echo at 40 % from where they stand),
	 * then casts an echo-able spell (the doubles cast it from their own places at 35 %).
	 */
	public static void hits(ServerPlayer p, List<Mob> foes) {
		if (foes.isEmpty()) return;
		Mob mid = foes.get(Math.min(2, foes.size() - 1));
		for (int i = 0; i < 3; i++) {
			Scheduler.after(48 + i * 14, () -> {
				if (!p.isAlive() || !mid.isAlive()) return;
				p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mid.getEyePosition());
				p.swing(InteractionHand.MAIN_HAND, true);
				mid.invulnerableTime = 0;
				p.attack(mid);
			});
		}
		Scheduler.after(100, () -> {
			if (!p.isAlive()) return;
			p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mid.getEyePosition());
			MirrorDoubles.echo(p, "mirror_shards", 1f);
		});
	}
}
