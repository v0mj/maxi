package com.maxi.boss;

import com.maxi.fx.Fx;
import com.maxi.magic.Targeting;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Rare natural boss encounters (weaker than ritual bosses). The final boss only comes by ritual. */
public final class BossSpawning {
	private BossSpawning() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 1200 != 0) return;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (p.isSpectator() || p.isCreative() || !com.maxi.Config.D.general.naturalBossSpawns) continue;
				double m = com.maxi.Config.D.general.naturalBossSpawnChanceMultiplier;
				ServerLevel l = p.serverLevel();
				if (!l.getEntitiesOfClass(BossBase.class, new AABB(p.blockPosition()).inflate(160), b -> !b.isMinion()).isEmpty()) continue;
				RitualItem.Kind k = null;
				BlockPos pos = p.blockPosition();
				if (l.dimension() == Level.OVERWORLD) {
					if (pos.getY() < 10 && !l.canSeeSky(pos) && l.random.nextDouble() < m / 200) k = RitualItem.Kind.EARTH;
					else if (l.isNight() && l.canSeeSky(pos) && l.random.nextDouble() < m / 250) k = RitualItem.Kind.BLOOD;
				} else if (l.dimension() == Level.NETHER && l.getBiome(pos).is(Biomes.SOUL_SAND_VALLEY) && l.random.nextDouble() < m / 150) {
					k = RitualItem.Kind.NECRO;
				}
				if (k == null) continue;
				BlockPos at = findSpot(l, p, k == RitualItem.Kind.EARTH ? 5 : 3);
				if (at == null) continue;
				Rituals.spawn(l, k, k == RitualItem.Kind.BLOOD ? at.above(3) : at, false);
				Fx.flash(l, Vec3.atCenterOf(at), Rituals.colour(k), 12f);
				for (ServerPlayer o : l.players())
					if (o.distanceToSqr(Vec3.atCenterOf(at)) < 64 * 64)
						o.displayClientMessage(Component.translatable("boss.maxi.arrive." + k.name().toLowerCase()).withColor(Rituals.colour(k)), true);
			}
		});
	}

	private static BlockPos findSpot(ServerLevel l, ServerPlayer p, int height) {
		for (int i = 0; i < 12; i++) {
			double a = l.random.nextDouble() * Math.PI * 2;
			double r = 14 + l.random.nextDouble() * 10;
			BlockPos g = Targeting.ground(l, p.getX() + Math.cos(a) * r, p.getY() + 2, p.getZ() + Math.sin(a) * r);
			if (g == null) continue;
			boolean free = true;
			for (int h = 1; h <= height; h++) if (!l.getBlockState(g.above(h)).isAir()) { free = false; break; }
			if (free) return g.above();
		}
		return null;
	}
}
