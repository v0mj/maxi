// The Fate path's calamity objects (plan docs/superpowers/plans/2026-12-03-fate-calamity.md, models table): a tiny plane,
// a meteor, a shipping container, a nail, an icicle, a glass shard, an iron beam, a boulder, a tree trunk, a cog, a leaf, a
// water wave, a tornado funnel and a heart. Built, painted, animated and exported in Blockbench from cubes. Run through the
// Blockbench MCP eval_code (Blockbench.read this file, run it as an AsyncFunction); CAL_ONLY = ['plane', ...] limits the run.
//
// Each model: geo/calamity_<m>.geo.json, animations/calamity_<m>.animation.json (clip idle, the heart also burst),
// textures/entity/calamity_<m>.png, blockbench/calamity/<m>.bbmodel. Units 1/16 block, y up, front (travel direction) = -z.
// Every model is centred on its origin, except the trunk, which stands on it (its base is the pivot it falls over).
// Paint: every cube face its own UV rect, painted by the material of the cube's kind (its name before the first '_'), see
// 'painted look' below. Blockbench canvases only, no raw PNG writing.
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

const rgbOf = c => { const v = parseInt(c.slice(1), 16); return [v >> 16, v >> 8 & 255, v & 255]; };
let GLOW_CANVAS = null;

// ---------------------------------------------------------------- the models
const M = {};
M.nail = () => {
	const root = grp('nail', [0, 0, 0]);
	box(root, 'steel', [0, 0, 0], [0.6, 4, 0.6]);
	box(root, 'head', [0, 2.1, 0], [1.6, 0.4, 1.6]);
	box(root, 'steel', [0, -2.3, 0], [0.3, 0.6, 0.3]);
	paintFaces('nail');
	const a = clip('idle', 1, true);
	K(a, 'nail', 'rotation', 0, [0, 0, 0]);
};

M.icicle = () => {
	const root = grp('icicle', [0, 0, 0]);
	box(root, 'ice', [0, 4, 0], [3, 2, 3]);
	box(root, 'ice', [0, 1.5, 0], [2.2, 3, 2.2], [0, 20, 0]);
	box(root, 'ice', [0, -1.5, 0], [1.4, 3, 1.4]);
	box(root, 'tip', [0, -4, 0], [0.7, 2, 0.7], [0, 30, 0]);
	paintFaces('icicle');
	const a = clip('idle', 1, true);
	K(a, 'icicle', 'rotation', 0, [0, 0, 0]);
};

M.shard = () => {
	const root = grp('shard', [0, 0, 0]);
	box(root, 'glass', [0, 0.5, 0], [0.3, 3, 2], [0, 0, 8]);
	box(root, 'edge', [0, -1.4, 0.3], [0.3, 1.2, 1], [0, 0, -14]);
	paintFaces('shard');
	const a = clip('idle', 1, true);
	spin(a, 'shard', 0, 1, 1);
};

M.leaf = () => {
	const root = grp('leaf', [0, 0, 0]);
	box(root, 'green', [0, 0, 0], [3, 0.3, 2]);
	box(root, 'green', [0, 0, -1.3], [1.6, 0.3, 0.8]);
	box(root, 'stem', [0, 0, 1.4], [0.3, 0.3, 1]);
	paintFaces('leaf');
	const a = clip('idle', 1, true);
	loopKeys(a, 'leaf', 'rotation', 1, 4, t => [20 * Math.sin(Math.PI * 2 * t), 0, 25 * Math.cos(Math.PI * 2 * t)]);
};


// ---------------------------------------------------------------- geometry helpers for the detailed models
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
	paintFaces('plane');
	const a = clip('idle', 0.4, true);
	spin(a, 'propeller', 2, 0.4, -2);
};

// a burning meteor (front = -z, the way it flies): a lumpy cluster of dark basalt with molten cracks that glow, and a leading
// face melted white-hot by the air. Cracks and the hot face are in the glow mask (bloom); the rock rolls about its flight axis.
M.meteor = () => {
	const root = grp('meteor', [0, 0, 0]);
	const rock = grp('rock', [0, 0, 0], root);
	const r = rng(91);
	box(rock, 'core', [0, 0, 0], [8, 7.4, 8.4], [8, 14, 5]);
	const kinds = ['rocka', 'rockb', 'rockc'];
	for (let k = 0; k < 18; k++) {
		const th = r() * Math.PI * 2, ph = Math.acos(2 * r() - 1), rad = 3.4 + r() * 1.3, s = 2.6 + r() * 2.4;
		const c = [Math.sin(ph) * Math.cos(th) * rad, Math.cos(ph) * rad * 0.9, Math.sin(ph) * Math.sin(th) * rad];
		box(rock, kinds[k % 3], c, [s, s * (0.65 + r() * 0.4), s * (0.7 + r() * 0.4)], [r() * 90, r() * 90, r() * 90]);
	}
	// the leading face: a molten cap at the front
	box(rock, 'cap', [0, 0, -4.1], [6.2, 5.8, 1.6], [0, 0, 20]);
	box(rock, 'cap', [1.4, -1.2, -4.3], [3, 2.6, 1.4], [10, 15, 40]);
	const hotFront = { north: 'hot' };
	paintFaces('meteor');
	const a = clip('idle', 2, true);
	loopKeys(a, 'rock', 'rotation', 2, 4, t => [0, 0, 180 * t], 'linear');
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
	paintFaces('container');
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
	paintFaces('beam');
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
	paintFaces('boulder');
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
	paintFaces('trunk');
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
	paintFaces('gear');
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
	paintFaces('heart');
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
	paintFaces('wave');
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
	paintFaces('tornado');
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

// ---------------------------------------------------------------- painted look: every face its own UV rect
// Every cube face gets its own rect at TD pixels per model unit (about 16 px per block at the scale the game draws it) and is painted from world-space noise by the material
// in the cube's name, like the bosses (gen_boss_painted.js). A material may also write the glow mask (calamity_<m>_glow.png,
// black = nothing): the meteor's molten cracks, the plane's lights, the heart's arteries. Light from the top, smooth gradients.
const TDS = { nail: 4, shard: 4, leaf: 4, icicle: 3, plane: 3, meteor: 3, container: 2, beam: 2, boulder: 3, trunk: 2, gear: 3, heart: 3, wave: 2, tornado: 2 };
let TD = 3;
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
function hash(a, b, c) { let h = Math.imul(a * 374761393 + b * 668265263 + c * 2147483647, 1274126177); h ^= h >>> 13; h = Math.imul(h, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; }
const fade = t => t * t * (3 - 2 * t);
function vnoise(x, y, z) {
	const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z), xf = fade(x - xi), yf = fade(y - yi), zf = fade(z - zi);
	const L = (a, b, t) => a + (b - a) * t, c = (dx, dy, dz) => hash(xi + dx, yi + dy + 7919, zi + dz + 104729);
	return L(L(L(c(0, 0, 0), c(1, 0, 0), xf), L(c(0, 1, 0), c(1, 1, 0), xf), yf), L(L(c(0, 0, 1), c(1, 0, 1), xf), L(c(0, 1, 1), c(1, 1, 1), xf), yf), zf);
}
const fbm = (x, y, z, s) => 0.65 * vnoise(x / s, y / s, z / s) + 0.35 * vnoise(x / (s / 2) + 31, y / (s / 2), z / (s / 2));
/** Distance to the nearest edge of a cell network (0 on the line), in cell sizes. */
function crack(x, y, S, salt) {
	const gx = Math.floor(x / S), gy = Math.floor(y / S);
	let d1 = 99, d2 = 99;
	for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) {
		const cx = gx + a, cy = gy + b;
		const r = Math.hypot(x - (cx + 0.2 + 0.6 * hash(cx & 4095, (cy & 4095) + salt, 17)) * S, y - (cy + 0.2 + 0.6 * hash((cx & 4095) + 4099, (cy & 4095) + salt, 148)) * S);
		if (r < d1) { d2 = d1; d1 = r; } else if (r < d2) d2 = r;
	}
	return (d2 - d1) / S;
}
const mixc = (x, y, t) => { const a = rgbOf(x), b = rgbOf(y); return '#' + a.map((v, i) => Math.round(v + (b[i] - v) * clamp(t, 0, 1)).toString(16).padStart(2, '0')).join(''); };
const rmp = (pal, t) => { const f = clamp(t, 0, 0.999) * (pal.length - 1), k = Math.floor(f); return mixc(pal[k], pal[Math.min(pal.length - 1, k + 1)], f - k); };
const DIRS = ['north', 'south', 'east', 'west', 'up', 'down'];
const FACE_AXES = { north: [0, 1], south: [0, 1], east: [2, 1], west: [2, 1], up: [0, 2], down: [0, 2] };
const NORMAL = { north: 2, south: 2, east: 0, west: 0, up: 1, down: 1 };
/** Face shading (light from the top, a little from the west): added to a palette position, so + is darker. */
const DIRS_T = { up: -0.22, west: -0.06, north: -0.02, south: 0.05, east: 0.1, down: 0.3 };
const csize = c => [c.to[0] - c.from[0], c.to[1] - c.from[1], c.to[2] - c.from[2]];
function faceSize(c, d) {
	const s = csize(c).map(v => Math.max(1, Math.round(v * TD)));
	return d === 'north' || d === 'south' ? [s[0], s[1]] : d === 'east' || d === 'west' ? [s[2], s[1]] : [s[0], s[2]];
}
function layout() {
	for (;;) {
		const faces = [];
		for (const c of Cube.all) for (const d of DIRS) { const [w, h] = faceSize(c, d); faces.push({ c, d, w, h }); }
		faces.sort((a, b) => b.h - a.h || b.w - a.w);
		for (const W of [64, 128, 256, 512]) {
			let x = 0, y = 0, row = 0;
			for (const f of faces) { if (x + f.w > W) { x = 0; y += row; row = 0; } f.x = x; f.y = y; x += f.w; row = Math.max(row, f.h); }
			const H = [32, 64, 128, 256, 512].find(h => h >= y + row);
			if (H && H <= W * 2) {
				Project.texture_width = W; Project.texture_height = H;
				for (const f of faces) f.c.faces[f.d].uv = [f.x, f.y, f.x + f.w, f.y + f.h];
				return { W, H, faces };
			}
		}
		if (TD <= 1) throw new Error('model too big for a 512 texture');
		TD -= 0.5;
	}
}
/** The model-space point of pixel (i, j) of face d (cube frame, before the cube's own turn). */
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

// ---------------------------------------------------------------- materials
// A material is q -> colour | [colour, glow colour] | null (see-through). q: p (point), d (face), u/v (face plane coords),
// i/j/w/h (pixel in the face), e (distance to the face's rim in units), top/bot (distance to the face's upper/lower rim on
// side faces), rel(k) (0..1 across the cube on axis k), s (cube size), side, n (fbm 0..1 at p), c (the cube).
const PAL = {
	steel: ['#F2F5F8', '#C9CFD6', '#9EA6B0', '#727A85', '#4C525C', '#2E3238'],
	iron: ['#B4B8BE', '#8E939A', '#6C7178', '#4E535A', '#33373D', '#1E2126'],
	rust: ['#B8774A', '#94592F', '#6E3F20', '#4C2A15', '#2E180A'],
	brass: ['#FFF0B0', '#E8C870', '#C8A048', '#9A7830', '#654A1A'],
	ice: ['#FFFFFF', '#E6F7FF', '#BFE6F8', '#8FCBEA', '#5DA3CF', '#3A7AAE'],
	glass: ['#FFFFFF', '#E2FAFE', '#BEEAF2', '#94D2E0', '#68B2C6'],
	leaf: ['#B4D46A', '#8DB54A', '#6A9636', '#4E7728', '#36581C', '#22390F'],
	wood: ['#D9B07A', '#BE9058', '#9C7040', '#77522C', '#53381C', '#33210F'],
	bark: ['#8E7556', '#6E5A40', '#54442F', '#3C3022', '#282017', '#18130D'],
	cream: ['#FFFDF4', '#F4EDD8', '#E2D8BC', '#C8BC9C', '#A49878'],
	red: ['#F2645A', '#D63E36', '#B42A24', '#8A1C18', '#5E1010'],
	gun: ['#6E7078', '#55575E', '#3E4046', '#2B2C31', '#1A1B1F'],
	rubber: ['#4A4A50', '#333338', '#24242A', '#17171B', '#0D0D10'],
	skin: ['#F6D2B4', '#E8B892', '#D09E78', '#B07E5A'],
	leather: ['#9A6A40', '#7E5230', '#643E22', '#4A2C16', '#2E1A0C'],
	navy: ['#4A6ACA', '#2E4AA4', '#203882', '#162860'],
	cont: ['#E06A4E', '#C24E36', '#A23C28', '#7E2C1C', '#561C10'],
	stone: ['#B8B6B0', '#9C9A95', '#82807C', '#686764', '#4E4D4D', '#363639'],
	moss: ['#8EAE5C', '#729446', '#5A7A38', '#44602A', '#30461E', '#202E14'],
	lichen: ['#E4DE9A', '#CCC478', '#AEA65A', '#8A843E'],
	basalt: ['#5A4C42', '#463A32', '#352B25', '#261F1B', '#181311', '#0E0B0A'],
	molten: ['#FFFBE0', '#FFE68A', '#FFC04A', '#FF8A22', '#D85012', '#8A2A0A'],
	flesh: ['#F06A74', '#D63A4A', '#B41E30', '#8A1222', '#5C0A16', '#3A050C'],
	fat: ['#FFF2C0', '#EED894', '#D8BC70', '#B89A50'],
	vein: ['#7A92E0', '#5470C4', '#3A54A0', '#283C7C', '#1A2856'],
	aorta: ['#FF9AA2', '#EC6A78', '#CC4456', '#A42C3E', '#741A2A'],
	pulm: ['#B48AD8', '#8E62B8', '#6C4496', '#4C2C72', '#301A4E'],
	water: ['#DDF2FF', '#A6D6F6', '#6CB2E8', '#3C88D0', '#2262AA', '#143E7C', '#0A2450'],
	foam: ['#FFFFFF', '#F2F9FF', '#DCEEFB', '#BCDCF2', '#98C4E4'],
	dust: ['#E2D8C2', '#CABEA2', '#AEA286', '#928670', '#766C5A', '#5A5244'],
	cloud: ['#A6AAB4', '#8A8E98', '#70747E', '#585C66', '#42454E', '#2E3038'],
	hay: ['#F2DA84', '#D8B85A', '#B4923A', '#8A6C24'],
};
/** Generic paint: a palette position from base + face shade + noise, then optional grain, bevelled rims, cracks and patches. */
const mat = (pal, o = {}) => q => {
	let t = (o.t ?? 0.4) + DIRS_T[q.d] * (o.dir ?? 1) + (o.n ?? 0.16) * (fbm(q.p[0] + (o.salt || 0), q.p[1], q.p[2], o.ns ?? 3) - 0.5);
	if (o.grain) { // streaks along an axis (brushed metal, wood, bark): stretched noise
		const [ax, f, amt] = o.grain, a = (ax + 1) % 3, b = (ax + 2) % 3;
		t += amt * (vnoise(q.p[a] * f, q.p[ax] * f * 0.12, q.p[b] * f) - 0.5);
	}
	if (o.bevel && q.side) { if (q.top < o.bevel) t -= 0.13; else if (q.bot < o.bevel) t += 0.11; }
	if (o.bevel && !q.side && q.e < o.bevel) t += q.d === 'up' ? -0.09 : 0.06;
	if (o.cracks) { // [cell size in units, line width in pixels]: k is in cell sizes, a pixel is 1/TD units, k is about twice the distance
		const k = crack(q.u, q.v, o.cracks[0], 13 + NORMAL[q.d] * 31), w = 2 * o.cracks[1] / (o.cracks[0] * TD);
		if (k < w) t += 0.28; else if (k < w * 2) t += 0.08;
	}
	let col = rmp(pal, t);
	if (o.patch) { // rust, dirt, moss patches: [palette, scale, threshold, shade]
		const [pp, ps, th, sh] = o.patch, v = fbm(q.p[0] + 77, q.p[1] * (o.patchY ?? 1), q.p[2] - 31, ps);
		if (v > th) col = rmp(pp, (sh ?? 0.4) + DIRS_T[q.d] + 0.6 * (v - th));
	}
	return col;
};
const glowOn = (col, g) => [col, g];

/** A 3x5 stencil font for the container's lettering. */
const FONT = { F: ['###', '#..', '##.', '#..', '#..'], A: ['.#.', '#.#', '###', '#.#', '#.#'], T: ['###', '.#.', '.#.', '.#.', '.#.'], U: ['#.#', '#.#', '#.#', '#.#', '###'], M: ['#.#', '###', '###', '#.#', '#.#'], '0': ['###', '#.#', '#.#', '#.#', '###'], '1': ['.#.', '##.', '.#.', '.#.', '###'], '3': ['###', '..#', '.##', '..#', '###'], '7': ['###', '..#', '.#.', '.#.', '.#.'], ' ': ['...', '...', '...', '...', '...'] };
/** Whether face coordinates (fu, fv in 0..1, left to right / top to bottom) hit the text, laid out in one line with margins. */
function stencil(text, fu, fv, mu = 0.08, mv = 0.18) {
	const cols = text.length * 4 - 1, x = (fu - mu) / (1 - 2 * mu) * cols, y = (fv - mv) / (1 - 2 * mv) * 5;
	if (x < 0 || y < 0 || x >= cols || y >= 5) return false;
	const ch = FONT[text[Math.floor(x / 4)]] || FONT[' '], cx = Math.floor(x) % 4;
	return cx < 3 && ch[Math.floor(y)][cx] === '#';
}
/** Face coordinates of q across (fu, 0..1 left to right as seen from outside) and down (fv). */
function fuv(q) { return [(q.i + 0.5) / q.w, (q.j + 0.5) / q.h]; }

const MATS = {
	nail: {
		steel: mat(PAL.steel, { t: 0.35, grain: [1, 3, 0.35], bevel: 0.25 }),
		head: q => { const r = Math.hypot(q.p[0], q.p[2]); return mat(PAL.steel, { t: 0.3 + (q.d === 'up' ? 0.12 * Math.sin(r * 9) : 0), bevel: 0.2 })(q); },
	},
	icicle: {
		ice: q => { // clear ice: a bright core streak running down, trapped bubbles, frosted rim at the top
			let t = 0.28 + DIRS_T[q.d] + 0.18 * (vnoise(q.p[0] * 2, q.p[1] * 0.3, q.p[2] * 2) - 0.5);
			const core = q.side && Math.abs(q.i / q.w - 0.3) < 0.08;
			if (core) t -= 0.25;
			if (vnoise(q.p[0] * 3, q.p[1] * 3, q.p[2] * 3) > 0.83) t -= 0.3;
			if (q.side && q.top < 0.4) t -= 0.2;
			// the bright core streak glints (a faint cold glow, so a falling icicle reads against the sky)
			return core ? glowOn(rmp(PAL.ice, t), '#4E86A8') : rmp(PAL.ice, t);
		},
		tip: mat(PAL.ice, { t: 0.2, n: 0.2, grain: [1, 4, 0.2] }),
	},
	shard: {
		glass: q => { // clear glass with diagonal sheen bands; the sheen glints
			const s = Math.sin((q.u + q.v) * 2.2), col = rmp(PAL.glass, 0.32 + DIRS_T[q.d] + (s > 0.86 ? -0.35 : 0) + 0.12 * (fbm(q.p[0], q.p[1], q.p[2], 2) - 0.5) + (q.e < 0.2 ? -0.2 : 0));
			return s > 0.86 ? glowOn(col, '#6E8E98') : col;
		},
		edge: mat(PAL.glass, { t: 0.15, n: 0.1 }),
	},
	leaf: {
		green: q => { // a leaf: a pale midrib along its length, side veins slanting out, a darker rim, the underside lighter
			if (q.d !== 'up' && q.d !== 'down') return rmp(PAL.leaf, 0.55);
			const x = q.p[0], z = q.p[2];
			let t = (q.d === 'up' ? 0.42 : 0.3) + 0.12 * (fbm(x, 0, z, 1.2) - 0.5) + 0.25 * Math.min(1, Math.abs(x) / 1.6) ** 2;
			if (Math.abs(x) < 0.14) t -= 0.25;
			else if (Math.abs(((z + Math.abs(x) * 0.9) * 2.2) % 1) < 0.12 && Math.abs(x) < 1.3) t -= 0.12;
			return rmp(PAL.leaf, t);
		},
		stem: mat(PAL.wood, { t: 0.5, grain: [2, 4, 0.2] }),
	},
	plane: {
		body: q => { // doped fabric over a frame: panel seams, rivet rows, soot behind the exhausts, a little oil underneath
			let t = 0.28 + DIRS_T[q.d] + 0.08 * (fbm(q.p[0], q.p[1], q.p[2], 2) - 0.5);
			const seam = Math.abs((q.p[2] + 9) % 3 - 1.5) < 0.08, rivet = Math.abs((q.p[2] + 9) % 3 - 1.5) < 0.25 && Math.abs((q.p[1] * 3) % 1 - 0.5) < 0.12;
			if (seam) t += 0.25; else if (rivet) t += 0.12;
			if (q.p[2] < -2 && q.p[2] > -5 && fbm(q.p[0] + 5, q.p[1], q.p[2], 1.5) > 0.58 && q.side) t += 0.35; // soot
			return rmp(PAL.cream, t);
		},
		red: mat(PAL.red, { t: 0.35, n: 0.12, patch: [PAL.cream, 1, 0.78, 0.5] }),
		cowl: q => { let t = 0.32 + DIRS_T[q.d]; if (q.side && Math.abs((Math.atan2(q.p[1], q.p[0]) * 3) % 1) < 0.1) t += 0.25; if (q.e < 0.25) t -= 0.12; return rmp(PAL.red, t); },
		chrome: q => { const k = q.side ? (q.top / Math.max(0.1, q.s[1])) : 0.5; return rmp(PAL.steel, k < 0.3 ? 0.08 : k < 0.45 ? 0.55 : 0.3 + DIRS_T[q.d]); },
		dark: mat(PAL.gun, { t: 0.4, bevel: 0.2 }),
		panel: mat(PAL.cream, { t: 0.45, patch: [PAL.gun, 1, 0.66, 0.4] }),
		glass: q => { const s = (q.i - q.j) / Math.max(q.w, q.h); return glowOn(rmp(['#F6FEFF', '#C6EAF8', '#8CC8E8', '#5A9CC8'], 0.5 + (Math.abs(s - 0.1) < 0.12 ? -0.45 : 0)), null); },
		skin: mat(PAL.skin, { t: 0.35, n: 0.08 }),
		leather: mat(PAL.leather, { t: 0.4, n: 0.2, cracks: [1.5, 0.7] }),
		scarf: q => rmp(['#FFFFFF', '#F2F2F2', '#DADADA', '#B8B8B8'], 0.3 + DIRS_T[q.d] + 0.25 * (Math.sin(q.p[2] * 6) * 0.5)),
		wing: q => { // fabric stretched over ribs: lighter over every rib, darker between, a taped leading edge
			let t = 0.34 + DIRS_T[q.d] + 0.06 * (fbm(q.p[0], q.p[1], q.p[2], 2) - 0.5);
			const rib = Math.abs(((q.p[0] + 30) / 1.6) % 1 - 0.5);
			if (q.d === 'up' || q.d === 'down') t += rib < 0.08 ? -0.12 : 0.04 * (0.5 - rib);
			if (q.p[2] < -4.4) t -= 0.08;
			return rmp(PAL.red, t);
		},
		wingd: mat(PAL.red, { t: 0.62, bevel: 0.15 }),
		roundel: q => { if (q.d !== 'up' && q.d !== 'down') return rmp(PAL.red, 0.4); const r = Math.hypot(q.rel(0) - 0.5, q.rel(2) - 0.5) * 2; return r < 0.34 ? rmp(PAL.red, 0.3) : r < 0.68 ? rmp(PAL.cream, 0.15) : r < 1 ? rmp(PAL.navy, 0.35) : rmp(PAL.red, 0.35); },
		lightr: q => glowOn('#FF5048', '#FF3A30'),
		lightg: q => glowOn('#58FF7A', '#30FF60'),
		mark: q => { const [fu, fv] = fuv(q); return q.side && stencil('13', fu, fv, 0.12, 0.2) ? rmp(PAL.cream, 0.15) : rmp(PAL.red, 0.35 + DIRS_T[q.d]); },
		tire: q => { let t = 0.45 + DIRS_T[q.d]; if ((q.d === 'up' || q.d === 'down' || q.d === 'north' || q.d === 'south') && Math.abs((q.u * 2.5) % 1 - 0.5) < 0.15) t += 0.2; if (q.d === 'east' || q.d === 'west') { const r = Math.hypot(q.rel(2) - 0.5, q.rel(1) - 0.5); t += r < 0.2 ? -0.3 : r < 0.35 ? 0.15 : 0; } return rmp(PAL.rubber, t); },
		blade: mat(PAL.wood, { t: 0.4, grain: [1, 3, 0.4], n: 0.08 }),
		tip: mat(['#FFF2A0', '#F2D040', '#C8A41E', '#94760E'], { t: 0.3 }),
	},
	meteor: {
		core: null, // set below: basalt with glowing seams
		cap: null, hot: null,
	},
	container: {
		wall: q => contSteel(q, 0.38),
		rib: q => contSteel(q, 0.3),
		roofrib: q => contSteel(q, 0.34),
		cast: mat(PAL.gun, { t: 0.45, bevel: 0.25, n: 0.25 }),
		rail: q => contSteel(q, 0.5),
		door: q => Math.abs(q.p[2]) < 0.15 ? rmp(PAL.cont, 0.75) : contSteel(q, q.side && (q.top < 0.4 || q.bot < 0.4) ? 0.55 : 0.4), // the seam between the two doors
		bar: mat(PAL.steel, { t: 0.45, grain: [1, 2, 0.25], bevel: 0.15, patch: [PAL.rust, 1, 0.68, 0.4] }),
		handle: mat(PAL.gun, { t: 0.35 }),
		label: q => { const [fu, fv] = fuv(q); const line = Math.floor(fv * 6); return line % 2 === 1 && fu > 0.1 && fu < 0.9 - 0.2 * (line % 3) ? '#3E3E40' : rmp(['#F4F0E2', '#DCD6C2', '#BDB59C'], 0.3 + DIRS_T[q.d]); },
		logo: q => { const [fu, fv] = fuv(q); return (q.d === 'north' || q.d === 'south') && stencil('FATUM', q.d === 'south' ? fu : fu, fv) ? rmp(PAL.cream, 0.15 + 0.2 * (fbm(q.p[0], q.p[1], q.p[2], 0.6) > 0.7 ? 1 : 0)) : contSteel(q, 0.38); },
		logo2: q => { const [fu, fv] = fuv(q); return (q.d === 'north' || q.d === 'south') && stencil('1307', fu, fv, 0.05, 0.15) ? rmp(PAL.cream, 0.2) : contSteel(q, 0.38); },
	},
	beam: {
		web: mat(PAL.iron, { t: 0.42, grain: [0, 1.5, 0.22], patch: [PAL.rust, 2.5, 0.66, 0.5] }),
		flange: mat(PAL.iron, { t: 0.35, grain: [0, 1.5, 0.2], bevel: 0.3, patch: [PAL.rust, 2.5, 0.68, 0.5] }),
		plate: mat(PAL.iron, { t: 0.3, bevel: 0.3, n: 0.2 }),
		bolt: q => { const r = Math.hypot(q.rel(0) - 0.5, q.rel(1) - 0.5); return rmp(PAL.iron, 0.4 + DIRS_T[q.d] + (r < 0.25 ? -0.15 : 0.1)); },
		rust: mat(PAL.rust, { t: 0.4, n: 0.35, ns: 1 }),
		hazard: q => { const s = Math.floor((q.p[0] + q.p[1] + q.p[2] * 0.3) / 1.4) % 2 === 0; const worn = fbm(q.p[0], q.p[1], q.p[2], 1) > 0.68; return worn ? rmp(PAL.iron, 0.5) : s ? rmp(['#FFE36A', '#F2C230', '#C89A18'], 0.35 + DIRS_T[q.d]) : rmp(PAL.gun, 0.7 + DIRS_T[q.d]); },
		chain: mat(PAL.gun, { t: 0.4, bevel: 0.2, patch: [PAL.rust, 0.8, 0.6, 0.4] }),
	},
	boulder: {
		stone: mat(PAL.stone, { t: 0.42, n: 0.34, ns: 3, cracks: [5, 1], bevel: 0.6, patch: [PAL.moss, 2.5, 0.64, 0.4], patchY: 0.4 }),
		stoned: mat(PAL.stone, { t: 0.58, n: 0.34, ns: 2.5, cracks: [4, 1], bevel: 0.5 }),
		crack: mat(PAL.stone, { t: 0.92, n: 0.05 }),
		moss: q => { // cushions of moss: bumpy clumps, lit tops, dark gaps, a stone showing through here and there
			const n = fbm(q.p[0] * 2, q.p[1], q.p[2] * 2, 1.2), k = crack(q.u * 2, q.v * 2, 1, 33);
			if (q.side && q.bot < 0.35) return rmp(PAL.moss, 0.85);
			return rmp(PAL.moss, 0.42 + DIRS_T[q.d] + 0.45 * (n - 0.5) + (k < 0.12 ? 0.22 : -0.04) + (vnoise(q.p[0] * 4, q.p[1] * 4, q.p[2] * 4) > 0.82 ? -0.18 : 0));
		},
		lichen: q => vnoise(q.p[0] * 3, q.p[1] * 3, q.p[2] * 3) > 0.45 ? rmp(PAL.lichen, 0.3 + DIRS_T[q.d] + 0.3 * (fbm(q.p[0], q.p[1], q.p[2], 1) - 0.5)) : rmp(PAL.stone, 0.45 + DIRS_T[q.d]),
	},
	trunk: {
		bark: q => { // deep vertical furrows in a plate pattern; the cut ends show rings
			if (!q.side) { const r = Math.hypot(q.rel(0) - 0.5, q.rel(2) - 0.5) * 2; if (r > 0.86) return rmp(PAL.bark, 0.6); return rmp(PAL.wood, 0.3 + 0.12 * Math.sin(r * 22 + 2 * fbm(q.p[0], 0, q.p[2], 1)) + r * 0.2); }
			const a = Math.atan2(q.p[2] - (q.c.from[2] + q.c.to[2]) / 2, q.p[0] - (q.c.from[0] + q.c.to[0]) / 2);
			const furrow = vnoise(a * 4.5 + q.p[0] * 0.6 + q.p[2] * 0.6, q.p[1] * 0.22, 3);
			let t = 0.26 + DIRS_T[q.d] + (furrow < 0.32 ? 0.38 : furrow < 0.42 ? 0.15 : -0.05 * (furrow - 0.5)) + 0.1 * (fbm(q.p[0], q.p[1], q.p[2], 2) - 0.5);
			let col = rmp(PAL.bark, t);
			if (q.p[1] < 4 && fbm(q.p[0] + 9, q.p[1], q.p[2], 1.5) > 0.6) col = rmp(PAL.moss, 0.45 + DIRS_T[q.d]);
			return col;
		},
		knot: q => { const r = Math.hypot(q.rel(q.d === 'east' || q.d === 'west' ? 2 : 0) - 0.5, q.rel(1) - 0.5) * 2; return rmp(PAL.bark, r < 0.4 ? 0.9 : r < 0.75 ? 0.6 + 0.1 * Math.sin(r * 20) : 0.42); },
		leaf: q => foliage(q, 0.38),
		leafd: q => foliage(q, 0.66),
		leafl: q => foliage(q, 0.2),
	},
	gear: {
		iron: mat(PAL.iron, { t: 0.4, n: 0.22, ns: 1.5, bevel: 0.25, patch: [PAL.rust, 1.5, 0.72, 0.5] }),
		ironl: mat(PAL.iron, { t: 0.2, bevel: 0.15, grain: [0, 3, 0.2] }),
		tooth: q => { const r = Math.hypot(q.p[0], q.p[1]); return rmp(PAL.iron, 0.42 + DIRS_T[q.d] + (r > 6.4 ? -0.25 : 0) + 0.15 * (fbm(q.p[0], q.p[1], q.p[2], 1.5) - 0.5)); },
		hub: q => { const r = Math.hypot(q.p[0], q.p[1]); return rmp(PAL.gun, 0.35 + DIRS_T[q.d] + 0.12 * Math.sin(r * 8) + (fbm(q.p[0], q.p[1], q.p[2], 1) > 0.62 ? 0.25 : 0)); },
		dark: mat(PAL.rubber, { t: 0.5 }),
		brass: mat(PAL.brass, { t: 0.32, bevel: 0.12, n: 0.1 }),
	},
	heart: {
		muscle: q => heartMuscle(q, 0.35),
		muscled: q => heartMuscle(q, 0.52),
		atrium: q => heartMuscle(q, 0.5),
		artery: q => glowOn(rmp(PAL.flesh, 0.78 + DIRS_T[q.d]), q.e > 0.15 ? '#5A0812' : '#2A0408'), // dark blood that pulses with the beat (the renderer)
		fat: q => rmp(PAL.fat, 0.35 + DIRS_T[q.d] + (vnoise(q.p[0] * 3, q.p[1] * 3, q.p[2] * 3) > 0.6 ? -0.15 : 0.1)),
		vein: q => tube(q, PAL.vein),
		aorta: q => tube(q, PAL.aorta),
		pulm: q => tube(q, PAL.pulm),
		hi: q => rmp(PAL.aorta, 0.15),
	},
	wave: {
		deep: q => water(q, 0.78),
		water1: q => water(q, 0.62),
		water2: q => water(q, 0.5),
		water3: q => water(q, 0.38),
		barrel: q => water(q, 0.9),
		light: q => water(q, 0.24, true),
		lightw: q => water(q, 0.1, true),
		foam: q => { const k = crack(q.p[0] * 1.3, q.p[2] * 1.3 + q.p[1], 1, 5); return rmp(PAL.foam, 0.2 + DIRS_T[q.d] + (k < 0.12 ? 0.35 : 0) + 0.15 * (fbm(q.p[0], q.p[1], q.p[2], 1) - 0.5)); },
		spray: q => rmp(PAL.foam, 0.1 + DIRS_T[q.d]),
		plank: mat(PAL.wood, { t: 0.45, grain: [0, 3, 0.4], bevel: 0.15 }),
		log: mat(PAL.bark, { t: 0.4, grain: [2, 3, 0.45] }),
	},
	tornado: {
		wind: q => windStreak(q, 0.38, 0.2),
		windl: q => windStreak(q, 0.2, 0.26),
		windd: q => windStreak(q, 0.62, 0.16),
		core: mat(PAL.cloud, { t: 0.82, n: 0.2, grain: [1, 2, 0.3] }),
		cloud: q => cloudy(q, 0.4),
		cloudl: q => cloudy(q, 0.22),
		cloudd: q => cloudy(q, 0.65),
		puff: q => windStreak(q, 0.3, 0.28, PAL.dust),
		puffd: q => windStreak(q, 0.55, 0.22, PAL.dust),
		plank: mat(PAL.wood, { t: 0.45, grain: [0, 3, 0.4], bevel: 0.15 }),
		post: mat(PAL.wood, { t: 0.6, grain: [1, 3, 0.4] }),
		rock: mat(PAL.stone, { t: 0.45, n: 0.3, ns: 1, cracks: [1.5, 0.8] }),
		leafd: q => foliage(q, 0.45),
		hay: mat(PAL.hay, { t: 0.4, grain: [0, 6, 0.6] }),
	},
};
/** Container steel: corrugated (light / shadow bands across x on the long sides, across z at the ends), rust running down from seams and the top rail, dents. */
function contSteel(q, base) {
	const across = q.d === 'east' || q.d === 'west' ? q.p[2] : q.p[0];
	let t = base + DIRS_T[q.d] + 0.07 * (fbm(q.p[0], q.p[1], q.p[2], 3) - 0.5);
	if (q.side) t += 0.09 * Math.sin(across * 3.1);
	let col = rmp(PAL.cont, t);
	// rust streaks: runs that start under the top rail and fade downwards
	const run = vnoise(across * 1.8, 3, q.d.length), fromTop = q.side ? q.c.to[1] - q.p[1] : 9;
	if (q.side && run > 0.68 && fromTop < 2 + 6 * (run - 0.68) * 3) col = mixc(col, rmp(PAL.rust, 0.45 + DIRS_T[q.d]), 0.55);
	if (fbm(q.p[0] + 300, q.p[1], q.p[2], 2) > 0.76) col = rmp(PAL.rust, 0.5 + DIRS_T[q.d]);
	if (q.d === 'up' && fbm(q.p[0], 0, q.p[2] + 50, 4) > 0.55) col = mixc(col, '#4A3A30', 0.35); // grime on the roof
	return col;
}
/** Leaf clusters: clumps of light leaves over darker depth, a few holes of shadow, lighter on top. */
function foliage(q, base) {
	const k = crack(q.u * 1.4 + 3, q.v * 1.4, 1, 21);
	let t = base + DIRS_T[q.d] * 1.4 + (k < 0.1 ? 0.25 : -0.05) + 0.2 * (fbm(q.p[0], q.p[1], q.p[2], 1.5) - 0.5);
	if (vnoise(q.p[0] * 2.5, q.p[1] * 2.5, q.p[2] * 2.5) > 0.82) t -= 0.18;
	return rmp(PAL.leaf, t);
}
/** Heart muscle: glossy, fibres slanting round it, a wet highlight on the upper left. */
function heartMuscle(q, base) {
	const fib = Math.sin((q.p[0] * 0.8 + q.p[1] * 1.6 + q.p[2] * 0.5) * 3 + 2 * fbm(q.p[0], q.p[1], q.p[2], 2));
	let t = base + DIRS_T[q.d] + 0.14 * fib + 0.1 * (fbm(q.p[0], q.p[1], q.p[2], 1.5) - 0.5);
	if ((q.d === 'up' || q.d === 'west' || q.d === 'north') && vnoise(q.p[0] * 1.5, q.p[1] * 1.5, q.p[2] * 1.5) > 0.74) t -= 0.25;
	return rmp(PAL.flesh, t);
}
function tube(q, pal) { const k = q.side ? Math.abs((q.d === 'east' || q.d === 'west' ? q.rel(2) : q.rel(0)) - 0.35) : 0.4; return rmp(pal, 0.3 + DIRS_T[q.d] + (k < 0.12 ? -0.2 : k * 0.35) + 0.06 * (fbm(q.p[0], q.p[1], q.p[2], 1) - 0.5)); }
/** Moving water: long flowing streaks across the wave, lighter toward the crest; crest pieces carry foam lines and spray holes. */
function water(q, base, crest) {
	const flow = vnoise(q.p[0] * 0.35, q.p[1] * 1.6 + q.p[2] * 0.6, 2);
	let t = base + DIRS_T[q.d] * 0.8 + 0.16 * (flow - 0.5) + 0.06 * (fbm(q.p[0], q.p[1], q.p[2], 2) - 0.5);
	if (Math.abs(flow - 0.5) < 0.03) t -= 0.12;
	if (crest) { const k = crack(q.p[0] * 0.9, q.p[1] + q.p[2], 1.2, 9); if (k < 0.08 || fbm(q.p[0] + 5, q.p[1], q.p[2], 1.5) > 0.66) return rmp(PAL.foam, 0.2 + DIRS_T[q.d]); }
	return rmp(PAL.water, t);
}
/** Wind streaks: thin horizontal runs of dust with see-through gaps (drawn cutout), so the funnel reads as moving air. */
function windStreak(q, base, gap, pal = PAL.dust) {
	const row = Math.floor(q.p[1] * 2.2), run = vnoise(q.u * 0.6, row * 1.7, 4);
	if (run < gap + 0.12 * Math.sin(row)) return null;
	return rmp(pal, base + DIRS_T[q.d] * 0.6 + 0.3 * (vnoise(q.u * 0.25, row * 3.1, 9) - 0.5) + (run > 0.8 ? -0.12 : 0));
}
/** Storm cloud: lumpy, lit on top, dark and heavy below. */
function cloudy(q, base) { return rmp(PAL.cloud, base + DIRS_T[q.d] * 1.6 + 0.25 * (fbm(q.p[0], q.p[1] * 2, q.p[2], 3) - 0.5) + (crack(q.u, q.v, 3, 3) < 0.06 ? 0.1 : 0)); }
/** The meteor: dark basalt broken by a network of glowing seams (wider where the rock is hottest), the leading face molten. */
const GL = { core: '#FFF4C8', mid: '#FFB04A', deep: '#E05A14' };
function basaltRock(q) {
	// seams as lines one or two pixels wide (k is in cell sizes, about twice the distance to the seam; a cell is 4.4 units)
	const k = crack(q.u * 0.45, q.v * 0.45, 2.0, 61 + NORMAL[q.d] * 7), px = k * 4.44 * TD / 2;
	const heat = clamp(0.32 - q.p[2] * 0.07, 0, 1) + 0.5 * (fbm(q.p[0] + 3, q.p[1], q.p[2], 2.5) - 0.5);
	let t = 0.42 + DIRS_T[q.d] + 0.3 * (fbm(q.p[0], q.p[1], q.p[2], 2) - 0.5);
	if (px < 0.8) { // a seam: it glows where the rock is hot (the front most), elsewhere a dark crevice
		if (heat > 0.18) { const c = px < 0.35 && heat > 0.55 ? GL.core : heat > 0.35 ? GL.mid : GL.deep; return glowOn(c, c); }
		return rmp(PAL.basalt, 0.95);
	}
	if (px < 1.5 && heat > 0.5) return glowOn(rmp(PAL.molten, 0.86), '#7A2A0A'); // the glow bleeding into the rock
	if (px < 2) t += 0.1;
	if (vnoise(q.p[0] * 2, q.p[1] * 2, q.p[2] * 2) > 0.84) t -= 0.16; // glassy flecks
	return rmp(PAL.basalt, t);
}
function moltenRock(q) {
	const k = crack(q.u * 0.9, q.v * 0.9, 1.6, 404), n = fbm(q.p[0], q.p[1], q.p[2], 1.4);
	if (k > 0.16 && n < 0.42) return rmp(PAL.basalt, 0.6 + 0.2 * n); // dark crust plates floating on it
	const t = 0.28 + 0.6 * (n - 0.4) + (k < 0.08 ? -0.18 : 0);
	return glowOn(rmp(PAL.molten, t), rmp(PAL.molten, t + 0.04));
}
for (const k of ['core', 'rocka', 'rockb', 'rockc']) MATS.meteor[k] = basaltRock;
MATS.meteor.cap = moltenRock; MATS.meteor.hot = moltenRock;

/** Paints the open model's every face by its material (MATS[name][cube kind]); writes GLOW_CANVAS when anything glows. */
function paintFaces(name) {
	TD = TDS[name] || 3;
	const { W, H, faces } = layout();
	const mk = () => { const cv = document.createElement('canvas'); cv.width = W; cv.height = H; return cv; };
	const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), gctx = gv.getContext('2d');
	gctx.fillStyle = '#000000'; gctx.fillRect(0, 0, W, H);
	let glowed = false;
	const mats = MATS[name];
	for (const f of faces) {
		const { c, d, x, y, w, h } = f, kind = c.name.split('_')[0], m = mats[kind];
		if (!m) throw new Error(name + ': no material for ' + kind);
		const s = csize(c), side = d !== 'up' && d !== 'down', [ua, va] = FACE_AXES[d];
		const rel = (p, k) => (p[k] - c.from[k]) / Math.max(0.001, s[k]);
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			const p = wpos(c, d, i, j), nc = p[NORMAL[d]];
			const q = { p, d, c, s, side, i, j, w, h, u: p[ua] + nc * 0.61, v: p[va] + nc * 0.37, rel: k => rel(p, k),
				e: Math.min(i + 0.5, w - i - 0.5, j + 0.5, h - j - 0.5) / TD, top: side ? c.to[1] - p[1] : 9, bot: side ? p[1] - c.from[1] : 9 };
			const out = m(q);
			if (out == null) continue;
			let [col, g] = Array.isArray(out) ? out : [out, null];
			// painted bevels: the outer row of a face a little darker, the upper rim of a side face a little lighter (the cubes read as solid, not flat)
			if (!g && w >= 3 && h >= 3) {
				const rim = Math.min(i, w - 1 - i, j, h - 1 - j);
				if (rim === 0) col = side && j === 0 ? mixc(col, '#FFFFFF', 0.1) : mixc(col, '#000000', 0.12);
			}
			ctx.fillStyle = col; ctx.fillRect(x + i, y + j, 1, 1);
			if (g) { gctx.fillStyle = g; gctx.fillRect(x + i, y + j, 1, 1); glowed = true; }
		}
	}
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: 'calamity_' + name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	for (const c of Cube.all) for (const d of DIRS) c.faces[d].texture = tex.uuid;
	GLOW_CANVAS = glowed ? gv : null;
	Canvas.updateAll();
	return tex;
}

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
	G = {}; n = 0; seen = new Set(); GLOW_CANVAS = null;
	M[m]();
	const geo = Codecs.bedrock.compile(), geoText = typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t');
	Blockbench.writeFile(ASSETS + 'geo\\' + NAME + '.geo.json', { content: geoText });
	Blockbench.writeFile(ASSETS + 'animations\\' + NAME + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\' + NAME + '.png', { content: Texture.all[0].getDataURL(), savetype: 'image' });
	if (GLOW_CANVAS) Blockbench.writeFile(ASSETS + 'textures\\entity\\' + NAME + '_glow.png', { content: GLOW_CANVAS.toDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\calamity\\' + m + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
	const clips = Animation.all.map(a => a.name);
	if (!clips.includes('idle')) throw new Error(m + ': no idle clip');
	out[m] = 'bones ' + Group.all.length + ' cubes ' + Cube.all.length + ' clips ' + clips.join(',');
}
return out;
