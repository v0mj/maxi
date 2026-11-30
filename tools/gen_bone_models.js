// Bone path models for GeckoLib, built in Blockbench: run through the Blockbench MCP eval_code (it reads this file with
// Blockbench.read). Each model gets its own tab "bone_<name>", its bones and clips, then is saved to
// blockbench/bone_<name>.bbmodel and written to assets/maxi/geo/bone_<name>.geo.json + animations/bone_<name>.animation.json.
// Units: 1/16 block, y up, front = -Z.
//
// Materials by bone-name prefix (client/render/BoneRenderer): bone* = ivory bone (bone block texture, lit by the world),
// dark* = blackened bone, glow* = pale spectral glow (additive + bloom), red* = crimson glow in the cracks.
// Every cube sits in a material bone, and material bones have no material children of another kind; bones without a
// prefix are only joints for the clips.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const D = Math.PI / 180;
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
/** A bar from p to q (3D), w thick (d deep, default w). Rotation X then Y (Blockbench ZYX order). */
function seg(g, p, q, w, d = w, over = 1.06) {
	const v = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...v);
	const a = Math.acos(Math.max(-1, Math.min(1, v[1] / L))) / D, b = Math.atan2(v[0], v[2]) / D;
	return box(g, [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2], [w, L * over, d], [a, b, 0]);
}
/** A tapering chain of bars through the points, widths from w0 to w1. */
function chain(g, pts, w0, w1, knuckle) {
	for (let i = 0; i < pts.length - 1; i++) {
		const w = w0 + (w1 - w0) * i / Math.max(1, pts.length - 2);
		seg(g, pts[i], pts[i + 1], w);
		if (knuckle && i > 0) box(knuckle, pts[i], [w * 1.35, w * 1.35, w * 1.35], [45, 45, 0]);
	}
}
/** A point on a quadratic curve p0 -> c -> p1. */
const quad = (p0, c, p1, t) => [0, 1, 2].map(i => (1 - t) * (1 - t) * p0[i] + 2 * (1 - t) * t * c[i] + t * t * p1[i]);
const curve = (p0, c, p1, k) => Array.from({ length: k + 1 }, (_, i) => quad(p0, c, p1, i / k));
const mx = p => [-p[0], p[1], p[2]];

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
	Project.name = name;
	Project.model_identifier = name;
	Project.geometry_name = name;
	n = 0;
}
function save(name, bounds) {
	Project.visible_box = bounds.map(v => Math.ceil(v / 16 * 10) / 10);
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + name + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\' + name + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	const path = ROOT + 'blockbench\\' + name + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
}

// ---------------------------------------------------------------- the spine glaive: a vertebral column with a fang for a head
// Item frame like the light blade: the right hand holds near y = -2, the head points up +Y, tip at y = 36.
async function glaive() {
	await project('bone_glaive');
	const root = grp('glaive');
	const spine = grp('bone_spine', root), discs = grp('dark_discs', root), grip = grp('dark_grip', root);
	// wrapped grip
	box(grip, [0, -2.5, 0], [1.5, 11, 1.5]);
	for (let y = -7.5; y <= 2.5; y += 2) box(grip, [0, y, 0], [1.9, 0.5, 1.9], [0, 45, 0]);
	// vertebrae above and below the grip, each with its spinous process and two transverse processes
	const vert = (y, s) => {
		box(spine, [0, y, 0], [2.3 * s, 1.5, 2.3 * s], [0, 45, 0]);
		seg(spine, [0, y, 0.6 * s], [0, y - 1.1 * s, 2.6 * s], 0.6 * s, 1);
		seg(spine, [0.8 * s, y + 0.2, 0], [2.2 * s, y - 0.5, 0.5], 0.55 * s, 0.7);
		seg(spine, [-0.8 * s, y + 0.2, 0], [-2.2 * s, y - 0.5, 0.5], 0.55 * s, 0.7);
		box(discs, [0, y + 1.05, 0], [1.7 * s, 0.6, 1.7 * s]);
	};
	for (let y = 4.2; y < 19; y += 2.3) vert(y, 1 - (y - 4) * 0.012);
	for (let y = -9.8; y > -17; y -= 2.3) vert(y, 0.85);
	// pommel: a small skull, eyes glowing
	const skull = grp('bone_pommel', root), sk = grp('dark_pommel', root), eyes = grp('red_pommel', root);
	box(skull, [0, -19.4, 0], [3.2, 2.8, 3.4]);
	box(skull, [0, -21.3, -0.4], [2.4, 1.2, 2.4]);
	box(sk, [0.75, -19.2, -1.75], [1, 1, 0.3]);
	box(sk, [-0.75, -19.2, -1.75], [1, 1, 0.3]);
	box(eyes, [0.75, -19.2, -1.85], [0.45, 0.45, 0.2]);
	box(eyes, [-0.75, -19.2, -1.85], [0.45, 0.45, 0.2]);
	// collar and two barbs curving up like a crossguard
	const head = grp('bone_head', root), headDark = grp('dark_head', root), cracks = grp('red_cracks', root);
	box(head, [0, 20, 0], [3.2, 2.2, 3.2], [0, 45, 0]);
	box(headDark, [0, 21.3, 0], [2.6, 0.6, 2.6]);
	for (const s of [1, -1]) chain(head, curve([s * 1.4, 20.4, 0], [s * 5.5, 20.5, 0], [s * 4.6, 27, 0.2], 4), 1.1, 0.4);
	// the fang: a long curved blade, flat in X-Y, edges to the sides
	const ys = [21.5, 24, 27, 30, 33, 35.4], ws = [3.4, 4.2, 3.9, 3.1, 1.9, 0.6];
	for (let i = 0; i < ys.length; i++) {
		const bend = 0.04 * Math.pow(ys[i] - 21, 1.4);
		box(head, [bend, ys[i] + 1.3, 0], [ws[i], 3.2, 0.7], [0, 0, -bend * 2]);
	}
	box(head, [0.5, 37, 0], [0.35, 1.2, 0.4], [0, 0, -6]);
	box(headDark, [0.25, 28.5, 0], [0.55, 13, 0.9]);
	// a crimson crack down the fang, zigzag
	seg(cracks, [0.1, 22.5, 0], [0.7, 26.5, 0], 0.22, 0.95);
	seg(cracks, [0.7, 26.5, 0], [0.2, 30.5, 0], 0.22, 0.95);
	seg(cracks, [0.2, 30.5, 0], [0.9, 34, 0], 0.18, 0.95);
	seg(cracks, [0.7, 26.5, 0], [1.9, 28, 0], 0.16, 0.95);
	const glow = grp('glow_core', root);
	box(glow, [0, 20, 0], [1.1, 1.1, 3.5]);
	// built at a size that reads well in Blockbench; in the hand it is 2.4 blocks: scaled about the right hand (y = -4)
	// and moved up 10 px, so the hand grips it near the butt (only the pommel behind it: a longer butt would run through
	// the body, tools/check_glaive.js)
	const K = 0.68, H = -4, UP = 10;
	for (const c of Cube.all) {
		const f = v => [v[0] * K, H + (v[1] - H) * K + UP, v[2] * K];
		c.from = f(c.from); c.to = f(c.to); c.origin = f(c.origin);
	}
	for (const g of Group.all) g.origin = [g.origin[0] * K, H + (g.origin[1] - H) * K + UP, g.origin[2] * K];
	Canvas.updateAll();
	const a = clip('loop', 2, true);
	keys(a, glow, 'scale', [[0, [1, 1, 1]], [1, [1.25, 1.25, 1.25]], [2, [1, 1, 1]]]);
	save('bone_glaive', [6, 60, 6]);
}

// ---------------------------------------------------------------- the bone pillar: a massive curved spike torn out of the ground
// Base on y = 0, 3 blocks high at size 1. The renderer drives it up out of the ground.
async function pillar() {
	await project('bone_pillar');
	const root = grp('pillar');
	const b = grp('bone_shaft', root), d = grp('dark_ridges', root), r = grp('red_cracks', root), rub = grp('dark_rubble', root), rub2 = grp('bone_rubble', root);
	const N = 12, H = 48;
	const at = i => { const t = i / N; return [Math.pow(t, 2.2) * 6, t * H, Math.pow(t, 2) * -2]; };
	for (let i = 0; i < N; i++) {
		const t = i / N, w = 11 * Math.pow(1 - t, 0.85) + 0.9, p = at(i), q = at(i + 1);
		const cube = seg(b, p, q, w, w * 0.82, 1.12);
		cube.rotation[2] = i * 11;
		// ridges on two corners
		if (i < N - 2) {
			seg(d, [p[0] + w * 0.45, p[1], p[2]], [q[0] + w * 0.38, q[1], q[2]], 0.9, 0.9);
			seg(d, [p[0] - w * 0.42, p[1], p[2] + w * 0.1], [q[0] - w * 0.36, q[1], q[2] + w * 0.1], 0.7, 0.7);
		}
	}
	box(b, [at(N)[0], H + 1.2, at(N)[2]], [0.7, 3, 0.7], [0, 0, -12]);
	// crimson cracks spiralling up the shaft
	for (let k = 0; k < 3; k++) {
		const pts = [];
		for (let i = 0; i <= 7; i++) {
			const t = i / 9, w = 11 * Math.pow(1 - t, 0.85) + 0.9, c = at(t * N), ang = k * 120 + i * 28;
			pts.push([c[0] + Math.sin(ang * D) * w * 0.47, c[1] + 1, c[2] + Math.cos(ang * D) * w * 0.4]);
		}
		chain(r, pts, 0.45, 0.25);
	}
	// side spurs
	seg(b, [3, 8, 0], [10, 15, 2], 2.2);
	seg(b, [10, 15, 2], [13, 22, 3], 1.1);
	seg(b, [-2.5, 5, -2], [-9, 12, -5], 1.9);
	seg(b, [-9, 12, -5], [-11, 18, -7], 0.9);
	// the ground it broke: tilted slabs of rubble round the foot
	for (let k = 0; k < 9; k++) {
		const ang = k * 40 + (k % 2) * 13, rr = 8 + (k % 3);
		box(k % 2 ? rub : rub2, [Math.sin(ang * D) * rr, 0.6, Math.cos(ang * D) * rr], [4 + (k % 3), 1.4, 3], [k % 2 ? -25 : 20, ang, 12]);
	}
	// GeckoLib needs at least one keyframe in every clip
	keys(clip('loop', 1, true), root, 'rotation', [[0, [0, 0, 0]], [1, [0, 0, 0]]]);
	save('bone_pillar', [24, 56, 24]);
}

// ---------------------------------------------------------------- dark fissures in the ground with a crimson glow (radius 16 = 1 block, scaled)
async function cracks() {
	await project('bone_cracks');
	const root = grp('cracks');
	const d = grp('dark_fissures', root), r = grp('red_fissures', root);
	for (let k = 0; k < 9; k++) {
		let a = k * 40 + (k * 17) % 23, rr = 2.5, p = [Math.sin(a * D) * rr, 0.05, Math.cos(a * D) * rr];
		for (let s = 0; s < 4; s++) {
			a += (s % 2 ? 14 : -11);
			rr += 3.4 - s * 0.3;
			const q = [Math.sin(a * D) * rr, 0.05, Math.cos(a * D) * rr];
			const w = 1.3 - s * 0.25;
			seg(d, [p[0], 0.05, p[2]], [q[0], 0.05, q[2]], w, 0.15).rotation[0] = 90;
			const c = seg(r, [p[0], 0.12, p[2]], [q[0], 0.12, q[2]], w * 0.35, 0.12);
			c.rotation[0] = 90;
			p = q;
		}
	}
	box(d, [0, 0.05, 0], [5, 0.12, 5], [0, 45, 0]);
	box(r, [0, 0.12, 0], [2.2, 0.12, 2.2], [0, 45, 0]);
	keys(clip('loop', 1, true), root, 'rotation', [[0, [0, 0, 0]], [1, [0, 0, 0]]]);
	save('bone_cracks', [34, 2, 34]);
}

// ---------------------------------------------------------------- the bone prison: a ribcage closing over its victim
async function prison() {
	await project('bone_prison');
	const root = grp('prison');
	const R = 13, TOP = 34, K = 8;
	const a = clip('rise', 0.6, false);
	for (let i = 0; i < K; i++) {
		const ang = i * 360 / K + 22.5;
		const spin = grp('spin' + i, root, [0, 0, 0], [0, ang, 0]);
		const rib = grp('rib' + i, spin, [0, 0, R]);
		const bone = grp('bone_rib' + i, rib), dark = grp('dark_rib' + i, rib), red = grp('red_rib' + i, rib);
		const pts = [];
		for (let k = 0; k <= 7; k++) {
			const t = k / 7;
			pts.push([Math.sin(t * 6) * 0.6, TOP * Math.sin(t * Math.PI / 2) * (i % 2 ? 0.92 : 1), 2 + (R - 2) * Math.pow(Math.cos(t * Math.PI / 2), 0.75)]);
		}
		chain(bone, pts, 2.4, 1.1, dark);
		seg(red, pts[2], pts[4], 0.35, 0.35, 1);
		seg(dark, [0, -1, R + 0.5], [0, 2, R], 3.4, 2.6);
		// staggered rise with an overshoot: each rib swings up from lying outward
		const d0 = i * 0.035;
		keys(a, rib, 'rotation', [[0, [-100, 0, 0]], [d0 + 0.02, [-100, 0, 0]], [d0 + 0.26, [9, 0, 0], 'catmullrom'], [d0 + 0.36, [-3, 0, 0], 'catmullrom'], [d0 + 0.44, [0, 0, 0], 'catmullrom']]);
	}
	// the knot where the ribs meet, and the shards of ground round the foot
	const knot = grp('knot', root, [0, TOP, 0]);
	const kb = grp('bone_knot', knot), kr = grp('red_knot', knot);
	box(kb, [0, TOP + 0.5, 0], [4, 3, 4], [0, 45, 0]);
	box(kb, [0, TOP + 2.5, 0], [2.2, 3, 2.2], [0, 20, 0]);
	box(kr, [0, TOP + 0.3, 0], [1.6, 1.6, 4.4], [0, 45, 0]);
	keys(a, knot, 'scale', [[0, [0, 0, 0]], [0.32, [0, 0, 0]], [0.46, [1.3, 1.3, 1.3], 'catmullrom'], [0.6, [1, 1, 1], 'catmullrom']]);
	const rub = grp('dark_ring', root);
	for (let k = 0; k < 12; k++) {
		const ang = k * 30 + 9;
		box(rub, [Math.sin(ang * D) * (R + 2), 0.5, Math.cos(ang * D) * (R + 2)], [3, 1.2, 2.2], [-20, ang, 0]);
	}
	const l = clip('loop', 3, true);
	keys(l, knot, 'rotation', [[0, [0, 0, 0]], [3, [0, 360, 0]]]);
	save('bone_prison', [34, 40, 34]);
}

// ---------------------------------------------------------------- bone armour: ribs over the chest, pauldrons, spine plates, orbiting shards
// Fitted to the player model (32 px tall, front -Z); follows the body's yaw.
async function armor() {
	await project('bone_armor');
	const root = grp('armor');
	const ribs = grp('ribs', root), rb = grp('bone_ribs', ribs), rd = grp('dark_ribs', ribs);
	for (const y of [22.5, 20.5, 18.5, 16.5]) for (const s of [1, -1])
		chain(rb, [[s * 0.4, y + 0.4, 2.7], [s * 4.6, y, 1.9], [s * 4.9, y - 0.4, -0.8], [s * 2.8, y - 1, -2.95], [s * 0.7, y - 1.3, -3.05]], 0.95, 0.7);
	box(rd, [0, 19.3, -3.25], [1.3, 8, 0.8]);
	box(rd, [0, 23.5, -3.1], [3, 1, 0.8]);
	const sp = grp('spine', root), sb = grp('bone_spineplates', sp), sr = grp('red_spine', sp);
	for (let y = 12.5; y <= 24; y += 1.9) {
		box(sb, [0, y, 2.6], [2, 1.3, 1.1], [0, 45, 0]);
		seg(sb, [0, y, 2.9], [0, y + 1.6, 5.3], 0.7, 1);
		box(sr, [0, y + 0.95, 2.6], [1.2, 0.45, 1.25]);
	}
	for (const s of [1, -1]) {
		const pa = grp(s > 0 ? 'pauldron_l' : 'pauldron_r', root, [s * 6, 24, 0]);
		const pb = grp('bone_pauldron' + (s > 0 ? 'l' : 'r'), pa), pd = grp('dark_pauldron' + (s > 0 ? 'l' : 'r'), pa), pr = grp('red_pauldron' + (s > 0 ? 'l' : 'r'), pa);
		box(pd, [s * 6.3, 24.4, 0], [5, 1.2, 5], [0, 0, s * 22]);
		box(pb, [s * 6.6, 23.6, 0], [5.6, 0.9, 5.6], [0, 45, s * 22]);
		for (const z of [-1.8, 0, 1.8]) chain(pb, [[s * 7.2, 25, z], [s * 9.6, 28.5 - Math.abs(z) * 0.4, z * 1.2], [s * 11.6, 30.5 - Math.abs(z) * 0.8, z * 1.5]], 1.2, 0.45);
		seg(pr, [s * 5.2, 25.1, -2], [s * 8.6, 23.6, 1.6], 0.3, 0.35);
	}
	const orbit = grp('orbit', root), ob = grp('bone_orbit', orbit), or = grp('red_orbit', orbit);
	for (let k = 0; k < 6; k++) {
		const ang = k * 60, rr = 10 + (k % 2) * 1.5, y = 13 + (k * 7) % 11;
		const c = [Math.sin(ang * D) * rr, y, Math.cos(ang * D) * rr];
		seg(ob, [c[0], c[1] - 1.6, c[2]], [c[0] + 0.6, c[1] + 1.8, c[2] - 0.4], 1.1 - (k % 3) * 0.2);
		box(or, c, [0.5, 0.5, 0.5], [45, 45, 0]);
	}
	const a = clip('assemble', 0.45, false);
	keys(a, ribs, 'position', [[0, [0, 0, -9]], [0.22, [0, 0, 0.6], 'catmullrom'], [0.32, [0, 0, -0.2], 'catmullrom'], [0.4, [0, 0, 0], 'catmullrom']]);
	keys(a, sp, 'position', [[0, [0, 0, 9]], [0.06, [0, 0, 9]], [0.27, [0, 0, -0.5], 'catmullrom'], [0.4, [0, 0, 0], 'catmullrom']]);
	for (const s of [1, -1]) {
		const pa = Group.all.find(g => g.name === (s > 0 ? 'pauldron_l' : 'pauldron_r'));
		keys(a, pa, 'position', [[0, [s * 6, 10, 0]], [0.1, [s * 6, 10, 0]], [0.3, [0, -0.6, 0], 'catmullrom'], [0.42, [0, 0, 0], 'catmullrom']]);
	}
	keys(a, orbit, 'scale', [[0, [2.2, 1, 2.2]], [0.3, [0.92, 1, 0.92], 'catmullrom'], [0.45, [1, 1, 1], 'catmullrom']]);
	const l = clip('loop', 4, true);
	keys(l, orbit, 'rotation', [[0, [0, 0, 0]], [4, [0, 360, 0]]]);
	save('bone_armor', [28, 36, 28]);
}

// ---------------------------------------------------------------- a bone shard: a splinter flying point first (-Z)
async function shard() {
	await project('bone_shard');
	const root = grp('shard');
	const spin = grp('spin', root, [0, 0, 0]);
	const b = grp('bone_splinter', spin), d = grp('dark_splinter', spin), r = grp('red_core', spin);
	box(b, [0, 0, 3.5], [1.8, 1.8, 4], [0, 0, 45]);
	box(b, [0, 0, -0.5], [1.4, 1.4, 4.4], [0, 0, 45]);
	box(b, [0, 0, -4.4], [0.8, 0.8, 3.6], [0, 0, 45]);
	box(b, [0, 0, -6.8], [0.35, 0.35, 1.6], [0, 0, 45]);
	box(d, [0, 0, 5.8], [2.3, 2.3, 0.8], [0, 0, 45]);
	seg(d, [0.6, 0.6, 2], [1.6, 1.6, 4.5], 0.5);
	box(r, [0, 0, 0], [0.55, 0.55, 10]);
	const l = clip('loop', 0.5, true);
	keys(l, spin, 'rotation', [[0, [0, 0, 0]], [0.5, [0, 0, 360]]]);
	save('bone_shard', [8, 8, 16]);
}

// ---------------------------------------------------------------- skeletal wings on the back (also worn by the sovereign)
function wingSide(parent, s) {
	const side = s > 0 ? 'l' : 'r';
	const w = grp('wing_' + side, parent, [s * 2, 22, 3]);
	const b = grp('bone_wing' + side, w), d = grp('dark_wing' + side, w), r = grp('red_wing' + side, w), g = grp('glow_wing' + side, w);
	const sh = [s * 2, 22, 3], el = [s * 9, 26.5, 7], wr = [s * 18, 31, 6.5];
	chain(b, [sh, el], 2, 2, d);
	chain(b, [el, wr], 1.6, 1.6, d);
	box(d, el, [2.6, 2.6, 2.6], [45, 45, 0]);
	box(d, wr, [2.2, 2.2, 2.2], [45, 45, 0]);
	box(r, el, [1, 1, 2.9], [45, 45, 0]);
	box(r, wr, [0.9, 0.9, 2.5], [45, 45, 0]);
	const tips = [[s * 31, 36, 7.5], [s * 33, 25, 8.5], [s * 30, 14, 8.5], [s * 24, 6, 7.5], [s * 16, 4, 6.5]];
	const mids = [];
	for (const tp of tips) {
		const mid = [(wr[0] + tp[0]) / 2 + s * 0.5, (wr[1] + tp[1]) / 2 + 2, (wr[2] + tp[2]) / 2];
		chain(b, [wr, mid, tp], 1.15, 0.45, d);
		box(r, mid, [0.6, 0.6, 1.5], [45, 45, 0]);
		mids.push(mid);
	}
	// spectral sinew between the fingers: thin pale glow strands, the ghost of a membrane
	for (let i = 0; i < tips.length - 1; i++) {
		seg(g, mids[i], mids[i + 1], 0.22, 0.22, 1);
		seg(g, tips[i], [(mids[i + 1][0] + tips[i + 1][0]) / 2, (mids[i + 1][1] + tips[i + 1][1]) / 2, (mids[i + 1][2] + tips[i + 1][2]) / 2], 0.16, 0.16, 1);
	}
	seg(g, sh, mids[mids.length - 1], 0.18, 0.18, 1);
	return w;
}
function flap(a, wl, wr, len) {
	keys(a, wl, 'rotation', [[0, [0, -8, 4]], [len * 0.45, [4, 22, -12], 'catmullrom'], [len, [0, -8, 4], 'catmullrom']]);
	keys(a, wr, 'rotation', [[0, [0, 8, -4]], [len * 0.45, [4, -22, 12], 'catmullrom'], [len, [0, 8, -4], 'catmullrom']]);
}
async function wings() {
	await project('bone_wings');
	const root = grp('wings');
	const wl = wingSide(root, 1), wr = wingSide(root, -1);
	const o = clip('rise', 0.5, false);
	keys(o, wl, 'rotation', [[0, [0, 75, 20]], [0.3, [0, -14, 6], 'catmullrom'], [0.5, [0, -8, 4], 'catmullrom']]);
	keys(o, wr, 'rotation', [[0, [0, -75, -20]], [0.3, [0, 14, -6], 'catmullrom'], [0.5, [0, 8, -4], 'catmullrom']]);
	flap(clip('loop', 1.4, true), wl, wr, 1.4);
	save('bone_wings', [70, 40, 20]);
}

// ---------------------------------------------------------------- the bone sovereign: crown, mantle of spines, ribcage, two rings of orbiting bone, wings
async function sovereign() {
	await project('bone_sovereign');
	const root = grp('sovereign');
	// crown of fangs floating over the head
	const crown = grp('crown', root, [0, 37, 0]);
	const cb = grp('bone_crown', crown), cd = grp('dark_crown', crown), cr = grp('red_crown', crown), cg = grp('glow_crown', crown);
	for (let k = 0; k < 24; k++) { const ang = k * 15; box(cd, [Math.sin(ang * D) * 4.6, 35.2, Math.cos(ang * D) * 4.6], [1.35, 1.1, 0.8], [0, ang, 0]); }
	for (let k = 0; k < 9; k++) {
		const ang = 180 + k * 40, front = Math.cos((k * 40) * D), h = 3.2 + 2.6 * Math.max(0, front);
		const base = [Math.sin(ang * D) * 4.6, 35.8, Math.cos(ang * D) * 4.6];
		const out = [Math.sin(ang * D) * 5.8, 35.8 + h, Math.cos(ang * D) * 5.8];
		chain(cb, [base, [(base[0] + out[0]) / 2 * 1.08, base[1] + h * 0.55, (base[2] + out[2]) / 2 * 1.08], out], 1.1, 0.35);
	}
	box(cr, [0, 37.2, -5], [1.1, 1.6, 0.5], [0, 0, 45]);
	for (let k = 0; k < 36; k++) { const ang = k * 10; box(cg, [Math.sin(ang * D) * 6.2, 39.5, Math.cos(ang * D) * 6.2], [1.15, 0.15, 0.15], [0, ang + 90, 0]); }
	// mantle: three great spines rising behind the shoulders
	const mantle = grp('mantle', root), mb = grp('bone_mantle', mantle), md = grp('dark_mantle', mantle), mr = grp('red_mantle', mantle);
	for (const s of [1, 0, -1]) chain(mb, curve([s * 3.5, 22, 3], [s * 8, 30, 7], [s * 10, 40 - Math.abs(s) * 3, 9], 4), 2.2, 0.5, md);
	seg(mr, [3.5, 22.5, 3.2], [-3.5, 22.5, 3.2], 0.5, 0.5, 1);
	// ribcage over the chest, spine plates down the back
	const ribs = grp('ribs', root), rb = grp('bone_ribs', ribs), rd = grp('dark_ribs', ribs), rr = grp('red_ribs', ribs);
	for (const y of [22.5, 20.5, 18.5, 16.5]) for (const s of [1, -1])
		chain(rb, [[s * 0.4, y + 0.4, 2.7], [s * 4.6, y, 1.9], [s * 4.9, y - 0.4, -0.8], [s * 2.8, y - 1, -2.95], [s * 0.7, y - 1.3, -3.05]], 0.9, 0.65);
	box(rd, [0, 19.3, -3.25], [1.3, 8, 0.8]);
	box(rr, [0, 19.5, -2.4], [3.4, 6, 0.4]);
	// two rings of orbiting fragments
	const o1 = grp('orbit', root), o1b = grp('bone_orbit', o1), o1r = grp('red_orbit', o1);
	for (let k = 0; k < 10; k++) {
		const ang = k * 36, y = 12 + (k * 5) % 12, c = [Math.sin(ang * D) * 14, y, Math.cos(ang * D) * 14];
		if (k % 2) { box(o1b, c, [2.2, 1.5, 2.2], [0, 45, 0]); seg(o1b, c, [c[0] * 1.1, c[1] - 1.4, c[2] * 1.1], 0.7); }
		else seg(o1b, [c[0], c[1] - 2, c[2]], [c[0] + 0.8, c[1] + 2.2, c[2] - 0.6], 1.2 - (k % 3) * 0.2);
		box(o1r, c, [0.6, 0.6, 0.6], [45, 45, 0]);
	}
	const o2 = grp('orbit2', root, [0, 18, 0], [16, 0, 8]), o2b = grp('bone_orbit2', o2), o2g = grp('glow_orbit2', o2);
	for (let k = 0; k < 7; k++) {
		const ang = k * 360 / 7 + 10, c = [Math.sin(ang * D) * 19, 18, Math.cos(ang * D) * 19];
		seg(o2b, [c[0] - 1.2, c[1], c[2] - 1.2], [c[0] + 1.6, c[1] + 0.6, c[2] + 1.6], 1.3);
		box(o2g, c, [0.5, 0.5, 0.5]);
	}
	const wl = wingSide(root, 1), wr = wingSide(root, -1);
	const a = clip('rise', 1, false);
	keys(a, crown, 'position', [[0, [0, 14, 0]], [0.55, [0, -0.8, 0], 'catmullrom'], [0.8, [0, 0.3, 0], 'catmullrom'], [1, [0, 0, 0], 'catmullrom']]);
	keys(a, crown, 'scale', [[0, [0.2, 0.2, 0.2]], [0.55, [1.15, 1.15, 1.15], 'catmullrom'], [1, [1, 1, 1], 'catmullrom']]);
	keys(a, crown, 'rotation', [[0, [0, -180, 0]], [1, [0, 0, 0], 'catmullrom']]);
	keys(a, mantle, 'scale', [[0, [1, 0, 1]], [0.15, [1, 0, 1]], [0.5, [1, 1.12, 1], 'catmullrom'], [0.7, [1, 1, 1], 'catmullrom']]);
	keys(a, ribs, 'scale', [[0, [1.8, 1, 1.8]], [0.35, [0.95, 1, 0.95], 'catmullrom'], [0.5, [1, 1, 1], 'catmullrom']]);
	keys(a, o1, 'scale', [[0, [0, 0, 0]], [0.5, [1.15, 1, 1.15], 'catmullrom'], [0.75, [1, 1, 1], 'catmullrom']]);
	keys(a, o1, 'rotation', [[0, [0, 0, 0]], [1, [0, 240, 0], 'catmullrom']]);
	keys(a, o2, 'scale', [[0, [0, 0, 0]], [0.3, [0, 0, 0]], [0.8, [1, 1, 1], 'catmullrom']]);
	keys(a, wl, 'rotation', [[0, [0, 75, 20]], [0.6, [0, -14, 6], 'catmullrom'], [1, [0, -8, 4], 'catmullrom']]);
	keys(a, wr, 'rotation', [[0, [0, -75, -20]], [0.6, [0, 14, -6], 'catmullrom'], [1, [0, 8, -4], 'catmullrom']]);
	const l = clip('loop', 4.2, true);
	keys(l, crown, 'rotation', [[0, [0, 0, 0]], [4.2, [0, 360, 0]]]);
	keys(l, crown, 'position', [[0, [0, 0, 0]], [2.1, [0, 0.6, 0], 'catmullrom'], [4.2, [0, 0, 0], 'catmullrom']]);
	keys(l, o1, 'rotation', [[0, [0, 0, 0]], [4.2, [0, 720, 0]]]);
	keys(l, o2, 'rotation', [[0, [0, 0, 0]], [4.2, [0, -360, 0]]]);
	flap(l, wl, wr, 4.2 / 3);
	// flap() keyed one beat; repeat it twice more so the loop holds three slow beats
	for (const [w, s] of [[wl, 1], [wr, -1]]) {
		const ba = l.getBoneAnimator(w);
		for (const off of [1.4, 2.8]) for (const [t, v] of [[0.63, [4, s * 22, -s * 12]], [1.4, [0, -s * 8, s * 4]]])
			ba.addKeyframe({ channel: 'rotation', time: off + t, interpolation: 'catmullrom', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
	}
	save('bone_sovereign', [72, 48, 44]);
}

// ---------------------------------------------------------------- the bone sentinel: a spine pillar with a horned skull that shoots shards
async function sentinel() {
	await project('bone_sentinel');
	const root = grp('sentinel');
	const body = grp('body', root);
	const b = grp('bone_column', body), d = grp('dark_column', body), r = grp('red_column', body);
	for (let y = 1; y < 36; y += 3) {
		const s = 1 - y / 70;
		box(b, [0, y, 0], [6 * s, 2.2, 6 * s], [0, 45 + y * 3, 0]);
		box(d, [0, y + 1.5, 0], [4.6 * s, 0.8, 4.6 * s], [0, y * 3, 0]);
		seg(b, [0, y, 2.4 * s], [0, y - 2, 6 * s], 1.2 * s, 1.6);
		if (y % 6 === 1) box(r, [0, y + 1.5, 0], [5 * s, 0.35, 5 * s], [0, y * 3, 0]);
	}
	// roots of bone clawing into the ground, and ribs reaching up round the column
	for (let k = 0; k < 6; k++) {
		const ang = k * 60 + 15;
		chain(b, curve([Math.sin(ang * D) * 2.5, 4, Math.cos(ang * D) * 2.5], [Math.sin(ang * D) * 9, 4, Math.cos(ang * D) * 9], [Math.sin(ang * D) * 11, -1.5, Math.cos(ang * D) * 11], 3), 2, 0.8, d);
	}
	for (let k = 0; k < 4; k++) {
		const ang = k * 90 + 45;
		chain(b, curve([Math.sin(ang * D) * 2, 20, Math.cos(ang * D) * 2], [Math.sin(ang * D) * 9, 22, Math.cos(ang * D) * 9], [Math.sin(ang * D) * 6, 33, Math.cos(ang * D) * 6], 4), 1.4, 0.5, d);
	}
	const head = grp('head', body, [0, 38, 0]);
	const hb = grp('bone_skull', head), hd = grp('dark_skull', head), hr = grp('red_eyes', head);
	box(hb, [0, 42, 0.5], [8, 7, 8.5]);
	box(hb, [0, 39.2, -2.4], [6.4, 2.4, 4.6]);
	box(hb, [0, 37.6, -1.8], [5.4, 1.4, 5]);
	for (let x = -2; x <= 2; x += 1) box(hb, [x * 1.05, 38.6, -4.25], [0.7, 1, 0.5]);
	box(hd, [1.8, 41.8, -3.8], [2.2, 2, 0.6]);
	box(hd, [-1.8, 41.8, -3.8], [2.2, 2, 0.6]);
	box(hd, [0, 39.9, -4.7], [1, 1, 0.5], [0, 0, 45]);
	box(hr, [1.8, 41.8, -4.05], [1, 1, 0.3]);
	box(hr, [-1.8, 41.8, -4.05], [1, 1, 0.3]);
	for (const s of [1, -1]) chain(hb, curve([s * 3.6, 44, 0.5], [s * 9, 46, 1.5], [s * 8, 52, -2], 4), 1.8, 0.45, hd);
	const halo = grp('halo', head, [0, 42, 0]), gb = grp('bone_halo', halo), gg = grp('glow_halo', halo);
	for (let k = 0; k < 6; k++) {
		const ang = k * 60, c = [Math.sin(ang * D) * 9, 43, Math.cos(ang * D) * 9];
		seg(gb, [c[0], c[1] - 1.8, c[2]], [c[0], c[1] + 1.8, c[2]], 1.1);
		box(gg, c, [0.5, 0.5, 0.5]);
	}
	const a = clip('rise', 0.7, false);
	keys(a, body, 'position', [[0, [0, -52, 0]], [0.38, [0, 2.5, 0], 'catmullrom'], [0.55, [0, -0.6, 0], 'catmullrom'], [0.7, [0, 0, 0], 'catmullrom']]);
	keys(a, halo, 'scale', [[0, [0, 0, 0]], [0.4, [0, 0, 0]], [0.7, [1, 1, 1], 'catmullrom']]);
	const l = clip('loop', 4, true);
	keys(l, head, 'rotation', [[0, [0, 0, 0]], [1, [4, 22, 0], 'catmullrom'], [2, [0, 0, 0], 'catmullrom'], [3, [4, -22, 0], 'catmullrom'], [4, [0, 0, 0], 'catmullrom']]);
	keys(l, halo, 'rotation', [[0, [0, 0, 0]], [4, [0, 360, 0]]]);
	save('bone_sentinel', [26, 56, 26]);
}

const only = typeof BONE_ONLY !== 'undefined' ? BONE_ONLY : null;
const all = { glaive, pillar, cracks, prison, armor, shard, wings, sovereign, sentinel };
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) { await f(); done.push(k + ':' + Cube.all.length); }
return done;
