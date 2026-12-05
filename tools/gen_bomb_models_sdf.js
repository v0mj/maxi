// The bomb path's small models, sculpted from signed-distance shapes into voxels like the Zündgeist (tools/gen_stand_sdf.js), then
// built into GeckoLib cubes by tools/gen_bomb_spirit_vox.js (set globalThis.VOX_JOB, see there). Own designs:
//   bomb_seeker  the Suchbombe: a round night-blue bomb on six brass legs, a brass face plate with one big ember eye, a short
//                burning fuse on its back;
//   bomb_bubble  a Luftblase: a thin, nearly clear soap-bubble shell (pale ember sheen) with a glowing spark floating inside;
//   bomb_coin    the Splittermünze: a brass coin with a raised rim and an engraved bomb on both faces.
//
//   node tools/gen_bomb_models_sdf.js   -> blockbench/src/bomb_{seeker,bubble,coin}_vox.json
//
// Voxel = 1 unit here; the cube builder scales each model down (VOX_JOB.scale) so the result keeps fine detail at a small size.
// Front = -z, y up. A colour with a 4th value is translucent (the bubble).
'use strict';
const fs = require('fs');
const path = require('path');

// ---------------------------------------------------------------- vectors and shapes (same as gen_stand_sdf.js)
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const len = a => Math.hypot(a[0], a[1], a[2]);
const norm = a => { const l = len(a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const mix = (a, b, t) => a + (b - a) * t;
const smin = (a, b, k) => { const h = clamp(0.5 + 0.5 * (b - a) / k, 0, 1); return mix(b, a, h) - k * h * (1 - h); };
const sphere = (c, r) => p => len(sub(p, c)) - r;
const ellipsoid = (c, r) => p => { const q = sub(p, c), k0 = len([q[0] / r[0], q[1] / r[1], q[2] / r[2]]), k1 = len([q[0] / r[0] ** 2, q[1] / r[1] ** 2, q[2] / r[2] ** 2]); return k0 * (k0 - 1) / (k1 || 1e-6); };
const cone = (a, b, ra, rb) => p => { const ba = sub(b, a), pa = sub(p, a), h = clamp(dot(pa, ba) / dot(ba, ba), 0, 1); return len(sub(pa, [ba[0] * h, ba[1] * h, ba[2] * h])) - mix(ra, rb, h); };
const torus = (c, R, r, ax) => p => { const q = sub(p, c); const [u, v, w] = ax === 'y' ? [q[0], q[2], q[1]] : ax === 'x' ? [q[1], q[2], q[0]] : [q[0], q[1], q[2]]; return Math.hypot(Math.hypot(u, v) - R, w) - r; };
const chain = (pts, rs) => { const parts = pts.slice(1).map((b, i) => cone(pts[i], b, rs[i], rs[i + 1])); return p => Math.min(...parts.map(f => f(p))); };
/** A disc round centre c with radius r and half thickness h, its axis along z. */
const disc = (c, r, h) => p => { const q = sub(p, c); return Math.max(Math.hypot(q[0], q[1]) - r, Math.abs(q[2]) - h); };
/** A shell of thickness t round a shape. */
const shell = (f, t) => p => Math.abs(f(p)) - t;

const PAL = {
	shell: ['#171B2B', '#262E4A', '#3B4772', '#6475A8'],
	brass: ['#6E4F1E', '#A57F36', '#D2A955', '#F4D68A'],
	brassdark: ['#4A3412', '#6E4F1E', '#8C6A2C', '#A57F36'],
	cord: ['#3A2618', '#5A3B24', '#7C5433', '#A2744A'],
	core: ['#09090C', '#121218', '#1C1C25', '#2A2A36'],
};
const GLOW = { ember: ['#FF6A22', '#FFB45A'], spark: ['#FFC060', '#FFF0C8'] };
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
const ramp = (pal, t) => { t = clamp(t, 0, 0.999) * (pal.length - 1); const i = Math.floor(t), f = t - i, a = hex(pal[i]), b = hex(pal[i + 1]); return a.map((v, k) => Math.round(v + (b[k] - v) * f)); };
const L = norm([-0.45, 0.8, -0.55]);
function hash(x, y, z) { let h = (x * 374761393 + y * 668265263 + z * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }

/** Sculpts one model: shapes added to bones, paints, a grid; writes the surface voxels with bone and glow (and alpha) per voxel. */
function model(name, BONES, build, grid, colour) {
	const B = Object.fromEntries(BONES.map((b, i) => [b.name, i]));
	const ADD = [], PAINT = [];
	build((bone, mat, f, k = 0) => ADD.push({ bone: B[bone], mat, f, k }), (mat, f) => PAINT.push({ mat, f }));
	const field = p => { let d = 1e9, best = null, bd = 1e9; for (const s of ADD) { const v = s.f(p); d = s.k ? smin(d, v, s.k) : Math.min(d, v); if (v < bd) { bd = v; best = s; } } return { d, best }; };
	const dOnly = p => field(p).d;
	const [X0, X1, Y0, Y1, Z0, Z1] = grid;
	const solid = new Map(), key = (x, y, z) => x + ',' + y + ',' + z;
	for (let x = X0; x <= X1; x++) for (let y = Y0; y <= Y1; y++) for (let z = Z0; z <= Z1; z++) {
		const f = field([x + 0.5, y + 0.5, z + 0.5]);
		if (f.d <= 0) solid.set(key(x, y, z), f.best);
	}
	const vox = [];
	for (const [k, best] of solid) {
		const [x, y, z] = k.split(',').map(Number);
		if ([[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]].every(([a, b, c]) => solid.has(key(x + a, y + b, z + c)))) continue;
		const p = [x + 0.5, y + 0.5, z + 0.5], e = 0.5;
		const n = norm([dOnly([p[0] + e, p[1], p[2]]) - dOnly([p[0] - e, p[1], p[2]]), dOnly([p[0], p[1] + e, p[2]]) - dOnly([p[0], p[1] - e, p[2]]), dOnly([p[0], p[1], p[2] + e]) - dOnly([p[0], p[1], p[2] - e])]);
		let mat = best.mat;
		for (const q of PAINT) if (q.f(p) <= 0) mat = q.mat;
		const lit = 0.5 + 0.5 * dot(n, L), rim = Math.pow(1 - Math.abs(n[2]), 3) * 0.12, h = hash(x, y, z);
		let rgb, glow = 0;
		if (colour && colour(mat, n, lit, h, p)) [rgb, glow] = colour(mat, n, lit, h, p);
		else if (GLOW[mat]) { rgb = hex(GLOW[mat][h < 0.3 ? 1 : 0]); glow = 1; }
		else rgb = ramp(PAL[mat], 0.12 + 0.8 * lit + rim + (h - 0.5) * 0.06);
		vox.push([x, y, z, ...rgb.slice(0, 3), best.bone, glow, ...(rgb.length > 3 ? [rgb[3]] : [])]);
	}
	const out = path.join(__dirname, '..', 'blockbench', 'src', name + '_vox.json');
	fs.writeFileSync(out, JSON.stringify({ size: [X1 - X0 + 1, Y1 - Y0 + 1, Z1 - Z0 + 1], bones: BONES, vox, hollow: !!colour }));
	console.log(name, 'voxels', vox.length, 'solid', solid.size);
}

// ---------------------------------------------------------------- the Suchbombe: a bomb beetle
{
	const BONES = [{ name: 'root', pivot: [0, 0, 0] }, { name: 'body', pivot: [0, 9, 0], parent: 'root' }];
	const HIPS = [];
	for (const s of [-1, 1]) for (let i = 0; i < 3; i++) {
		const side = s > 0 ? 'l' : 'r', z = -4 + i * 4;
		const hip = [s * 6, 7, z];
		HIPS.push({ side, i, s, z, hip });
		BONES.push({ name: 'leg_' + side + i, pivot: hip, parent: 'body' });
	}
	model('bomb_seeker', BONES, (add, paint) => {
		add('body', 'shell', sphere([0, 10, 0.5], 7.2));
		add('body', 'brass', torus([0, 10, 0.5], 7.2, 0.8, 'y')); // the brass band round its belly
		for (let i = 0; i < 10; i++) { const a = i / 10 * Math.PI * 2; add('body', 'brass', sphere([Math.cos(a) * 7.4, 10, 0.5 + Math.sin(a) * 7.4], 0.75)); }
		// the face plate: a brass dish in front with one big eye and two small ones
		add('body', 'brass', ellipsoid([0, 10.5, -5.6], [4.6, 3.8, 2]), 1);
		add('body', 'core', sphere([0, 11, -7.1], 2.1));
		paint('ember', sphere([0, 11, -7.9], 1.6));
		for (const s of [-1, 1]) { add('body', 'core', sphere([s * 2.9, 8.6, -6.9], 0.95)); paint('ember', sphere([s * 2.9, 8.6, -7.6], 0.75)); }
		// the fuse cap on its back and a short burning fuse bent backward
		add('body', 'brass', cone([0, 16.6, 2.5], [0, 18, 3.4], 1.6, 1.3));
		add('body', 'cord', chain([[0, 18, 3.4], [0.4, 20.2, 4.6], [-0.3, 21.3, 6.6]], [0.65, 0.6, 0.55]));
		add('body', 'ember', sphere([-0.4, 21.6, 7.2], 1.1));
		// six legs: a brass upper and a dark spiked lower part, bent down to the ground
		for (const { side, i, s, z, hip } of HIPS) {
			const knee = [s * 10.5, 9.5, z + (i - 1) * 1.5], foot = [s * 12.5, 0.6, z + (i - 1) * 2.6];
			add('leg_' + side + i, 'brass', chain([hip, knee], [1.25, 1.05]));
			add('leg_' + side + i, 'shell', chain([knee, foot], [1.05, 0.65]));
			add('leg_' + side + i, 'brass', sphere(knee, 1.35));
		}
	}, [-15, 15, 0, 24, -11, 11]);
}

// ---------------------------------------------------------------- a Luftblase: a soap bubble with a spark inside
{
	const BONES = [{ name: 'root', pivot: [0, 0, 0] }, { name: 'shell', pivot: [0, 9, 0], parent: 'root' }, { name: 'core', pivot: [0, 9, 0], parent: 'root' }];
	model('bomb_bubble', BONES, (add) => {
		add('shell', 'film', shell(sphere([0, 9, 0], 8), 0.55));
		add('core', 'spark', sphere([0, 9, 0], 1.3));
		for (const d of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) add('core', 'ember', cone([0, 9, 0], [d[0] * 2.8, 9 + d[1] * 2.8, d[2] * 2.8], 0.55, 0.2));
	}, [-10, 10, 0, 18, -10, 10], (mat, n, lit, h, p) => {
		if (mat !== 'film') return null;
		// clear film: nearly invisible face on, a pale ember-pink sheen at the rim and a white highlight top left
		const rim = 1 - Math.abs(dot(n, norm([0.35, -0.2, -1]))), hi = Math.pow(clamp(dot(n, norm([-0.5, 0.7, -0.5])), 0, 1), 6);
		const c = [255, mix(240, 196, rim), mix(222, 150, rim)].map(v => Math.round(mix(v, 255, hi)));
		return [[...c, Math.round(clamp(24 + 110 * rim * rim + 200 * hi, 0, 255))], 0];
	});
}

// ---------------------------------------------------------------- the Splittermünze: a brass coin
{
	const BONES = [{ name: 'root', pivot: [0, 0, 0] }, { name: 'coin', pivot: [0, 7, 0], parent: 'root' }];
	model('bomb_coin', BONES, (add, paint) => {
		add('coin', 'brass', disc([0, 7, 0], 6.4, 0.9));
		add('coin', 'brass', torus([0, 7, 0], 5.8, 1.6, 'z')); // the raised rim
		// the engraving on both faces: a bomb drawn as an outline (a ring with a cap and a little fuse), cut darker
		for (const z of [-1, 1]) {
			paint('brassdark', torus([-0.3, 6.3, z * 0.5], 2.3, 0.55, 'z'));
			paint('brassdark', cone([1.2, 8.3, z * 0.5], [2.6, 9.9, z * 0.5], 0.6, 0.5));
		}
	}, [-8, 8, 0, 14, -3, 3]);
}
