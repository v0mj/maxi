// Life path rework: painted, UV-mapped GeckoLib models (docs/life-style.md, plan docs/superpowers/plans/2026-12-03-life-rework.md).
// Run inside Blockbench through the MCP eval_code (Blockbench.read this file, then run it as an async function). Each model gets
// its own tab, is saved to blockbench/grove_<name>.bbmodel and written to geo/grove_<name>.geo.json,
// animations/grove_<name>.animation.json, textures/entity/life/<name>.png (painted) and <name>_glow.png (sap mask for the Veil
// shader maxi:life/sap: black = nothing, alpha 255 = vein / core, alpha 128 = soft pollen shimmer).
//
// Cubes only (GeckoLib 4.9.5 cannot render Blockbench meshes). Every cube face gets its own UV rect (shelf packer, 1 texel per
// model pixel) and is painted by its material, taken from the cube name: bark_, leaf_, heart_, pod_, soil_. "_v_" in a bark cube's
// name runs sap veins along its grain (dark groove on the texture, green light on the mask). Bark grain follows the cube's long
// axis (or the axis given to box()). Light comes from the top left; colours only from the style guide palette.
// Units 1/16 block, y up, front = -Z. LP_ONLY = ['tree', ...] limits the run.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const P = {
	bark: ['#94724F', '#7A5C40', '#624832', '#4C3726', '#38281B'], heart: ['#D2B484', '#C2A070', '#A88658'],
	moss: ['#8CB050', '#759A40', '#5E8234', '#476828'],
	leaf: ['#B2DA66', '#9CC955', '#86B547', '#709E3B', '#5A8630', '#456C26', '#33531D'],
	bloom: ['#FFF4F8', '#F6D6E4', '#E3A9C4'], soil: ['#5A4330', '#4A3626', '#3A2A1E', '#2A1F16'],
	sap: ['#F2FFE8', '#C8FF9A', '#7DEB4A', '#3FAE3A'],
	sakura: ['#FFF6F9', '#FFDDEA', '#FBBDD4', '#F497BC', '#DE6C9B', '#BB4878'],
	stone: ['#A59D8E', '#8B8375', '#706A5F', '#57514A'],
};
let TD = 2; // texels per model pixel: at least twice Minecraft's density, so thin limbs, leaves and petals get real detail;
// the small models (staff in the hand, seed, thorns...) are seen up close and get more (set after project())
let CROWN = [36, 66];
let n = 0, seed = 1, blossoms = 0.012;
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const rad = d => d * Math.PI / 180;
/** Stable hash noise in 0..1 for patchy masks (moss). */
function hash(a, b, c) { let h = Math.imul(a * 374761393 + b * 668265263 + c * 2147483647, 1274126177); h ^= h >>> 13; h = Math.imul(h, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; }

function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
/** A cube from its centre and size. mat = bark | leaf | heart | pod | soil; flags: 'v' = sap veins; axis = grain axis (0/1/2). */
const AXES = { x: 0, y: 1, z: 2 };
function box(g, mat, c, s, rot = [0, 0, 0], opt = {}) {
	// a leaf or petal thin enough to be a card is drawn as a card (see paintFace): make it paper thin, so its two sides
	// don't show as a dark double outline when seen at a slant
	const so = [...s].sort((a, b) => a - b);
	if ((mat === 'leaf' || mat === 'bloom') && so[0] <= 0.6 && so[0] * 3 <= so[1]) { s = s.slice(); s[s.indexOf(so[0])] = 0.1; }
	const tag = mat + (opt.v ? '_v_' : '_') + (opt.husk ? 'h_' : '') + (opt.shape ? 's' + opt.shape + '_' : '') + (opt.axis !== undefined ? 'a' + AXES[opt.axis] + '_' : '') + (n++);
	const cube = new Cube({ name: tag, from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2],
		to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2], origin: [c[0], c[1], c[2]], rotation: rot, box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
/** A rounded leaf clump: four overlapping boxes cut the corners off, so the clump reads as a soft mass, not a slab. */
function blob(g, c, wd, ht, rotY) {
	const r = [0, rotY, 0];
	box(g, 'leaf', c, [wd, ht - 4, wd - 4], r);
	box(g, 'leaf', c, [wd - 4, ht - 4, wd], r);
	box(g, 'leaf', c, [wd - 4, ht, wd - 4], r);
	box(g, 'leaf', c, [wd - 2, ht - 2, wd - 2], r);
}
/** A limb between two points, w thick, grain along it. */
function seg(g, mat, p, q, w, opt = {}) {
	const v = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...v);
	const pitch = Math.asin(v[1] / L) * 180 / Math.PI, yaw = Math.atan2(v[0], v[2]) * 180 / Math.PI;
	return box(g, mat, [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2], [w, w * (opt.flat || 1), L + w * 0.3], [-pitch, yaw, 0], { ...opt, axis: 'z' });
}
const polar = (r, deg, y) => [r * Math.sin(rad(deg)), y, -r * Math.cos(rad(deg))];
function keys(anim, g, channel, list) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, interp] of list) ba.addKeyframe({ channel, time: t, interpolation: interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 60 }).add(false);
}
/** Effect keyframes (GeckoLib sound_effects / particle_effects), played by the entity on the client. */
function fx(anim, t, channel, effect) {
	const ea = anim.animators.effects || (anim.animators.effects = new EffectAnimator(anim));
	ea.addKeyframe({ channel, time: t, data_points: [{ effect }] });
}
async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); old.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name; Project.model_identifier = name; Project.geometry_name = name;
	Project.box_uv = false;
	n = 0; seed = 7; blossoms = 0; TD = 2;
}

// ---------------------------------------------------------------- UV layout: every face its own rect, shelf packed
const DIRS = ['north', 'south', 'east', 'west', 'up', 'down'];
const size = c => [c.to[0] - c.from[0], c.to[1] - c.from[1], c.to[2] - c.from[2]];
function faceSize(c, d) {
	const s = size(c).map(v => Math.max(1, Math.round(v * TD)));
	return d === 'north' || d === 'south' ? [s[0], s[1]] : d === 'east' || d === 'west' ? [s[2], s[1]] : [s[0], s[2]];
}
function layout() {
	const faces = [];
	for (const c of Cube.all) for (const d of DIRS) { const [w, h] = faceSize(c, d); faces.push({ c, d, w, h }); }
	faces.sort((a, b) => b.h - a.h || b.w - a.w);
	for (const W of [64, 128, 256, 512, 1024]) {
		let x = 0, y = 0, row = 0;
		for (const f of faces) {
			if (x + f.w > W) { x = 0; y += row; row = 0; }
			f.x = x; f.y = y; x += f.w; row = Math.max(row, f.h);
		}
		const H = [32, 64, 128, 256, 512, 1024].find(h => h >= y + row);
		if (H && H <= W * 2) {
			Project.texture_width = W; Project.texture_height = H;
			for (const f of faces) f.c.faces[f.d].uv = [f.x, f.y, f.x + f.w, f.y + f.h];
			return { W, H, faces };
		}
	}
	throw new Error('model too big for a 1024 texture');
}

// ---------------------------------------------------------------- materials
const LIT = { north: -0.25, west: -0.45, south: 0.35, east: 0.55, up: -0.9, down: 1.6 };
// which face axes (u = across the face, v = down the face) carry which cube axis
const FACE_AXES = { north: [0, 1], south: [0, 1], east: [2, 1], west: [2, 1], up: [0, 2], down: [0, 2] };
const NORMAL = { north: 2, south: 2, east: 0, west: 0, up: 1, down: 1 };
// the side faces of a limb in order round it (pixel u runs the same way on each, see wpos), per grain axis
const RING = { 1: ['north', 'west', 'south', 'east'], 0: ['up', 'south', 'down', 'north'], 2: ['up', 'east', 'down', 'west'] };
const GROOVES = 3;

function grainAxis(c) {
	const m = c.name.match(/_a(\d)_/);
	if (m) return +m[1];
	const s = size(c);
	return s.indexOf(Math.max(...s));
}

// ---- smooth shading: world-space value noise, so neighbouring cubes share one continuous gradient (no per-pixel speckle)
function vhash(x, y, z) { return hash(x | 0, (y | 0) + 7919, (z | 0) + 104729); }
const fade = t => t * t * (3 - 2 * t);
function vnoise(x, y, z) {
	const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z), xf = fade(x - xi), yf = fade(y - yi), zf = fade(z - zi);
	const L = (a, b, t) => a + (b - a) * t;
	const c = (dx, dy, dz) => vhash(xi + dx, yi + dy, zi + dz);
	return L(L(L(c(0, 0, 0), c(1, 0, 0), xf), L(c(0, 1, 0), c(1, 1, 0), xf), yf), L(L(c(0, 0, 1), c(1, 0, 1), xf), L(c(0, 1, 1), c(1, 1, 1), xf), yf), zf);
}
const fbm = (x, y, z, s) => 0.65 * vnoise(x / s, y / s, z / s) + 0.35 * vnoise(x / (s / 2) + 31, y / (s / 2), z / (s / 2));
const BAYER = [[0, 0.5], [0.75, 0.25]];
const DIR = { up: -0.3, west: -0.1, north: -0.05, south: 0.06, east: 0.12, down: 0.42 };
/** World position (unrotated) of face pixel i, j. */
function wpos(c, d, i, j) {
	const f = c.from, t = c.to, u = (i + 0.5) / TD, v = (j + 0.5) / TD;
	switch (d) {
		case 'north': return [t[0] - u, t[1] - v, f[2]];
		case 'south': return [f[0] + u, t[1] - v, t[2]];
		case 'east': return [t[0], t[1] - v, t[2] - u];
		case 'west': return [f[0], t[1] - v, f[2] + u];
		case 'up': return [f[0] + u, t[1], f[2] + v];
		default: return [f[0] + u, f[1], t[2] - v];
	}
}
/** Continuous shade 0 (light) .. 1 (dark) to a colour blended between the palette stops (no dither: it reads as noise). */
const rgbOf = c => { const v = parseInt(c.slice(1), 16); return [v >> 16, v >> 8 & 255, v & 255]; };
const mix = (x, y, t) => { const a = rgbOf(x), b = rgbOf(y); return '#' + a.map((v, i) => Math.round(v + (b[i] - v) * t).toString(16).padStart(2, '0')).join(''); };
const ramp = (pal, t) => {
	const f = clamp(t, 0, 0.999) * (pal.length - 1), k = Math.floor(f), u = f - k;
	const a = rgbOf(pal[k]), b = rgbOf(pal[Math.min(pal.length - 1, k + 1)]);
	return '#' + a.map((v, i) => Math.round(v + (b[i] - v) * u).toString(16).padStart(2, '0')).join('');
};

/** Nearest cell features round a point in a plane (x, y), cell size S: [{cx, cy, dx, dy, h: [4 hashes]}] for the 3x3 cells. */
function cells(x, y, S, salt) {
	const gx = Math.floor(x / S), gy = Math.floor(y / S), out = [];
	for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) {
		const cx = gx + a, cy = gy + b, h = [0, 1, 2, 3, 4].map(k => hash((cx & 4095) + k * 4099, (cy & 4095) + salt, k * 131 + 17));
		out.push({ cx, cy, dx: x - (cx + 0.2 + 0.6 * h[0]) * S, dy: y - (cy + 0.2 + 0.6 * h[1]) * S, h });
	}
	return out;
}
/** A five-petal sakura flower round (0,0) of radius R, turned by rot: null outside, else 0 (heart) .. 1 (petal rim). */
function sakuraAt(dx, dy, R, rot) {
	const r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx) - rot;
	const lobe = Math.abs(Math.cos(2.5 * ang));
	let edge = R * (0.5 + 0.5 * Math.pow(lobe, 0.6));
	if (lobe > 0.985) edge -= R * 0.18; // the notch at every petal's tip
	return r < edge ? r / edge : null;
}
/** Foliage (thick leaf clumps): overlapping leaf shapes in the face's plane with dark gaps between them, sakura clusters in
 * the clumps when the model has blossoms. Returns a colour. */
function foliage(p, d, base) {
	const [ua, va] = FACE_AXES[d], nc = p[NORMAL[d]];
	const x = p[ua] + nc * 0.61, y = p[va] + nc * 0.37, salt = DIRS.indexOf(d) * 7919;
	if (blossoms > 0 && fbm(p[0] + 211, p[1] * 1.2, p[2] - 97, 6) > 1 - blossoms) { // a sakura cluster: flowers over the leaves
		let best = null;
		for (const q of cells(x, y, 3.4, salt + 5)) {
			if (q.h[3] < 0.15) continue;
			const f = sakuraAt(q.dx, q.dy, 1.75 + 0.4 * q.h[4], q.h[2] * 6.283);
			if (f !== null && (!best || q.h[4] > best.h)) best = { f, h: q.h[4], lit: (q.dx < 0 ? -0.06 : 0.04) };
		}
		if (best) return best.f < 0.22 ? (best.f < 0.1 ? P.sakura[5] : P.sakura[4]) : ramp(P.sakura, 0.16 + 0.55 * (1 - best.f) ** 2 + best.lit + (best.f > 0.86 ? 0.12 : 0) + (d === 'down' ? 0.25 : 0) + DIR[d] * 0.4);
	}
	let best = null;
	for (const q of cells(x, y, 3.2, salt)) {
		const a = q.h[2] * Math.PI, ca = Math.cos(a), sa = Math.sin(a);
		const lx = q.dx * ca + q.dy * sa, ly = -q.dx * sa + q.dy * ca, L = 2.5, Wd = 1.1;
		const k = 1 - (lx / L) * (lx / L);
		if (k <= 0) continue;
		const hw = Wd * Math.pow(k, 0.6);
		if (Math.abs(ly) > hw) continue;
		if (!best || q.h[3] > best.pr) best = { pr: q.h[3], e: (hw - Math.abs(ly)) / Wd, side: ly, var: q.h[4] };
	}
	if (!best) return ramp(P.leaf, base + 0.26); // the shade between the leaves
	let t = base + (best.var - 0.5) * 0.16 + (best.side > 0 ? -0.07 : 0.05);
	if (best.e < 0.2) t += 0.12; // a darker rim on every leaf
	else if (Math.abs(best.side) < 0.14) t -= 0.06; // the midrib catches the light
	return ramp(P.leaf, t);
}

function paintFace(ctx, glow, f, ci) {
	const { c, d, x, y, w, h } = f;
	const mat = c.name.split('_')[0], veins = c.name.includes('_v_');
	const px = (i, j, col) => { ctx.fillStyle = col; ctx.fillRect(x + i, y + j, 1, 1); };
	const gp = (i, j, col) => { glow.fillStyle = col; glow.fillRect(x + i, y + j, 1, 1); };
	const side = d !== 'up' && d !== 'down';
	const s3 = size(c), sorted = [...s3].sort((a, b) => a - b), thin = s3.indexOf(sorted[0]);

	if (mat === 'bark' || mat === 'heart') {
		const ax = grainAxis(c), [ua] = FACE_AXES[d];
		const husk = c.name.includes('_h_');
		if (NORMAL[d] === ax && !husk) { // the cut end of a limb: soft rings round a dark pith
			for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
				const dx = (i + 0.5) / w - 0.5, dy = (j + 0.5) / h - 0.5, r = Math.hypot(dx, dy) * 2;
				px(i, j, r > 0.82 ? P.bark[3] : r < 0.2 ? P.bark[4] : ramp(P.heart, 0.3 + 0.4 * Math.sin(r * 11) * 0.5 + 0.2));
			}
			return;
		}
		const alongU = ua === ax;
		// position round the limb counted in faces (0..4): the same number of grooves on every face of every segment, so the
		// furrows run on unbroken from face to face and from one trunk segment into the next, even where the trunk narrows
		const fi = Math.max(0, RING[ax].indexOf(d)), B = alongU ? h : w, G = c.name.includes('_g1_') || B / TD < 1.6 ? 1 : B / TD < 3.5 ? 2 : GROOVES; // fewer furrows on thin limbs
		const knots = !husk && B >= 10 && side;
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const p = wpos(c, d, i, j), b = alongU ? j : i;
			const across = fi + (b + 0.5) / B, along = p[ax];
			let t = 0.42 + DIR[d] + 0.18 * (fbm(p[0], p[1], p[2], 7) - 0.5);
			if (side && ax === 1) t += 0.16 * clamp(1 - p[1] / 14, 0, 1); // the foot is darker, in the soil's shade
			// grooves: long, gently wandering, soft-edged furrows along the grain; the ridge between them catches a little light
			const gv = across * G + 0.35 * (vnoise(along / 9, across * 3, 3) - 0.5) * 2;
			const dd = Math.abs(gv - Math.round(gv)); // 0 in the groove, 0.5 on the ridge
			if (B >= 4) t += dd < 0.09 ? 0.24 : dd < 0.16 ? 0.11 : dd > 0.36 ? -0.07 : 0;
			// bark plates: every ridge breaks into plates, a thin dark crack across it, its upper lip lit
			if (B >= 6 && dd >= 0.16) {
				const plate = Math.floor(gv) & 1023, L = 3 + 2.6 * hash(plate, 5, 9), q = along / L + hash(plate, 11, 3) * 7, fq = q - Math.floor(q);
				const cut = hash(plate, Math.floor(q) & 1023, 13) < 0.5; // only every other plate boundary cracks: no brick grid
				if (cut && fq < 0.55 / L) t += 0.18; else if (cut && fq < 1.05 / L) t -= 0.05;
			}
			let col = null;
			if (knots) { // a knot now and then: a dark eye in pale rings, the grain bending round it
				const kc = Math.floor(along / 13), kh = hash(kc & 1023, fi + 3, 41);
				if (kh < 0.18) {
					const ka = (kc + 0.3 + 0.4 * hash(kc & 1023, fi, 43)) * 13, kb = fi + 0.3 + 0.4 * hash(kc & 1023, fi, 47);
					const r = Math.hypot((along - ka) / 1.7, (across - kb) * (B / TD) / 1.2);
					if (r < 0.55) col = P.bark[4]; else if (r < 1.0) t += 0.24; else if (r < 1.5) t -= 0.06;
				}
			}
			if (!col) col = ramp(P.bark, t);
			// moss: soft coherent patches on the shaded sides and on top of lying limbs, thicker near the ground
			// (none on husks and thin limbs, where a patch is a whole face; a soft half-step at the patch's edge)
			const mThr = (d === 'north' || d === 'west') ? 0.72 - clamp(0.2 - p[1] / 60, 0, 0.2) : (d === 'up' && ax !== 1) ? 0.66 : (d === 'east' && p[1] < 8) ? 0.78 : 2;
			const mv = !husk && B >= 6 ? fbm(p[0] + 50, p[1], p[2], 5) : 0;
			if (mv > mThr - 0.035) { const mc = mossAt(p, d); col = mv > mThr ? mc : mix(col, mc, 0.5); }
			if (p[1] < 3 && fbm(p[0], p[1], p[2] + 70, 3) > 0.45 + p[1] / 8) col = ramp(P.soil, 0.55); // soil stain at the foot
			px(i, j, col);
		}
		if (veins && side) { // sap veins: a groove of light that follows the grain round the trunk, continuous from face to face
			const A = alongU ? w : h;
			if (A >= 10) for (let b = 0; b < B; b++) for (let a = 0; a < A; a++) {
				const i = alongU ? a : b, j = alongU ? b : a, p = wpos(c, d, i, j);
				// a vein lies in every fifth groove (same groove coordinate as the bark above, so it runs on across segments)
				const across = fi + (b + 0.5) / B, gv = across * G + 0.35 * (vnoise(p[ax] / 9, across * 3, 3) - 0.5) * 2, k = Math.round(gv);
				const e = Math.abs(gv - k);
				if (((k % 5) + 5) % 5 === 2 && e < 0.09) { px(i, j, e < 0.04 ? P.sap[3] : P.bark[4]); gp(i, j, vnoise(p[ax] / 4, across * 4, 9) > 0.7 ? P.sap[0] : P.sap[1]); }
			}
		}
		if (mat === 'heart' && d === 'north') { // the heartwood knot on the front: pale rings, a dark socket, the living core
			const cx = (w - 1) / 2, cy = (h - 1) / 2;
			for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
				const r = Math.hypot((i - cx) / (w / 2), (j - cy) / (h / 2));
				if (r > 1) continue;
				if (r > 0.8) { px(i, j, ramp(P.heart, 0.4 + (r - 0.8) * 2)); continue; }
				if (r > 0.62) { px(i, j, P.bark[4]); continue; }
				px(i, j, r < 0.3 ? P.sap[1] : r < 0.45 ? P.sap[2] : P.sap[3]);
				gp(i, j, r < 0.3 ? P.sap[0] : P.sap[1]);
			}
		}
	} else if ((mat === 'leaf' || mat === 'bloom') && sorted[0] <= 0.6 && sorted[0] * 3 <= sorted[1]) {
		// a card (a leaf, a petal, a blade of grass): only its two broad sides are drawn, cut to the shape; the thin edges stay
		// clear (cutout), so it reads as a real leaf from every side
		if (NORMAL[d] !== thin) return;
		let ax = grainAxis(c); if (ax === thin) ax = s3.indexOf(sorted[2]);
		const cx = 3 - thin - ax, span = s3[ax], spanC = s3[cx];
		const shape = (c.name.match(/_s([a-z])_/) || [])[1] || (mat === 'bloom' ? 'p' : 'l');
		const front = d === 'up' || d === 'south' || d === 'east';
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const p = wpos(c, d, i, j), fa = clamp((p[ax] - c.from[ax]) / span, 0, 1), fc = (p[cx] - c.from[cx]) / spanC * 2 - 1, ac = Math.abs(fc);
			const hw = shape === 'p' ? (fa < 0.7 ? 0.28 + 0.72 * Math.sin(fa / 0.7 * Math.PI / 2) : Math.sqrt(Math.max(0, 1 - ((fa - 0.7) / 0.32) ** 2)))
				: shape === 'b' ? Math.pow(1 - fa, 0.55)
				: shape === 's' ? (fa > 0.22 ? 1 : 0.5 + 0.5 * Math.sqrt(Math.max(0, 1 - ((0.22 - fa) / 0.22) ** 2)))
				: Math.pow(Math.sin(Math.PI * fa), 0.65);
			if (ac > hw + 0.5 / (spanC * TD)) continue;
			if (shape === 'p' && fa > 0.86 && ac < 0.18) continue; // the sakura notch
			const e = (hw - ac) * spanC / 2; // model px to the rim
			if (mat === 'bloom') {
				let t = 0.12 + 0.62 * (1 - fa) * (1 - fa) + (front ? 0 : 0.05);
				if (fa < 0.75 && (ac < 0.06 || Math.abs(ac - 0.42) < 0.05)) t += 0.1; // faint veins fanning from the base
				if (e < 0.25) t += 0.08;
				px(i, j, ramp(P.sakura, t));
			} else {
				let t = (front ? 0.3 : 0.38) + (shape === 's' ? 0.22 * fa - 0.06 : 0) + 0.16 * (fbm(p[0], p[1], p[2], 4) - 0.5) + (shape === 'b' ? 0.3 * (1 - fa) - 0.08 : 0);
				const vein = fa * (shape === 's' ? 3 : 4) - ac * 0.9, fv = vein - Math.floor(vein);
				if (shape !== 'b' && ac * spanC / 2 < 0.28) t -= 0.14; // the midrib
				else if (shape !== 'b' && (fv < 0.08 || fv > 0.94) && e > 0.4) t += 0.1; // side veins, pressed into the leaf
				if (e < 0.3) t += shape === 's' && fa < 0.25 ? -0.1 : 0.12; // the rim (a scale's free lower edge catches the light)
				px(i, j, ramp(P.leaf, t));
			}
		}
	} else if (mat === 'leaf') {
		// leaf clumps: one soft gradient over the whole crown (light on top, deep shade underneath), big clusters from smooth
		// noise, and on it single overlapping leaves (or sakura flowers in the blossom clusters)
		const cy0 = CROWN[0], cy1 = CROWN[1];
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const p = wpos(c, d, i, j);
			const hy = clamp((p[1] - cy0) / (cy1 - cy0), 0, 1);
			let t = 0.62 - 0.32 * hy + (d === 'up' ? -0.16 : DIR[d]) + 0.24 * (fbm(p[0], p[1], p[2], 7) - 0.5);
			const cl = fbm(p[0] + 13, p[1] * 1.4, p[2] - 7, 4); // big leaf clusters: lit tops, shaded hollows
			if (cl > 0.64) t -= 0.08; else if (cl < 0.32) t += 0.1;
			px(i, j, foliage(p, d, t));
			if (d === 'up' && vnoise(p[0] / 1.3, 3, p[2] / 1.3) > 0.94) gp(i, j, P.sap[1] + '80'); // faint pollen shimmer
		}
	} else if (mat === 'bloom') { // a thick petal: pale rim, rosy toward the middle of the face
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const r = Math.min(1, Math.hypot((i + 0.5) / w - 0.5, (j + 0.5) / h - 0.5) * 2);
			px(i, j, ramp(P.sakura, 0.6 - 0.5 * r + DIR[d] * 0.6));
		}
	} else if (mat === 'pod') { // sap fruit / seed: pale green skin, bright in the middle, a highlight top left, the whole fruit glows
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const u = (i + 0.5) / w, v = (j + 0.5) / h, r = Math.min(1, Math.hypot(u - 0.5, v - 0.5) * 2);
			const shine = Math.hypot(u - 0.3, v - 0.3) < 0.16; // a soft highlight, top left
			px(i, j, shine ? P.sap[1] : ramp(P.leaf, 0.08 + 0.4 * r * r + DIR[d] * 0.5));
			gp(i, j, r < 0.6 ? P.sap[0] : P.sap[1]);
		}
	} else if (mat === 'thorn') { // a thorn: dark bark at the foot, paler and sharper toward the point, a lit edge on top
		const ax = grainAxis(c), span = c.to[ax] - c.from[ax];
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const p = wpos(c, d, i, j), fr = span > 0 ? (p[ax] - c.from[ax]) / span : 0.5;
			px(i, j, ramp(P.bark, 0.92 - 0.5 * fr + DIR[d] - (d === 'up' && fr > 0.5 ? 0.12 : 0)));
		}
	} else if (mat === 'sap') { // living sap: pale green, the whole cube glows, brightest in the middle, light running through it
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const p = wpos(c, d, i, j), r = Math.min(1, Math.hypot((i + 0.5) / w - 0.5, (j + 0.5) / h - 0.5) * 2);
			const run = vnoise(p[0] * 0.7 + p[1] * 0.9, p[2] * 0.7, 5) > 0.66;
			px(i, j, ramp(P.sap, 0.2 + 0.5 * r - (run ? 0.15 : 0)));
			gp(i, j, r < 0.55 || run ? P.sap[0] : P.sap[1]);
		}
	} else if (mat === 'moss') { // a cushion of moss: soft round tufts, lit on top, darker underneath
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) px(i, j, mossAt(wpos(c, d, i, j), d));
	} else if (mat === 'soil') { // torn-up ground: dark earth with pebbles, a fringe of grass along the top
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const p = wpos(c, d, i, j), [ua, va] = FACE_AXES[d];
			const t = 0.45 + DIR[d] + 0.3 * (fbm(p[0], p[1], p[2], 3) - 0.5);
			const gh = 0.5 + 1.6 * vnoise(p[ua] * 1.3, 7, p[NORMAL[d]]); // grass blade length at this column
			if (d === 'up' || (side && j / TD < gh)) { px(i, j, mossAt(p, d, side ? 0.12 * j / TD : 0)); continue; }
			let col = ramp(P.soil, t);
			for (const q of cells(p[ua], p[va] + p[NORMAL[d]] * 0.5, 1.7, 33)) {
				const r = Math.hypot(q.dx, q.dy * 1.3);
				if (q.h[3] < 0.4 && r < 0.35 + 0.3 * q.h[4]) { col = ramp(P.stone, 0.25 + (q.dx + q.dy > 0 ? 0.35 : 0) + DIR[d] * 0.6); break; }
			}
			px(i, j, col);
		}
	}
}
/** Moss at a point: little round tufts, each lit on its upper left side. */
function mossAt(p, d, dark = 0) {
	const [ua, va] = FACE_AXES[d], x = p[ua] + p[NORMAL[d]] * 0.5, y = p[va];
	let t = 0.42 + DIR[d] + dark + 0.2 * (fbm(p[0], p[1] + 9, p[2], 4) - 0.5), near = 9, lit = 0;
	for (const q of cells(x, y, 1.3, 77)) { const r = Math.hypot(q.dx, q.dy); if (r < near) { near = r; lit = q.dx + q.dy; } }
	t += near > 0.6 ? 0.16 : lit < 0 ? -0.08 : 0.03;
	return ramp(P.moss, t);
}

function paint(name) {
	const { W, H, faces } = layout();
	const mk = () => { const cv = document.createElement('canvas'); cv.width = W; cv.height = H; return cv; };
	const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), glow = gv.getContext('2d');
	const idx = new Map(Cube.all.map((c, i) => [c, i]));
	for (const f of faces) paintFace(ctx, glow, f, idx.get(f.c));
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	new Texture({ name: name + '_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
	for (const c of Cube.all) for (const d of DIRS) c.faces[d].texture = tex.uuid;
	Canvas.updateAll();
	return { cv, gv, W, H };
}

/** file: geo/animation/bbmodel name (grove_<name> by default); clips false keeps the existing animation file (the cocoon). */
function save(name, bounds, img, file = 'grove_' + name, clips = true) {
	Project.visible_box = bounds.map(v => Math.ceil(v / 16 * 10) / 10);
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + file + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	if (clips) Blockbench.writeFile(ASSETS + 'animations\\' + file + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\life\\' + name + '.png', { content: img.cv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\life\\' + name + '_glow.png', { content: img.gv.toDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\' + file + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
}

// ---------------------------------------------------------------- Lebensbaum (TREE, also the 6 trees of the Grove): an old, gnarled tree
// About 4.4 blocks high and 2.8 across. Root flares grip the torn-up ground, the trunk is a chain of segments (so it can sway with
// overlap), sap veins run up the bark into a glowing heartwood knot on the front, five branches carry layered leaf clumps,
// sap fruit hangs under the crown. Clips: grow (roots crack out, trunk rises bent and whips straight, branches and clumps unfurl),
// idle (sway, crown lags the trunk), wither (leaves shed, fruit drops, branches droop).
async function tree() {
	await project('grove_tree');
	seed = 31; blossoms = 0.42; // sakura clusters all through the crown
	const C = 'catmullrom';
	const root = grp('tree');
	// torn-up ground
	const ground = grp('ground', root);
	for (let i = 0; i < 6; i++) {
		const p = polar(8 + rng() * 4, i * 60 + 45, 0.8), s = 3 + rng() * 2.5;
		box(ground, 'soil', [p[0], s * 0.3, p[2]], [s, s * 0.7, s * 0.9], [rng() * 30 - 15, i * 60 + rng() * 20, rng() * 30 - 15]);
	}
	// root flares
	const roots = [];
	for (let i = 0; i < 6; i++) {
		const deg = i * 60 + 15 + (rng() - 0.5) * 16;
		const p0 = polar(3.5, deg, 6), p1 = polar(9, deg + 6, 2.4), p2 = polar(14, deg + 10, 0.9), p3 = polar(17.5, deg + 4, 0.4);
		const rg = grp('root' + i, root, p0);
		seg(rg, 'bark', p0, p1, 3.6);
		seg(rg, 'bark', p1, p2, 2.4);
		seg(rg, 'bark', p2, p3, 1.4);
		roots.push(rg);
	}
	// trunk: a bent chain, thick foot with buttresses, sap veins
	const t0 = grp('trunk0', root, [0, 0, 0]);
	box(t0, 'bark', [0, 4.5, 0], [13, 9, 13], [0, 0, 0], { v: true, axis: 'y' });
	for (let i = 0; i < 4; i++) {
		const p = polar(6.8, i * 90 + 30, 3);
		box(t0, 'bark', p, [4, 6.5, 4.5], [0, -(i * 90 + 30), 0], { axis: 'y' });
	}
	const t1 = grp('trunk1', t0, [0, 9, 0], [0, 0, -3]);
	box(t1, 'bark', [0.4, 14, 0], [11, 10, 11], [0, 0, 0], { v: true, axis: 'y' });
	box(t1, 'heart', [0.4, 14.5, -5.7], [4, 5, 1.2], [0, 0, 0], { axis: 'y' });
	const t2 = grp('trunk2', t1, [0.6, 19, 0], [2, 0, 4]);
	box(t2, 'bark', [0.6, 23.5, 0], [10, 9, 10], [0, 0, 0], { v: true, axis: 'y' });
	// a broken-off stub on the side: cut heartwood end
	seg(t2, 'bark', [4.5, 22, 1], [9, 25.5, 2.5], 3);
	const t3 = grp('trunk3', t2, [0.6, 28, 0], [-3, 0, -4]);
	box(t3, 'bark', [0.4, 32, 0], [9, 8, 9], [0, 0, 0], { v: true, axis: 'y' });
	// branches with layered leaf clumps at their ends: a low, wide, heavy crown
	const crown = grp('crown', t3, [0, 36, 0]);
	const branches = [], clumps = [], ends = [];
	for (let k = 0; k < 5; k++) {
		const deg = k * 72 + 20, up = (k % 2) * 3;
		const b0 = polar(2.5, deg, 33 + k), b1 = polar(10, deg + 8, 40 + up * 0.5), b2 = polar(17, deg + 14, 44 + up);
		const bg = grp('branch' + k, crown, b0);
		seg(bg, 'bark', b0, b1, 4);
		seg(bg, 'bark', b1, b2, 2.6);
		seg(bg, 'bark', b1, polar(12, deg - 20, 46 + up), 1.6); // a side twig
		branches.push(bg); ends.push(b2);
		const big = grp('clump' + clumps.length, bg, [b2[0], b2[1] + 3, b2[2]]);
		blob(big, [b2[0], b2[1] + 3, b2[2]], 18, 12, deg + rng() * 20);
		clumps.push(big);
		const sk = polar(20, deg + 24, b2[1] - 3);
		const skirt = grp('clump' + clumps.length, bg, sk);
		blob(skirt, sk, 12, 8, deg + 40);
		clumps.push(skirt);
	}
	for (let k = 0; k < 5; k++) { // fill between the branches, so the crown reads as one mass
		const p = polar(12, k * 72 + 56, 48 + (k % 2) * 2);
		const g = grp('clump' + clumps.length, crown, p);
		blob(g, p, 15, 10, k * 72 + rng() * 30);
		clumps.push(g);
	}
	const cap = grp('clump' + clumps.length, crown, [0, 54, 0]);
	blob(cap, [0, 54, 0], 28, 11, 18);
	clumps.push(cap);
	const top = grp('clump' + clumps.length, crown, [1, 61, -1]);
	blob(top, [1, 61, -1], 16, 7, 50);
	clumps.push(top);
	// sakura flowers sitting on the clumps, tilted a little, so the crown is in bloom from every side
	for (const cg of clumps) {
		const cs = cg.children.filter(c => c instanceof Cube), top3 = cs[2];
		const wd = top3.to[0] - top3.from[0], cy = top3.to[1], cxz = top3.origin;
		const k = Math.max(1, Math.round(wd * wd / 30));
		for (let q = 0; q < k; q++) {
			const a = rng() * 360, r = Math.sqrt(rng()) * (wd / 2 - 1);
			const fp = polar(r, a, cy + 0.15);
			flower(cg, [cxz[0] + fp[0], fp[1], cxz[2] + fp[2]], 1.3 + rng() * 0.5, rng() * 72);
		}
	}
	// sap fruit hanging under the crown
	const pods = grp('pods', crown, [0, 40, 0]);
	for (let k = 0; k < 5; k++) {
		const e = ends[k], p = polar(14, k * 72 + 30, e[1] - 6);
		box(pods, 'bark', [p[0], p[1] + 2.2, p[2]], [0.8, 2.6, 0.8], [0, 0, 0], { axis: 'y' });
		box(pods, 'pod', [p[0], p[1], p[2]], [2.2, 3, 2.2], [0, 45, 0]);
	}
	const img = paint('tree');

	// grow: the ground bulges, roots crack out, the trunk rises bent and whips straight with overshoot, branches and clumps unfurl
	const g = clip('grow', 1.6, false);
	keys(g, ground, 'scale', [[0, [0.3, 0.3, 0.3]], [0.15, [1.15, 1.2, 1.15], C], [0.3, [1, 1, 1], C]]);
	keys(g, ground, 'position', [[0, [0, -2, 0]], [0.15, [0, 0.5, 0], C], [0.3, [0, 0, 0], C]]);
	roots.forEach((r, i) => keys(g, r, 'scale', [[0, [0, 0, 0]], [0.05 + i * 0.03, [0, 0, 0]], [0.25 + i * 0.03, [1.12, 1.12, 1.12], C], [0.38 + i * 0.03, [1, 1, 1], C]]));
	keys(g, t0, 'scale', [[0, [0.9, 0.04, 0.9]], [0.14, [0.95, 0.08, 0.95], C], [0.55, [1, 1.1, 1], C], [0.7, [1, 0.97, 1], C], [0.85, [1, 1, 1], C]]);
	[[t1, 10], [t2, 15], [t3, 20]].forEach(([tg, deg], i) => {
		const d = 0.05 * i;
		keys(g, tg, 'rotation', [[0, [0, 0, deg]], [0.3 + d, [0, 0, deg * 0.7], C], [0.6 + d, [0, 0, -deg * 0.2], C], [0.8 + d, [0, 0, 0], C]]);
	});
	branches.forEach((b, i) => keys(g, b, 'scale', [[0, [0, 0, 0]], [0.5 + i * 0.04, [0, 0, 0]], [0.8 + i * 0.04, [1.1, 1.1, 1.1], C], [0.95 + i * 0.04, [1, 1, 1], C]]));
	clumps.forEach((cg, i) => {
		const d = 0.85 + (i % 7) * 0.05;
		keys(g, cg, 'scale', [[0, [0, 0, 0]], [d, [0, 0, 0]], [d + 0.22, [1.15, 1.15, 1.15], C], [d + 0.35, [1, 1, 1], C]]);
	});
	keys(g, pods, 'scale', [[0, [0, 0, 0]], [1.3, [0, 0, 0]], [1.5, [1.15, 1.15, 1.15], C], [1.6, [1, 1, 1], C]]);
	fx(g, 0.0, 'sound', 'maxi:life.grow');
	fx(g, 0.08, 'particle', 'maxi:life_splinter');
	fx(g, 0.55, 'sound', 'maxi:life.snap');
	fx(g, 0.9, 'sound', 'maxi:life.bloom');
	fx(g, 1.0, 'particle', 'maxi:life_leaf');
	fx(g, 1.45, 'particle', 'maxi:life_pollen');

	// idle: the trunk sways, every segment a little later and further (the crown lags), clumps breathe
	const l = clip('idle', 4, true);
	[[t1, 0.8, 0], [t2, 1.2, 0.25], [t3, 1.6, 0.5]].forEach(([tg, amp, ph]) => {
		const k = [];
		for (let i = 0; i <= 8; i++) { const t = i * 0.5; k.push([t, [Math.sin((t / 4 + ph / 4) * Math.PI * 2 + 1) * amp * 0.4, 0, Math.sin((t / 4 + ph / 4) * Math.PI * 2) * amp], C]); }
		keys(l, tg, 'rotation', k);
	});
	clumps.forEach((cg, i) => {
		const ph = (i % 4) * 0.5;
		keys(l, cg, 'scale', [[0, [1, 1, 1]], [1 + ph, [1.03, 1.02, 1.03], C], [2 + ph, [1, 1, 1], C], [4, [1, 1, 1], C]]);
	});
	fx(l, 0.5, 'particle', 'maxi:life_petal'); // sakura petals drift down from the crown
	fx(l, 2.5, 'particle', 'maxi:life_petal');

	// wither: leaves shed clump by clump, fruit drops, branches droop, the trunk sags (the renderer then sinks and dissolves it)
	const w = clip('wither', 1.2, false);
	clumps.forEach((cg, i) => {
		const d = (i % 7) * 0.09;
		keys(w, cg, 'scale', [[0, [1, 1, 1]], [d, [1, 1, 1]], [d + 0.15, [1.06, 0.94, 1.06], C], [d + 0.45, [0, 0, 0], C]]);
		keys(w, cg, 'position', [[0, [0, 0, 0]], [d + 0.15, [0, 0, 0]], [d + 0.45, [0, -4, 0], C]]);
	});
	keys(w, pods, 'position', [[0, [0, 0, 0]], [0.15, [0, 1, 0], C], [0.5, [0, -30, 0]]]);
	keys(w, pods, 'scale', [[0, [1, 1, 1]], [0.4, [1, 1, 1]], [0.5, [0, 0, 0]]]);
	branches.forEach((b, i) => keys(w, b, 'rotation', [[0, [0, 0, 0]], [0.4, [0, 0, 0]], [1.0 + i * 0.03, [18, 0, 0], C], [1.2, [16, 0, 0], C]]));
	keys(w, t3, 'rotation', [[0, [0, 0, 0]], [0.5, [0, 0, 0]], [1.2, [0, 0, 8], C]]);
	fx(w, 0.05, 'particle', 'maxi:life_leaf');
	fx(w, 0.45, 'particle', 'maxi:life_leaf');
	fx(w, 0.7, 'sound', 'maxi:life.snap');
	fx(w, 0.95, 'particle', 'maxi:life_splinter');

	save('tree', [56, 70, 56], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- shared shapes for the smaller models
const CR = 'catmullrom';
/** A limb through the points, w0 thick at the start tapering to w1; opt (veins) only on the first `optSegs` pieces. */
function chain(g, mat, pts, w0, w1, opt = {}, optSegs = 1) {
	for (let i = 0; i < pts.length - 1; i++)
		seg(g, mat, pts[i], pts[i + 1], w0 + (w1 - w0) * i / Math.max(1, pts.length - 2), i < optSegs ? opt : {});
}
/** A thorn from point p, out along the unit-ish direction v, len long. */
const thorn = (g, p, v, len = 1.8, w = 0.6) => seg(g, 'thorn', p, [p[0] + v[0] * len, p[1] + v[1] * len, p[2] + v[2] * len], w);
const lerp3 = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
const add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
/** A five-petal flower facing up round a glowing heart; size = petal length. */
function flower(g, c, size = 1.4, turn = 0) {
	box(g, 'sap', c, [0.7, 0.7, 0.7]);
	for (let k = 0; k < 5; k++) {
		const t = polar(size, turn + k * 72, 0);
		seg(g, 'bloom', c, [c[0] + t[0], c[1] + 0.35, c[2] + t[2]], size * 0.75, { flat: 0.3 });
	}
}
/** Soil chunks in a ring: n lumps at radius r (+ up to dr), size s (+ up to ds). */
function soilRing(g, n, r, dr, s, ds, y = 0, deg0 = 0) {
	for (let i = 0; i < n; i++) {
		const p = polar(r + rng() * dr, deg0 + i * 360 / n + (rng() - 0.5) * 20, y), z = s + rng() * ds;
		box(g, 'soil', [p[0], y + z * 0.28, p[2]], [z, z * 0.6, z * 0.85], [rng() * 24 - 12, i * 360 / n + rng() * 30, rng() * 24 - 12]);
	}
}
/** Scale keys: 0 until t0, overshoot at t0 + rise, settle; the usual "grows, never pops" entry. */
const sprout = (t0, rise = 0.18, over = 1.12) => [[0, [0, 0, 0]], [t0, [0, 0, 0]], [t0 + rise, [over, over, over], CR], [t0 + rise * 1.5, [1, 1, 1], CR]];

// ---------------------------------------------------------------- Lebenssamen (SEED, the staff's shot; FRUIT, the tree's healing fruit)
// A seed in a brown husk, split open down front and back where the sap glows through, a sprout with two leaves on top.
// Clips: grow (swells out of nothing, the leaves unfold), idle (turns, the leaves flutter), wither (leaves droop, it shrinks away).
async function orb() {
	await project('grove_orb');
	TD = 4;
	seed = 41; CROWN = [6, 10];
	const root = grp('orb', null, [0, 4.5, 0]);
	const shell = grp('shell', root, [0, 4.5, 0]);
	box(shell, 'bark', [0, 4.5, 0], [3, 4.6, 3], [0, 0, 0], { axis: 'y', husk: true }); // three crossed boxes: a rounded husk
	box(shell, 'bark', [0, 4.5, 0], [3.8, 3.6, 3], [0, 0, 0], { axis: 'y', husk: true });
	box(shell, 'bark', [0, 4.5, 0], [3, 3.6, 3.8], [0, 0, 0], { axis: 'y', husk: true });
	box(shell, 'bark', [0, 4.5, 0], [3.3, 4, 3.3], [0, 45, 0], { axis: 'y', husk: true });
	box(shell, 'bark', [0, 4.5, 0], [2.2, 5.2, 2.2], [0, 45, 0], { axis: 'y', husk: true });
	for (const z of [-2.36, 2.36]) box(shell, 'sap', [0, 4.5, z], [0.7, 3.2, 0.2]); // the split, front and back (on the husk's edge)
	for (const x of [-2.36, 2.36]) box(shell, 'sap', [x, 4.5, 0], [0.2, 2.4, 0.6]); // and narrower down the sides
	const spr = grp('sprout', root, [0, 6.6, 0]);
	box(spr, 'bark', [0, 7.2, 0], [0.6, 1.6, 0.6], [0, 0, 0], { axis: 'y' });
	const leaves = [];
	for (const sd of [1, -1]) {
		const g = grp(sd > 0 ? 'leaf_r' : 'leaf_l', spr, [0, 7.8, 0]);
		box(g, 'leaf', [sd * 1.35, 8.1, 0], [2.4, 0.4, 1.4], [0, 0, sd * 22]);
		leaves.push([g, sd]);
	}
	const img = paint('orb');

	const g = clip('grow', 0.3, false);
	keys(g, root, 'scale', [[0, [0.2, 0.2, 0.2]], [0.18, [1.15, 1.15, 1.15], CR], [0.3, [1, 1, 1], CR]]);
	leaves.forEach(([lg, sd]) => keys(g, lg, 'rotation', [[0, [0, 0, -sd * 70]], [0.12, [0, 0, -sd * 70]], [0.26, [0, 0, sd * 8], CR], [0.3, [0, 0, 0], CR]]));
	fx(g, 0.1, 'particle', 'maxi:life_pollen');
	const l = clip('idle', 1.6, true);
	keys(l, root, 'rotation', [[0, [0, 0, 0]], [1.6, [0, -360, 0]]]);
	leaves.forEach(([lg, sd]) => keys(l, lg, 'rotation', [[0, [0, 0, 0]], [0.4, [0, 0, sd * 10], CR], [0.8, [0, 0, 0], CR], [1.2, [0, 0, sd * 6], CR], [1.6, [0, 0, 0], CR]]));
	const w = clip('wither', 0.6, false);
	leaves.forEach(([lg, sd]) => keys(w, lg, 'rotation', [[0, [0, 0, 0]], [0.3, [0, 0, -sd * 55], CR]]));
	keys(w, root, 'scale', [[0, [1, 1, 1]], [0.25, [1.05, 0.92, 1.05], CR], [0.6, [0, 0, 0], CR]]);
	fx(w, 0.1, 'particle', 'maxi:life_leaf');
	save('orb', [8, 10, 8], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Dornen (THORNS, where a seed hits): five thorny vines whip up out of
// the ground round the target and curl over it. Clips: grow (ground bursts, vines lash up with overshoot), idle (they writhe),
// wither (they droop and shrink back into the earth).
async function thorns() {
	await project('grove_thorns');
	TD = 3;
	seed = 53; CROWN = [12, 20];
	const root = grp('thorns');
	const ground = grp('ground', root);
	soilRing(ground, 6, 4, 2.5, 2, 1.5);
	const vines = [];
	for (let k = 0; k < 5; k++) {
		const deg = k * 72 + (rng() - 0.5) * 20, r0 = 3 + rng() * 1.5, hgt = 14 + rng() * 5, turn = k % 2 ? 40 : -40;
		const pts = [];
		for (let s = 0; s <= 5; s++) { const t = s / 5; pts.push(polar(r0 + 3.5 * Math.sin(t * Math.PI * 0.9) - 4 * t * t, deg + turn * t, -0.5 + t * hgt)); }
		const vg = grp('vine' + k, root, pts[0]);
		chain(vg, 'bark', pts, 1.9, 0.9);
		for (let s = 1; s < 5; s++) { // thorns at the joints, pointing out and up
			const o = polar(1, deg + turn * s / 5 + (s % 2 ? 70 : -70), 0);
			thorn(vg, pts[s], [o[0], 0.5, o[2]], 1.9 - s * 0.15);
		}
		const tip = pts[5];
		box(vg, 'leaf', [tip[0], tip[1] + 0.3, tip[2]], [2.8, 0.3, 1.5], [0, -deg, 20]);
		for (const s of [2, 4]) { const o = polar(1.6, deg + turn * s / 5 + (s % 4 ? -90 : 90), 0); seg(vg, 'leaf', pts[s], add(pts[s], [o[0], 0.9, o[2]]), 1.3, { flat: 0.2 }); }
		vines.push(vg);
	}
	const img = paint('thorns');

	const g = clip('grow', 0.35, false);
	keys(g, ground, 'scale', [[0, [0.3, 0.3, 0.3]], [0.1, [1.2, 1.3, 1.2], CR], [0.2, [1, 1, 1], CR]]);
	vines.forEach((v, i) => keys(g, v, 'scale', [[0, [0.2, 0, 0.2]], [i * 0.025, [0.2, 0, 0.2]], [0.2 + i * 0.025, [1.05, 1.15, 1.05], CR], [0.3 + i * 0.01, [1, 1, 1], CR]]));
	fx(g, 0, 'sound', 'maxi:life.snap');
	fx(g, 0.05, 'particle', 'maxi:life_splinter');
	const l = clip('idle', 1.2, true);
	vines.forEach((v, i) => {
		const a = 3, ph = i * 0.24;
		keys(l, v, 'rotation', [0, 0.3, 0.6, 0.9, 1.2].map(t => [t, [a * Math.sin((t + ph) / 1.2 * Math.PI * 2), 0, a * Math.cos((t + ph) / 1.2 * Math.PI * 2)], CR]));
	});
	const w = clip('wither', 0.6, false);
	vines.forEach((v, i) => keys(w, v, 'scale', [[0, [1, 1, 1]], [0.1 + i * 0.03, [1, 0.95, 1], CR], [0.55, [0.4, 0, 0.4], CR]]));
	keys(w, ground, 'scale', [[0, [1, 1, 1]], [0.4, [1, 1, 1]], [0.6, [0.6, 0.4, 0.6], CR]]);
	fx(w, 0.15, 'particle', 'maxi:life_splinter');
	save('thorns', [20, 22, 20], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Wurzelgriff (ROOTS): six gnarled roots break out of the ground in a ring
// and arch inward over the target like a closing hand, sap veins in their thick feet. Clips: grow (the ground heaves, roots crack out
// one after another and clamp down), idle (they squeeze), wither (they let go and sink).
async function roots() {
	await project('grove_roots');
	TD = 3;
	seed = 61; CROWN = [0, 22];
	const root = grp('roots');
	const ground = grp('ground', root);
	soilRing(ground, 8, 8, 2.5, 2.5, 2);
	const arms = [];
	for (let k = 0; k < 6; k++) {
		const deg = k * 60 + 10;
		const pts = [polar(9.5, deg, -1), polar(9.8, deg + 4, 6), polar(8.6, deg + 9, 12), polar(6, deg + 13, 17), polar(3, deg + 16, 20), polar(1, deg + 18, 20.5)];
		const g = grp('root' + k, root, pts[0]);
		chain(g, 'bark', pts, 3.4, 1.1, { v: true }, 2);
		seg(g, 'bark', pts[1], polar(12, deg - 8, 8), 1.3); // a rootlet reaching out
		thorn(g, pts[3], [0, 1, 0], 1.4, 0.6);
		seg(g, 'bark', pts[2], polar(10.5, deg + 20, 14.5), 0.9); // a twig
		seg(g, 'leaf', polar(10.5, deg + 20, 14.5), polar(11.8, deg + 26, 15.6), 1.4, { flat: 0.2 });
		seg(g, 'leaf', pts[4], add(pts[4], [0, 1.1, 0.4]), 1.2, { flat: 0.2 });
		box(g, 'moss', polar(9.4, deg + 2, 1.6), [3.6, 1.2, 3.6], [0, -deg, 0]);
		arms.push(g);
	}
	const img = paint('roots');

	const g = clip('grow', 0.5, false);
	keys(g, ground, 'scale', [[0, [0.4, 0.2, 0.4]], [0.12, [1.15, 1.4, 1.15], CR], [0.25, [1, 1, 1], CR]]);
	keys(g, ground, 'position', [[0, [0, -1.5, 0]], [0.12, [0, 0.6, 0], CR], [0.25, [0, 0, 0], CR]]);
	arms.forEach((a, i) => keys(g, a, 'scale', [[0, [0.3, 0, 0.3]], [0.06 + i * 0.03, [0.3, 0, 0.3]], [0.3 + i * 0.03, [1.08, 1.15, 1.08], CR], [0.42 + i * 0.012, [1, 1, 1], CR]]));
	fx(g, 0, 'sound', 'maxi:life.grow');
	fx(g, 0.08, 'particle', 'maxi:life_splinter');
	fx(g, 0.3, 'sound', 'maxi:life.snap');
	const l = clip('idle', 1.6, true);
	arms.forEach((a, i) => keys(l, a, 'scale', [[0, [1, 1, 1]], [0.4 + i * 0.05, [0.96, 1.03, 0.96], CR], [0.9 + i * 0.05, [1, 1, 1], CR], [1.6, [1, 1, 1], CR]]));
	const w = clip('wither', 0.6, false);
	arms.forEach((a, i) => keys(w, a, 'scale', [[0, [1, 1, 1]], [0.1 + i * 0.03, [1.1, 0.9, 1.1], CR], [0.55, [1.2, 0, 1.2], CR]]));
	fx(w, 0.1, 'sound', 'maxi:life.snap');
	fx(w, 0.12, 'particle', 'maxi:life_splinter');
	save('roots', [26, 24, 26], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Dornenwall (WALL): seven blocks wide. Nine gnarled posts with leaf crowns,
// three rows of sagging, braided thorn vines between them, earth heaped at every foot, a few pale blossoms in the leaves.
// Clips: grow (posts shoot up from the middle outward, vines unroll from post to post, crowns burst open), idle (crowns breathe),
// wither (crowns shed, vines sag, posts slump).
async function wall() {
	await project('grove_wall');
	seed = 71; CROWN = [28, 40]; blossoms = 0.3;
	const root = grp('wall');
	const X = []; for (let i = 0; i < 9; i++) X.push(-52 + i * 13);
	const posts = [], crowns = [], spans = [];
	for (let i = 0; i < 9; i++) {
		const x = X[i], lean = (rng() - 0.5) * 5, hgt = 30 + rng() * 4, mid = [x + lean * 0.4, hgt * 0.55, (rng() - 0.5) * 2], top = [x + lean, hgt, (rng() - 0.5) * 2];
		const pg = grp('post' + i, root, [x, 0, 0]);
		box(pg, 'soil', [x, 1, 0], [6, 2.4, 6.5], [0, rng() * 30 - 15, 0]);
		seg(pg, 'bark', [x, -0.5, 0], mid, 4.2, { v: true });
		seg(pg, 'bark', mid, top, 3.2);
		seg(pg, 'bark', mid, [x + lean * 0.4 + (i % 2 ? 4 : -4), hgt * 0.75, 1.5], 1.4); // a side shoot
		thorn(pg, mid, [i % 2 ? -1 : 1, 0.4, 0.6], 2);
		const cg = grp('crown' + i, pg, add(top, [0, 2, 0]));
		blob(cg, add(top, [0, 2.4, 0]), 14 + rng() * 3, 8 + rng() * 2, rng() * 40);
		posts.push(pg); crowns.push(cg);
	}
	for (let i = 0; i < 8; i++) {
		const sg = grp('span' + i, root, [X[i], 0, 0]);
		// crossed vines from foot to crown, an X between every two posts
		for (const [ya, yb, z] of [[3, 27, 1.8], [27, 3, -1.8]]) seg(sg, 'bark', [X[i] + 1.5, ya, z], [X[i + 1] - 1.5, yb, z], 1.6);
		if (rng() < 0.7) { const c = [(X[i] + X[i + 1]) / 2, 15 + (rng() - 0.5) * 4, 0]; const cl = grp('clump' + i, sg, c); blob(cl, c, 7, 5, rng() * 40); }
		for (const [y, z, w] of [[5, -1, 2.4], [12, 1.2, 2.2], [19, -0.8, 2], [26, 0.6, 1.8]]) {
			const a = [X[i] + 1.5, y + (rng() - 0.5), z], b = [X[i + 1] - 1.5, y + (rng() - 0.5), -z], m = [(a[0] + b[0]) / 2, y - 2 - rng(), (rng() - 0.5) * 2];
			seg(sg, 'bark', a, m, w);
			seg(sg, 'bark', m, b, w);
			for (const [p, q] of [[a, m], [m, b]]) {
				const c = lerp3(p, q, 0.5), sd = rng() < 0.5 ? 1 : -1;
				thorn(sg, c, [0, 0.35, sd], 2.2);
				thorn(sg, lerp3(p, q, 0.2), [0, -0.3, -sd], 1.6);
			}
			if (y > 10) box(sg, 'leaf', [m[0], m[1] + w * 0.6, m[2]], [3.4, 0.3, 1.8], [0, rng() * 60 - 30, 0]);
		}
		spans.push(sg);
	}
	const img = paint('wall');

	const g = clip('grow', 0.8, false);
	posts.forEach((p, i) => { const d = Math.abs(i - 4) * 0.05; keys(g, p, 'scale', [[0, [1, 0, 1]], [d, [1, 0, 1]], [d + 0.25, [1, 1.1, 1], CR], [d + 0.34, [1, 1, 1], CR]]); });
	spans.forEach((sp, i) => { const d = 0.18 + Math.abs(i - 3.5) * 0.05; keys(g, sp, 'scale', [[0, [0, 1, 1]], [d, [0, 1, 1]], [d + 0.2, [1.04, 1, 1], CR], [d + 0.28, [1, 1, 1], CR]]); });
	crowns.forEach((c, i) => keys(g, c, 'scale', sprout(0.4 + Math.abs(i - 4) * 0.04, 0.16, 1.15)));
	fx(g, 0, 'sound', 'maxi:life.grow');
	fx(g, 0.05, 'particle', 'maxi:life_splinter');
	fx(g, 0.3, 'sound', 'maxi:life.snap');
	fx(g, 0.55, 'sound', 'maxi:life.bloom');
	fx(g, 0.6, 'particle', 'maxi:life_leaf');
	const l = clip('idle', 2, true);
	crowns.forEach((c, i) => { const ph = (i % 3) * 0.3; keys(l, c, 'scale', [[0, [1, 1, 1]], [0.6 + ph, [1.04, 1.03, 1.04], CR], [1.3 + ph, [1, 1, 1], CR], [2, [1, 1, 1], CR]]); });
	const w = clip('wither', 0.6, false);
	crowns.forEach((c, i) => keys(w, c, 'scale', [[0, [1, 1, 1]], [(i % 4) * 0.05, [1, 1, 1]], [0.2 + (i % 4) * 0.05, [1.06, 0.9, 1.06], CR], [0.45 + (i % 4) * 0.03, [0, 0, 0], CR]]));
	spans.forEach(sp => keys(w, sp, 'position', [[0, [0, 0, 0]], [0.2, [0, 0, 0]], [0.6, [0, -4, 0], CR]]));
	posts.forEach((p, i) => keys(w, p, 'rotation', [[0, [0, 0, 0]], [0.25, [0, 0, 0]], [0.6, [i % 2 ? 6 : -6, 0, (i - 4) * 1.5], CR]]));
	fx(w, 0.05, 'particle', 'maxi:life_leaf');
	fx(w, 0.3, 'sound', 'maxi:life.snap');
	fx(w, 0.35, 'particle', 'maxi:life_splinter');
	save('wall', [118, 44, 16], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Blütensegen (BLOSSOM): a whirl of flowers round the caster. Two rings at
// two heights turn against each other: pale five-petal flowers with glowing hearts, a leaf trailing behind each, pollen motes.
// Clips: grow (the rings spiral out of the caster), idle (they turn, the whirl bobs), wither (they blow outward and fall).
async function blossom() {
	await project('grove_blossom');
	TD = 3;
	seed = 83; CROWN = [4, 30];
	const root = grp('blossom');
	const rings = [];
	for (const [name, R, y0, n, dir] of [['spin_a', 16, 9, 9, 1], ['spin_b', 11.5, 21, 7, -1]]) {
		const sg = grp(name, root, [0, y0, 0]);
		for (let k = 0; k < n; k++) {
			const deg = k * 360 / n, y = y0 + Math.sin(k * 1.7) * 2.5, p = polar(R, deg, y);
			flower(sg, p, 2.4, deg + k * 13);
			// two leaves and a stream of loose petals trailing behind it along the ring: the whirl reads as one sweep
			for (const [a, b, dy, wd] of [[0.25, 0.5, -1.2, 2.4], [0.45, 0.7, -0.6, 2]]) seg(sg, 'leaf', polar(R + 0.6, deg - dir * a * 360 / n, y + dy), polar(R + 0.6, deg - dir * b * 360 / n, y + dy - 0.8), wd, { flat: 0.22 });
			for (let q = 0; q < 3; q++) {
				const at = polar(R - 0.8 + q * 0.7, deg - dir * (0.55 + q * 0.13) * 360 / n, y + 1.2 - q * 0.9);
				seg(sg, 'bloom', at, add(at, polar(1.4, deg + q * 50, 0.3)), 1.1, { flat: 0.3 });
			}
			box(sg, 'sap', polar(R + 2, deg + dir * 90 / n, y + 2.2), [0.7, 0.7, 0.7]); // pollen
		}
		rings.push([sg, dir]);
	}
	const img = paint('blossom');

	const g = clip('grow', 0.5, false);
	rings.forEach(([sg, dir], i) => {
		keys(g, sg, 'scale', [[0, [0, 0.4, 0]], [0.05 * i, [0, 0.4, 0]], [0.32 + 0.05 * i, [1.12, 1, 1.12], CR], [0.45 + 0.03 * i, [1, 1, 1], CR]]);
		keys(g, sg, 'rotation', [[0, [0, -dir * 120, 0]], [0.45, [0, 0, 0], CR]]);
	});
	fx(g, 0, 'sound', 'maxi:life.bloom');
	fx(g, 0.2, 'particle', 'maxi:life_petal');
	fx(g, 0.35, 'particle', 'maxi:life_pollen');
	const l = clip('idle', 4, true);
	rings.forEach(([sg, dir]) => keys(l, sg, 'rotation', [[0, [0, 0, 0]], [4, [0, dir * 360, 0]]]));
	keys(l, root, 'position', [[0, [0, 0, 0]], [1, [0, 0.8, 0], CR], [2, [0, 0, 0], CR], [3, [0, -0.5, 0], CR], [4, [0, 0, 0], CR]]);
	fx(l, 1, 'particle', 'maxi:life_petal');
	fx(l, 3, 'particle', 'maxi:life_pollen');
	const w = clip('wither', 0.6, false);
	rings.forEach(([sg, dir]) => {
		keys(w, sg, 'scale', [[0, [1, 1, 1]], [0.3, [1.4, 1, 1.4], CR], [0.6, [1.7, 0, 1.7], CR]]);
		keys(w, sg, 'position', [[0, [0, 0, 0]], [0.6, [0, -5, 0], CR]]);
	});
	fx(w, 0.05, 'particle', 'maxi:life_petal');
	fx(w, 0.25, 'particle', 'maxi:life_leaf');
	save('blossom', [42, 34, 42], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Erdriese (GIANT): an arm of roots rises out of the ground behind the
// target and slams its fist down on it (pivot at the arm's foot, z 48; the fist lands at the origin). A core trunk with three root
// strands braided round it, a moss cuff at the wrist, leaves sprouting along it, a fist of bark with knotted knuckles and a glowing
// sap knot. Clips: grow (the old rise-and-slam: rise, wind up, strike at 0.9 s = server hit at tick 18, recoil), idle (holds the
// fist on the ground, breathing), wither (the arm sags and cracks apart).
async function giant() {
	await project('grove_giant');
	TD = 3;
	seed = 97; CROWN = [10, 56]; blossoms = 0.3;
	const Z = 48;
	const arm = grp('arm', null, [0, 0, Z]);
	const base = grp('base', arm, [0, 0, Z]);
	soilRing(base, 6, 5.5, 1.5, 2.6, 1.2, 0);
	base.children.forEach(c => { c.from[2] += Z; c.to[2] += Z; c.origin[2] += Z; });
	for (let i = 0; i < 4; i++) { const d = i * 90 + 45, a = polar(2.6, d, 7), b = polar(8.5, d + 12, 0.2); seg(base, 'bark', [a[0], a[1], a[2] + Z], [b[0], b[1], b[2] + Z], 2.6); }
	box(arm, 'bark', [0, 22, Z], [5.6, 40, 5.6], [0, 0, 0], { v: true, axis: 'y' });
	for (let s = 0; s < 3; s++) { // three strands braided round the core
		const pts = [];
		for (let k = 0; k <= 6; k++) { const t = k / 6, p = polar(3.2, s * 120 + t * 240, 2 + t * 40); pts.push([p[0], p[1], p[2] + Z]); }
		chain(arm, 'bark', pts, 2.5, 2.1);
	}
	box(arm, 'moss', [0, 42.6, Z], [7.4, 2.4, 7.4], [0, 20, 0]);
	for (let k = 0; k < 8; k++) { const p = polar(4, k * 95 + 30, 8 + k * 4.5); box(arm, 'leaf', [p[0], p[1], p[2] + Z], [3.2, 0.3, 1.8], [0, -(k * 95 + 30), 25]); }
	for (let k = 0; k < 3; k++) { const p = polar(3.6, k * 120 + 70, 18 + k * 9); box(arm, 'moss', [p[0], p[1], p[2] + Z], [3, 2.4, 3], [0, -(k * 120 + 70), 0]); }
	const hand = grp('hand', arm, [0, 50, Z]);
	box(hand, 'bark', [0, 50, Z], [10, 9, 9], [0, 0, 0], { axis: 'y' });
	for (let k = 0; k < 4; k++) box(hand, 'bark', [-3.6 + k * 2.4, 55, Z - 3.1], [2.3, 2.6, 3.2], [0, 0, 0], { axis: 'z', husk: true });
	box(hand, 'heart', [0, 50.4, Z - 4.8], [3.4, 3.4, 1], [0, 0, 0], { axis: 'y' });
	seg(hand, 'bark', [5, 47.5, Z - 2], [5.7, 52, Z - 4.4], 2.5); // thumb
	const tuft = grp('tuft', hand, [0, 54, Z + 4]);
	blob(tuft, [0, 54.2, Z + 3.6], 8, 5, 20);
	const img = paint('giant');

	const g = clip('grow', 1.1, false);
	keys(g, arm, 'rotation', [[0, [10, 0, 0]], [0.4583, [28, 0, 0], CR], [0.7083, [38, 0, 0], CR], [0.9167, [-78, 0, 0]], [1.0, [-72, 0, 0]], [1.0833, [-74, 0, 0]]]);
	keys(g, arm, 'position', [[0, [0, -56, 0]], [0.4583, [0, 0, 0], CR], [1.1, [0, 0, 0]]]);
	keys(g, hand, 'scale', [[0, [1, 1, 1]], [0.6, [1, 1, 1]], [0.8, [1.1, 0.94, 1.1], CR], [0.93, [0.94, 1.06, 0.94], CR], [1.05, [1, 1, 1], CR]]);
	keys(g, tuft, 'scale', sprout(0.35, 0.2, 1.15));
	fx(g, 0, 'sound', 'maxi:life.grow');
	fx(g, 0.05, 'particle', 'maxi:life_splinter');
	fx(g, 0.5, 'particle', 'maxi:life_leaf');
	fx(g, 0.9, 'sound', 'maxi:life.snap');
	fx(g, 0.92, 'particle', 'maxi:life_splinter');
	const l = clip('idle', 1, true);
	keys(l, arm, 'rotation', [[0, [-74, 0, 0]], [0.5, [-73, 0, 0], CR], [1, [-74, 0, 0], CR]]);
	keys(l, arm, 'position', [[0, [0, 0, 0]]]);
	const w = clip('wither', 0.6, false);
	keys(w, arm, 'rotation', [[0, [-74, 0, 0]], [0.6, [-80, 0, 2], CR]]);
	keys(w, arm, 'position', [[0, [0, 0, 0]], [0.6, [0, -6, 0], CR]]);
	keys(w, hand, 'scale', [[0, [1, 1, 1]], [0.15, [1.06, 0.94, 1.06], CR], [0.6, [0.7, 0.7, 0.7], CR]]);
	keys(w, tuft, 'scale', [[0, [1, 1, 1]], [0.3, [0, 0, 0], CR]]);
	fx(w, 0.1, 'particle', 'maxi:life_splinter');
	fx(w, 0.2, 'particle', 'maxi:life_leaf');
	save('giant', [110, 72, 40], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Hain der Uralten / Ewiger Frühling (GROVE, SPRING): the ground circle.
// About one block across; the renderer stretches it in x/z to the spell's radius and keeps the tufts (bones tuft0..11) at their own
// size. A ring of mossy root, a glowing sap line inside it, rootlets reaching out, tufts of grass and flowers round the edge.
// Clips: grow (the tufts sprout round the ring), idle (the ring turns slowly, tufts sway), wither (tufts shrink away).
async function circle() {
	await project('grove_circle');
	TD = 3;
	seed = 103; CROWN = [0, 4];
	const root = grp('circle');
	const ring = grp('ring', root);
	const R = 14, N = 16;
	for (let k = 0; k < N; k++) seg(ring, 'bark', polar(R, k * 360 / N, 0.7), polar(R, (k + 1) * 360 / N, 0.7), 2.2, { flat: 0.6 });
	for (let k = 0; k < N; k++) seg(ring, 'sap', polar(R - 2, k * 360 / N + 4, 0.25), polar(R - 2, (k + 1) * 360 / N - 4, 0.25), 0.5, { flat: 0.5 });
	for (let k = 0; k < 8; k++) { const d = k * 45 + 11; seg(ring, 'bark', polar(R + 0.6, d, 0.8), polar(R + 4, d + 8, 0.2), 1.4, { flat: 0.7 }); }
	for (let k = 0; k < 6; k++) { const d = k * 60 + 34, p = polar(R, d, 1.4); box(ring, 'moss', p, [3, 1, 2.2], [0, -d, 0]); }
	const flowers = grp('flowers', root);
	const tufts = [];
	for (let k = 0; k < 12; k++) {
		const d = k * 30 + 15, p = polar(R + (k % 2 ? -3.5 : 2.6), d, 0);
		const g = grp('tuft' + k, flowers, p);
		for (let b = 0; b < 5; b++) { const q = [p[0] + (b - 2) * 0.45, 0, p[2] + (b % 2) * 0.5 - 0.25]; seg(g, 'leaf', q, [q[0] + (b - 2) * 0.55, 2 + (b % 3) * 0.6, q[2] + (b - 2) * 0.25], 0.9, { flat: 0.25, shape: 'b' }); }
		if (k % 2 === 0) flower(g, [p[0], 2.9, p[2]], 0.9, k * 20);
		tufts.push(g);
	}
	const img = paint('circle');

	const g = clip('grow', 0.75, false);
	keys(g, ring, 'scale', [[0, [1, 0, 1]], [0.2, [1, 1.3, 1], CR], [0.3, [1, 1, 1], CR]]);
	tufts.forEach((t, i) => keys(g, t, 'scale', sprout(0.15 + i * 0.035, 0.16, 1.2)));
	fx(g, 0.2, 'sound', 'maxi:life.bloom');
	fx(g, 0.4, 'particle', 'maxi:life_pollen');
	const l = clip('idle', 12, true);
	keys(l, ring, 'rotation', [[0, [0, 0, 0]], [12, [0, -360, 0]]]);
	tufts.forEach((t, i) => { const ph = (i % 4) * 0.5; keys(l, t, 'rotation', [0, 2, 4, 6, 8, 10, 12].map(s => [s, [4 * Math.sin((s + ph) / 4 * Math.PI * 2), 0, 3 * Math.cos((s + ph) / 4 * Math.PI * 2)], CR])); });
	fx(l, 3, 'particle', 'maxi:life_pollen');
	fx(l, 9, 'particle', 'maxi:life_pollen');
	const w = clip('wither', 0.6, false);
	tufts.forEach((t, i) => keys(w, t, 'scale', [[0, [1, 1, 1]], [(i % 4) * 0.06, [1, 1, 1]], [0.45 + (i % 4) * 0.03, [0, 0, 0], CR]]));
	keys(w, ring, 'scale', [[0, [1, 1, 1]], [0.3, [1, 1, 1]], [0.6, [1, 0.2, 1], CR]]);
	fx(w, 0.1, 'particle', 'maxi:life_leaf');
	save('circle', [36, 8, 36], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Wiedergeburt (COCOON): eight bark ribs carrying broad leaf petals close
// round the fallen player, a glowing sap heart inside, roots gripping the ground. Same bones and pivots as the old cocoon
// (cocoon > rib0..7 turned 45° apart > hinge0..7, heart at y 14, base), so its clips wrap / pulse / bloom (Rebirth cutscene) are
// kept as they are: the animation file is not rewritten.
async function cocoon() {
	await project('grove_cocoon');
	TD = 3;
	seed = 113; CROWN = [0, 37];
	const root = grp('cocoon');
	const P0 = [[3.4, -1], [6.2, 4], [9.6, 8.6], [11.3, 13.5], [11.3, 18.2], [10, 22.6], [8, 26.6], [5.4, 30.6], [2.5, 34.5], [0.6, 37]];
	for (let k = 0; k < 8; k++) {
		const rib = grp('rib' + k, root, [0, 0, 0], [0, k * 45, 0]);
		const hinge = grp('hinge' + k, rib, [0, 0, 0]);
		const pts = P0.map(([x, y]) => [x, y, 0]);
		chain(hinge, 'bark', pts, 2, 1);
		for (let s = 1; s < pts.length - 1; s++) { // a broad leaf petal behind each piece of rib, wide enough to overlap its neighbours
			const a = pts[s], b = pts[s + 1], r = (a[0] + b[0]) / 2, wd = Math.max(1.6, 0.9 * r);
			// a dead vertical piece has no yaw of its own: lean it a hair outward so the petal's width lies across the rib
			const bx = Math.abs(b[0] - a[0]) < 0.05 ? b[0] + 0.05 : b[0];
			seg(hinge, 'leaf', [a[0] + 1.2, a[1] - 0.6, 0], [bx + 1.2, b[1], 0], wd, { flat: 0.35 / wd, shape: 's' });
		}
		seg(hinge, 'sap', [pts[3][0] + 1.55, pts[3][1], 0], [pts[5][0] + 1.55, pts[5][1], 0], 0.4); // a vein of sap down the petals
		// a leaf tip curling out at the top and one low down, so the outline isn't a smooth egg
		seg(hinge, 'leaf', [pts[7][0] + 1.3, pts[7][1], 0], [pts[7][0] + 3.6, pts[7][1] + 2.4, 0], 1.8, { flat: 0.06 });
		if (k % 2) seg(hinge, 'leaf', [pts[2][0] + 1.3, pts[2][1] + 1, 0], [pts[2][0] + 3.4, pts[2][1] - 0.6, 0], 1.6, { flat: 0.06 });
	}
	const heart = grp('heart', root, [0, 14, 0]);
	box(heart, 'pod', [0, 14, 0], [6, 8, 6], [0, 45, 0]);
	box(heart, 'pod', [0, 14, 0], [4.4, 11, 4.4]);
	box(heart, 'sap', [0, 14, 0], [2.4, 6, 2.4], [0, 20, 0]);
	const base = grp('base', root);
	for (let k = 0; k < 6; k++) { const d = k * 60 + 20; seg(base, 'bark', polar(4.5, d, 3), polar(12.5, d + 10, -1), 2.3); }
	soilRing(base, 6, 9, 2, 2.2, 1.2, 0, 50);
	const img = paint('cocoon');
	// the kept clips, loaded into the tab so the .bbmodel shows them too
	const anim = await new Promise(r => Blockbench.read([ROOT + 'blockbench\\old\\grove_cocoon.animation.json'], { readtype: 'text', errorbox: false }, f => r(f && f[0] ? f[0].content : null)));
	if (anim) try { Animator.loadFile({ content: anim, path: '' }); } catch (e) { /* the .bbmodel just has no clips */ }
	save('cocoon', [30, 42, 30], img, 'grove_cocoon', false);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Druidenstab (the druid's staff, an item): a gnarled shaft, a moss grip,
// three branches curling up round a living seed of sap that turns and bobs (bone glow_crystal, clip loop, as before), leaves and two
// small blossoms. Same height and pivots as the old staff, so the item's display transforms still fit.
async function staff() {
	await project('druid_staff');
	TD = 4;
	seed = 131; CROWN = [8, 36];
	const root = grp('staff');
	const pts = [[0, -0.8, 0], [0.25, 5.5, 0.1], [-0.3, 11.5, 0], [0.3, 17.5, -0.1], [-0.15, 22.5, 0], [0, 26.6, 0]];
	chain(root, 'bark', pts, 2.1, 1.6, { v: true }, 2);
	box(root, 'bark', [0, -0.7, 0], [2.8, 1.4, 2.8], [0, 45, 0], { axis: 'y' }); // the foot
	box(root, 'moss', [0, 13, 0], [2.7, 2.4, 2.7], [0, 30, 0]); // the grip
	box(root, 'leaf', [1.6, 9, -0.6], [2.6, 0.5, 1.5], [-12, -25, 10]);
	box(root, 'leaf', [-1.8, 15.2, 0.8], [2.6, 0.5, 1.5], [15, 30, -10]);
	const head = grp('head', root, [0, 29, 0]);
	for (const [a, b, c] of [[[0.6, 26, -0.3], [2.8, 29.4, -0.4], [2.5, 33.2, -0.4]], [[-0.6, 26, 0], [-2.8, 29.4, 0.2], [-2.5, 33.2, 0.2]], [[0, 26, 0.6], [0, 29.6, 2.6], [0, 33.4, 2.2]]]) {
		seg(head, 'bark', a, b, 1.4);
		seg(head, 'bark', b, c, 1.1);
		seg(head, 'bark', c, lerp3(c, [0, 34.8, 0.2], 0.6), 0.85);
	}
	box(head, 'leaf', [3.5, 33.2, -0.4], [2.6, 0.5, 1.6], [-10, -20, 8]);
	box(head, 'leaf', [-3.5, 33.2, 0.2], [2.6, 0.5, 1.6], [10, 20, -8]);
	box(head, 'leaf', [0.3, 26.5, -2.2], [2.6, 0.5, 1.6], [-20, -40, 12]);
	flower(head, [2.5, 34, -0.6], 0.8, 10);
	flower(head, [-2.3, 34, 0.5], 0.8, 40);
	const crystal = grp('glow_crystal', head, [0, 29, 0]);
	box(crystal, 'pod', [0, 30.5, 0.2], [2.6, 2.6, 2.6], [-45, 0, 45]);
	box(crystal, 'sap', [0, 30.5, 0.2], [1.6, 3.8, 1.6], [0, -45, 0]);
	box(crystal, 'sap', [3.2, 29, 1], [0.6, 0.6, 0.6]);
	box(crystal, 'sap', [-3, 31.8, -1], [0.6, 0.6, 0.6]);
	const img = paint('staff');
	const l = clip('loop', 4, true);
	keys(l, crystal, 'rotation', [[0, [0, 0, 0]], [4, [0, -360, 0]]]);
	keys(l, crystal, 'position', [[0, [0, 0, 0], CR], [2, [0, 0.6, 0], CR], [4, [0, 0, 0], CR]]);
	save('staff', [32, 56, 32], img, 'druid_staff');
	return img.W + 'x' + img.H;
}

const only = typeof LP_ONLY !== 'undefined' ? LP_ONLY : null;
const all = { tree, orb, thorns, roots, wall, blossom, giant, circle, cocoon, staff };
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) done.push(k + ':' + (await f()) + ':' + Cube.all.length);
return done;
