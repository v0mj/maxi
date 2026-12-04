// Bone path, overhaul 0.31: painted, UV-mapped GeckoLib models (docs/bone-style.md). Run inside Blockbench through the MCP
// eval_code (Blockbench.read this file, then run it as an async function). Each model gets its own tab, is saved to
// blockbench/bone_<name>.bbmodel and written to geo/bone_<name>.geo.json, animations/bone_<name>.animation.json,
// textures/entity/bone/<name>.png (painted) and <name>_glow.png (emissive mask for the Veil shader maxi:bone/spectral).
//
// Cubes only (GeckoLib 4.9.5 cannot render Blockbench meshes). Every cube face gets its own UV rect (shelf packer below,
// 1 texel per model pixel) and is painted by its material, taken from the cube name: bone_, stone_, gold_, char_.
// A "r" in the name (bone_r_3) carves a column of runes into its north/south faces: a charcoal groove on the painted
// texture, turquoise light on the glow mask. Light comes from the top left; colours only from the style guide palette.
// Units 1/16 block, y up, front = -Z. BP_ONLY = ['pillar', ...] limits the run.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const P = {
	ivory: ['#EFE6CF', '#D8CBA8', '#B8A983', '#8F8062'], stain: ['#7A6248', '#5C4734'],
	stone: ['#7C7A74', '#5E5C57', '#43413D'], char: ['#2A2724', '#1A1816'], gold: ['#E8C66A', '#B8914A', '#7A5C2E'],
	spec: ['#F2FBFF', '#BFEFF2', '#7FD9D3'], turq: ['#4FB3A9', '#2E7F7A'], blue: '#8AB6E8',
};
let n = 0, seed = 1, ground = 9, joints = false; // joints: stain the ends of every bone (a body's skeleton) // ground: stain fades out this many pixels above y = 0 (0 = never stained)
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
/** Stable hash noise in 0..1 (painting uses this, never rng(), so geometry and paint never share a random stream). */
function hash(a, b, c) { let h = Math.imul(a * 374761393 + b * 668265263 + c * 2147483647, 1274126177); h ^= h >>> 13; h = Math.imul(h, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; }
// in-between steps, mixed only from palette neighbours, so gradients get soft without new hues
const mix = (a, b, t = 0.5) => '#' + [1, 3, 5].map(k => Math.round(parseInt(a.substr(k, 2), 16) * (1 - t) + parseInt(b.substr(k, 2), 16) * t).toString(16).padStart(2, '0')).join('');
const fill = pal => pal.flatMap((col, k) => k ? [mix(pal[k - 1], col), col] : [col]);
const IV = fill(P.ivory), STN = fill(P.stone), CH = fill(P.char), STAIN_EDGE = mix(P.ivory[3], P.stain[0]);

function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
/** A cube from its centre and size; mat = bone | stone | gold | char, runes = carve runes into north/south. */
function box(g, mat, c, s, rot = [0, 0, 0], runes = false) {
	const cube = new Cube({ name: mat + (runes ? '_r_' : '_') + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2],
		to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2], origin: [c[0], c[1], c[2]], rotation: rot, box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
function keys(anim, g, channel, list) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, interp] of list) ba.addKeyframe({ channel, time: t, interpolation: interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 60 }).add(false);
}
/** Effect keyframes (GeckoLib sound_effects / particle_effects): BoneEntity plays them on the client. */
function fx(anim, t, channel, effect) {
	const ea = anim.animators.effects || (anim.animators.effects = new EffectAnimator(anim));
	ea.addKeyframe({ channel, time: t, data_points: [{ effect }] });
}
async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name; Project.model_identifier = name; Project.geometry_name = name;
	Project.box_uv = false;
	n = 0; seed = 7; ground = 9; joints = false;
}

// ---------------------------------------------------------------- UV layout: every face its own rect, shelf packed
const DIRS = ['north', 'south', 'east', 'west', 'up', 'down'];
function faceSize(c, d) {
	const s = [c.to[0] - c.from[0], c.to[1] - c.from[1], c.to[2] - c.from[2]].map(v => Math.max(1, Math.round(v)));
	return d === 'north' || d === 'south' ? [s[0], s[1]] : d === 'east' || d === 'west' ? [s[2], s[1]] : [s[0], s[2]];
}
function layout() {
	const faces = [];
	for (const c of Cube.all) for (const d of DIRS) { const [w, h] = faceSize(c, d); faces.push({ c, d, w, h }); }
	faces.sort((a, b) => b.h - a.h || b.w - a.w);
	for (const W of [64, 128]) {
		let x = 0, y = 0, row = 0, ok = true;
		for (const f of faces) {
			if (x + f.w > W) { x = 0; y += row; row = 0; }
			f.x = x; f.y = y; x += f.w; row = Math.max(row, f.h);
		}
		const H = [32, 64, 128, 256].find(h => h >= y + row);
		if (H && H <= W * 2) {
			Project.texture_width = W; Project.texture_height = H;
			for (const f of faces) f.c.faces[f.d].uv = [f.x, f.y, f.x + f.w, f.y + f.h];
			return { W, H, faces };
		}
	}
	throw new Error('model too big for a 128 texture');
}

// ---------------------------------------------------------------- materials
// rune columns: a 1px spine with side strokes, read as carved script rather than faces
const GLYPHS = [[[0, 1, 0], [1, 1, 0], [0, 1, 0]], [[0, 1, 0], [0, 1, 1], [0, 1, 0]], [[1, 1, 0], [0, 1, 0], [0, 1, 1]],
	[[0, 1, 1], [0, 1, 0], [1, 1, 0]], [[0, 1, 0], [1, 0, 1], [0, 1, 0]], [[1, 1, 1], [0, 1, 0], [0, 1, 0]]];
const LIT = { north: -0.25, west: -0.45, south: 0.35, east: 0.55, up: -0.9, down: 1.6 };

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
/** World position (unrotated) of face pixel i, j. */
function wpos(c, d, i, j) {
	const f = c.from, t = c.to;
	switch (d) {
		case 'north': return [t[0] - i - 0.5, t[1] - j - 0.5, f[2]];
		case 'south': return [f[0] + i + 0.5, t[1] - j - 0.5, t[2]];
		case 'east': return [t[0], t[1] - j - 0.5, t[2] - i - 0.5];
		case 'west': return [f[0], t[1] - j - 0.5, f[2] + i + 0.5];
		case 'up': return [f[0] + i + 0.5, t[1], f[2] + j + 0.5];
		default: return [f[0] + i + 0.5, f[1], t[2] - j - 0.5];
	}
}
/** Continuous shade 0 (light) .. 1 (dark) to a ramp colour, softly dithered at the band edges. */
// colours blended between the palette stops, no dither (a dither pattern reads as speckle noise)
const rgbOf = c => { const v = parseInt(c.slice(1), 16); return [v >> 16, v >> 8 & 255, v & 255]; };
const ramp = (pal, t) => {
	const f = clamp(t, 0, 0.999) * (pal.length - 1), k = Math.floor(f), u = f - k;
	const a = rgbOf(pal[k]), b = rgbOf(pal[Math.min(pal.length - 1, k + 1)]);
	return '#' + a.map((v, i) => Math.round(v + (b[i] - v) * u).toString(16).padStart(2, '0')).join('');
};

function paintFace(ctx, glow, f, ci) {
	const { c, d, x, y, w, h } = f;
	const mat = c.name.split('_')[0], runes = c.name.includes('_r_');
	const px = (i, j, col) => { ctx.fillStyle = col; ctx.fillRect(x + i, y + j, 1, 1); };
	const gp = (i, j, col) => { glow.fillStyle = col; glow.fillRect(x + i, y + j, 1, 1); };
	const side = d !== 'up' && d !== 'down';
	const dn = DIRS.indexOf(d);
	if (mat === 'bone') {
		// grooves: fixed per face (hash), so they never depend on how many random numbers were drawn before
		const grooves = side && w >= 4 ? [1 + Math.floor(hash(ci, dn, 1) * (w - 2)), w >= 7 ? 1 + Math.floor(hash(ci, dn, 2) * (w - 2)) : -1] : [];
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const v = h > 1 ? j / (h - 1) : 0.5, p = wpos(c, d, i, j);
			const nz = fbm(p[0], p[1], p[2], 4) - 0.5;
			let s;
			if (side) {
				s = 0.7 + 1.1 * v + LIT[d] + 1.6 * nz;
				if (w > 2) { if (i === 0) s -= 0.6; if (i === w - 1) s += 0.7; }
				if (h > 2) { if (j === 0) s -= 0.5; if (j === h - 1) s += 0.6; }
				if (grooves.includes(i) && j > 0 && j < h - 1 && vnoise(i * 3.1, j / 2.5, ci + dn * 97) < 0.8) s += 1.1;
				if (joints && h > 2 && (j === 0 || j === h - 1)) s += 0.8; // soft joint shadow at both ends
			} else if (d === 'up' && w >= 4 && h >= 4 && !joints) {
				// the end of a cut bone: ivory rim, porous core (coherent pores, not speckle)
				const dx = (i + 0.5) / w - 0.5, dy = (j + 0.5) / h - 0.5, r = Math.max(Math.abs(dx), Math.abs(dy)) * 2;
				if (r < 0.45) { px(i, j, vnoise(i / 1.4, j / 1.4, ci * 3 + 1) < 0.45 ? P.char[0] : P.stain[1]); continue; }
				s = r > 0.8 ? 0.2 + (dx + dy > 0 ? 1.2 : 0) : 1.6 + 1.4 * nz;
			} else s = LIT[d] + 1.2 + 1.4 * nz;
			let col = ramp(IV, (s + 0.5) / 4, i, j);
			// stained near the ground it tore through: soft connected patches, thicker the lower they sit
			const st = ground > 0 ? clamp(1 - p[1] / ground, 0, 1) * 0.62 : joints ? 0 : 0.26;
			const m = fbm(p[0] + 40, p[1] + 11, p[2] - 23, 3.5);
			if (m < st) col = m < st - 0.2 ? P.stain[1] : m < st - 0.05 ? P.stain[0] : STAIN_EDGE;
			if (joints && side && h > 2 && (j === 0 || j === h - 1) && fbm(p[0] + 90, p[1], p[2], 2.5) > 0.72) col = STAIN_EDGE; // rarely a stain at a joint
			px(i, j, col);
		}
		if (runes && (d === 'north' || d === 'south') && w < 4 && h >= 5) { // too narrow for glyphs: a dashed seam of light
			const ci = Math.floor(w / 2);
			for (let j = 1; j < h - 1; j++) if (j % 3 !== 0) { px(ci, j, P.stain[1]); gp(ci, j, j % 3 === 1 ? P.spec[2] : P.spec[1]); }
		}
		if (runes && (d === 'north' || d === 'south') && w >= 4 && h >= 5) {
			const ci = Math.floor((w - 3) / 2);
			for (let j = 1, k = Math.floor(hash(ci, dn, 7) * GLYPHS.length); j + 3 <= h - 1; j += 4, k++) { // own fixed seed per face
				const g = GLYPHS[k % GLYPHS.length];
				for (let a = 0; a < 3; a++) for (let b = 0; b < 3; b++) if (g[a][b]) {
					px(ci + b, j + a, P.stain[1]);
					gp(ci + b, j + a, (a === 1 && b === 1) ? P.spec[1] : P.spec[2]);
				}
			}
		}
	} else if (mat === 'stone') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const v = h > 1 ? j / (h - 1) : 0.5, p = wpos(c, d, i, j);
			let s = (side ? 0.35 + 0.9 * v : 0.6) + LIT[d] * 0.6 + 1.8 * (fbm(p[0], p[1], p[2], 3) - 0.5);
			if ((i === 0 || i === w - 1) && (j === 0 || j === h - 1)) s += 1.2; // chipped corners
			if (side && j === 0) s -= 0.4;
			let col = ramp(STN, (s + 0.5) / 3, i, j);
			if (d === 'up' && fbm(p[0] + 20, p[1], p[2] - 20, 2) > 0.73) col = P.ivory[3]; // bone dust, in small drifts
			px(i, j, col);
		}
		if (w * h > 18) { // one crack, a short walk, fixed per face
			let i = Math.floor(hash(ci, dn, 3) * w), j = 0, k = 4;
			while (j < h) { px(i, j, P.char[0]); j++; i = clamp(i + Math.floor(hash(ci, dn, k++) * 3) - 1, 0, w - 1); if (hash(ci, dn, k++) < 0.15) break; }
		}
	} else if (mat === 'gold') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			let col = side ? (j === 0 ? P.gold[0] : j === h - 1 ? P.gold[2] : P.gold[1]) : (d === 'up' ? P.gold[1] : P.gold[2]);
			if (side && i === w - 1) col = P.gold[2];
			if (side && j === 0 && i % 4 === 2) col = P.spec[0];
			px(i, j, col);
		}
	} else if (mat === 'spirit') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const edge = i === 0 || j === 0 || i === w - 1 || j === h - 1;
			px(i, j, edge ? P.spec[2] : P.spec[1]);
			gp(i, j, edge ? P.spec[2] : P.spec[0]);
		}
	} else if (mat === 'circle') {
		// rings drawn only into the glow mask; the solid pass stays empty and the cutout drops it
		if (d !== 'up' && d !== 'down') return;
		const R = Math.min(w, h) / 2, cx = w / 2, cy = h / 2;
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const dx = i + 0.5 - cx, dy = j + 0.5 - cy, r = Math.hypot(dx, dy) / R, a = Math.atan2(dy, dx);
			const sector = Math.floor((a + Math.PI) / (Math.PI * 2) * 24);
			let col = null;
			if (r > 0.94 && r <= 1.0) col = P.spec[2];
			else if (r > 0.8 && r <= 0.9 && sector % 2 === 0) col = sector % 6 === 0 ? P.spec[1] : P.turq[0]; // glyph band
			else if (r > 0.7 && r <= 0.75) col = P.spec[2];
			else if (r <= 0.7) { // hexagram
				for (let k = 0; k < 6; k++) {
					const t0 = k * Math.PI / 3, t1 = t0 + 2 * Math.PI / 3;
					const ax = Math.cos(t0) * 0.7 * R, ay = Math.sin(t0) * 0.7 * R, bx = Math.cos(t1) * 0.7 * R, by = Math.sin(t1) * 0.7 * R;
					const ex = bx - ax, ey = by - ay, L = Math.hypot(ex, ey);
					if (Math.abs((dx - ax) * ey - (dy - ay) * ex) / L < 0.55) { col = P.turq[0]; break; }
				}
				if (r < 0.14 && r > 0.08) col = P.spec[1];
			}
			if (col) gp(i, j, col);
		}
	} else {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const p = wpos(c, d, i, j); px(i, j, ramp(CH, 0.3 + 1.8 * (fbm(p[0], p[1], p[2], 2.5) - 0.5), i, j)); }
	}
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

function save(name, bounds, img) {
	Project.visible_box = bounds.map(v => Math.ceil(v / 16 * 10) / 10);
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\bone_' + name + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\bone_' + name + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\bone\\' + name + '.png', { content: img.cv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\bone\\' + name + '_glow.png', { content: img.gv.toDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\bone_' + name + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
}

// ---------------------------------------------------------------- Knochenpfahl: a curved, knuckled bone spike tearing through stone
// Base at y = 0, about 2.8 blocks high at size 1; the renderer drives it up out of the ground (BoneRenderer.offsetY).
async function pillar() {
	await project('bone_pillar');
	const root = grp('pillar');
	const base = grp('base', root);
	// slabs of ground pushed up and outward round the foot
	box(base, 'stone', [6.5, 1.2, 1], [6, 3, 8], [0, 0, -18]);
	box(base, 'stone', [-6, 1.2, -1.5], [5, 3, 7], [0, 8, 16]);
	box(base, 'stone', [0.5, 1.2, 6.5], [8, 3, 5], [16, -6, 0]);
	box(base, 'stone', [-1, 1.2, -6.5], [7, 3, 5], [-15, 10, 0]);
	box(base, 'stone', [8.5, 1, -5.5], [2, 2, 2], [0, 30, 20]);
	box(base, 'stone', [-7.5, 1, 6], [3, 2, 2], [10, -25, 0]);
	// the spike: a chain of segments, each turned a little further, so it curves as it rises
	const s0 = grp('spike0', root, [0, 0, 0]);
	box(s0, 'bone', [0, 4, 0], [9, 6, 9], [0, 0, 0], true);
	box(s0, 'bone', [0, 9, 0], [8, 4, 8]);
	box(s0, 'gold', [0, 7.25, 0], [9.4, 1.5, 9.4]);
	box(s0, 'bone', [0, 11.2, 0], [8.6, 1.4, 8.6]);
	box(s0, 'bone', [-6.4, 8.6, -1], [2, 5, 2], [0, 0, 50]);
	box(s0, 'bone', [-9.5, 11.2, -1], [1, 3, 1], [0, 0, 50]);
	const s1 = grp('spike1', s0, [0, 12, 0], [-3, 0, -6]);
	box(s1, 'bone', [0, 14.5, 0], [7, 5, 7], [0, 0, 0], true);
	box(s1, 'bone', [0, 19.5, 0], [6, 5, 6], [0, 0, 0], true);
	box(s1, 'bone', [0, 22.4, 0], [6.6, 1.2, 6.6]);
	box(s1, 'bone', [5, 16.3, 1], [2, 6, 2], [0, 0, -40]);
	box(s1, 'bone', [7.9, 19.7, 1], [1, 3, 1], [0, 0, -40]);
	const s2 = grp('spike2', s1, [0, 23, 0], [-4, 0, -7]);
	box(s2, 'bone', [0, 25.5, 0], [5, 5, 5], [0, 0, 0], true);
	box(s2, 'bone', [0, 30, 0], [4, 4, 4]);
	box(s2, 'bone', [0, 26.4, -3.6], [1.5, 4, 1.5], [-45, 0, 0]);
	const s3 = grp('spike3', s2, [0, 32, 0], [-4, 0, -8]);
	box(s3, 'bone', [0, 34, 0], [3, 4, 3]);
	box(s3, 'bone', [0, 38, 0], [2.4, 4, 2.4]);
	const s4 = grp('spike4', s3, [0, 40, 0], [-3, 0, -9]);
	box(s4, 'bone', [0, 41.5, 0], [1.6, 3, 1.6]);
	box(s4, 'bone', [0, 44, 0], [1, 2, 1]);
	const img = paint('pillar');
	// form: the spike bursts up bent and whips straight, overshooting a little, then settles (the renderer lifts it out of the ground)
	const C = 'catmullrom', a = clip('rise', 0.5, false);
	keys(a, root, 'scale', [[0, [1, 0.55, 1]], [0.16, [1, 1.12, 1], C], [0.3, [1, 0.97, 1], C], [0.42, [1, 1, 1], C]]);
	[[s1, 12], [s2, 16], [s3, 20], [s4, 24]].forEach(([g, deg], i) => {
		const d = 0.04 * i;
		keys(a, g, 'rotation', [[0, [0, 0, deg]], [0.12 + d, [0, 0, deg * 0.6], C], [0.24 + d, [0, 0, -deg * 0.18], C], [0.36 + d, [0, 0, 0], C]]);
	});
	fx(a, 0.16, 'sound', 'maxi:bone.crack');
	fx(a, 0.24, 'particle', 'maxi:spectral');
	keys(clip('loop', 1, true), root, 'rotation', [[0, [0, 0, 0]], [1, [0, 0, 0]]]);
	save('pillar', [28, 50, 28], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- the thrown bone javelin: point first (-Z), a barbed head with a spectral tip
async function javelin() {
	await project('bone_javelin');
	ground = 0;
	const root = grp('javelin');
	const spin = grp('spin', root);
	box(spin, 'bone', [0, 0, 1.5], [1.5, 1.5, 11]);
	box(spin, 'gold', [0, 0, 3.5], [2, 2, 1]);
	box(spin, 'gold', [0, 0, -2.5], [2, 2, 1]);
	box(spin, 'char', [0, 0, 5.25], [1.8, 1.8, 2.5]);
	box(spin, 'bone', [0, 0, 7.75], [2.5, 2.5, 1.5]);
	box(spin, 'bone', [0, 0, -5], [2.5, 2.5, 3]);
	box(spin, 'bone', [0, 0, -7.25], [1.5, 1.5, 1.5]);
	box(spin, 'bone', [1.4, 0, -4.2], [0.8, 0.8, 2.2], [0, -32, 0]);
	box(spin, 'bone', [-1.4, 0, -4.2], [0.8, 0.8, 2.2], [0, 32, 0]);
	box(spin, 'spirit', [0, 0, -8.75], [0.8, 0.8, 1.5]);
	const img = paint('javelin');
	keys(clip('loop', 1, true), root, 'rotation', [[0, [0, 0, 0]], [1, [0, 0, 0]]]);
	save('javelin', [6, 6, 20], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- the bone prison: a ribcage closed round the victim
// A spine of vertebrae behind the victim, ribs growing round both sides to a breastbone in front, an arch over the top,
// spirit cores where ribs meet bone. 1 block wide inside and 2 high at scale 1; the renderer scales it to the caged mob.
function seg(g, mat, p, q, w) {
	const v = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...v);
	const pitch = Math.asin(v[1] / L) * 180 / Math.PI, yaw = Math.atan2(v[0], v[2]) * 180 / Math.PI;
	// barely longer than the gap: at a bend the corners of a longer box poke out of the curve as jagged light steps
	return box(g, mat, [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2], [w, w, L + w * 0.2], [-pitch, yaw, 0]);
}
async function prison() {
	await project('bone_prison');
	const root = grp('prison');
	const R = 9, H = 32;
	const a = clip('rise', 0.7, false);
	const spine = grp('spine', root, [0, 0, R]);
	for (let y = 0; y < H - 2; y += 3) {
		box(spine, 'bone', [0, y + 1, R], [4, 2, 4]);
		box(spine, 'char', [0, y + 2.5, R], [3, 1, 3]);
		box(spine, 'bone', [0, y + 1.25, R + 3], [1, 1.5, 2]);
	}
	keys(a, spine, 'position', [[0, [0, -H, 0]], [0.25, [0, 1, 0], 'catmullrom'], [0.32, [0, 0, 0], 'catmullrom']]);
	for (let i = 0; i < 4; i++) {
		const y = 14 + i * 5.5;
		const rib = grp('rib' + i, root, [0, y, R]);
		for (const sd of [1, -1]) {
			let prev = null;
			for (let k = 0; k <= 16; k++) { // 16 short pieces per side: a smooth curve, no corners sticking out
				const th = k * 11.25 * Math.PI / 180, rr = R * (1 - 0.08 * Math.sin(th));
				const pt = [sd * rr * Math.sin(th), y - 9 * Math.pow(k / 16, 1.4), rr * Math.cos(th)];
				if (prev) seg(rib, 'bone', prev, pt, i === 0 ? 1.4 : 1.8);
				prev = pt;
			}
		}
		box(rib, 'spirit', [0, y - 9, -R - 0.6], [1.2, 1.2, 1.2]);
		const d0 = 0.2 + i * 0.07;
		keys(a, rib, 'scale', [[0, [0, 1, 0]], [d0, [0, 1, 0]], [d0 + 0.2, [1.08, 1, 1.08], 'catmullrom'], [d0 + 0.28, [1, 1, 1], 'catmullrom']]);
	}
	const top = grp('top', root, [0, H, 0]);
	box(top, 'bone', [0, 15, -R], [2.4, 24, 2.4], [0, 0, 0], true);
	let prev = [0, H - 2, R];
	for (let k = 1; k <= 16; k++) {
		const th = k * 11.25 * Math.PI / 180;
		const pt = [0, (H - 2) + 4 * Math.sin(th) - (k / 16) * 4, R * Math.cos(th)];
		seg(top, 'bone', prev, pt, 2);
		prev = pt;
	}
	box(top, 'gold', [0, H + 1.5, 0], [3, 3, 3]);
	box(top, 'spirit', [0, H + 3.4, 0], [1.2, 1.2, 1.2]);
	keys(a, top, 'scale', [[0, [0, 0, 0]], [0.5, [0, 0, 0]], [0.62, [1.1, 1.1, 1.1], 'catmullrom'], [0.7, [1, 1, 1], 'catmullrom']]);
	const gnd = grp('ground', root);
	for (const [x, z, sz] of [[R, 2, 3], [-R, -2, 3], [6, -R + 1, 2.5], [-6, R - 1, 2.5], [-R + 1, 6, 2], [R - 1, -6, 2]])
		box(gnd, 'stone', [x, sz / 2 - 0.5, z], [sz, sz, sz], [0, 22.5, 0]);
	fx(a, 0.25, 'sound', 'maxi:bone.crack');
	fx(a, 0.62, 'sound', 'maxi:bone.rune');
	fx(a, 0.62, 'particle', 'maxi:spectral');
	keys(clip('loop', 2, true), top, 'scale', [[0, [1, 1, 1]], [1, [1.03, 1.03, 1.03], 'catmullrom'], [2, [1, 1, 1], 'catmullrom']]);
	const img = paint('prison');
	save('prison', [24, 38, 26], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- the bone sentinel: a vertebra column on a stone plinth, crowned by a painted skull
// The skull looks where the sentinel is turned (the renderer turns the whole model to the entity yaw); front = -Z.
async function sentinel() {
	await project('bone_sentinel');
	const root = grp('sentinel');
	const body = grp('body', root);
	box(body, 'stone', [0, 2, 0], [11, 4, 11]);
	box(body, 'stone', [0, 4.5, 0], [8, 1, 8], [0, 45, 0]);
	let y = 5;
	for (const [w, h] of [[8, 5], [7, 5], [7, 4], [6, 4]]) {
		box(body, 'bone', [0, y + h / 2, 0], [w, h, w], [0, 0, 0], h >= 5);
		box(body, 'bone', [0, y + h / 2, w / 2 + 1], [1.5, h - 1, 2]);
		box(body, 'char', [0, y + h + 0.5, 0], [w - 2, 1, w - 2], [0, 45, 0]);
		y += h + 1;
	}
	for (const sd of [1, -1]) {
		box(body, 'bone', [sd * 5, 14, 0], [2, 6, 2], [0, 0, -sd * 20]);
		box(body, 'bone', [sd * 6.5, 19.5, 0], [1.6, 6, 1.6], [0, 0, sd * 8]);
		box(body, 'bone', [sd * 5.2, 24, -0.5], [1.2, 4, 1.2], [0, 0, sd * 35]);
	}
	const head = grp('head', body, [0, 28, 0]);
	box(head, 'bone', [0, 32, 0.2], [8, 7, 8]);
	box(head, 'bone', [0, 28.8, -0.6], [6, 2, 6]);
	box(head, 'char', [0, 29.9, -3.62], [5, 0.6, 0.3]);
	box(head, 'bone', [0, 34, -3.9], [8.2, 1.2, 1]);
	for (const sd of [1, -1]) {
		box(head, 'char', [sd * 1.9, 32.1, -3.86], [2.8, 2.4, 0.3], [0, 0, sd * 8]);
		box(head, 'spirit', [sd * 1.9, 31.8, -3.95], [0.8, 0.8, 0.3]);
	}
	box(head, 'char', [0, 30.7, -3.86], [1.2, 1, 0.3]);
	for (const [w, d, x, z] of [[8.6, 0.8, 0, -4.1], [8.6, 0.8, 0, 4.5], [0.8, 8.6, -4.3, 0.2], [0.8, 8.6, 4.3, 0.2]]) box(head, 'gold', [x, 35, z], [w, 1, d]);
	for (const [x, z] of [[0, -4.4], [-3, -4.4], [3, -4.4], [-4.4, 0], [4.4, 0]]) box(head, 'gold', [x, 36.2, z + 0.2], [1, 1.6, 1]);
	const a = clip('rise', 0.7, false);
	keys(a, body, 'position', [[0, [0, -38, 0]], [0.38, [0, 2, 0], 'catmullrom'], [0.55, [0, -0.5, 0], 'catmullrom'], [0.7, [0, 0, 0], 'catmullrom']]);
	keys(a, head, 'rotation', [[0, [25, 0, 0]], [0.45, [25, 0, 0]], [0.6, [-8, 0, 0], 'catmullrom'], [0.7, [0, 0, 0], 'catmullrom']]);
	fx(a, 0.38, 'sound', 'maxi:bone.crack');
	fx(a, 0.6, 'sound', 'maxi:bone.rune');
	fx(a, 0.6, 'particle', 'maxi:spectral');
	keys(clip('loop', 3, true), head, 'rotation', [[0, [0, 0, 0]], [1.5, [-3, 0, 0], 'catmullrom'], [3, [0, 0, 0], 'catmullrom']]);
	const img = paint('sentinel');
	save('sentinel', [16, 42, 16], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- the sovereign circle: three painted rings of light under the caster, turning at
// different speeds and heights (glow mask only, drawn by the spectral shader). 3 blocks across.
async function circle() {
	await project('bone_circle');
	ground = 0;
	const root = grp('circle');
	const outer = grp('ring_outer', root, [0, 0.2, 0]);
	box(outer, 'circle', [0, 0.2, 0], [48, 0.01, 48]);
	const mid = grp('ring_mid', root, [0, 1.2, 0]);
	box(mid, 'circle', [0, 1.2, 0], [30, 0.01, 30]);
	const inner = grp('ring_inner', root, [0, 2.6, 0]);
	box(inner, 'circle', [0, 2.6, 0], [16, 0.01, 16]);
	const a = clip('rise', 0.6, false);
	keys(a, root, 'scale', [[0, [0.2, 1, 0.2]], [0.4, [1.08, 1, 1.08], 'catmullrom'], [0.6, [1, 1, 1], 'catmullrom']]);
	keys(a, outer, 'rotation', [[0, [0, -90, 0]], [0.6, [0, 0, 0], 'catmullrom']]);
	fx(a, 0.4, 'particle', 'maxi:spectral');
	const l = clip('loop', 12, true);
	keys(l, outer, 'rotation', [[0, [0, 0, 0]], [12, [0, 360, 0]]]);
	keys(l, mid, 'rotation', [[0, [0, 0, 0]], [12, [0, -720, 0]]]);
	keys(l, inner, 'rotation', [[0, [0, 0, 0]], [12, [0, 1080, 0]]]);
	keys(l, inner, 'position', [[0, [0, 0, 0]], [3, [0, 0.6, 0], 'catmullrom'], [6, [0, 0, 0], 'catmullrom'], [9, [0, 0.6, 0], 'catmullrom'], [12, [0, 0, 0], 'catmullrom']]);
	const img = paint('circle');
	save('circle', [52, 6, 52], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- the skeleton torn out by Bone Storm (SkeletonRipEntity, a ragdoll):
// the bone tree and pivots of blockbench/rip_skeleton.bbmodel stay exactly as they are (client SkeletonRipRenderer drives the
// groups by joint), every cube is repainted in the bone style and the skull gets sockets, spectral eyes, nose and teeth; a seam
// of light runs down spine and sternum and a spectral soul core sits in the ribcage. Written to textures/entity/rip_skeleton.png
// (+ _glow) and geo/rip_skeleton.geo.json.
async function rip() {
	const path = ROOT + 'blockbench\\rip_skeleton.bbmodel';
	const txt = await new Promise(r => Blockbench.read([path], { readtype: 'text' }, f => r(f[0].content)));
	const old = ModelProject.all.find(p => p.name === 'rip_skeleton'); if (old) { old.select(); old.saved = true; await old.close(true); }
	// loaded WITHOUT its path: Blockbench watches an opened file and stops on a "changed on disk" dialog when we write it below
	loadModelFile({ content: txt, path: '' });
	await new Promise(r => setTimeout(r, 800));
	n = 0; seed = 11; ground = 0; joints = true;
	// keep only the original bones (a re-run must not stack the added details)
	Cube.all.filter(c => /^(char|spirit|gold)_/.test(c.name)).forEach(c => c.remove());
	for (const c of Cube.all) {
		const base = c.name.replace(/^bone_(r_)?/, '').replace(/_\d+$/, '');
		c.name = (base === 'spine' || base === 'sternum' ? 'bone_r_' : 'bone_') + base;
	}
	const skull = Group.all.find(g => g.name === 'skull'), torso = Group.all.find(g => g.name === 'torso');
	for (const sd of [1, -1]) {
		box(skull, 'char', [sd * 1.3, 28.9, -3.22], [1.8, 1.6, 0.3]);
		box(skull, 'spirit', [sd * 1.3, 28.8, -3.32], [0.7, 0.7, 0.3]);
	}
	box(skull, 'char', [0, 27.2, -3.86], [0.8, 0.8, 0.2]);
	box(skull, 'char', [0, 25.6, -3.86], [3.6, 0.3, 0.2]);
	box(torso, 'spirit', [0, 18.6, -0.9], [1.4, 1.4, 1.4]);
	const img = paint('rip_skeleton');
	Project.visible_box = [2, 3.1, 1.55];
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\rip_skeleton.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\rip_skeleton.png', { content: img.cv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\rip_skeleton_glow.png', { content: img.gv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.saved = true;
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- a plain skeleton in a Minecraft player's proportions (the bones inside
// a player): same groups and pivots as the rip ragdoll (skull/torso at the neck, arms at the shoulders, legs at the hips), front -Z,
// no glow. Built as a new tab "rip_skeleton_simple", saved only to blockbench/rip_skeleton_simple.bbmodel (no mod files).
async function ripSimple() {
	await project('rip_skeleton_simple');
	joints = true; ground = 0; seed = 21;
	const root = grp('skeleton');
	const skull = grp('skull', root, [0, 24, 0]), torso = grp('torso', root, [0, 24, 0]);
	box(skull, 'bone', [0, 28.8, 0], [6, 5.6, 6]);
	for (const sd of [1, -1]) box(skull, 'char', [sd * 1.4, 28.6, -3.05], [1.6, 1.4, 0.2]);
	box(skull, 'char', [0, 27.3, -3.05], [0.8, 1, 0.2]);
	box(skull, 'bone', [0, 25.5, -1.4], [4.6, 1.2, 3]);
	box(skull, 'char', [0, 25.2, -2.95], [3.8, 0.3, 0.2]);
	box(skull, 'bone', [0, 24.6, -1.2], [4.2, 1, 3.4], [-6, 0, 0]);
	box(skull, 'bone', [0, 24.6, 0.9], [1.4, 1.2, 1.4]);
	for (let y = 23.2; y >= 12.3; y -= 1.6) box(torso, 'bone', [0, y, 1.0], [1.6, 1.1, 1.6]);
	for (const sd of [1, -1]) {
		box(torso, 'bone', [sd * 2.2, 23.2, -0.4], [3.6, 0.8, 0.8], [0, 0, sd * 6]);
		for (const y of [21.6, 20.2, 18.8, 17.4]) {
			box(torso, 'bone', [sd * 3.1, y, -0.4], [0.8, 0.8, 3.6]);
			box(torso, 'bone', [sd * 2.0, y - 0.3, -2.2], [2.0, 0.8, 0.8]);
		}
		box(torso, 'bone', [sd * 2.6, 12.8, 0.5], [1.4, 2.2, 1.8], [0, 0, sd * 15]);
	}
	box(torso, 'bone', [0, 19.6, -2.3], [1.2, 5, 0.8]);
	box(torso, 'bone', [0, 11.8, 0.4], [5.6, 1.6, 2.2]);
	for (const [sd, s] of [[-1, 'r'], [1, 'l']]) {
		const x = sd * 5;
		const ua = grp('upper_arm_' + s, root, [x, 22, 0]), fa = grp('forearm_' + s, root, [x, 16.5, 0]);
		box(ua, 'bone', [x, 21.4, 0], [1.6, 1.4, 1.6]);
		box(ua, 'bone', [x, 19, 0], [1.1, 4.4, 1.1]);
		box(ua, 'bone', [x, 16.9, 0], [1.4, 1, 1.4]);
		box(fa, 'bone', [x - sd * 0.35, 14, 0], [0.7, 4.6, 0.7]);
		box(fa, 'bone', [x + sd * 0.35, 14, 0.2], [0.7, 4.6, 0.7]);
		box(fa, 'bone', [x, 11, 0], [1.4, 1.6, 0.8]);
		box(fa, 'bone', [x, 9.9, -0.1], [1.2, 1, 0.6]);
		const lx = sd * 2;
		const th = grp('thigh_' + s, root, [lx, 11, 0]), sh = grp('shin_' + s, root, [lx, 6, 0]);
		box(th, 'bone', [lx, 10.4, 0.1], [1.4, 1.2, 1.4]);
		box(th, 'bone', [lx, 8.2, 0], [1.2, 3.6, 1.2]);
		box(th, 'bone', [lx, 6.3, -0.1], [1.4, 1, 1.2]);
		box(th, 'bone', [lx, 6.4, -0.8], [0.8, 0.8, 0.4]);
		box(sh, 'bone', [lx, 3.4, 0], [1, 4.6, 1]);
		box(sh, 'bone', [lx + sd * 0.7, 3.4, 0.3], [0.6, 4.2, 0.6]);
		box(sh, 'bone', [lx, 0.45, -0.6], [1.4, 0.9, 3]);
		box(sh, 'bone', [lx, 0.3, -2.4], [1.4, 0.6, 0.8]);
	}
	const img = paint('rip_skeleton_simple');
	Project.visible_box = [2, 3.1, 1.55];
	const path = ROOT + 'blockbench\\rip_skeleton_simple.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.saved = true;
	return img.W + 'x' + img.H;
}

const only = typeof BP_ONLY !== 'undefined' ? BP_ONLY : null;
const all = { pillar, javelin, prison, sentinel, circle, rip, ripSimple };
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) done.push(k + ':' + (await f()) + ':' + Cube.all.length);
return done;
