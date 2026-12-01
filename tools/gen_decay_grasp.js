// Withering Grasp and Corrupted Roots (Decay path), modelled by hand in Blockbench: run through the Blockbench MCP eval_code
// (Blockbench.read this file) with DG_MODEL 'hand' or 'roots' and DG_MODE:
//   'build'  the bedrock tab "decay_<model>" with the geometry (every part placed and named on purpose, no random fill)
//   'paint'  paints the texture laid out by generate_texture_template, part by part (decayed skin, raw muscle, aged bone,
//            black nails; bark with deep fissures, green only as a glow inside some of them)
//   'anim'   keys the clips rise / loop / end (DecayEntity: rise once, then loop; end in its last END ticks)
// Then tools/gen_decay_models.js 'save' writes geo, texture, clips and the .bbmodel.
// Units px, ground y = 0, the front -z (the entity turns to its caster's yaw: the caster looks along -z at the target,
// which stands at the origin).

const D = Math.PI / 180;
function grp(name, parent, origin, rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
let n = 0;
/** A block by centre and size, turned round its centre; kind (the name before _) picks its paint. */
function box(g, kind, c, s, rot = [0, 0, 0]) {
	const cube = new Cube({ name: kind + '_' + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2], to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2],
		origin: c.slice(), rotation: rot, box_uv: false });
	cube.addTo(g); cube.init();
	return cube;
}
/** A block standing on base along +y (len), w x d thick, turned by rot round base. */
function seg(g, kind, base, w, d, len, rot = [0, 0, 0], y0 = 0) {
	const cube = new Cube({ name: kind + '_' + (n++), from: [base[0] - w / 2, base[1] + y0, base[2] - d / 2], to: [base[0] + w / 2, base[1] + len, base[2] + d / 2],
		origin: base.slice(), rotation: rot, box_uv: false });
	cube.addTo(g); cube.init();
	return cube;
}
/** Rotation turning +y onto dir (X first, then Z: Blockbench's order for a cube). */
function rotTo(dir) {
	const l = Math.hypot(dir[0], dir[1], dir[2]), d = dir.map(v => v / l);
	return [Math.asin(d[2]) / D, 0, Math.atan2(-d[0], d[1]) / D];
}

// ================================================================ WITHERING GRASP
// One enormous hand rising beyond the target (z -14), the palm turned to the target and the caster (+z), fingers up.
// A right hand seen palm on: the thumb on the -x side. Rest pose: open, fingers a little curled.
const FINGERS = [
	// name, x at the knuckle, splay (z rot), lengths of its three bones, thickness, how far gone
	['index', -6.6, 8, [10, 7.5, 6], 4.8, 'torn'],
	['middle', -1.8, 2, [11.5, 8.5, 6.5], 5.1, 'whole'],
	['ring', 3.0, -4, [10.5, 8, 6], 4.7, 'bare'],
	['little', 7.6, -12, [8, 6, 5], 4.1, 'tip'],
];
function buildHand() {
	const root = grp('hand', null, [0, 0, -14]);
	// the ground breaking: dark cracks running out from where it rises, clods heaved up
	const cracks = grp('cracks', root, [0, 0, -14]);
	[[0, 30, 4], [55, 26, 3], [120, 22, 3.5], [175, 28, 4], [235, 24, 3], [300, 27, 3.5], [20, 16, 2.5], [150, 15, 2.5], [265, 17, 2.5]].forEach(([a, len, w], k) => {
		const r = a * D, mid = len / 2 + 6;
		box(cracks, 'crack', [Math.cos(r) * mid, 0.15, -14 + Math.sin(r) * mid], [len, 0.3, w], [0, -a + (k % 2 ? 6 : -5), 0]);
	});
	const clods = grp('clods', root, [0, 0, -14]);
	[[30, 13, [7, 3, 6], [0, 20, 18]], [110, 12, [6, 2.5, 7], [-15, 60, -14]], [200, 13.5, [8, 3, 6], [12, -30, 20]], [280, 12.5, [6, 3, 5], [-20, 10, -12]], [340, 14, [5, 2, 5], [8, 45, 10]]]
		.forEach(([a, d, s, rot]) => box(clods, 'clod', [Math.cos(a * D) * d, 1, -14 + Math.sin(a * D) * d], s, rot));

	// everything that rises: the arm, the wrist, the hand
	const rise = grp('rise', root, [0, 0, -14]);
	// ---- the forearm out of the ground: skin torn open at the front on the bones and the muscle beneath
	const arm = grp('forearm', rise, [0, -4, -14]);
	box(arm, 'skin', [-3.8, -6, -14], [4.6, 18, 9.4], [0, 0, -2]);
	box(arm, 'skin', [4.2, -6.5, -14.2], [3.8, 17, 9], [0, 0, 3]);
	box(arm, 'skin', [0.2, -6, -17.2], [4.2, 18, 3]);
	box(arm, 'skin', [0.2, -11, -11.3], [4.4, 8, 2.8]);
	box(arm, 'muscle', [0.0, -4, -14.6], [3.2, 12, 2.8]);
	box(arm, 'bone', [0.9, -3, -12.6], [1.8, 17, 1.8], [0, 0, 2]);
	box(arm, 'bone', [-1.2, -4, -12.9], [1.4, 14, 1.4], [0, 0, -3]);
	box(arm, 'skin', [-1.5, 0.4, -10.6], [2.6, 3, 1.2], [0, 0, 18]); // a flap of skin hanging off the tear
	// ---- the wrist: knobbed, uneven
	const wrist = grp('wrist', rise, [0, 2, -14]);
	box(wrist, 'skin', [0, 3.5, -14.4], [15, 4, 8.6], [0, 0, 2]);
	box(wrist, 'bone', [6.6, 3, -14.4], [2.8, 3, 3.2]);
	box(wrist, 'skin', [-6.2, 4, -14.2], [3, 3.6, 7], [0, 0, -8]);
	// ---- the palm: thick, padded, a hole torn in it showing the long bones of the hand
	const palm = grp('palm', wrist, [0, 5, -14.4]);
	box(palm, 'skin', [-4.4, 13, -14.6], [11.2, 16, 7.2]);           // the thumb side of the palm
	box(palm, 'skin', [8.2, 8.8, -14.8], [3.6, 7.6, 6.6], [0, 0, 3]);   // the little-finger edge, its upper half torn away:
	box(palm, 'muscle', [7.6, 16.2, -15.2], [2.4, 7.2, 5.2], [0, 0, 3]); //   raw muscle under it
	box(palm, 'bone', [8.6, 16.4, -13.6], [1.3, 7.6, 1.3], [0, 0, 5]);   //   and the bone of the little finger's hand
	box(palm, 'skin', [3.8, 19.6, -14.6], [5.2, 2.8, 7.2]);              // above the hole torn in the palm
	box(palm, 'skin', [3.8, 6.5, -14.6], [5.2, 3, 7.2]);                 // below it
	box(palm, 'skin', [3.8, 13, -16.9], [5.2, 10.2, 2.6]);               // the back of the hand behind it
	box(palm, 'muscle', [3.8, 13, -15.3], [5, 10, 0.8]);                 // raw flesh at the bottom of the hole
	box(palm, 'muscle', [1.6, 13, -13.4], [0.8, 9.6, 3]);                // its torn walls
	box(palm, 'bone', [2.6, 13.2, -13.5], [1.5, 10.4, 1.5], [0, 0, 4]);  // two long bones of the hand across it
	box(palm, 'bone', [5.0, 13, -13.7], [1.4, 10, 1.4], [0, 0, -3]);
	box(palm, 'skin', [-7.6, 9.4, -11.9], [6.6, 9, 3.4], [0, -12, 6]); // the ball of the thumb
	box(palm, 'skin', [7.6, 10.2, -12.4], [3.4, 9, 2.4], [0, 8, 0]);   // the outer pad
	box(palm, 'muscle', [-8.8, 7.2, -10.4], [2.4, 3.4, 0.8], [0, -12, 6]); // a raw scrape on the thumb pad
	// knuckles on the back of the hand
	FINGERS.forEach(([, x]) => box(palm, 'knuckle', [x, 20.2, -17.2], [3.6, 2.6, 2.6]));
	// ---- the fingers: three bones each, joints that can bend, each finger its own length, angle and decay
	for (const [name, x, splay, lens, th, state] of FINGERS) {
		let base = [x, 21, -14.6];
		let parent = palm;
		for (let k = 0; k < 3; k++) {
			const g = grp(name + '_' + (k + 1), parent, base.slice(), k === 0 ? [8, 0, splay] : [10, 0, 0]);
			const L = lens[k], t = th * (1 - k * 0.14);
			const bare = state === 'bare' && k >= 1 || state === 'tip' && k === 2;
			if (bare) {
				// rotted to the bone: a thin bone, knobbed joints, a last scrap of dried skin
				seg(g, 'bone', base, t * 0.45, t * 0.45, L);
				box(g, 'bone', [base[0], base[1] + L, base[2]], [t * 0.62, 1.4, t * 0.62]);
				if (k === 1) box(g, 'skin', [base[0] + t * 0.18, base[1] + 1.3, base[2] - 0.2], [t * 0.7, 2.2, t * 0.7], [0, 20, 0]);
			} else if (state === 'torn' && k === 0) {
				// skin torn off the upper half: the bone stands out of it
				seg(g, 'skin', base, t, t, L * 0.58);
				seg(g, 'muscle', [base[0], base[1] + L * 0.55, base[2]], t * 0.7, t * 0.7, 1.2);
				seg(g, 'bone', base, t * 0.45, t * 0.45, L);
			} else {
				seg(g, 'skin', base, t, t, L);
				box(g, 'knuckle', [base[0], base[1] + 0.6, base[2]], [t + 0.7, 1.6, t + 0.5]); // the joint swells
			}
			if (k === 2) {
				// the black claw of the nail, curved over the fingertip
				const tipC = [base[0], base[1] + L, base[2] - t * 0.25];
				box(g, 'nail', [tipC[0], tipC[1] - 1.2, base[2] - t / 2 - 0.15], [t * 0.75, 2.6, 0.5]);
				box(g, 'nail', [tipC[0], tipC[1] + 0.9, tipC[2] + 0.5], [t * 0.5, 2.4, t * 0.5], [28, 0, 0]);
			}
			parent = g;
			base = [base[0], base[1] + L - 0.3, base[2]];
		}
	}
	// ---- the thumb: from the ball of the palm, turned against the fingers
	let tb = [-9.6, 9.5, -12.6], tp = palm;
	[[8, 5.2, [34, -24, 32]], [6.5, 4.6, [14, 0, 4]], [5, 4.0, [16, 0, 2]]].forEach(([L, t], k, arr) => {
		const g = grp('thumb_' + (k + 1), tp, tb.slice(), arr[k][2]);
		seg(g, 'skin', tb, t, t, L);
		box(g, 'knuckle', [tb[0], tb[1] + 0.6, tb[2]], [t + 0.6, 1.6, t + 0.5]);
		if (k === 2) box(g, 'nail', [tb[0], tb[1] + L - 1.1, tb[2] - t / 2 - 0.15], [t * 0.75, 2.4, 0.5]);
		tp = g;
		tb = [tb[0], tb[1] + L - 0.3, tb[2]];
	});
}

// ================================================================ CORRUPTED ROOTS
// Roots that break out round the target (the origin, a body ~2 blocks tall) and wind up round it in spirals, thick at the
// ground and thinning, knotted at the bends; branches turn off them, fine tendrils off those; old bones grown into the bark.
const ROOTS = [
	// start angle, turn (degrees, + anticlockwise), height reached, base thickness, start radius
	[10, 230, 29, 5.0, 16.5],
	[100, -205, 22, 4.4, 15],
	[192, 245, 32, 4.8, 17],
	[282, -190, 18, 4.0, 15.5],
];
function rootPath([a0, turn, H, , R0], k, N) {
	const s = k / N, a = (a0 + turn * Math.pow(s, 0.85)) * D, r = R0 + (6.4 - R0) * Math.pow(s, 0.5);
	return [Math.cos(a) * r, -3 + H * s, Math.sin(a) * r];
}
function buildRoots() {
	const root = grp('roots', null, [0, 0, 0]);
	const cracks = grp('cracks', root, [0, 0, 0]);
	ROOTS.forEach(([a0], i) => {
		const r = a0 * D;
		box(cracks, 'crack', [Math.cos(r) * 19, 0.15, Math.sin(r) * 19], [16, 0.3, 2.6], [0, -a0 + (i % 2 ? 7 : -6), 0]);
		box(cracks, 'clod', [Math.cos(r) * 15.5, 1, Math.sin(r) * 15.5], [6 + (i % 3), 2.6, 5], [i % 2 ? 14 : -12, a0, i % 2 ? -10 : 16]);
	});
	ROOTS.forEach((def, i) => {
		const N = 8, base = def[3];
		const rg = grp('root' + i, root, rootPath(def, 0, N));
		const pts = []; for (let k = 0; k <= N; k++) pts.push(rootPath(def, k, N));
		for (let k = 0; k < N; k++) {
			const p = pts[k], q = pts[k + 1], dir = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...dir);
			// thickness tapers unevenly: thick near the ground, a swelling where it bends hardest, thin at the tip
			const t = base * Math.pow(1 - k / N, 0.7) * (k === 2 || k === 5 ? 1.1 : 1) + 1.0;
			const sg = grp('root' + i + '_' + k, rg, p);
			seg(sg, k === N - 1 ? 'tip' : 'bark', p, t, t * (0.85 + (k % 2) * 0.12), L + 0.8, rotTo(dir), -0.4);
			// a knot over each bend, turned a little off the root
			if (k > 0 && k % 2 === 0) box(sg, 'knot', p, [t * 1.12, t * 0.75, t * 1.08], [rotTo(dir)[0] + 6 * (k % 4 ? 1 : -1), 0, rotTo(dir)[2]]);
			// a fine tendril curling off some bends
			if (k % 2 === 1 && k < N - 1) {
				const out = [p[0] * 0.25, 0.9, p[2] * 0.25];
				seg(sg, 'tendril', p, 0.8, 0.8, 4.5 + (i % 3), rotTo([out[0] + (i % 2 ? 1 : -1), out[1], out[2]]));
			}
			// bone grown into the bark of the thick part
			if ((i + k) % 5 === 1 && k <= 3) box(sg, 'bone', [p[0] + dir[0] * 0.4, p[1] + dir[1] * 0.4 + t * 0.35, p[2] + dir[2] * 0.4], [t * 0.5, 1.2, t * 0.85], rotTo([dir[2], 0.3, -dir[0]]));
		}
		// a branch off the third bend: turns outward and up, splits into a tendril
		if (i % 2 === 0) {
			const p = pts[3], out = [p[0] / Math.hypot(p[0], p[2]), 0, p[2] / Math.hypot(p[0], p[2])];
			let b = p.slice();
			const bg = grp('branch' + i, rg, p);
			[[out[0] * 3, 2.6, out[2] * 3, 3.2], [out[0] * 2.4, 3, out[2] * 2.4 + 1.4, 2.4], [out[0] * 1, 2.8, out[2] * 1 + 2, 1.6]].forEach(([dx, dy, dz, t], k) => {
				const L = Math.hypot(dx, dy, dz);
				const sub = grp('branch' + i + '_' + k, k === 0 ? bg : bg, b);
				seg(sub, k === 2 ? 'tip' : 'bark', b, t, t, L + 0.5, rotTo([dx, dy, dz]), -0.3);
				if (k === 1) seg(sub, 'tendril', b, 0.7, 0.7, 3.5, rotTo([-dz, 1, dx]));
				b = [b[0] + dx, b[1] + dy, b[2] + dz];
			});
		}
	});
}

// ================================================================ paint
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }
const hx = c => [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)];
const SHADE = { up: 1.12, north: 1, west: 0.94, east: 0.86, south: 0.84, down: 0.66 };
/** Per kind: f(x, y, w, h, face, rnd) -> colour; x, y on the face, y down the long axis on the sides. */
const PAINT = {
	// decayed skin: grey-tan in broad mottled patches, a few fine dark cracks, rotten brown spots
	skin(x, y, w, h, f, r, c) {
		const m = nz(x, y, 3, c.seed), spot = nz(x, y, 2, c.seed + 7);
		if (crackAt(x, y, c.seed)) return '#3a2c20';
		if (spot < 0.035) return '#5e3f33';
		if (spot < 0.07) return '#6e5142';
		return m < 0.3 ? '#7f705c' : m < 0.7 ? '#8c7c66' : '#998a72';
	},
	muscle(x, y, w, h, f, r) { return y % 3 === 0 ? '#3f1512' : r() < 0.5 ? '#6e2620' : r() < 0.6 ? '#82302a' : '#5a1f1a'; },
	bone(x, y, w, h, f, r) { const k = r(); return (x + y) % 9 === 0 ? '#8f8166' : k < 0.5 ? '#ddd2b4' : k < 0.85 ? '#cbbf9e' : '#e8dfc6'; },
	knuckle(x, y, w, h, f, r, c) { const m = nz(x, y, 2, c.seed); return m < 0.25 ? '#6f5f4c' : m < 0.7 ? '#7f6f5a' : '#8a7a64'; },
	nail(x, y, w, h, f, r) { return r() < 0.3 ? '#2a1f16' : '#16110c'; },
	clod(x, y, w, h, f, r, c) { const m = nz(x, y, 2, c.seed); return m < 0.3 ? '#2e2116' : m < 0.75 ? '#3b2a1c' : '#4a3626'; },
	crack(x, y, w, h, f, r) { return y === Math.floor(h / 2) && x % 7 === 3 ? '#3f5a1c' : r() < 0.7 ? '#0f0b08' : '#1d150f'; },
	// bark: dark, fissured along the root; the green glows only deep inside a few fissures
	bark(x, y, w, h, f, r, c) {
		// fissures run the length of the root and wander; the ridges between them catch a little light
		const wob = Math.round(Math.sin(y * 0.55 + c.seed) * 1.1 + Math.sin(y * 0.21 + c.seed * 3) * 0.8);
		const fx = ((x + wob) % 4 + 4) % 4;
		if (fx === 0) return c.glow && nz(x, y, 3, c.seed) > 0.72 ? '#4f7520' : '#0c0906';
		if (fx === 1) return nz(x, y, 2, c.seed + 5) < 0.5 ? '#3f3124' : '#382b1f';
		return nz(x, y, 3, c.seed + 2) < 0.5 ? '#2a1f17' : '#30241a';
	},
	knot(x, y, w, h, f, r) { return (x * y) % 5 === 0 ? '#0e0a07' : r() < 0.5 ? '#2f241a' : '#3a2c20'; },
	tip(x, y, w, h, f, r, c) { const wob = Math.round(Math.sin(y * 0.7 + c.seed) * 0.9); return ((x + wob) % 3 + 3) % 3 === 0 ? '#0e0a07' : '#241a13'; },
	tendril(x, y, w, h, f, r) { return r() < 0.5 ? '#1d150f' : '#2a1f17'; },
};
/** Smooth-ish value noise: the same value over cells of size px, by seed. */
function nz(x, y, size, seed) { const cx = Math.floor(x / size), cy = Math.floor(y / size); let h = (cx * 374761393 + cy * 668265263 + seed * 2147483647) | 0; h = (h ^ (h >>> 13)) * 1274126177 | 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; }
/** A thin crack: short diagonal runs here and there. */
function crackAt(x, y, seed) { return ((x * 2 + y + seed) % 13 === 0 && nz(x, y, 4, seed + 3) > 0.7) || ((x + y * 3 + seed) % 17 === 0 && nz(x, y, 5, seed + 9) > 0.8); }
function paint() {
	const tex = Texture.all[0], ctx = tex.canvas.getContext('2d'), r = rng(31), k0 = tex.width / (tex.uv_width || tex.width);
	ctx.clearRect(0, 0, tex.width, tex.height);
	let ci = 0;
	for (const c of Cube.all) {
		const kind = c.name.replace(/_\d+$/, ''), fn = PAINT[kind] || PAINT.skin;
		ci++;
		const glow = kind === 'bark' && ci % 3 === 0; // one bark piece in three carries the glow in its fissures
		for (const f in c.faces) {
			const uv = c.faces[f].uv.map(v => v * k0), x0 = Math.floor(Math.min(uv[0], uv[2])), y0 = Math.floor(Math.min(uv[1], uv[3]));
			const w = Math.max(1, Math.round(Math.abs(uv[2] - uv[0]))), h = Math.max(1, Math.round(Math.abs(uv[3] - uv[1])));
			for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
				const col = hx(fn(x, y, w, h, f, r, { glow, seed: ci * 31 + f.length })).map(v => v * SHADE[f] * (0.98 + r() * 0.04) * (f === 'up' || f === 'down' ? 1 : 1.06 - 0.12 * y / h));
				ctx.fillStyle = `rgb(${col.map(v => Math.max(0, Math.min(255, Math.round(v)))).join(',')})`;
				ctx.fillRect(x0 + x, y0 + y, 1, 1);
			}
		}
	}
	tex.updateChangesAfterEdit();
}

// ================================================================ clips
function key(anim, bone, channel, t, v, interp = 'catmullrom') {
	const g = Group.all.find(g => g.name === bone);
	if (!g) throw new Error('no bone ' + bone);
	anim.getBoneAnimator(g).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
const s3 = k => [k, k, k];
const keys = (A, bone, ch, list) => list.forEach(([t, v, i], k) => key(A, bone, ch, t, v, i || (k === 0 ? 'linear' : 'catmullrom')));

function handClips(A) {
	// rise, 1.6 s: the ground cracks (0-0.3), the fingertips break through (0.3-0.6), the palm (0.6-0.9), the wrist
	// (0.9-1.15), the hand opens; it curls towards the target (1.15-1.45) and closes in a crushing grasp (1.6 = tick 32)
	keys(A.rise, 'cracks', 'scale', [[0, s3(0)], [0.3, s3(1.05)], [0.4, s3(1)]]);
	keys(A.rise, 'clods', 'position', [[0, [0, -3, 0]], [0.3, [0, -3, 0], 'linear'], [0.5, [0, 0.6, 0]], [0.6, [0, 0, 0]]]);
	keys(A.rise, 'rise', 'position', [[0, [0, -66, 0]], [0.3, [0, -58, 0]], [0.6, [0, -40, 0]], [0.9, [0, -18, 0]], [1.15, [0, 0, 0]], [1.6, [0, 1, 0]]]);
	keys(A.rise, 'rise', 'rotation', [[0, [0, 0, 6]], [0.6, [-6, 0, 4]], [1.15, [-10, 0, -2]], [1.45, [14, 0, 2]], [1.6, [26, 0, 0]]]);
	const curl = { index: 1, middle: 1, ring: 0.9, little: 0.85 };
	for (const [name] of FINGERS) for (let k = 1; k <= 3; k++) {
		const b = name + '_' + k, c = curl[name], base = k === 1 ? 8 : 10;
		// clawed together as they claw up through the earth, flung open, then closing on the target, crushing
		keys(A.rise, b, 'rotation', [[0, [28 * c, 0, 0]], [0.6, [26 * c, 0, 0]], [0.9, [18 * c, 0, 0]], [1.15, [-14 - base, 0, 0]], [1.45, [32 * c, 0, 0]], [1.6, [(k === 1 ? 62 : 70) * c, 0, 0]]]);
		keys(A.loop, b, 'rotation', [[0, [(k === 1 ? 62 : 70) * c, 0, 0]], [0.18, [(k === 1 ? 68 : 76) * c, 0, 0]], [0.5, [(k === 1 ? 62 : 70) * c, 0, 0]], [1, [(k === 1 ? 62 : 70) * c, 0, 0]]]);
		keys(A.end, b, 'rotation', [[0, [(k === 1 ? 62 : 70) * c, 0, 0]], [0.25, [-6, 0, 0]], [0.8, [20, 0, 0]]]);
	}
	keys(A.rise, 'thumb_1', 'rotation', [[0, [0, 0, -10]], [1.15, [0, 0, -16]], [1.45, [10, 10, 8]], [1.6, [30, 22, 26]]]);
	keys(A.rise, 'thumb_2', 'rotation', [[0, [0, 0, 0]], [1.45, [10, 0, 0]], [1.6, [36, 0, 0]]]);
	keys(A.loop, 'thumb_1', 'rotation', [[0, [30, 22, 26]], [0.18, [34, 24, 30]], [0.5, [30, 22, 26]], [1, [30, 22, 26]]]);
	keys(A.loop, 'rise', 'rotation', [[0, [26, 0, 0]], [0.1, [27.5, 0, 1]], [0.2, [25, 0, -1]], [0.5, [26, 0, 0]], [1, [26, 0, 0]]]);
	keys(A.loop, 'rise', 'position', [[0, [0, 1, 0]], [1, [0, 1, 0]]]);
	keys(A.end, 'thumb_1', 'rotation', [[0, [30, 22, 26]], [0.25, [0, 0, -10]]]);
	keys(A.end, 'rise', 'rotation', [[0, [26, 0, 0]], [0.25, [6, 0, 0]], [0.8, [-6, 0, 4]]]);
	keys(A.end, 'rise', 'position', [[0, [0, 1, 0]], [0.25, [0, 2, 0]], [0.8, [0, -66, 0]]]);
	keys(A.end, 'cracks', 'scale', [[0, s3(1)], [0.6, s3(1)], [0.8, s3(0)]]);
}

function rootClips(A) {
	const N = 8;
	ROOTS.forEach((def, i) => {
		const delay = [0, 0.08, 0.04, 0.12][i];
		// each length grows out of the one before: up out of the cracked ground and round the body, a hard twist as it bites
		for (let k = 0; k < N; k++) {
			const b = 'root' + i + '_' + k, t0 = 0.12 + delay + k * 0.06;
			keys(A.rise, b, 'scale', [[0, s3(0)], [t0, s3(0), 'linear'], [t0 + 0.1, s3(1.12)], [t0 + 0.16, s3(1)]]);
		}
		keys(A.rise, 'root' + i, 'rotation', [[0, [0, 0, 0]], [0.6, [0, 0, 0]], [0.75, [0, i % 2 ? -8 : 8, 0]], [0.85, [0, 0, 0]]]);
		if (i % 2 === 0) keys(A.rise, 'branch' + i, 'scale', [[0, s3(0)], [0.5 + delay, s3(0), 'linear'], [0.7 + delay, s3(1.1)], [0.78 + delay, s3(1)]]);
		// held: it tightens in pulses, as it bites
		keys(A.loop, 'root' + i, 'scale', [[0, s3(1)], [0.12, [0.9, 1, 0.9]], [0.45, s3(1)], [1, s3(1)]]);
		keys(A.loop, 'root' + i, 'rotation', [[0, [0, 0, 0]], [0.12, [0, i % 2 ? -5 : 5, 0]], [0.45, [0, 0, 0]], [1, [0, 0, 0]]]);
		// let go: they crumble back from the tips and sink
		for (let k = 0; k < N; k++) keys(A.end, 'root' + i + '_' + k, 'scale', [[0, s3(1)], [0.05 + (N - 1 - k) * 0.06, s3(1), 'linear'], [0.15 + (N - 1 - k) * 0.06, s3(0)]]);
	});
	keys(A.rise, 'cracks', 'scale', [[0, s3(0)], [0.15, s3(1.05)], [0.22, s3(1)]]);
	keys(A.end, 'cracks', 'scale', [[0, s3(1)], [0.45, s3(1)], [0.6, s3(0)]]);
}

const name = 'decay_' + DG_MODEL;
if (DG_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = Project.model_identifier = Project.geometry_name = name;
	Project.box_uv = false;
	(DG_MODEL === 'hand' ? buildHand : buildRoots)();
	Canvas.updateAll();
	return Cube.all.length;
}
if (DG_MODE === 'paint') { paint(); return 'painted'; }
if (DG_MODE === 'anim') {
	Animation.all.slice().forEach(a => a.remove(false));
	const L = DG_MODEL === 'hand' ? [1.6, 1, 0.8] : [1.0, 1, 0.6];
	const A = { rise: new Animation({ name: 'rise', length: L[0], loop: 'hold', snapping: 100 }).add(false),
		loop: new Animation({ name: 'loop', length: L[1], loop: 'loop', snapping: 100 }).add(false),
		end: new Animation({ name: 'end', length: L[2], loop: 'hold', snapping: 100 }).add(false) };
	(DG_MODEL === 'hand' ? handClips : rootClips)(A);
	return Animation.all.map(a => a.name);
}
