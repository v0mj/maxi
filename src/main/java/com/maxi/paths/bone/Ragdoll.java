package com.maxi.paths.bone;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A human skeleton as a physical ragdoll (skeleton rip): 16 joints integrated with Verlet steps (4 per tick), held
 * together by rigid bones, a rigid torso (a sternum point gives it depth, so it cannot fold flat), joint limits (elbows
 * and knees cannot over-bend, knees only bend forward, the skull only tilts so far), limbs that cannot pass through the
 * torso or each other, and collisions with the blocks of the world (friction, a little bounce). It goes to sleep once
 * it has come to rest. Runs on the server only; clients draw the joint positions it sends (RipS2C).
 *
 * While pinned (the extraction) each joint is drawn towards a target with a strength of its own: the core is dragged
 * out of the victim, the limbs lag behind and are pulled after it by their bones.
 */
public final class Ragdoll {
	public static final int SKULL = 0, NECK = 1, PELVIS = 2, STERNUM = 3, SH_R = 4, EL_R = 5, HA_R = 6, SH_L = 7, EL_L = 8, HA_L = 9,
			HIP_R = 10, KN_R = 11, FT_R = 12, HIP_L = 13, KN_L = 14, FT_L = 15, N = 16;

	/** Rest pose in px at player size, standing on y = 0, facing +z, its right towards -x. */
	static final float[][] REST = {
			{0, 28.5f, 0}, {0, 24, 0}, {0, 12, 0}, {0, 18.5f, 2.6f},
			{-5, 22, 0}, {-5, 16.5f, 0}, {-5, 11, 0}, {5, 22, 0}, {5, 16.5f, 0}, {5, 11, 0},
			{-2, 11, 0}, {-2, 6, 0}, {-2, 1, 0}, {2, 11, 0}, {2, 6, 0}, {2, 1, 0}};
	/** Collision radius per joint (px at player size). */
	static final float[] RADIUS = {3.2f, 1.6f, 2.0f, 1.8f, 1.4f, 1.1f, 1.2f, 1.4f, 1.1f, 1.2f, 1.4f, 1.2f, 1.3f, 1.4f, 1.2f, 1.3f};
	/** Inverse mass per joint: the trunk is heavier. */
	static final float[] W = {1f, 0.7f, 0.5f, 0.5f, 0.8f, 1f, 1f, 0.8f, 1f, 1f, 0.8f, 1f, 1f, 0.8f, 1f, 1f};

	private static final int RIGID = 0, RANGE = 1;
	/** {a, b, kind, min factor, max factor} (factors of the rest length). */
	private static final float[][] LINKS = {
			// the skull on its neck: rigid, but it can only nod and turn so far
			{SKULL, NECK, RIGID, 1, 1}, {SKULL, SH_R, RANGE, 0.86f, 1.12f}, {SKULL, SH_L, RANGE, 0.86f, 1.12f}, {SKULL, STERNUM, RANGE, 0.82f, 1.18f},
			// the torso: two tetrahedra (neck, shoulders, sternum / pelvis, shoulders, sternum) and the hips: rigid
			{NECK, SH_R, RIGID, 1, 1}, {NECK, SH_L, RIGID, 1, 1}, {SH_R, SH_L, RIGID, 1, 1}, {NECK, STERNUM, RIGID, 1, 1},
			{SH_R, STERNUM, RIGID, 1, 1}, {SH_L, STERNUM, RIGID, 1, 1}, {NECK, PELVIS, RIGID, 1, 1}, {PELVIS, STERNUM, RIGID, 1, 1},
			{SH_R, PELVIS, RIGID, 1, 1}, {SH_L, PELVIS, RIGID, 1, 1}, {PELVIS, HIP_R, RIGID, 1, 1}, {PELVIS, HIP_L, RIGID, 1, 1},
			{HIP_R, HIP_L, RIGID, 1, 1}, {HIP_R, STERNUM, RIGID, 1, 1}, {HIP_L, STERNUM, RIGID, 1, 1}, {HIP_R, NECK, RIGID, 1, 1}, {HIP_L, NECK, RIGID, 1, 1},
			// arms: rigid bones, the elbow bends to about 145 degrees at most
			{SH_R, EL_R, RIGID, 1, 1}, {EL_R, HA_R, RIGID, 1, 1}, {SH_R, HA_R, RANGE, 0.32f, 1},
			{SH_L, EL_L, RIGID, 1, 1}, {EL_L, HA_L, RIGID, 1, 1}, {SH_L, HA_L, RANGE, 0.32f, 1},
			// legs likewise, the knee to about 150 degrees
			{HIP_R, KN_R, RIGID, 1, 1}, {KN_R, FT_R, RIGID, 1, 1}, {HIP_R, FT_R, RANGE, 0.28f, 1},
			{HIP_L, KN_L, RIGID, 1, 1}, {KN_L, FT_L, RIGID, 1, 1}, {HIP_L, FT_L, RANGE, 0.28f, 1},
	};
	/** Limb joints that must keep clear of the trunk and of each other. */
	private static final int[] LIMB = {EL_R, HA_R, EL_L, HA_L, KN_R, FT_R, KN_L, FT_L};
	private static final int[] TRUNK = {SKULL, NECK, STERNUM, PELVIS};

	static final int SUBSTEPS = 4, ITERATIONS = 8;
	static final double HIP_LIMIT = -0.26;
	static final double GRAVITY = 0.06, AIR = 0.996, FRICTION = 0.32, BOUNCE = 0.22, MAX_STEP = 0.55;

	public final double[] x = new double[N * 3], prev = new double[N * 3], tick0 = new double[N * 3];
	private final double[] safe = new double[N * 3], len = new double[LINKS.length], rad = new double[N];
	/** Pin targets and strengths (0 = free); set by the owner during the extraction. */
	public final double[] pin = new double[N * 3], pinK = new double[N];
	public final double scale;
	public boolean asleep;
	private int still;
	/** Joints that touched a block in the last tick, and the hardest landing speed (blocks/tick) among them. */
	public int contacts;
	public double impact;

	/** A ragdoll standing at origin in the rest pose, facing fwd, scale times player size. */
	public Ragdoll(Vec3 origin, Vec3 fwd, double scale) {
		this.scale = scale;
		Vec3 f = new Vec3(fwd.x, 0, fwd.z).normalize(), right = f.cross(new Vec3(0, 1, 0));
		for (int i = 0; i < N; i++) {
			Vec3 p = local(origin, f, right, REST[i][0], REST[i][1], REST[i][2]);
			set(i, p);
			rad[i] = RADIUS[i] / 16.0 * scale;
		}
		System.arraycopy(x, 0, prev, 0, x.length);
		System.arraycopy(x, 0, safe, 0, x.length);
		System.arraycopy(x, 0, tick0, 0, x.length);
		for (int k = 0; k < LINKS.length; k++) len[k] = dist((int) LINKS[k][0], (int) LINKS[k][1]);
	}

	/** World position of a rest-pose point (px: +x the figure's left, +z its front) for a figure at origin facing f. */
	public Vec3 local(Vec3 origin, Vec3 f, Vec3 right, double px, double py, double pz) {
		double s = scale / 16.0;
		return origin.add(right.scale(-px * s)).add(0, py * s, 0).add(f.scale(pz * s));
	}

	public Vec3 get(int i) { return new Vec3(x[i * 3], x[i * 3 + 1], x[i * 3 + 2]); }
	public void set(int i, Vec3 p) { x[i * 3] = p.x; x[i * 3 + 1] = p.y; x[i * 3 + 2] = p.z; }

	/** Gives every joint this velocity (blocks/tick), plus extra for some (a spin). */
	public void push(int i, Vec3 v) {
		prev[i * 3] = x[i * 3] - v.x; prev[i * 3 + 1] = x[i * 3 + 1] - v.y; prev[i * 3 + 2] = x[i * 3 + 2] - v.z;
		asleep = false;
		still = 0;
	}

	public Vec3 velocity(int i) { return new Vec3(x[i * 3] - prev[i * 3], x[i * 3 + 1] - prev[i * 3 + 1], x[i * 3 + 2] - prev[i * 3 + 2]); }

	/** One server tick. */
	public void tick(Level level) {
		System.arraycopy(x, 0, tick0, 0, x.length);
		contacts = 0;
		impact = 0;
		if (asleep) return;
		double g = GRAVITY / (SUBSTEPS * SUBSTEPS);
		for (int s = 0; s < SUBSTEPS; s++) {
			for (int i = 0; i < N; i++) {
				int o = i * 3;
				double vx = (x[o] - prev[o]) * AIR, vy = (x[o + 1] - prev[o + 1]) * AIR, vz = (x[o + 2] - prev[o + 2]) * AIR;
				double v = Math.sqrt(vx * vx + vy * vy + vz * vz);
				if (v > MAX_STEP / SUBSTEPS) { double k = MAX_STEP / SUBSTEPS / v; vx *= k; vy *= k; vz *= k; }
				prev[o] = x[o]; prev[o + 1] = x[o + 1]; prev[o + 2] = x[o + 2];
				x[o] += vx; x[o + 1] += vy - g; x[o + 2] += vz;
			}
			for (int i = 0; i < N; i++) if (pinK[i] > 0) {
				int o = i * 3;
				double k = pinK[i];
				for (int c = 0; c < 3; c++) { double d = (pin[o + c] - x[o + c]) * k; x[o + c] += d; prev[o + c] += d * 0.6; }
			}
			for (int it = 0; it < ITERATIONS; it++) {
				links();
				limits();
				keepClear();
				if (it >= ITERATIONS - 3) collide(level, it == ITERATIONS - 1);
			}
		}
		// never let it blow up: a broken step falls back to the last good pose, at rest
		boolean bad = false;
		Vec3 pel = get(PELVIS);
		for (int i = 0; i < N && !bad; i++) bad = Double.isNaN(x[i * 3]) || get(i).distanceToSqr(pel) > 9 * scale * scale;
		if (bad) { System.arraycopy(safe, 0, x, 0, x.length); System.arraycopy(safe, 0, prev, 0, x.length); }
		else System.arraycopy(x, 0, safe, 0, x.length);
		double moved = 0;
		for (int i = 0; i < x.length; i += 3) {
			double dx = x[i] - tick0[i], dy = x[i + 1] - tick0[i + 1], dz = x[i + 2] - tick0[i + 2];
			moved = Math.max(moved, dx * dx + dy * dy + dz * dz);
		}
		boolean pinned = false;
		for (double k : pinK) pinned |= k > 0;
		still = !pinned && moved < 0.004 * 0.004 && contacts >= 3 ? still + 1 : 0;
		if (still >= 12) { asleep = true; System.arraycopy(x, 0, prev, 0, x.length); }
	}

	private void links() {
		for (int k = 0; k < LINKS.length; k++) {
			float[] l = LINKS[k];
			int a = (int) l[0], b = (int) l[1];
			double d = dist(a, b), want;
			if (l[2] == RIGID) want = len[k];
			else if (d < len[k] * l[3]) want = len[k] * l[3];
			else if (d > len[k] * l[4]) want = len[k] * l[4];
			else continue;
			move(a, b, d, want, 1);
		}
	}

	/** Knees bend forward only; thighs cannot swing far back, nor fold up against the chest (hips bend to about 105 degrees). */
	private void limits() {
		Vec3 fw = forward(), down = get(PELVIS).subtract(get(NECK)).normalize();
		knee(HIP_R, KN_R, FT_R, fw);
		knee(HIP_L, KN_L, FT_L, fw);
		hip(HIP_R, KN_R, down);
		hip(HIP_L, KN_L, down);
	}

	/** Keeps the thigh within a cone round the way the spine points down (cos of the widest angle: HIP_LIMIT). */
	private void hip(int hip, int knee, Vec3 down) {
		Vec3 h = get(hip), thigh = get(knee).subtract(h);
		double l = thigh.length();
		if (l < 1e-6) return;
		Vec3 d = thigh.scale(1 / l);
		double c = d.dot(down);
		if (c >= HIP_LIMIT) return;
		// turn the thigh back towards the edge of the cone, in the plane of thigh and spine
		Vec3 perp = d.subtract(down.scale(c));
		perp = perp.lengthSqr() < 1e-9 ? forward() : perp.normalize();
		double s = Math.sqrt(1 - HIP_LIMIT * HIP_LIMIT);
		Vec3 want = h.add(down.scale(HIP_LIMIT * l)).add(perp.scale(s * l));
		shift(knee, want.subtract(get(knee)).scale(0.8));
	}

	private void knee(int hip, int knee, int foot, Vec3 fw) {
		Vec3 h = get(hip), k = get(knee), f = get(foot), mid = h.add(f).scale(0.5);
		double d = k.subtract(mid).dot(fw);
		if (d < 0) shift(knee, fw.scale(-d * 0.8));
		Vec3 thigh = k.subtract(h);
		double back = thigh.normalize().dot(fw);
		if (back < -0.4) shift(knee, fw.scale((-0.4 - back) * thigh.length() * 0.5));
	}

	/** The way the chest faces: from the spine to the sternum. */
	public Vec3 forward() {
		Vec3 spine = get(NECK).add(get(PELVIS)).scale(0.5);
		Vec3 f = get(STERNUM).subtract(spine);
		return f.lengthSqr() < 1e-9 ? new Vec3(0, 0, 1) : f.normalize();
	}

	private void keepClear() {
		for (int i = 0; i < LIMB.length; i++) {
			int a = LIMB[i];
			for (int t : TRUNK) clear(a, t);
			for (int j = i + 1; j < LIMB.length; j++) if (!sameLimb(a, LIMB[j])) clear(a, LIMB[j]);
		}
	}

	private static boolean sameLimb(int a, int b) { return (a - 4) / 3 == (b - 4) / 3 && a >= 4 && b >= 4 && a <= 9 && b <= 9 || (a >= 10 && b >= 10 && (a - 10) / 3 == (b - 10) / 3); }

	private void clear(int a, int b) {
		double d = dist(a, b), min = rad[a] + rad[b];
		if (d < min) move(a, b, d, min, 0.5);
	}

	private void move(int a, int b, double d, double want, double stiff) {
		double wa = W[a], wb = W[b], sum = wa + wb;
		if (sum <= 0) return;
		int oa = a * 3, ob = b * 3;
		double dx = x[ob] - x[oa], dy = x[ob + 1] - x[oa + 1], dz = x[ob + 2] - x[oa + 2];
		if (d < 1e-6) { dy = 1e-3; d = 1e-3; }
		double k = (d - want) / d * stiff;
		x[oa] += dx * k * wa / sum; x[oa + 1] += dy * k * wa / sum; x[oa + 2] += dz * k * wa / sum;
		x[ob] -= dx * k * wb / sum; x[ob + 1] -= dy * k * wb / sum; x[ob + 2] -= dz * k * wb / sum;
	}

	private void shift(int i, Vec3 d) { x[i * 3] += d.x; x[i * 3 + 1] += d.y; x[i * 3 + 2] += d.z; }

	private double dist(int a, int b) {
		double dx = x[b * 3] - x[a * 3], dy = x[b * 3 + 1] - x[a * 3 + 1], dz = x[b * 3 + 2] - x[a * 3 + 2];
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** Pushes each joint out of the blocks it sinks into; on the last pass, friction and bounce. */
	private void collide(Level level, boolean last) {
		for (int i = 0; i < N; i++) {
			int o = i * 3;
			double r = rad[i];
			AABB box = new AABB(x[o] - r, x[o + 1] - r, x[o + 2] - r, x[o] + r, x[o + 1] + r, x[o + 2] + r);
			for (VoxelShape shape : level.getBlockCollisions(null, box)) {
				for (AABB b : shape.toAabbs()) {
					double cx = clamp(x[o], b.minX, b.maxX), cy = clamp(x[o + 1], b.minY, b.maxY), cz = clamp(x[o + 2], b.minZ, b.maxZ);
					double nx = x[o] - cx, ny = x[o + 1] - cy, nz = x[o + 2] - cz, d = Math.sqrt(nx * nx + ny * ny + nz * nz);
					if (d >= r) continue;
					if (d < 1e-7) { // the centre is inside the box: out through the nearest face, mostly up
						double up = b.maxY - x[o + 1], dn = x[o + 1] - b.minY, w = x[o] - b.minX, e = b.maxX - x[o], n = x[o + 2] - b.minZ, s = b.maxZ - x[o + 2];
						double m = Math.min(up * 0.5, Math.min(dn, Math.min(Math.min(w, e), Math.min(n, s))));
						nx = ny = nz = 0;
						if (m == up * 0.5) ny = 1; else if (m == dn) ny = -1; else if (m == w) nx = -1; else if (m == e) nx = 1; else if (m == n) nz = -1; else nz = 1;
						cx = x[o]; cy = x[o + 1]; cz = x[o + 2];
						double depth = (ny > 0 ? up : ny < 0 ? dn : nx < 0 ? w : nx > 0 ? e : nz < 0 ? n : s) + r;
						x[o] += nx * depth; x[o + 1] += ny * depth; x[o + 2] += nz * depth;
					} else {
						nx /= d; ny /= d; nz /= d;
						x[o] = cx + nx * r; x[o + 1] = cy + ny * r; x[o + 2] = cz + nz * r;
					}
					if (!last) continue;
					contacts++;
					// split the step into along and into the surface: friction on the first, a little bounce on the second
					double vx = x[o] - prev[o], vy = x[o + 1] - prev[o + 1], vz = x[o + 2] - prev[o + 2];
					double vn = vx * nx + vy * ny + vz * nz;
					double tx = vx - vn * nx, ty = vy - vn * ny, tz = vz - vn * nz;
					double into = Math.min(0, vn);
					impact = Math.max(impact, -into * SUBSTEPS);
					double nvn = vn < 0 ? -vn * BOUNCE : vn;
					vx = tx * (1 - FRICTION) + nvn * nx; vy = ty * (1 - FRICTION) + nvn * ny; vz = tz * (1 - FRICTION) + nvn * nz;
					prev[o] = x[o] - vx; prev[o + 1] = x[o + 1] - vy; prev[o + 2] = x[o + 2] - vz;
				}
			}
		}
	}

	private static double clamp(double v, double lo, double hi) { return v < lo ? lo : v > hi ? hi : v; }
}
