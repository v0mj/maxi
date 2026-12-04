// Boss rework: the four ritual bosses as painted, UV-mapped GeckoLib models (in the style of gen_life_painted.js / the Bone path).
// Run inside Blockbench through the MCP eval_code (Blockbench.read this file, then run it as an async function with the argument
// list BOSS_ONLY, e.g. ['colossus']). Each boss gets its own tab, is saved to blockbench/boss/boss_<name>.bbmodel and written to
// geo/boss_<name>.geo.json, animations/boss_<name>.animation.json, textures/entity/boss/<name>.png (painted) and <name>_glow.png
// (emissive mask for the Veil shader maxi:bone/spectral: black = nothing, colour = light; the Urgrund's mask is white and the
// renderer tints it with the colour of its phase).
//
// Cubes only (GeckoLib 4.9.5 cannot render Blockbench meshes). Every cube face gets its own UV rect and is painted by the material
// in its name (rock_, tuff_, moss_, magma_, obs_, gown_, trim_, skin_, hair_, wing_, bone_, cloth_, gold_ and the glowing
// eye_, gem_, soul_, core_). Flags in the name: _m_ = glowing cracks run over the rock, _v_ = crimson veins in the gown.
// Units 1/16 block, y up, front = -Z, the right hand on -X. Light from the top left. Smooth gradients, no dither.
// Bones: root > body > chest > head / arm_r > fore_r / arm_l > fore_l, root > leg_r > shin_r / leg_l > shin_l (+ cape, orbit).
// Clips: idle, walk (loops), death (1 s, the entity is removed after 20 ticks) and one per attack id of the boss class:
//   colossus slam/throw/spikes, countess cast/bind/drink/blink, king cast/summon/cage, urgrund cast/slam/summon/shift.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const P = {
	rock: ['#9A9994', '#7E7D79', '#646361', '#4B4A4C', '#35343A', '#232228'],
	tuff: ['#A3A596', '#888B7C', '#6E7164', '#56594D', '#3F4238'],
	moss: ['#86A84C', '#6C9040', '#557634', '#3F5C28', '#2C421D'],
	magma: ['#FFF4C2', '#FFD266', '#F59A2E', '#C8561C', '#7A2A12', '#3A160C'],
	obs: ['#5B4F72', '#41375A', '#2C2440', '#1C162B', '#100C19'],
	gown: ['#8E1A2C', '#6E1222', '#520C19', '#380711', '#22040A'],
	trim: ['#F0ECF4', '#C4BECC', '#948EA0', '#666274', '#423E4C'],
	skin: ['#FAF4F6', '#EADFE5', '#D2C2CC', '#B3A0AD'],
	hair: ['#4A3446', '#342331', '#231721', '#150D14'],
	wing: ['#6A1426', '#4A0C1A', '#320812', '#1E040A'],
	ivory: ['#F1E8D2', '#DACDAB', '#BBAB85', '#938465', '#6C5F48'],
	stain: ['#7A6248', '#5C4734'],
	cloth: ['#4A5654', '#384341', '#283130', '#1A2120', '#0F1413'],
	gold: ['#F6DE8C', '#E0BB5C', '#B88E40', '#7E5E2A'],
};
// what each boss glows with: [bright core, mid, deep] (the Urgrund's is white: tinted in game)
const GLOWS = {
	colossus: ['#FFF0B0', '#FFB84A', '#E07020'],
	countess: ['#FFB0B8', '#FF3348', '#B0101E'],
	king: ['#E8FFF4', '#5CFFB4', '#24A070'],
	urgrund: ['#FFFFFF', '#E8E8F0', '#B8B8C8'],
};
let GL = GLOWS.colossus, HEART = null; // HEART: where the model's light comes from (cracks gather round it)
let TD = 2, n = 0, seed = 1;
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const rad = d => d * Math.PI / 180;
function hash(a, b, c) { let h = Math.imul(a * 374761393 + b * 668265263 + c * 2147483647, 1274126177); h ^= h >>> 13; h = Math.imul(h, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; }

// ---------------------------------------------------------------- building
function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
/** A cube from its centre and size; mat + flags go into the name (see the header). */
function box(g, mat, c, s, rot = [0, 0, 0], flags = '') {
	const cube = new Cube({ name: mat + '_' + (flags ? flags + '_' : '') + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2],
		to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2], origin: [c[0], c[1], c[2]], rotation: rot, box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
/** box() on both sides: c and rot are given for the right side (-X) and mirrored to the left. */
function pair(gR, gL, mat, c, s, rot = [0, 0, 0], flags = '') {
	box(gR, mat, c, s, rot, flags);
	box(gL, mat, [-c[0], c[1], c[2]], s, [rot[0], -rot[1], -rot[2]], flags);
}
/** A limb between two points, w thick. */
function seg(g, mat, p, q, w, flags = '') {
	const v = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...v);
	const pitch = Math.asin(v[1] / L) * 180 / Math.PI, yaw = Math.atan2(v[0], v[2]) * 180 / Math.PI;
	return box(g, mat, [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2], [w, w, L + w * 0.3], [-pitch, yaw, 0], flags);
}
const mirrorX = o => [-o[0], o[1], o[2]];

// ---------------------------------------------------------------- animation
const CR = 'catmullrom';
function keys(anim, g, channel, list, interp) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, i] of list) ba.addKeyframe({ channel, time: t, interpolation: i || interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
const rot = (anim, g, list, i) => keys(anim, g, 'rotation', list, i);
const pos = (anim, g, list, i) => keys(anim, g, 'position', list, i);
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 60 }).add(false);
}
/** The same rotation curve on a left/right pair, the left one mirrored (y and z negated). */
function rotPair(anim, gR, gL, list, i) {
	rot(anim, gR, list, i);
	rot(anim, gL, list.map(([t, v, k]) => [t, [v[0], -v[1], -v[2]], k]), i);
}

async function project(name) {
	for (const p of ModelProject.all.slice()) if (p.name === name || !/^(boss|fx)_/.test(p.name)) { p.select(); p.saved = true; await p.close(true); }
	newProject(Formats.bedrock);
	Project.name = name; Project.model_identifier = name; Project.geometry_name = name;
	Project.box_uv = false;
	n = 0; seed = 7;
}

// ---------------------------------------------------------------- UV layout: every face its own rect, shelf packed
const DIRS = ['north', 'south', 'east', 'west', 'up', 'down'];
const size = c => [c.to[0] - c.from[0], c.to[1] - c.from[1], c.to[2] - c.from[2]];
function faceSize(c, d) {
	const s = size(c).map(v => Math.max(1, Math.round(v * TD)));
	return d === 'north' || d === 'south' ? [s[0], s[1]] : d === 'east' || d === 'west' ? [s[2], s[1]] : [s[0], s[2]];
}
function layout() {
	for (;;) {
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
		if (TD <= 1) throw new Error('model too big for a 1024 texture');
		TD -= 0.5; // too big: a little less detail
	}
}

// ---------------------------------------------------------------- painting helpers
const FACE_AXES = { north: [0, 1], south: [0, 1], east: [2, 1], west: [2, 1], up: [0, 2], down: [0, 2] };
const NORMAL = { north: 2, south: 2, east: 0, west: 0, up: 1, down: 1 };
const DIR = { up: -0.3, west: -0.1, north: -0.05, south: 0.06, east: 0.12, down: 0.42 };
function vhash(x, y, z) { return hash(x | 0, (y | 0) + 7919, (z | 0) + 104729); }
const fade = t => t * t * (3 - 2 * t);
function vnoise(x, y, z) {
	const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z), xf = fade(x - xi), yf = fade(y - yi), zf = fade(z - zi);
	const L = (a, b, t) => a + (b - a) * t;
	const c = (dx, dy, dz) => vhash(xi + dx, yi + dy, zi + dz);
	return L(L(L(c(0, 0, 0), c(1, 0, 0), xf), L(c(0, 1, 0), c(1, 1, 0), xf), yf), L(L(c(0, 0, 1), c(1, 0, 1), xf), L(c(0, 1, 1), c(1, 1, 1), xf), yf), zf);
}
const fbm = (x, y, z, s) => 0.65 * vnoise(x / s, y / s, z / s) + 0.35 * vnoise(x / (s / 2) + 31, y / (s / 2), z / (s / 2));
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
const rgbOf = c => { const v = parseInt(c.slice(1, 7), 16); return [v >> 16, v >> 8 & 255, v & 255]; };
const mix = (x, y, t) => { const a = rgbOf(x), b = rgbOf(y); return '#' + a.map((v, i) => Math.round(v + (b[i] - v) * t).toString(16).padStart(2, '0')).join(''); };
const ramp = (pal, t) => {
	const f = clamp(t, 0, 0.999) * (pal.length - 1), k = Math.floor(f), u = f - k;
	return mix(pal[k], pal[Math.min(pal.length - 1, k + 1)], u);
};
function cells(x, y, S, salt) {
	const gx = Math.floor(x / S), gy = Math.floor(y / S), out = [];
	for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) {
		const cx = gx + a, cy = gy + b, h = [0, 1, 2, 3, 4].map(k => hash((cx & 4095) + k * 4099, (cy & 4095) + salt, k * 131 + 17));
		out.push({ dx: x - (cx + 0.2 + 0.6 * h[0]) * S, dy: y - (cy + 0.2 + 0.6 * h[1]) * S, h });
	}
	return out;
}
/** Distance to the nearest crack of a cell network (0 on the crack), in cell sizes. */
function crack(x, y, S, salt) {
	let d1 = 99, d2 = 99;
	for (const q of cells(x, y, S, salt)) { const r = Math.hypot(q.dx, q.dy); if (r < d1) { d2 = d1; d1 = r; } else if (r < d2) d2 = r; }
	return (d2 - d1) / S;
}
/** Face-plane coordinates of a world point (u across, v down) plus a little of the normal, so faces don't repeat each other. */
function plane(p, d) { const [ua, va] = FACE_AXES[d], nc = p[NORMAL[d]]; return [p[ua] + nc * 0.61, p[va] + nc * 0.37]; }
function mossAt(p, d, dark = 0) {
	const [x, y] = plane(p, d);
	let t = 0.42 + DIR[d] + dark + 0.2 * (fbm(p[0], p[1] + 9, p[2], 4) - 0.5), near = 9, lit = 0;
	for (const q of cells(x, y, 1.3, 77)) { const r = Math.hypot(q.dx, q.dy); if (r < near) { near = r; lit = q.dx + q.dy; } }
	t += near > 0.6 ? 0.18 : lit < 0 ? -0.06 : 0.05;
	return ramp(P.moss, t + 0.08);
}

// ---------------------------------------------------------------- materials
function paintFace(ctx, glow, f) {
	const { c, d, x, y, w, h } = f;
	const mat = c.name.split('_')[0], flags = c.name;
	const px = (i, j, col) => { ctx.fillStyle = col; ctx.fillRect(x + i, y + j, 1, 1); };
	const gp = (i, j, col) => { glow.fillStyle = col; glow.fillRect(x + i, y + j, 1, 1); };
	const side = d !== 'up' && d !== 'down';
	const s3 = size(c), so = [...s3].sort((a, b) => a - b), thin = s3.indexOf(so[0]);
	const card = so[0] <= 0.35 && so[0] * 4 <= so[1];
	const rel = (p, k) => (p[k] - c.from[k]) / Math.max(0.001, s3[k]); // 0..1 across the cube along axis k
	const each = fn => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) fn(i, j, wpos(c, d, i, j)); };

	if (mat === 'rock' || mat === 'tuff' || mat === 'obs') {
		const pal = P[mat], hot = flags.includes('_m_');
		each((i, j, p) => {
			const [u, v] = plane(p, d);
			let t = 0.4 + DIR[d] + 0.22 * (fbm(p[0], p[1], p[2], 6) - 0.5);
			// layered stone: soft strata bands that wander a little (deepslate / tuff); obsidian has a glassy diagonal sheen instead
			if (mat !== 'obs') { const band = p[1] / 3.2 + 0.6 * fbm(p[0] + 40, 0, p[2], 9); if (band - Math.floor(band) < 0.12 && side) t += 0.1; }
			else if (vnoise((u + v) / 3, p[NORMAL[d]] / 4, 5) > 0.72) t -= 0.16;
			// chipped edges: the top rim of every slab catches the light, the bottom rim is in shadow
			if (side) { const top = c.to[1] - p[1], bot = p[1] - c.from[1]; if (top < 0.7) t -= 0.14; else if (bot < 0.7) t += 0.12; }
			if (d === 'up') { const e = Math.min(rel(p, 0), 1 - rel(p, 0), rel(p, 2), 1 - rel(p, 2)) * Math.min(s3[0], s3[2]); if (e < 0.7) t -= 0.08; }
			const k = crack(u, v, mat === 'obs' ? 7 : 10, NORMAL[d] * 31 + 7);
			let col = ramp(pal, t + (k < 0.03 ? 0.34 : k < 0.06 ? 0.1 : 0));
			if (hot || mat === 'obs') { // light runs in the deepest cracks
				const k2 = crack(u, v, mat === 'obs' ? 9 : 8, 991);
				const near = HEART ? clamp(1 - Math.hypot(p[0] - HEART[0], p[1] - HEART[1], p[2] - HEART[2]) / 20, 0, 1) : 0;
				if (k2 < 0.035 + near * 0.02 && fbm(p[0] + 7, p[1], p[2], 8) > (mat === 'obs' ? 0.52 : 0.56) - near * 0.45) {
					col = k2 < 0.016 ? GL[0] : GL[1]; gp(i, j, k2 < 0.016 ? GL[0] : GL[1]);
				}
			}
			// moss on the tops of the colossus's slabs and dripping a little over the upper rims
			if (mat !== 'obs' && (d === 'up' || (side && c.to[1] - p[1] < 1.2)) && fbm(p[0] + 50, p[1] * 0.5, p[2], 5) > (d === 'up' ? 0.5 : 0.62)) col = mossAt(p, d);
			px(i, j, col);
		});
	} else if (mat === 'moss') {
		each((i, j, p) => px(i, j, mossAt(p, d)));
	} else if (mat === 'magma' || mat === 'core') { // the molten heart: a dark crust broken by bright, glowing seams
		each((i, j, p) => {
			const [u, v] = plane(p, d);
			const r = Math.min(1, Math.hypot(rel(p, 0) - 0.5, rel(p, 1) - 0.5) * 2);
			const k = crack(u, v, 1.7, 404);
			const molten = r < 0.38 || k < 0.1 + 0.3 * (1 - r);
			const col = molten ? ramp(mat === 'core' ? [GL[0], GL[1], GL[2]] : P.magma, (k / 0.4) + r * 0.3) : ramp(mat === 'core' ? P.obs : P.magma, (mat === 'core' ? 0.6 : 0.78) + 0.2 * fbm(p[0], p[1], p[2], 2));
			px(i, j, col);
			if (molten) gp(i, j, k < 0.08 ? GL[0] : GL[1]);
		});
	} else if (mat === 'eye' || mat === 'gem' || mat === 'soul') { // pure light: white-hot centre, the boss's colour at the rim
		each((i, j, p) => {
			const r = Math.min(1, Math.hypot(side ? rel(p, NORMAL[d] === 0 ? 2 : 0) - 0.5 : rel(p, 0) - 0.5, rel(p, side ? 1 : 2) - 0.5) * 2);
			const col = r < 0.45 ? GL[0] : r < 0.8 ? GL[1] : GL[2];
			px(i, j, col); gp(i, j, col);
		});
	} else if (mat === 'gown' || mat === 'cloth') { // heavy fabric: soft vertical folds, a hem, crimson veins (gown) or a torn hem (cloth)
		const pal = P[mat];
		each((i, j, p) => {
			let t = 0.4 + DIR[d] + 0.1 * (fbm(p[0], p[1], p[2], 5) - 0.5);
			const fold = Math.sin((p[0] + p[2] * 0.8) * 1.6 + 2 * fbm(p[0], p[1] * 0.2, p[2], 6));
			if (side) t += 0.14 * fold + 0.12 * clamp(1 - rel(p, 1) * 3, 0, 1) * 0; // folds
			if (!side) t += 0.1;
			if (mat === 'cloth' && side) { // tattered: the lower rim is torn into ragged strips
				const tear = rel(p, 1) * s3[1] - (0.8 + 2.4 * vnoise((p[0] + p[2]) * 0.9, 3, 1));
				if (s3[1] > 4 && tear < 0) return;
				if (tear < 0.6) t += 0.12;
			}
			let col = ramp(pal, t);
			if (mat === 'gown' && side && p[1] - c.from[1] < 0.7 && flags.includes('_h_')) col = ramp(P.trim, 0.25 + DIR[d]); // a silver hem
			if (flags.includes('_v_') && side && Math.abs(Math.sin((p[0] + p[2]) * 2.3 + 1.4 * Math.sin(p[1] * 0.9))) > 0.985 && vnoise(p[0] * 0.5, p[1] * 0.2, p[2] * 0.5) > 0.62) { col = GL[2]; gp(i, j, GL[2]); }
			px(i, j, col);
		});
	} else if (mat === 'trim' || mat === 'gold') { // polished metal: a bright band along the top, dark toward the bottom
		const pal = P[mat];
		each((i, j, p) => {
			let t = 0.45 + DIR[d] * 1.2 + (side ? 0.4 * rel(p, 1) * -1 + 0.2 : 0.4);
			if (side && rel(p, 1) > 0.65 && rel(p, 1) < 0.8) t -= 0.3; // the sheen
			px(i, j, ramp(pal, t));
		});
	} else if (mat === 'skin') { // porcelain skin; the front of the head carries the face (brows, lips)
		const isHead = s3[0] >= 4 && s3[1] >= 4;
		each((i, j, p) => {
			let t = 0.25 + DIR[d] * 0.8 + 0.06 * (fbm(p[0], p[1], p[2], 3) - 0.5);
			let col = ramp(P.skin, t);
			if (isHead && d === 'north') {
				const u = rel(p, 0), v = 1 - rel(p, 1);
				if (Math.abs(v - 0.42) < 0.05 && Math.abs(Math.abs(u - 0.5) - 0.22) < 0.12) col = P.hair[1]; // brows
				else if (Math.abs(v - 0.55) < 0.06 && Math.abs(Math.abs(u - 0.5) - 0.22) < 0.1) col = ramp(P.skin, 0.75); // eye shadow
				else if (Math.abs(v - 0.8) < 0.045 && Math.abs(u - 0.5) < 0.12) col = P.gown[1]; // lips
				else if (Math.abs(v - 0.67) < 0.08 && Math.abs(u - 0.5) < 0.04) col = ramp(P.skin, 0.5); // nose shadow
			}
			px(i, j, col);
		});
	} else if (mat === 'hair') {
		each((i, j, p) => {
			const strand = vnoise((p[0] + p[2]) * 1.8, p[1] * 0.15, 3);
			px(i, j, ramp(P.hair, 0.35 + DIR[d] + 0.35 * (strand - 0.5) + (side ? 0.15 * (1 - rel(p, 1)) : 0)));
		});
	} else if (mat === 'wing') { // a bat wing: a membrane cut to a scalloped edge, dark bone ribs fanning from the shoulder
		if (!card || NORMAL[d] !== thin) return;
		const ua = thin === 0 ? 2 : 0;
		each((i, j, p) => {
			const u = rel(p, ua), v = 1 - rel(p, 1); // v: 0 top .. 1 bottom
			const sc = 0.78 + 0.18 * Math.abs(Math.sin(u * Math.PI * 3)); // scalloped lower edge between the fingers
			if (v > sc) return;
			if (v > 0.15 + 0.85 * Math.pow(u, 3) && u > 0.92) return;
			const a = Math.atan2(v, u + 0.05), rib = Math.abs(Math.sin(a * 6));
			let t = 0.35 + 0.35 * v + (d === 'north' || d === 'west' ? 0.1 : 0);
			if (rib < 0.12) t = 0.95; else if (rib < 0.22) t += 0.15;
			const col = ramp(P.wing, t);
			px(i, j, col);
			if (rib > 0.5 && v > 0.3 && vnoise(u * 9, v * 9, 3) > 0.78) gp(i, j, GL[2]);
		});
	} else if (mat === 'bone') { // ivory: pale shafts, stained ends, hairline cracks
		const ax = s3.indexOf(Math.max(...s3));
		each((i, j, p) => {
			const [u, v] = plane(p, d);
			const end = Math.min(rel(p, ax), 1 - rel(p, ax)) * s3[ax];
			let t = 0.26 + DIR[d] + 0.12 * (fbm(p[0], p[1], p[2], 3) - 0.5) + (end < 0.6 ? 0.12 : 0);
			if (crack(u, v, 4, 55) < 0.022) t += 0.3;
			let col = end < 0.35 && fbm(p[0] + 9, p[1], p[2], 2) > 0.6 ? ramp(P.stain, 0.5 + DIR[d]) : ramp(P.ivory, t);
			if (d === 'north' && flags.includes('_skull_')) { // the face: a nose cavity and the upper teeth
				const fu = rel(p, 0) - 0.5, fv = 1 - rel(p, 1);
				if (fv > 0.6 && fv < 0.78 && Math.abs(fu) < 0.1 * (fv - 0.55) / 0.23 + 0.02) col = P.stain[1];
				if (fv > 0.86 && Math.abs(fu) < 0.36) col = (Math.floor((fu + 0.5) * s3[0] * TD / 2) % 2) ? ramp(P.ivory, 0.15) : ramp(P.stain, 0.8);
			}
			if (d === 'north' && flags.includes('_jaw_')) { const fv = 1 - rel(p, 1), fu = rel(p, 0) - 0.5; if (fv < 0.35 && Math.abs(fu) < 0.4) col = (Math.floor((fu + 0.5) * s3[0] * TD / 2) % 2) ? ramp(P.ivory, 0.15) : ramp(P.stain, 0.8); }
			px(i, j, col);
		});
	}
}

function paint(name) {
	const { W, H, faces } = layout();
	const mk = () => { const cv = document.createElement('canvas'); cv.width = W; cv.height = H; return cv; };
	const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), glow = gv.getContext('2d');
	glow.fillStyle = '#000000'; glow.fillRect(0, 0, W, H);
	for (const f of faces) paintFace(ctx, glow, f);
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	new Texture({ name: name + '_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
	for (const c of Cube.all) for (const d of DIRS) c.faces[d].texture = tex.uuid;
	Canvas.updateAll();
	return { cv, gv, W, H };
}

function save(name, bounds, img) {
	const file = 'boss_' + name;
	Project.visible_box = bounds.map(v => Math.ceil(v / 16 * 10) / 10);
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + file + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\' + file + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\boss\\' + name + '.png', { content: img.cv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\boss\\' + name + '_glow.png', { content: img.gv.toDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\boss\\' + file + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
}

/** The skeleton every boss shares. hip/shoulder/neck heights, shoulder and hip offsets. */
function rig(o) {
	const root = grp('root', null);
	const body = grp('body', root, [0, o.hip, 0]);
	const chest = grp('chest', body, [0, o.waist, 0]);
	const head = grp('head', chest, [0, o.neck, o.neckZ || 0]);
	const armR = grp('arm_r', chest, [-o.sx, o.sy, 0]), armL = grp('arm_l', chest, [o.sx, o.sy, 0]);
	const foreR = grp('fore_r', armR, [-o.ex, o.ey, 0]), foreL = grp('fore_l', armL, [o.ex, o.ey, 0]);
	const legR = grp('leg_r', root, [-o.lx, o.hip, 0]), legL = grp('leg_l', root, [o.lx, o.hip, 0]);
	const shinR = grp('shin_r', legR, [-o.lx, o.knee, 0]), shinL = grp('shin_l', legL, [o.lx, o.knee, 0]);
	return { root, body, chest, head, armR, armL, foreR, foreL, legR, legL, shinR, shinL };
}

/** idle + walk + death, shared shape: s scales the swing, heavy slows it. */
function baseClips(r, o = {}) {
	const sw = o.swing || 22, len = o.walk || 1.2, extra = o.extra || (() => {});
	let a = clip('idle', 3, true);
	rot(a, r.chest, [[0, [0, 0, 0]], [1.5, [-2.5, 0, 0]], [3, [0, 0, 0]]], CR);
	rot(a, r.head, [[0, [0, 0, 0]], [1.5, [2, 0, 0]], [3, [0, 0, 0]]], CR);
	rotPair(a, r.armR, r.armL, [[0, [0, 0, 4]], [1.5, [-3, 0, 7]], [3, [0, 0, 4]]], CR);
	extra(a, 'idle');
	a = clip('walk', len, true);
	rot(a, r.legR, [[0, [sw, 0, 0]], [len / 2, [-sw, 0, 0]], [len, [sw, 0, 0]]], CR);
	rot(a, r.legL, [[0, [-sw, 0, 0]], [len / 2, [sw, 0, 0]], [len, [-sw, 0, 0]]], CR);
	rot(a, r.shinR, [[0, [0, 0, 0]], [len / 4, [-sw * 1.2, 0, 0]], [len / 2, [0, 0, 0]], [len, [0, 0, 0]]], CR);
	rot(a, r.shinL, [[0, [0, 0, 0]], [len / 2, [0, 0, 0]], [len * 3 / 4, [-sw * 1.2, 0, 0]], [len, [0, 0, 0]]], CR);
	rot(a, r.armR, [[0, [-sw * 0.6, 0, 4]], [len / 2, [sw * 0.6, 0, 4]], [len, [-sw * 0.6, 0, 4]]], CR);
	rot(a, r.armL, [[0, [sw * 0.6, 0, -4]], [len / 2, [-sw * 0.6, 0, -4]], [len, [sw * 0.6, 0, -4]]], CR);
	rot(a, r.chest, [[0, [-3, 4, 0]], [len / 2, [-3, -4, 0]], [len, [-3, 4, 0]]], CR);
	pos(a, r.body, [[0, [0, 0, 0]], [len / 4, [0, o.bob || 1, 0]], [len / 2, [0, 0, 0]], [len * 3 / 4, [0, o.bob || 1, 0]], [len, [0, 0, 0]]], CR);
	extra(a, 'walk');
	// death: the knees give, the body pitches forward and sinks (the glow dissolves with it in game)
	a = clip('death', 1, false);
	rot(a, r.legR, [[0, [0, 0, 0]], [0.5, [-50, 0, 6]], [1, [-70, 0, 8]]]);
	rot(a, r.legL, [[0, [0, 0, 0]], [0.5, [-50, 0, -6]], [1, [-70, 0, -8]]]);
	rot(a, r.shinR, [[0, [0, 0, 0]], [0.5, [90, 0, 0]], [1, [110, 0, 0]]]);
	rot(a, r.shinL, [[0, [0, 0, 0]], [0.5, [90, 0, 0]], [1, [110, 0, 0]]]);
	rot(a, r.chest, [[0, [0, 0, 0]], [0.4, [8, 0, 0]], [1, [-35, 0, 0]]]);
	rot(a, r.head, [[0, [0, 0, 0]], [0.4, [16, 0, 0]], [1, [-20, 8, 0]]]);
	rotPair(a, r.armR, r.armL, [[0, [0, 0, 0]], [0.4, [-15, 0, 25]], [1, [30, 0, 8]]]);
	pos(a, r.root, [[0, [0, 0, 0]], [0.5, [0, -o.sink * 0.5, 0]], [1, [0, -o.sink, -o.sink * 0.3]]]);
	extra(a, 'death');
}

// ---------------------------------------------------------------- Steinkoloss: a hunched giant of layered deepslate and tuff, moss on its
// shoulders, a molten amber heart behind cracked chest slabs, rubble circling it. 4.4 blocks high.
async function colossus() {
	await project('boss_colossus'); GL = GLOWS.colossus; TD = 2; HEART = [0, 47, -8];
	const r = rig({ hip: 30, waist: 6, neck: 30, neckZ: -6, sx: 24, sy: 28, ex: 4, ey: -18, lx: 9, knee: -13 });
	const { body, chest, head, armR, armL, foreR, foreL, legR, legL, shinR, shinL } = r;
	box(body, 'tuff', [0, 31, 1], [26, 8, 16]);
	box(chest, 'rock', [0, 42, 2], [28, 14, 18], [0, 0, 0], 'm');
	box(chest, 'rock', [0, 54, 0], [40, 16, 24], [0, 0, 0], 'm');
	box(chest, 'magma', [0, 47, -7.6], [12, 11, 4]);
	box(chest, 'rock', [-9, 51, -10.8], [10, 6, 3], [0, 0, -8]); box(chest, 'rock', [9, 51, -10.8], [10, 6, 3], [0, 0, 8]); // slabs framing the heart
	box(chest, 'moss', [-7, 62.4, 2], [16, 2.2, 14], [0, 8, 0]); box(chest, 'moss', [8, 62.4, 4], [12, 2, 12], [0, -14, 0]);
	for (const [x, z, h, rx, rz] of [[-8, 6, 10, -20, -12], [8, 6, 10, -20, 12], [0, 9, 8, -30, 0], [-14, 3, 7, -10, -25], [14, 3, 7, -10, 25]])
		box(chest, 'tuff', [x, 63 + h / 2 - 2, z], [6, h, 6], [rx, 0, rz]);
	box(head, 'rock', [0, 67, -10], [12, 11, 12]);
	box(head, 'rock', [0, 70.5, -16.6], [14, 3, 3]);
	box(head, 'tuff', [0, 62.4, -11.5], [10, 4, 10]);
	box(head, 'eye', [-3, 68, -16.25], [2.6, 1.4, 0.5]); box(head, 'eye', [3, 68, -16.25], [2.6, 1.4, 0.5]);
	box(head, 'moss', [-1, 72.9, -9], [8, 1.6, 7], [0, 12, 0]);
	pair(armR, armL, 'rock', [-27, 59, 0], [18, 16, 18], [0, 0, -6], 'm');
	pair(armR, armL, 'moss', [-28, 67.2, 1], [12, 2.2, 11], [0, 10, -6]);
	pair(armR, armL, 'tuff', [-28, 47, 0], [11, 16, 11]);
	pair(foreR, foreL, 'rock', [-28, 31, 0], [14, 18, 14]);
	pair(foreR, foreL, 'rock', [-28, 18, -1], [18, 12, 18], [0, 0, 0], 'm');
	for (const x of [-34, -28, -22]) pair(foreR, foreL, 'tuff', [x, 15, -10], [5, 6, 4]); // knuckles
	pair(legR, legL, 'tuff', [-10, 24, 1], [13, 14, 13]);
	pair(shinR, shinL, 'rock', [-10, 10.5, 1], [14, 13, 14]);
	pair(shinR, shinL, 'rock', [-10, 2.5, -1], [16, 5, 18]);
	const orbit = grp('orbit', r.root, [0, 40, 0]);
	for (let k = 0; k < 5; k++) {
		const a = k * 72 + 20, rr = 33 + (k % 2) * 3, y = 34 + (k % 3) * 6;
		box(orbit, k % 2 ? 'tuff' : 'rock', [rr * Math.sin(rad(a)), y, -rr * Math.cos(rad(a))], [5 + (k % 3), 4 + (k % 2) * 2, 5], [k * 23, k * 41, k * 17], k === 2 ? 'm' : '');
	}
	baseClips(r, { swing: 18, walk: 1.8, bob: 1.5, sink: 14, extra: (a, name) => {
		if (name !== 'death') rot(a, orbit, [[0, [0, 0, 0]], [a.length, [0, name === 'walk' ? -150 : -120, 0]]]);
	} });
	// SLAM: both fists overhead, then down on the ground in front
	let a = clip('slam', 1.1);
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.5, [165, 0, 10]], [0.62, [40, 0, 4]], [0.85, [35, 0, 4]], [1.1, [0, 0, 0]]]);
	rotPair(a, foreR, foreL, [[0, [0, 0, 0]], [0.5, [20, 0, 0]], [0.62, [0, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.5, [10, 0, 0]], [0.62, [-24, 0, 0]], [0.85, [-20, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, head, [[0, [0, 0, 0]], [0.5, [-12, 0, 0]], [0.62, [14, 0, 0]], [1.1, [0, 0, 0]]]);
	pos(a, r.body, [[0, [0, 0, 0]], [0.5, [0, 2, 0]], [0.62, [0, -4, 0]], [1.1, [0, 0, 0]]]);
	// THROW: the right arm winds back, swings over and hurls
	a = clip('throw', 1.1);
	rot(a, armR, [[0, [0, 0, 0]], [0.3, [-40, 0, 20]], [0.48, [175, 0, 10]], [0.6, [70, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, foreR, [[0, [0, 0, 0]], [0.3, [30, 0, 0]], [0.6, [0, 0, 0]]]);
	rot(a, armL, [[0, [0, 0, 0]], [0.4, [40, 0, -10]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.3, [8, 25, 0]], [0.6, [-14, -20, 0]], [1.1, [0, 0, 0]]]);
	// SPIKES: both fists punch into the ground, the stone answers
	a = clip('spikes', 1.1);
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.35, [130, 0, 12]], [0.5, [30, 0, 6]], [0.85, [30, 0, 6]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.35, [6, 0, 0]], [0.5, [-28, 0, 0]], [0.85, [-26, 0, 0]], [1.1, [0, 0, 0]]]);
	pos(a, r.body, [[0, [0, 0, 0]], [0.5, [0, -5, 0]], [0.85, [0, -5, 0]], [1.1, [0, 0, 0]]]);
	rotPair(a, legR, legL, [[0, [0, 0, 0]], [0.5, [-22, 0, 0]], [0.85, [-22, 0, 0]], [1.1, [0, 0, 0]]]);
	rotPair(a, shinR, shinL, [[0, [0, 0, 0]], [0.5, [30, 0, 0]], [0.85, [30, 0, 0]], [1.1, [0, 0, 0]]]);
	save('colossus', [64, 72], paint('colossus'));
	return 'colossus ' + Project.texture_width + 'x' + Project.texture_height;
}

// ---------------------------------------------------------------- Blutfürstin: a tall, pale vampire countess in a layered crimson gown with
// silver hems, a high collar, bat-wing cape, glowing eyes, a blood gem and crimson veins in the silk. She floats.
async function countess() {
	await project('boss_countess'); GL = GLOWS.countess; TD = 4; HEART = null;
	const r = rig({ hip: 17, waist: 0, neck: 9, sx: 4.5, sy: 8, ex: 0.5, ey: -3, lx: 1.5, knee: -8 });
	const { body, chest, head, armR, armL, foreR, foreL } = r;
	// the gown: four widening tiers and a train behind (legs never show)
	for (let k = 0; k < 6; k++) { // six soft tiers, each a little wider, so the skirt flares instead of stepping
		const w = 7.4 + k * 1.3, dz = 5.6 + k * 1.25, yy = 15.2 - k * 2.75;
		box(body, 'gown', [0, yy, 0.3 + k * 0.3], [w, 2.9, dz], [0, 0, 0], k < 5 ? 'v' : 'h');
	}
	box(body, 'gown', [0, 0.8, 9.5], [10, 1.6, 5], [0, 0, 0], 'h');
	box(body, 'gown', [-4.6, 7.5, -3.2], [0.4, 14, 5], [-6, -28, 4]); box(body, 'gown', [4.6, 7.5, -3.2], [0.4, 14, 5], [-6, 28, -4]); // the open overskirt
	box(body, 'trim', [0, 9.5, -3.55], [1.2, 12, 0.3], [-8, 0, 0]); // the silver seam down the front of the skirt
	box(chest, 'gown', [0, 18.5, 0], [6, 3, 4]);
	box(chest, 'gown', [0, 22.5, 0], [7, 5, 4.2], [0, 0, 0], 'v');
	box(chest, 'trim', [0, 20.2, 0], [6.4, 0.6, 4.4]); // belt
	box(chest, 'gem', [0, 22.3, -2.25], [1.6, 2, 0.5]);
	box(chest, 'gown', [0, 25.4, 0], [9, 1.4, 4.6]);
	box(chest, 'trim', [0, 26.2, 0], [9.2, 0.3, 4.8]);
	box(chest, 'wing', [-2.6, 29, 2.3], [4.2, 6, 0.2], [-10, 0, -22]); box(chest, 'wing', [2.6, 29, 2.3], [4.2, 6, 0.2], [-10, 0, 22]); // the high collar
	box(head, 'skin', [0, 26.6, 0], [2, 1.6, 2]);
	box(head, 'skin', [0, 30, 0], [5, 6, 5]);
	box(head, 'hair', [0, 30.6, 2.05], [5.6, 6.6, 1.2]);
	box(head, 'hair', [0, 33.25, 0.3], [5.6, 1.1, 5.6]);
	box(head, 'hair', [-2.75, 30.8, 0.6], [0.6, 5, 4.4]); box(head, 'hair', [2.75, 30.8, 0.6], [0.6, 5, 4.4]);
	box(head, 'hair', [0, 25.5, 2.75], [4.6, 6.5, 0.7]);
	box(head, 'trim', [0, 33.5, -2.45], [3.6, 0.8, 0.4]);
	box(head, 'gem', [0, 33.6, -2.7], [0.8, 0.8, 0.2]);
	box(head, 'eye', [-1.1, 30.4, -2.55], [1.1, 0.55, 0.15]); box(head, 'eye', [1.1, 30.4, -2.55], [1.1, 0.55, 0.15]);
	pair(armR, armL, 'gown', [-5, 22.2, 0], [2, 5.6, 2]);
	pair(foreR, foreL, 'gown', [-5, 16.8, 0], [2.6, 5, 2.6]);
	pair(foreR, foreL, 'trim', [-5, 14.5, 0], [2.8, 0.5, 2.8]);
	pair(foreR, foreL, 'skin', [-5, 13.2, -0.2], [1.5, 2, 1.5]);
	const cape = grp('cape', chest, [0, 25, 2.4]);
	box(cape, 'wing', [-5.2, 18.5, 3.4], [9, 14, 0.2], [0, 22, -8]); box(cape, 'wing', [5.2, 18.5, 3.4], [9, 14, 0.2], [0, -22, 8]);
	baseClips(r, { swing: 8, walk: 2, bob: 0.4, sink: 6, extra: (a, name) => {
		if (name === 'death') return;
		pos(a, r.root, [[0, [0, 0, 0]], [a.length / 2, [0, 1.4, 0]], [a.length, [0, 0, 0]]], CR); // she floats
		rot(a, cape, [[0, [0, 0, 0]], [a.length / 2, [6, 0, 0]], [a.length, [0, 0, 0]]], CR);
		if (name === 'walk') rot(a, body, [[0, [-8, 0, 0]], [a.length, [-8, 0, 0]]]); // a glide, not a stride
	} });
	// her skirt hides the legs: no stride in the walk
	for (const g of [r.legR, r.legL, r.shinR, r.shinL]) { const an = Animation.all.find(x => x.name === 'walk'); an.getBoneAnimator(g).keyframes.slice().forEach(k => k.remove()); }
	let a = clip('cast', 1.1); // a flick of the hand: blood bolts
	rot(a, armR, [[0, [0, 0, 0]], [0.25, [95, 0, 18]], [0.42, [80, 0, 8]], [1.1, [0, 0, 0]]]);
	rot(a, foreR, [[0, [0, 0, 0]], [0.25, [25, 0, 0]], [0.42, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.25, [0, 18, 0]], [0.42, [-6, -10, 0]], [1.1, [0, 0, 0]]]);
	rot(a, cape, [[0, [0, 0, 0]], [0.42, [20, 0, 0]], [1.1, [0, 0, 0]]]);
	a = clip('bind', 1.1); // both hands thrust out: the chains rise
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.25, [40, 0, 30]], [0.42, [85, 0, 10]], [0.9, [80, 0, 10]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.25, [8, 0, 0]], [0.42, [-10, 0, 0]], [1.1, [0, 0, 0]]]);
	a = clip('drink', 1.1); // she draws the blood in: hands pull to the chest, head thrown back
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.3, [85, 0, 12]], [0.7, [40, 0, 30]], [1.1, [0, 0, 0]]]);
	rotPair(a, foreR, foreL, [[0, [0, 0, 0]], [0.3, [0, 0, 0]], [0.7, [60, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, head, [[0, [0, 0, 0]], [0.5, [0, 0, 0]], [0.75, [-25, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.75, [12, 0, 0]], [1.1, [0, 0, 0]]]);
	a = clip('blink', 2); // the cape wraps round her, then bursts open where she reappears
	rot(a, cape, [[0, [0, 0, 0]], [0.5, [10, 0, 0]], [1.2, [10, 0, 0]], [1.4, [-30, 0, 0]], [2, [0, 0, 0]]]);
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.5, [60, -40, -20]], [1.2, [60, -40, -20]], [1.4, [20, 0, 70]], [2, [0, 0, 0]]]);
	pos(a, r.root, [[0, [0, 0, 0]], [0.5, [0, -2, 0]], [1.2, [0, -2, 0]], [1.4, [0, 3, 0]], [2, [0, 0, 0]]]);
	save('countess', [24, 36], paint('countess'));
	return 'countess ' + Project.texture_width + 'x' + Project.texture_height;
}

// ---------------------------------------------------------------- Knochenkönig: a skeleton king in a torn, dark mantle with bone pauldrons,
// a gold crown, a soul burning in his ribcage and eye sockets, a bone sceptre in his right hand.
async function king() {
	await project('boss_king'); GL = GLOWS.king; TD = 4; HEART = null;
	const r = rig({ hip: 12, waist: 2, neck: 11.5, sx: 4.5, sy: 10.5, ex: 0.3, ey: -6, lx: 1.8, knee: -6 });
	const { body, chest, head, armR, armL, foreR, foreL, legR, legL, shinR, shinL } = r;
	box(body, 'bone', [0, 12.6, 0], [6, 2.2, 3]);
	box(body, 'cloth', [0, 8.5, -1.9], [5, 8, 0.3]); // the torn loincloth
	box(chest, 'bone', [0, 18.5, 1.2], [1.6, 9, 1.6]);
	for (const y of [17.5, 19.5, 21.5, 23.3]) {
		const w = y > 22 ? 6.4 : 5.8;
		pair(chest, chest, 'bone', [-w / 2, y, 0.2], [0.8, 0.8, 3.6]);
		pair(chest, chest, 'bone', [-1.6, y, -1.6], [1.8, 0.8, 0.8]);
	}
	box(chest, 'bone', [0, 20.5, -1.7], [0.9, 6.5, 0.8]);
	box(chest, 'soul', [0, 20.4, 0.1], [2.4, 2.6, 2.2]);
	box(chest, 'bone', [0, 24.8, 0.4], [8, 1.4, 2.4]);
	box(chest, 'cloth', [0, 16.5, 2.4], [10, 17, 0.6]);
	pair(chest, chest, 'cloth', [-3.8, 25.4, 0.6], [3.4, 1.4, 4.6]);
	pair(chest, chest, 'bone', [-5, 26, 0.4], [3, 2.4, 3.8], [0, 0, -12]);
	pair(chest, chest, 'bone', [-6, 27.2, 0.4], [0.8, 2.4, 0.8], [0, 0, -30]); // spurs on the pauldrons
	box(head, 'bone', [0, 25.9, 0], [1.4, 1.4, 1.4]);
	box(head, 'bone', [0, 29.2, -0.2], [5, 5, 5], [0, 0, 0], 'skull');
	box(head, 'bone', [0, 26.5, -0.9], [3.8, 1.4, 3.6], [0, 0, 0], 'jaw');
	box(head, 'soul', [-1.15, 29.3, -2.72], [1.3, 1.3, 0.2]); box(head, 'soul', [1.15, 29.3, -2.72], [1.3, 1.3, 0.2]);
	box(head, 'gold', [0, 32.1, -0.2], [5.4, 1, 5.4]);
	for (const [x, z, hh] of [[-2.3, -2.5, 2], [2.3, -2.5, 2], [0, -2.5, 3], [-2.3, 2.1, 1.6], [2.3, 2.1, 1.6], [-2.5, -0.2, 1.4], [2.5, -0.2, 1.4]])
		box(head, 'gold', [x, 32.6 + hh / 2, z], [0.8, hh, 0.8]);
	box(head, 'soul', [0, 32.3, -2.95], [1, 1, 0.3]);
	pair(armR, armL, 'bone', [-4.8, 21.5, 0.5], [1.4, 6, 1.4]);
	pair(foreR, foreL, 'bone', [-4.8, 15.8, 0.5], [1.2, 5.5, 1.2]);
	pair(foreR, foreL, 'bone', [-4.8, 12.6, 0], [1.6, 1.8, 1.4]);
	box(foreR, 'bone', [-4.8, 12, -1.5], [0.8, 15, 0.8]); // the sceptre: a long bone, a small skull, a soul gem
	box(foreR, 'gold', [-4.8, 18.8, -1.5], [1.4, 0.6, 1.4]);
	box(foreR, 'bone', [-4.8, 20.3, -1.5], [2, 2, 2]);
	box(foreR, 'soul', [-4.8, 21.9, -1.5], [1, 1.1, 1]);
	pair(legR, legL, 'bone', [-1.8, 9, 0], [1.4, 6, 1.4]);
	pair(shinR, shinL, 'bone', [-1.8, 3.3, 0], [1.2, 5.4, 1.2]);
	pair(shinR, shinL, 'bone', [-1.8, 0.5, -0.6], [1.6, 1, 3]);
	baseClips(r, { swing: 20, walk: 1.4, bob: 0.5, sink: 9 });
	let a = clip('cast', 1.1); // the sceptre points: a bolt of souls
	rot(a, armR, [[0, [0, 0, 0]], [0.25, [100, 0, 10]], [0.42, [85, 0, 4]], [1.1, [0, 0, 0]]]);
	rot(a, foreR, [[0, [0, 0, 0]], [0.25, [-20, 0, 0]], [0.42, [-10, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.25, [0, 15, 0]], [0.42, [-6, -8, 0]], [1.1, [0, 0, 0]]]);
	a = clip('summon', 1.1); // both arms to the sky: the dead rise
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.4, [160, 0, 25]], [0.9, [165, 0, 20]], [1.1, [0, 0, 0]]]);
	rot(a, head, [[0, [0, 0, 0]], [0.4, [-25, 0, 0]], [0.9, [-25, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.4, [10, 0, 0]], [1.1, [0, 0, 0]]]);
	a = clip('cage', 1.1); // the sceptre is raised and driven into the ground: bones break out round the foe
	rot(a, armR, [[0, [0, 0, 0]], [0.35, [170, 0, 10]], [0.5, [45, 0, 4]], [0.9, [40, 0, 4]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.35, [10, 0, 0]], [0.5, [-25, 0, 0]], [0.9, [-22, 0, 0]], [1.1, [0, 0, 0]]]);
	rot(a, armL, [[0, [0, 0, 0]], [0.5, [20, 0, -30]], [1.1, [0, 0, 0]]]);
	save('king', [20, 36], paint('king'));
	return 'king ' + Project.texture_width + 'x' + Project.texture_height;
}

// ---------------------------------------------------------------- Der Urgrund: a primordial titan of cracked obsidian, light running in its
// cracks (white here, the colour of its phase in game), a burning core, a crown of shards, seven shards circling it. 5.3 blocks.
async function urgrund() {
	await project('boss_urgrund'); GL = GLOWS.urgrund; TD = 2; HEART = [0, 58, -7];
	const r = rig({ hip: 40, waist: 4, neck: 23, neckZ: -1, sx: 18, sy: 18, ex: 2, ey: -19, lx: 5, knee: -16 });
	const { body, chest, head, armR, armL, foreR, foreL, legR, legL, shinR, shinL } = r;
	box(body, 'obs', [0, 40, 0], [16, 7, 10]);
	box(chest, 'obs', [0, 48.5, 0], [12, 10, 9]);
	box(chest, 'obs', [0, 60, 0], [26, 14, 14]);
	box(chest, 'core', [0, 58, -7.4], [6, 6, 1.2]);
	pair(chest, chest, 'obs', [-16, 65, 0], [12, 8, 14], [0, 0, 12]);
	pair(chest, chest, 'obs', [-12, 72, 4], [3, 10, 3], [-15, 0, 20]);
	box(chest, 'obs', [0, 70, 6], [4, 12, 4], [-25, 0, 0]);
	box(head, 'obs', [0, 72, -2], [9, 10, 9]);
	box(head, 'eye', [-2, 72.5, -6.65], [2.2, 1, 0.4]); box(head, 'eye', [2, 72.5, -6.65], [2.2, 1, 0.4]);
	pair(head, head, 'obs', [-3.5, 79.5, -1], [2, 7, 2], [0, 0, 15]);
	box(head, 'obs', [0, 80.5, 0], [2.4, 9, 2.4]);
	pair(armR, armL, 'obs', [-20, 52, 0], [7, 18, 7]);
	pair(foreR, foreL, 'obs', [-20, 34, 0], [8, 18, 8]);
	pair(foreR, foreL, 'obs', [-20, 22, 0], [10, 8, 9]);
	for (const dx of [-3, 0, 3]) pair(foreR, foreL, 'obs', [-20 + dx, 16.5, -2.5], [2, 5, 2], [-15, 0, 0]); // claws
	pair(legR, legL, 'obs', [-6, 30, 0], [8, 16, 8]);
	pair(shinR, shinL, 'obs', [-6, 12, 0], [7, 20, 7]);
	pair(shinR, shinL, 'obs', [-6, 1.5, -2], [9, 3, 12]);
	const orbit = grp('orbit', r.root, [0, 48, 0]);
	for (let k = 0; k < 7; k++) {
		const a = k * 360 / 7, y = 40 + 7 * Math.sin(k * 1.7);
		box(orbit, k % 2 ? 'obs' : 'eye', [34 * Math.sin(rad(a)), y, -34 * Math.cos(rad(a))], k % 2 ? [4, 9, 4] : [3, 3, 3], [k * 31, k * 47, k * 13]);
	}
	baseClips(r, { swing: 16, walk: 2, bob: 1.2, sink: 16, extra: (a, name) => {
		if (name !== 'death') rot(a, orbit, [[0, [0, 0, 0]], [a.length, [0, name === 'walk' ? -120 : -90, 0]]]);
	} });
	let a = clip('cast', 1.1); // a thrust of both claws
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.25, [35, 0, 25]], [0.42, [90, 0, 8]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.25, [8, 0, 0]], [0.42, [-12, 0, 0]], [1.1, [0, 0, 0]]]);
	a = clip('slam', 1.1);
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.5, [170, 0, 15]], [0.62, [40, 0, 5]], [0.9, [35, 0, 5]], [1.1, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.5, [12, 0, 0]], [0.62, [-25, 0, 0]], [0.9, [-22, 0, 0]], [1.1, [0, 0, 0]]]);
	pos(a, r.body, [[0, [0, 0, 0]], [0.62, [0, -4, 0]], [1.1, [0, 0, 0]]]);
	a = clip('summon', 1.1);
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.4, [150, 0, 40]], [0.9, [155, 0, 35]], [1.1, [0, 0, 0]]]);
	rot(a, head, [[0, [0, 0, 0]], [0.4, [-28, 0, 0]], [0.9, [-28, 0, 0]], [1.1, [0, 0, 0]]]);
	a = clip('shift', 2); // it changes its nature: arms spread, head thrown back, the shards race round it
	rotPair(a, armR, armL, [[0, [0, 0, 0]], [0.5, [10, 0, 80]], [1.5, [15, 0, 85]], [2, [0, 0, 0]]]);
	rot(a, head, [[0, [0, 0, 0]], [0.5, [-35, 0, 0]], [1.5, [-35, 0, 0]], [2, [0, 0, 0]]]);
	rot(a, chest, [[0, [0, 0, 0]], [0.5, [14, 0, 0]], [1.5, [14, 0, 0]], [2, [0, 0, 0]]]);
	rot(a, orbit, [[0, [0, 0, 0]], [2, [0, -720, 0]]]);
	pos(a, r.root, [[0, [0, 0, 0]], [0.5, [0, 3, 0]], [1.5, [0, 3, 0]], [2, [0, 0, 0]]]);
	save('urgrund', [80, 90], paint('urgrund'));
	return 'urgrund ' + Project.texture_width + 'x' + Project.texture_height;
}

// ================================================================ the spell models of Earth and Necromancy (FxModels kinds), painted in the
// same materials: geo/fx_<id>.geo.json, animations/fx_<id>.animation.json (empty), textures/entity/fx/<id>.png + _glow.png.
// Each stands on y = 0 (the meteor too: its body is centred 16 px up), front -Z.
function saveFx(id, bounds, img) {
	Project.visible_box = bounds.map(v => Math.ceil(v / 16 * 10) / 10);
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\fx_' + id + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\fx_' + id + '.animation.json', { content: JSON.stringify({ format_version: '1.8.0', animations: {} }, null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\fx\\' + id + '.png', { content: img.cv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\fx\\' + id + '_glow.png', { content: img.gv.toDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\boss\\fx_' + id + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
	return id + ' ' + Project.texture_width + 'x' + Project.texture_height;
}
/** A column of tapering, twisting segments from the ground up (a stone spike or a bone): [width, height] per segment. */
function column(g, mat, segs, lean, flags = '') {
	let y = 0, x = 0;
	segs.forEach(([w, h], k) => {
		box(g, mat, [x, y + h / 2, 0], [w, h, w], [(k % 2 ? 5 : -6), k * 23, lean * (k + 1) * 0.5], typeof flags === 'function' ? flags(k) : flags);
		y += h * 0.92; x += lean * h / 30;
	});
	return y;
}
// Erdstachel / Steinwall's spike: a jagged spike of layered stone, amber light in the cracks near the foot, rubble round it
async function earthSpike() {
	await project('fx_earth_spike'); GL = GLOWS.colossus; TD = 4; HEART = [0, 2, 0];
	const g = grp('root', null);
	column(g, 'rock', [[10, 6], [8, 6], [6.4, 6], [4.6, 6], [3.2, 5], [2, 4], [1.1, 3]], 1.2, k => k < 3 ? 'm' : '');
	box(g, 'tuff', [-6.5, 4, 3.5], [3, 10, 3], [0, -20, 22]); box(g, 'tuff', [5.5, 3.5, -0.5], [3, 8, 3], [-10, 10, -25]); box(g, 'rock', [-2, 3, -5.5], [2, 7, 3], [24, -30, 5]);
	for (const [x, z, s] of [[-7, -4, 2], [4.5, 6, 2.4], [-4, 8, 1.8], [8, -3, 1.6]]) box(g, 'rock', [x, s / 2, z], [s, s, s], [0, x * 7, 0]);
	return saveFx('earth_spike', [24, 34], paint('earth_spike'));
}
// the low slab Steinwall and the tremor push out of the ground: a tilted plate with broken edges and moss
async function earthSlab() {
	await project('fx_earth_slab'); GL = GLOWS.colossus; TD = 4; HEART = null;
	const g = grp('root', null);
	box(g, 'rock', [0, 4, 0], [14, 5, 12], [-6, -12, 24], 'm');
	box(g, 'tuff', [0, 1.5, 0], [8, 3, 6], [0, 20, 0]);
	box(g, 'rock', [3.5, 6, -3], [5, 4, 4], [-10, -20, -18]); box(g, 'tuff', [-2, 7, 3.5], [4, 3, 5], [14, 25, 22]); box(g, 'rock', [-5, 6, -4.5], [4, 5, 3], [-18, -10, -30]);
	box(g, 'moss', [1, 7.2, 1], [7, 1.2, 6], [-6, -12, 24]);
	for (const [x, z] of [[-3, 9], [8, -2.5], [-9.5, 5]]) box(g, 'rock', [x, 1, z], [2, 2, 2], [0, x * 9, 0]);
	return saveFx('earth_slab', [24, 12], paint('earth_slab'));
}
// Meteor: a molten boulder, chunks of crust over a glowing core, the cracks blazing
async function meteor() {
	await project('fx_meteor'); GL = GLOWS.colossus; TD = 3; HEART = [0, 16, 0];
	const g = grp('root', null);
	box(g, 'magma', [0, 16, 0], [14, 14, 14], [-10, -20, 8]);
	for (const [x, y, z, s, r] of [[-10, 10.5, 0.5, [6, 7, 7], [-40, -25, 10]], [8.5, 3.5 + 20 - 3, 6, [7, 7, 8], [-22, 30, -20]], [-5.5, 24, -5, [7, 8, 8], [30, -15, 40]],
		[-7.5, 12.5, 7.5, [9, 9, 9], [-12, 45, 22]], [4, 10, 8, [8, 8, 8], [-35, -10, -30]], [-0.5, 7, -3.5, [9, 8, 9], [25, -40, -10]], [1.5, 23.5, 0, [9, 9, 8], [-30, 15, 10]],
		[-9.5, 17, -4, [9, 8, 8], [15, -25, 25]], [9.5, 16.5, -0.5, [9, 9, 9], [-20, -35, -12]]])
		box(g, 'rock', [x, y, z], s, r, 'm');
	return saveFx('meteor', [30, 32], paint('meteor'));
}
// Knochenkäfig's spikes: a curved bone horn, ivory with soul light in its cracks at the joints
async function boneSpike() {
	await project('fx_bone_spike'); GL = GLOWS.king; TD = 4; HEART = null;
	const g = grp('root', null);
	box(g, 'bone', [0, 2, 0], [7, 4, 7], [-5, -20, 8]);
	box(g, 'bone', [-3, 1.5, 0.5], [3, 3, 3], [-15, -10, 25]);
	let y = 3, x = 0;
	[[5, 6], [4, 6], [3.5, 6], [3, 5], [2, 4]].forEach(([w, h], k) => {
		const z = 6 + k * 9;
		box(g, 'bone', [x, y + h / 2, 0], [w, h, w], [0, k * 15, z]);
		if (k < 4) box(g, 'soul', [x + Math.sin(rad(z)) * -h / 2, y + h, 0], [w * 0.5, 0.6, w * 0.5], [0, 0, z]);
		y += h * 0.9; x += Math.sin(rad(z)) * h * 0.9;
	});
	return saveFx('bone_spike', [16, 28], paint('bone_spike'));
}
// Seelengeschoss: a ghostly skull, soul fire in its eyes, a tail of soul flame streaming behind it (+Z)
async function soulSkull() {
	await project('fx_soul_skull'); GL = GLOWS.king; TD = 6; HEART = null;
	const g = grp('root', null);
	box(g, 'bone', [0, 4.5, 0], [6, 6, 6], [0, 0, 0], 'skull');
	box(g, 'bone', [0, 1.2, -0.8], [4.4, 1.6, 4.4], [0, 0, 0], 'jaw');
	box(g, 'soul', [-1.3, 4.8, -3.05], [1.5, 1.5, 0.2]); box(g, 'soul', [1.3, 4.8, -3.05], [1.5, 1.5, 0.2]);
	[[5, 4], [4, 4], [3, 4], [2, 4], [1.2, 3]].forEach(([w, l], k) => box(g, 'soul', [Math.sin(k * 1.3) * 0.6, 4.5 + Math.cos(k * 1.1) * 0.5, 3 + k * 3.6 + l / 2], [w, w, l], [0, 0, k * 25]));
	return saveFx('soul_skull', [10, 10], paint('soul_skull'));
}

const all = { colossus, countess, king, urgrund, earthSpike, earthSlab, meteor, boneSpike, soulSkull };
const only = typeof BOSS_ONLY !== 'undefined' && BOSS_ONLY ? BOSS_ONLY : null;
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) done.push((await f()) + ' ' + Cube.all.length + ' cubes');
window.BOSSLAST = done;
return done;
