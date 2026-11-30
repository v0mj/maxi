package com.maxi.paths.earth;

import com.maxi.fx.Fx;
import com.maxi.fx.FxBlockEntity;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.*;

public final class EarthSkills {
	private EarthSkills() {}

	public static void register() {
		Skills.skill("earth_grasp", 12, 20, Pose.PULL, 14, EarthSkills::grasp);
		Skills.skill("earth_shot", 10, 30, Pose.THRUST, 10, EarthSkills::shot);
		Skills.skill("earth_spike", 18, 50, Pose.SLAM, 14, EarthSkills::spike);
		Skills.channel("earth_barrage", 4, 60, Pose.PUSH, 100, EarthSkills::barrageHold);
		Skills.skill("earth_skin", 15, 300, Pose.SELF, 14, EarthSkills::skin);
		Skills.skill("earth_wall", 20, 160, Pose.RAISE, 14, EarthSkills::wall);
		Skills.skill("earth_leap", 18, 100, Pose.LEAP, 16, EarthSkills::leap);
		Skills.skill("earth_tremor", 35, 160, Pose.SLAM, 18, EarthSkills::tremor);
		Skills.skill("earth_meteor", 60, 3600, Pose.RAISE, 34, EarthSkills::meteor);
		Skills.skill("earth_magma", 20, 600, Pose.CHANNEL, 20, EarthSkills::magma);
		Skills.channel("earth_gravity", 15, 300, Pose.CHANNEL, 160, EarthSkills::gravityHold);
	}

	static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

	static boolean magma(MagicData d, ServerPlayer p) { return d.magmaUntil > now(p); }

	/** Natural surface blocks around a point, nearest first. */
	static List<BlockPos> surfaceAround(ServerLevel l, Vec3 c, int radius, int max) {
		List<BlockPos> out = new ArrayList<>();
		for (int dx = -radius; dx <= radius; dx++)
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz > radius * radius + 1) continue;
				BlockPos g = Targeting.ground(l, c.x + dx, c.y - 1, c.z + dz);
				if (g != null && TerrainHealer.bendable(l.getBlockState(g))) out.add(g);
			}
		out.sort(Comparator.comparingDouble(b -> b.distToCenterSqr(c)));
		return out.size() > max ? out.subList(0, max) : out;
	}

	/** Ground blocks spread out around the player (not the one you stand on), at least ~1.8 apart. */
	static List<BlockPos> spreadAround(ServerLevel l, ServerPlayer p, int max) {
		List<BlockPos> cand = surfaceAround(l, p.position(), 4, 200);
		BlockPos feet = p.blockPosition().below();
		cand.removeIf(b -> b.equals(feet) || b.distToCenterSqr(p.position()) < 1.4 * 1.4);
		java.util.Collections.shuffle(cand, new java.util.Random(l.random.nextLong()));
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos b : cand) {
			if (out.size() >= max) break;
			boolean far = true;
			for (BlockPos o : out) if (o.distSqr(b) < 1.8 * 1.8) { far = false; break; }
			if (far) out.add(b);
		}
		return out;
	}

	/** Pulls nearby ground up into orbit. */
	static int pull(ServerPlayer p, MagicData d, int max) {
		ServerLevel l = p.serverLevel();
		int room = d.orbitCap() - EarthOrbit.count(p);
		if (room <= 0) return 0;
		List<BlockPos> spots = spreadAround(l, p, Math.min(room, max));
		TerrainHealer h = TerrainHealer.get(l);
		int i = 0;
		for (BlockPos b : spots) {
			int delay = i++;
			Scheduler.after(delay + 1, () -> {
				BlockState s = h.rip(l, b, 200);
				if (s == null) return;
				Vec3 at = Vec3.atBottomCenterOf(b);
				FlyingBlockEntity fb = FlyingBlockEntity.orbiting(l, p, at, s, EarthOrbit.nextSlot(p));
				EarthOrbit.add(p, fb);
				l.playSound(null, b, s.getSoundType().getBreakSound(), SoundSource.PLAYERS, 1f, 0.6f);
			});
		}
		return spots.size();
	}

	static boolean grasp(ServerPlayer p, MagicData d, float power) {
		if (EarthOrbit.count(p) >= d.orbitCap()) { MagicServer.tell(p, "msg.maxi.earth.full"); return false; }
		int n = pull(p, d, 6);
		if (n == 0) { MagicServer.tell(p, "msg.maxi.earth.no_ground"); return false; }
		ServerLevel l = p.serverLevel();
		waveRing(l, p, p.position(), 2, 0, 0.35f);
		l.playSound(null, p.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1.2f, 0.5f);
		return true;
	}

	private static final java.util.Map<java.util.UUID, Integer> SIDES = new java.util.HashMap<>();

	/** Alternates left and right shoulder for consecutive shots. */
	static float nextSide(ServerPlayer p) {
		int n = SIDES.merge(p.getUUID(), 1, Integer::sum);
		return n % 2 == 0 ? 1f : -1f;
	}

	/** Rips one block out of the ground behind the player. */
	static FlyingBlockEntity yank(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		BlockState s = null;
		BlockPos g = null;
		for (BlockPos c : spreadAround(l, p, 4)) {
			s = TerrainHealer.get(l).rip(l, c, 200);
			if (s != null) { g = c; break; }
		}
		if (s == null) return null;
		return FlyingBlockEntity.orbiting(l, p, Vec3.atBottomCenterOf(g), s, 0);
	}

	static boolean shot(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		FlyingBlockEntity b = EarthOrbit.take(p, p.getLookAngle());
		if (b == null) b = yank(p);
		if (b == null) { MagicServer.tell(p, "msg.maxi.earth.no_blocks"); return false; }
		b.charge(8, nextSide(p), 2.1, (float) com.maxi.Config.dmg("earth_shot") * power, magma(d, p));
		l.playSound(null, p.blockPosition(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.PLAYERS, 1f, 0.6f);
		return true;
	}

	/** Held: fires orbiting blocks one by one, tearing fresh ones from the ground when they run out. */
	static boolean barrageHold(ServerPlayer p, MagicData d, float power, int t) {
		if (t % 4 != 0) return true;
		ServerLevel l = p.serverLevel();
		FlyingBlockEntity b = EarthOrbit.take(p, p.getLookAngle());
		if (b == null) {
			if (!MagicServer.upkeep(p, d, PathType.EARTH, 4)) return false;
			b = yank(p);
			if (b == null) { if (t == 0) MagicServer.tell(p, "msg.maxi.earth.no_blocks"); return false; }
		} else if (!MagicServer.upkeep(p, d, PathType.EARTH, 2)) return false;
		b.charge(6, nextSide(p), 2.3, (float) com.maxi.Config.dmg("earth_barrage_per_block") * power, magma(d, p));
		return true;
	}

	private static final java.util.Map<java.util.UUID, Vec3> WELLS = new java.util.HashMap<>();

	/** Held: a gravity well that drifts after your crosshair, pulling and grinding everything in. */
	static boolean gravityHold(ServerPlayer p, MagicData d, float power, int t) {
		ServerLevel l = p.serverLevel();
		Vec3 want = Targeting.lookPoint(p, com.maxi.Config.dmg("earth_gravity_range")).add(0, 1, 0);
		Vec3 c = t == 0 ? want : WELLS.getOrDefault(p.getUUID(), want).lerp(want, 0.12);
		WELLS.put(p.getUUID(), c);
		if (t == 0) l.playSound(null, BlockPos.containing(c), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2f, 0.4f);
		if (!MagicServer.upkeep(p, d, PathType.EARTH, 0.6f)) return false;
		if (t % 2 != 0) return true;
		int i = t / 2;
		for (LivingEntity v : Targeting.around(p, c, com.maxi.Config.dmg("earth_gravity_radius"))) {
			Vec3 to = c.subtract(v.position().add(0, v.getBbHeight() / 2, 0));
			if (to.length() > 0.5) v.setDeltaMovement(v.getDeltaMovement().scale(0.6).add(to.normalize().scale(0.28)));
			v.hurtMarked = true;
			if (i % 5 == 0) SpellDamage.hurt(v, p, p, PathType.EARTH, (float) com.maxi.Config.dmg("earth_gravity_tick") * power);
		}
		for (int k = 0; k < 6; k++) {
			double a = i * 0.4 + k * Mth.TWO_PI / 6;
			double r = 3.5 - (i % 10) * 0.3;
			Vec3 at = c.add(Math.cos(a) * r, Math.sin(i * 0.3 + k) * 0.8, Math.sin(a) * r);
			Vec3 tangent = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.25).add(c.subtract(at).scale(0.08));
			Fx.moving(l, new BlockParticleOption(ParticleTypes.BLOCK, k % 2 == 0 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState()), at, tangent);
			if (k % 2 == 0) Fx.moving(l, Fx.opt(ModParticles.SPARK, 0xC8A0FF, 0.4f, 10, 0), at, tangent);
		}
		if (i % 10 == 0) l.playSound(null, BlockPos.containing(c), SoundEvents.PORTAL_AMBIENT, SoundSource.PLAYERS, 1f, 0.5f);
		return true;
	}

	static boolean barrage(ServerPlayer p, MagicData d, float power) {
		List<FlyingBlockEntity> blocks = new ArrayList<>(EarthOrbit.of(p));
		if (blocks.isEmpty()) { MagicServer.tell(p, "msg.maxi.earth.no_blocks"); return false; }
		boolean mg = magma(d, p);
		ServerLevel l = p.serverLevel();
		for (int i = 0; i < blocks.size(); i++) {
			FlyingBlockEntity b = blocks.get(i);
			EarthOrbit.forget(b);
			Scheduler.after(2 + i * 2, () -> {
				if (b.isRemoved()) return;
				Vec3 t = Targeting.lookPoint(p, com.maxi.Config.dmg("earth_barrage_range")).add(l.random.nextGaussian() * 0.6, l.random.nextGaussian() * 0.4, l.random.nextGaussian() * 0.6);
				b.launch(t, 2.3, (float) com.maxi.Config.dmg("earth_barrage_per_block") * power, mg);
				l.playSound(null, b.blockPosition(), SoundEvents.BREEZE_SHOOT, SoundSource.PLAYERS, 0.8f, 0.7f + l.random.nextFloat() * 0.3f);
			});
		}
		return true;
	}

	/** Which texture a spike from this ground uses: grass and similar become their soil, odd blocks stone. */
	public static BlockState spikeLook(BlockState ground) {
		if (ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.MYCELIUM) || ground.is(Blocks.PODZOL) || ground.is(Blocks.DIRT_PATH)) return Blocks.DIRT.defaultBlockState();
		if (ground.is(Blocks.CRIMSON_NYLIUM) || ground.is(Blocks.WARPED_NYLIUM)) return Blocks.NETHERRACK.defaultBlockState();
		if (!TerrainHealer.bendable(ground)) return Blocks.STONE.defaultBlockState();
		return ground;
	}

	/** One ground block hops up (height) and falls back into its own place. Never the block under a player. */
	public static void bumpBlock(ServerLevel l, BlockPos g, float height) {
		for (net.minecraft.world.entity.player.Player pl : l.players())
			if (pl.blockPosition().below().equals(g) || pl.blockPosition().equals(g.above())) return;
		BlockState s = TerrainHealer.get(l).rip(l, g, 11);
		if (s != null) FxBlockEntity.bump(l, Vec3.atBottomCenterOf(g), s, 12, height);
	}

	/** A ring of the ground rolling outward: every block on the ring hops, then the next ring. */
	public static void waveRing(ServerLevel l, net.minecraft.world.entity.Entity owner, Vec3 c, int radius, int delay, float height) {
		for (int r = 1; r <= radius; r++) {
			int rr = r;
			Scheduler.after(delay + r * 2, () -> {
				for (int dx = -rr; dx <= rr; dx++)
					for (int dz = -rr; dz <= rr; dz++) {
						double d = Math.sqrt(dx * dx + dz * dz);
						if (d < rr - 0.5 || d >= rr + 0.5) continue;
						BlockPos g = Targeting.ground(l, c.x + dx, c.y - 1, c.z + dz);
						if (g != null) bumpBlock(l, g, height * (1 - 0.4f * rr / (radius + 1f)) + l.random.nextFloat() * 0.1f);
					}
			});
		}
	}

	/** Earth bursting up at a surface point: tall ones are jagged spikes, low ones just heave the ground. */
	public static void eruption(ServerLevel l, net.minecraft.world.entity.Entity p, Vec3 at, float dmg, double up, float height, float scale, Set<Integer> already) {
		BlockPos g = Targeting.ground(l, at.x, at.y, at.z);
		if (g == null) return;
		Vec3 top = Vec3.atBottomCenterOf(g.above());
		if (height >= 1.3f) {
			FxBlockEntity.spike(l, top.add((l.random.nextFloat() - 0.5f) * 0.3, 0, (l.random.nextFloat() - 0.5f) * 0.3), spikeLook(l.getBlockState(g)), 22, height * scale, 0.42f * scale);
			for (Direction dir : Direction.Plane.HORIZONTAL) {
				BlockPos n = Targeting.ground(l, at.x + dir.getStepX(), at.y, at.z + dir.getStepZ());
				if (n != null && l.random.nextBoolean()) bumpBlock(l, n, 0.35f);
			}
		} else bumpBlock(l, g, Math.max(0.35f, height * 0.6f));
		for (LivingEntity t : Targeting.around(p, top.add(0, 0.6, 0), 1.3)) {
			if (already != null && !already.add(t.getId())) continue;
			if (dmg > 0) SpellDamage.hurt(t, p, p, PathType.EARTH, dmg);
			if (up > 0) { t.push(0, up, 0); t.hurtMarked = true; }
		}
	}

	static boolean spike(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.flat(p.getLookAngle());
		Vec3 start = p.position().add(dir.scale(1.6));
		Set<Integer> hit = new HashSet<>();
		for (int i = 0; i < 11; i++) {
			int k = i;
			Scheduler.after(1 + i, () -> {
				Vec3 at = start.add(dir.scale(k * 1.25));
				eruption(l, p, at, (float) com.maxi.Config.dmg("earth_spike") * power, 0.75, 1.7f, 1.0f, hit);
				Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(0.7);
				eruption(l, p, at.add(side), 0, 0, 1.0f, 0.6f, hit);
				eruption(l, p, at.subtract(side), 0, 0, 0.9f, 0.55f, hit);
				l.playSound(null, BlockPos.containing(at), SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 1f, 0.5f + k * 0.04f);
			});
		}
		return true;
	}

	static boolean wall(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.flat(p.getLookAngle());
		Vec3 center = p.position().add(dir.scale(3));
		Vec3 perp = new Vec3(-dir.z, 0, dir.x);
		TerrainHealer h = TerrainHealer.get(l);
		boolean any = false;
		for (int w = -2; w <= 2; w++) {
			Vec3 col = center.add(perp.scale(w));
			BlockPos g = Targeting.ground(l, col.x, p.getY() - 1, col.z);
			if (g == null) continue;
			any = true;
			BlockState s = l.getBlockState(g);
			BlockState wallState = TerrainHealer.bendable(s) ? s : Blocks.STONE.defaultBlockState();
			if (wallState.is(Blocks.GRASS_BLOCK)) wallState = Blocks.DIRT.defaultBlockState();
			BlockState fs = wallState;
			for (int hgt = 1; hgt <= 3; hgt++) {
				BlockPos at = g.above(hgt);
				int delay = (hgt - 1) * 2 + Math.abs(w);
				Scheduler.after(delay + 1, () -> {
					if (h.placeTemp(l, at, fs, 220 - delay)) {
						for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at))) t.push(dir.x * 0.6, 0.3, dir.z * 0.6);
					}
				});
			}
		}
		if (!any) { MagicServer.tell(p, "msg.maxi.earth.no_ground"); return false; }
		l.playSound(null, BlockPos.containing(center), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.5f, 0.4f);
		Net.shake(l, center, 12, 0.4f, 8);
		return true;
	}

	static boolean skin(ServerPlayer p, MagicData d, float power) {
		if (EarthOrbit.count(p) == 0 && pull(p, d, 4) == 0) { MagicServer.tell(p, "msg.maxi.earth.no_blocks"); return false; }
		d.stoneSkinUntil = now(p) + (int) com.maxi.Config.dmg("earth_skin_duration_ticks");
		ServerLevel l = p.serverLevel();
		l.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1.2f, 0.6f);
		return true;
	}

	static boolean leap(ServerPlayer p, MagicData d, float power) {
		if (!p.onGround()) { MagicServer.tell(p, "msg.maxi.earth.need_ground"); return false; }
		ServerLevel l = p.serverLevel();
		BlockPos g = p.blockPosition().below();
		BlockState s = l.getBlockState(g);
		if (!TerrainHealer.bendable(s)) s = Blocks.STONE.defaultBlockState();
		FxBlockEntity.spike(l, p.position(), spikeLook(s), 26, 2.4f, 0.6f);
		Vec3 f = Targeting.flat(p.getLookAngle()).scale(0.75);
		p.setDeltaMovement(f.x, 1.3, f.z);
		p.hurtMarked = true;
		d.leapUntil = now(p) + (int) com.maxi.Config.dmg("earth_leap_duration_ticks");
		waveRing(l, p, p.position(), 2, 0, 0.4f);
		l.playSound(null, p.blockPosition(), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.5f, 0.5f);
		return true;
	}

	/** Called by the tick loop when a leaping player touches down. */
	public static void land(ServerPlayer p, MagicData d) {
		ServerLevel l = p.serverLevel();
		Vec3 at = p.position();
		float power = d.power(PathType.EARTH);
		for (LivingEntity t : Targeting.around(p, at, 3.5)) {
			SpellDamage.hurt(t, p, p, PathType.EARTH, (float) com.maxi.Config.dmg("earth_leap_landing") * power);
			SpellDamage.knock(t, at, 0.9, 0.5);
		}
		waveRing(l, p, at, 4, 0, 0.6f);
		l.playSound(null, p.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.5f, 0.8f);
		Net.shake(l, at, 16, 0.7f, 10);
	}

	static boolean tremor(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = p.position();
		Set<Integer> hit = new HashSet<>();
		waveRing(l, p, c, 8, 1, 0.75f);
		Net.shake(l, c, 24, 0.9f, 20);
		l.playSound(null, p.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 2f, 0.5f);
		Scheduler.repeat(2, 2, 7, r0 -> {
			int r = r0 + 1;
			int n = 6 * r;
			for (LivingEntity t : Targeting.around(p, c, r + 0.6)) {
				double dist = t.position().distanceTo(c);
				if (dist < r - 1.2 || !hit.add(t.getId())) continue;
				SpellDamage.hurt(t, p, p, PathType.EARTH, (float) ((float) com.maxi.Config.dmg("earth_tremor") * power * (1 - dist / 11)));
				SpellDamage.knock(t, c, 0.6, 0.85);
			}
			l.playSound(null, BlockPos.containing(c), SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.2f, 0.4f + r * 0.05f);
			return true;
		});
		return true;
	}

	static boolean meteor(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 t = Targeting.lookPoint(p, com.maxi.Config.dmg("earth_meteor_range"));
		// the land answers: debris and light rise toward the sky before the rock arrives
		for (int i = 0; i < 30; i++) {
			Vec3 at = t.add(l.random.nextGaussian() * 3, 0.2, l.random.nextGaussian() * 3);
			Fx.moving(l, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), at, new Vec3(0, 0.6, 0));
		}
		Fx.ring(l, t.add(0, 0.3, 0), 7, 0xFF8A2A, 64, 0.5f, -0.02);
		Scheduler.after(12, () -> MeteorEntity.call(l, p, t, power, (float) com.maxi.Config.dmg("earth_meteor")));
		return true;
	}

	static boolean magma(ServerPlayer p, MagicData d, float power) {
		d.magmaUntil = now(p) + (int) com.maxi.Config.dmg("earth_magma_duration_ticks");
		ServerLevel l = p.serverLevel();
		Fx.ring(l, p.position().add(0, 1, 0), 1.4, 0xFF7A20, 30, 0.5f, 0.02);
		Fx.send(l, ParticleTypes.LAVA, p.position().add(0, 1, 0), 12, 0.6, 0);
		l.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 0.5f);
		return true;
	}

	static boolean gravity(ServerPlayer p, MagicData d, float power) {
		ServerLevel l = p.serverLevel();
		Vec3 c = Targeting.lookPoint(p, com.maxi.Config.dmg("earth_gravity_range")).add(0, 1, 0);
		l.playSound(null, BlockPos.containing(c), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2f, 0.4f);
		Scheduler.repeat(0, 2, 45, i -> {
			for (LivingEntity t : Targeting.around(p, c, com.maxi.Config.dmg("earth_gravity_radius"))) {
				Vec3 to = c.subtract(t.position().add(0, t.getBbHeight() / 2, 0));
				double dist = to.length();
				if (dist > 0.5) t.setDeltaMovement(t.getDeltaMovement().scale(0.6).add(to.normalize().scale(0.28)));
				t.hurtMarked = true;
				if (i % 5 == 0) SpellDamage.hurt(t, p, p, PathType.EARTH, (float) com.maxi.Config.dmg("earth_gravity_tick") * power);
			}
			for (int k = 0; k < 6; k++) {
				double a = i * 0.4 + k * Mth.TWO_PI / 6;
				double r = 3.5 - (i % 10) * 0.3;
				Vec3 at = c.add(Math.cos(a) * r, Math.sin(i * 0.3 + k) * 0.8, Math.sin(a) * r);
				Vec3 tangent = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.25).add(c.subtract(at).scale(0.08));
				Fx.moving(l, new BlockParticleOption(ParticleTypes.BLOCK, k % 2 == 0 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState()), at, tangent);
				Fx.moving(l, Fx.opt(ModParticles.GLOW, 0xC8A0FF, 0.3f, 10, 0), at, tangent);
			}
			Fx.send(l, Fx.opt(ModParticles.FLASH, 0x6040A0, 3f, 3, 0), c, 1, 0, 0);
			if (i % 10 == 0) l.playSound(null, BlockPos.containing(c), SoundEvents.PORTAL_AMBIENT, SoundSource.PLAYERS, 1f, 0.5f);
			return true;
		});
		return true;
	}
}
