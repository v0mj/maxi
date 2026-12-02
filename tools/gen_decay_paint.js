// Decay overhaul painter (docs/decay-style.md). Runs inside Blockbench through the MCP eval_code after
// tools/gen_decay_models.js built a model tab (DM_MODE 'build') and before its clips ('anim'):
//   DP_MODE 'paint': every cube face gets its own UV rect (1 texel per pixel), painted by material from the cube name
//                    (rot, mire, crack, stem, cap, bone, bubble, bark, tip, thorn, clod, puff, puffdark, crest, flake, flesh,
//                    claw, vein), lit from the top left, moss only on upward faces; plus a glow mask of the same layout:
//                    veins/cracks/tips pulse (alpha 255), toxic liquid glows dimly, cloud puffs are smoke volume (alpha 128).
//   DP_MODE 'save' : writes geo/decay_<m>.geo.json, animations/decay_<m>.animation.json, textures/entity/decay_<m>.png and
//                    _glow.png, blockbench/decay_<m>.bbmodel.
// No raw PNG generation outside Blockbench: everything is painted on Blockbench canvases.
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
let seed = 5;
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
// smooth value noise for patches (moss, blotches) instead of per-pixel speckle
const H2 = (x, y) => { const s = Math.sin(x * 127.1 + y * 311.7 + seed * 0.013) * 43758.5453; return s - Math.floor(s); };
function vnoise(x, y) { const i = Math.floor(x), j = Math.floor(y), fx = x - i, fy = y - j, u = fx * fx * (3 - 2 * fx), v = fy * fy * (3 - 2 * fy);
	return (H2(i, j) * (1 - u) + H2(i + 1, j) * u) * (1 - v) + (H2(i, j + 1) * (1 - u) + H2(i + 1, j + 1) * u) * v; }
const DIRS = ['north', 'south', 'east', 'west', 'up', 'down'];
const LIT = { north: -0.2, west: -0.45, south: 0.3, east: 0.5, up: -0.9, down: 1.6 };
// light -> dark ramps
const M = {
	rot: ['#3E2B1C', '#2A1D13', '#1A120C'], mire: ['#1C2614', '#121A0E', '#0B0F08'], crack: ['#121A0E', '#0B0F08', '#070906'],
	stem: ['#C8C0A2', '#A39C80', '#7E785F'], cap: ['#6E5A3A', '#544428', '#3E3220'], bone: ['#C8C0A2', '#A39C80', '#7E785F'],
	bubble: ['#1C2614', '#121A0E', '#0B0F08'], bark: ['#2A1D13', '#1A120C', '#0F0B08'], tip: ['#1A120C', '#120D09', '#0B0806'],
	thorn: ['#1A120C', '#0F0B08', '#070605'], clod: ['#2A1D13', '#1C140D', '#120D09'], puff: ['#2C3428', '#1E241B', '#141812'],
	puffdark: ['#2C3428', '#1E241B', '#141812'], core: ['#2C3428', '#1E241B', '#141812'], crest: ['#2A1D13', '#1A120C', '#0F0B08'], flake: ['#3E2B1C', '#2A1D13', '#1A120C'],
	flesh: ['#4A463A', '#36332A', '#24221C'],
	blade: ['#2A2222', '#1A1515', '#0D0B0B'], edge: ['#1A1515', '#0D0B0B', '#070606'], grip: ['#CFC6B2', '#A39A86', '#6E6758'],
	wrap: ['#2E1A2C', '#1A1515', '#0D0B0B'], brandglow: ['#1A1515', '#0D0B0B', '#070606'], claw: ['#2A1D13', '#1A120C', '#0F0B08'], vein: ['#1C2614', '#121A0E', '#0B0F08'],
};
const MOSS = ['#6B6B3A', '#8A8A4A', '#3F5A2A'];
// the new Verdict assets are crimson (docs/decay-style.md); models not yet redesigned keep their own glow (no recolours)
const GLOW = (Project.name === 'decay_verdict') ? ['#FFD2B8', '#FF5A3C', '#C21E1E', '#6E0E10'] : ['#E4FF9A', '#B8F06A', '#7FC93A', '#3E7A2A'];
const MOSSY = new Set(['rot', 'clod']); // moss is rare (Ashen Rot): only on old rot and clods

function faceSize(c, d) {
	const s = [c.to[0] - c.from[0], c.to[1] - c.from[1], c.to[2] - c.from[2]].map(v => Math.max(1, Math.round(v)));
	return d === 'north' || d === 'south' ? [s[0], s[1]] : d === 'east' || d === 'west' ? [s[2], s[1]] : [s[0], s[2]];
}
function layout() {
	const faces = [];
	for (const c of Cube.all) for (const d of DIRS) { const [w, h] = faceSize(c, d); faces.push({ c, d, w, h }); }
	faces.sort((a, b) => b.h - a.h || b.w - a.w);
	for (const W of [64, 128, 256, 512]) {
		let x = 0, y = 0, row = 0;
		for (const f of faces) { if (x + f.w > W) { x = 0; y += row; row = 0; } f.x = x; f.y = y; x += f.w; row = Math.max(row, f.h); }
		const H = [32, 64, 128, 256, 512].find(h => h >= y + row);
		if (H && H <= W * 2 && faces.every(f => f.w <= W)) {
			Project.texture_width = W; Project.texture_height = H;
			for (const f of faces) f.c.faces[f.d].uv = [f.x, f.y, f.x + f.w, f.y + f.h];
			return { W, H, faces };
		}
	}
	throw new Error('too big');
}

function paintFace(ctx, glow, f) {
	const { c, d, x, y, w, h } = f;
	const mat = c.name.replace(/_\d+$/, '');
	const ramp = M[mat] || M.rot;
	const px = (i, j, col) => { ctx.fillStyle = col; ctx.fillRect(x + i, y + j, 1, 1); };
	const gp = (i, j, col, a = 1) => { glow.globalAlpha = a; glow.fillStyle = col; glow.fillRect(x + i, y + j, 1, 1); glow.globalAlpha = 1; };
	const side = d !== 'up' && d !== 'down';
	const grain = side && h > w; // long faces get grain lines along their length
	const lines = new Set(); if (w >= 3) for (let k = 0; k < Math.max(1, w / 4); k++) lines.add(Math.floor(rng() * w));
	for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
		const v = h > 1 ? j / (h - 1) : 0.5;
		let s = (side ? 0.5 + 0.9 * v : 0.9) + LIT[d] * 0.7 + (rng() - 0.5) * 0.45 + (vnoise((x + i) * 0.3, (y + j) * 0.3) - 0.5) * 0.8;
		if (w > 2 && i === 0) s -= 0.4; if (w > 2 && i === w - 1) s += 0.5;
		if (grain && lines.has(i) && rng() < 0.8) s += 0.9;
		let col = ramp[clamp(Math.round(s), 0, 2)];
		if (d === 'up' && MOSSY.has(mat)) { const m = vnoise((x + i) * 0.28 + 31, (y + j) * 0.28 + 17); if (m > 0.74) col = MOSS[m > 0.78 ? 1 : rng() < 0.85 ? 0 : 2]; }
		if (mat === 'cap' && d === 'up' && rng() < 0.12) col = '#C9B458';
		if (mat === 'cap' && d === 'down') col = rng() < 0.5 ? '#C8C0A2' : '#A39C80';
		if (mat === 'flesh' && vnoise((x + i) * 0.5 + 7, (y + j) * 0.5) > 0.82) col = '#7A2E28';
		if (mat === 'bone' && side && (j === 0 || j === h - 1) && rng() < 0.3) col = '#7E785F';
		px(i, j, col);
	}
	// the glow mask
	if (mat === 'vein' || mat === 'crack' || mat === 'edge') {
		// a glowing seam down the middle of the long axis, brightest at the centre
		const along = w >= h;
		const L = along ? w : h, Wd = along ? h : w, mid = Math.floor(Wd / 2);
		for (let k = 0; k < L; k++) for (let q = 0; q < Wd; q++) {
			const dist = Math.abs(q - mid);
			if (dist > 0) continue;
			const [i, j] = along ? [k, q] : [q, k];
			gp(i, j, dist === 0 ? (rng() < 0.3 ? GLOW[0] : GLOW[1]) : GLOW[2]);
			px(i, j, '#0B0F08');
		}
	} else if (mat === 'tip' && side) {
		for (let j = 0; j < Math.min(h, 3); j++) for (let i = 0; i < w; i++) if (rng() < 0.7 - j * 0.2) gp(i, j, j === 0 ? GLOW[1] : GLOW[2]);
	} else if (mat === 'brandglow') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) gp(i, j, (i === Math.floor(w / 2) || j === Math.floor(h / 2)) ? GLOW[0] : GLOW[2]);
	} else if (mat === 'blade' && side && w >= 6 && h >= 3) {
		// the blade's flat: a few fine scratches catch a faint crimson where the edge's light runs up into them
		for (let k = 0; k < 2; k++) { const i0 = Math.floor(rng() * (w - 3)), j0 = h - 1 - Math.floor(rng() * 2); for (let q = 0; q < 3; q++) gp(i0 + q, j0 - q, GLOW[3]); }
	} else if (mat === 'bubble') {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) gp(i, j, (i + j) % 3 === 0 ? GLOW[1] : GLOW[3]);
	} else if (mat === 'mire' && d === 'up') {
		// a few glowing pools in the mire, low and dim
		for (let k = 0; k < Math.max(1, Math.floor(w * h / 60)); k++) {
			const cx = Math.floor(rng() * w), cy = Math.floor(rng() * h), r = 1 + Math.floor(rng() * 2);
			for (let j = -r; j <= r; j++) for (let i = -r; i <= r; i++) {
				if (i * i + j * j > r * r || cx + i < 0 || cy + j < 0 || cx + i >= w || cy + j >= h) continue;
				gp(cx + i, cy + j, i === 0 && j === 0 ? GLOW[1] : GLOW[3]);
			}
		}
	} else if ((mat === 'flesh' || mat === 'bark' || mat === 'crest' || mat === 'thorn') && side && w >= 2 && h >= 4 && rng() < 0.7) {
		// a fissure wandering along the charred mass: dark crack on the surface, the light inside it
		let i = Math.floor(rng() * w);
		for (let j = 0; j < h; j++) { if (rng() < 0.85) { px(i, j, '#070906'); gp(i, j, rng() < 0.25 ? GLOW[1] : GLOW[2]); } i = clamp(i + Math.floor(rng() * 3) - 1, 0, w - 1); }
	} else if (mat === 'puff' || mat === 'puffdark' || mat === 'core') {
		// smoke volume: alpha 128 in the mask (the shader's soft-volume mode), teal-green
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const dx = (i + 0.5) / w - 0.5, dy = (j + 0.5) / h - 0.5, r2 = (dx * dx + dy * dy) * 4;
			const k = Math.max(0, 1 - r2) * (0.75 + 0.25 * vnoise((x + i) * 0.4, (y + j) * 0.4));
			if (k < 0.05) continue;
			const base = mat === 'core' ? [150, 215, 85] : mat === 'puff' ? [62, 92, 70] : [24, 40, 30];
			glow.globalAlpha = 0.5;
			glow.fillStyle = `rgb(${base.map(v => Math.round(v * k)).join(',')})`;
			glow.fillRect(x + i, y + j, 1, 1);
			glow.globalAlpha = 1;
		}
	}
}

if (DP_MODE === 'paint') {
	seed = 7 + (Project.name || '').length;
	const { W, H, faces } = layout();
	const mk = () => { const cv = document.createElement('canvas'); cv.width = W; cv.height = H; return cv; };
	const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), glow = gv.getContext('2d');
	for (const f of faces) paintFace(ctx, glow, f);
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: Project.name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	new Texture({ name: Project.name + '_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
	for (const c of Cube.all) for (const d of DIRS) c.faces[d].texture = tex.uuid;
	Canvas.updateAll();
	return W + 'x' + H;
}
if (DP_MODE === 'save') {
	const name = Project.name;
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + name + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\' + name + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	const solid = Texture.all.find(t => !t.name.includes('_glow')), gl = Texture.all.find(t => t.name.includes('_glow'));
	Blockbench.writeFile(ASSETS + 'textures\\entity\\' + name + '.png', { content: solid.getDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\' + name + '_glow.png', { content: gl.getDataURL(), savetype: 'image' });
	Blockbench.writeFile(ROOT + 'blockbench\\' + name + '.bbmodel', { content: Codecs.project.compile() });
	Project.saved = true;
	return 'saved ' + name;
}
