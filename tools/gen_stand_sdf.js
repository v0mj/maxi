// "Zündgeist", the bomb path's spirit (own design): sculpted from signed-distance shapes into voxels, then built into GeckoLib cubes
// by tools/gen_bomb_spirit_vox.js (same voxel format as the Meshy route, plus bones and a glow flag per voxel).
//
//   node tools/gen_stand_sdf.js        -> blockbench/src/stand_vox.json
//
// The figure: a tall slender body in night-blue black with brass rings, glowing fuse lines down the arms and legs, a bomb for a
// heart (a black sphere with ember veins in a brass band, held by a brass harness), pointed tiptoe feet, a porcelain mask on a dark
// egg-shaped head with one glowing slit, a short burning fuse curling off the crown, and behind the shoulders a ring of fuse cord
// with ember knots (its own bone, it turns). Units are voxels (1/16 block before the renderer's scale), y up, front -z.
'use strict';
const fs = require('fs');
const path = require('path');

// ---------------------------------------------------------------- vectors and shapes
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const len = a => Math.hypot(a[0], a[1], a[2]);
const norm = a => { const l = len(a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const mix = (a, b, t) => a + (b - a) * t;
const smin = (a, b, k) => { const h = clamp(0.5 + 0.5 * (b - a) / k, 0, 1); return mix(b, a, h) - k * h * (1 - h); };

const sphere = (c, r) => p => len(sub(p, c)) - r;
/** An ellipsoid (approximate distance, good near the surface). */
const ellipsoid = (c, r) => p => { const q = sub(p, c), k0 = len([q[0] / r[0], q[1] / r[1], q[2] / r[2]]), k1 = len([q[0] / r[0] ** 2, q[1] / r[1] ** 2, q[2] / r[2] ** 2]); return k0 * (k0 - 1) / (k1 || 1e-6); };
/** A capsule from a to b whose radius runs from ra to rb. */
const cone = (a, b, ra, rb) => p => { const ba = sub(b, a), pa = sub(p, a), h = clamp(dot(pa, ba) / dot(ba, ba), 0, 1); return len(sub(pa, [ba[0] * h, ba[1] * h, ba[2] * h])) - mix(ra, rb, h); };
/** A torus round centre c, ring radius R, tube r, its axis along ax ('x' | 'y' | 'z'). */
const torus = (c, R, r, ax) => p => { const q = sub(p, c); const [u, v, w] = ax === 'y' ? [q[0], q[2], q[1]] : ax === 'x' ? [q[1], q[2], q[0]] : [q[0], q[1], q[2]]; return Math.hypot(Math.hypot(u, v) - R, w) - r; };
/** A chain of cones through points with radii: one smooth limb. */
const chain = (pts, rs) => { const parts = pts.slice(1).map((b, i) => cone(pts[i], b, rs[i], rs[i + 1])); return p => Math.min(...parts.map(f => f(p))); };

// ---------------------------------------------------------------- the figure
// bones: index = order here
const BONES = [
	{ name: 'root', pivot: [0, 0, 0] },
	{ name: 'body', pivot: [0, 54, 0], parent: 'root' },
	{ name: 'head', pivot: [0, 85, 0], parent: 'body' },
	{ name: 'halo', pivot: [0, 84, 10], parent: 'body' },
	{ name: 'arm_l', pivot: [14, 79, 0], parent: 'body' }, { name: 'forearm_l', pivot: [17, 63, 1], parent: 'arm_l' },
	{ name: 'arm_r', pivot: [-14, 79, 0], parent: 'body' }, { name: 'forearm_r', pivot: [-17, 63, 1], parent: 'arm_r' },
	{ name: 'leg_l', pivot: [4.5, 51, 0], parent: 'body' }, { name: 'shin_l', pivot: [5.5, 28, -1.5], parent: 'leg_l' },
	{ name: 'leg_r', pivot: [-4.5, 51, 0], parent: 'body' }, { name: 'shin_r', pivot: [-5.5, 28, -1.5], parent: 'leg_r' },
];
const B = Object.fromEntries(BONES.map((b, i) => [b.name, i]));
const ADD = [], PAINT = [];
const add = (bone, mat, f, k = 0) => ADD.push({ bone: B[bone], mat, f, k });
const paint = (mat, f) => PAINT.push({ mat, f });

// torso: chest, a slim abdomen, the pelvis; smooth joins
add('body', 'shell', ellipsoid([0, 72, 0], [10, 8.5, 6.2]));
add('body', 'shell', cone([0, 66, 0.3], [0, 57, 0.3], 6, 4), 3);
add('body', 'shell', ellipsoid([0, 52.5, 0.3], [7.6, 5, 5.2]), 3);
add('body', 'shell', cone([0, 79, 0.5], [0, 86, 1], 2.6, 2.2), 2); // the neck
// shoulders: half bomb shells with a brass rim and rivets
for (const s of [-1, 1]) {
	add('body', 'shell', sphere([s * 13.5, 79.5, 0.2], 5.6), 2);
	add('body', 'brass', torus([s * 13.5, 78.2, 0.2], 5.3, 0.75, 'y'));
	for (let i = 0; i < 5; i++) { const a = (i / 5) * Math.PI * 2 + 0.4; add('body', 'brass', sphere([s * 13.5 + Math.cos(a) * 5.4, 79.4, 0.2 + Math.sin(a) * 5.4], 0.7)); }
}
// the bomb heart: a black sphere set into the chest, a brass band round it, a brass harness up over the shoulders
add('body', 'core', sphere([0, 71.5, -5], 6));
add('body', 'brass', torus([0, 71.5, -5], 6.1, 1, 'x'));
add('body', 'brass', cone([0, 78, -5.4], [0, 80, -3.6], 1.6, 1.2)); // the cap where a bomb's fuse would sit
for (const s of [-1, 1]) {
	add('body', 'brass', chain([[s * 4.5, 76.5, -8.5], [s * 7.5, 80.5, -5.2], [s * 9.5, 83, -1], [s * 9, 81.5, 4.5]], [0.9, 0.9, 0.9, 0.9]));
	add('body', 'brass', chain([[s * 4.5, 67, -8.5], [s * 8.5, 66, -4.5], [s * 9.2, 66.5, 1]], [0.8, 0.8, 0.8]));
}
// the belt: brass, with a ring of little bombs
add('body', 'brass', torus([0, 58, 0.3], 4.6, 1, 'y'));
for (let i = 0; i < 7; i++) {
	const a = -Math.PI / 2 + (i - 3) * 0.55, c = [Math.cos(a) * 5.4, 56.6, 0.3 + Math.sin(a) * 5.4];
	add('body', 'shell', sphere(c, 1.45)); add('body', 'brass', sphere([c[0], c[1] + 1.4, c[2]], 0.6));
}
// arms: long and slender, brass rings at the elbow and the wrist, long fingers; a fuse line down the outside to the fingertips
for (const s of [-1, 1]) {
	const side = s > 0 ? 'l' : 'r';
	const sh = [s * 14, 78, 0], el = [s * 17, 63, 1], wr = [s * 18, 48.5, -1];
	add('arm_' + side, 'shell', cone(sh, el, 3.3, 2.7));
	add('forearm_' + side, 'shell', cone(el, wr, 2.7, 2.1), 1);
	add('forearm_' + side, 'brass', torus(el, 2.9, 0.7, 'y'));
	add('forearm_' + side, 'brass', torus([wr[0], wr[1] + 1.2, wr[2]], 2.3, 0.75, 'y'));
	add('forearm_' + side, 'shell', ellipsoid([s * 18.3, 45, -1.4], [1.7, 3, 2.6]), 1); // the hand
	for (let f = 0; f < 4; f++) {
		const z = -3 + f * 1.45, base = [s * 18.4, 42.8, z], l = [4.2, 4.8, 4.5, 3.6][f];
		add('forearm_' + side, 'shell', chain([base, [s * 18.5, 42.8 - l * 0.55, z - 0.3], [s * 18.1, 42.8 - l, z - 1.2]], [0.85, 0.7, 0.5]));
		// a glowing nail on the right index finger: the touch that marks
		if (s < 0 && f === 0) paint('ember', sphere([s * 18.1, 42.8 - l, z - 1.2], 1));
	}
	add('forearm_' + side, 'shell', chain([[s * 17.6, 45.5, -3], [s * 17.2, 43.5, -4.6], [s * 17, 41.8, -5.3]], [0.85, 0.7, 0.55]));
	paint('ember', chain([[s * 17.2, 78.5, -2.2], [s * 19.8, 63, -0.3], [s * 20.4, 48.5, -1.2], [s * 20, 45.5, -1.6]], [0.75, 0.75, 0.75, 0.6]));
}
// legs: long, tapering to pointed tiptoe feet, brass at the knee, a fuse line down the front
for (const s of [-1, 1]) {
	const side = s > 0 ? 'l' : 'r';
	const hip = [s * 4.5, 51, 0], knee = [s * 5.5, 28, -1.5], ank = [s * 5, 8, 1], toe = [s * 5, 1, -6];
	add('leg_' + side, 'shell', cone(hip, knee, 4.9, 3.2));
	add('shin_' + side, 'shell', cone(knee, ank, 3.2, 1.6), 1);
	add('shin_' + side, 'shell', cone(ank, toe, 1.6, 0.45), 1);
	add('shin_' + side, 'brass', torus(knee, 3.4, 0.8, 'y'));
	add('shin_' + side, 'brass', torus([ank[0], ank[1] + 1, ank[2]], 1.9, 0.55, 'y'));
	paint('ember', chain([[s * 4.6, 48, -5], [s * 5.6, 29, -4.8], [s * 5.1, 12, -0.8], [s * 5, 3, -5]], [0.7, 0.7, 0.6, 0.5]));
}
// the head: a dark egg leaning back, a porcelain mask on its front with one glowing slit, two swept fins, a burning fuse
add('head', 'shell', ellipsoid([0, 96.5, 1.5], [6.6, 10.5, 8.2]));
add('head', 'mask', ellipsoid([0, 95, -2.2], [5.6, 8.6, 5]), 1.2);
// the glowing T: a slit across the eyes and one down the mask, cut through its front
// a dark cut round the glow, so it reads on the pale mask
paint('core', ellipsoid([0, 97.6, -5.5], [5.2, 1.7, 4]));
paint('core', ellipsoid([0, 93.5, -5.5], [1.5, 5, 4]));
paint('visor', ellipsoid([0, 97.6, -5.5], [4.4, 0.9, 4]));
paint('visor', ellipsoid([0, 93.5, -5.5], [0.7, 4.2, 4]));
for (const s of [-1, 1]) add('head', 'shell', chain([[s * 5.5, 99, 1], [s * 7.5, 101.5, 6], [s * 7, 103, 10.5]], [1.6, 1.1, 0.5]), 1.5);
add('head', 'brass', torus([0, 105.8, 3.8], 1.7, 0.7, 'y'));
add('head', 'cord', chain([[0, 106, 4], [0.8, 109.5, 5.6], [2.8, 111.2, 5], [4, 110.5, 3]], [0.75, 0.7, 0.65, 0.6]));
add('head', 'ember', sphere([4.3, 110.3, 2.7], 1.3));
// the halo: a ring of fuse cord behind the shoulders, ember knots along it
add('halo', 'cord', torus([0, 84, 10], 19, 1.8, 'z'));
for (let i = 0; i < 8; i++) { const a = (i / 8) * Math.PI * 2; add('halo', 'ember', sphere([Math.cos(a) * 19, 84 + Math.sin(a) * 19, 10], 2.7)); }

// ---------------------------------------------------------------- field
function field(p) {
	let d = 1e9, best = null, bd = 1e9;
	for (const s of ADD) {
		const v = s.f(p);
		d = s.k ? smin(d, v, s.k) : Math.min(d, v);
		if (v < bd) { bd = v; best = s; }
	}
	return { d, best };
}
const dOnly = p => field(p).d;

// ---------------------------------------------------------------- colour: a baked light from top front left, the materials' ramps
const PAL = {
	shell: ['#171B2B', '#262E4A', '#3B4772', '#6475A8'],
	brass: ['#6E4F1E', '#A57F36', '#D2A955', '#F4D68A'],
	mask: ['#9C968E', '#C9C3B8', '#E6E1D6', '#F8F5EE'],
	cord: ['#3A2618', '#5A3B24', '#7C5433', '#A2744A'],
	core: ['#09090C', '#121218', '#1C1C25', '#2A2A36'],
};
const GLOW = { ember: ['#FF6A22', '#FFB45A'], visor: ['#FF9A3A', '#FFD27A'] };
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
const ramp = (pal, t) => { t = clamp(t, 0, 0.999) * (pal.length - 1); const i = Math.floor(t), f = t - i, a = hex(pal[i]), b = hex(pal[i + 1]); return a.map((v, k) => Math.round(v + (b[k] - v) * f)); };
const L = norm([-0.45, 0.8, -0.55]);
function hash(x, y, z) { let h = (x * 374761393 + y * 668265263 + z * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }

// ---------------------------------------------------------------- voxelize
const X0 = -24, X1 = 24, Y0 = 0, Y1 = 114, Z0 = -11, Z1 = 13;
const solid = new Map(), key = (x, y, z) => x + ',' + y + ',' + z;
for (let x = X0; x <= X1; x++) for (let y = Y0; y <= Y1; y++) for (let z = Z0; z <= Z1; z++) {
	const p = [x + 0.5, y + 0.5, z + 0.5], f = field(p);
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
	// the bomb heart's ember veins
	if (mat === 'core') { const v = Math.abs(Math.sin(p[0] * 0.9 + Math.sin(p[1] * 0.7) * 2) + Math.sin(p[1] * 1.1 + p[2] * 0.6)); if (v < 0.4) mat = 'ember'; }
	let rgb, glow = 0;
	if (GLOW[mat]) { rgb = hex(GLOW[mat][hash(x, y, z) < 0.3 ? 1 : 0]); glow = 1; }
	else {
		const lit = 0.5 + 0.5 * dot(n, L), rim = Math.pow(1 - Math.abs(n[2]), 3) * 0.12;
		rgb = ramp(PAL[mat], 0.12 + 0.8 * lit + rim + (hash(x, y, z) - 0.5) * 0.06);
	}
	vox.push([x, y, z, rgb[0], rgb[1], rgb[2], best.bone, glow]);
}
const out = path.join(__dirname, '..', 'blockbench', 'src', 'stand_vox.json');
fs.writeFileSync(out, JSON.stringify({ size: [X1 - X0 + 1, Y1 - Y0 + 1, Z1 - Z0 + 1], bones: BONES, vox }));
console.log('voxels', vox.length, 'solid', solid.size, '->', out);
