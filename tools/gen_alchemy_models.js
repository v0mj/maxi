// The Alchemist's constructs for GeckoLib, built in Blockbench: run through the Blockbench MCP eval_code (Blockbench.read this
// file, run it as an async function with AM_ONLY = null or a list of model names). Each model gets its own tab "alchemy_<name>",
// bones and the clips "form" (once), "loop" and "end"; it saves blockbench/alchemy_<name>.bbmodel and writes
// assets/maxi/geo/alchemy_<name>.geo.json and animations/alchemy_<name>.animation.json. Units: 1/16 block, y up, front = -Z.
//
// Look: alchemy glassware and witchcraft – round flasks, cork, brass collars and bands, black iron, stone, coloured liquids
// and bubbles. Bone prefixes pick how client/render/AlchemyRenderer and VialRenderer draw them: glass* translucent pale glass,
// liquid* the element's colour (and a soft glow), metal* brass, iron* dark iron, stone* grey stone, cork* brown, dark* near black,
// hot* bright glow only. Bones without a prefix take their parent's. Texture: none (white, tinted).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const D = Math.PI / 180;
const prev = Project ? Project.uuid : null;
let n = 0;

function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
function box(g, c, s, rot = [0, 0, 0]) {
	const cube = new Cube({ name: 'c' + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2], to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2],
		origin: [c[0], c[1], c[2]], rotation: rot, box_uv: true });
	cube.addTo(g);
	cube.init();
	return cube;
}
const sin = a => Math.sin(a * D), cos = a => Math.cos(a * D);
function seg(g, p, q, w, h, y) {
	const dx = q[0] - p[0], dz = q[1] - p[1], L = Math.hypot(dx, dz);
	box(g, [(p[0] + q[0]) / 2, y, (p[1] + q[1]) / 2], [w, h, L * 1.04], [0, Math.atan2(dx, dz) / D, 0]);
}
/** A horizontal ring round the group origin at height y (cnt segments). */
function ring(g, R, cnt, w, h, y, phase = 0) {
	const o = g.origin, pts = [];
	for (let i = 0; i <= cnt; i++) { const a = phase + i * 360 / cnt; pts.push([o[0] + R * sin(a), o[2] + R * cos(a)]); }
	for (let i = 0; i < cnt; i++) seg(g, pts[i], pts[i + 1], w, h, y);
}
/** A straight bar between two 3D points. */
function bar(g, p, q, w) {
	const c = [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2], d = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...d);
	box(g, c, [w, L * 1.04, w], [Math.atan2(Math.hypot(d[0], d[2]), d[1]) / D, Math.atan2(d[0], d[2]) / D, 0]);
}
/**
 * A mirror pane facing +Z/-Z in its own group: a glass sheet w x h, a fine silver frame, a diagonal sheen bar and two
 * bright corner studs. The group is placed at (x, y, z) and turned by yaw (degrees, about Y) and tilt (about X).
 */
function keys(anim, g, channel, list) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, interp] of list) ba.addKeyframe({ channel, time: t, interpolation: interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : (name === 'form' ? 'once' : 'hold'), snapping: 60 }).add(false);
}
function spin(anim, g, len, axis, sign = 1, from = [0, 0, 0]) {
	const v = k => { const r = from.slice(); r[axis] += sign * 360 * k; return r; };
	keys(anim, g, 'rotation', [[0, v(0)], [len / 2, v(0.5)], [len, v(1)]]);
}
async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name;
	Project.model_identifier = name;
	Project.geometry_name = name;
	n = 0;
}
function save(name, bounds) {
	Project.visible_box = bounds;
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + name + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\' + name + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	const path = ROOT + 'blockbench\\' + name + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
}

/** A rough ball of cubes (radius r, centre c) in group g: a stack of rounded slices. */
function ball(g, c, r, slices = 5) {
	for (let i = 0; i < slices; i++) {
		const y = -r + (i + 0.5) * (2 * r / slices), w = 2 * Math.sqrt(Math.max(0, r * r - y * y));
		box(g, [c[0], c[1] + y, c[2]], [w, 2 * r / slices + 0.02, w * 0.72]);
		box(g, [c[0], c[1] + y, c[2]], [w * 0.72, 2 * r / slices + 0.02, w]);
	}
}

// ---------------------------------------------------------------- vial: a round-bottomed flask with coloured liquid, a cork and a brass collar
async function vial() {
	await project('alchemy_vial');
	const root = grp('vial', null, [0, 0, 0]);
	const glass = grp('glass_body', root, [0, 0, 0]);
	ball(glass, [0, -0.6, 0], 2.6, 5);
	box(glass, [0, 2.6, 0], [1.4, 2.6, 1.4]);
	const liq = grp('liquid', root, [0, 0, 0]);
	ball(liq, [0, -1, 0], 2.1, 4);
	const hot = grp('hot_glint', root, [0, 0, 0]);
	box(hot, [-1.2, 0.3, -1.6], [0.4, 1.2, 0.2]);
	const collar = grp('metal_collar', root, [0, 0, 0]);
	box(collar, [0, 3.3, 0], [1.9, 0.5, 1.9]);
	const cork = grp('cork', root, [0, 0, 0]);
	box(cork, [0, 4.3, 0], [1.2, 1.4, 1.2]);
	let a = clip('form', 0.05, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.05, [1, 1, 1]]]);
	a = clip('loop', 0.6, true);
	keys(a, root, 'rotation', [[0, [0, 0, 0]], [0.3, [180, 90, 40]], [0.6, [360, 180, 80]]]);
	a = clip('end', 0.1, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.1, [0, 0, 0]]]);
	save('alchemy_vial', [0.5, 0.5, 0]);
}

// ---------------------------------------------------------------- cauldron: an iron witch's cauldron on three feet, a brass band, bubbling liquid
async function cauldron() {
	await project('alchemy_cauldron');
	const root = grp('cauldron', null, [0, 0, 0]);
	const iron = grp('iron_pot', root, [0, 0, 0]);
	// the belly: slices widening then narrowing toward the rim
	const prof = [[2, 5], [3.5, 6.4], [5, 7.2], [6.5, 7.6], [8, 7.5], [9.5, 7.0], [11, 6.4]];
	for (const [y, r] of prof) { ring(iron, r, 20, 1.4, 1.6, y); }
	box(iron, [0, 1.6, 0], [9, 0.8, 9]);
	const rim = grp('iron_rim', root, [0, 0, 0]); ring(rim, 7.0, 24, 1.6, 0.9, 12.1);
	for (const a of [30, 150, 270]) { const x = 5.5 * sin(a), z = 5.5 * cos(a); box(iron, [x, 0.8, z], [1.6, 2, 1.6]); }
	const band = grp('metal_band', root, [0, 0, 0]); ring(band, 7.75, 24, 0.5, 1.2, 7.8);
	for (const a of [0, 120, 240]) box(band, [7.9 * sin(a), 7.8, 7.9 * cos(a)], [1.4, 1.4, 1.4], [45, a, 45]);
	const liq = grp('liquid_surface', root, [0, 11.2, 0]);
	box(liq, [0, 11.2, 0], [11.6, 0.5, 11.6]); box(liq, [0, 11.2, 0], [9.5, 0.5, 13]); box(liq, [0, 11.2, 0], [13, 0.5, 9.5]);
	const B = [];
	for (let i = 0; i < 6; i++) {
		const a = i * 60 + 15, r = 1.5 + (i % 3) * 1.6, g = grp('hot_bubble' + i, root, [r * sin(a), 11.6, r * cos(a)]);
		box(g, [r * sin(a), 11.6, r * cos(a)], [1.1 + (i % 2) * 0.5, 1.1 + (i % 2) * 0.5, 1.1 + (i % 2) * 0.5]);
		B.push(g);
	}
	const drip = grp('liquid_drip', root, [0, 0, 0]);
	box(drip, [6.6, 11.8, 0], [1, 1.2, 1.4]); box(drip, [7.3, 10.6, 0.2], [0.7, 1.6, 0.8]);
	let a = clip('form', 0.4, false);
	keys(a, root, 'scale', [[0, [0.2, 0, 0.2]], [0.3, [1.08, 1.1, 1.08], 'catmullrom'], [0.4, [1, 1, 1]]]);
	keys(a, root, 'position', [[0, [0, -8, 0]], [0.3, [0, 0.5, 0]], [0.4, [0, 0, 0]]]);
	a = clip('loop', 1.2, true);
	B.forEach((g, i) => {
		const t0 = (i * 0.2) % 1.2;
		keys(a, g, 'position', [[0, [0, 0, 0]], [t0, [0, 0, 0]], [Math.min(1.2, t0 + 0.5), [0, 2.2, 0]], [1.2, [0, 0, 0]]]);
		keys(a, g, 'scale', [[0, [1, 1, 1]], [t0, [0.4, 0.4, 0.4]], [Math.min(1.2, t0 + 0.45), [1.3, 1.3, 1.3]], [Math.min(1.2, t0 + 0.5), [0, 0, 0]], [1.2, [1, 1, 1]]]);
	});
	keys(a, liq, 'position', [[0, [0, 0, 0]], [0.6, [0, 0.4, 0]], [1.2, [0, 0, 0]]]);
	keys(a, liq, 'rotation', [[0, [0, 0, 0]], [1.2, [0, 90, 0]]]);
	a = clip('end', 0.4, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.4, [0.3, 0, 0.3]]]);
	keys(a, root, 'position', [[0, [0, 0, 0]], [0.4, [0, -6, 0]]]);
	save('alchemy_cauldron', [1.5, 1.5, 0]);
}

// ---------------------------------------------------------------- circle: a transmutation circle (radius 16 px = 1 block)
// An outer glowing ring, a square set inside it, an inner ring and a triangle, short marks round the rim, a bright centre.
async function circle() {
	await project('alchemy_circle');
	const root = grp('circle', null, [0, 0, 0]);
	const outer = grp('hot_outer', root, [0, 0, 0]); ring(outer, 16, 72, 0.45, 0.12, 0.08); ring(outer, 14.8, 64, 0.2, 0.12, 0.08, 3);
	const marks = grp('liquid_marks', root, [0, 0, 0]);
	for (let i = 0; i < 24; i++) { const a = i * 15; box(marks, [15.4 * sin(a), 0.08, 15.4 * cos(a)], [0.3, 0.1, i % 3 ? 0.7 : 1.2], [0, a, 0]); }
	const sq = grp('liquid_square', root, [0, 0, 0]);
	const P = [0, 90, 180, 270].map(a => [14.6 * sin(a + 45), 14.6 * cos(a + 45)]);
	for (let i = 0; i < 4; i++) seg(sq, P[i], P[(i + 1) % 4], 0.3, 0.1, 0.07);
	const inner = grp('hot_inner', root, [0, 0, 0]); ring(inner, 10.3, 48, 0.3, 0.1, 0.08);
	const tri = grp('liquid_triangle', root, [0, 0, 0]);
	const T = [0, 120, 240].map(a => [10.1 * sin(a + 180), 10.1 * cos(a + 180)]);
	for (let i = 0; i < 3; i++) seg(tri, T[i], T[(i + 1) % 3], 0.28, 0.1, 0.07);
	const core = grp('hot_core', root, [0, 0, 0]); ring(core, 2.4, 16, 0.3, 0.12, 0.09); box(core, [0, 0.1, 0], [1.2, 0.15, 1.2], [0, 45, 0]);
	let a = clip('form', 0.5, false);
	keys(a, root, 'scale', [[0, [0.05, 1, 0.05]], [0.35, [1.08, 1, 1.08], 'catmullrom'], [0.5, [1, 1, 1]]]);
	keys(a, root, 'rotation', [[0, [0, -120, 0]], [0.5, [0, 0, 0]]]);
	keys(a, tri, 'scale', [[0, [0, 1, 0]], [0.3, [0, 1, 0]], [0.5, [1, 1, 1]]]);
	a = clip('loop', 8, true);
	spin(a, root, 8, 1, 1);
	spin(a, tri, 4, 1, -1);
	keys(a, core, 'scale', [[0, [1, 1, 1]], [1, [1.4, 1, 1.4]], [2, [1, 1, 1]], [3, [1.4, 1, 1.4]], [4, [1, 1, 1]], [5, [1.4, 1, 1.4]], [6, [1, 1, 1]], [7, [1.4, 1, 1.4]], [8, [1, 1, 1]]]);
	a = clip('end', 0.4, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.4, [1.3, 1, 1.3]]]);
	save('alchemy_circle', [2.5, 0.5, 0]);
}

// ---------------------------------------------------------------- stone: the Philosopher's Stone, a faceted red gem with two brass rings
async function stone() {
	await project('alchemy_stone');
	const root = grp('stone', null, [0, 0, 0]);
	const gem = grp('hot_gem', root, [0, 0, 0]);
	box(gem, [0, 0, 0], [3, 3, 3], [45, 0, 45]); box(gem, [0, 0, 0], [3.4, 2.2, 2.2], [0, 45, 0]); box(gem, [0, 0, 0], [2.2, 3.8, 2.2], [0, 45, 0]);
	const core = grp('dark_core', root, [0, 0, 0]); box(core, [0, 0, 0], [1.6, 1.6, 1.6], [45, 45, 0]);
	const r1 = grp('metal_ring1', root, [0, 0, 0], [70, 0, 0]); ring(r1, 5, 28, 0.35, 0.35, 0);
	const r2 = grp('metal_ring2', root, [0, 0, 0], [0, 0, 70]); ring(r2, 5.8, 32, 0.3, 0.3, 0);
	const motes = grp('hot_motes', root, [0, 0, 0]);
	for (let i = 0; i < 4; i++) { const a = i * 90; box(motes, [7 * sin(a), (i % 2 ? 1 : -1), 7 * cos(a)], [0.6, 0.6, 0.6], [45, 0, 45]); }
	let a = clip('form', 1, false);
	keys(a, root, 'scale', [[0, [0, 0, 0]], [0.6, [1.3, 1.3, 1.3], 'catmullrom'], [1, [1, 1, 1]]]);
	keys(a, root, 'position', [[0, [0, -10, 0]], [0.7, [0, 0, 0], 'catmullrom']]);
	a = clip('loop', 4, true);
	spin(a, gem, 4, 1, 1);
	spin(a, r1, 2, 1, 1, [70, 0, 0]);
	spin(a, r2, 3, 1, -1, [0, 0, 70]);
	spin(a, motes, 4, 1, -1);
	keys(a, root, 'position', [[0, [0, 0, 0]], [2, [0, 1, 0]], [4, [0, 0, 0]]]);
	a = clip('end', 0.6, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.2, [1.4, 1.4, 1.4]], [0.6, [0, 0, 0]]]);
	save('alchemy_stone', [1, 1, 0]);
}

// ---------------------------------------------------------------- statue: a cracked stone shell closing round a creature (2 blocks tall at scale 1)
async function statue() {
	await project('alchemy_statue');
	const root = grp('statue', null, [0, 0, 0]);
	const plates = [];
	// eight plates round a 10 px wide body, two tiers, gaps between them read as cracks
	for (let tier = 0; tier < 2; tier++) for (let i = 0; i < 4; i++) {
		const a = i * 90, y = tier ? 22 : 8, h = tier ? 14 : 15;
		const g = grp('stone_p' + tier + i, root, [5.5 * sin(a), y, 5.5 * cos(a)], [0, a, 0]);
		box(g, [5.5 * sin(a), y, 5.5 * cos(a)], [10.5, h, 1.4]);
		const crk = grp('dark_c' + tier + i, g, [5.5 * sin(a), y, 5.5 * cos(a)]);
		box(crk, [5.5 * sin(a) + 0.8 * cos(a), y + 1, 5.5 * cos(a) - 0.8 * sin(a)], [0.3, h * 0.7, 1.5], [0, a, 18]);
		plates.push(g);
	}
	const cap = grp('stone_cap', root, [0, 30, 0]); box(cap, [0, 30.5, 0], [9, 2, 9]); box(cap, [0, 32, 0], [6, 1.5, 6]);
	const base = grp('stone_base', root, [0, 0, 0]); box(base, [0, 0.5, 0], [13, 1, 13]);
	let a = clip('form', 0.5, false);
	plates.forEach((g, i) => { const o = g.origin; keys(a, g, 'position', [[0, [o[0] * 1.2, 2, o[2] * 1.2]], [0.3 + (i % 4) * 0.04, [0, 0, 0], 'catmullrom'], [0.5, [0, 0, 0]]]); });
	keys(a, cap, 'position', [[0, [0, 8, 0]], [0.35, [0, 8, 0]], [0.5, [0, 0, 0]]]);
	a = clip('loop', 2, true);
	keys(a, root, 'position', [[0, [0, 0, 0]], [1, [0.15, 0, 0]], [2, [0, 0, 0]]]);
	a = clip('end', 0.5, false);
	plates.forEach((g, i) => { const o = g.origin; keys(a, g, 'position', [[0, [0, 0, 0]], [0.5, [o[0] * 0.8, -6 - (i % 3), o[2] * 0.8]]]); keys(a, g, 'rotation', [[0, g.rotation.slice()], [0.5, [40 * (i % 2 ? 1 : -1), g.rotation[1], 30]]]); });
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.4, [1, 1, 1]], [0.5, [0.2, 0.2, 0.2]]]);
	save('alchemy_statue', [1, 2.2, 0]);
}

// ---------------------------------------------------------------- puddle: a spreading, bubbling pool of reacting liquid (radius 16 px = 1 block)
async function puddle() {
	await project('alchemy_puddle');
	const root = grp('puddle', null, [0, 0, 0]);
	const liq = grp('liquid_pool', root, [0, 0, 0]);
	for (let i = 0; i < 9; i++) { const a = i * 40, r = i ? 9 + (i % 3) * 2.5 : 0, s = i ? 8 + (i % 2) * 3 : 18; box(liq, [r * sin(a), 0.1, r * cos(a)], [s, 0.2, s * 0.8], [0, a, 0]); }
	const rim = grp('dark_rim', root, [0, 0, 0]);
	for (let i = 0; i < 9; i++) { const a = i * 40 + 20, r = 13.5; box(rim, [r * sin(a), 0.05, r * cos(a)], [5, 0.12, 3], [0, a, 0]); }
	const B = [];
	for (let i = 0; i < 7; i++) { const a = i * 51, r = 3 + (i % 3) * 3.5, g = grp('hot_b' + i, root, [r * sin(a), 0.5, r * cos(a)]); box(g, [r * sin(a), 0.6, r * cos(a)], [1.2, 1.2, 1.2]); B.push(g); }
	let a = clip('form', 0.3, false);
	keys(a, root, 'scale', [[0, [0.3, 1, 0.3]], [0.3, [1, 1, 1], 'catmullrom']]);
	a = clip('loop', 1, true);
	B.forEach((g, i) => { const t0 = (i * 0.14) % 1; keys(a, g, 'scale', [[0, [0, 0, 0]], [t0, [0, 0, 0]], [Math.min(1, t0 + 0.3), [1.4, 1.4, 1.4]], [Math.min(1, t0 + 0.34), [0, 0, 0]], [1, [0, 0, 0]]]); });
	keys(a, liq, 'rotation', [[0, [0, 0, 0]], [1, [0, 8, 0]]]);
	a = clip('end', 0.4, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.4, [0.6, 0.2, 0.6]]]);
	save('alchemy_puddle', [2.2, 0.3, 0]);
}

// ---------------------------------------------------------------- homunculus: a little glass flask-creature with a cork head, glowing eyes and brass arms
async function homunculus() {
	await project('alchemy_homunculus');
	const root = grp('homunculus', null, [0, 0, 0]);
	const body = grp('glass_body', root, [0, 4, 0]); ball(body, [0, 3.5, 0], 3, 5); box(body, [0, 7.2, 0], [2.2, 1.6, 2.2]);
	const liq = grp('liquid_inner', root, [0, 3, 0]); ball(liq, [0, 3, 0], 2.3, 4);
	const head = grp('cork_head', root, [0, 9, 0]); box(head, [0, 9.2, 0], [2.8, 2.4, 2.8]);
	const eyes = grp('hot_eyes', head, [0, 9.4, -1.45]); box(eyes, [-0.65, 9.4, -1.45], [0.5, 0.5, 0.2]); box(eyes, [0.65, 9.4, -1.45], [0.5, 0.5, 0.2]);
	const armL = grp('metal_arm_l', root, [3, 5, 0]); box(armL, [3.9, 4.2, 0], [0.5, 2.6, 0.5], [0, 0, 20]); box(armL, [4.4, 2.9, 0], [0.9, 0.9, 0.9]);
	const armR = grp('metal_arm_r', root, [-3, 5, 0]); box(armR, [-3.9, 4.2, 0], [0.5, 2.6, 0.5], [0, 0, -20]); box(armR, [-4.4, 2.9, 0], [0.9, 0.9, 0.9]);
	let a = clip('form', 0.4, false);
	keys(a, root, 'scale', [[0, [0, 0, 0]], [0.3, [1.2, 1.2, 1.2], 'catmullrom'], [0.4, [1, 1, 1]]]);
	a = clip('loop', 1.6, true);
	keys(a, root, 'position', [[0, [0, 0, 0]], [0.8, [0, 1.5, 0]], [1.6, [0, 0, 0]]]);
	keys(a, armL, 'rotation', [[0, [0, 0, 0]], [0.4, [-40, 0, 0]], [0.8, [0, 0, 0]], [1.6, [0, 0, 0]]]);
	keys(a, armR, 'rotation', [[0, [0, 0, 0]], [0.8, [0, 0, 0]], [1.2, [-40, 0, 0]], [1.6, [0, 0, 0]]]);
	keys(a, head, 'rotation', [[0, [0, -10, 0]], [0.8, [0, 10, 0]], [1.6, [0, -10, 0]]]);
	a = clip('end', 0.3, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.3, [0, 0, 0]]]);
	save('alchemy_homunculus', [0.8, 1, 0]);
}

// ---------------------------------------------------------------- cloud: a low poison cloud with strands of acid dripping out of it (radius 16 px = 1 block)
async function cloud() {
	await project('alchemy_cloud');
	const root = grp('cloud', null, [0, 0, 0]);
	const puffs = grp('dark_puffs', root, [0, 0, 0]);
	for (let i = 0; i < 10; i++) { const a = i * 36, r = i ? 9 + (i % 2) * 4 : 0, s = i ? 9 + (i % 3) * 2 : 14; box(puffs, [r * sin(a), 1 + (i % 3), r * cos(a)], [s, 4 + (i % 2) * 2, s]); }
	const belly = grp('liquid_belly', root, [0, 0, 0]);
	for (let i = 0; i < 6; i++) { const a = i * 60 + 30, r = 7; box(belly, [r * sin(a), -1, r * cos(a)], [7, 1.2, 7]); }
	const D2 = [];
	for (let i = 0; i < 9; i++) { const a = i * 40, r = 3 + (i % 3) * 4, g = grp('liquid_drip' + i, root, [r * sin(a), -2, r * cos(a)]); box(g, [r * sin(a), -3, r * cos(a)], [0.5, 2.2, 0.5]); D2.push(g); }
	let a = clip('form', 0.6, false);
	keys(a, root, 'scale', [[0, [0.2, 0.3, 0.2]], [0.6, [1, 1, 1], 'catmullrom']]);
	a = clip('loop', 1, true);
	D2.forEach((g, i) => { const t0 = (i * 0.11) % 1; keys(a, g, 'position', [[0, [0, 0, 0]], [t0, [0, 0, 0]], [Math.min(1, t0 + 0.6), [0, -30, 0]], [1, [0, -30, 0]]]); keys(a, g, 'scale', [[0, [1, 1, 1]], [Math.min(1, t0 + 0.55), [1, 1, 1]], [Math.min(1, t0 + 0.6), [0, 0, 0]], [1, [0, 0, 0]]]); });
	keys(a, puffs, 'rotation', [[0, [0, 0, 0]], [1, [0, 6, 0]]]);
	a = clip('end', 0.6, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.6, [1.3, 0.1, 1.3]]]);
	save('alchemy_cloud', [2.5, 1, 0]);
}

const ALL = { vial, cauldron, circle, stone, statue, puddle, homunculus, cloud };
const built = [];
for (const [name, fn] of Object.entries(ALL)) {
	if (typeof AM_ONLY !== 'undefined' && AM_ONLY && !AM_ONLY.includes(name)) continue;
	await fn();
	built.push(name + ':' + Cube.all.length);
}
const back = ModelProject.all.find(p => p.uuid === prev);
if (back) back.select();
return built;
