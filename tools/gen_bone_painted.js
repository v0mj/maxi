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
let n = 0, seed = 1, ground = 9; // ground: stain fades out this many pixels above y = 0 (0 = never stained)
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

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
async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name; Project.model_identifier = name; Project.geometry_name = name;
	Project.box_uv = false;
	n = 0; seed = 7; ground = 9;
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

function paintFace(ctx, glow, f) {
	const { c, d, x, y, w, h } = f;
	const mat = c.name.split('_')[0], runes = c.name.includes('_r_');
	const px = (i, j, col) => { ctx.fillStyle = col; ctx.fillRect(x + i, y + j, 1, 1); };
	const gp = (i, j, col) => { glow.fillStyle = col; glow.fillRect(x + i, y + j, 1, 1); };
	const side = d !== 'up' && d !== 'down';
	const y0 = c.from[1], hgt = c.to[1] - c.from[1];
	if (mat === 'bone') {
		const grooves = side && w >= 4 ? [1 + Math.floor(rng() * (w - 2)), w >= 7 ? 1 + Math.floor(rng() * (w - 2)) : -1] : [];
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const v = h > 1 ? j / (h - 1) : 0.5;
			let s;
			if (side) {
				s = 0.7 + 1.1 * v + LIT[d] + (rng() - 0.5) * 0.7;
				if (w > 2) { if (i === 0) s -= 0.6; if (i === w - 1) s += 0.7; }
				if (h > 2) { if (j === 0) s -= 0.5; if (j === h - 1) s += 0.6; }
				if (grooves.includes(i) && rng() < 0.8 && j > 0 && j < h - 1) s += 1.1;
			} else if (d === 'up' && w >= 4 && h >= 4) {
				// the end of a cut bone: ivory rim, porous core
				const dx = (i + 0.5) / w - 0.5, dy = (j + 0.5) / h - 0.5, r = Math.max(Math.abs(dx), Math.abs(dy)) * 2;
				if (r < 0.45) { px(i, j, rng() < 0.45 ? P.char[0] : P.stain[1]); continue; }
				s = r > 0.8 ? 0.2 + (dx + dy > 0 ? 1.2 : 0) : 1.6 + (rng() - 0.5);
			} else s = LIT[d] + 1.2 + (rng() - 0.5) * 0.8;
			let col = P.ivory[clamp(Math.round(s), 0, 3)];
			// stained near the ground it tore through
			const wy = side ? y0 + (1 - v) * hgt : (d === 'down' ? y0 : y0 + hgt);
			const st = ground > 0 ? clamp(1 - wy / ground, 0, 1) * 0.7 : 0.04;
			if (rng() < st) col = P.stain[rng() < 0.6 ? 0 : 1];
			px(i, j, col);
		}
		if (runes && (d === 'north' || d === 'south') && w >= 4 && h >= 5) {
			const ci = Math.floor((w - 3) / 2);
			for (let j = 1, k = Math.floor(rng() * GLYPHS.length); j + 3 <= h - 1; j += 4, k++) {
				const g = GLYPHS[k % GLYPHS.length];
				for (let a = 0; a < 3; a++) for (let b = 0; b < 3; b++) if (g[a][b]) {
					px(ci + b, j + a, P.stain[1]);
					gp(ci + b, j + a, (a === 1 && b === 1) ? P.spec[1] : P.spec[2]);
				}
			}
		}
	} else if (mat === 'stone') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const v = h > 1 ? j / (h - 1) : 0.5;
			let s = (side ? 0.35 + 0.9 * v : 0.6) + LIT[d] * 0.6 + (rng() - 0.5) * 0.9;
			if ((i === 0 || i === w - 1) && (j === 0 || j === h - 1)) s += 1.2; // chipped corners
			if (side && j === 0) s -= 0.4;
			let col = P.stone[clamp(Math.round(s), 0, 2)];
			if (d === 'up' && rng() < 0.05) col = P.ivory[3]; // bone dust
			px(i, j, col);
		}
		if (w * h > 18) { // one crack, a short random walk
			let i = Math.floor(rng() * w), j = 0;
			while (j < h) { px(i, j, P.char[0]); j++; i = clamp(i + Math.floor(rng() * 3) - 1, 0, w - 1); if (rng() < 0.15) break; }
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
	} else {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) px(i, j, rng() < 0.3 ? P.char[1] : P.char[0]);
	}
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

const only = typeof BP_ONLY !== 'undefined' ? BP_ONLY : null;
const all = { pillar, javelin };
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) done.push(k + ':' + (await f()) + ':' + Cube.all.length);
return done;
