package com.maxi.paths.mirror;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * What the server (MirrorBloom) and the client (MirrorBloomClient, MirrorBloomRenderer) share about Quecksilberblüte: the timeline, the
 * front that runs out over the floor, and the forest of chrome spikes. The spikes come from one seed (sent with the cast), so both sides
 * grow the same ones; only the client looks at the ground under them (groundY), the server needs the front alone.
 * <p>
 * Timeline (ticks since the cast, 20 per second):
 * <pre>
 *   0 .. SLAM            gather: the arms rise, beads spiral into the hands (the rig clip mirror_bloom keys the fists on the floor at SLAM)
 *   SLAM .. +BLOOM       the front runs out to the radius; a spike stands where it has passed
 *   .. +HOLD             the clean mirror forest, glinting
 *   .. +MELT             from the rim inward the spikes sag into puddles that run back to the walker
 *   END                  the last bead is drawn into the hands
 * </pre>
 */
public final class MirrorBloomSpikes {
	private MirrorBloomSpikes() {}

	/**
	 * The fists hit the floor: 0.46 of the 78 % of the 30 pose ticks that the rig shows (PlayerCasting), which is where the clip keys the
	 * slam (tools/gen_mirror_poses.js, clip mirror_bloom). Move it with the clip.
	 */
	public static final int SLAM = 11;
	public static final int BLOOM = 22, HOLD = 30, MELT = 30;
	/** Ticks a spike takes to sag into a puddle, and over how many ticks the melt runs from the rim to the middle. */
	public static final int SAG = 8, SPREAD = 20;
	public static final int HOLD_START = SLAM + BLOOM;
	public static final int MELT_START = HOLD_START + HOLD;
	public static final int END = MELT_START + MELT;
	/** A foe thrown up by the front hangs as a statue this many ticks after the blow (it rises first). */
	public static final int FREEZE_DELAY = 5;

	/** The innermost ring and where the front starts. */
	public static final float R_MIN = 2.2f, FRONT_MIN = 1.5f;
	/** The floor disc is this much wider than the front. */
	public static final float DISC_MARGIN = 0.8f;

	public static float ease(float t) { t = Mth.clamp(t, 0f, 1f); return t * t * (3f - 2f * t); }

	public static float easeOutCubic(float t) { t = Mth.clamp(t, 0f, 1f); float k = 1f - t; return 1f - k * k * k; }

	/** The radius the front has reached at this tick of the cast (0 before the slam). */
	public static float front(float tick, float radius) {
		if (tick < SLAM) return 0f;
		return FRONT_MIN + (radius - FRONT_MIN) * easeOutCubic((tick - SLAM) / BLOOM);
	}

	/** The tick (float) at which the front reaches radius r. */
	public static float tickOfRadius(float r, float radius) {
		float x = Mth.clamp((r - FRONT_MIN) / Math.max(0.01f, radius - FRONT_MIN), 0f, 1f);
		float u = 1f - (float) Math.cbrt(1f - x);
		return SLAM + BLOOM * u;
	}

	/** Radius of the chrome floor disc at this tick: it grows under the feet while the walker gathers, runs out with the front, and shrinks away in the melt. */
	public static float disc(float tick, float radius) {
		if (tick < 0f) return 0f;
		if (tick < SLAM) return 2.2f * ease(tick / SLAM);
		if (tick < MELT_START) return front(tick, radius) + DISC_MARGIN;
		float m = tick - MELT_START;
		float inner = R_MIN + DISC_MARGIN;
		if (m < SPREAD) return Mth.lerp(m / SPREAD, radius + DISC_MARGIN, inner);
		return inner * (1f - ease((m - SPREAD) / Math.max(1f, MELT - SPREAD)));
	}

	/** The tick a sagging spike has become a puddle; a slider's puddle then runs back to the walker until `slideEnd`, the others sink away in SINK ticks. */
	public static final int SINK = 8;
	public static float sagEnd(Spike s) { return s.meltAt + SAG; }
	public static float slideEnd(Spike s) { return sagEnd(s) + Math.max(4f, END - sagEnd(s)); }

	/** Liquid bump of a spike at radius r from the ripple that runs outward every 10 ticks over the held forest (0..1). */
	public static float ripple(float tick, float r, float radius) {
		float t = tick - HOLD_START;
		if (t < 0f) return 0f;
		float best = 0f;
		int last = (int) (t / 10f);
		for (int k = Math.max(0, last - 2); k <= last; k++) {
			float rw = (t - k * 10f) * 0.7f + 1f;
			if (rw > radius + 3f) continue;
			float d = (r - rw) / 1.6f;
			best = Math.max(best, (float) Math.exp(-d * d));
		}
		return best;
	}

	// ---------------------------------------------------------------- the spikes

	/** One chrome spike. The first fields are the same on both sides; the last ones are the client's own bookkeeping. */
	public static final class Spike {
		public final int idx;
		/** Distance from the middle, angle round it (cos / sin kept), length in blocks, thickness (the lance model's own scale), tilt out of the vertical (deg), twist round its own axis (deg). */
		public final float r, ang, cos, sin, len, thick, tilt, twist;
		/** Tick (of the cast) the front reaches it, and the tick it starts to sag. */
		public final float born, meltAt;
		/** Every 4th spike leaves a puddle that slides back to the walker. */
		public final boolean slider;
		/** Client: the floor under it (NaN until looked at), whether it stands nowhere (skipped), and the facing of its puddle. */
		public double groundY = Double.NaN;
		public boolean skip, looked;
		public final float puddleTurn;

		Spike(int idx, float r, float ang, float len, float thick, float tilt, float twist, float born, float meltAt, boolean slider, float puddleTurn) {
			this.idx = idx; this.r = r; this.ang = ang; this.cos = Mth.cos(ang); this.sin = Mth.sin(ang);
			this.len = len; this.thick = thick; this.tilt = tilt; this.twist = twist; this.born = born; this.meltAt = meltAt;
			this.slider = slider; this.puddleTurn = puddleTurn;
		}

		/** Unit vector along the spike (from its base to its tip). */
		public float dirX() { return Mth.sin(tilt * Mth.DEG_TO_RAD) * cos; }
		public float dirY() { return Mth.cos(tilt * Mth.DEG_TO_RAD); }
		public float dirZ() { return Mth.sin(tilt * Mth.DEG_TO_RAD) * sin; }
	}

	/** All spikes of a bloom of this radius, outermost ring last. The same seed and radius give the same spikes on the server and every client. */
	public static Spike[] generate(long seed, float radius) {
		RandomSource rnd = RandomSource.create(seed);
		float span = Math.max(0.5f, radius - R_MIN);
		List<Spike> out = new ArrayList<>();
		int idx = 0;
		for (float ringR = R_MIN; ringR <= radius + 0.01f && out.size() < 420; ringR += 1.35f) {
			int n = Math.max(6, Math.round(Mth.TWO_PI * ringR / 1.5f));
			float a0 = rnd.nextFloat() * Mth.TWO_PI;
			for (int i = 0; i < n; i++) {
				float step = Mth.TWO_PI / n;
				float a = a0 + (i + (rnd.nextFloat() * 2f - 1f) * 0.3f) * step;
				float rr = Mth.clamp(ringR + (rnd.nextFloat() * 2f - 1f) * 0.35f, 1.8f, radius);
				float u = Mth.clamp((rr - R_MIN) / span, 0f, 1f);
				float len = Mth.lerp(u, 1.4f, 5.0f) * (0.75f + rnd.nextFloat() * 0.5f);
				float thick = Mth.lerp(u, 1.1f, 2.0f) * (0.85f + rnd.nextFloat() * 0.3f);
				float tilt = Mth.lerp(u, 12f, 38f) + (rnd.nextFloat() * 12f - 6f);
				float twist = rnd.nextFloat() * 360f;
				float turn = rnd.nextFloat() * 360f;
				float born = tickOfRadius(rr, radius);
				float meltAt = MELT_START + SPREAD * (1f - u);
				out.add(new Spike(idx, rr, a, len, thick, Math.max(4f, tilt), twist, born, meltAt, idx % 4 == 0, turn));
				idx++;
			}
		}
		return out.toArray(new Spike[0]);
	}

	/**
	 * The floor a spike stands on at (x, z) for a bloom cast at feet height y0, or NaN if it stands nowhere: no ground within 5 blocks, a wall
	 * higher than 2, water over it, or a solid block in the way of its foot (a raycast down 3 blocks from y0 + 2 in the plan, as a column scan).
	 */
	public static double groundY(Level l, double x, double z, double y0) {
		double fy = MirrorDouble.floorY(l, x, y0 + 2.0, z, 5.0);
		if (Double.isNaN(fy) || fy > y0 + 2.05) return Double.NaN;
		BlockPos c1 = BlockPos.containing(x, fy + 0.5, z);
		BlockPos c2 = c1.above();
		if (!l.getFluidState(c1).isEmpty() || !l.getFluidState(c1.below()).isEmpty()) return Double.NaN;
		if (!l.getBlockState(c1).getCollisionShape(l, c1).isEmpty() || !l.getBlockState(c2).getCollisionShape(l, c2).isEmpty()) return Double.NaN;
		return fy;
	}
}
