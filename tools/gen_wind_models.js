// Wind path: painted GeckoLib models for the air material maxi:wind/air (plan docs/superpowers/plans/2026-12-03-wind-path.md).
// Run inside Blockbench through the MCP eval_code (Blockbench.read this file, then run it as an async function). Each model gets
// its own tab, is saved to blockbench/wind/wind_<name>.bbmodel and written to geo/wind_<name>.geo.json,
// animations/wind_<name>.animation.json, textures/entity/wind/wind_<name>.png and wind_<name>_glow.png.
//
// Cubes only (GeckoLib cannot render meshes). Every face gets its own UV rect (shelf packer, TD texels per model pixel) and is
// painted by its material, taken from the cube name:
//   air_   a paper-thin ribbon card: soft white streaks round a jade core line, alpha fades to the long edges (the shader adds
//          Fresnel and makes the streaks flow along U, so the card's LONG axis is always its first face axis = U).
//          "_o_" = open ends (the card fades at both ends too); without it the card tiles seamlessly with its ring neighbours.
//   core_  a glowing jade core (mask 255).
//   leaf_  a jade leaf caught in the wind (cutout silhouette).
//   puff_  storm cloud (smooth grey, lighter on top, jade veins underneath on the glow mask).
//   body_  the wind spirit's body: air white volume with soft streaks.
//   mask_  the wind spirit's porcelain mask, eye slits glow on its front.
// Smooth ramps only, no noise, no dither (user rule). Units 1/16 block, y up, front = -Z. WM_ONLY = ['tornado', ...] limits the run.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const P = {
	air: ['#FFFFFF', '#F2FFFA', '#D6F8EC', '#A8F0D8'],
	jade: ['#E6FFF6', '#A8F0D8', '#6FE0BC', '#3FCFA0', '#2AA882', '#1F7A63'],
	cloud: ['#C9D2D8', '#A9B4BC', '#8A96A0', '#6E7A84', '#5A6670', '#47515A'],
	mask: ['#F6FFFB', '#E3F7EF', '#C8EDE0', '#A6DCCB'],
};
let TD = 2;
let n = 0, seed = 1;
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const rad = d => d * Math.PI / 180;
const sstep = (a, b, x) => { const t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };

function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
/** A cube from its centre and size. opt.open = ribbon with fading ends; opt.salt = per-card streak phase. */
function box(g, mat, c, s, rot = [0, 0, 0], opt = {}) {
	const tag = mat + (opt.open ? '_o_' : '_') + 'p' + Math.floor((opt.salt ?? rng()) * 97) + '_' + (n++);
	const cube = new Cube({ name: tag, from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2],
		to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2], origin: [c[0], c[1], c[2]], rotation: rot, box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
const polar = (r, deg, y) => [r * Math.sin(rad(deg)), y, -r * Math.cos(rad(deg))];
/**
 * A ring of ribbon cards round the bone's Y axis: count cards, radius r, at height y, each w long (tangent), h tall, leaning by
 * tilt degrees (a spiral twist). Cards overlap a little so the ring reads closed.
 */
function ring(g, mat, count, r, y, h, opt = {}) {
	const w = 2 * Math.PI * r / count * (opt.overlap ?? 1.18);
	for (let i = 0; i < count; i++) {
		const deg = i * 360 / count + (opt.phase || 0);
		box(g, mat, polar(r, deg, y), [w, h, 0.1], euler(-deg, opt.lean || 0, opt.tilt || 0), { open: opt.open, salt: i / count });
	}
}
/**
 * Cube rotation (degrees, Blockbench's ZYX order = X applied first) for: roll the card in its own plane by twist (the spiral
 * slant), lean it about its long axis by lean (a funnel wall leaning out), then turn it round Y by yaw.
 */
function euler(yaw, lean, twist) {
	const q = new THREE.Quaternion().setFromEuler(new THREE.Euler(0, rad(yaw), 0))
		.multiply(new THREE.Quaternion().setFromEuler(new THREE.Euler(rad(lean), 0, 0)))
		.multiply(new THREE.Quaternion().setFromEuler(new THREE.Euler(0, 0, rad(twist))));
	const e = new THREE.Euler().setFromQuaternion(q, 'ZYX');
	return [e.x, e.y, e.z].map(v => Math.round(v * 180 / Math.PI * 100) / 100);
}
function keys(anim, g, channel, list) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, interp] of list) ba.addKeyframe({ channel, time: t, interpolation: interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 60 }).add(false);
}
const spin = (anim, g, len, turns, axis = 1) => {
	const v = t => { const a = [0, 0, 0]; a[axis] = -360 * turns * t / len; return a; };
	keys(anim, g, 'rotation', [[0, v(0)], [len / 2, v(len / 2)], [len, v(len)]]);
};
const CR = 'catmullrom';
async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); old.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name; Project.model_identifier = name; Project.geometry_name = name;
	Project.box_uv = false;
	n = 0; seed = 7; TD = 2;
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
const rgbOf = c => { const v = parseInt(c.slice(1), 16); return [v >> 16, v >> 8 & 255, v & 255]; };
const ramp = (pal, t) => {
	const f = clamp(t, 0, 0.999) * (pal.length - 1), k = Math.floor(f), u = f - k;
	const a = rgbOf(pal[k]), b = rgbOf(pal[Math.min(pal.length - 1, k + 1)]);
	return a.map((v, i) => Math.round(v + (b[i] - v) * u));
};
const rgba = (c, a) => `rgba(${c[0]},${c[1]},${c[2]},${clamp(a, 0, 1).toFixed(3)})`;
const FACE_AXES = { north: [0, 1], south: [0, 1], east: [2, 1], west: [2, 1], up: [0, 2], down: [0, 2] };
const NORMAL = { north: 2, south: 2, east: 0, west: 0, up: 1, down: 1 };
const LIT = { up: 0, north: 0.12, west: 0.18, south: 0.1, east: 0.06, down: 0.35 };

/** The face is one of the card's two big sides (its normal is the card's thin axis). */
function bigFace(c, d) { const s = size(c); return NORMAL[d] === s.indexOf(Math.min(...s)); }

function paintFace(ctx, glow, f) {
	const { c, d, x, y, w, h } = f;
	const parts = c.name.split('_'), mat = parts[0], open = c.name.includes('_o_');
	const salt = +((c.name.match(/_p(\d+)_/) || [0, 0])[1]) / 97;
	const px = (i, j, col) => { ctx.fillStyle = col; ctx.fillRect(x + i, y + j, 1, 1); };
	const gp = (i, j, col) => { glow.fillStyle = col; glow.fillRect(x + i, y + j, 1, 1); };

	if (mat === 'air') {
		if (!bigFace(c, d)) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) px(i, j, rgba(rgbOf(P.air[1]), 0.18)); return; }
		// U = along the ribbon (flow), V = across it. Streaks: a few soft lines across the width that undulate along the length.
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const u = (i + 0.5) / w, v = (j + 0.5) / h;
			const wave = 0.07 * Math.sin(2 * Math.PI * (u + salt));
			const vv = v + wave;
			const edge = sstep(0, 0.32, vv) * sstep(1, 0.68, vv) * (open ? sstep(0, 0.22, u) * sstep(1, 0.78, u) : 1);
			const streak = 0.5 + 0.5 * Math.cos(2 * Math.PI * (vv * 2 + salt * 2));
			const core = clamp(1 - Math.abs(vv - 0.5) * 2.6, 0, 1);
			const col = ramp(P.air, 0.15 + core * 0.75 - streak * 0.1);
			px(i, j, rgba(col, edge * (0.38 + 0.42 * streak + 0.2 * core)));
			if (core > 0.55) gp(i, j, rgba(ramp(P.jade, 0.45), edge * (core - 0.55) * 1.2 * (0.6 + 0.4 * streak)));
		}
		return;
	}
	if (mat === 'core') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const dx = (i + 0.5) / w - 0.5, dy = (j + 0.5) / h - 0.5, r = Math.min(1, Math.hypot(dx, dy) * 2);
			px(i, j, rgba(ramp(P.jade, 0.05 + r * 0.55 + LIT[d] * 0.3), 0.95));
			gp(i, j, rgba(ramp(P.jade, 0.1 + r * 0.4), 1 - r * 0.35));
		}
		return;
	}
	if (mat === 'leaf') {
		if (!bigFace(c, d)) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) px(i, j, rgba(rgbOf(P.jade[4]), 1)); return; }
		// a pointed leaf along U: half-width follows a sine, a midrib slightly lighter
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const u = (i + 0.5) / w, v = (j + 0.5) / h - 0.5;
			const half = 0.5 * Math.pow(Math.sin(Math.PI * u), 0.8);
			if (Math.abs(v) > half) continue;
			const rib = Math.abs(v) < 0.08;
			px(i, j, rgba(ramp(P.jade, rib ? 0.25 : 0.35 + Math.abs(v) * 0.8 + u * 0.2), 1));
			if (rib) gp(i, j, rgba(ramp(P.jade, 0.2), 0.35));
		}
		return;
	}
	if (mat === 'puff') {
		const s = size(c);
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const u = (i + 0.5) / w - 0.5, v = (j + 0.5) / h - 0.5;
			const yN = d === 'up' ? 0 : d === 'down' ? 1 : (j + 0.5) / h; // 0 top .. 1 bottom
			const soft = 1 - 0.15 * Math.pow(Math.max(Math.abs(u), Math.abs(v)) * 2, 3); // rounder: darker towards the face rim
			px(i, j, rgba(ramp(P.cloud, 0.05 + yN * 0.7 + LIT[d] * 0.5 + (1 - soft) * 0.6), 0.96));
			// a soft jade glow in the belly of the cloud, smooth (thin veins sparkled like noise in game)
			if (d === 'down') gp(i, j, rgba(ramp(P.jade, 0.3), 0.35 * (1 - Math.min(1, Math.hypot(u, v) * 2))));
		}
		return;
	}
	if (mat === 'body') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const v = (j + 0.5) / h, u = (i + 0.5) / w;
			const streak = 0.5 + 0.5 * Math.cos(2 * Math.PI * (v * 2.2 + u * 0.6 + salt));
			px(i, j, rgba(ramp(P.air, 0.2 + LIT[d] + streak * 0.35), 0.62 + 0.18 * streak));
			const mid = 1 - Math.abs(u - 0.5) * 2;
			if (mid > 0.6) gp(i, j, rgba(ramp(P.jade, 0.4), (mid - 0.6) * 0.9 * streak));
		}
		return;
	}
	if (mat === 'mask') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const u = (i + 0.5) / w - 0.5, v = (j + 0.5) / h - 0.5;
			px(i, j, rgba(ramp(P.mask, 0.1 + LIT[d] + Math.hypot(u, v) * 0.6), 1));
			if (d === 'north') {
				// two slanted eye slits and a thin line down the brow
				for (const sx of [-1, 1]) {
					const ex = u - sx * 0.2, ey = v + 0.06 + sx * ex * 0.25;
					if (Math.abs(ey) < 0.055 && Math.abs(ex) < 0.14) { px(i, j, rgba(rgbOf(P.jade[5]), 1)); gp(i, j, rgba(ramp(P.jade, 0.15), 1)); }
				}
				if (Math.abs(u) < 0.03 && v < -0.12) { px(i, j, rgba(ramp(P.jade, 0.45), 1)); gp(i, j, rgba(ramp(P.jade, 0.3), 0.7)); }
			}
		}
		return;
	}
	throw new Error('unknown material ' + mat);
}

function paint(name) {
	const { W, H, faces } = layout();
	const mk = () => { const cv = document.createElement('canvas'); cv.width = W; cv.height = H; return cv; };
	const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), glow = gv.getContext('2d');
	for (const f of faces) paintFace(ctx, glow, f);
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	new Texture({ name: name + '_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
	for (const c of Cube.all) for (const d of DIRS) c.faces[d].texture = tex.uuid;
	Canvas.updateAll();
	return { cv, gv, W, H };
}

function save(name, bounds, img) {
	const file = 'wind_' + name;
	Project.visible_box = bounds.map(v => Math.ceil(v / 16 * 10) / 10);
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + file + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\' + file + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\wind\\' + file + '.png', { content: img.cv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\wind\\' + file + '_glow.png', { content: img.gv.toDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\wind\\' + file + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
}

// ---------------------------------------------------------------- Wirbelsturm (TORNADO): six blocks tall, a funnel of eight rings of
// ribbon cards, narrow at the ground and wide at the top, each ring leaning into the spiral; a thin jade core runs up the middle
// and jade leaves are caught in it. Clips: spin (loop: lower rings turn fastest), form (rises ring by ring out of the ground),
// fade (rings fling outward and flatten).
async function tornado() {
	await project('wind_tornado');
	seed = 11;
	const root = grp('root', null, [0, 0, 0]);
	const rings = [];
	for (let k = 0; k < 8; k++) {
		const y = 5 + k * 11.5, r = 5 + Math.pow(k / 7, 1.35) * 22;
		const slope = Math.atan2(22 * 1.35 * Math.pow(Math.max(k, 0.5) / 7, 0.35) / 7, 11.5) * 180 / Math.PI; // the funnel wall's lean
		const g = grp('ring' + k, root, [0, y, 0]);
		ring(g, 'air', k < 3 ? 8 : 11, r, y, 12, { tilt: 20, lean: -slope, phase: k * 13, overlap: 1.75, open: true });
		ring(g, 'air', k < 3 ? 6 : 8, r * 0.7, y + 3, 9, { tilt: 35, lean: -slope, phase: k * 29 + 9, open: true, overlap: 0.9 });
		rings.push(g);
	}
	// the eye: a thin inner spiral of air (a hard glowing core read as a pole in game)
	const core = grp('core', root, [0, 0, 0]);
	for (let k = 0; k < 10; k++) box(core, 'air', polar(2.2, k * 70, 6 + k * 9), [5, 9, 0.1], euler(-k * 70, 0, 35), { open: true, salt: k / 10 });
	const debris = grp('debris', root, [0, 0, 0]);
	for (let i = 0; i < 9; i++) {
		const deg = i * 137.5, y = 10 + (i * 37 % 80), r = 7 + (y / 96) * 20;
		box(debris, 'leaf', polar(r, deg, y), [3.2, 1.8, 0.1], [rng() * 60 - 30, -deg + 90, rng() * 50 - 25]);
	}
	const img = paint('wind_tornado');

	const s = clip('spin', 1, true);
	rings.forEach((g, k) => spin(s, g, 1, k < 2 ? 3 : k < 5 ? 2 : 1));
	spin(s, debris, 1, 1);
	const f = clip('form', 0.7, false);
	rings.forEach((g, k) => { const t0 = k * 0.06; keys(f, g, 'scale', [[0, [0.05, 0.05, 0.05]], [t0, [0.05, 0.05, 0.05]], [t0 + 0.22, [1.15, 1, 1.15], CR], [t0 + 0.3, [1, 1, 1], CR]]); });
	keys(f, core, 'scale', [[0, [1, 0, 1]], [0.5, [1, 1, 1], CR]]);
	const d = clip('fade', 0.6, false);
	rings.forEach((g, k) => keys(d, g, 'scale', [[0, [1, 1, 1]], [0.6, [1.9 + k * 0.05, 0.35, 1.9 + k * 0.05], CR]]));
	keys(d, core, 'scale', [[0, [1, 1, 1]], [0.3, [0, 1, 0], CR]]);
	save('tornado', [64, 104, 64], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Windsichel (SICKLE): a flat jade-white crescent 2.5 blocks wide,
// horn tips pointing back, flying forward (-Z). Three stacked layers of curved cards (a bright middle, two thin echoes) and a
// short trail of streaks behind the tips. Clips: spin (loop: the blade shivers, the trail flutters).
async function sickle() {
	await project('wind_sickle');
	TD = 3; seed = 23;
	const root = grp('root', null, [0, 4, 0], [0, 0, 35]);
	const blade = grp('blade', root, [0, 4, 0]);
	const N = 13, R = 18;
	for (const [dy, sc, cnt] of [[0, 1, N], [1.2, 0.86, N - 2], [-1.2, 0.86, N - 2]]) {
		for (let i = 0; i < cnt; i++) {
			const t = (i + 0.5) / cnt, deg = -82 + t * 164; // -82..82 round the front
			const depth = (1 - Math.pow(Math.abs(t - 0.5) * 2, 1.6)) * 5.5 * sc + 0.8; // thick in the middle, thin horns
			const p = polar(R * sc, deg, 4 + dy);
			p[2] += R * 0.55; // centre the arc on the origin
			box(blade, 'air', p, [2 * Math.PI * R * sc / N * 1.25, 0.1, depth], [0, -deg, 0], { salt: t });
		}
	}
	const trail = grp('trail', root, [0, 4, 0]);
	// streaks running back off each horn (long side along X = U, the flow axis, turned to point backwards)
	for (const sx of [-1, 1]) for (let k = 0; k < 3; k++)
		box(trail, 'air', [sx * (17 - k * 1.6), 4 + (k - 1) * 0.9, 12 + k * 1.5], [10 - k * 2, 0.1, 1.4], [0, 90 + sx * (4 + k * 5), 0], { open: true });
	// and two long faint ones behind the middle of the blade
	for (const sx of [-1, 1]) box(trail, 'air', [sx * 4, 4, -4], [14, 0.1, 2.2], [0, 90 + sx * 6, 0], { open: true });
	// the jade edge: thin glowing cards along the leading rim
	for (let i = 0; i < 9; i++) {
		const deg = -56 + (i + 0.5) * 112 / 9, p = polar(R + 1.2, deg, 4);
		p[2] += R * 0.55;
		box(blade, 'core', p, [2 * Math.PI * (R + 1.2) / 9 * 112 / 360 * 1.2, 0.35, 0.7], [0, -deg, 0]);
	}
	const img = paint('wind_sickle');

	const s = clip('spin', 0.5, true);
	keys(s, blade, 'rotation', [[0, [0, 0, 0]], [0.125, [0, 0, 3], CR], [0.25, [0, 0, 0], CR], [0.375, [0, 0, -3], CR], [0.5, [0, 0, 0], CR]]);
	keys(s, trail, 'scale', [[0, [1, 1, 1]], [0.25, [1, 1, 1.25], CR], [0.5, [1, 1, 1], CR]]);
	save('sickle', [40, 10, 40], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Wirbelwand (WARD): four tilted bands of air ribbons spinning round
// the player (radius ~1 block, 2.2 blocks tall), like a gyroscope of wind. Clips: spin (loop), form, fade.
async function ward() {
	await project('wind_ward');
	seed = 31;
	const root = grp('root', null, [0, 16, 0]);
	const bands = [];
	const tilts = [[18, 0, 0], [-14, 0, 22], [8, 0, -30], [0, 0, 0]];
	for (let k = 0; k < 4; k++) {
		const holder = grp('tilt' + k, root, [0, 16, 0], tilts[k]);
		const g = grp('band' + k, holder, [0, 16, 0]);
		ring(g, 'air', 18, 15 + k * 1.5, 16 + (k - 1.5) * 8, 6, { tilt: 5, phase: k * 17, open: true, overlap: 1.9 });
		bands.push(g);
	}
	const img = paint('wind_ward');
	const s = clip('spin', 1, true);
	bands.forEach((g, k) => spin(s, g, 1, k % 2 ? -1 : 2));
	const f = clip('form', 0.3, false);
	keys(f, root, 'scale', [[0, [0.2, 0.2, 0.2]], [0.2, [1.12, 1.12, 1.12], CR], [0.3, [1, 1, 1], CR]]);
	const d = clip('fade', 0.4, false);
	keys(d, root, 'scale', [[0, [1, 1, 1]], [0.4, [1.8, 0.4, 1.8], CR]]);
	save('ward', [40, 40, 40], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Vakuum (VACUUM): a sphere of air, radius 4 blocks, whose bands are
// pulled inward: three great rings (shell), two smaller rings turning against them, a dark-jade core the air drains into.
// Clips: form, idle (loop: everything creeps inward and turns), collapse (sucked into the core, then a pop).
async function vacuum() {
	await project('wind_vacuum');
	seed = 43;
	const root = grp('root', null, [0, 0, 0]);
	const shell = grp('shell', root, [0, 0, 0]);
	for (const [ax, ay] of [[90, 0], [90, 60], [90, -60], [0, 0]]) {
		const g = grp('gc' + ax + '_' + ay, shell, [0, 0, 0], [ax, ay, 0]);
		ring(g, 'air', 18, 30, 0, 6, { tilt: 0, phase: ay });
	}
	const ra = grp('ring_a', root, [0, 0, 0], [30, 0, 20]);
	ring(ra, 'air', 12, 18, 0, 4, { tilt: 20, open: true, overlap: 1.4 });
	const rb = grp('ring_b', root, [0, 0, 0], [-25, 0, -35]);
	ring(rb, 'air', 9, 10, 0, 3, { tilt: -20, open: true, overlap: 1.4 });
	// streaks of air being sucked in: long cards pointing at the core from all round
	const pull = grp('pull', root, [0, 0, 0]);
	for (let i = 0; i < 16; i++) {
		const a = i * 137.5, ph = Math.asin(1 - 2 * (i + 0.5) / 16) * 180 / Math.PI;
		const dir = [Math.cos(rad(ph)) * Math.cos(rad(a)), Math.sin(rad(ph)), -Math.cos(rad(ph)) * Math.sin(rad(a))];
		box(pull, 'air', dir.map(v => v * 19), [13, 1.6, 0.1], euler(a, 0, ph), { open: true, salt: i / 16 });
	}
	const core = grp('core', root, [0, 0, 0]);
	for (const r of [[0, 0, 0], [0, 45, 0], [45, 0, 45]]) box(core, 'core', [0, 0, 0], [4, 4, 4], r);
	const img = paint('wind_vacuum');

	const f = clip('form', 0.5, false);
	keys(f, root, 'scale', [[0, [1.8, 1.8, 1.8]], [0.4, [0.95, 0.95, 0.95], CR], [0.5, [1, 1, 1], CR]]);
	const l = clip('idle', 2, true);
	spin(l, shell, 2, 1);
	spin(l, ra, 2, -2);
	spin(l, rb, 2, 3);
	keys(l, shell, 'scale', [[0, [1, 1, 1]], [1, [0.93, 0.93, 0.93], CR], [2, [1, 1, 1], CR]]);
	keys(l, pull, 'scale', [[0, [1.25, 1.25, 1.25]], [1, [0.55, 0.55, 0.55]], [1.001, [1.25, 1.25, 1.25]], [2, [0.55, 0.55, 0.55]]]);
	keys(l, core, 'scale', [[0, [1, 1, 1]], [0.5, [0.8, 0.8, 0.8], CR], [1, [1, 1, 1], CR], [1.5, [0.8, 0.8, 0.8], CR], [2, [1, 1, 1], CR]]);
	const c = clip('collapse', 0.45, false);
	keys(c, shell, 'scale', [[0, [1, 1, 1]], [0.3, [0.05, 0.05, 0.05], CR]]);
	keys(c, ra, 'scale', [[0, [1, 1, 1]], [0.25, [0.05, 0.05, 0.05], CR]]);
	keys(c, rb, 'scale', [[0, [1, 1, 1]], [0.2, [0.05, 0.05, 0.05], CR]]);
	keys(c, pull, 'scale', [[0, [1, 1, 1]], [0.2, [0.05, 0.05, 0.05], CR]]);
	keys(c, core, 'scale', [[0, [1, 1, 1]], [0.3, [0.5, 0.5, 0.5], CR], [0.38, [2.2, 2.2, 2.2], CR], [0.45, [0, 0, 0], CR]]);
	save('vacuum', [72, 72, 72], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Windgeist (SPIRIT): a floating air being about 1.9 blocks tall:
// a slim torso of air, a porcelain mask with glowing slits, long arms, no legs: the body tapers into a swirl of four tail
// segments ringed by ribbons. Clips: idle (loop: bob, tail sway, arms drift), throw (right arm sweeps forward), form (rises out
// of the swirl), fade (spins up and thins away).
async function spirit() {
	await project('wind_spirit');
	TD = 3; seed = 53;
	const root = grp('root', null, [0, 0, 0]);
	const body = grp('body', root, [0, 18, 0]);
	// a rounded chest (crossed boxes cut the corners), a narrowing torso and waist, a short neck
	box(body, 'body', [0, 26, 0], [8, 3.6, 4.2]);
	box(body, 'body', [0, 26, 0], [7, 4.6, 4.2]);
	box(body, 'body', [0, 26, 0], [7.2, 3.8, 4.8]);
	box(body, 'body', [0, 22, 0], [6, 4.4, 3.6]);
	box(body, 'body', [0, 18.6, 0], [4.4, 3, 3]);
	box(body, 'body', [0, 29, 0], [2.4, 2.2, 2.4]);
	ring(body, 'air', 9, 5, 24, 2.4, { tilt: 18, open: true, overlap: 1.3 });
	const head = grp('head', body, [0, 29.5, 0]);
	box(head, 'body', [0, 33, 0.4], [4.8, 5.2, 4.8]);
	box(head, 'body', [0, 33, 0.4], [4.2, 5.8, 4.2]);
	const mask = grp('mask', head, [0, 33, -2.4]);
	box(mask, 'mask', [0, 33, -2.35], [5.2, 6, 0.6]);
	box(mask, 'mask', [0, 36.4, -2.2], [3.6, 0.9, 0.6]);
	box(mask, 'mask', [0, 29.9, -2.2], [2.6, 0.8, 0.6]);
	// hair of wind streaming back and down off the head
	for (let k = 0; k < 5; k++) {
		const sx = (k - 2) * 1.1, y = 35.5 - Math.abs(k - 2) * 0.6;
		box(head, 'air', [sx, y, 6.5 + Math.abs(k - 2)], [11 - Math.abs(k - 2) * 1.5, 2.2, 0.1], euler(90 + (k - 2) * 7, 0, 16 + Math.abs(k - 2) * 4), { open: true, salt: k / 5 });
	}
	for (const sd of [1, -1]) {
		const arm = grp(sd > 0 ? 'arm_r' : 'arm_l', body, [sd * -4.6, 27.5, 0], [-10, 0, sd * -12]);
		box(arm, 'body', [sd * -5.4, 24.5, 0], [2.2, 6, 2.2]);
		box(arm, 'body', [sd * -5.6, 19, -0.6], [1.8, 5.6, 1.8], [-8, 0, 0]);
		box(arm, 'core', [sd * -5.7, 15.6, -1.1], [1.9, 1.9, 1.9], [0, 45, 0]);
		ring(arm, 'air', 5, 2.4, 17.5, 1.6, { tilt: 25, open: true, overlap: 1.1 });
		box(arm, 'air', [sd * -6.6, 25.5, 2.5], [7, 1.6, 0.1], euler(90 + sd * 10, 0, 30), { open: true }); // a wisp off the shoulder
	}
	let parent = body;
	const tails = [];
	for (let k = 0; k < 4; k++) {
		const y = 15.5 - k * 3.8;
		const t = grp('tail' + k, parent, [0, y + 2, 0]);
		const w = 4.2 - k * 0.95;
		box(t, 'body', [0.25 * k, y, 0], [w, 4.2, w * 0.75], [0, k * 20, 0]);
		ring(t, 'air', 7, w * 0.8 + 1.6, y, 2.6, { tilt: 32, phase: k * 40, open: true, overlap: 1.3 });
		tails.push(t);
		parent = t;
	}
	const img = paint('wind_spirit');

	const armR = Group.all.find(x => x.name === 'arm_r'), armL = Group.all.find(x => x.name === 'arm_l');
	const l = clip('idle', 2, true);
	keys(l, root, 'position', [[0, [0, 0, 0]], [1, [0, 1.5, 0], CR], [2, [0, 0, 0], CR]]);
	tails.forEach((t, k) => keys(l, t, 'rotation', [[0, [0, 0, 0]], [0.5, [6, 0, 8 + k * 2], CR], [1, [0, 0, 0], CR], [1.5, [-6, 0, -8 - k * 2], CR], [2, [0, 0, 0], CR]]));
	for (const [g, sd] of [[armR, 1], [armL, -1]]) keys(l, g, 'rotation', [[0, [0, 0, 0]], [1, [-6, 0, sd * -5], CR], [2, [0, 0, 0], CR]]);
	keys(l, head, 'rotation', [[0, [0, 0, 0]], [1, [4, 0, 0], CR], [2, [0, 0, 0], CR]]);
	const th = clip('throw', 0.5, false);
	keys(th, armR, 'rotation', [[0, [0, 0, 0]], [0.15, [-140, 20, 0], CR], [0.28, [-60, -15, 10], CR], [0.5, [0, 0, 0], CR]]);
	keys(th, body, 'rotation', [[0, [0, 0, 0]], [0.15, [0, 20, 0], CR], [0.28, [8, -15, 0], CR], [0.5, [0, 0, 0], CR]]);
	const f = clip('form', 0.6, false);
	keys(f, root, 'scale', [[0, [0.1, 0.1, 0.1]], [0.45, [1.08, 1.08, 1.08], CR], [0.6, [1, 1, 1], CR]]);
	keys(f, root, 'rotation', [[0, [0, 360, 0]], [0.5, [0, 0, 0], CR]]);
	const d = clip('fade', 0.6, false);
	keys(d, root, 'rotation', [[0, [0, 0, 0]], [0.6, [0, -540, 0]]]);
	keys(d, root, 'scale', [[0, [1, 1, 1]], [0.6, [0.2, 1.5, 0.2], CR]]);
	save('spirit', [24, 42, 28], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Sturmkrone (CLOUD): a storm cloud about 4 blocks across that hangs
// over the caster, lit grey on top, darker below, jade lightning veins glowing inside the underside, a ring of wind under it.
// Clips: idle (loop: the puffs churn), flash (a jolt when lightning leaves it).
async function cloud() {
	await project('wind_cloud');
	TD = 1.5; seed = 61;
	const root = grp('root', null, [0, 0, 0]);
	const puffs = [];
	const spots = [[0, 0, 0, 22, 12, 20], [-14, -1, 4, 16, 10, 14], [13, 0, -3, 18, 11, 15], [3, 5, 9, 15, 9, 12], [-6, 4, -9, 16, 10, 12],
		[20, -2, 8, 11, 8, 10], [-21, -2, -6, 12, 7, 10], [6, -4, -14, 12, 7, 9]];
	spots.forEach((s, k) => {
		const g = grp('puff' + k, root, [s[0], s[1], s[2]]);
		// three crossed boxes and a taller crown: the corners are cut, so each puff reads round
		const c = [s[0], s[1], s[2]];
		box(g, 'puff', c, [s[3], s[4] - 4, s[5] - 5]);
		box(g, 'puff', c, [s[3] - 5, s[4] - 4, s[5]]);
		box(g, 'puff', c, [s[3] - 4, s[4], s[5] - 4]);
		box(g, 'puff', [s[0], s[1] + 2, s[2]], [s[3] - 8, s[4], s[5] - 8], [0, 45, 0]);
		puffs.push(g);
	});
	const sw = grp('swirl', root, [0, -9, 0]);
	ring(sw, 'air', 14, 22, -9, 3, { tilt: 10, open: true, overlap: 0.95 });
	const img = paint('wind_cloud');
	const l = clip('idle', 4, true);
	puffs.forEach((g, k) => { const a = 1 + (k % 3) * 0.04; keys(l, g, 'scale', [[0, [1, 1, 1]], [2, [a, 1 + (k % 2) * 0.06, a], CR], [4, [1, 1, 1], CR]]); });
	spin(l, sw, 4, 1);
	const fl = clip('flash', 0.3, false);
	keys(fl, root, 'scale', [[0, [1, 1, 1]], [0.06, [1.06, 0.94, 1.06], CR], [0.3, [1, 1, 1], CR]]);
	keys(fl, root, 'position', [[0, [0, 0, 0]], [0.06, [0, 1, 0], CR], [0.3, [0, 0, 0], CR]]);
	save('cloud', [72, 32, 64], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Druckwelle / Schallbruch (RING): a flat wall of air bands 1 block
// radius, 3 pixels tall, that the code scales up as it rushes outward. Clips: expand (grows 1 → 3 and thins in 0.5 s).
async function ringModel() {
	await project('wind_ring');
	seed = 71;
	const root = grp('root', null, [0, 0, 0]);
	const g = grp('ring', root, [0, 0, 0]);
	ring(g, 'air', 20, 16, 2, 4, { tilt: 0 });
	ring(g, 'air', 16, 14, 4.5, 2.5, { tilt: 12, phase: 9, open: true, overlap: 0.9 });
	const img = paint('wind_ring');
	const e = clip('expand', 0.5, false);
	keys(e, g, 'scale', [[0, [1, 1, 1]], [0.5, [3, 0.6, 3], 'linear']]);
	save('ring', [34, 8, 34], img);
	return img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Luftstoß (GUST): the palm blast, a ball of wound-up air about half a
// block across: a jade core inside three crossed bands of ribbon. Clips: spin (loop).
async function gust() {
	await project('wind_gust');
	TD = 3; seed = 83;
	const root = grp('root', null, [0, 4, 0]);
	const core = grp('core', root, [0, 4, 0]);
	for (const r of [[0, 0, 0], [0, 45, 0], [45, 0, 45]]) box(core, 'core', [0, 4, 0], [2.4, 2.4, 2.4], r);
	const swirl = grp('swirl', root, [0, 4, 0]);
	for (const [ax, ay] of [[90, 0], [90, 60], [90, -60]]) {
		const g = grp('b' + ax + '_' + ay, swirl, [0, 4, 0], [ax, ay, 0]);
		ring(g, 'air', 8, 4.2, 4, 1.8, { tilt: 18, phase: ay });
	}
	const img = paint('wind_gust');
	const s = clip('spin', 0.5, true);
	spin(s, swirl, 0.5, 1, 2);
	spin(s, core, 0.5, -1, 1);
	save('gust', [12, 12, 12], img);
	return img.W + 'x' + img.H;
}

const only = typeof WM_ONLY !== 'undefined' ? WM_ONLY : null;
const all = { tornado, sickle, ward, vacuum, spirit, cloud, ring: ringModel, gust };
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) done.push(k + ':' + (await f()) + ':' + Cube.all.length);
return done;
