// Time path "Broken Time" models (docs/time-style.md, plan docs/superpowers/plans/2026-12-03-time-fracture-overhaul.md, task 2).
// Builds, paints, animates and exports the seven Time effect models of TimeFxEntity in Blockbench. Run through the Blockbench
// MCP eval_code (Blockbench.read this file, then run it as an async function), e.g.:
//
//   const txt = await new Promise(r => Blockbench.read(['C:\\Users\\v0mj\\Pictures\\Magic mod\\tools\\gen_time_shatter.js'], { readtype: 'text' }, f => r(f[0].content)));
//   const AF = Object.getPrototypeOf(async function () {}).constructor;
//   return await new AF('TS_ONLY', txt)(null);            // all seven; or (['crack', 'prism']) for a few
//
// Models (TimeFxEntity kinds): pane_dome (SLOW, DILATION, DOME), shatter_star (STOP), prism (STASIS), streak (GEARS),
// reassemble (REWIND, AGE), orbit_shards (ECHO, HASTE, FORESIGHT), crack (RIFT). Each gets its own tab "time_<name>" and writes
//   blockbench/time_<name>.bbmodel, geo/time_<name>.geo.json, animations/time_<name>.animation.json,
//   textures/entity/time/time_<name>.png (painted, glass part translucent) + time_<name>_glow.png (emissive mask).
// Units 1/16 block, y up, ground at y = 0, front = -z. Only cubes (GeckoLib cannot draw Blockbench meshes): every shard is a thin
// rotated cube, no round parts.
//
// BONE PREFIXES (read by client TimeRenderer): glass* = translucent pane (base pass), crack* = emissive crack (glow + bloom),
// ink* = opaque dark mass. EVERY bone holds cubes of exactly one prefix and no bone is the parent of another: a shard whose edge
// glows is two sibling bones (glass_s3 + crack_e3) with the same pivot and the same keyframes. No organiser bones.
// Clips: rise (once, 3 ticks: crack spreads / shards snap out), loop (looping), end (once, 6 ticks: shatter outward); reassemble
// also has rewind (3 s, the loop flown the other way round). TimeFxEntity today plays "loop" and (kind REWIND) "rewind".
// Paint: one atlas per model (64x64, dome and star 128x128): a few shared tiles (glass facets, glass edge, ink, crack side, crack
// cap) that all faces of one kind point at, so 100+ cubes need no big texture. Blockbench canvases only, no raw PNG writing.
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const D = Math.PI / 180;
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const frac = v => v - Math.floor(v);
const r3 = v => Math.round(v * 1000) / 1000;

// ---------------------------------------------------------------- vectors and rotation matrices (Blockbench: v' = Rz Ry Rx v)
const V = {
	add: (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]],
	sub: (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]],
	mul: (a, k) => [a[0] * k, a[1] * k, a[2] * k],
	dot: (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2],
	cross: (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]],
	len: a => Math.hypot(a[0], a[1], a[2]),
	norm: a => { const l = Math.hypot(a[0], a[1], a[2]) || 1; return [a[0] / l, a[1] / l, a[2] / l]; },
	lerp: (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t],
};
const IDM = [[1, 0, 0], [0, 1, 0], [0, 0, 1]];
const rotX = a => { const c = Math.cos(a * D), s = Math.sin(a * D); return [[1, 0, 0], [0, c, -s], [0, s, c]]; };
const rotY = a => { const c = Math.cos(a * D), s = Math.sin(a * D); return [[c, 0, s], [0, 1, 0], [-s, 0, c]]; };
const rotZ = a => { const c = Math.cos(a * D), s = Math.sin(a * D); return [[c, -s, 0], [s, c, 0], [0, 0, 1]]; };
const mm = (A, B) => A.map(r => [0, 1, 2].map(j => r[0] * B[0][j] + r[1] * B[1][j] + r[2] * B[2][j]));
const mv = (M, v) => [0, 1, 2].map(i => M[i][0] * v[0] + M[i][1] * v[1] + M[i][2] * v[2]);
/** The three Blockbench rotation angles (degrees) of a rotation matrix: M = Rz(c) Ry(b) Rx(a). */
function euler(M) {
	const sb = -M[2][0];
	let a, b, c;
	if (Math.abs(sb) < 0.99999) { b = Math.asin(sb); a = Math.atan2(M[2][1], M[2][2]); c = Math.atan2(M[1][0], M[0][0]); }
	else { b = sb > 0 ? Math.PI / 2 : -Math.PI / 2; a = 0; c = Math.atan2(-M[0][1], M[1][1]); }
	return [r3(a / D), r3(b / D), r3(c / D)];
}
/** A rotation whose local +y points along yd and whose local +z leans towards hint (x = y cross z). */
function basisFromY(yd, hint = [0, 1, 0]) {
	const y = V.norm(yd);
	let z = V.sub(hint, V.mul(y, V.dot(hint, y)));
	if (V.len(z) < 1e-3) { const alt = Math.abs(y[0]) < 0.9 ? [1, 0, 0] : [0, 0, 1]; z = V.sub(alt, V.mul(y, V.dot(alt, y))); }
	z = V.norm(z);
	const x = V.cross(y, z);
	return [[x[0], y[0], z[0]], [x[1], y[1], z[1]], [x[2], y[2], z[2]]];
}

// ---------------------------------------------------------------- scene helpers
let n = 0;
/** A top-level bone. The name's prefix (glass / crack / ink) is the render pass; origin is the pivot of its animation. */
function grp(name, origin = [0, 0, 0]) {
	const g = new Group({ name, origin: origin.map(r3), rotation: [0, 0, 0] });
	g.addTo();
	g.init();
	return g;
}
/**
 * A cube of kind glass | glassq (quiet pane, no cracks) | glassb (thick body, all four sides are glass) | ink | crack in bone g.
 * pivot + M (rotation matrix) is the frame of the shard, off the cube's centre in that frame, size = [x, y, z] in that frame,
 * extra a further turn of the cube alone. crack cubes are bars: long along their local y.
 */
function part(g, kind, pivot, M, off, size, extra) {
	const Mf = extra ? mm(M, extra) : M;
	const c = V.add(pivot, mv(M, off));
	const cube = new Cube({ name: kind + '_' + (n++), from: [0, 1, 2].map(i => r3(c[i] - size[i] / 2)), to: [0, 1, 2].map(i => r3(c[i] + size[i] / 2)),
		origin: c.map(r3), rotation: euler(Mf), box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
/** A crack bar from p0 to p1 (w across); hint is the direction its flat side should look to. */
function bar(g, p0, p1, w, hint = [0, 1, 0]) {
	const d = V.sub(p1, p0), len = V.len(d);
	if (len < 0.05) return null;
	return part(g, 'crack', V.lerp(p0, p1, 0.5), basisFromY(d, hint), [0, 0, 0], [w, len * 1.05, w]);
}
const rnd3 = r => V.norm([r() - 0.5, r() - 0.5, r() - 0.5]);

// ---------------------------------------------------------------- the models
let S = {}; // per model: the lists the clips need
const BUILD = {
	// ---- SLOW, DILATION, DOME: a faceted dome of flat panes with a fine web of cracks spreading from one impact. Radius 16, base at y = 0.
	pane_dome() {
		const R = 16, r = rng(7), rings = [[0, 22, 16], [22, 45, 12], [45, 66, 8], [66, 90, 5]];
		S.panes = [];
		let pi = 0;
		rings.forEach(([e0, e1, cnt], ri) => {
			const em = (e0 + e1) / 2 * D;
			for (let k = 0; k < cnt; k++) {
				const phi = (k + 0.5 * (ri % 2)) / cnt * Math.PI * 2;
				const nrm = [Math.cos(em) * Math.cos(phi), Math.sin(em), Math.cos(em) * Math.sin(phi)];
				const up = [-Math.sin(em) * Math.cos(phi), Math.cos(em), -Math.sin(em) * Math.sin(phi)];
				const w = 2 * R * Math.cos(em) * Math.sin(Math.PI / cnt) * (0.88 + r() * 0.08), h = R * (e1 - e0) * D * (0.88 + r() * 0.08);
				const c = V.mul(nrm, R), name = 'glass_p' + pi++;
				const g = grp(name, c);
				part(g, 'glass', c, basisFromY(up, nrm), [0, 0, 0], [w, h, 0.35], mm(rotX((r() - 0.5) * 5), rotY((r() - 0.5) * 5)));
				S.panes.push({ name, n: nrm, ring: ri });
			}
		});
		{ // the cap
			const c = [0, R, 0], name = 'glass_p' + pi++, g = grp(name, c);
			part(g, 'glass', c, basisFromY([1, 0, 0], [0, 1, 0]), [0, 0, 0], [3.4, 3.4, 0.35]);
			S.panes.push({ name, n: [0, 1, 0], ring: 3 });
		}
		// the web: an impact at 58 deg elevation, rays and forks walking over the sphere, two broken rings
		const web = grp('crack_web', [0, 0, 0]);
		const I = V.norm([Math.cos(58 * D) * Math.cos(40 * D), Math.sin(58 * D), Math.cos(58 * D) * Math.sin(40 * D)]);
		const t1 = V.norm(V.cross(I, [0, 1, 0])), t2 = V.cross(I, t1);
		const P = (u, w) => V.mul(u, R + 0.2 + w * 0.5);
		const step = (u, h, delta, jit) => {
			const c = Math.cos(delta * D), s = Math.sin(delta * D);
			const u2 = V.add(V.mul(u, c), V.mul(h, s)), h2 = V.sub(V.mul(h, c), V.mul(u, s));
			const cj = Math.cos(jit * D), sj = Math.sin(jit * D);
			return [u2, V.add(V.mul(h2, cj), V.mul(V.cross(u2, h2), sj))];
		};
		const walk = (u, h, steps, d0, w0) => {
			for (let s = 0; s < steps; s++) {
				const w = Math.max(0.5, w0 - 0.17 * s), [u2, h2] = step(u, h, d0 - s * 1.1, (r() - 0.5) * 50);
				if (u2[1] < 0.03) break;
				bar(web, P(u, w), P(u2, w), w, u);
				if (s === 1 && r() < 0.55) { // a fork
					const sgn = r() < 0.5 ? 1 : -1;
					let fu = u2, fh = step(u2, h2, 0, sgn * (35 + r() * 15))[1];
					for (let q = 0; q < 2; q++) { const [fu2, fh2] = step(fu, fh, 8, (r() - 0.5) * 40); if (fu2[1] < 0.03) break; bar(web, P(fu, 0.6), P(fu2, 0.6), 0.6, fu); fu = fu2; fh = fh2; }
				}
				u = u2; h = h2;
			}
		};
		for (let k = 0; k < 8; k++) {
			const psi = (k * 45 + (r() - 0.5) * 20) * D;
			walk(I, V.add(V.mul(t1, Math.cos(psi)), V.mul(t2, Math.sin(psi))), 5, 14, 1.3);
		}
		for (const rho of [15, 29]) {
			let prev = null;
			for (let k = 0; k <= 10; k++) {
				const psi = k / 10 * Math.PI * 2, dirv = V.add(V.mul(t1, Math.cos(psi)), V.mul(t2, Math.sin(psi)));
				const u = V.norm(V.add(V.mul(I, Math.cos(rho * D)), V.mul(dirv, Math.sin(rho * D))));
				if (prev && u[1] > 0.03 && prev[1] > 0.03 && r() > 0.22) bar(web, P(prev, 0.6), P(u, 0.6), 0.6, u);
				prev = u;
			}
		}
	},

	// ---- STOP: a huge radial crack star hanging flat above the caster (y = 48 px = 3 blocks), 15 shards frozen mid-burst around it.
	// The renderer scales x and z by the Stop radius, y stays: build at radius 16.
	shatter_star() {
		const Y = 48, r = rng(13);
		S.shards = [];
		const rays = grp('crack_rays', [0, Y, 0]);
		const W = [2.0, 1.5, 1.0, 0.6];
		for (let k = 0; k < 14; k++) {
			const a = (k / 14 * 360 + (r() - 0.5) * 10) * D, ext = 11 + r() * 4.5, perp = [-Math.sin(a), 0, Math.cos(a)];
			let p = [Math.cos(a) * 1.5, Y, Math.sin(a) * 1.5];
			for (let s = 0; s < 4; s++) {
				const r1 = 1.5 + (ext - 1.5) * (s + 1) / 4, lat = s === 3 ? 0 : (r() - 0.5) * 2.6;
				const q = [Math.cos(a) * r1 + perp[0] * lat, Y + (r() - 0.5) * 1.2, Math.sin(a) * r1 + perp[2] * lat];
				bar(rays, p, q, W[s]);
				if (s === 1 && k % 2 === 0) {
					const fa = a + (r() < 0.5 ? 1 : -1) * (30 + r() * 10) * D, fl = 3 + r() * 3;
					bar(rays, q, [q[0] + Math.cos(fa) * fl, Y + (r() - 0.5), q[2] + Math.sin(fa) * fl], 0.55);
				}
				p = q;
			}
		}
		for (const rad of [5.5, 9]) { // a broken web ring
			let prev = null;
			for (let k = 0; k <= 12; k++) {
				const a = k / 12 * Math.PI * 2 + rad, q = [Math.cos(a) * rad, Y + (r() - 0.5) * 0.8, Math.sin(a) * rad];
				if (prev && r() > 0.3) bar(rays, prev, q, 0.6);
				prev = q;
			}
		}
		for (const a of [0, 45, 90, 135]) { // the white hub
			const c = Math.cos(a * D), s = Math.sin(a * D);
			bar(rays, [-6 * c, Y, -6 * s], [6 * c, Y, 6 * s], 1.1);
		}
		const ink = grp('ink_core', [0, Y, 0]);
		for (let i = 0; i < 4; i++) part(ink, 'ink', [0, Y, 0], rotY(i * 45), [0, 0, 0], [9, 0.8, 2.4]);
		for (let i = 0; i < 15; i++) {
			const a = (i / 15 * 360 + r() * 10) * D, rho = 5 + r() * 6, C = [Math.cos(a) * rho, Y + (r() - 0.5) * 24, Math.sin(a) * rho];
			const rad = [Math.cos(a), 0, Math.sin(a)], tilt = (r() - 0.5) * 80 * D;
			const yd = V.norm(V.add(V.mul(V.add(V.mul(rad, Math.cos(tilt)), [0, Math.sin(tilt), 0]), 1), V.mul([-rad[2], 0, rad[0]], (r() - 0.5) * 0.9)));
			const M = basisFromY(yd, rnd3(r)), wd = 2.5 + r() * 2.5, ln = 5 + r() * 4.5;
			const gn = 'glass_s' + i, cn = 'crack_e' + i, gg = grp(gn, C), gc = grp(cn, C);
			part(gg, 'glass', C, M, [0, 0, 0], [wd, ln, 0.4]);
			part(gc, 'crack', C, M, [wd / 2, 0, 0], [0.55, ln * 0.96, 0.55]);
			if (r() < 0.5) part(gc, 'crack', C, M, [-wd / 2, 0, 0], [0.55, ln * 0.96, 0.55]);
			S.shards.push({ g: gn, c: cn, rad });
		}
	},

	// ---- STASIS: the target stands in a ring of six tall angular glass prisms leaning inward. Radius 10, y 0.8 .. ~34 (renderer scales y).
	prism() {
		const r = rng(19);
		S.pr = [];
		for (let i = 0; i < 6; i++) {
			const a = (i * 60 + (r() - 0.5) * 14) * D, d = 8 + r() * 1.5, P = [Math.cos(a) * d, 0.8, Math.sin(a) * d];
			const L = 22 + r() * 6, w = 4.2 + r() * 1.6, dp = 3.2 + r(), lam = (10 + r() * 5) * D;
			const inw = [-Math.cos(a), 0, -Math.sin(a)], sp = r() * Math.PI;
			const M = basisFromY([inw[0] * Math.sin(lam), Math.cos(lam), inw[2] * Math.sin(lam)], [Math.cos(sp), 0, Math.sin(sp)]);
			const gn = 'glass_p' + i, cn = 'crack_p' + i, gg = grp(gn, P), gc = grp(cn, P);
			part(gg, 'glassb', P, M, [0, L / 2, 0], [w, L, dp]);
			part(gg, 'glassb', P, M, [0, L + 2.0, 0], [w * 0.72, 5, dp * 0.7], mm(rotX(28), rotZ(8)));
			part(gc, 'crack', P, M, [w / 2, L / 2, dp / 2], [0.6, L * 0.96, 0.6]);
			part(gc, 'crack', P, M, [-w / 2, L / 2, -dp / 2], [0.6, L * 0.96, 0.6]);
			part(gc, 'crack', P, M, [0, L * 0.46, 0], [0.9, L * 0.7, 0.9], rotZ(3));
			part(gc, 'crack', P, M, [0.7, L * 0.64, 0], [0.5, L * 0.3, 0.5], rotZ(-18));
			S.pr.push({ g: gn, c: cn, inw });
		}
		const ink = grp('ink_base', [0, 0, 0]);
		for (let k = 0; k < 8; k++) {
			const a = (k * 45 + 10) * D;
			part(ink, 'ink', [Math.cos(a) * 9.5, 0.5, Math.sin(a) * 9.5], rotY(k * 45 + 100), [0, 0, 0], [5, 0.8, 2.2], rotZ((r() - 0.5) * 8));
		}
	},

	// ---- GEARS (Accelerate): a fan of thin shards stretched into streaks, all pointing -z, flat over the ground. Radius ~16.
	streak() {
		const r = rng(23);
		S.st = [];
		const mk = (i, S0, d, len, w, y) => {
			const gn = 'glass_k' + i, cn = 'crack_k' + i, gg = grp(gn, S0), gc = grp(cn, S0);
			const M = basisFromY(d, [0, 1, 0]), lt = len * 0.55, lh = len - lt;
			part(gg, 'glass', S0, M, [0, lt / 2, 0], [w * 0.35, lt, 0.4]);
			part(gg, 'glass', S0, M, [0, lt + lh / 2 - 0.4, 0], [w, lh, 0.4]);
			part(gg, 'glass', S0, M, [0, len + w * 0.2, 0], [w * 0.72, w * 0.72, 0.4], rotZ(45));
			part(gc, 'crack', S0, M, [0, len / 2, 0], [0.55, len, 0.55]);
			S.st.push({ g: gn, c: cn, d });
		};
		let i = 0;
		for (let k = 0; k < 20; k++, i++) {
			const psi = ((k / 19 - 0.5) * 70 + (r() - 0.5) * 6) * D, d = [Math.sin(psi), 0, -Math.cos(psi)], len = 9 + r() * 9;
			mk(i, [Math.sin(psi) * 3, 0.5 + r() * 3, 11 - Math.cos(psi) * 3], d, len, 1.4 + r() * 1.6);
		}
		for (let k = 0; k < 8; k++, i++) { // parallel speed lines at the sides
			const x = (k < 4 ? 1 : -1) * (7.5 + (k % 4) * 1.7 + r()), len = 8 + r() * 7;
			mk(i, [x, 0.5 + r() * 3, 6 - r() * 3], [0, 0, -1], len, 1 + r());
		}
	},

	// ---- REWIND, AGE: twelve shards spiral inward and join a small glass gem (the clips fly them; rest pose = cluster at the gem).
	// Footprint radius ~11, centre at y = 8.
	reassemble() {
		const r = rng(31);
		S.sh = [];
		for (let i = 0; i < 12; i++) {
			const P = [(r() - 0.5) * 4, 8 + (r() - 0.5) * 4, (r() - 0.5) * 4], M = basisFromY(rnd3(r), rnd3(r)), sz = [1.4 + r() * 1.4, 4.2 + r() * 3, 0.45];
			const gn = 'glass_r' + i, cn = 'crack_r' + i, gg = grp(gn, P), gc = grp(cn, P);
			part(gg, 'glass', P, M, [0, 0, 0], sz);
			part(gc, 'crack', P, M, [sz[0] / 2, 0, 0], [0.5, sz[1] * 0.95, 0.5]);
			S.sh.push({ g: gn, c: cn, th: r() * Math.PI * 2, Rm: 9 + r() * 2.5, hh: (r() - 0.5) * 12, tx: (r() < 0.5 ? -1 : 1) * 360, tz: (r() < 0.5 ? -1 : 1) * 180,
				phase: i / 12, out: rnd3(r) });
		}
		const C = [0, 8, 0], gg = grp('glass_gem', C), gc = grp('crack_gem', C);
		for (let k = 0; k < 3; k++) part(gg, 'glassb', C, rotY(k * 60), [0, 0, 0], [4.4, 7.5, 0.9]);
		part(gg, 'glassb', C, IDM, [0, 0, 0], [2.6, 2.6, 2.6], mm(rotY(45), rotX(45)));
		part(gc, 'crack', C, IDM, [0, 0, 0], [1.1, 9, 1.1]);
		part(gc, 'crack', C, IDM, [0, 0, 0], [1.1, 6, 1.1], rotZ(90));
	},

	// ---- ECHO, HASTE, FORESIGHT: four shards orbit the origin (the renderer puts it at the effect's height), one afterimage pane behind.
	orbit_shards() {
		const r = rng(41), R = 12.5, Ys = [-3, 2, -1, 3.5];
		S.o = [];
		for (let i = 0; i < 4; i++) {
			const a = (i * 90 + (r() - 0.5) * 16) * D, nrm = [Math.sin(a), 0, Math.cos(a)], tan = [Math.cos(a), 0, -Math.sin(a)];
			const C = [nrm[0] * R, Ys[i], nrm[2] * R], M = basisFromY(V.add([0, 1, 0], V.mul(tan, (i % 2 ? 1 : -1) * 0.22)), nrm);
			const gn = 'glass_o' + i, cn = 'crack_o' + i, gg = grp(gn, [0, 0, 0]), gc = grp(cn, [0, 0, 0]);
			part(gg, 'glass', C, M, [0, 0, 0], [3.2, 6.5, 0.5]);
			part(gc, 'crack', C, M, [1.6, 0, 0], [0.5, 6.3, 0.5]);
			if (i % 2 === 0) part(gc, 'crack', C, M, [-1.6, 0, 0], [0.5, 6.3, 0.5]);
			S.o.push({ g: gn, c: cn, y: Ys[i], ph: i * 1.7 });
			if (i === 0) {
				const ag = a - 32 * D, gn2 = [Math.sin(ag), 0, Math.cos(ag)], C2 = [gn2[0] * (R - 0.5), 1, gn2[2] * (R - 0.5)];
				part(grp('glass_ghost', [0, 0, 0]), 'glassq', C2, basisFromY([0, 1, 0], gn2), [0, 0, 0], [5, 9, 0.4]);
			}
		}
	},

	// ---- RIFT: a tall jagged vertical crack hanging in the air, dark inside, bright edges. Centre at y = 0 (the entity sits at +1 block), 32 px high (about 46 with the fissures).
	crack() {
		const r = rng(53), H = 32, N = 8;
		S.f = [];
		const sx = [0, 2.5, -2, 3, -2.6, 2.2, -1.8, 1.4, 0], Wh = v => 3.4 * Math.pow(Math.sin(Math.PI * v), 0.8);
		const Lp = [], Rp = [];
		for (let j = 0; j <= N; j++) {
			const v = j / N, y = -H / 2 + H * v, w = Wh(v);
			Lp.push([sx[j] - w + (r() - 0.5) * 0.8, y, (r() - 0.5) * 1.2]);
			Rp.push([sx[j] + w + (r() - 0.5) * 0.8, y, (r() - 0.5) * 1.2]);
		}
		const main = grp('crack_main', [0, 0, 0]), br = grp('crack_branch', [0, 0, 0]), ink = grp('ink_lens', [0, 0, 0]);
		for (let j = 0; j < N; j++) {
			const wv = 0.7 + 0.8 * Math.sin(Math.PI * (j + 0.5) / N);
			bar(main, Lp[j], Lp[j + 1], wv, [0, 0, 1]);
			bar(main, Rp[j], Rp[j + 1], wv, [0, 0, 1]);
			const m = V.lerp(V.lerp(Lp[j], Lp[j + 1], 0.5), V.lerp(Rp[j], Rp[j + 1], 0.5), 0.5), a = V.lerp(Lp[j], Rp[j], 0.5), b = V.lerp(Lp[j + 1], Rp[j + 1], 0.5);
			const wid = Math.max(0.8, (V.lerp(Rp[j], Rp[j + 1], 0.5)[0] - V.lerp(Lp[j], Lp[j + 1], 0.5)[0]) - 0.6), d = V.sub(b, a);
			part(ink, 'ink', m, basisFromY(d, [0, 0, 1]), [0, 0, 0], [wid, V.len(d) * 1.06, 1.2]);
		}
		for (const [s, top] of [[0, 1], [1, 0]]) { // the fissure running out of each tip
			let p = top ? [sx[N], H / 2, 0] : [sx[0], -H / 2, 0];
			for (let q = 0; q < 2; q++) {
				const nx = [p[0] + (r() - 0.5) * 3.5, p[1] + (top ? 1 : -1) * (2 + r() * 1.5), (r() - 0.5)];
				bar(main, p, nx, 0.55 - q * 0.1, [0, 0, 1]);
				p = nx;
			}
		}
		for (let k = 0; k < 8; k++) { // branches off the edges
			const j = 1 + Math.floor(r() * (N - 1)), side = k % 2 ? 1 : -1, from = side > 0 ? Rp[j] : Lp[j];
			let p = from;
			for (let q = 0; q < (r() < 0.4 ? 2 : 1); q++) {
				const ang = (side > 0 ? 0 : 180 + 0) * D + (r() - 0.5) * 100 * D, len = 2.5 + r() * 3.5;
				const nx = [p[0] + Math.cos(ang) * len, p[1] + Math.sin(ang) * len * (r() < 0.5 ? 1 : -1) * 0.8, p[2] + (r() - 0.5) * 1.5];
				bar(br, p, nx, 0.6 - q * 0.1, [0, 0, 1]);
				p = nx;
			}
		}
		for (const a of [0, 55, 125]) { // a flare where it is widest
			const c = Math.cos(a * D), s = Math.sin(a * D);
			bar(main, [-5 * c, -5 * s * 1.0, 0.2], [5 * c, 5 * s, 0.2], 0.8, [0, 0, 1]);
		}
		for (let i = 0; i < 8; i++) { // glass splinters hanging round it
			const side = i % 2 ? 1 : -1, C = [side * (4.5 + r() * 6.5), (r() - 0.5) * 36, (r() - 0.5) * 10];
			const yd = V.norm([(r() - 0.5) * 0.9, 1, (r() - 0.5) * 0.5]), M = basisFromY(yd, [0, 0, 1]), wd = 1.6 + r() * 1.4, ln = 3 + r() * 3;
			const gn = 'glass_f' + i, gg = grp(gn, C);
			part(gg, 'glass', C, M, [0, 0, 0], [wd, ln, 0.35]);
			let cn = null;
			if (i < 6) { cn = 'crack_f' + i; part(grp(cn, C), 'crack', C, M, [wd / 2, 0, 0], [0.5, ln * 0.95, 0.5]); }
			S.f.push({ g: gn, c: cn, dir: V.norm([C[0], C[1] * 0.3, C[2] + 2]) });
		}
	},
};
const T_OF = { pane_dome: 2, shatter_star: 2 }; // texture scale (the rest 64x64)
const BOUNDS = { pane_dome: [3, 2, 3], shatter_star: [3, 4, 3], prism: [1.5, 2.5, 1.5], streak: [2, 1, 2], reassemble: [1, 1.2, 1], orbit_shards: [1.5, 1, 1.5], crack: [1.5, 3, 1] };

// ---------------------------------------------------------------- paint: one atlas, shared tiles
// tile rects at 64x64 scale: [x, y, w, h]; every pixel count is multiplied by T
const TILE = { glass: [[0, 0, 16, 16], [16, 0, 16, 16], [32, 0, 16, 16], [48, 0, 16, 16]], edge: [0, 16, 16, 4], ink: [16, 16, 16, 16], side: [32, 16, 8, 16], cap: [40, 16, 4, 4] };
const PAL = ['#2B3BFF', '#4F6BFF', '#8FA8FF', '#C2CEFF', '#F2F5FF']; // crack ramp: edge .. core
const hx = c => [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)];
function put(ctx, x, y, col, a = 1) { ctx.clearRect(x, y, 1, 1); ctx.globalAlpha = a; ctx.fillStyle = col; ctx.fillRect(x, y, 1, 1); ctx.globalAlpha = 1; }
function mix(a, b, t) { const A = hx(a), B = hx(b); return 'rgb(' + [0, 1, 2].map(i => Math.round(A[i] + (B[i] - A[i]) * t)).join(',') + ')'; }
function line(fn, x0, y0, x1, y1) { // Bresenham
	x0 = Math.round(x0); y0 = Math.round(y0); x1 = Math.round(x1); y1 = Math.round(y1);
	const dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
	let e = dx + dy;
	for (let k = 0; k < 400; k++) { fn(x0, y0); if (x0 === x1 && y0 === y1) break; const e2 = 2 * e; if (e2 >= dy) { e += dy; x0 += sx; } if (e2 <= dx) { e += dx; y0 += sy; } }
}
// ---- soft shading (as in gen_life_painted.js): stable hash and smooth value noise, no per-pixel random
function hash(a, b, c) { let h = Math.imul(a * 374761393 + b * 668265263 + c * 2147483647, 1274126177); h ^= h >>> 13; h = Math.imul(h, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; }
const fade = t => t * t * (3 - 2 * t);
function vnoise(x, y, z) {
	const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z), xf = fade(x - xi), yf = fade(y - yi), zf = fade(z - zi);
	const L = (a, b, t) => a + (b - a) * t, c = (dx, dy, dz) => hash(xi + dx, yi + dy + 7919, zi + dz + 104729);
	return L(L(L(c(0, 0, 0), c(1, 0, 0), xf), L(c(0, 1, 0), c(1, 1, 0), xf), yf), L(L(c(0, 0, 1), c(1, 0, 1), xf), L(c(0, 1, 1), c(1, 1, 1), xf), yf), zf);
}
const fbm = (x, y, z, s) => 0.65 * vnoise(x / s, y / s, z / s) + 0.35 * vnoise(x / (s / 2) + 31, y / (s / 2), z / (s / 2));

// Glass: small, calm facets (six sites from r as before, so the web below keeps its place, plus four from the hash), facet
// tints close together, one in-between step where two facets meet, a thin facet line, a soft rim with only faintly lighter corners.
const FACET_A = [0.24, 0.28, 0.31, 0.25, 0.29, 0.26, 0.3, 0.27, 0.25, 0.29];
const FACET_M = [0.18, 0.06, 0.12, 0.2, 0.08, 0.14, 0.1, 0.16, 0.04, 0.12]; // share of #2B3BFF in the #161433 tint
function paintGlass(ctx, gl, rect, T, variant, r) {
	const [X, Y, W, H] = rect.map(v => v * T);
	const sites = []; for (let i = 0; i < 6; i++) sites.push([r() * W, r() * H]);
	for (let i = 0; i < 4; i++) sites.push([(0.1 + 0.8 * hash(variant, i, 11)) * W, (0.1 + 0.8 * hash(variant, i, 23)) * H]);
	const lineW = 0.9 * Math.pow(T, 0.6);
	for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) {
		let b1 = 1e9, b2 = 1e9, bi = 0, bj = 0;
		sites.forEach((s, k) => { const d = Math.hypot(s[0] - i, s[1] - j); if (d < b1) { b2 = b1; bj = bi; b1 = d; bi = k; } else if (d < b2) { b2 = d; bj = k; } });
		const rim = i < T || j < T || i >= W - T || j >= H - T, corner = (i < 2 * T || i >= W - 2 * T) && (j < 2 * T || j >= H - 2 * T);
		if (rim) { put(ctx, X + i, Y + j, corner ? '#C2CEFF' : '#8FA8FF', corner ? 0.85 : 0.8); put(gl, X + i, Y + j, '#1E29B3', corner ? 1 : 0.8); }
		else if (b2 - b1 < lineW) put(ctx, X + i, Y + j, '#8FA8FF', 0.4);
		else if (b2 - b1 < lineW + 1.2 * T) { // the in-between step: halfway to the neighbour facet, a touch toward the line
			const m = (FACET_M[bi] + FACET_M[bj]) / 2 + 0.06, a = (FACET_A[bi] + FACET_A[bj]) / 2 + 0.03;
			put(ctx, X + i, Y + j, mix('#161433', '#2B3BFF', m), a);
		}
		else put(ctx, X + i, Y + j, mix('#161433', '#2B3BFF', FACET_M[bi]), FACET_A[bi]);
	}
	if (variant >= 2) { // a fine crack web: forked lines from the rim (thin, one pixel)
		const web = (x, y) => { if (x > T && y > T && x < W - T - 1 && y < H - T - 1) { put(ctx, X + x, Y + y, '#C2CEFF', 0.85); put(gl, X + x, Y + y, '#2B3BFF', 1); } };
		for (let k = 0; k < variant; k++) {
			const a = r() * Math.PI * 2, sx = W / 2 + Math.cos(a) * W * 0.5, sy = H / 2 + Math.sin(a) * H * 0.5;
			const ex = W / 2 + (r() - 0.5) * W * 0.3, ey = H / 2 + (r() - 0.5) * H * 0.3;
			line(web, sx, sy, ex, ey);
			const fa = Math.atan2(ey - sy, ex - sx) + (r() < 0.5 ? 1 : -1) * 0.7, mx = (sx + ex) / 2, my = (sy + ey) / 2;
			line(web, mx, my, mx + Math.cos(fa) * W * 0.28, my + Math.sin(fa) * H * 0.28);
		}
	}
}
function paintEdge(ctx, gl, rect, T) {
	const [X, Y, W, H] = rect.map(v => v * T);
	for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) {
		const mid = j >= H / 2 - T / 2 && j < H / 2 + T / 2;
		put(ctx, X + i, Y + j, mid ? '#F2F5FF' : '#8FA8FF', 0.9);
		put(gl, X + i, Y + j, mid ? '#2B3BFF' : '#1E29B3', 1);
	}
}
/** Ink: a calm dark, deepest in the middle, one step lighter toward the left and right sides, the lightest tone only in a thin
 *  outer strip. Across the width only, so stacked ink cubes (the rift lens) run together without bands; a soft wobble
 *  (smooth noise, no per-pixel random) bends the band edges. */
function paintInk(ctx, rect, T) {
	const [X, Y, W, H] = rect.map(v => v * T);
	for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) {
		const rr = Math.abs((i + 0.5) / W - 0.5) * 2 + 0.2 * (fbm(i, j, 3, 4 * T) - 0.5);
		put(ctx, X + i, Y + j, rr < 0.6 ? '#0B0A1A' : rr < 0.92 ? '#161433' : '#1E1C4A', 1);
	}
}
/** Crack bar sides: a smooth ramp across the bar (white core, blue rim) that fades softly toward both ends; no speckle. */
function paintCrackSide(ctx, gl, rect, T) {
	const [X, Y, W, H] = rect.map(v => v * T);
	for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) {
		const d = Math.abs((i + 0.5) / W - 0.5) * 2, t = Math.min((j + 0.5) / H, 1 - (j + 0.5) / H) * 2;
		const v = 4.2 * (1 - Math.pow(d, 1.6)) * Math.min(1, 0.45 + t / 0.5);
		const k = clamp(Math.round(v), 0, 4);
		put(ctx, X + i, Y + j, PAL[k], 1); put(gl, X + i, Y + j, PAL[k], 1);
	}
}
function paintCrackCap(ctx, gl, rect, T) {
	const [X, Y, W, H] = rect.map(v => v * T);
	for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) {
		const edge = i < T || j < T || i >= W - T || j >= H - T;
		put(ctx, X + i, Y + j, edge ? '#8FA8FF' : '#F2F5FF', 1); put(gl, X + i, Y + j, edge ? '#8FA8FF' : '#F2F5FF', 1);
	}
}
/** Every cube face to the tile of its kind, then the textures. */
function paintModel(name, T) {
	const W = 64 * T;
	Project.texture_width = W; Project.texture_height = W;
	const mk = () => { const cv = document.createElement('canvas'); cv.width = W; cv.height = W; return cv; };
	const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), gl = gv.getContext('2d'), r = rng(99 + name.length);
	TILE.glass.forEach((rc, v) => paintGlass(ctx, gl, rc, T, v, r));
	paintEdge(ctx, gl, TILE.edge, T); paintInk(ctx, TILE.ink, T); paintCrackSide(ctx, gl, TILE.side, T); paintCrackCap(ctx, gl, TILE.cap, T);
	const uv = rc => { const [x, y, w, h] = rc.map(v => v * T); return [x, y, x + w, y + h]; };
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	new Texture({ name: name + '_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
	for (const c of Cube.all) {
		const kind = c.name.split('_')[0], variant = kind === 'glassq' ? 0 : parseInt(c.name.split('_')[1]) % 4;
		for (const d of ['north', 'south', 'east', 'west', 'up', 'down']) {
			const big = d === 'north' || d === 'south', cap = d === 'up' || d === 'down';
			let rc;
			if (kind === 'ink') rc = TILE.ink;
			else if (kind === 'crack') rc = cap ? TILE.cap : TILE.side;
			else if (kind === 'glassb') rc = cap ? TILE.edge : TILE.glass[variant];
			else rc = big ? TILE.glass[variant] : TILE.edge;
			c.faces[d].uv = uv(rc);
			c.faces[d].texture = tex.uuid;
		}
	}
	Canvas.updateAll();
	return W + 'x' + W;
}

// ---------------------------------------------------------------- clips
let GM = {}, seen = new Set();
const sc = k => [k, k, k];
function K(a, bone, ch, t, v, interp = 'linear') {
	const g = GM[bone];
	if (!g) throw new Error('no bone ' + bone);
	t = r3(t);
	const id = a.name + '|' + bone + '|' + ch + '|' + t;
	if (seen.has(id)) return;
	seen.add(id);
	a.getBoneAnimator(g).addKeyframe({ channel: ch, time: t, interpolation: interp, data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }] });
}
/** The same keyframe on several bones (a shard = its glass bone + its crack bone). */
function KK(a, bones, ch, t, v, interp) { for (const b of bones) if (b) K(a, b, ch, t, v, interp); }
/** Keys of a cycle u = frac(phase + dir t / L): N regular samples plus a pair 10 ms either side of every wrap (f must be ~hidden at u = 0 and 1). */
function cycle(a, bones, L, N, phase, dir, f) {
	const ts = new Set();
	for (let i = 0; i <= N; i++) ts.add(r3(i * L / N));
	for (let m = -2; m <= 3; m++) { const t = (m - phase) * L / dir; if (t > 0.02 && t < L - 0.02) { ts.add(r3(t - 0.01)); ts.add(r3(t + 0.01)); } }
	for (const t of [...ts].sort((p, q) => p - q)) {
		const s = f(frac(phase + dir * t / L));
		if (s.pos) KK(a, bones, 'position', t, s.pos);
		if (s.rot) KK(a, bones, 'rotation', t, s.rot);
		if (s.sc) KK(a, bones, 'scale', t, s.sc);
	}
}
const CLIPS = {
	pane_dome(A) {
		const r = rng(5), web = 'crack_web';
		for (const p of S.panes) {
			const s = r() < 0.5 ? 1 : -1, amp = 0.2 + r() * 0.2, d = p.ring * 0.012;
			K(A.loop, p.name, 'position', 0, [0, 0, 0], 'catmullrom'); K(A.loop, p.name, 'position', 1, V.mul(p.n, amp * s), 'catmullrom'); K(A.loop, p.name, 'position', 2, [0, 0, 0], 'catmullrom');
			K(A.loop, p.name, 'rotation', 0, [0, 0, 0], 'catmullrom'); K(A.loop, p.name, 'rotation', 1, [(r() - 0.5) * 1.4, (r() - 0.5) * 1.4, (r() - 0.5) * 1.4], 'catmullrom'); K(A.loop, p.name, 'rotation', 2, [0, 0, 0], 'catmullrom');
			K(A.rise, p.name, 'position', 0, V.mul(p.n, -4)); K(A.rise, p.name, 'position', d + 0.09, V.mul(p.n, 0.8)); K(A.rise, p.name, 'position', 0.15, [0, 0, 0]);
			K(A.rise, p.name, 'scale', 0, sc(0.25)); K(A.rise, p.name, 'scale', d + 0.09, sc(1.05)); K(A.rise, p.name, 'scale', 0.15, sc(1));
			K(A.end, p.name, 'position', 0, [0, 0, 0]); K(A.end, p.name, 'position', 0.3, V.mul(p.n, 9 + r() * 8));
			K(A.end, p.name, 'rotation', 0, [0, 0, 0]); K(A.end, p.name, 'rotation', 0.3, [(r() - 0.5) * 120, (r() - 0.5) * 120, (r() - 0.5) * 120]);
			K(A.end, p.name, 'scale', 0, sc(1)); K(A.end, p.name, 'scale', 0.2, sc(0.9)); K(A.end, p.name, 'scale', 0.3, sc(0.05));
		}
		K(A.loop, web, 'scale', 0, sc(1), 'catmullrom'); K(A.loop, web, 'scale', 1, sc(1.004), 'catmullrom'); K(A.loop, web, 'scale', 2, sc(1), 'catmullrom');
		K(A.rise, web, 'scale', 0, sc(0.02)); K(A.rise, web, 'scale', 0.1, sc(1.05)); K(A.rise, web, 'scale', 0.15, sc(1));
		K(A.end, web, 'scale', 0, sc(1)); K(A.end, web, 'scale', 0.1, sc(1.1)); K(A.end, web, 'scale', 0.3, sc(0.02));
	},
	shatter_star(A) {
		const r = rng(17), rays = 'crack_rays', ink = 'ink_core';
		for (const s of S.shards) {
			const b = [s.g, s.c], amp = 0.6 + r() * 0.5;
			KK(A.loop, b, 'position', 0, [0, 0, 0], 'catmullrom'); KK(A.loop, b, 'position', 1, V.mul(s.rad, amp), 'catmullrom'); KK(A.loop, b, 'position', 2, [0, 0, 0], 'catmullrom');
			const rr = [(r() - 0.5) * 3, (r() - 0.5) * 4, (r() - 0.5) * 3];
			KK(A.loop, b, 'rotation', 0, [0, 0, 0], 'catmullrom'); KK(A.loop, b, 'rotation', 1, rr, 'catmullrom'); KK(A.loop, b, 'rotation', 2, [0, 0, 0], 'catmullrom');
			KK(A.rise, b, 'position', 0, V.mul(s.rad, -8)); KK(A.rise, b, 'position', 0.1, V.mul(s.rad, 1.5)); KK(A.rise, b, 'position', 0.15, [0, 0, 0]);
			KK(A.rise, b, 'scale', 0, sc(0.2)); KK(A.rise, b, 'scale', 0.1, sc(1.05)); KK(A.rise, b, 'scale', 0.15, sc(1));
			KK(A.end, b, 'position', 0, [0, 0, 0]); KK(A.end, b, 'position', 0.3, V.add(V.mul(s.rad, 6 + r() * 4), [0, (r() - 0.5) * 8, 0]));
			KK(A.end, b, 'rotation', 0, [0, 0, 0]); KK(A.end, b, 'rotation', 0.3, [(r() - 0.5) * 240, (r() - 0.5) * 240, (r() - 0.5) * 240]);
			KK(A.end, b, 'scale', 0, sc(1)); KK(A.end, b, 'scale', 0.2, sc(0.9)); KK(A.end, b, 'scale', 0.3, sc(0.05));
		}
		K(A.loop, rays, 'scale', 0, sc(1), 'catmullrom'); K(A.loop, rays, 'scale', 1, sc(1.01), 'catmullrom'); K(A.loop, rays, 'scale', 2, sc(1), 'catmullrom');
		K(A.loop, ink, 'scale', 0, sc(1), 'catmullrom'); K(A.loop, ink, 'scale', 1, sc(1.03), 'catmullrom'); K(A.loop, ink, 'scale', 2, sc(1), 'catmullrom');
		K(A.rise, rays, 'scale', 0, sc(0.02)); K(A.rise, rays, 'scale', 0.1, sc(1.08)); K(A.rise, rays, 'scale', 0.15, sc(1));
		K(A.rise, ink, 'scale', 0, sc(0.02)); K(A.rise, ink, 'scale', 0.1, sc(1.1)); K(A.rise, ink, 'scale', 0.15, sc(1));
		K(A.end, rays, 'scale', 0, sc(1)); K(A.end, rays, 'scale', 0.1, sc(1.15)); K(A.end, rays, 'scale', 0.3, sc(0.02));
		K(A.end, ink, 'scale', 0, sc(1)); K(A.end, ink, 'scale', 0.2, sc(0.02));
	},
	prism(A) {
		S.pr.forEach((p, i) => {
			const b = [p.g, p.c], s = i % 2 ? 1 : -1, d = i * 0.01;
			KK(A.loop, b, 'rotation', 0, [0, 0, 0], 'catmullrom'); KK(A.loop, b, 'rotation', 2, [p.inw[2] * 0.9 * s, 0, -p.inw[0] * 0.9 * s], 'catmullrom'); KK(A.loop, b, 'rotation', 4, [0, 0, 0], 'catmullrom');
			KK(A.rise, b, 'scale', 0, [1, 0.02, 1]); KK(A.rise, b, 'scale', d + 0.08, [1, 1.08, 1]); KK(A.rise, b, 'scale', 0.15, sc(1));
			KK(A.end, b, 'rotation', 0, [0, 0, 0]); KK(A.end, b, 'rotation', 0.3, [-p.inw[2] * 25, 0, p.inw[0] * 25]);
			KK(A.end, b, 'position', 0, [0, 0, 0]); KK(A.end, b, 'position', 0.3, [0, 4, 0]);
			KK(A.end, b, 'scale', 0, sc(1)); KK(A.end, b, 'scale', 0.2, sc(0.9)); KK(A.end, b, 'scale', 0.3, sc(0.05));
		});
		K(A.loop, 'ink_base', 'scale', 0, sc(1)); K(A.loop, 'ink_base', 'scale', 4, sc(1));
		K(A.rise, 'ink_base', 'scale', 0, sc(0.1)); K(A.rise, 'ink_base', 'scale', 0.1, sc(1));
		K(A.end, 'ink_base', 'scale', 0, sc(1)); K(A.end, 'ink_base', 'scale', 0.2, sc(0.02));
	},
	streak(A) {
		S.st.forEach((s, i) => {
			const b = [s.g, s.c], phase = frac(i * 0.381);
			cycle(A.loop, b, 2, 8, phase, 1, u => ({ pos: V.mul(s.d, -4 + 12 * u), sc: sc(Math.max(0.02, Math.pow(Math.sin(Math.PI * u), 0.6))) }));
			KK(A.rise, b, 'position', 0, V.mul(s.d, -6)); KK(A.rise, b, 'position', 0.15, [0, 0, 0]);
			KK(A.rise, b, 'scale', 0, sc(0.2)); KK(A.rise, b, 'scale', 0.1, sc(1.05)); KK(A.rise, b, 'scale', 0.15, sc(1));
			KK(A.end, b, 'position', 0, [0, 0, 0]); KK(A.end, b, 'position', 0.3, V.mul(s.d, 14));
			KK(A.end, b, 'scale', 0, sc(1)); KK(A.end, b, 'scale', 0.2, sc(0.9)); KK(A.end, b, 'scale', 0.3, sc(0.05));
		});
	},
	reassemble(A) {
		const L = 3;
		const env = u => u < 0.12 ? u / 0.12 : u > 0.9 ? (1 - u) / 0.1 : 1;
		const fly = (s, u) => { const k = 1 - u, th = s.th + 2 * Math.PI * 1.25 * k, rho = s.Rm * k; return { pos: [Math.cos(th) * rho, s.hh * k, Math.sin(th) * rho], rot: [s.tx * k, 0, s.tz * k], sc: sc(Math.max(0.02, env(u))) }; };
		for (const s of S.sh) {
			const b = [s.g, s.c];
			cycle(A.loop, b, L, 16, s.phase, 1, u => fly(s, u));
			cycle(A.rewind, b, L, 16, s.phase, -1, u => fly(s, u));
			KK(A.rise, b, 'scale', 0, sc(0.02)); KK(A.rise, b, 'scale', 0.1, sc(1)); KK(A.rise, b, 'scale', 0.15, sc(1));
			KK(A.end, b, 'position', 0, [0, 0, 0]); KK(A.end, b, 'position', 0.3, V.mul(s.out, 12));
			KK(A.end, b, 'scale', 0, sc(1)); KK(A.end, b, 'scale', 0.2, sc(0.8)); KK(A.end, b, 'scale', 0.3, sc(0.02));
		}
		for (const a of [A.loop, A.rewind]) for (const gb of ['glass_gem', 'crack_gem']) for (let k = 0; k < 4; k++) {
			K(a, gb, 'scale', k * 0.75, sc(1)); K(a, gb, 'scale', k * 0.75 + 0.1, sc(1.12));
			if (k === 3) K(a, gb, 'scale', 3, sc(1));
		}
		for (const gb of ['glass_gem', 'crack_gem']) {
			K(A.rise, gb, 'scale', 0, sc(0.02)); K(A.rise, gb, 'scale', 0.1, sc(1.25)); K(A.rise, gb, 'scale', 0.15, sc(1));
			K(A.end, gb, 'scale', 0, sc(1)); K(A.end, gb, 'scale', 0.1, sc(1.5)); K(A.end, gb, 'scale', 0.3, sc(0.02));
		}
	},
	orbit_shards(A) {
		const all = [];
		for (const o of S.o) {
			all.push(o.g, o.c);
			for (let t = 0; t <= 6; t += 0.5) KK(A.loop, [o.g, o.c], 'position', t, [0, 1.1 * Math.sin(Math.PI * t + o.ph), 0]);
		}
		all.push('glass_ghost');
		for (const b of all) {
			K(A.loop, b, 'rotation', 0, [0, 0, 0]); K(A.loop, b, 'rotation', 3, [0, 180, 0]); K(A.loop, b, 'rotation', 6, [0, 360, 0]);
			K(A.rise, b, 'scale', 0, sc(0.02)); K(A.rise, b, 'scale', 0.1, sc(1.1)); K(A.rise, b, 'scale', 0.15, sc(1));
			K(A.end, b, 'rotation', 0, [0, 0, 0]); K(A.end, b, 'rotation', 0.3, [0, 90, 0]);
			K(A.end, b, 'position', 0, [0, 0, 0]); K(A.end, b, 'position', 0.3, [0, 3, 0]);
			K(A.end, b, 'scale', 0, sc(1)); K(A.end, b, 'scale', 0.2, sc(0.9)); K(A.end, b, 'scale', 0.3, sc(0.02));
		}
	},
	crack(A) {
		const r = rng(61), body = ['crack_main', 'ink_lens'];
		KK(A.loop, body, 'scale', 0, sc(1), 'catmullrom'); KK(A.loop, body, 'scale', 0.5, [1.04, 1, 1], 'catmullrom'); KK(A.loop, body, 'scale', 1, sc(1), 'catmullrom');
		K(A.loop, 'crack_branch', 'scale', 0, sc(1), 'catmullrom'); K(A.loop, 'crack_branch', 'scale', 0.5, sc(1.05), 'catmullrom'); K(A.loop, 'crack_branch', 'scale', 1, sc(1), 'catmullrom');
		KK(A.rise, body, 'scale', 0, [0.1, 0.02, 1]); KK(A.rise, body, 'scale', 0.08, [1, 1.12, 1]); KK(A.rise, body, 'scale', 0.15, sc(1));
		K(A.rise, 'crack_branch', 'scale', 0, sc(0.02)); K(A.rise, 'crack_branch', 'scale', 0.05, sc(0.02)); K(A.rise, 'crack_branch', 'scale', 0.12, sc(1.1)); K(A.rise, 'crack_branch', 'scale', 0.15, sc(1));
		KK(A.end, body, 'scale', 0, sc(1)); KK(A.end, body, 'scale', 0.1, [1.6, 1.1, 1]); KK(A.end, body, 'scale', 0.3, [0.02, 1.2, 0.02]);
		K(A.end, 'crack_branch', 'scale', 0, sc(1)); K(A.end, 'crack_branch', 'scale', 0.2, sc(0.02));
		for (const f of S.f) {
			const b = [f.g, f.c];
			KK(A.loop, b, 'position', 0, [0, 0, 0], 'catmullrom'); KK(A.loop, b, 'position', 0.5, [0, 0.8 * (r() < 0.5 ? 1 : -1), 0], 'catmullrom'); KK(A.loop, b, 'position', 1, [0, 0, 0], 'catmullrom');
			KK(A.loop, b, 'rotation', 0, [0, 0, 0], 'catmullrom'); KK(A.loop, b, 'rotation', 0.5, [0, 0, (r() - 0.5) * 6], 'catmullrom'); KK(A.loop, b, 'rotation', 1, [0, 0, 0], 'catmullrom');
			KK(A.rise, b, 'position', 0, V.mul(f.dir, -8)); KK(A.rise, b, 'position', 0.15, [0, 0, 0]);
			KK(A.rise, b, 'scale', 0, sc(0.02)); KK(A.rise, b, 'scale', 0.1, sc(1.05)); KK(A.rise, b, 'scale', 0.15, sc(1));
			KK(A.end, b, 'position', 0, [0, 0, 0]); KK(A.end, b, 'position', 0.3, V.mul(f.dir, 12));
			KK(A.end, b, 'rotation', 0, [0, 0, 0]); KK(A.end, b, 'rotation', 0.3, [(r() - 0.5) * 200, (r() - 0.5) * 200, (r() - 0.5) * 200]);
			KK(A.end, b, 'scale', 0, sc(1)); KK(A.end, b, 'scale', 0.2, sc(0.9)); KK(A.end, b, 'scale', 0.3, sc(0.02));
		}
	},
};
// clip lengths: rise (hold), loop, end (hold); rewind (loop) only for reassemble
const LEN = { pane_dome: [0.15, 2, 0.3], shatter_star: [0.15, 2, 0.3], prism: [0.15, 4, 0.3], streak: [0.15, 2, 0.3], reassemble: [0.15, 3, 0.3], orbit_shards: [0.15, 6, 0.3], crack: [0.15, 1, 0.3] };

// ---------------------------------------------------------------- run
async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name; Project.model_identifier = name; Project.geometry_name = name;
	Project.box_uv = false;
	n = 0; S = {}; seen = new Set();
}
function anims(m) {
	Animation.all.slice().forEach(a => a.remove(false));
	GM = {}; for (const g of Group.all) GM[g.name] = g;
	const [lr, ll, le] = LEN[m];
	const mkc = (name, length, loop) => new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 100 }).add(false);
	const A = { rise: mkc('rise', lr, false), loop: mkc('loop', ll, true), end: mkc('end', le, false) };
	if (m === 'reassemble') A.rewind = mkc('rewind', ll, true);
	CLIPS[m](A);
	return Object.values(A);
}
/** Writes the five files and returns a self-check line (crack bones, keyframes per clip) or throws. */
function save(name, m) {
	Project.visible_box = BOUNDS[m];
	const geo = Codecs.bedrock.compile(), geoText = typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t');
	Blockbench.writeFile(ASSETS + 'geo\\' + name + '.geo.json', { content: geoText });
	Blockbench.writeFile(ASSETS + 'animations\\' + name + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	const solid = Texture.all.find(t => !t.name.includes('_glow')), gl = Texture.all.find(t => t.name.includes('_glow'));
	Blockbench.writeFile(ASSETS + 'textures\\entity\\time\\' + name + '.png', { content: solid.getDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\time\\' + name + '_glow.png', { content: gl.getDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\' + name + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
	// self-check
	const bones = JSON.parse(geoText)['minecraft:geometry'][0].bones, bad = bones.filter(b => !/^(glass|crack|ink)/.test(b.name)).map(b => b.name);
	const crack = bones.filter(b => /^crack/.test(b.name)).length, cubes = bones.reduce((s, b) => s + (b.cubes ? b.cubes.length : 0), 0);
	const clips = Animation.all.map(a => a.name + ':' + Object.values(a.animators).reduce((s, an) => s + (an.keyframes ? an.keyframes.length : 0), 0));
	const empty = clips.filter(c => c.endsWith(':0'));
	if (bad.length) throw new Error(name + ': bones without glass/crack/ink prefix: ' + bad.join(','));
	if (!crack) throw new Error(name + ': no crack* bone');
	if (empty.length) throw new Error(name + ': clips without keyframes: ' + empty.join(','));
	const want = m === 'reassemble' ? 4 : 3;
	if (Animation.all.length !== want) throw new Error(name + ': expected ' + want + ' clips, have ' + Animation.all.length);
	return name + ' bones ' + bones.length + ' (crack ' + crack + ') cubes ' + cubes + ' clips ' + clips.join(' ');
}

const only = typeof TS_ONLY !== 'undefined' && TS_ONLY ? TS_ONLY : null;
const done = [];
for (const m of Object.keys(BUILD)) {
	if (only && !only.includes(m)) continue;
	const name = 'time_' + m;
	await project(name);
	BUILD[m]();
	const tex = paintModel(name, T_OF[m] || 1);
	anims(m);
	done.push(save(name, m) + ' tex ' + tex);
}
return done;
