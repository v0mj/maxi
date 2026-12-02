package com.maxi.client.fx;

import com.maxi.client.render.PlayerRigRenderer;
import com.maxi.fx.Fx;
import com.maxi.magic.PathType;
import com.maxi.net.Net;
import com.maxi.paths.decay.Decay;
import com.maxi.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of the Decay path: the decay each creature carries (Net.DecayS2C, eased so the rot creeps instead of
 * jumping), who drains whom with Flesh Deterioration (the stream of rot between them, the victim's struggle on the rig),
 * and how far each Decay walker's own body has gone (Net.DecayLookS2C: tier 0..4 and the aura / transformation bits).
 * The bodies are drawn by DecayLayer (vanilla models) and PlayerRigRenderer (the rig); this adds the moving parts:
 * the stream, the aura's haze and motes, grass withering round a greater aura.
 */
public final class DecayClient {
	private DecayClient() {}

	private static final class Rot { float target, shown; int drainer = -1; }
	private static final Map<Integer, Rot> ROT = new HashMap<>();
	/** Look per player id: tier | mode << 4. */
	private static final Map<Integer, Integer> LOOK = new HashMap<>();

	public static final int AURA = 1, AURA2 = 2, TRANSFORMED = 4, FINAL = 8;

	static final DustParticleOptions BLACK = new DustParticleOptions(new Vector3f(0.08f, 0.07f, 0.05f), 0.55f);
	// the path's own particles (docs/decay-style.md): small toxic motes, pale spores; the dark wisps stay vanilla dust
	static final com.maxi.fx.GlowOptions SICK = Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.6f, 14, -0.008f);
	static final com.maxi.fx.GlowOptions FLAKES = Fx.opt(ModParticles.SPORE, 0xFFFFFF, 0.6f, 40, -0.003f);
	static final BlockParticleOption LEAVES = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.BROWN_TERRACOTTA.defaultBlockState());

	public static void onDecay(Net.DecayS2C p) {
		Rot r = ROT.computeIfAbsent(p.entity(), k -> new Rot());
		r.target = p.value();
		r.drainer = (p.flags() & 1) != 0 ? p.drainer() : -1;
	}

	public static void onLook(Net.DecayLookS2C p) {
		int lk = p.tier() | p.mode() << 4;
		if (lk == 0) LOOK.remove(p.entity()); else LOOK.put(p.entity(), lk);
	}

	/** Bodies that were rotting when they died, by id (they rot down to the bone as they fall: DecayBody.healthTier). */
	private static final java.util.Set<Integer> DIED_ROTTING = new java.util.HashSet<>();

	public static boolean wasRotting(int entityId) { return DIED_ROTTING.contains(entityId) || ROT.containsKey(entityId); }

	/** Decay intensity of an entity as drawn now (0..100). */
	public static float intensity(int entityId) { Rot r = ROT.get(entityId); return r == null ? 0 : r.shown; }

	/** A Decay walker's own tier 0..4 (the transformation shows at least 3, the Final Decay 4). */
	public static int tier(int entityId) {
		int lk = LOOK.getOrDefault(entityId, 0), t = lk & 15, m = lk >> 4;
		if ((m & FINAL) != 0) return 4;
		if ((m & TRANSFORMED) != 0) return Math.max(3, t);
		return t;
	}

	public static int mode(int entityId) { return LOOK.getOrDefault(entityId, 0) >> 4; }

	/** Whether this entity is being drained right now, and by whom (-1: not). */
	public static int drainer(int entityId) { Rot r = ROT.get(entityId); return r == null ? -1 : r.drainer; }

	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) { ROT.clear(); LOOK.clear(); return; }
		RandomSource rnd = mc.level.random;
		for (var it = ROT.entrySet().iterator(); it.hasNext(); ) {
			var en = it.next();
			Rot r = en.getValue();
			Entity e = mc.level.getEntity(en.getKey());
			if (e == null) { it.remove(); continue; }
			if (!e.isAlive()) { DIED_ROTTING.add(en.getKey()); it.remove(); continue; }
			r.shown += (r.target - r.shown) * 0.12f;
			if (r.target <= 0 && r.shown < 0.5f && r.drainer < 0) { it.remove(); continue; }
			if (r.drainer >= 0 && mc.level.getEntity(r.drainer) instanceof AbstractClientPlayer caster && e instanceof LivingEntity victim) stream(mc, rnd, caster, victim);
		}
		LOOK.keySet().removeIf(id -> mc.level.getEntity(id) == null);
		DIED_ROTTING.removeIf(id -> mc.level.getEntity(id) == null);
		for (var en : LOOK.entrySet()) if (mc.level.getEntity(en.getKey()) instanceof AbstractClientPlayer p && !p.isInvisible()) aura(mc, rnd, p, en.getValue() >> 4, tier(p.getId()));
	}

	/**
	 * The stream of Flesh Deterioration: rot torn off the victim flows along a writhing path into the caster's hand, dark
	 * flakes and sickly green, thicker the further gone the victim is.
	 */
	private static void stream(Minecraft mc, RandomSource rnd, AbstractClientPlayer caster, LivingEntity victim) {
		Vec3 hand = PlayerRigRenderer.point(caster.getId(), "right_forearm", -6);
		if (hand == null || caster == mc.player && mc.options.getCameraType().isFirstPerson()) {
			Vec3 look = caster.getLookAngle();
			hand = caster.getEyePosition().add(look.scale(0.6)).subtract(0, 0.35, 0).add(new Vec3(-look.z, 0, look.x).normalize().scale(0.35));
		}
		Vec3 to = victim.position().add(0, victim.getBbHeight() * 0.55, 0), d = to.subtract(hand);
		double len = d.length();
		if (len < 0.3) return;
		Vec3 side = d.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(d).normalize();
		float phase = (caster.tickCount + rnd.nextFloat()) * 0.35f, k = 1 + intensity(victim.getId()) / 50f;
		int n = (int) (len * 3 * k);
		for (int i = 0; i < n; i++) {
			double u = rnd.nextDouble();
			double wob = Math.sin(u * 9 - phase) * 0.18 * Math.sin(u * Math.PI);
			Vec3 at = hand.add(d.scale(u)).add(side.scale(wob)).add(up.scale(Math.cos(u * 7 - phase) * 0.12 * Math.sin(u * Math.PI)));
			Vec3 vel = d.normalize().scale(-0.05 - rnd.nextDouble() * 0.05);
			if (i % 3 == 0) mc.level.addParticle(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.12f + rnd.nextFloat() * 0.08f, 8, 0), at.x, at.y, at.z, vel.x, vel.y, vel.z);
			else if (i % 3 == 1) mc.level.addParticle(BLACK, at.x, at.y, at.z, vel.x, vel.y, vel.z);
			else mc.level.addParticle(SICK, at.x, at.y, at.z, vel.x, vel.y, vel.z);
		}
		// bits of the victim tearing loose at the far end
		if (rnd.nextFloat() < 0.4f * k) mc.level.addParticle(FLAKES, to.x + rnd.nextGaussian() * 0.25, to.y + rnd.nextGaussian() * 0.3, to.z + rnd.nextGaussian() * 0.25, 0, 0, 0);
		HolyFxClient.lasting(victim.getId() ^ 0x5EED, hand, 2.5f, 0.5f, 0.55f, 0.85f, 0.25f);
	}

	/**
	 * A Decay walker's air: flakes falling off the body as it rots (from tier 2), the aura's haze and motes (passive), grass
	 * round a greater aura withering (only falling dust: the world is never changed), all of it stronger transformed.
	 */
	private static void aura(Minecraft mc, RandomSource rnd, AbstractClientPlayer p, int mode, int tier) {
		Vec3 pos = p.position();
		boolean fin = (mode & FINAL) != 0, tr = (mode & TRANSFORMED) != 0;
		if (tier >= 2 && rnd.nextInt(fin ? 4 : 22 - tier * 3) == 0)
			mc.level.addParticle(FLAKES, pos.x + rnd.nextGaussian() * 0.25, pos.y + 0.6 + rnd.nextDouble() * 1.1, pos.z + rnd.nextGaussian() * 0.25, 0, 0, 0);
		if ((mode & (AURA | AURA2)) == 0 && !fin && !tr) return;
		// the aura clings to the body: green and black wisps winding round it close, rot hanging in the air at its skin
		float r = fin ? 0.95f : (mode & AURA2) != 0 ? 0.8f : 0.62f;
		int motes = fin ? 6 : (mode & AURA2) != 0 ? 3 : 2;
		double spin = p.tickCount * 0.12;
		for (int i = 0; i < motes; i++) {
			double a = spin + rnd.nextDouble() * Math.PI * 2, d = r * (0.75 + rnd.nextDouble() * 0.35);
			double x = pos.x + Math.cos(a) * d, z = pos.z + Math.sin(a) * d, y = pos.y + 0.05 + rnd.nextDouble() * 1.85;
			mc.level.addParticle(Fx.opt(ModParticles.TOXIC, 0x7FC93A, 0.07f + rnd.nextFloat() * 0.06f, 18, -0.002f), x, y, z, -Math.sin(a) * 0.03, 0.006, Math.cos(a) * 0.03);
			if (rnd.nextInt(3) == 0) mc.level.addParticle(BLACK, x, y, z, -Math.sin(a) * 0.025, 0.01, Math.cos(a) * 0.025);
			if (rnd.nextInt(12) == 0) mc.level.addParticle(FLAKES, x, y, z, 0, 0, 0);
		}
		// a thin haze at the feet
		if (rnd.nextInt(fin ? 1 : 2) == 0) {
			double a = rnd.nextDouble() * Math.PI * 2, d = rnd.nextDouble() * r;
			mc.level.addParticle(SICK, pos.x + Math.cos(a) * d, pos.y + 0.06, pos.z + Math.sin(a) * d, 0, 0.003, 0);
		}
		// grass and leaves round a greater aura wither: brown dust falls off them
		if (((mode & AURA2) != 0 || fin) && rnd.nextInt(4) == 0) {
			BlockPos b = BlockPos.containing(pos.x + rnd.nextGaussian() * 2.5, pos.y + rnd.nextInt(3) - 1, pos.z + rnd.nextGaussian() * 2.5);
			BlockState s = mc.level.getBlockState(b);
			if (s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(net.minecraft.tags.BlockTags.FLOWERS) || s.is(Blocks.FERN))
				mc.level.addParticle(LEAVES, b.getX() + rnd.nextDouble(), b.getY() + 0.6, b.getZ() + rnd.nextDouble(), 0, 0, 0);
		}
		if (fin || tr) HolyFxClient.lasting(p.getId() ^ 0xDECA, pos.add(0, 1.1, 0), fin ? 3.5f : 2.5f, fin ? 0.6f : 0.35f, 0.5f, 0.85f, 0.2f);
	}

	/** {clip, speed, loop, fade} for this player's rig while it is being drained (it struggles), or null. */
	public static Object[] rig(AbstractClientPlayer p) {
		return drainer(p.getId()) >= 0 ? new Object[]{"dcv_struggle", 1.0, true, 4} : null;
	}

	/** Eased stage 0..4 with the fraction into it (stage + 0..1), for blending the rot textures. */
	public static float stageF(float v) {
		float[] at = {0, Decay.CONTAMINATION, Decay.DETERIORATION, Decay.DECOMPOSITION, Decay.TERMINAL, 100.01f};
		for (int s = 0; s < 5; s++) if (v < at[s + 1]) return s + Mth.clamp((v - at[s]) / (at[s + 1] - at[s]), 0, 1);
		return 4;
	}
}
