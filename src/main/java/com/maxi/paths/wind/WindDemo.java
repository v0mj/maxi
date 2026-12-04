package com.maxi.paths.wind;

import com.maxi.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Wind dev stages (LightDemo.show). {@code /maxi demo show wind_air}: one wind effect of every kind, scale 1, on an arc
 * twelve blocks in front of you, five minutes long, no foes: to judge the air material (Fresnel, flow, jade core, bloom).
 * Left to right: gust, sickle, ward, tornado (middle), vacuum, ring, cloud.
 */
public final class WindDemo {
	private WindDemo() {}

	private static final double RADIUS = 12;
	private static final int LIFE = 6000;

	/** stage is where the player stands, yaw the way they face. */
	public static void air(ServerPlayer p, ServerLevel l, Vec3 stage, float stageYaw) {
		clear(p, l);
		for (Mob m : l.getEntitiesOfClass(Mob.class, new AABB(stage, stage).inflate(48), x -> x instanceof Enemy)) m.discard();
		WindFxEntity.Kind[] row = {WindFxEntity.Kind.GUST, WindFxEntity.Kind.SICKLE, WindFxEntity.Kind.WARD, WindFxEntity.Kind.TORNADO,
				WindFxEntity.Kind.VACUUM, WindFxEntity.Kind.RING, WindFxEntity.Kind.CLOUD};
		double yaw = Math.toRadians(stageYaw);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		for (int i = 0; i < row.length; i++) {
			double a = Math.toRadians((i - 3) * 22.0);
			Vec3 at = stage.add(fwd.scale(RADIUS * Math.cos(a))).add(right.scale(RADIUS * Math.sin(a)));
			double lift = switch (row[i]) {
				case GUST, SICKLE -> 1.2;
				case VACUUM -> 1.6;
				case CLOUD -> 3.0;
				default -> 0.0;
			};
			WindFxEntity e = WindFxEntity.spawn(l, row[i], at.add(0, lift, 0), 1f, LIFE, p);
			// face the player
			Vec3 to = stage.subtract(at);
			e.facing((float) Math.toDegrees(Math.atan2(-to.x, to.z)), 0);
		}
		com.maxi.fx.Sfx.play(l, stage.x, stage.y + 1, stage.z, ModSounds.WIND_GUST, SoundSource.PLAYERS, 1f, 1f);
	}

	/** Removes the wind effects round this player (a new show, a reset). */
	public static void clear(ServerPlayer p, ServerLevel l) {
		for (WindFxEntity e : l.getEntitiesOfClass(WindFxEntity.class, p.getBoundingBox().inflate(90))) e.discard();
	}
}
