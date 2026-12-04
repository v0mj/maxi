package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.net.Net;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Scheduler;
import com.maxi.magic.SpellDamage;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import static com.maxi.paths.fate.CalamityEntity.*;
import static com.maxi.paths.fate.Fate.ti;
import static com.maxi.paths.fate.Fate.v;

/**
 * Fate's calamities: the misfortunes of a pursuer, chosen by the terrain round it (plan 2026-12-03-fate-calamity). strike() reads
 * the terrain once (Terrain, a few thousand block lookups), picks one manifestation of the tier from TABLE by weight (an entry
 * whose terrain does not fit has weight 0) and plays it. Every manifestation is built from CalamityEntity pieces and vanilla
 * particles and sounds; nothing ever destroys or places a block. The victim is always a pursuer, never the caster or an ally;
 * players take half the damage like all of Fate. A manifestation that has no room (a low ceiling) says so and the tier's fallback
 * runs instead: I slip, II glass rain, III a boulder, IV a meteor.
 *
 * Every manifestation also works when forced on terrain that does not fit (force / the demos): it makes up the missing piece
 * (a tree, a machine, a ceiling, a shore).
 */
public final class Calamity {
	private Calamity() {}

	// ---------------------------------------------------------------- terrain

	/**
	 * What lies round a creature, read once per strike. ceil: free blocks above its head (leaves do not count) up to 24;
	 * roof: a solid block 3..12 above; logBase: the foot of the nearest tree (a log column of 3+ with leaves on top);
	 * waterDir: unit vector from the creature toward the nearest water (null: rain or ocean air only); machine: nearest piston,
	 * observer, dispenser, hopper, rail or redstone lamp; built: planks, bricks, concrete; open: plains / desert / savanna /
	 * badlands; flat: no hill within the scan.
	 */
	record Terrain(boolean sky, int ceil, boolean roof, BlockState roofState, BlockPos logBase, int logHeight, BlockState leafState, int leaves,
	               boolean cold, boolean water, Vec3 waterDir, int glass, BlockPos machine, int built, int stone, boolean cave, boolean open, boolean flat) {}

	private static final Set<Block> BUILT = Set.of(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.BRICKS,
			Blocks.WHITE_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.LIME_CONCRETE,
			Blocks.PINK_CONCRETE, Blocks.GRAY_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.PURPLE_CONCRETE, Blocks.BLUE_CONCRETE,
			Blocks.BROWN_CONCRETE, Blocks.GREEN_CONCRETE, Blocks.RED_CONCRETE, Blocks.BLACK_CONCRETE);

	static Terrain scan(ServerLevel l, LivingEntity e) {
		BlockPos o = e.blockPosition();
		int r = Mth.clamp(ti("fate_cal_scan_radius"), 4, 12);
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

		// above the head: free blocks up to the first solid one that is not a leaf
		int head = headY(e), ceil = 0;
		BlockState roofState = null;
		for (; ceil < 24; ceil++) {
			m.set(o.getX(), head + ceil, o.getZ());
			if (m.getY() >= l.getMaxBuildHeight()) { ceil = 24; break; }
			BlockState s = l.getBlockState(m);
			if (!s.getCollisionShape(l, m).isEmpty() && !s.is(BlockTags.LEAVES)) { roofState = s; break; }
		}
		boolean sky = ceil >= 24 && l.dimensionType().hasSkyLight() && l.canSeeSky(new BlockPos(o.getX(), head, o.getZ()));
		boolean roof = roofState != null && ceil >= 3 && ceil <= 12;

		BlockPos logBase = null, machine = null;
		int logHeight = 0, leaves = 0, glass = 0, built = 0, stone = 0, logD = Integer.MAX_VALUE, machD = Integer.MAX_VALUE;
		BlockState leafState = null;
		boolean cold = false;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 > r * r) continue;
				for (int dy = -3; dy <= 9; dy++) {
					m.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
					BlockState s = l.getBlockState(m);
					if (s.isAir()) continue;
					Block b = s.getBlock();
					if (s.is(BlockTags.LEAVES)) { leaves++; if (leafState == null) leafState = s; continue; }
					if (s.is(BlockTags.LOGS)) {
						if (d2 < logD) {
							BlockPos below = m.below();
							BlockState bs = l.getBlockState(below);
							if (!bs.isAir() && !bs.is(BlockTags.LOGS) && !bs.is(BlockTags.LEAVES)) {
								int h = treeHeight(l, below.above());
								if (h > 0) { logBase = below.above(); logHeight = h; logD = d2; }
							}
						}
						continue;
					}
					if (b instanceof TransparentBlock || (b instanceof IronBarsBlock && b != Blocks.IRON_BARS)) glass++;
					else if (b instanceof PistonBaseBlock || b instanceof ObserverBlock || b instanceof DispenserBlock || b instanceof HopperBlock
							|| b instanceof BaseRailBlock || b instanceof RedstoneLampBlock) {
						if (d2 + dy * dy < machD) { machD = d2 + dy * dy; machine = m.immutable(); }
					}
					else if (b == Blocks.SNOW || b == Blocks.SNOW_BLOCK || b == Blocks.ICE || b == Blocks.PACKED_ICE || b == Blocks.BLUE_ICE || b == Blocks.POWDER_SNOW) cold = true;
					else if (BUILT.contains(b) || s.is(BlockTags.PLANKS)) built++;
					else if (s.is(BlockTags.BASE_STONE_OVERWORLD)) stone++;
				}
			}
		}
		var biome = l.getBiome(o);
		cold |= biome.value().coldEnoughToSnow(o);
		boolean open = biome.is(BiomeTags.IS_SAVANNA) || biome.is(BiomeTags.IS_BADLANDS) || biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS) || biome.is(Biomes.DESERT);

		// water: the nearest within 16 (eight ways, nearest first), else rain or an ocean / river biome
		boolean water = false;
		Vec3 wdir = null;
		search:
		for (int d = 2; d <= 16; d += 2) {
			for (int k = 0; k < 8; k++) {
				double a = k * Math.PI / 4;
				int x = o.getX() + (int) Math.round(Math.cos(a) * d), z = o.getZ() + (int) Math.round(Math.sin(a) * d);
				for (int dy = -1; dy <= 1; dy++) {
					m.set(x, o.getY() + dy, z);
					if (l.getFluidState(m).is(FluidTags.WATER)) { water = true; wdir = new Vec3(Math.cos(a), 0, Math.sin(a)); break search; }
				}
			}
		}
		if (!water) water = l.isRainingAt(o) || biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER);

		// flat: nine columns, three apart, within two blocks of one another
		int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
		for (int dx = -3; dx <= 3; dx += 3) for (int dz = -3; dz <= 3; dz += 3) {
			int h = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o.getX() + dx, o.getZ() + dz);
			lo = Math.min(lo, h);
			hi = Math.max(hi, h);
		}
		boolean flat = hi - lo <= 2;
		boolean cave = roof && !sky && stone >= 25;
		return new Terrain(sky, ceil, roof, roofState, logBase, logHeight, leafState, leaves, cold, water, wdir, glass, machine, built, stone, cave, open, flat);
	}

	/** Height of the log column standing on base if it is a tree (3+ logs, leaves on or beside the top log), else 0. */
	private static int treeHeight(ServerLevel l, BlockPos base) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int h = 1;
		while (h < 16) {
			m.set(base.getX(), base.getY() + h, base.getZ());
			if (!l.getBlockState(m).is(BlockTags.LOGS)) break;
			h++;
		}
		if (h < 3) return 0;
		m.set(base.getX(), base.getY() + h, base.getZ());
		if (l.getBlockState(m).is(BlockTags.LEAVES)) return h;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			m.set(base.getX() + d.getStepX(), base.getY() + h - 1, base.getZ() + d.getStepZ());
			if (l.getBlockState(m).is(BlockTags.LEAVES)) return h;
		}
		return 0;
	}

	/** Block y of the first block above e's head. */
	private static int headY(LivingEntity e) { return Mth.floor(e.getBoundingBox().maxY - 1e-4) + 1; }

	/** y of the floor under e: its own y when it stands, else the first solid top below (at most 24 down). */
	static double floorY(ServerLevel l, Entity e) {
		if (e.onGround()) return e.getY();
		BlockPos.MutableBlockPos m = e.blockPosition().mutable();
		for (int i = 0; i < 24; i++) {
			m.move(0, -1, 0);
			BlockState s = l.getBlockState(m);
			if (!s.getCollisionShape(l, m).isEmpty()) return m.getY() + s.getCollisionShape(l, m).max(Direction.Axis.Y);
		}
		return e.getY();
	}

	// ---------------------------------------------------------------- the table

	/** One strike in progress: who, where, what the ground is like, how hard. */
	static final class Ctx {
		final ServerPlayer owner;
		final LivingEntity victim;
		final ServerLevel level;
		final Terrain t;
		final float power;
		final RandomSource r;
		Ctx(ServerPlayer owner, LivingEntity victim, ServerLevel level, Terrain t, float power) {
			this.owner = owner; this.victim = victim; this.level = level; this.t = t; this.power = power; this.r = level.random;
		}
		/** Config damage for target x: halved for a player, scaled by the caster's Fate power. */
		float dmg(String key, LivingEntity x) { return v(key) * Fate.dmgMul(x) * power; }
		float dmg(String key) { return dmg(key, victim); }
	}

	private record Entry(String id, int tier, ToIntFunction<Ctx> weight, Predicate<Ctx> run) {}

	private static final List<Entry> TABLE = List.of(
			new Entry("nail", 1, c -> c.victim.onGround() && !c.victim.isInWater() ? 4 : 0, Calamity::nail),
			new Entry("wrong_step", 1, c -> !c.victim.onGround() && c.victim.getDeltaMovement().y > 0.05 ? 8 : 0, Calamity::wrongStep),
			new Entry("slip", 1, c -> 3, Calamity::slip),
			new Entry("glass_rain", 2, c -> c.t.glass() > 0 ? 6 : 2, Calamity::glassRain),
			new Entry("icicles", 2, c -> c.t.cold() || c.t.roof() ? 4 : 0, Calamity::icicles),
			new Entry("leaf_guillotine", 2, c -> c.t.leaves() >= 6 ? 4 : 0, Calamity::leafGuillotine),
			new Entry("falling_timber", 3, c -> c.t.logBase() != null ? 5 : 0, Calamity::timber),
			new Entry("structural_failure", 3, c -> c.t.roof() ? 5 : c.t.ceil() >= 12 ? 4 : 0, Calamity::structural),
			new Entry("mechanical_failure", 3, c -> c.t.machine() != null ? 5 : 0, Calamity::mechanical),
			new Entry("heart_failure", 3, c -> 1, Calamity::heart),
			new Entry("plane_crash", 4, c -> c.t.sky() ? 4 : 0, Calamity::plane),
			new Entry("meteor", 4, c -> c.t.sky() ? 3 : 0, Calamity::meteor),
			new Entry("container", 4, c -> c.t.sky() && (c.t.built() >= 6 || c.t.flat()) ? 4 : 0, Calamity::container),
			new Entry("flash_flood", 4, c -> c.t.water() ? 5 : 0, Calamity::flood),
			new Entry("tornado", 4, c -> c.t.open() || (c.t.flat() && c.t.sky()) ? 4 : 0, Calamity::tornado),
			new Entry("cave_in", 4, c -> c.t.roof() ? (c.t.cave() ? 6 : 2) : 0, Calamity::caveIn));

	/** When nothing of a tier fits (or has room): slip, glass rain, a boulder from above, a meteor. */
	private static final String[] FALLBACK = {"slip", "glass_rain", "structural_failure", "meteor"};

	/** Every manifestation id, for the demos. */
	public static List<String> ids() { return TABLE.stream().map(Entry::id).toList(); }

	private static Entry byId(String id) {
		for (Entry e : TABLE) if (e.id.equals(id)) return e;
		return null;
	}

	private static Entry choose(Ctx c, int tier) {
		int total = 0;
		int[] w = new int[TABLE.size()];
		for (int i = 0; i < w.length; i++) {
			Entry e = TABLE.get(i);
			w[i] = e.tier == tier ? Math.max(0, e.weight.applyAsInt(c)) : 0;
			total += w[i];
		}
		if (total <= 0) return null;
		int pick = c.r.nextInt(total);
		for (int i = 0; i < w.length; i++) { pick -= w[i]; if (pick < 0) return TABLE.get(i); }
		return null;
	}

	// ---------------------------------------------------------------- entry points

	/** A calamity of tier 1..4 on a pursuer, chosen by the terrain round it. False if nothing could be played. */
	public static boolean strike(ServerPlayer owner, LivingEntity victim, int tier) { return strike(owner, victim, tier, null, false); }

	/** Plays one manifestation (an id of ids()) whatever the terrain; no fallback, no chain. For the demos. */
	public static boolean force(String id, ServerPlayer owner, LivingEntity victim) { return strike(owner, victim, 1, id, false); }

	/** The ground shifts under a pursuer who jumps or lands (for Distortion). */
	public static boolean wrongStep(ServerPlayer owner, LivingEntity victim) { return strike(owner, victim, 1, "wrong_step", false); }

	private static boolean strike(ServerPlayer owner, LivingEntity victim, int tier, String forceId, boolean chain) {
		if (owner == null || victim == null || !victim.isAlive() || victim == owner || !(victim.level() instanceof ServerLevel l)
				|| !SpellDamage.canHit(owner, victim) || SpellDamage.ally(owner, victim)) return false;
		Entry forced = forceId == null ? null : byId(forceId);
		if (forceId != null && forced == null) return false;
		int tr = forced != null ? forced.tier : Mth.clamp(tier, 1, 4);
		float power = MagicState.get(owner).power(PathType.FATE) * (chain ? v("fate_cal_chain_scale") : 1f);
		Ctx c = new Ctx(owner, victim, l, scan(l, victim), power);
		Entry pick = forced != null ? forced : choose(c, tr);
		boolean grounded = victim.onGround();
		Entry ran = pick;
		boolean ok = pick != null && pick.run.test(c);
		if (!ok && forced == null) {
			Entry fb = byId(FALLBACK[tr - 1]);
			if (fb != null && fb != pick) { ran = fb; ok = fb.run.test(c); }
			if (!ok) { ran = byId("slip"); ok = slip(c); }
		}
		// tier I and II get a short camera punch for the walker (tier III and IV play a cutscene from their own code)
		if (ok && ran != null && ran.tier <= 2) punch(c, ran.id, ran.id.equals("wrong_step") && grounded ? 8 : -1);
		if (ok && forced == null && !chain && l.random.nextFloat() < v("fate_cal_chain_chance")) {
			// one smaller one follows a second later, on another pursuer near if there is one
			Scheduler.after(20, () -> {
				if (!owner.isAlive() || !victim.isAlive()) return;
				List<LivingEntity> near = new ArrayList<>();
				for (LivingEntity x : Fate.pursuers(owner, 24)) if (x != victim && x.level() == l && x.distanceToSqr(victim) < 144) near.add(x);
				LivingEntity next = near.isEmpty() ? victim : near.get(l.random.nextInt(near.size()));
				strike(owner, next, Math.max(1, tr - 1), null, true);
			});
		}
		return ok;
	}

	// ---------------------------------------------------------------- helpers

	private static void snd(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) { Fate.sound(l, at, s, vol, pitch); }

	// ---------------------------------------------------------------- cutscenes and punches (client/fate/CalamityCutscene)

	/** Ticks after the scripted scene during which the camera glides back (CalamityCutscene.OUTRO) and the walker gets no second one. */
	private static final int CUT_TAIL = 20;
	/** Game time until which a walker's cutscene is still running (the next one is skipped meanwhile). */
	private static final Map<UUID, Long> CUT_UNTIL = new HashMap<>();

	/** Whether the walker can be shown anything about this strike: here, alive, not flying the spirit. */
	private static boolean watching(Ctx c, double range) {
		ServerPlayer o = c.owner;
		return o != null && !o.hasDisconnected() && o.isAlive() && o.level() == c.level && !FateSpirit.possessed(o) && o.distanceToSqr(c.victim) <= range * range;
	}

	/**
	 * Tier III and IV: the walker who caused it gets a cutscene (never another player, never while flying the spirit or while an earlier
	 * one still runs). total is the scripted length in ticks from now; ents the main pieces' entity ids (-1: made later, the client
	 * finds a piece of `model` at pts[1]); times the manifestation's own ticks; pts the key points after the victim's feet, which
	 * the message starts with. What each manifestation sends is noted at its call.
	 */
	private static void cinema(Ctx c, String id, int model, int total, int[] ents, int[] times, Vec3... pts) {
		if (!watching(c, 96)) return;
		long now = c.level.getGameTime();
		CUT_UNTIL.values().removeIf(t -> t <= now);
		if (CUT_UNTIL.containsKey(c.owner.getUUID())) return;
		CUT_UNTIL.put(c.owner.getUUID(), now + total + CUT_TAIL);
		double[] p = new double[(pts.length + 1) * 3];
		Vec3 feet = c.victim.position();
		p[0] = feet.x; p[1] = feet.y; p[2] = feet.z;
		for (int i = 0; i < pts.length; i++) { p[i * 3 + 3] = pts[i].x; p[i * 3 + 4] = pts[i].y; p[i * 3 + 5] = pts[i].z; }
		ServerPlayNetworking.send(c.owner, new Net.CalamityCutsceneS2C(id, model, c.victim.getId(), ents, p, times, total));
	}

	/** Tier I and II: a short shake and FOV kick of the walker's camera when it lands (delay ticks from now, -1: the usual one of the id). */
	private static void punch(Ctx c, String id, int delay) {
		if (!watching(c, 40)) return;
		float s = (float) Mth.clamp(1.15 - c.owner.distanceTo(c.victim) / 40.0, 0.35, 1.0);
		if (delay < 0) delay = switch (id) { case "nail" -> 9; case "glass_rain" -> 20; case "icicles" -> 26; case "leaf_guillotine" -> 14; default -> 0; };
		ServerPlayNetworking.send(c.owner, new Net.CalamityPunchS2C(s, delay));
	}

	private static void put(ServerLevel l, ParticleOptions o, Vec3 p, int n, double sx, double sy, double sz, double speed) {
		l.sendParticles(o, p.x, p.y, p.z, n, sx, sy, sz, speed);
	}

	private static BlockParticleOption blk(BlockState s) { return new BlockParticleOption(ParticleTypes.BLOCK, s); }

	private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.75f, 0.04f, 0.09f), 1.3f);

	/** A gold flick where it ended: the path's signature. */
	private static void sign(ServerLevel l, Vec3 at) { put(l, Fate.GOLD, at, 4, 0.3, 0.2, 0.3, 0.02); }

	private static CalamityEntity make(Ctx c, int kind, int model, Vec3 start, Vec3 end, int delay, int ticks, float scale) {
		return CalamityEntity.create(c.level, kind, model, start, end, delay, ticks, scale);
	}

	/** The warning disc on the ground at (x, y, z), growing for ticks (it ends when the drop lands), with a gold ring on its rim now and then. */
	private static void shadow(Ctx c, double x, double y, double z, float radius, int ticks) {
		Vec3 at = new Vec3(x, y + 0.02, z);
		make(c, SHADOW, NONE, at, at, 0, ticks, radius).go();
		Scheduler.repeat(0, 8, Math.max(1, ticks / 8), i -> {
			Fx.ring(c.level, at, radius * (0.55 + 0.1 * i), PathType.FATE.color, 10, 0.12f, 0.0);
			return true;
		});
	}

	/** The victim if it is within r of p, and the other pursuers of the caster within r. */
	private static List<LivingEntity> reach(Ctx c, Vec3 p, double r) {
		List<LivingEntity> out = new ArrayList<>();
		LivingEntity v = c.victim;
		if (v.isAlive() && v.level() == c.level && v.getBoundingBox().distanceToSqr(p) <= r * r) out.add(v);
		for (LivingEntity x : c.level.getEntitiesOfClass(LivingEntity.class, new AABB(p, p).inflate(r + 1),
				x -> x != v && x != c.owner && x.isAlive() && x.getBoundingBox().distanceToSqr(p) <= r * r
						&& SpellDamage.canHit(c.owner, x) && !SpellDamage.ally(c.owner, x) && Fate.pursuing(c.owner, x))) out.add(x);
		return out;
	}

	/** Hurts x (config damage by key) and throws it away from `from`: push along the ground, up. */
	private static void blow(Ctx c, LivingEntity x, Vec3 from, String key, double push, double up) {
		float dmg = key == null ? 0 : c.dmg(key, x);
		if (dmg > 0) SpellDamage.hurt(x, c.owner, c.owner, PathType.FATE, dmg);
		if (!x.isAlive() || (push == 0 && up == 0)) return;
		Vec3 d = x.position().subtract(from);
		d = new Vec3(d.x, 0, d.z);
		d = d.lengthSqr() < 1e-4 ? Vec3.ZERO : d.normalize();
		double res = 1 - x.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		x.setDeltaMovement(d.x * push * res, up * res, d.z * push * res);
		x.hurtMarked = true;
	}

	private static void slow(LivingEntity x, int ticks, int amp) {
		x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, amp, false, false, true));
	}

	/** Pieces thrown out of a blast: n of the model fly in arcs to the ground and lie there a moment. */
	private static void debris(Ctx c, Vec3 at, double floor, int model, int n, float scale, double reachOut) {
		RandomSource r = c.r;
		for (int i = 0; i < n; i++) {
			double a = r.nextDouble() * Mth.TWO_PI, d = 1.2 + r.nextDouble() * reachOut;
			Vec3 end = new Vec3(at.x + Math.cos(a) * d, floor + BELOW[model] * scale, at.z + Math.sin(a) * d);
			make(c, ARC, model, at, end, 0, 10 + r.nextInt(6), scale).arc(1.2 + r.nextDouble() * 1.6).faceMotion(false).rot(r.nextFloat() * 360, 0)
					.spin(20 + r.nextFloat() * 20).linger(8).go();
		}
	}

	private static double fallTicks(double h) { return Mth.clamp(Math.round(Math.sqrt(Math.max(h, 0.5)) * 2.6), 5, 16); }

	// ---------------------------------------------------------------- tier I

	/** A nail comes up under the foot: a crack of the ground first, then the point: it stops and limps. */
	static boolean nail(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		Vec3 f = e.position();
		BlockState under = l.getBlockState(BlockPos.containing(f.x, f.y - 0.2, f.z));
		if (under.isAir()) under = Blocks.DIRT.defaultBlockState();
		snd(l, f, SoundEvents.GRAVEL_BREAK, 0.6f, 1.5f);
		put(l, blk(under), f.add(0, 0.1, 0), 6, 0.15, 0.05, 0.15, 0.05);
		make(c, RISE, NAIL, f.add(0, -0.5, 0), f.add(0, 0.12, 0), 6, 3, 2.2f).rot(c.r.nextFloat() * 360, 0)
				.path(p -> e.position().add(0, Mth.lerp(1 - (1 - p) * (1 - p), -0.5, 0.12), 0)).linger(14)
				.onEnd(n -> {
					if (!e.isAlive()) return;
					Vec3 q = e.position();
					blow(c, e, q, "fate_cal_nail_damage", 0, 0);
					e.setDeltaMovement(0, Math.min(e.getDeltaMovement().y, 0), 0);
					e.hurtMarked = true;
					slow(e, 30, 1);
					snd(l, q, SoundEvents.ANVIL_LAND, 0.5f, 1.9f);
					put(l, ParticleTypes.CRIT, q.add(0, 0.2, 0), 8, 0.2, 0.1, 0.2, 0.25);
					sign(l, q.add(0, 0.2, 0));
				}).go();
		return true;
	}

	/** The ground shifts under a foot that is about to land: it drops, the creature goes down hard and limps. */
	static boolean wrongStep(Ctx c) {
		LivingEntity e = c.victim;
		if (e.onGround()) {
			// forced on a standing one: it hops first, as if it had jumped
			Vec3 vel = e.getDeltaMovement();
			e.setDeltaMovement(vel.x, 0.42, vel.z);
			e.hurtMarked = true;
			Scheduler.after(7, () -> { if (e.isAlive()) shift(c); });
		} else shift(c);
		return true;
	}

	private static void shift(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		double fy = floorY(l, e);
		Vec3 f = new Vec3(e.getX(), fy, e.getZ());
		BlockState under = l.getBlockState(BlockPos.containing(f.x, fy - 0.2, f.z));
		if (under.isAir()) under = Blocks.DIRT.defaultBlockState();
		snd(l, f, under.getSoundType().getBreakSound(), 1f, 0.6f);
		snd(l, f, SoundEvents.PLAYER_BIG_FALL, 0.7f, 0.9f);
		put(l, blk(under), f.add(0, 0.1, 0), 18, 0.5, 0.05, 0.5, 0.12);
		put(l, ParticleTypes.CLOUD, f.add(0, 0.1, 0), 5, 0.4, 0.05, 0.4, 0.02);
		Vec3 vel = e.getDeltaMovement();
		blow(c, e, f, "fate_cal_wrongstep_damage", 0, 0);
		e.setDeltaMovement(vel.x * 0.2, -1.0, vel.z * 0.2);
		e.hurtMarked = true;
		slow(e, ti("fate_cal_wrongstep_ticks"), 2);
		sign(l, f.add(0, 0.2, 0));
	}

	static boolean slip(Ctx c) {
		Fate.slip(c.owner, c.victim, c.dmg("fate_slip_damage"), ti("fate_slip_ticks"), 1, v("fate_slip_push"));
		return true;
	}

	// ---------------------------------------------------------------- tier II

	/** Glass shards appear five blocks up, then come down one by one. */
	static boolean glassRain(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		double h = Math.min(5.0, c.t.ceil() - 0.4);
		if (h < 2.4) return false;
		int n = Mth.clamp(ti("fate_cal_glass_shards") + r.nextInt(7) - 3, 3, 24);
		Vec3 top = e.position().add(0, e.getBbHeight() + h, 0);
		snd(l, top, SoundEvents.GLASS_BREAK, 0.4f, 1.9f);
		snd(l, top, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.4f);
		put(l, ParticleTypes.END_ROD, top, 6, 1.2, 0.3, 1.2, 0.01);
		BlockParticleOption glass = blk(Blocks.GLASS.defaultBlockState());
		for (int i = 0; i < n; i++) {
			Vec3 at = top.add((r.nextDouble() - 0.5) * 2.8, (r.nextDouble() - 0.5) * 0.8, (r.nextDouble() - 0.5) * 2.8);
			Vec3 jit = new Vec3((r.nextDouble() - 0.5) * 0.5, (r.nextDouble() - 0.5) * 0.6, (r.nextDouble() - 0.5) * 0.5);
			make(c, FALL, SHARD, at, Fate.mid(e), 14 + i * 3, 6, 2.6f).grow(6).rot(r.nextFloat() * 360, 0).track(e, 2, jit)
					.onEnd(s -> {
						Vec3 q = s.position();
						if (e.isAlive() && e.getBoundingBox().inflate(0.25).contains(q)) blow(c, e, q, "fate_cal_glass_damage", 0, 0);
						snd(l, q, SoundEvents.GLASS_BREAK, 0.35f, 1.2f + r.nextFloat() * 0.6f);
						put(l, glass, q, 5, 0.1, 0.1, 0.1, 0.06);
						put(l, ParticleTypes.CRIT, q, 2, 0.1, 0.1, 0.1, 0.1);
					}).go();
		}
		return true;
	}

	/** Icicles form above (cold air, or a roof to hang from) and drop one after another, 0.4 s apart. */
	static boolean icicles(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		double h = Math.min(3.8, c.t.ceil() - 0.5);
		if (h < 2.4) return false;
		int n = Mth.clamp(ti("fate_cal_icicle_count") + r.nextInt(3) - 1, 3, 8), every = Math.max(2, ti("fate_cal_icicle_interval_ticks"));
		Vec3 top = e.position().add(0, e.getBbHeight() + h, 0);
		snd(l, top, SoundEvents.GLASS_PLACE, 0.6f, 1.7f);
		snd(l, top, SoundEvents.POWDER_SNOW_PLACE, 0.7f, 1.2f);
		BlockParticleOption ice = blk(Blocks.ICE.defaultBlockState());
		for (int i = 0; i < n; i++) {
			double a = i * Mth.TWO_PI / n + r.nextDouble() * 0.5, rad = 0.8 + r.nextDouble() * 0.8;
			Vec3 at = top.add(Math.cos(a) * rad, -r.nextDouble() * 0.4, Math.sin(a) * rad);
			put(l, ParticleTypes.SNOWFLAKE, at, 5, 0.15, 0.25, 0.15, 0.01);
			make(c, FALL, ICICLE, at, Fate.mid(e), 20 + i * every, 6, 2.8f).grow(14).rot(r.nextFloat() * 360, 0).track(e, 2, Vec3.ZERO)
					.onEnd(s -> {
						Vec3 q = s.position();
						if (e.isAlive() && e.getBoundingBox().inflate(0.3).contains(q)) {
							blow(c, e, q, "fate_cal_icicle_damage", 0, 0);
							e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 40, e.getTicksFrozen() + 60));
							slow(e, 30, 0);
						}
						snd(l, q, SoundEvents.GLASS_BREAK, 0.6f, 1.3f);
						put(l, ParticleTypes.SNOWFLAKE, q, 10, 0.25, 0.25, 0.25, 0.08);
						put(l, ice, q, 8, 0.2, 0.2, 0.2, 0.08);
					}).go();
		}
		return true;
	}

	/** A vortex of leaves round the creature cuts in, faster and faster. */
	static boolean leafGuillotine(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		int n = Mth.clamp(ti("fate_cal_leaf_count"), 4, 16), dur = Math.max(20, ti("fate_cal_leaf_ticks"));
		snd(l, e.position(), SoundEvents.GRASS_BREAK, 0.8f, 0.6f);
		put(l, ParticleTypes.COMPOSTER, Fate.mid(e), 10, 1.2, 0.8, 1.2, 0.02);
		for (int i = 0; i < n; i++) {
			double a0 = i * Mth.TWO_PI / n, yo = 0.15 + (i % 4) * e.getBbHeight() * 0.22;
			float tilt = 20 + r.nextFloat() * 30;
			make(c, STATIC, LEAF, e.position(), e.position(), 0, dur, 3.0f).grow(8).faceMotion(true)
					.path(p -> {
						double rad = Mth.lerp(Math.pow(p, 1.5), 2.4, 0.5);
						double ang = a0 + Mth.TWO_PI * (1.2 * p + 5.0 * p * p);
						return e.position().add(Math.cos(ang) * rad, yo + Math.sin(ang * 1.3 + tilt) * 0.15, Math.sin(ang) * rad);
					}).go();
		}
		// the cuts: nine ticks apart at first, then closer and closer
		int t = 14, gap = 9;
		while (t < dur) {
			int when = t;
			Scheduler.after(when, () -> {
				if (!e.isAlive()) return;
				Vec3 m = Fate.mid(e);
				blow(c, e, m, "fate_cal_leaf_damage", 0, 0);
				put(l, RED, m, 8, 0.3, 0.4, 0.3, 0.02);
				put(l, ParticleTypes.DAMAGE_INDICATOR, m, 3, 0.25, 0.3, 0.25, 0.1);
				snd(l, m, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.1f + 0.5f * when / dur);
				snd(l, m, SoundEvents.GRASS_BREAK, 0.5f, 1.5f);
			});
			t += gap;
			gap = Math.max(2, gap - 1);
		}
		return true;
	}

	// ---------------------------------------------------------------- tier III

	/** A tree creaks, a trunk comes up out of its place and falls flat across the creature. */
	static boolean timber(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		BlockPos tree = c.t.logBase();
		Vec3 pivot, dir;
		double len;
		boolean atTree = false;
		if (tree != null) {
			Vec3 foot = Vec3.atBottomCenterOf(tree);
			Vec3 to = new Vec3(e.getX() - foot.x, 0, e.getZ() - foot.z);
			double d = to.length();
			dir = d < 0.5 ? new Vec3(1, 0, 0) : to.scale(1 / d);
			len = Mth.clamp(d + 1.3, 3.2, 7.0);
			// the tree itself if it is near enough to reach, else a trunk's length short of the creature on the tree's side
			atTree = d + 1.3 <= len + 1e-6;
			pivot = atTree ? foot : new Vec3(e.getX(), foot.y, e.getZ()).subtract(dir.scale(len - 1.3));
		} else {
			double a = r.nextDouble() * Mth.TWO_PI;
			dir = new Vec3(Math.cos(a), 0, Math.sin(a));
			len = 4.5;
			pivot = new Vec3(e.getX(), floorY(l, e), e.getZ()).subtract(dir.scale(3.2));
		}
		if (!atTree) {
			BlockPos gp = com.maxi.magic.Targeting.ground(l, pivot.x, e.getY(), pivot.z);
			pivot = new Vec3(pivot.x, gp != null ? gp.getY() + 1 : floorY(l, e), pivot.z);
		}
		final Vec3 base = pivot, fall = dir;
		final double length = len;
		float yaw = (float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
		float sc = (float) (len / 2.9);
		int wind = 24, drop = 12;
		BlockState leaf = c.t.leafState() != null ? c.t.leafState() : Blocks.OAK_LEAVES.defaultBlockState();
		BlockState log = Blocks.OAK_LOG.defaultBlockState();
		Vec3 crown = base.add(0, Math.max(3, tree == null ? 3 : c.t.logHeight()), 0);
		// the creaks: low, slow, louder; leaves shake loose at the crown
		for (int i = 0; i < 4; i++) {
			int k = i;
			Scheduler.after(1 + i * 6, () -> {
				snd(l, base.add(0, 1, 0), SoundEvents.WOOD_BREAK, 0.9f, 0.5f + 0.08f * k);
				snd(l, crown, SoundEvents.WOOD_BREAK, 0.6f, 0.45f + 0.08f * k);
				put(l, blk(leaf), crown, 6 + k * 2, 0.8, 0.4, 0.8, 0.05);
			});
		}
		CalamityEntity trunk = make(c, TOPPLE, TRUNK, base, base, wind, drop, sc).grow(6).rot(yaw, 0).linger(40)
				.onEnd(t -> {
					Vec3 b = base, tip = b.add(fall.scale(length));
					snd(l, tip, SoundEvents.WOOD_BREAK, 1.2f, 0.5f);
					snd(l, tip, SoundEvents.WOOD_FALL, 1.2f, 0.5f);
					snd(l, tip, SoundEvents.PLAYER_BIG_FALL, 0.8f, 0.6f);
					for (int i = 0; i <= 6; i++) {
						Vec3 q = b.add(fall.scale(length * i / 6.0));
						put(l, blk(log), q.add(0, 0.3, 0), 3, 0.3, 0.1, 0.3, 0.08);
						put(l, ParticleTypes.CLOUD, q.add(0, 0.1, 0), 1, 0.3, 0.05, 0.3, 0.03);
					}
					put(l, blk(leaf), tip.add(0, 0.6, 0), 24, 0.9, 0.4, 0.9, 0.12);
					sign(l, tip.add(0, 0.4, 0));
					// everyone it lies across: the creature and the other pursuers near
					AABB box = new AABB(b, tip).inflate(2.5, 3, 2.5);
					List<LivingEntity> hit = new ArrayList<>();
					if (e.isAlive() && e.level() == l) hit.add(e);
					for (LivingEntity x : l.getEntitiesOfClass(LivingEntity.class, box, x -> x != e && x != c.owner && x.isAlive() && SpellDamage.canHit(c.owner, x)
							&& !SpellDamage.ally(c.owner, x) && Fate.pursuing(c.owner, x))) hit.add(x);
					for (LivingEntity x : hit) {
						if (segDist(x.getX(), x.getZ(), b, tip) > 1.2 + x.getBbWidth() * 0.5 || x.getY() > b.y + 3 || x.getY() < b.y - 2) continue;
						blow(c, x, b, "fate_cal_timber_damage", v("fate_cal_timber_push"), 0.35);
						slow(x, 30, 1);
					}
				}).go();
		// cutscene: ents {trunk}; pts: base, tip, crown; times {wind, drop}
		cinema(c, "falling_timber", TRUNK, wind + drop + 34, new int[]{trunk.getId()}, new int[]{wind, drop}, base, base.add(fall.scale(length)), crown);
		return true;
	}

	/** Horizontal distance from (px, pz) to the segment a-b. */
	private static double segDist(double px, double pz, Vec3 a, Vec3 b) {
		double dx = b.x - a.x, dz = b.z - a.z, l2 = dx * dx + dz * dz;
		double t = l2 < 1e-9 ? 0 : Mth.clamp(((px - a.x) * dx + (pz - a.z) * dz) / l2, 0, 1);
		return Math.hypot(px - (a.x + dx * t), pz - (a.z + dz * t));
	}

	/**
	 * A ring of shadow on the ground, then a beam (built roof) or a boulder comes down: from the roof it hung from, or from 20
	 * blocks up under open sky. It can be dodged.
	 */
	static boolean structural(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		boolean roof = c.t.roof();
		int model = roof && c.t.built() >= 6 ? BEAM : BOULDER;
		float sc = model == BEAM ? 1.7f : 2.4f;
		double below = BELOW[model] * sc, fy = floorY(l, e);
		double free = roof ? c.t.ceil() : Math.min(20, c.t.ceil() - 1);
		double startY = headY(e) + free - below - 0.05, endY = fy + below;
		double h = startY - endY;
		if (h < 2.5) return false;
		int warn = Math.max(8, ti("fate_cal_structural_warn_ticks")), fall = (int) fallTicks(h);
		double x = e.getX(), z = e.getZ();
		float radius = model == BEAM ? 1.9f : 1.7f;
		Vec3 from = new Vec3(x, startY, z), to = new Vec3(x, endY, z);
		shadow(c, x, fy, z, radius, warn + fall);
		BlockState chips = model == BEAM ? Blocks.IRON_BLOCK.defaultBlockState() : c.t.cave() && c.t.roofState() != null ? c.t.roofState() : Blocks.STONE.defaultBlockState();
		if (roof) {
			// it hangs from the roof and works loose
			for (int i = 0; i < 3; i++) {
				Scheduler.after(2 + i * 6, () -> {
					snd(l, from, model == BEAM ? SoundEvents.CHAIN_BREAK : SoundEvents.STONE_BREAK, 0.7f, 0.5f);
					put(l, new BlockParticleOption(ParticleTypes.FALLING_DUST, chips), from.add(0, below + 0.3, 0), 6, 0.6, 0.1, 0.6, 0.02);
				});
			}
		} else {
			snd(l, new Vec3(x, fy, z), SoundEvents.AMBIENT_CAVE.value(), 0.8f, 0.6f);
			Scheduler.after(warn / 2, () -> snd(l, new Vec3(x, fy, z), SoundEvents.ELYTRA_FLYING, 0.6f, 0.5f));
		}
		Consumer<CalamityEntity> land = s -> {
			Vec3 q = new Vec3(x, fy, z);
			for (LivingEntity v : reach(c, q, radius)) blow(c, v, q, "fate_cal_structural_damage", 0.7, 0.3);
			snd(l, q, model == BEAM ? SoundEvents.ANVIL_LAND : SoundEvents.STONE_BREAK, 1.1f, 0.6f);
			snd(l, q, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.3f);
			put(l, blk(chips), q.add(0, 0.3, 0), 26, radius * 0.4, 0.2, radius * 0.4, 0.15);
			put(l, ParticleTypes.POOF, q.add(0, 0.2, 0), 10, radius * 0.4, 0.1, radius * 0.4, 0.05);
			sign(l, q.add(0, 0.5, 0));
		};
		// from the roof it hangs there and waits out the warning; from the sky it appears when it starts to fall
		CalamityEntity piece = null;
		if (roof) piece = make(c, FALL, model, from, to, warn, fall, sc).grow(8).rot(r.nextFloat() * 360, 0).linger(30).onEnd(land).go();
		else Scheduler.after(warn, () -> make(c, FALL, model, from, to, 0, fall, sc).rot(r.nextFloat() * 360, 0).linger(30).onEnd(land).go());
		// cutscene: ents {piece, or -1 under open sky}; pts: from, floor under it; times {warn, fall}
		cinema(c, "structural_failure", model, warn + fall + 34, new int[]{piece != null ? piece.getId() : -1}, new int[]{warn, fall}, from, new Vec3(x, fy, z));
		return true;
	}

	/** The machine nearby sparks, jams, and throws gears at the creature. */
	static boolean mechanical(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		BlockPos mp = c.t.machine();
		Vec3 from;
		if (mp != null) from = Vec3.atCenterOf(mp);
		else {
			double a = r.nextDouble() * Mth.TWO_PI;
			from = e.position().add(Math.cos(a) * 4, 1.0, Math.sin(a) * 4);
		}
		final Vec3 src = from;
		int n = Mth.clamp(ti("fate_cal_gear_count") + r.nextInt(3) - 1, 2, 8), wind = 14;
		// wind-up: it grinds, sparks, smokes
		snd(l, src, SoundEvents.PISTON_EXTEND, 0.8f, 0.6f);
		snd(l, src, SoundEvents.DISPENSER_FAIL, 0.8f, 0.7f);
		Scheduler.repeat(0, 3, 5, i -> {
			put(l, ParticleTypes.ELECTRIC_SPARK, src, 8, 0.3, 0.3, 0.3, 0.3);
			put(l, ParticleTypes.LARGE_SMOKE, src.add(0, 0.4, 0), 2, 0.2, 0.1, 0.2, 0.02);
			snd(l, src, SoundEvents.LEVER_CLICK, 0.6f, 0.6f + 0.15f * i);
			return true;
		});
		for (int i = 0; i < n; i++) {
			Scheduler.after(wind + i * 4, () -> {
				if (!e.isAlive() || e.level() != l) return;
				double dist = src.distanceTo(Fate.mid(e));
				int fly = (int) Mth.clamp(dist / 1.3, 7, 22);
				snd(l, src, SoundEvents.ANVIL_HIT, 0.5f, 1.6f);
				put(l, ParticleTypes.ELECTRIC_SPARK, src, 6, 0.2, 0.2, 0.2, 0.2);
				make(c, LINE, GEAR, src, Fate.mid(e), 0, fly, 2.2f).track(e, 3, new Vec3((r.nextDouble() - 0.5) * 0.4, (r.nextDouble() - 0.5) * 0.4, (r.nextDouble() - 0.5) * 0.4))
						.onEnd(g -> {
							Vec3 q = g.position();
							if (e.isAlive() && e.getBoundingBox().inflate(0.3).contains(q)) blow(c, e, q, "fate_cal_gear_damage", 0, 0);
							snd(l, q, SoundEvents.ANVIL_HIT, 0.6f, 1.4f);
							put(l, ParticleTypes.ELECTRIC_SPARK, q, 8, 0.2, 0.2, 0.2, 0.25);
							put(l, new ItemParticleOption(ParticleTypes.ITEM, Items.IRON_NUGGET.getDefaultInstance()), q, 5, 0.2, 0.2, 0.2, 0.12);
						}).go();
			});
		}
		// cutscene: no ents (the gears are made one by one); pts: machine, chest; times {wind, gears, gap, flight of the first}
		int fly0 = (int) Mth.clamp(src.distanceTo(Fate.mid(e)) / 1.3, 7, 22);
		cinema(c, "mechanical_failure", GEAR, wind + (n - 1) * 4 + fly0 + 24, new int[0], new int[]{wind, n, 4, fly0}, src, Fate.mid(e));
		return true;
	}

	/** Rare: a heartbeat that slows, a heart in front of the chest that beats, stalls and bursts. A player goes dark. */
	static boolean heart(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		int dur = Math.max(30, ti("fate_cal_heart_ticks"));
		// the beats slow down: gaps 7, 8, 10, 13, 16 ... of the 80 ticks, then a held breath
		int[] beats = {0, 7, 15, 25, 38, 54};
		for (int i = 0; i < beats.length; i++) {
			int k = i, at = (int) (beats[i] * dur / 80.0);
			Scheduler.after(Math.max(1, at), () -> {
				if (!e.isAlive()) return;
				Vec3 m = Fate.mid(e);
				snd(l, m, SoundEvents.WARDEN_HEARTBEAT, 1.1f, 1.1f - 0.1f * k);
				put(l, ParticleTypes.DAMAGE_INDICATOR, m.add(0, 0.2, 0), 2, 0.2, 0.1, 0.2, 0.05);
			});
		}
		slow(e, dur + 10, 0);
		CalamityEntity heart = make(c, STATIC, HEART, e.position(), e.position(), 0, dur, 1.8f).grow(6).linger(14)
				.path(p -> {
					float y = e.yBodyRot * Mth.DEG_TO_RAD;
					return e.position().add(0, e.getBbHeight() * 0.68, 0).add(-Mth.sin(y) * (e.getBbWidth() * 0.5 + 0.35), 0, Mth.cos(y) * (e.getBbWidth() * 0.5 + 0.35));
				})
				.onTick(h -> h.setYRot(e.yBodyRot))
				.onEnd(h -> {
					if (!e.isAlive()) return;
					Vec3 m = Fate.mid(e), at = h.position();
					blow(c, e, m, "fate_cal_heart_damage", 0, 0);
					if (e instanceof net.minecraft.world.entity.player.Player) e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false, true));
					snd(l, at, SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.5f);
					snd(l, at, SoundEvents.HONEY_BLOCK_BREAK, 1f, 0.6f);
					put(l, RED, at, 30, 0.35, 0.35, 0.35, 0.05);
					put(l, blk(Blocks.REDSTONE_BLOCK.defaultBlockState()), at, 14, 0.3, 0.3, 0.3, 0.15);
					put(l, ParticleTypes.DAMAGE_INDICATOR, at, 8, 0.4, 0.4, 0.4, 0.2);
					sign(l, at);
				}).go();
		// cutscene: ents {heart}; pts: the chest; times {dur} (the burst)
		cinema(c, "heart_failure", HEART, dur + 32, new int[]{heart.getId()}, new int[]{dur}, e.position().add(0, e.getBbHeight() * 0.68, 0));
		return true;
	}

	// ---------------------------------------------------------------- tier IV

	/** A dot far off in the sky, a propeller plane flies in and crashes into the creature. No block is touched. */
	static boolean plane(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		Vec3 target = Fate.mid(e);
		double a = r.nextDouble() * Mth.TWO_PI;
		Vec3 start = target.add(Math.cos(a) * 40, 25, Math.sin(a) * 40);
		int dur = 46;
		double fy = floorY(l, e);
		snd(l, target.add(Math.cos(a) * 8, 6, Math.sin(a) * 8), SoundEvents.PHANTOM_SWOOP, 2.5f, 1.7f);
		CalamityEntity plane = make(c, LINE, PLANE, start, target, 0, dur, 2.4f).ease(1.5).track(e, 8, Vec3.ZERO)
				.onTick(pl -> {
					// the engine: a buzz that climbs as it comes
					if (pl.tickCount % 5 == 0) snd(l, pl.position(), SoundEvents.BEE_LOOP, 2.5f, 0.5f + 0.9f * pl.progress(0));
				})
				.onEnd(pl -> {
					Vec3 q = pl.position();
					for (LivingEntity v : reach(c, q, v("fate_cal_plane_radius"))) blow(c, v, q, "fate_cal_plane_damage", 1.1, 0.5);
					snd(l, q, SoundEvents.GENERIC_EXPLODE.value(), 1.3f, 0.9f);
					snd(l, q, SoundEvents.IRON_GOLEM_DAMAGE, 1f, 0.6f);
					put(l, ParticleTypes.EXPLOSION_EMITTER, q, 1, 0, 0, 0, 0);
					put(l, ParticleTypes.EXPLOSION, q, 6, 1.0, 0.6, 1.0, 0.05);
					put(l, ParticleTypes.FLAME, q, 28, 0.9, 0.6, 0.9, 0.12);
					put(l, ParticleTypes.LARGE_SMOKE, q, 16, 0.8, 0.6, 0.8, 0.05);
					put(l, ParticleTypes.LAVA, q, 8, 0.5, 0.4, 0.5, 0.0);
					put(l, new ItemParticleOption(ParticleTypes.ITEM, Items.IRON_NUGGET.getDefaultInstance()), q, 14, 0.5, 0.5, 0.5, 0.25);
					sign(l, q);
					debris(c, q, fy, GEAR, 4, 1.2f, 2.5);
					debris(c, q, fy, SHARD, 3, 1.6f, 2.5);
					Vec3 fire = new Vec3(q.x, fy + 0.2, q.z);
					Scheduler.repeat(2, 4, 8, i -> {
						put(l, ParticleTypes.FLAME, fire, 5, 0.5, 0.2, 0.5, 0.02);
						put(l, ParticleTypes.LARGE_SMOKE, fire.add(0, 0.3, 0), 2, 0.4, 0.2, 0.4, 0.03);
						return true;
					});
				}).go();
		// cutscene: ents {plane}; pts: where it comes from, the chest it is aimed at, the floor under it; times {flight}
		cinema(c, "plane_crash", PLANE, dur + 32, new int[]{plane.getId()}, new int[]{dur}, start, target, new Vec3(e.getX(), fy, e.getZ()));
		return true;
	}

	/** A dot high up grows into a burning rock; it slams into the ground where the victim stands, with a ring of dust and flame, and lies there half sunk, cooling. */
	static boolean meteor(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		final float sc = 3.2f;
		double fy = floorY(l, e);
		// it ends half sunk into the floor under the victim's feet (and follows the feet until the last moment)
		Vec3 sink = new Vec3(0, BELOW[METEOR] * sc * 0.45, 0);
		Vec3 target = new Vec3(e.getX(), fy, e.getZ()).add(sink);
		double a = r.nextDouble() * Mth.TWO_PI;
		Vec3 start = target.add(Math.cos(a) * 18, 44, Math.sin(a) * 18);
		BlockState ground = l.getBlockState(BlockPos.containing(e.getX(), fy - 0.3, e.getZ()));
		if (ground.isAir()) ground = Blocks.STONE.defaultBlockState();
		final BlockState chips = ground;
		snd(l, target.add(Math.cos(a) * 6, 14, Math.sin(a) * 6), SoundEvents.GHAST_SHOOT, 2f, 0.5f);
		CalamityEntity rock = make(c, LINE, METEOR, start, target, 0, 32, sc).ease(1.7).trackFeet(e, 4, sink).linger(70)
				.onTick(m -> {
					if (m.tickCount % 4 == 0) snd(l, m.position(), SoundEvents.FIRE_AMBIENT, 2f, 0.6f);
				})
				.onEnd(m -> {
					Vec3 q = m.position();
					Vec3 g = new Vec3(q.x, fy, q.z);
					for (LivingEntity v : reach(c, g.add(0, 0.6, 0), v("fate_cal_meteor_radius"))) blow(c, v, g, "fate_cal_meteor_damage", 1.3, 0.6);
					snd(l, q, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, 0.8f);
					snd(l, q, SoundEvents.ANVIL_LAND, 1f, 0.5f);
					snd(l, q, SoundEvents.FIRECHARGE_USE, 1f, 0.7f);
					put(l, ParticleTypes.EXPLOSION_EMITTER, g.add(0, 0.5, 0), 1, 0, 0, 0, 0);
					put(l, ParticleTypes.FLAME, g.add(0, 0.6, 0), 40, 1.0, 0.6, 1.0, 0.18);
					put(l, ParticleTypes.LAVA, g.add(0, 0.6, 0), 14, 0.6, 0.4, 0.6, 0.0);
					put(l, ParticleTypes.LARGE_SMOKE, g.add(0, 0.8, 0), 18, 1.0, 0.6, 1.0, 0.06);
					// the crater's dust ring runs outward along the ground
					for (int i = 0; i < 32; i++) {
						double ang = i * Mth.TWO_PI / 32;
						Vec3 dir = new Vec3(Math.cos(ang), 0, Math.sin(ang));
						Fx.moving(l, blk(chips), g.add(dir.scale(1.2)).add(0, 0.15, 0), dir.scale(0.5).add(0, 0.05, 0));
					}
					put(l, blk(chips), g.add(0, 0.3, 0), 30, 1.0, 0.3, 1.0, 0.3);
					// glowing chips of it fly out and lie round the crater
					debris(c, g.add(0, 0.6, 0), fy, METEOR, 5, 0.7f, 2.6);
					sign(l, q);
					// it smoulders where it lies: a column of smoke and a few licks of flame while it cools
					Scheduler.repeat(2, 4, 16, i -> {
						put(l, ParticleTypes.CAMPFIRE_COSY_SMOKE, g.add(0, 1.0, 0), 1, 0.4, 0.1, 0.4, 0.01);
						if (i < 8) put(l, ParticleTypes.FLAME, g.add(0, 0.6, 0), 3, 0.7, 0.2, 0.7, 0.02);
						put(l, ParticleTypes.SMOKE, g.add(0, 0.9, 0), 2, 0.5, 0.2, 0.5, 0.02);
						return true;
					});
				}).go();
		// cutscene: ents {rock}; pts: where it comes from, where it strikes, the floor under it; times {flight}
		cinema(c, "meteor", METEOR, 32 + 36, new int[]{rock.getId()}, new int[]{32}, start, target, new Vec3(e.getX(), fy, e.getZ()));
		return true;
	}

	/** A shadow grows on the ground, chains clank, then a shipping container slams down. */
	static boolean container(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		float sc = 1.7f;
		double below = BELOW[CONTAINER] * sc, fy = floorY(l, e);
		double free = Math.min(24, c.t.ceil() - 1);
		double startY = headY(e) + free - below, endY = fy + below;
		double h = startY - endY;
		if (h < 4) return false;
		int warn = Math.max(14, ti("fate_cal_container_warn_ticks")), fall = (int) fallTicks(h);
		double x = e.getX(), z = e.getZ();
		float radius = 2.6f;
		float yaw = r.nextFloat() * 360;
		Vec3 ground = new Vec3(x, fy, z);
		shadow(c, x, fy, z, radius, warn + fall);
		Scheduler.repeat(0, 6, Math.max(1, warn / 6), i -> {
			snd(l, ground.add(0, 8, 0), SoundEvents.CHAIN_PLACE, 1.2f, 0.5f + 0.05f * i);
			return true;
		});
		Scheduler.after(Math.max(1, warn - 4), () -> snd(l, ground.add(0, 4, 0), SoundEvents.ELYTRA_FLYING, 0.9f, 0.5f));
		BlockState paint = Blocks.RED_TERRACOTTA.defaultBlockState();
		Scheduler.after(warn, () -> make(c, FALL, CONTAINER, new Vec3(x, startY, z), new Vec3(x, endY, z), 0, fall, sc).rot(yaw, 0).linger(60)
				.onEnd(s -> {
					Vec3 q = ground;
					for (LivingEntity v : reach(c, q, v("fate_cal_container_radius"))) blow(c, v, q, "fate_cal_container_damage", 1.1, 0.4);
					snd(l, q, SoundEvents.ANVIL_LAND, 1.3f, 0.5f);
					snd(l, q, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 0.7f);
					snd(l, q, SoundEvents.IRON_GOLEM_DAMAGE, 1f, 0.5f);
					put(l, blk(paint), q.add(0, 0.4, 0), 30, 1.5, 0.3, 1.5, 0.18);
					put(l, ParticleTypes.POOF, q.add(0, 0.3, 0), 12, 1.4, 0.1, 1.4, 0.05);
					put(l, ParticleTypes.CRIT, q.add(0, 0.5, 0), 14, 1.0, 0.3, 1.0, 0.4);
					for (int i = 0; i < 20; i++) {
						double ang = i * Mth.TWO_PI / 20;
						Vec3 dir = new Vec3(Math.cos(ang), 0, Math.sin(ang));
						Fx.moving(l, ParticleTypes.CLOUD, q.add(dir.scale(1.2)).add(0, 0.15, 0), dir.scale(0.35));
					}
					sign(l, q.add(0, 0.6, 0));
				}).go());
		// cutscene: ents {-1: the container is made when the warning is over}; pts: where it falls from, the floor; times {warn, fall}
		cinema(c, "container", CONTAINER, warn + fall + 36, new int[]{-1}, new int[]{warn, fall}, new Vec3(x, startY, z), ground);
		return true;
	}

	/** A wall of water rushes in from the nearest water side and sweeps the creature away, boulders in it. */
	static boolean flood(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		Vec3 w = c.t.waterDir();
		if (w == null) {
			double a = r.nextDouble() * Mth.TWO_PI;
			w = new Vec3(Math.cos(a), 0, Math.sin(a));
		}
		float sc = 2.2f;
		double y = floorY(l, e) + BELOW[WAVE] * sc + 0.05;
		Vec3 here = new Vec3(e.getX(), y, e.getZ());
		Vec3 start = here.add(w.scale(20)), end = here.subtract(w.scale(8));
		Vec3 dir = end.subtract(start).normalize();
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		int dur = 34;
		List<LivingEntity> targets = reach(c, e.position(), 9);
		Set<Integer> swept = new HashSet<>();
		snd(l, here.add(w.scale(10)), SoundEvents.GENERIC_SPLASH, 2f, 0.5f);
		snd(l, here.add(w.scale(6)), SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 2f, 0.6f);
		// boulders ride in it
		for (int i = 0; i < 3; i++) {
			Vec3 off = side.scale((i - 1) * 1.6).add(0, 0.2 + 0.2 * i, 0).add(dir.scale(-0.6 * i));
			make(c, LINE, BOULDER, start.add(off), end.add(off), 0, dur, 1.1f).faceMotion(false).spin(10).go();
		}
		CalamityEntity wave = make(c, LINE, WAVE, start, end, 0, dur, sc)
				.onTick(wv -> {
					if (wv.tickCount % 4 == 0) snd(l, wv.position(), SoundEvents.GENERIC_SPLASH, 1.2f, 0.6f);
					for (LivingEntity x : targets) {
						if (!x.isAlive() || swept.contains(x.getId())) continue;
						Vec3 rel = x.position().add(0, x.getBbHeight() * 0.5, 0).subtract(wv.position());
						if (Math.abs(rel.dot(dir)) > 2.2 || Math.abs(rel.dot(side)) > 3.6 || Math.abs(rel.y) > 3) continue;
						swept.add(x.getId());
						Vec3 m = Fate.mid(x);
						blow(c, x, m, "fate_cal_flood_damage", 0, 0);
						x.clearFire();
						snd(l, m, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.8f);
						snd(l, m, SoundEvents.GENERIC_SPLASH, 1.2f, 0.7f);
						put(l, ParticleTypes.SPLASH, m, 40, 0.6, 0.6, 0.6, 0.3);
						put(l, ParticleTypes.BUBBLE, m, 20, 0.5, 0.5, 0.5, 0.2);
						put(l, ParticleTypes.FALLING_WATER, m, 14, 0.5, 0.5, 0.5, 0.0);
						// carried along with the water for a moment
						double push = v("fate_cal_flood_push") * Fate.dmgMul(x);
						Scheduler.repeat(0, 1, 10, i -> {
							if (!x.isAlive()) return false;
							double k = push * (1 - i * 0.06);
							x.setDeltaMovement(dir.x * k, 0.3, dir.z * k);
							x.hurtMarked = true;
							return true;
						});
					}
				})
				.onEnd(wv -> {
					Vec3 q = wv.position();
					snd(l, q, SoundEvents.GENERIC_SPLASH, 1.6f, 0.6f);
					put(l, ParticleTypes.SPLASH, q, 50, 2.5, 0.8, 2.5, 0.3);
					put(l, ParticleTypes.CLOUD, q, 10, 2.0, 0.5, 2.0, 0.05);
					sign(l, q);
				}).go();
		// cutscene: ents {wave}; pts: where it starts, where it ends (wave centre height); times {flight, tick at which it reaches the creature}
		int hit = (int) Math.round(dur * (20.0 - 2.2) / start.distanceTo(end));
		cinema(c, "flash_flood", WAVE, hit + 44, new int[]{wave.getId()}, new int[]{dur, hit}, start, end);
		return true;
	}

	/** A funnel forms round the creature, junk orbits it, lifts the creature, and is flung in. */
	static boolean tornado(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		int dur = Math.max(40, ti("fate_cal_tornado_ticks"));
		float sc = 2.2f;
		double gy = floorY(l, e), cy = gy + BELOW[TORNADO] * sc;
		Vec3[] cur = {new Vec3(e.getX(), cy, e.getZ())};
		snd(l, e.position(), SoundEvents.AMBIENT_CAVE.value(), 1f, 0.5f);
		snd(l, e.position(), SoundEvents.ELYTRA_FLYING, 1f, 0.5f);
		long start = l.getGameTime();
		int liftFrom = 14, liftTo = dur - 22;
		CalamityEntity tor = make(c, STATIC, TORNADO, cur[0], cur[0], 0, dur, sc).grow(20).rot(0, 0)
				.path(p -> {
					// it follows the creature a little behind
					cur[0] = cur[0].add(new Vec3(e.getX(), cy, e.getZ()).subtract(cur[0]).scale(0.25));
					return cur[0];
				})
				.onTick(t -> {
					int age = (int) (l.getGameTime() - start);
					if (age % 6 == 0) snd(l, t.position(), SoundEvents.ELYTRA_FLYING, 0.7f, 0.5f);
					if (age < liftFrom || age > liftTo || !e.isAlive()) return;
					// drawn in, round and up
					Vec3 to = t.position().subtract(e.position());
					Vec3 in = new Vec3(to.x, 0, to.z).normalize();
					double k = Math.min(1, (age - liftFrom) / 10.0);
					e.setDeltaMovement(in.x * 0.05 - in.z * 0.07, 0.1 * k, in.z * 0.05 + in.x * 0.07);
					e.hurtMarked = true;
					e.fallDistance = 0;
				})
				.onEnd(t -> {
					put(l, ParticleTypes.CLOUD, new Vec3(t.getX(), gy + 0.5, t.getZ()), 14, 1.5, 0.8, 1.5, 0.12);
				}).go();
		// the junk: boulders, trunks, leaves, gears circle in the funnel, then each is flung at the creature
		int[] models = {BOULDER, TRUNK, LEAF, GEAR, BOULDER, LEAF, GEAR, TRUNK};
		for (int i = 0; i < models.length; i++) {
			int k = i, model = models[i];
			int fling = dur - 24 + i * 2, total = fling + 6;
			double a0 = i * Mth.TWO_PI / models.length, r0 = 1.3 + (i % 3) * 0.55, h0 = 0.5 + (i % 4) * 0.55;
			float ps = model == TRUNK ? 0.55f : model == LEAF ? 2.2f : model == GEAR ? 1.4f : 1.1f;
			make(c, STATIC, model, cur[0], cur[0], 0, total, ps).grow(10).rot(0, model == TRUNK ? 55 : model == LEAF ? 25 : 0).spin(12 + 6 * (i % 3))
					.path(p -> {
						double age = p * total;
						Vec3 orbit = orbit(tor.position(), gy, a0, r0, h0, Math.min(age, fling), fling, k);
						if (age < fling) return orbit;
						double q = (age - fling) / 6.0;
						return orbit.lerp(Fate.mid(e), Mth.clamp(q * q, 0, 1));
					})
					.onEnd(d -> {
						Vec3 q = d.position();
						if (e.isAlive() && e.getBoundingBox().inflate(0.4).contains(q)) blow(c, e, q, "fate_cal_tornado_damage", 0, 0);
						snd(l, q, model == TRUNK ? SoundEvents.WOOD_BREAK : model == GEAR ? SoundEvents.ANVIL_HIT : model == LEAF ? SoundEvents.GRASS_BREAK : SoundEvents.STONE_BREAK, 0.6f, 1.0f);
						put(l, ParticleTypes.CRIT, q, 5, 0.2, 0.2, 0.2, 0.2);
						put(l, ParticleTypes.POOF, q, 3, 0.2, 0.2, 0.2, 0.03);
					}).go();
		}
		// cutscene: ents {funnel}; pts: where the funnel stands (centre height); times {dur, lift from, lift to, first fling}
		cinema(c, "tornado", TORNADO, dur + 30, new int[]{tor.getId()}, new int[]{dur, liftFrom, liftTo, dur - 24}, cur[0]);
		return true;
	}

	/** Where a piece of junk is on its circle round the funnel after `age` ticks (it speeds up as the funnel does). */
	private static Vec3 orbit(Vec3 centre, double gy, double a0, double r0, double h0, double age, int fling, int k) {
		double a = a0 + age * (0.22 + age * 0.004), rad = r0 * (0.7 + 0.3 * age / Math.max(1, fling));
		return new Vec3(centre.x + Math.cos(a) * rad, gy + h0 + age * 0.02 + Math.sin(age * 0.2 + k) * 0.15, centre.z + Math.sin(a) * rad);
	}

	/** Boulders come loose from the ceiling one after another, each over a small shadow. */
	static boolean caveIn(Ctx c) {
		LivingEntity e = c.victim;
		ServerLevel l = c.level;
		RandomSource r = c.r;
		float sc = 1.4f;
		double below = BELOW[BOULDER] * sc, fy = floorY(l, e);
		double free = c.t.roof() ? c.t.ceil() : 5;
		double startY = headY(e) + free - below - 0.05, endY = fy + below;
		double h = startY - endY;
		if (h < 2.8) return false;
		int n = Mth.clamp(ti("fate_cal_cavein_boulders") + r.nextInt(3) - 1, 3, 9), fall = (int) fallTicks(h);
		BlockState rock = c.t.roofState() != null ? c.t.roofState() : Blocks.STONE.defaultBlockState();
		Vec3 ceilAt = new Vec3(e.getX(), startY + below, e.getZ());
		snd(l, ceilAt, SoundEvents.AMBIENT_CAVE.value(), 1f, 0.5f);
		snd(l, ceilAt, SoundEvents.STONE_BREAK, 0.8f, 0.5f);
		Scheduler.repeat(0, 4, 4, i -> {
			put(l, new BlockParticleOption(ParticleTypes.FALLING_DUST, rock), ceilAt.add((r.nextDouble() - 0.5) * 3, 0, (r.nextDouble() - 0.5) * 3), 8, 0.8, 0.1, 0.8, 0.02);
			snd(l, ceilAt, SoundEvents.STONE_HIT, 0.6f, 0.6f);
			return true;
		});
		int[] boulders = new int[n];
		for (int i = 0; i < n; i++) {
			// the first two come straight down on the creature; the rest scatter round it
			double x = e.getX() + (i < 2 ? 0 : (r.nextDouble() - 0.5) * 4.4), z = e.getZ() + (i < 2 ? 0 : (r.nextDouble() - 0.5) * 4.4);
			int at = 14 + i * 5;
			Vec3 land = new Vec3(x, fy, z);
			// the shadow of this one from now until it lands
			Vec3 sh = new Vec3(x, fy + 0.02, z);
			make(c, SHADOW, NONE, sh, sh, 0, at + fall, 0.9f).go();
			boulders[i] = make(c, FALL, BOULDER, new Vec3(x, startY, z), new Vec3(x, endY, z), at, fall, sc).grow(6).rot(r.nextFloat() * 360, 0).linger(24)
					.onEnd(s -> {
						for (LivingEntity v : reach(c, land, 1.3)) blow(c, v, land, "fate_cal_cavein_damage", 0.5, 0.25);
						snd(l, land, SoundEvents.STONE_BREAK, 0.9f, 0.7f);
						put(l, blk(rock), land.add(0, 0.3, 0), 12, 0.4, 0.2, 0.4, 0.15);
						put(l, ParticleTypes.POOF, land.add(0, 0.2, 0), 4, 0.3, 0.1, 0.3, 0.03);
						sign(l, land.add(0, 0.4, 0));
					}).go().getId();
		}
		// cutscene: ents {the boulders, the first two over the creature}; pts: the ceiling spot, the floor; times {first drop, gap, count, fall}
		cinema(c, "cave_in", BOULDER, 14 + (n - 1) * 5 + fall + 26, boulders, new int[]{14, 5, n, fall}, ceilAt, new Vec3(e.getX(), fy, e.getZ()));
		return true;
	}
}
