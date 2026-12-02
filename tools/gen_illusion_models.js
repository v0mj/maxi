// Illusion path constructs for GeckoLib, built in Blockbench: run through the Blockbench MCP eval_code (Blockbench.read this
// file, run it as an async function with IM_ONLY = null or a list of model names). Each model gets its own tab "illusion_<name>",
// bones and the clips "form" (once), "loop" and "end"; it saves blockbench/illusion_<name>.bbmodel and writes
// assets/maxi/geo/illusion_<name>.geo.json and animations/illusion_<name>.animation.json. Units: 1/16 block, y up, front = -Z.
//
// Visual language: mirrors. Thin panes of glass in fine silver frames, slivers and shards of mirror, geometric rings and runes;
// a bright sheen sweeps across the glass. Bone prefixes pick how client/render/IllusionRenderer draws them: glass* = translucent
// lavender-silver pane, frame* = silver, dark* = deep indigo, hot* = bright lavender-white (glowing), glint* = the cyan-white
// sheen (glowing). Bones without a prefix take their parent's. Texture: none (white, tinted).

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
function pane(parent, name, x, y, z, w, h, yaw = 0, tilt = 0, sheen = true) {
	const g = grp(name, parent, [x, y, z], [tilt, yaw, 0]);
	const glass = grp('glass_' + name, g, [x, y, z]);
	box(glass, [x, y, z], [w, h, 0.12]);
	const fr = grp('frame_' + name, g, [x, y, z]);
	const t = 0.45;
	box(fr, [x, y + h / 2, z], [w + t, t, 0.4]); box(fr, [x, y - h / 2, z], [w + t, t, 0.4]);
	box(fr, [x - w / 2, y, z], [t, h, 0.4]); box(fr, [x + w / 2, y, z], [t, h, 0.4]);
	// a pointed crest on top: the panes read as ornate mirrors, not boards
	bar(fr, [x - w / 2, y + h / 2, z], [x, y + h / 2 + w * 0.32, z], 0.35); bar(fr, [x + w / 2, y + h / 2, z], [x, y + h / 2 + w * 0.32, z], 0.35);
	const hot = grp('hot_' + name, g, [x, y, z]);
	box(hot, [x, y + h / 2 + w * 0.32, z], [0.8, 0.8, 0.5], [0, 0, 45]);
	box(hot, [x - w / 2, y - h / 2, z], [0.7, 0.7, 0.5], [0, 0, 45]); box(hot, [x + w / 2, y - h / 2, z], [0.7, 0.7, 0.5], [0, 0, 45]);
	let glint = null;
	if (sheen) {
		glint = grp('glint_' + name, g, [x, y, z]);
		box(glint, [x - w * 0.18, y, z - 0.08], [w * 0.16, h * 0.9, 0.06], [0, 0, 18]);
		box(glint, [x - w * 0.02, y, z - 0.08], [w * 0.05, h * 0.8, 0.06], [0, 0, 18]);
	}
	return { g, glass, fr, hot, glint };
}
/** A mirror shard: a sliver of glass (a thin tilted diamond) with a bright edge, in its own group. */
function shard(parent, name, c, len, wid, rot) {
	const g = grp(name, parent, c, rot);
	const gl = grp('glass_' + name, g, c);
	box(gl, c, [wid, len, 0.12], [0, 0, 0]);
	box(gl, [c[0], c[1] + len * 0.42, c[2]], [wid * 0.55, len * 0.22, 0.12], [0, 0, 0]);
	const e = grp('hot_' + name, g, c);
	box(e, [c[0] - wid / 2, c[1], c[2]], [0.18, len * 0.9, 0.18]);
	return g;
}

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

// ---------------------------------------------------------------- shards: mirror slivers folding into a person's shape, or bursting apart
// At rest the slivers stand round a body-sized column (radius ~6 px, 2..30 px high). "form" brings them in from far out on a
// spiral; "loop" lets them hang and turn; "end" throws them outward, tumbling.
async function shards() {
	await project('illusion_shards');
	const root = grp('shards', null, [0, 0, 0]);
	const S = [];
	for (let i = 0; i < 16; i++) {
		const a = i * 137.5, r = 4.5 + (i % 3) * 1.4, y = 3 + (i * 1.9) % 27;
		const c = [r * sin(a), y, r * cos(a)];
		S.push(shard(root, 's' + i, c, 3 + (i % 4) * 0.9, 1.1 + (i % 3) * 0.35, [((i * 53) % 50) - 25, a, ((i * 31) % 40) - 20]));
	}
	let a = clip('form', 0.6, false);
	S.forEach((g, i) => {
		const o = g.origin, k = 3.2;
		const t0 = (i % 8) * 0.03;
		keys(a, g, 'position', [[0, [o[0] * (k - 1), 6 - (i % 5) * 2, o[2] * (k - 1)]], [t0 + 0.12, [o[0] * (k - 1) * 0.6, 3, o[2] * (k - 1) * 0.6]], [0.5, [0, 0, 0], 'catmullrom'], [0.6, [0, 0, 0]]]);
		keys(a, g, 'rotation', [[0, [g.rotation[0] + 160, g.rotation[1] - 140, g.rotation[2]]], [0.5, g.rotation.slice()], [0.6, g.rotation.slice()]]);
	});
	keys(a, root, 'rotation', [[0, [0, -120, 0]], [0.6, [0, 0, 0]]]);
	a = clip('loop', 2, true);
	spin(a, root, 2, 1, 1);
	S.forEach((g, i) => keys(a, g, 'position', [[0, [0, 0, 0]], [0.5 + (i % 4) * 0.2, [0, 0.6, 0]], [2, [0, 0, 0]]]));
	a = clip('end', 0.5, false);
	S.forEach((g, i) => {
		const o = g.origin, k = 3 + (i % 3);
		keys(a, g, 'position', [[0, [0, 0, 0]], [0.5, [o[0] * k, (o[1] - 14) * 0.5 - 4, o[2] * k]]]);
		keys(a, g, 'rotation', [[0, g.rotation.slice()], [0.5, [g.rotation[0] + 240 * (i % 2 ? 1 : -1), g.rotation[1] + 90, g.rotation[2] + 180]]]);
		keys(a, g, 'scale', [[0, [1, 1, 1]], [0.35, [1, 1, 1]], [0.5, [0.2, 0.2, 0.2]]]);
	});
	save('illusion_shards', [2.5, 2.5, 0]);
}

// ---------------------------------------------------------------- fold: a tall mirror that folds shut where you vanish and opens where you appear
// Two leaves hinged at the middle like a folding mirror, 2 blocks tall; a sheen runs over it; "end" folds both leaves shut.
async function fold() {
	await project('illusion_fold');
	const root = grp('fold', null, [0, 0, 0]);
	const L = grp('leaf_l', root, [0, 16, 0]), Rg = grp('leaf_r', root, [0, 16, 0]);
	const pl = pane(L, 'pl', -4, 16, 0, 8, 30);
	const pr = pane(Rg, 'pr', 4, 16, 0, 8, 30);
	const hinge = grp('hot_hinge', root, [0, 16, 0]);
	box(hinge, [0, 16, 0], [0.5, 31, 0.5]);
	box(hinge, [0, 32.4, 0], [1, 1, 1], [0, 45, 45]);
	const base = grp('dark_base', root, [0, 0, 0]); ring(base, 7, 24, 0.35, 0.12, 0.08);
	let a = clip('form', 0.18, false);
	keys(a, L, 'rotation', [[0, [0, 88, 0]], [0.18, [0, 0, 0], 'catmullrom']]);
	keys(a, Rg, 'rotation', [[0, [0, -88, 0]], [0.18, [0, 0, 0], 'catmullrom']]);
	keys(a, root, 'scale', [[0, [1, 0.6, 1]], [0.18, [1, 1, 1]]]);
	a = clip('loop', 0.6, true);
	for (const p of [pl, pr]) keys(a, p.glint, 'position', [[0, [-4, 0, 0]], [0.6, [5, 0, 0]]]);
	keys(a, L, 'rotation', [[0, [0, 4, 0]], [0.3, [0, -4, 0]], [0.6, [0, 4, 0]]]);
	keys(a, Rg, 'rotation', [[0, [0, -4, 0]], [0.3, [0, 4, 0]], [0.6, [0, -4, 0]]]);
	a = clip('end', 0.2, false);
	keys(a, L, 'rotation', [[0, [0, 0, 0]], [0.2, [0, 88, 0]]]);
	keys(a, Rg, 'rotation', [[0, [0, 0, 0]], [0.2, [0, -88, 0]]]);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.2, [0.1, 1.1, 0.1]]]);
	save('illusion_fold', [1.5, 2.5, 0]);
}

// ---------------------------------------------------------------- prison: a ring of floating ornate mirrors (radius 16 px = 1 block)
// Eight mirrors face inward round the arena, each hovering and turning a little; a silver ring with a band of rune ticks runs
// over their tops; a dark rune circle lies on the ground. "form" raises them out of the ground and turns them in; "end" cracks
// and tips them outward.
async function prison() {
	await project('illusion_prison');
	const root = grp('prison', null, [0, 0, 0]);
	const P = [];
	for (let i = 0; i < 8; i++) {
		const a = i * 45, x = 16 * sin(a), z = 16 * cos(a);
		const holder = grp('m' + i, root, [x, 0, z]);
		// the pane faces the middle: its face normal is Z, so turn it to the angle of its place
		P.push({ holder, p: pane(holder, 'mp' + i, x, 15, z, 9, 18, a, -6) });
	}
	const top = grp('frame_top', root, [0, 0, 0]);
	ring(top, 16, 64, 0.3, 0.3, 28.5);
	const ticks = grp('hot_ticks', root, [0, 0, 0]);
	for (let i = 0; i < 32; i++) { const a = i * 11.25; box(ticks, [16 * sin(a), 28.5, 16 * cos(a)], [0.35, i % 4 ? 0.9 : 2, 0.35], [0, a, 0]); }
	const floor = grp('dark_floor', root, [0, 0, 0]);
	ring(floor, 15, 60, 0.4, 0.1, 0.06); ring(floor, 11, 48, 0.25, 0.1, 0.06);
	for (let k = 0; k < 2; k++) {
		const pts = []; for (let j = 0; j < 4; j++) { const a = k * 45 + j * 90; pts.push([11 * sin(a), 11 * cos(a)]); }
		for (let j = 0; j < 4; j++) seg(floor, pts[j], pts[(j + 1) % 4], 0.22, 0.1, 0.07);
	}
	const fglint = grp('glint_floor', root, [0, 0, 0]); ring(fglint, 13, 52, 0.12, 0.08, 0.09);

	let a = clip('form', 0.7, false);
	P.forEach(({ holder }, i) => {
		const t0 = i * 0.04;
		keys(a, holder, 'position', [[0, [0, -18, 0]], [t0 + 0.35, [0, 1.5, 0], 'catmullrom'], [t0 + 0.5, [0, 0, 0]], [0.7, [0, 0, 0]]]);
		keys(a, holder, 'rotation', [[0, [0, 90, 0]], [t0 + 0.45, [0, 0, 0], 'catmullrom'], [0.7, [0, 0, 0]]]);
	});
	keys(a, top, 'scale', [[0, [0, 1, 0]], [0.45, [0, 1, 0]], [0.65, [1.05, 1, 1.05]], [0.7, [1, 1, 1]]]);
	keys(a, ticks, 'scale', [[0, [0, 0, 0]], [0.5, [0, 0, 0]], [0.7, [1, 1, 1]]]);
	keys(a, floor, 'scale', [[0, [0.1, 1, 0.1]], [0.3, [1, 1, 1]]]);
	a = clip('loop', 4, true);
	P.forEach(({ holder, p }, i) => {
		const ph = (i % 4) * 0.5;
		keys(a, holder, 'position', [[0, [0, 0, 0]], [1 + ph, [0, 1.2, 0]], [3 + ph * 0.5, [0, -0.4, 0]], [4, [0, 0, 0]]]);
		keys(a, holder, 'rotation', [[0, [0, -5, 0]], [2, [0, 5, 0]], [4, [0, -5, 0]]]);
		keys(a, p.glint, 'position', [[0, [-6, 0, 0]], [(0.5 + i * 0.4) % 3.2, [-6, 0, 0]], [((0.5 + i * 0.4) % 3.2) + 0.6, [6, 0, 0]], [4, [6, 0, 0]]]);
	});
	spin(a, ticks, 4, 1, 1);
	spin(a, fglint, 4, 1, -1);
	a = clip('end', 0.6, false);
	P.forEach(({ holder }, i) => {
		const a2 = i * 45;
		keys(a, holder, 'rotation', [[0, [0, 0, 0]], [0.12, [6, 4, 0]], [0.5, [-70, 25 * (i % 2 ? 1 : -1), 0]]]);
		keys(a, holder, 'position', [[0, [0, 0, 0]], [0.5, [sin(a2) * 6, -6, cos(a2) * 6]]]);
		keys(a, holder, 'scale', [[0, [1, 1, 1]], [0.4, [1, 1, 1]], [0.6, [0.3, 0.3, 0.3]]]);
	});
	keys(a, top, 'scale', [[0, [1, 1, 1]], [0.2, [1.2, 1, 1.2]], [0.4, [0, 1, 0]]]);
	keys(a, floor, 'scale', [[0, [1, 1, 1]], [0.6, [1.4, 1, 1.4]]]);
	save('illusion_prison', [3, 3, 0]);
}

// ---------------------------------------------------------------- crown: the mastery (on the player, feet at 0, 32 px tall)
// A floating crown of seven tall mirror slivers leaning outward over the head round a silver band, a bright gem; two eye
// glints at the face; six mirror fragments orbiting the chest; a faint dark ring of distortion at the waist.
async function crown() {
	await project('illusion_crown');
	const root = grp('crown_root', null, [0, 0, 0]);
	const cr = grp('crown', root, [0, 37, 0]);
	const band = grp('frame_band', cr, [0, 37, 0]); ring(band, 4.6, 28, 0.4, 0.5, 36); ring(band, 4.9, 28, 0.2, 0.2, 37.2, 6);
	const blades = grp('blades', cr, [0, 37, 0]);
	for (let i = 0; i < 7; i++) {
		const a = i * 360 / 7, h = i % 2 ? 4.5 : 6.5, c = [4.6 * sin(a), 36.5 + h / 2, 4.6 * cos(a)];
		shard(blades, 'b' + i, c, h, 1.6, [0, a, 0]).rotation = [0, a, 0];
		// lean the sliver out from the band
		const g = Group.all.find(x => x.name === 'b' + i); g.rotation = [-14, a, 0];
	}
	const gem = grp('hot_gem', cr, [0, 37, -4.8]); box(gem, [0, 37, -4.8], [1.2, 1.2, 0.6], [0, 0, 45]);
	const eyes = grp('hot_eyes', root, [0, 28.5, -4.15]);
	box(eyes, [-1.6, 28.5, -4.15], [1.1, 0.5, 0.2]); box(eyes, [1.6, 28.5, -4.15], [1.1, 0.5, 0.2]);
	const orb = grp('orbit', root, [0, 18, 0]);
	const F = [];
	for (let i = 0; i < 6; i++) {
		const a = i * 60, c = [11 * sin(a), 15 + (i % 3) * 3, 11 * cos(a)];
		F.push(shard(orb, 'f' + i, c, 3.4, 1.4, [i * 25, a + 90, 15]));
	}
	const dist = grp('dark_distortion', root, [0, 12, 0]); ring(dist, 8.5, 36, 0.25, 0.25, 12);
	const glint = grp('glint_ring', root, [0, 12, 0]); ring(glint, 8.8, 36, 0.1, 0.1, 12.3, 5);

	let a = clip('form', 1.6, false);
	keys(a, cr, 'scale', [[0, [0, 0, 0]], [0.7, [0, 0, 0]], [1.1, [1.25, 1.25, 1.25], 'catmullrom'], [1.4, [1, 1, 1]]]);
	keys(a, cr, 'position', [[0, [0, -6, 0]], [0.7, [0, -6, 0]], [1.3, [0, 0, 0], 'catmullrom']]);
	keys(a, cr, 'rotation', [[0, [0, -180, 0]], [1.4, [0, 0, 0]]]);
	keys(a, orb, 'scale', [[0, [0.1, 0.1, 0.1]], [0.6, [1.2, 1.2, 1.2], 'catmullrom'], [0.9, [1, 1, 1]]]);
	keys(a, eyes, 'scale', [[0, [0, 0, 0]], [1.2, [0, 0, 0]], [1.35, [1.5, 1.5, 1]], [1.6, [1, 1, 1]]]);
	keys(a, dist, 'scale', [[0, [0.2, 1, 0.2]], [0.5, [1.3, 1, 1.3]], [1, [1, 1, 1]]]);
	a = clip('loop', 4, true);
	spin(a, orb, 4, 1, 1);
	F.forEach((g, i) => keys(a, g, 'position', [[0, [0, 0, 0]], [1 + (i % 3) * 0.6, [0, 1.4, 0]], [4, [0, 0, 0]]]));
	keys(a, cr, 'position', [[0, [0, 0, 0]], [2, [0, 0.8, 0]], [4, [0, 0, 0]]]);
	keys(a, blades, 'rotation', [[0, [0, 0, 0]], [4, [0, 51.43, 0]]]);
	keys(a, eyes, 'scale', [[0, [1, 1, 1]], [1.9, [1, 1, 1]], [2, [1, 0.1, 1]], [2.1, [1, 1, 1]], [4, [1, 1, 1]]]);
	spin(a, glint, 2, 1, -1);
	a = clip('end', 0.8, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.2, [1.1, 1.1, 1.1]], [0.8, [0, 0, 0]]]);
	save('illusion_crown', [2.5, 3, 0]);
}

// ---------------------------------------------------------------- sigil: the mark of Reality Misdirection (radius 8 px at size 1)
// Two silver rings with an inscribed eight-pointed star of two squares, a small glass diamond in the middle and four mirror points round the
// rim, lying flat and turning over the marked foe.
async function sigil() {
	await project('illusion_sigil');
	const root = grp('sigil', null, [0, 0, 0]);
	const outer = grp('frame_outer', root, [0, 0, 0]); ring(outer, 8, 40, 0.35, 0.25, 0);
	const inner = grp('frame_inner', root, [0, 0, 0]); ring(inner, 5.6, 32, 0.22, 0.2, 0, 4);
	const star = grp('hot_star', root, [0, 0, 0]);
	for (let k = 0; k < 2; k++) {
		const pts = []; for (let j = 0; j < 4; j++) { const a = k * 45 + j * 90; pts.push([7.4 * sin(a), 7.4 * cos(a)]); }
		for (let j = 0; j < 4; j++) seg(star, pts[j], pts[(j + 1) % 4], 0.22, 0.16, 0.05);
	}
	const core = grp('glass_core', root, [0, 0, 0]); box(core, [0, 0.2, 0], [2.4, 0.15, 2.4], [0, 45, 0]);
	const pts = grp('points', root, [0, 0, 0]);
	for (let i = 0; i < 4; i++) { const a = i * 90 + 45; shard(pts, 'p' + i, [9.5 * sin(a), 0.6, 9.5 * cos(a)], 2.2, 0.9, [90, a, 0]); }
	const glint = grp('glint_sweep', root, [0, 0, 0]); ring(glint, 6.8, 30, 0.12, 0.1, 0.1, 9);
	let a = clip('form', 0.35, false);
	keys(a, root, 'scale', [[0, [0, 0, 0]], [0.25, [1.2, 1.2, 1.2], 'catmullrom'], [0.35, [1, 1, 1]]]);
	keys(a, root, 'rotation', [[0, [0, -200, 0]], [0.35, [0, 0, 0]]]);
	a = clip('loop', 3, true);
	spin(a, root, 6, 1, 1);
	keys(a, root, 'rotation', [[0, [0, 0, 0]], [3, [0, 180, 0]]]);
	spin(a, inner, 1.5, 1, -1);
	spin(a, glint, 1, 1, 1);
	keys(a, star, 'scale', [[0, [1, 1, 1]], [1.5, [1.08, 1, 1.08]], [3, [1, 1, 1]]]);
	a = clip('end', 0.3, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.1, [1.3, 1.3, 1.3]], [0.3, [0, 0, 0]]]);
	save('illusion_sigil', [1.5, 0.5, 0]);
}

const ALL = { shards, fold, prison, crown, sigil };
const built = [];
for (const [name, fn] of Object.entries(ALL)) {
	if (typeof IM_ONLY !== 'undefined' && IM_ONLY && !IM_ONLY.includes(name)) continue;
	await fn();
	built.push(name + ':' + Cube.all.length);
}
const back = ModelProject.all.find(p => p.uuid === prev);
if (back) back.select();
return built;
