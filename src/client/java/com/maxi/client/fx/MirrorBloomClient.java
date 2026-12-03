package com.maxi.client.fx;

import com.maxi.client.render.PlayerRigRenderer;
import com.maxi.fx.GlowOptions;
import com.maxi.net.Net;
import com.maxi.paths.mirror.MirrorBloomSpikes;
import com.maxi.paths.mirror.MirrorBloomSpikes.Spike;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

/**
 * Quecksilberblüte on the client (plan 2026-12-03-mirror-bloom): the blooms that are running, and everything about them that is not the
 * metal itself (that is MirrorBloomRenderer): the beads that spiral into the hands, the crowns and beads that spring up where a spike is
 * born, the glints of the standing forest, the drops of the melt, the puddles that arrive in the hands, and the lights.
 * <p>
 * The spikes are grown from the seed of the cast (MirrorBloomSpikes.generate), the same ones the server counts. Time is the client's own tick
 * count since the packet came: the pose of the walker (the rig clip) starts on the same packet, so the slam and the front stay together
 * whatever the latency is. The floor under a spike is looked at once, a few ticks before it is born (a spike that has no floor is not drawn).
 */
public final class MirrorBloomClient {
	private MirrorBloomClient() {}

	/** One bloom that is running, with the client's bookkeeping. The renderer reads it. */
	public static final class Bloom {
		public final int caster;
		public final Vec3 origin;
		public final float yaw, radius;
		public final Spike[] spikes;
		public final ClientLevel level;
		public final long born;
		/** Packed light at the foot of each spike (set when its floor is looked at). */
		public final int[] light;
		/** The renderer's scratch: five floats per spike (height, thickness, extra tilt, sink, liquid) and the liquid bucket of it (-1: not drawn). */
		public final float[] cache;
		public final byte[] bucket;
		/** The spikes in the order they are born, and how far the births and the looks at the floor have got. */
		final int[] order;
		int born_cursor, look_cursor;
		/** Which slider has already put its puddle into the hands. */
		final boolean[] arrived;
		boolean slammed, ended;

		Bloom(ClientLevel level, Net.MirrorBloomS2C m, long born) {
			this.level = level;
			this.caster = m.caster();
			this.origin = new Vec3(m.x(), m.y(), m.z());
			this.yaw = m.yaw();
			this.radius = m.radius();
			this.born = born;
			this.spikes = MirrorBloomSpikes.generate(m.seed(), m.radius());
			int n = spikes.length;
			this.light = new int[n];
			Arrays.fill(light, 0xF000F0);
			this.cache = new float[n * 5];
			this.bucket = new byte[n];
			this.arrived = new boolean[n];
			Integer[] o = new Integer[n];
			for (int i = 0; i < n; i++) o[i] = i;
			Arrays.sort(o, (a, b) -> Float.compare(spikes[a].born, spikes[b].born));
			this.order = new int[n];
			for (int i = 0; i < n; i++) order[i] = o[i];
		}

		/** Where the foot of spike s stands (x, z are fixed, y is the floor that was found). */
		public double baseX(Spike s) { return origin.x + s.cos * s.r; }
		public double baseZ(Spike s) { return origin.z + s.sin * s.r; }
	}

	public static final List<Bloom> BLOOMS = new ArrayList<>();
	private static long clock;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(Net.MirrorBloomS2C.TYPE, (m, c) -> {
			ClientLevel l = Minecraft.getInstance().level;
			if (l == null) return;
			BLOOMS.removeIf(b -> b.caster == m.caster());
			while (BLOOMS.size() >= 4) BLOOMS.remove(0);
			BLOOMS.add(new Bloom(l, m, clock));
		});
		ClientTickEvents.END_CLIENT_TICK.register(MirrorBloomClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> BLOOMS.clear());
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> BLOOMS.clear());
	}

	/** Ticks since the bloom started, with the partial tick (negative: not yet). */
	public static float time(Bloom b, float pt) { return (float) (clock - b.born) + pt; }

	// ---------------------------------------------------------------- the tick

	private static void tick(Minecraft mc) {
		if (mc.isPaused()) return;
		if (!BLOOMS.isEmpty()) {
			if (mc.level == null) BLOOMS.clear();
			for (Iterator<Bloom> it = BLOOMS.iterator(); it.hasNext(); ) {
				Bloom b = it.next();
				int n = (int) (clock - b.born);
				if (b.level != mc.level || n > MirrorBloomSpikes.END + 14) { it.remove(); continue; }
				step(b, n);
			}
		}
		clock++;
	}

	private static void step(Bloom b, int n) {
		ClientLevel l = b.level;
		RandomSource r = l.random;
		Vec3 o = b.origin;

		// the floor under every spike that is about to be born
		while (b.look_cursor < b.order.length && b.spikes[b.order[b.look_cursor]].born <= n + 5) look(b, b.order[b.look_cursor++]);

		if (n == 0) {
			// the metal wakes under the feet: a crown, a ring of beads
			splash(l, o.x, o.y + 0.03, o.z, 4.5f, 12);
			for (int i = 0; i < 8; i++) {
				double a = i * Mth.TWO_PI / 8 + r.nextDouble() * 0.3;
				drop(l, o.x + Math.cos(a) * 0.9, o.y + 0.08, o.z + Math.sin(a) * 0.9, Math.cos(a) * 0.05, 0.12 + r.nextDouble() * 0.06, Math.sin(a) * 0.05, 0.8f, 16, 1f);
			}
		}
		if (n < MirrorBloomSpikes.SLAM) gather(b, n);
		if (n >= MirrorBloomSpikes.SLAM - 1 && !b.slammed) {
			b.slammed = true;
			slam(b);
		}
		if (n >= MirrorBloomSpikes.SLAM - 1 && n <= MirrorBloomSpikes.HOLD_START) crest(b, n);

		// births (a tick early: what is thrown at step n is seen from tick n + 1 on)
		while (b.born_cursor < b.order.length && b.spikes[b.order[b.born_cursor]].born <= n + 1) {
			int i = b.order[b.born_cursor++];
			Spike s = b.spikes[i];
			if (s.looked && !s.skip) birth(b, i);
		}

		if (n >= MirrorBloomSpikes.HOLD_START && n < MirrorBloomSpikes.MELT_START) glints(b, n);
		if (n >= MirrorBloomSpikes.MELT_START - 2 && n <= MirrorBloomSpikes.END + 8) melt(b, n);
		if (n == MirrorBloomSpikes.END) end(b);
	}

	/** Looks at the floor under a spike, once. */
	private static void look(Bloom b, int i) {
		Spike s = b.spikes[i];
		s.looked = true;
		double x = b.baseX(s), z = b.baseZ(s);
		double gy = MirrorBloomSpikes.groundY(b.level, x, z, b.origin.y);
		if (Double.isNaN(gy)) { s.skip = true; return; }
		s.groundY = gy;
		b.light[i] = LevelRenderer.getLightColor(b.level, BlockPos.containing(x, gy + 1.0, z));
	}

	// ---------------------------------------------------------------- the gather

	/** Beads rise out of the pool and spiral into both hands, climbing with the hum; the sparks at the hands get denser. */
	private static void gather(Bloom b, int n) {
		ClientLevel l = b.level;
		RandomSource r = l.random;
		Vec3 o = b.origin;
		float k = n / (float) MirrorBloomSpikes.SLAM;
		Vec3 rh = hand(b, true), lh = hand(b, false);
		float spin = b.yaw * Mth.DEG_TO_RAD + n * 0.85f;
		for (int h = 0; h < 5; h++) {
			float a = spin + h * Mth.TWO_PI / 5f;
			float rad = Mth.lerp(k, 2.0f, 1.2f) * (0.85f + r.nextFloat() * 0.3f);
			double px = o.x + Mth.cos(a) * rad, pz = o.z + Mth.sin(a) * rad, py = o.y + 0.08 + k * 0.5;
			Vec3 to = (h & 1) == 0 ? rh : lh;
			int life = 7;
			double inv = 1.07 / life;
			drop(l, px, py, pz, (to.x - px) * inv, (to.y - py) * inv, (to.z - pz) * inv, 0.6f + r.nextFloat() * 0.3f, life, 0.04f);
		}
		if (n % 2 == 0) {
			l.addParticle(ParticleTypes.END_ROD, rh.x, rh.y, rh.z, 0, 0.02, 0);
			l.addParticle(ParticleTypes.END_ROD, lh.x, lh.y, lh.z, 0, 0.02, 0);
		}
		if (n == MirrorBloomSpikes.SLAM - 3) {
			flash(rh, 3f, 0.8f, 8);
			flash(lh, 3f, 0.8f, 8);
		}
	}

	// ---------------------------------------------------------------- the slam and the front

	/** The fists hit the floor (the clip keys it at SLAM): a flash that lights the whole circle, a ring of crowns. */
	private static void slam(Bloom b) {
		ClientLevel l = b.level;
		RandomSource r = l.random;
		Vec3 o = b.origin;
		// the plan's light: cyan #8FE3FF, radius 14, brightness 3 fading out over 20 ticks
		flash(o.add(0, 1.0, 0), 14f, 3.0f, 20, 0.56f, 0.89f, 1.0f);
		for (int i = 0; i < 10; i++) {
			double a = i * Mth.TWO_PI / 10 + r.nextDouble() * 0.3, d = 1.3 + r.nextDouble() * 0.7;
			splash(l, o.x + Math.cos(a) * d, o.y + 0.03, o.z + Math.sin(a) * d, 3.5f, 10);
		}
		for (int i = 0; i < 16; i++) {
			double a = r.nextDouble() * Mth.TWO_PI;
			drop(l, o.x, o.y + 0.2, o.z, Math.cos(a) * (0.15 + r.nextDouble() * 0.2), 0.3 + r.nextDouble() * 0.3, Math.sin(a) * (0.15 + r.nextDouble() * 0.2), 0.8f + r.nextFloat() * 0.5f, 24, 1f);
		}
		for (int i = 0; i < 8; i++) l.addParticle(ParticleTypes.END_ROD, o.x, o.y + 0.5, o.z, r.nextGaussian() * 0.15, 0.05 + r.nextDouble() * 0.1, r.nextGaussian() * 0.15);
	}

	/** The crest of the front: beads thrown up and out where it runs, and a light that travels with it. */
	private static void crest(Bloom b, int n) {
		ClientLevel l = b.level;
		RandomSource r = l.random;
		// the spikes that were born in the last ticks are on the front: throw the beads from their feet
		int hi = b.born_cursor, lo = Math.max(0, hi - 16);
		if (hi > lo) {
			for (int k = 0; k < 7; k++) {
				Spike s = b.spikes[b.order[lo + r.nextInt(hi - lo)]];
				if (!s.looked || s.skip) continue;
				double x = b.baseX(s), z = b.baseZ(s);
				drop(l, x + (r.nextDouble() - 0.5) * 0.4, s.groundY + 0.1, z + (r.nextDouble() - 0.5) * 0.4, s.cos * 0.12, 0.22 + r.nextDouble() * 0.16, s.sin * 0.12, 0.7f + r.nextFloat() * 0.5f, 14, 1f);
			}
		}
		if (n % 3 == 0) {
			float fr = MirrorBloomSpikes.front(n, b.radius);
			double a = r.nextDouble() * Mth.TWO_PI;
			flash(new Vec3(b.origin.x + Math.cos(a) * fr, b.origin.y + 1.4, b.origin.z + Math.sin(a) * fr), 6f, 0.9f, 8, 0.85f, 0.95f, 1.0f);
		}
	}

	/** A spike is born (every third one, to keep the particle count sane): a crown at its foot and four beads thrown off its tip. */
	private static void birth(Bloom b, int i) {
		if (i % 3 != 0) return;
		ClientLevel l = b.level;
		RandomSource r = l.random;
		Spike s = b.spikes[i];
		double x = b.baseX(s), z = b.baseZ(s), y = s.groundY;
		splash(l, x, y + 0.03, z, 2.6f + s.thick * 0.7f, 10);
		double tx = x + s.dirX() * s.len, ty = y + s.dirY() * s.len, tz = z + s.dirZ() * s.len;
		for (int k = 0; k < 4; k++) {
			double v = 0.05 + r.nextDouble() * 0.08;
			drop(l, tx, ty, tz, s.dirX() * v + r.nextGaussian() * 0.03, s.dirY() * v + 0.07 + r.nextDouble() * 0.06, s.dirZ() * v + r.nextGaussian() * 0.03, 0.6f + r.nextFloat() * 0.5f, 18, 1f);
		}
	}

	// ---------------------------------------------------------------- the standing forest

	/** Light runs over the metal: every 3 ticks two tips glint (a rod of light and a small flash), and sparkles run over the flanks. */
	private static void glints(Bloom b, int n) {
		ClientLevel l = b.level;
		RandomSource r = l.random;
		int count = b.spikes.length;
		if (n % 3 == 0) {
			for (int k = 0, done = 0; k < 8 && done < 2; k++) {
				Spike s = b.spikes[r.nextInt(count)];
				if (!s.looked || s.skip) continue;
				done++;
				double x = b.baseX(s) + s.dirX() * s.len, y = s.groundY + s.dirY() * s.len, z = b.baseZ(s) + s.dirZ() * s.len;
				l.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.004, 0);
				l.addParticle(new GlowOptions(ModParticles.FLASH, 0xE8F8FF, 0.5f, 6, 0f), x, y, z, 0, 0, 0);
			}
		}
		for (int k = 0; k < 3; k++) {
			Spike s = b.spikes[r.nextInt(count)];
			if (!s.looked || s.skip) continue;
			double u = 0.45 + r.nextDouble() * 0.5;
			double x = b.baseX(s) + s.dirX() * s.len * u, y = s.groundY + s.dirY() * s.len * u, z = b.baseZ(s) + s.dirZ() * s.len * u;
			l.addParticle(new GlowOptions(ModParticles.FLASH, 0xE8F8FF, 0.2f + r.nextFloat() * 0.15f, 5, 0f), x, y, z, 0, 0, 0);
		}
		if (n % 5 == 0) {
			Vec3 o = b.origin;
			double a = r.nextDouble() * Mth.TWO_PI, d = 3.0 + r.nextDouble() * (b.radius - 4.0);
			flash(new Vec3(o.x + Math.cos(a) * d, o.y + 2.0, o.z + Math.sin(a) * d), 5f, 0.7f, 8, 0.85f, 0.95f, 1.0f);
		}
	}

	// ---------------------------------------------------------------- the melt

	/** The spikes sag: drops run down them and fall; the puddles that run back put their metal into the hands when they arrive. */
	private static void melt(Bloom b, int n) {
		ClientLevel l = b.level;
		RandomSource r = l.random;
		for (int i = 0; i < b.spikes.length; i++) {
			Spike s = b.spikes[i];
			if (!s.looked || s.skip) continue;
			float m = (n - s.meltAt) / MirrorBloomSpikes.SAG;
			if (m > 0f && m < 1f && ((i + n) & 1) == 0) {
				float h = s.len * (1f - 0.8f * m);
				double x = b.baseX(s) + s.dirX() * h * 0.8, y = s.groundY + s.dirY() * h * 0.8, z = b.baseZ(s) + s.dirZ() * h * 0.8;
				drop(l, x, y, z, r.nextGaussian() * 0.02, 0.0, r.nextGaussian() * 0.02, 0.6f + r.nextFloat() * 0.4f, 14, 1f);
			}
			if (s.slider) {
				float sag = MirrorBloomSpikes.sagEnd(s), end = MirrorBloomSpikes.slideEnd(s);
				if (n >= sag && n < end && i % 3 == 0 && ((n + i) & 1) == 0) {
					// a bead jumps off the puddle as it runs
					Vec3 at = puddleAt(b, s, n + 0.5f);
					drop(l, at.x, at.y + 0.05, at.z, r.nextGaussian() * 0.02, 0.08 + r.nextDouble() * 0.06, r.nextGaussian() * 0.02, 0.6f, 12, 1f);
				}
				if (n >= end && !b.arrived[i]) {
					b.arrived[i] = true;
					if (i % 2 == 0) {
						// into the hand it goes
						Vec3 hand = hand(b, (i & 2) == 0);
						drop(l, hand.x, hand.y - 0.35, hand.z, 0, 0.1, 0, 0.7f, 8, 0.05f);
						l.addParticle(ParticleTypes.END_ROD, hand.x, hand.y, hand.z, 0, 0.02, 0);
					}
				}
			}
		}
	}

	/** Where the puddle of a slider is at this tick of the bloom (along the floor, from its foot to the walker). */
	public static Vec3 puddleAt(Bloom b, Spike s, float t) {
		float sag = MirrorBloomSpikes.sagEnd(s), end = MirrorBloomSpikes.slideEnd(s);
		double fx = b.baseX(s), fz = b.baseZ(s), fy = s.groundY;
		float u = Mth.clamp((t - sag) / Math.max(1f, end - sag), 0f, 1f);
		// it starts slowly and runs faster as it goes (it is pulled, not pushed)
		float e = u * u * (3f - 2f * u) * 0.35f + u * u * u * 0.65f;
		Entity c = b.level.getEntity(b.caster);
		Vec3 home = c != null ? c.position() : b.origin;
		return new Vec3(Mth.lerp(e, fx, home.x), Mth.lerp(e, fy, home.y), Mth.lerp(e, fz, home.z));
	}

	/** The last metal is in the hands: a flash and a few beads. */
	private static void end(Bloom b) {
		ClientLevel l = b.level;
		RandomSource r = l.random;
		for (int h = 0; h < 2; h++) {
			Vec3 hand = hand(b, h == 0);
			flash(hand, 4f, 1.0f, 8, 0.85f, 0.95f, 1.0f);
			for (int i = 0; i < 5; i++) drop(l, hand.x, hand.y, hand.z, r.nextGaussian() * 0.03, 0.08 + r.nextDouble() * 0.06, r.nextGaussian() * 0.03, 0.6f + r.nextFloat() * 0.3f, 12, 0.5f);
			l.addParticle(ParticleTypes.END_ROD, hand.x, hand.y, hand.z, 0, 0.03, 0);
		}
	}

	// ---------------------------------------------------------------- helpers

	/** A hand of the walker: where the rig drew it last, or a place at the chest if the rig does not draw the body (first person). */
	private static Vec3 hand(Bloom b, boolean right) {
		Vec3 p = PlayerRigRenderer.point(b.caster, right ? "right_forearm" : "left_forearm", -9f);
		if (p != null) return p;
		Entity c = b.level.getEntity(b.caster);
		if (c == null) return b.origin.add(0, 1.0, 0);
		float yaw = c.getYRot() * Mth.DEG_TO_RAD;
		Vec3 fwd = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw)), rt = new Vec3(-fwd.z, 0, fwd.x);
		return c.position().add(0, 0.9, 0).add(fwd.scale(0.45)).add(rt.scale(right ? -0.32 : 0.32));
	}

	private static void drop(ClientLevel l, double x, double y, double z, double vx, double vy, double vz, float size, int life, float gravity) {
		l.addParticle(new GlowOptions(ModParticles.MERCURY_DROP, 0xFFFFFF, size, life, gravity), x, y, z, vx, vy, vz);
	}

	/** A crown of chrome (size 1 = about 25 cm across). */
	private static void splash(ClientLevel l, double x, double y, double z, float size, int life) {
		ParticleOptions o = new GlowOptions(ModParticles.MERCURY_SPLASH, 0xFFFFFF, size, life, 0f);
		l.addParticle(o, x, y, z, 0, 0, 0);
	}

	private static void flash(Vec3 at, float radius, float bright, int life) { HolyFxClient.flash(at, radius, bright, life, 0.85f, 0.95f, 1.0f); }

	private static void flash(Vec3 at, float radius, float bright, int life, float r, float g, float b) { HolyFxClient.flash(at, radius, bright, life, r, g, b); }
}
