package com.maxi.boss;

import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.net.Net;
import com.maxi.registry.ModEntities;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Building, checking and performing the summoning rituals. */
public final class Rituals {
	private Rituals() {}

	public static void init() {}

	static Block center(RitualItem.Kind k) {
		return switch (k) {
			case EARTH -> Blocks.LODESTONE;
			case BLOOD -> Blocks.CRYING_OBSIDIAN;
			case NECRO -> Blocks.SOUL_SOIL;
			case URGRUND -> Blocks.NETHERITE_BLOCK;
		};
	}

	static Block ring(RitualItem.Kind k) {
		return switch (k) {
			case EARTH -> Blocks.MOSSY_COBBLESTONE;
			case BLOOD -> Blocks.REDSTONE_BLOCK;
			case NECRO -> Blocks.BONE_BLOCK;
			case URGRUND -> Blocks.CRYING_OBSIDIAN;
		};
	}

	static int colour(RitualItem.Kind k) {
		return switch (k) {
			case EARTH -> PathType.EARTH.color;
			case BLOOD -> PathType.BLOOD.color;
			case NECRO -> PathType.NECRO.color;
			case URGRUND -> 0xC070FF;
		};
	}

	/** null when the ritual can start, otherwise a translation key describing what is wrong. */
	public static String check(ServerLevel l, BlockPos c, RitualItem.Kind k, ServerPlayer p) {
		String base = "ritual.maxi." + k.name().toLowerCase();
		if (!l.getBlockState(c).is(center(k))) return base + ".need_center";
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				if ((dx != 0 || dz != 0) && !l.getBlockState(c.offset(dx, 0, dz)).is(ring(k))) return base + ".need_ring";
		for (int dy = 1; dy <= 4; dy++) if (!l.getBlockState(c.above(dy)).isAir()) return "ritual.maxi.need_space";
		switch (k) {
			case EARTH -> { if (l.dimension() != Level.OVERWORLD || c.getY() >= 0) return base + ".need_place"; }
			case BLOOD -> { if (l.dimension() != Level.OVERWORLD || !l.isNight()) return base + ".need_place"; if (p.getHealth() <= 10) return base + ".need_hp"; }
			case NECRO -> { if (l.dimension() != Level.NETHER) return base + ".need_place"; }
			case URGRUND -> { if (l.dimension() != Level.END) return base + ".need_place"; }
		}
		return null;
	}

	public static void begin(ServerLevel l, BlockPos c, RitualItem.Kind k, ServerPlayer p) {
		int col = colour(k);
		Vec3 mid = Vec3.atCenterOf(c).add(0, 0.6, 0);
		if (k == RitualItem.Kind.BLOOD) {
			p.hurt(p.damageSources().magic(), 10);
			Fx.bloodSplash(l, p.position().add(0, 1, 0), 30, 0.3);
		}
		for (ServerPlayer o : l.players())
			if (o.distanceToSqr(mid) < 80 * 80) o.displayClientMessage(Component.translatable("ritual.maxi.begin").withColor(col), true);
		l.playSound(null, c, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.5f, 0.6f);
		int duration = k == RitualItem.Kind.URGRUND ? 140 : 100;
		Scheduler.repeat(0, 2, duration / 2, i -> {
			float prog = i * 2f / duration;
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dz == 0) continue;
					Vec3 at = Vec3.atCenterOf(c.offset(dx, 0, dz)).add(0, 0.6, 0);
					Fx.moving(l, Fx.opt(ModParticles.GLOW, col, 0.35f, 30, 0), at, new Vec3(0, 0.15 + prog * 0.2, 0));
					if (i % 3 == 0) Fx.moving(l, Fx.opt(ModParticles.SPARK, 0xFFFFFF, 0.15f, 16, 0), at.add(0, 2 + prog * 2, 0), mid.add(0, 3, 0).subtract(at.add(0, 2, 0)).scale(0.06));
				}
			double a = i * 0.4;
			for (int s = 0; s < 3; s++) {
				double r = 3.5 * (1 - prog) + 0.3;
				double ang = a + s * Mth.TWO_PI / 3;
				Fx.moving(l, Fx.opt(ModParticles.GLOW, col, 0.5f, 12, 0), mid.add(Math.cos(ang) * r, 1 + prog * 2.5, Math.sin(ang) * r), Vec3.ZERO);
			}
			Fx.send(l, Fx.opt(ModParticles.FLASH, col, 2 + prog * 6, 4, 0), mid.add(0, 3, 0), 1, 0, 0);
			if (i % 10 == 0) {
				l.playSound(null, c, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 2f, 0.5f + prog);
				Net.shake(l, mid, 40, 0.2f + prog * 0.6f, 12);
			}
			return true;
		});
		Scheduler.after(duration + 2, () -> {
			l.setBlock(c, Blocks.AIR.defaultBlockState(), 3);
			LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(l);
			if (bolt != null) { bolt.moveTo(mid.x, mid.y, mid.z); bolt.setVisualOnly(true); l.addFreshEntity(bolt); }
			BossBase boss = spawn(l, k, c.above(k == RitualItem.Kind.BLOOD || k == RitualItem.Kind.URGRUND ? 3 : 1), true);
			if (boss != null) boss.setTarget(p);
			Fx.burst(l, mid.add(0, 2, 0), col, 120, 1.2, 0.8f);
			Fx.flash(l, mid.add(0, 2, 0), col, 20f);
			Net.shake(l, mid, 64, 1.6f, 40);
			l.playSound(null, c, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 3f, 0.7f);
		});
	}

	public static BossBase spawn(ServerLevel l, RitualItem.Kind k, BlockPos at, boolean ritual) {
		EntityType<? extends BossBase> type = switch (k) {
			case EARTH -> ModEntities.STONE_COLOSSUS;
			case BLOOD -> ModEntities.BLOOD_COUNTESS;
			case NECRO -> ModEntities.BONE_KING;
			case URGRUND -> ModEntities.URGRUND;
		};
		BossBase b = type.create(l);
		if (b == null) return null;
		b.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
		b.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
		if (ritual) b.empowerRitual();
		l.addFreshEntity(b);
		return b;
	}
}
