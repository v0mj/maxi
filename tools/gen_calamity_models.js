// The Fate path's calamity objects (plan docs/superpowers/plans/2026-12-03-fate-calamity.md, models table): a tiny plane,
// a meteor, a shipping container, a nail, an icicle, a glass shard, an iron beam, a boulder, a tree trunk, a cog, a leaf, a
// water wave, a tornado funnel and a heart. Built, painted, animated and exported in Blockbench from cubes. Run through the
// Blockbench MCP eval_code (Blockbench.read this file, run it as an AsyncFunction); CAL_ONLY = ['plane', ...] limits the run.
//
// Each model: geo/calamity_<m>.geo.json, animations/calamity_<m>.animation.json (clip idle, the heart also burst),
// textures/entity/calamity_<m>.png, blockbench/calamity/<m>.bbmodel. Units 1/16 block, y up, front (travel direction) = -z.
// Every model is centred on its origin, except the trunk, which stands on it (its base is the pivot it falls over).
// Paint: a 64x64 atlas of 8x8 tiles per model; a cube's kind (its name before the first '_') picks its tile.
// Blockbench canvases only, no raw PNG writing.
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const r3 = v => Math.round(v * 1000) / 1000;
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }

let G = {}, n = 0, seen = new Set();
function grp(name, origin, parent) {
	const g = new Group({ name, origin: origin.map(r3), rotation: [0, 0, 0] });
	g.addTo(parent || undefined);
	g.init();
	G[name] = g;
	return g;
}
/** A box from its centre and size, turned by rot (degrees, about its centre). kind picks the tile. */
function box(g, kind, c, size, rot) {
	const cube = new Cube({ name: kind + '_' + (n++), from: [0, 1, 2].map(i => r3(c[i] - size[i] / 2)), to: [0, 1, 2].map(i => r3(c[i] + size[i] / 2)),
		origin: c.map(r3), rotation: (rot || [0, 0, 0]).map(r3), box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
function K(a, bone, ch, t, v, interp = 'linear') {
	t = r3(t);
	const id = a.name + '|' + bone + '|' + ch + '|' + t;
	if (seen.has(id)) return;
	seen.add(id);
	a.getBoneAnimator(G[bone]).addKeyframe({ channel: ch, time: t, interpolation: interp, data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }] });
}
const clip = (name, length, loop) => new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 100 }).add(false);
/** A steady spin of `turns` full turns about axis (0 x, 1 y, 2 z) over a loop of L seconds, keyed every 90 degrees. */
function spin(a, bone, axis, L, turns) {
	const steps = Math.abs(turns) * 4;
	for (let i = 0; i <= steps; i++) { const v = [0, 0, 0]; v[axis] = 90 * i * Math.sign(turns); K(a, bone, 'rotation', L * i / steps, v); }
}
function loopKeys(a, bone, ch, L, N, f, interp = 'catmullrom') { for (let i = 0; i <= N; i++) { const t = i * L / N; K(a, bone, ch, t, f(i === N ? 0 : t), interp); } }

// ---------------------------------------------------------------- painting
function put(ctx, x, y, col) { ctx.fillStyle = col; ctx.fillRect(x, y, 1, 1); }
/** tiles: kind -> painter(ctx, x0, y0, r) drawing an 8x8 tile; faces: optional kind -> {face: kind} overrides. */
function paint(name, tiles, faces = {}) {
	const W = 64, cv = document.createElement('canvas');
	cv.width = cv.height = W;
	const ctx = cv.getContext('2d'), r = rng(name.length * 97 + 3), at = {};
	Object.keys(tiles).forEach((k, i) => { at[k] = [(i % 8) * 8, Math.floor(i / 8) * 8]; tiles[k](ctx, at[k][0], at[k][1], r); });
	Project.texture_width = W; Project.texture_height = W;
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: 'calamity_' + name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	for (const c of Cube.all) {
		const kind = c.name.split('_')[0];
		for (const d of ['north', 'south', 'east', 'west', 'up', 'down']) {
			const k = (faces[kind] && faces[kind][d]) || kind, p = at[k] || at[Object.keys(tiles)[0]];
			c.faces[d].uv = [p[0], p[1], p[0] + 8, p[1] + 8];
			c.faces[d].texture = tex.uuid;
		}
	}
	Canvas.updateAll();
	return tex;
}
/** Random pick from cols with cumulative weights w (one weight fewer than colours). */
const noise = (cols, w = []) => (ctx, x0, y0, r) => {
	for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) { const q = r(); let k = 0; while (k < w.length && q > w[k]) k++; put(ctx, x0 + i, y0 + j, cols[k]); }
};
/** Top-to-bottom shade from light to dark, a little noise. */
const ramp = (cols) => (ctx, x0, y0, r) => {
	for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) { const k = Math.min(cols.length - 1, Math.max(0, Math.floor(j / 8 * cols.length + (r() - 0.5) * 1.2))); put(ctx, x0 + i, y0 + j, cols[k]); }
};

// ---------------------------------------------------------------- the models
const M = {};
M.nail = () => {
	const root = grp('nail', [0, 0, 0]);
	box(root, 'steel', [0, 0, 0], [0.6, 4, 0.6]);
	box(root, 'head', [0, 2.1, 0], [1.6, 0.4, 1.6]);
	box(root, 'steel', [0, -2.3, 0], [0.3, 0.6, 0.3]);
	paint('nail', { steel: noise(['#B8BCC4', '#9AA0A8', '#D8DCE2'], [0.5, 0.85]), head: noise(['#8A9098', '#A8AEB6'], [0.6]) });
	const a = clip('idle', 1, true);
	K(a, 'nail', 'rotation', 0, [0, 0, 0]);
};

M.icicle = () => {
	const root = grp('icicle', [0, 0, 0]);
	box(root, 'ice', [0, 4, 0], [3, 2, 3]);
	box(root, 'ice', [0, 1.5, 0], [2.2, 3, 2.2], [0, 20, 0]);
	box(root, 'ice', [0, -1.5, 0], [1.4, 3, 1.4]);
	box(root, 'tip', [0, -4, 0], [0.7, 2, 0.7], [0, 30, 0]);
	paint('icicle', {
		ice: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, i === 1 ? '#F4FCFF' : r() < 0.3 ? '#A8D8F0' : '#C8E8F8'); },
		tip: noise(['#E8F8FF', '#C0E4F6'], [0.5]),
	});
	const a = clip('idle', 1, true);
	K(a, 'icicle', 'rotation', 0, [0, 0, 0]);
};

M.shard = () => {
	const root = grp('shard', [0, 0, 0]);
	box(root, 'glass', [0, 0.5, 0], [0.3, 3, 2], [0, 0, 8]);
	box(root, 'edge', [0, -1.4, 0.3], [0.3, 1.2, 1], [0, 0, -14]);
	paint('shard', {
		glass: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, (i + j) % 4 === 0 ? '#FFFFFF' : '#CFEFF6'); },
		edge: noise(['#E6FAFF', '#B8E2EC'], [0.5]),
	});
	const a = clip('idle', 1, true);
	spin(a, 'shard', 0, 1, 1);
};

M.leaf = () => {
	const root = grp('leaf', [0, 0, 0]);
	box(root, 'green', [0, 0, 0], [3, 0.3, 2]);
	box(root, 'green', [0, 0, -1.3], [1.6, 0.3, 0.8]);
	box(root, 'stem', [0, 0, 1.4], [0.3, 0.3, 1]);
	paint('leaf', { green: noise(['#5E8E34', '#4E7A2C', '#76A43E'], [0.5, 0.85]), stem: noise(['#4A3820', '#5E4828'], [0.5]) });
	const a = clip('idle', 1, true);
	loopKeys(a, 'leaf', 'rotation', 1, 4, t => [20 * Math.sin(Math.PI * 2 * t), 0, 25 * Math.cos(Math.PI * 2 * t)]);
};


// ---------------------------------------------------------------- shared painters for the detailed models
/** Vertical streaks: base colours with darker runs (rust, water stains). */
const streaks = (cols, streak, p = 0.18) => (ctx, x0, y0, r) => {
	for (let i = 0; i < 8; i++) { const run = r() < p; for (let j = 0; j < 8; j++) put(ctx, x0 + i, y0 + j, run && j > 1 ? streak : cols[Math.floor(r() * cols.length)]); }
};
/** One flat colour with a lighter top row and a darker bottom row (bevelled plates, rims). */
const bevel = (mid, hi, lo) => (ctx, x0, y0) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x0 + i, y0 + j, j === 0 ? hi : j === 7 ? lo : mid); };
const flat = c => (ctx, x0, y0) => { ctx.fillStyle = c; ctx.fillRect(x0, y0, 8, 8); };
/** A ring of n boxes round the z axis (gears, rims): radius, box size [radial, tangential, depth], start angle in degrees. */
function zring(g, kind, rad, count, size, a0 = 0, z = 0) {
	for (let k = 0; k < count; k++) {
		const a = a0 + k * 360 / count, t = a * Math.PI / 180;
		box(g, kind, [Math.cos(t) * rad, Math.sin(t) * rad, z], size, [0, 0, a]);
	}
}

// a little monoplane, 17 px nose to tail: cream fuselage tapering to the tail with a red flash, a red cowling with a chrome
// ring and exhausts, a goggled pilot in the open cockpit, low wings with dihedral, roundels and tip lights, a tail with fin,
// rudder and elevators, a landing gear with wheels, and a spinner with two twisted, tipped blades
M.plane = () => {
	const root = grp('plane', [0, 0, 0]);
	// fuselage, nose (-z) to tail (+z)
	box(root, 'cowl', [0, 0, -6.8], [3.8, 3.8, 1.6]);
	box(root, 'chrome', [0, 0, -7.65], [3.4, 3.4, 0.2]);
	for (const s of [-1, 1]) { box(root, 'dark', [s * 2.05, -0.7, -6.2], [0.5, 0.5, 1.4]); box(root, 'dark', [s * 2.05, 0.2, -6.0], [0.5, 0.5, 1.0]); }
	box(root, 'body', [0, 0, -4.5], [3.6, 3.6, 3]);
	box(root, 'body', [0, 0, -1.5], [3.4, 3.4, 3]);
	box(root, 'body', [0, 0.2, 1.5], [3, 3, 3]);
	box(root, 'body', [0, 0.4, 4.2], [2.4, 2.4, 2.4]);
	box(root, 'body', [0, 0.6, 6.3], [1.8, 1.8, 1.8]);
	box(root, 'red', [0, 0.8, 7.6], [1.2, 1.2, 1]);
	for (const s of [-1, 1]) { box(root, 'red', [s * 1.73, -0.2, -2.6], [0.1, 0.7, 6]); box(root, 'red', [s * 1.53, 0.3, 2.4], [0.1, 0.6, 4.6]); }
	box(root, 'panel', [0, -1.75, -1.5], [3.2, 0.1, 5]);
	// cockpit, windshield, pilot
	box(root, 'dark', [0, 1.75, -0.8], [2.2, 0.15, 2.6]);
	box(root, 'glass', [0, 2.25, -2.35], [2.2, 1.1, 0.25], [-28, 0, 0]);
	box(root, 'skin', [0, 2.35, -0.5], [1.1, 1.1, 1.1]);
	box(root, 'leather', [0, 2.95, -0.45], [1.2, 0.45, 1.25]);
	box(root, 'chrome', [0, 2.5, -1.08], [1.16, 0.32, 0.12]);
	box(root, 'scarf', [0.3, 1.9, 0.3], [0.5, 0.3, 1.8], [10, 15, 0]);
	// wings: centre section, outer panels with dihedral, tips, ailerons, roundels and lights
	box(root, 'wing', [0, -1.2, -3], [10, 0.6, 3.6]);
	for (const s of [-1, 1]) {
		box(root, 'wing', [s * 7.4, -0.95, -3], [5, 0.5, 3.3], [0, 0, -s * 5]);
		box(root, 'wing', [s * 10.2, -0.72, -2.9], [0.9, 0.45, 2.5], [0, 0, -s * 5]);
		box(root, 'wingd', [s * 7.4, -0.93, -1.25], [4.6, 0.52, 0.5], [0, 0, -s * 5]);
		box(root, 'roundel', [s * 7.2, -0.66, -3.1], [2, 0.06, 2], [0, 0, -s * 5]);
		box(root, s < 0 ? 'lightr' : 'lightg', [s * 10.7, -0.68, -3], [0.3, 0.3, 0.6]);
	}
	// tail
	box(root, 'wing', [0, 0.95, 6.9], [7, 0.4, 2]);
	box(root, 'wingd', [0, 0.95, 8.05], [6.4, 0.42, 0.5]);
	box(root, 'red', [0, 2.7, 6.9], [0.4, 3.2, 2], [-12, 0, 0]);
	box(root, 'body', [0, 2.6, 8.15], [0.42, 2.8, 0.7], [-12, 0, 0]);
	box(root, 'mark', [0, 2.6, 6.9], [0.45, 1.2, 1.1], [-12, 0, 0]);
	// landing gear
	for (const s of [-1, 1]) {
		box(root, 'dark', [s * 1.7, -2.6, -4.2], [0.4, 2.4, 0.4], [0, 0, s * 12]);
		box(root, 'tire', [s * 2.05, -3.9, -4.2], [0.6, 1.7, 1.7]);
		box(root, 'chrome', [s * 2.12, -3.9, -4.2], [0.62, 0.6, 0.6]);
	}
	box(root, 'tire', [0, -0.35, 7.7], [0.4, 0.7, 0.7]);
	// propeller: spinner and two twisted blades with painted tips
	const prop = grp('propeller', [0, 0, -8.2], root);
	box(prop, 'cowl', [0, 0, -8.35], [1.5, 1.5, 0.9]);
	box(prop, 'cowl', [0, 0, -8.95], [0.8, 0.8, 0.5]);
	for (const s of [-1, 1]) {
		box(prop, 'blade', [0, s * 2.3, -8.25], [0.75, 3.4, 0.22], [0, s * 16, 0]);
		box(prop, 'tip', [0, s * 4.15, -8.25], [0.77, 0.6, 0.24], [0, s * 16, 0]);
	}
	paint('plane', {
		body: noise(['#F1EAD6', '#E6DEC6', '#FBF6E8'], [0.6, 0.85]),
		red: noise(['#C8302A', '#B02822', '#DA4434'], [0.6, 0.85]),
		cowl: bevel('#B82A24', '#D8463A', '#8A1C18'),
		chrome: bevel('#C8CDD4', '#F0F4F8', '#8A9098'),
		dark: noise(['#3A3A40', '#2A2A2E', '#4A4A50'], [0.5, 0.85]),
		panel: noise(['#D8D0B8', '#C8C0A8'], [0.6]),
		glass: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, (i + j) % 5 === 0 ? '#F0FCFF' : '#8CC4E0'); },
		skin: noise(['#E0B090', '#D4A080'], [0.6]),
		leather: noise(['#6A4228', '#5A361E', '#7A4E30'], [0.5, 0.85]),
		scarf: flat('#F4F4F4'),
		wing: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, i % 4 === 0 ? '#A82420' : r() < 0.2 ? '#D04030' : '#C8302A'); },
		wingd: flat('#9A201C'),
		roundel: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) { const d = Math.hypot(i - 3.5, j - 3.5); put(ctx, x + i, y + j, d < 1.6 ? '#C8302A' : d < 3 ? '#F4F0E4' : d < 4 ? '#2A4A9A' : '#C8302A'); } },
		lightr: flat('#FF4040'), lightg: flat('#40FF60'),
		mark: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, (i === 2 || i === 5 || (j === 3 && i > 1 && i < 6)) && j > 0 && j < 7 ? '#F4F0E4' : '#C8302A'); },
		tire: noise(['#1E1E22', '#2A2A2E'], [0.6]),
		blade: noise(['#8A6A44', '#7A5C38', '#9A7850'], [0.5, 0.85]),
		tip: flat('#F2D040'),
	});
	const a = clip('idle', 0.4, true);
	spin(a, 'propeller', 2, 0.4, -2);
};

// a burning meteor: a lumpy, charred cluster of rock around a glowing core that shows through the gaps, magma veins over
// the crust and a short tail of embers behind it (+z)
M.meteor = () => {
	const root = grp('meteor', [0, 0, 0]);
	const rock = grp('rock', [0, 0, 0], root);
	const r = rng(77);
	box(rock, 'core', [0, 0, 0], [5.6, 5.6, 5.6]);
	for (let k = 0; k < 16; k++) {
		const th = r() * Math.PI * 2, ph = Math.acos(2 * r() - 1), rad = 2.2 + r() * 1.2, s = 2.2 + r() * 2.6;
		const c = [Math.sin(ph) * Math.cos(th) * rad, Math.cos(ph) * rad, Math.sin(ph) * Math.sin(th) * rad];
		box(rock, k % 4 === 0 ? 'crust' : 'char', c, [s, s * (0.7 + r() * 0.5), s * (0.7 + r() * 0.5)], [r() * 90, r() * 90, r() * 90]);
	}
	for (let k = 0; k < 10; k++) {
		const th = r() * Math.PI * 2, ph = Math.acos(2 * r() - 1), rad = 3.6 + r() * 0.5;
		box(rock, 'magma', [Math.sin(ph) * Math.cos(th) * rad, Math.cos(ph) * rad, Math.sin(ph) * Math.sin(th) * rad], [0.35, 2 + r() * 2.2, 0.35], [r() * 180, r() * 180, r() * 180]);
	}
	for (let k = 0; k < 6; k++) box(root, k < 3 ? 'magma' : 'ember', [(r() - 0.5) * 2, (r() - 0.5) * 2, 4.5 + k * 1.3], [1.4 - k * 0.18, 1.4 - k * 0.18, 1.4 - k * 0.18], [r() * 90, r() * 90, 0]);
	paint('meteor', {
		char: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) { const q = r(); put(ctx, x + i, y + j, q < 0.08 ? '#FF7A20' : q < 0.5 ? '#2A2320' : q < 0.85 ? '#3A302A' : '#1A1614'); } },
		crust: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) { const q = r(); put(ctx, x + i, y + j, (i === j || i === 7 - j) && q < 0.7 ? '#FF9A30' : q < 0.6 ? '#4A3C34' : '#5A4A40'); } },
		core: noise(['#FFE080', '#FFC040', '#FFF4C0'], [0.5, 0.85]),
		magma: noise(['#FF8A20', '#FFC040', '#E04818'], [0.5, 0.8]),
		ember: noise(['#C83A10', '#FF6A20'], [0.6]),
	});
	const a = clip('idle', 2, true);
	K(a, 'rock', 'rotation', 0, [0, 0, 0]); K(a, 'rock', 'rotation', 0.5, [90, 45, 0]); K(a, 'rock', 'rotation', 1, [180, 90, 0]);
	K(a, 'rock', 'rotation', 1.5, [270, 135, 0]); K(a, 'rock', 'rotation', 2, [360, 180, 0]);
};

// a 40-foot-style shipping container (2 blocks long, along x): corrugated sides with ribs, a ribbed roof, corner castings,
// rails and posts, double doors with four locking bars, handles, hinges and a data plate at one end, a stencilled logo
M.container = () => {
	const root = grp('container', [0, 0, 0]);
	box(root, 'wall', [0, 0, 0], [31.4, 12.4, 11.4]);
	for (let k = 0; k < 15; k++) for (const s of [-1, 1]) box(root, 'rib', [-14 + k * 2, 0, s * 5.85], [1, 11.2, 0.5]);
	for (let k = 0; k < 12; k++) box(root, 'roofrib', [-13.75 + k * 2.5, 6.3, 0], [1.2, 0.3, 10.8]);
	for (const x of [-15.65, 15.65]) for (const y of [-6.05, 6.05]) for (const z of [-5.65, 5.65]) box(root, 'cast', [x, y, z], [1.3, 1.3, 1.3]);
	for (const y of [-6.1, 6.1]) for (const z of [-5.75, 5.75]) box(root, 'rail', [0, y, z], [30.2, 0.8, 0.8]);
	for (const x of [-15.75, 15.75]) for (const z of [-5.75, 5.75]) box(root, 'rail', [x, 0, z], [0.8, 11, 0.8]);
	for (const x of [-15.75, 15.75]) for (const y of [-6.1, 6.1]) box(root, 'rail', [x, y, 0], [0.8, 0.8, 10.6]);
	// door end (-x)
	for (const s of [-1, 1]) box(root, 'door', [-15.8, 0, s * 2.7], [0.3, 11, 5.2]);
	for (const z of [-4.2, -1.2, 1.2, 4.2]) {
		box(root, 'bar', [-16.15, 0, z], [0.3, 11.2, 0.35]);
		box(root, 'handle', [-16.35, -1.6, z + (z < 0 ? 0.45 : -0.45)], [0.25, 0.35, 1.1]);
		for (const y of [-5.2, 5.2]) box(root, 'cast', [-16.2, y, z], [0.4, 0.6, 0.6]);
	}
	for (const s of [-1, 1]) for (const y of [-3.5, 0, 3.5]) box(root, 'bar', [-16.05, y, s * 5.3], [0.3, 0.8, 0.5]);
	box(root, 'label', [-16.0, 3.6, -3.3], [0.1, 1.8, 2.2]);
	// back end (+x): plain corrugated
	for (let k = 0; k < 6; k++) box(root, 'rib', [15.85, 0, -4.4 + k * 1.76], [0.3, 11, 0.7]);
	// stencilled logo on both long sides
	for (const s of [-1, 1]) box(root, 'logo', [-1, 1.5, s * 6.15], [12, 3.4, 0.06]);
	box(root, 'logo2', [10, -3.5, 6.15], [4, 1.6, 0.06]);
	paint('container', {
		wall: streaks(['#B04530', '#A8402C', '#B84C34'], '#7A2C1E'),
		rib: streaks(['#C04E36', '#B84A32'], '#86321F', 0.12),
		roofrib: noise(['#A03C2A', '#943626', '#B04530'], [0.5, 0.85]),
		cast: noise(['#3A3A3E', '#2E2E32'], [0.6]),
		rail: streaks(['#9A3828', '#8E3424'], '#5E2216', 0.25),
		door: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, j === 0 || j === 7 ? '#86321F' : r() < 0.15 ? '#9A3828' : '#B4482E'); },
		bar: bevel('#5E5E64', '#7E7E84', '#3E3E44'),
		handle: flat('#2E2E32'),
		label: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, j % 2 === 1 && i > 0 && i < 7 ? '#4A4A4A' : '#D8D4C8'); },
		logo: (ctx, x, y) => { const L = ['.##.#..#', '#...##.#', '#...#.##', '.##.#..#']; for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, j >= 2 && j < 6 && L[j - 2][i] === '#' ? '#F0ECE0' : '#B04530'); },
		logo2: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, j >= 3 && j < 5 && i % 2 === 0 ? '#F0ECE0' : '#B04530'); },
	});
	const a = clip('idle', 1, true);
	K(a, 'container', 'rotation', 0, [0, 0, 0]);
};

// a steel I-beam from a construction site, 2 blocks long (along x): flanges with rivet rows, a bolted splice plate, rust
// patches, a hazard band, and a snapped crane chain still hanging from it
M.beam = () => {
	const root = grp('beam', [0, 0, 0]);
	box(root, 'web', [0, 0, 0], [32, 6, 1]);
	for (const y of [-3.5, 3.5]) box(root, 'flange', [0, y, 0], [32, 1, 5.4]);
	for (const s of [-1, 1]) {
		box(root, 'plate', [4, 0, s * 0.68], [5, 5, 0.35]);
		for (const px of [2.4, 4, 5.6]) for (const py of [-1.5, 0, 1.5]) box(root, 'bolt', [px, py, s * 0.95], [0.5, 0.5, 0.25]);
		for (let k = 0; k < 10; k++) for (const y of [-4.05, 4.05]) box(root, 'bolt', [-14 + k * 3.1, y, s * 1.9], [0.5, 0.15, 0.5]);
	}
	for (const [x, y, z, w] of [[-8, 3.5, 2.71, 4], [9, -3.5, -2.71, 3], [12, 3.5, -2.71, 2.5]]) box(root, 'rust', [x, y, z], [w, 1.02, 0.05]);
	box(root, 'rust', [-3, -1, 0.52], [3, 2.5, 0.05]);
	box(root, 'hazard', [-12.5, 0, 0], [2, 6.05, 1.06]);
	for (let k = 0; k < 6; k++) box(root, 'chain', [-6, 4.6 + k * 1.15, 0], [0.35, 1.4, 1], [0, k % 2 ? 90 : 0, 0]);
	box(root, 'chain', [-6, 11.6, 0.3], [0.35, 1.1, 1], [30, 0, 20]);
	paint('beam', {
		web: noise(['#5E6268', '#6A6E74', '#52565C', '#7A4A2A'], [0.45, 0.8, 0.95]),
		flange: bevel('#686C72', '#8A8E94', '#4A4E54'),
		plate: noise(['#74787E', '#62666C'], [0.6]),
		bolt: flat('#3A3A40'),
		rust: noise(['#8A4A22', '#A85E2A', '#6E3A1A'], [0.4, 0.8]),
		hazard: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, Math.floor((i + j) / 2) % 2 ? '#1E1E1E' : '#F2C230'); },
		chain: bevel('#4A4A50', '#6A6A70', '#2E2E34'),
	});
	const a = clip('idle', 1, true);
	K(a, 'beam', 'rotation', 0, [0, 0, 0]);
};

// a weathered boulder: a cluster of turned stone blocks with darker cracks, moss and lichen on top, pebbles stuck to it
M.boulder = () => {
	const root = grp('boulder', [0, 0, 0]);
	const rock = grp('rock', [0, 0, 0], root);
	const r = rng(23);
	box(rock, 'stone', [0, 0, 0], [9, 8, 9]);
	for (let k = 0; k < 11; k++) {
		const th = r() * Math.PI * 2, ph = Math.acos(2 * r() - 1), rad = 2.6 + r() * 1.4, s = 4 + r() * 3;
		box(rock, k % 3 === 0 ? 'stoned' : 'stone', [Math.sin(ph) * Math.cos(th) * rad, Math.cos(ph) * rad * 0.8, Math.sin(ph) * Math.sin(th) * rad], [s, s * (0.6 + r() * 0.4), s * (0.7 + r() * 0.4)], [r() * 50, r() * 90, r() * 50]);
	}
	for (let k = 0; k < 5; k++) box(rock, 'crack', [(r() - 0.5) * 8, (r() - 0.5) * 6, (r() - 0.5) * 8], [0.3, 3 + r() * 3, 0.3], [r() * 90, r() * 90, r() * 90]);
	box(rock, 'moss', [0.4, 5, 0.5], [6, 1.2, 5.4], [0, 20, 6]);
	box(rock, 'moss', [-2.6, 4.2, 2.4], [3, 1, 3], [0, -10, -12]);
	box(rock, 'lichen', [3.2, 3.6, -2.2], [2, 0.3, 1.6], [0, 30, -20]);
	box(rock, 'lichen', [-3.6, 0.5, -3.4], [1.5, 1.8, 0.3], [0, 40, 0]);
	for (let k = 0; k < 6; k++) { const s = 0.8 + r() * 0.8; box(rock, 'stoned', [(r() - 0.5) * 10, (r() - 0.5) * 7, (r() - 0.5) * 10], [s, s, s], [r() * 90, r() * 90, 0]); }
	paint('boulder', {
		stone: noise(['#8A8A88', '#7A7A7C', '#9E9C98', '#6A6A70'], [0.4, 0.7, 0.9]),
		stoned: noise(['#6A6A6E', '#5A5A60', '#7A7A7C'], [0.5, 0.85]),
		crack: flat('#3A3A40'),
		moss: noise(['#5E7A3A', '#4A6630', '#728E44', '#3E5A26'], [0.4, 0.7, 0.9]),
		lichen: noise(['#C8C070', '#B0A860', '#D8D490'], [0.5, 0.8]),
	});
	const a = clip('idle', 2, true);
	K(a, 'rock', 'rotation', 0, [0, 0, 0]); K(a, 'rock', 'rotation', 1, [180, 0, 90]); K(a, 'rock', 'rotation', 2, [360, 0, 180]);
};

// a real tree, standing on its origin (the pivot it falls over): flaring roots, a tapering, slightly crooked trunk with knots,
// four branches, and a crown of overlapping leaf clusters with dark undersides and light tufts
M.trunk = () => {
	const root = grp('trunk', [0, 0, 0]);
	for (const [a, l] of [[20, 5], [110, 4.4], [200, 5.2], [290, 4.6]]) {
		const t = a * Math.PI / 180;
		box(root, 'bark', [Math.cos(t) * 3.4, 0.8, Math.sin(t) * 3.4], [l, 1.6, 2.2], [0, -a, 14]);
	}
	box(root, 'bark', [0, 4, 0], [6.6, 8, 6.6]);
	box(root, 'bark', [0.2, 12, 0], [6.1, 8, 6.1], [0, 6, 0]);
	box(root, 'bark', [0.5, 20, 0.1], [5.6, 8, 5.6], [0, -4, 0]);
	box(root, 'bark', [0.8, 28, 0.2], [5, 8, 5], [0, 3, 0]);
	box(root, 'bark', [1, 35, 0.3], [4.4, 6, 4.4]);
	for (const [x, y, z] of [[3.3, 9, 1], [-2.9, 17, -1.5], [2, 24, -2.8]]) box(root, 'knot', [x, y, z], [1.2, 1.4, 1.2]);
	box(root, 'bark', [5.4, 30, 0], [2.2, 8, 2.2], [0, 0, -52]);
	box(root, 'bark', [-4.8, 32.5, 1], [2, 8, 2], [12, 0, 46]);
	box(root, 'bark', [1, 33, -5], [2, 7, 2], [45, 0, 0]);
	box(root, 'bark', [0.6, 36, 4.6], [1.8, 6, 1.8], [-40, 0, 0]);
	for (const [c, s] of [[[1, 42.5, 0], [16, 8, 16]], [[8.5, 37.5, 1], [10, 7, 10]], [[-8, 39, 2], [10, 7, 10]], [[1, 39.5, -8.5], [10, 6, 9]], [[1.5, 40, 8.5], [9, 6, 10]], [[0.5, 47.5, 0.5], [10, 5, 10]], [[5, 45, -4], [7, 5, 7]], [[-4, 45.5, 4], [7, 5, 7]]])
		box(root, 'leaf', c, s, [0, (c[0] * 7) % 30, 0]);
	box(root, 'leafd', [1, 37.8, 0], [15, 1, 15]);
	const r = rng(9);
	for (let k = 0; k < 12; k++) { const t = r() * Math.PI * 2, rad = 6 + r() * 4; box(root, 'leafl', [1 + Math.cos(t) * rad, 39 + r() * 9, Math.sin(t) * rad], [2.4, 2.4, 2.4], [0, r() * 90, 0]); }
	paint('trunk', {
		bark: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, i % 3 === 0 ? '#3E2E1A' : r() < 0.3 ? '#5A4426' : '#6A5230'); },
		ring: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) { const d = Math.max(Math.abs(i - 3.5), Math.abs(j - 3.5)); put(ctx, x + i, y + j, d > 3 ? '#5A4426' : Math.floor(d) % 2 ? '#B89060' : '#9E7848'); } },
		knot: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) { const d = Math.hypot(i - 3.5, j - 3.5); put(ctx, x + i, y + j, d < 1.5 ? '#2A1E10' : d < 3 ? '#4A3820' : '#6A5230'); } },
		leaf: noise(['#4E7A2C', '#3E6624', '#5E8E34', '#2E5018'], [0.4, 0.7, 0.9]),
		leafd: noise(['#2E5018', '#264414'], [0.6]),
		leafl: noise(['#6E9E3C', '#82B048', '#5E8E34'], [0.5, 0.8]),
	}, { bark: { up: 'ring', down: 'ring' } });
	const a = clip('idle', 1, true);
	K(a, 'trunk', 'rotation', 0, [0, 0, 0]);
};

// an iron cog wheel turning about its axle (z): a rim of 12 segments with 12 teeth, a bevelled front ring, four spokes,
// a hub with an axle stub, a brass key and four bolts
M.gear = () => {
	const root = grp('gear', [0, 0, 0]);
	const cog = grp('cog', [0, 0, 0], root);
	zring(cog, 'iron', 4.6, 12, [1.5, 2.6, 2], 0);
	zring(cog, 'tooth', 6, 12, [1.5, 1.4, 1.8], 15);
	zring(cog, 'ironl', 4.6, 12, [1, 2.4, 0.1], 0, -1.02);
	zring(cog, 'iron', 2.4, 4, [3.4, 1.2, 1.4], 45);
	box(cog, 'hub', [0, 0, 0], [2.8, 2.8, 2.6]);
	box(cog, 'hub', [0, 0, 0], [2.6, 2.6, 2.5], [0, 0, 45]);
	box(cog, 'dark', [0, 0, 0], [1, 1, 4]);
	box(cog, 'brass', [0, 0.62, -1.6], [0.4, 0.3, 1]);
	zring(cog, 'brass', 1.6, 4, [0.4, 0.4, 0.3], 0, -1.35);
	paint('gear', {
		iron: noise(['#7E8288', '#6A6E74', '#92969C'], [0.5, 0.85]),
		ironl: flat('#A8ACB2'),
		tooth: bevel('#6E7278', '#8E9298', '#52565C'),
		hub: noise(['#3E3E44', '#4A4A50'], [0.6]),
		dark: flat('#1E1E22'),
		brass: bevel('#C8A048', '#E8C870', '#9A7830'),
	});
	const a = clip('idle', 1, true);
	spin(a, 'cog', 2, 1, 1);
};

// an anatomical voxel heart: ventricles narrowing to the apex with coronary arteries and fat over them (bone low), the right
// atrium with the vena cava (lobe_l), the left atrium with the arching aorta, its three branches and the pulmonary trunk
// (lobe_r); it beats, and can burst apart
M.heart = () => {
	const root = grp('heart', [0, 0, 0]);
	const lobeL = grp('lobe_l', [-1.8, 1.8, 0], root), lobeR = grp('lobe_r', [1.8, 1.8, 0], root), low = grp('low', [0, -1.2, 0], root);
	box(low, 'muscle', [0, 0, 0], [6.2, 3, 4.6]);
	box(low, 'muscle', [0.3, -2, 0.2], [5.2, 2, 4.1], [0, 0, -8]);
	box(low, 'muscled', [0.6, -3.6, 0.3], [3.8, 1.8, 3.3], [0, 0, -14]);
	box(low, 'muscled', [0.9, -4.8, 0.4], [1.9, 1.2, 2], [0, 0, -20]);
	box(low, 'artery', [-0.5, -1.2, -2.33], [0.35, 4.4, 0.1], [0, 0, 16]);
	box(low, 'artery', [1.6, -0.6, -2.33], [0.3, 2.6, 0.1], [0, 0, -28]);
	box(low, 'artery', [-2.2, 0.2, -1.4], [0.1, 2.4, 0.3], [0, 0, 10]);
	box(low, 'fat', [-0.2, 1.4, -2.35], [3, 0.6, 0.12]);
	box(low, 'fat', [2.4, 0.8, -1.8], [0.9, 0.9, 0.9]);
	box(lobeL, 'atrium', [-2.1, 2.1, 0.4], [3.2, 2.6, 3.4]);
	box(lobeL, 'atrium', [-3.3, 1.6, -1.6], [1.6, 1.4, 1.2], [0, 20, 0]);
	box(lobeL, 'vein', [-2.4, 4.3, 0.9], [1.5, 3, 1.5]);
	box(lobeL, 'vein', [-2.6, -0.4, 1.9], [1.3, 1.6, 1.3]);
	box(lobeL, 'hi', [-1.6, 2.9, -1.2], [1.2, 0.8, 0.6]);
	box(lobeR, 'atrium', [2.1, 2.1, 0.7], [3, 2.4, 3.2]);
	box(lobeR, 'aorta', [0.6, 4, 0], [1.7, 3, 1.7]);
	box(lobeR, 'aorta', [1.5, 5.9, 0.3], [1.7, 1.6, 1.7], [0, 0, -32]);
	box(lobeR, 'aorta', [2.7, 6.3, 0.6], [1.7, 1.5, 1.7]);
	box(lobeR, 'aorta', [3.8, 5.6, 0.9], [1.6, 1.7, 1.6], [0, 0, 32]);
	box(lobeR, 'aorta', [4.1, 3.6, 1.2], [1.5, 3, 1.5]);
	for (let k = 0; k < 3; k++) box(lobeR, 'aorta', [1.3 + k * 1.1, 7.6, 0.4 + k * 0.2], [0.6, 1.5, 0.6], [0, 0, (k - 1) * 12]);
	box(lobeR, 'pulm', [-0.5, 3.7, -1.1], [1.5, 2.6, 1.5], [0, 0, 16]);
	box(lobeR, 'pulm', [-1.4, 4.8, -0.9], [2.2, 0.9, 0.9]);
	box(lobeR, 'pulm', [0.6, 4.9, -1.2], [1.8, 0.8, 0.8], [0, 0, -20]);
	paint('heart', {
		muscle: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, (i + j * 3) % 7 === 0 ? '#D84050' : r() < 0.35 ? '#9A1622' : '#B81E2A'); },
		muscled: noise(['#8E1420', '#A41A26', '#7A101A'], [0.5, 0.85]),
		atrium: noise(['#9A1A2A', '#8A1422', '#B02232'], [0.5, 0.85]),
		artery: flat('#6A0A14'),
		fat: noise(['#E8D090', '#D8C078'], [0.6]),
		vein: bevel('#3A4E9A', '#5A6EBA', '#283A7A'),
		aorta: bevel('#D04858', '#E8707A', '#A83040'),
		pulm: bevel('#6A3E8E', '#8A5EAE', '#4E2A6E'),
		hi: flat('#F07078'),
	});
	const a = clip('idle', 0.8, true);
	[[0, 1], [0.1, 1.18], [0.2, 1], [0.3, 1.1], [0.42, 1], [0.8, 1]].forEach(([t, s]) => K(a, 'heart', 'scale', t, [s, s, s]));
	const b = clip('burst', 0.6, false);
	for (const [bone, d] of [['lobe_l', [-4, 3, 0]], ['lobe_r', [4, 3, 0]], ['low', [0, -4, 1]]]) {
		K(b, bone, 'position', 0, [0, 0, 0]); K(b, bone, 'position', 0.15, [d[0] * 0.3, d[1] * 0.3, d[2] * 0.3]); K(b, bone, 'position', 0.6, d);
		K(b, bone, 'scale', 0, [1, 1, 1]); K(b, bone, 'scale', 0.35, [0.8, 0.8, 0.8]); K(b, bone, 'scale', 0.6, [0, 0, 0]);
		K(b, bone, 'rotation', 0, [0, 0, 0]); K(b, bone, 'rotation', 0.6, [d[1] * 10, 0, -d[0] * 10]);
	}
	K(b, 'heart', 'scale', 0, [1.25, 1.25, 1.25]); K(b, 'heart', 'scale', 0.1, [1, 1, 1]);
};

// a breaking wave 3 blocks wide rushing forward (-z): a deep back, banded water leaning forward, a curling crest that forms a
// dark barrel, a foaming lip with spray, and flotsam (a plank, a log) tumbling in it. Built in four uneven sections across.
M.wave = () => {
	const root = grp('wave', [0, 0, 0]);
	const body = grp('body', [0, -12, 0], root), crest = grp('crest', [0, 6, -3], root), foam = grp('foam', [0, 10, -4], root);
	const r = rng(41);
	for (let q = 0; q < 4; q++) {
		const x = -18 + q * 12, dz = (r() - 0.5) * 1.6, dy = (r() - 0.5) * 1.2;
		box(body, 'deep', [x, -10 + dy * 0.3, 4 + dz], [12.2, 4, 14]);
		box(body, 'deep', [x, -3 + dy, 6.5 + dz], [12.2, 10, 3], [24, 0, 0]);
		box(body, 'water1', [x, -6.5 + dy, 2.5 + dz], [12.2, 4, 11], [-6, 0, 0]);
		box(body, 'water2', [x, -2.5 + dy, 0.5 + dz], [12.2, 4, 9], [-12, 0, 0]);
		box(body, 'water3', [x, 1.5 + dy, -1.2 + dz], [12.2, 4, 7.5], [-20, 0, 0]);
		box(crest, 'barrel', [x, 2.6 + dy, -5.4 + dz], [12, 4, 3]);
		box(crest, 'light', [x, 5.5 + dy, -3.2 + dz], [12.2, 3, 6], [-35, 0, 0]);
		box(crest, 'light', [x, 7.6 + dy, -5.6 + dz], [12.2, 2.6, 4.6], [-70, 0, 0]);
		box(crest, 'lightw', [x, 7.4 + dy, -8.4 + dz], [12.2, 2.2, 3.6], [-115, 0, 0]);
		box(crest, 'lightw', [x, 5.6 + dy, -9.6 + dz], [12.2, 2, 2.2], [-150, 0, 0]);
	}
	for (let k = 0; k < 22; k++) box(foam, 'foam', [-23 + k * 2.2 + r(), 9.5 + r() * 2, -5.5 - r() * 4.5], [1.8 + r() * 1.8, 1 + r(), 1.8 + r() * 1.8], [0, r() * 40, 0]);
	for (let k = 0; k < 14; k++) { const s = 0.5 + r() * 0.6; box(foam, 'spray', [-23 + r() * 46, 12 + r() * 5, -6 - r() * 6], [s, s, s]); }
	box(crest, 'plank', [-11, 6.5, -4.5], [6, 0.6, 1.3], [20, 30, 12]);
	box(body, 'log', [13, -1, -0.5], [1.7, 1.7, 6], [10, 70, 0]);
	paint('wave', {
		deep: noise(['#1A4682', '#163C72', '#20529A'], [0.5, 0.8]),
		water1: ramp(['#3A7AC0', '#2E6CB2', '#2460A6', '#1E5296']),
		water2: ramp(['#4C8CD0', '#3E7EC4', '#2E6CB2', '#2460A6']),
		water3: ramp(['#6AA6E2', '#5A9AD8', '#4C8CD0', '#3E7EC4']),
		barrel: noise(['#123462', '#0E2C56', '#16407A'], [0.5, 0.8]),
		light: ramp(['#BCE0FC', '#8CC2F0', '#6AA6E2', '#5A9AD8']),
		lightw: ramp(['#F4FAFF', '#D8ECFC', '#B0D6F6', '#8CC2F0']),
		foam: noise(['#FFFFFF', '#EAF4FC', '#D4E8F8'], [0.5, 0.85]),
		spray: flat('#E8F4FF'),
		plank: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, j % 4 === 0 ? '#6A4A28' : '#9A7444'); },
		log: noise(['#5A4426', '#6A5230', '#3E2E1A'], [0.5, 0.85]),
	});
	const a = clip('idle', 1, true);
	loopKeys(a, 'crest', 'position', 1, 4, t => [0, 0.6 * Math.sin(Math.PI * 2 * t), -0.6 * Math.cos(Math.PI * 2 * t)]);
	loopKeys(a, 'foam', 'position', 1, 4, t => [0.8 * Math.sin(Math.PI * 2 * t), 0.5 * Math.cos(Math.PI * 2 * t), 0]);
	loopKeys(a, 'body', 'scale', 1, 4, t => [1, 1 + 0.03 * Math.sin(Math.PI * 2 * t), 1]);
};

// a tornado: ten spiralling bands of wind streaks (bones ring_0..ring_9, a thin rope at the ground flaring into a wide
// funnel), each band an outer shell of thin slanted slabs and an inner, darker shell turning the other way (bones in_0..),
// the slab texture streaky with see-through gaps so the funnel reads as moving air, not stacked stone; a dark core, a wide
// storm cloud on top (bone cloud), a dust skirt at the ground (bone skirt) and debris on two orbits (debris_a, debris_b)
M.tornado = () => {
	const root = grp('tornado', [0, -20, 0]);
	const r = rng(5), N = 10;
	const radius = i => 1.4 + 14.5 * Math.pow(i / (N - 1), 1.9), yOf = i => -20 + i * 3.9;
	for (let i = 0; i < N; i++) {
		const rad = radius(i), y = yOf(i), sway = [0, y, 0];
		const ring = grp('ring_' + i, sway, root), inner = grp('in_' + i, sway, ring);
		const shell = (g, rr, count, kinds, a0, tilt) => {
			const w = 2 * Math.PI * rr / count * 1.25;
			for (let s = 0; s < count; s++) {
				const a = a0 + s * 360 / count, t = a * Math.PI / 180;
				box(g, kinds[(s + i) % kinds.length], [Math.sin(t) * rr, y + s / count * 2.2 - 1.1, Math.cos(t) * rr], [w, 3.6, 0.5], [0, a, tilt]);
			}
		};
		shell(ring, rad, 8 + i, ['windl', 'wind', 'wind', 'windd'], i * 23, i % 2 ? 14 : 10);
		if (rad > 2.2) shell(inner, rad * 0.62, 6 + Math.floor(i / 2), ['windd', 'wind'], i * 23 + 20, -12);
		box(ring, 'core', [0, y, 0], [Math.max(0.8, rad * 0.35), 4.2, Math.max(0.8, rad * 0.35)], [0, i * 25, 0]);
	}
	// the storm cloud: a wide, flat, lumpy disc, dark below
	const cloud = grp('cloud', [0, 18, 0], root);
	box(cloud, 'cloudd', [0, 16.8, 0], [13, 1.2, 13], [0, 22, 0]);
	for (let s = 0; s < 22; s++) {
		const t = (s * 137.5) * Math.PI / 180, rr = 6 + (s / 22) * 15 + r() * 2, y = 17.2 + r() * 2.2 + (s < 8 ? 0.8 : 0) - rr * 0.06;
		const w = 7 + r() * 4;
		box(cloud, s % 4 === 0 ? 'cloudl' : s % 3 ? 'cloud' : 'cloudd', [Math.sin(t) * rr, y, Math.cos(t) * rr], [w, 1.6 + r() * 1.6, w * (0.7 + r() * 0.4)], [0, s * 37 + r() * 30, 0]);
	}
	// dust kicked up at the foot
	const skirt = grp('skirt', [0, -20, 0], root);
	for (let s = 0; s < 10; s++) {
		const t = s / 10 * Math.PI * 2, rr = 3 + r() * 3.5;
		box(skirt, s % 2 ? 'puff' : 'puffd', [Math.sin(t) * rr, -20.5 + r() * 1.5, Math.cos(t) * rr], [3 + r() * 2, 2 + r() * 1.5, 3 + r() * 2], [0, s * 36, 0]);
	}
	// debris on two orbits: planks, a fence post, rocks, leaf clumps, hay
	const deb = [['debris_a', 5, -8], ['debris_b', 10, 4]];
	for (const [name, rr, y] of deb) {
		const g = grp(name, [0, y, 0], root);
		for (let s = 0; s < 6; s++) {
			const t = (s * 60 + rr * 7) * Math.PI / 180, k = ['plank', 'rock', 'leafd', 'post', 'rock', 'hay'][s];
			const size = k === 'plank' ? [4, 0.6, 1.2] : k === 'post' ? [0.8, 3.5, 0.8] : k === 'hay' ? [1.8, 1.8, 1.8] : [1.2 + r(), 1.2 + r(), 1.2 + r()];
			box(g, k, [Math.sin(t) * (rr + r() * 2), y + (r() - 0.5) * 5, Math.cos(t) * (rr + r() * 2)], size, [r() * 70, r() * 90, r() * 70]);
		}
	}
	/** Wind streaks: horizontal runs of dust, broken by see-through gaps (the cutout render type drops them). */
	const wind = (cols, gap) => (ctx, x0, y0, r) => {
		for (let j = 0; j < 8; j++) {
			const c = cols[Math.floor(r() * cols.length)];
			for (let i = 0; i < 8; i++) if (r() > gap * (j % 3 === 2 ? 2.2 : 1)) put(ctx, x0 + i, y0 + j, r() < 0.2 ? cols[0] : c);
		}
	};
	paint('tornado', {
		wind: wind(['#C4BAA2', '#A89E88', '#948A76'], 0.18),
		windl: wind(['#E0D8C6', '#CCC2AC', '#B4AA94'], 0.22),
		windd: wind(['#7E7666', '#6A6456', '#8A8270'], 0.14),
		core: noise(['#3E3A34', '#48443C', '#34302A'], [0.5, 0.85]),
		cloud: noise(['#6C707A', '#666A74', '#72767F'], [0.5, 0.85]),
		cloudl: noise(['#848892', '#7E828C', '#8A8E98'], [0.5, 0.85]),
		cloudd: noise(['#4A4C56', '#46484F', '#4E505A'], [0.5, 0.85]),
		puff: wind(['#B8AA8C', '#A49678'], 0.25),
		puffd: wind(['#8E8068', '#7C705A'], 0.2),
		plank: (ctx, x, y) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, j % 4 === 0 ? '#6A4A28' : '#9A7444'); },
		post: noise(['#5E4426', '#6E5230'], [0.5]),
		rock: noise(['#7A7A7C', '#6A6A6E', '#8A8A8C'], [0.5, 0.85]),
		leafd: noise(['#3E6624', '#4E7A2C', '#2E5018'], [0.5, 0.85]),
		hay: (ctx, x, y, r) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x + i, y + j, j % 3 === 0 ? '#8A6A1E' : r() < 0.5 ? '#C8A43A' : '#B4922E'); },
	}, { cloudd: { up: 'cloud' }, cloud: { down: 'cloudd' }, cloudl: { down: 'cloud' } });
	const L = 2, a = clip('idle', L, true);
	for (let i = 0; i < N; i++) {
		spin(a, 'ring_' + i, 1, L, i < 4 ? 4 : i < 7 ? 3 : 2);
		if (G['in_' + i].children.length) spin(a, 'in_' + i, 1, L, -5);
		// the funnel snakes: each band drifts on a circle, the higher the wider, a little behind the one below
		loopKeys(a, 'ring_' + i, 'position', L, 8, t => { const q = Math.PI * 2 * t / L - i * 0.45, d = 0.12 * i; return [d * Math.sin(q), 0, d * Math.cos(q)]; });
	}
	spin(a, 'cloud', 1, L, 1);
	spin(a, 'skirt', 1, L, 5);
	spin(a, 'debris_a', 1, L, 3);
	spin(a, 'debris_b', 1, L, 2);
};

// ---------------------------------------------------------------- run
const only = typeof CAL_ONLY !== 'undefined' ? CAL_ONLY : Object.keys(M);
const out = {};
for (const m of only) {
	const NAME = 'calamity_' + m;
	const old = ModelProject.all.find(p => p.name === NAME);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = NAME; Project.model_identifier = NAME; Project.geometry_name = NAME;
	Project.box_uv = false;
	G = {}; n = 0; seen = new Set();
	M[m]();
	const geo = Codecs.bedrock.compile(), geoText = typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t');
	Blockbench.writeFile(ASSETS + 'geo\\' + NAME + '.geo.json', { content: geoText });
	Blockbench.writeFile(ASSETS + 'animations\\' + NAME + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\' + NAME + '.png', { content: Texture.all[0].getDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\calamity\\' + m + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
	const clips = Animation.all.map(a => a.name);
	if (!clips.includes('idle')) throw new Error(m + ': no idle clip');
	out[m] = 'bones ' + Group.all.length + ' cubes ' + Cube.all.length + ' clips ' + clips.join(',');
}
return out;
