package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import com.maxi.registry.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A shrapnel cloud (Splittermuenze's burst, Splittermantel's leftovers after a blast): iron splinters and embers whirling in a
 * ball. Every fate_coin_cloud_interval_ticks it cuts everything inside for fate_coin_cloud_damage (Sprengmeister counts;
 * players take the PvP share), never its owner nor their allies.
 */
public final class Shrapnel {
	private Shrapnel() {}

	private static final DustParticleOptions IRON = new DustParticleOptions(new Vector3f(0.55f, 0.57f, 0.62f), 0.8f);
	private static final DustParticleOptions BRASS = new DustParticleOptions(new Vector3f(0.96f, 0.84f, 0.54f), 0.7f);

	/** loud: the coin's metallic burst ring (bomb.coin); the mantle's clouds are quiet. */
	public static void cloud(ServerPlayer owner, ServerLevel l, Vec3 at, double radius, int ticks, boolean loud) {
		if (loud) {
			Sfx.play(l, at, ModSounds.BOMB_COIN, 1.0f, 1.0f);
			l.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 24, 0.2, 0.2, 0.2, 0.7);
			l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 14, 0.2, 0.2, 0.2, 0.4);
			Fx.ring(l, at, radius * 0.8, 0xFFB45A, 16, 0.12f, 0.15);
		} else {
			l.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.4);
		}
		int every = Math.max(1, Fate.ti("fate_coin_cloud_interval_ticks"));
		int times = Math.max(1, ticks / every);
		java.util.UUID oid = owner.getUUID();
		Scheduler.repeat(0, every, times, i -> {
			ServerPlayer o = l.getServer().getPlayerList().getPlayer(oid);
			if (o == null || o.level() != l) return false;
			// the whirl: grey splinters and brass flecks orbiting, ember sparks, a little smoke
			for (int k = 0; k < 10; k++) {
				Vec3 d = new Vec3(l.random.nextDouble() - 0.5, l.random.nextDouble() - 0.5, l.random.nextDouble() - 0.5).normalize().scale(radius * (0.3 + l.random.nextDouble() * 0.7));
				Vec3 p = at.add(d.x, d.y * 0.6, d.z);
				Vec3 sw = new Vec3(-d.z, 0, d.x).scale(0.15);
				l.sendParticles(k % 3 == 0 ? BRASS : IRON, p.x, p.y, p.z, 0, sw.x, 0.02, sw.z, 1);
			}
			l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, radius * 0.4, radius * 0.25, radius * 0.4, 0.05);
			if (i % 2 == 0) l.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 2, radius * 0.3, 0.2, radius * 0.3, 0.01);
			if (i % 2 == 0) Sfx.play(l, at, net.minecraft.sounds.SoundEvents.CHAIN_HIT, 0.25f, 1.6f + l.random.nextFloat() * 0.3f);
			float dmg = (float) Fate.v("fate_coin_cloud_damage") * MagicState.get(o).power(PathType.FATE);
			for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
					x -> x.isAlive() && !x.isSpectator() && x.distanceToSqr(at) <= (radius + x.getBbWidth() * 0.5) * (radius + x.getBbWidth() * 0.5)
							&& SpellDamage.canHit(o, x) && !SpellDamage.ally(o, x))) {
				float d = x instanceof Player ? dmg * (float) Fate.v("fate_pvp_damage_multiplier") : dmg;
				if (SpellDamage.hurt(x, o, o, PathType.FATE, d)) {
					Vec3 c = x.position().add(0, x.getBbHeight() * 0.5, 0);
					l.sendParticles(ParticleTypes.DAMAGE_INDICATOR, c.x, c.y, c.z, 1, 0.2, 0.2, 0.2, 0.1);
				}
			}
			return true;
		});
	}
}
