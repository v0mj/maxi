// Sound path effect models for GeckoLib, built in Blockbench: run through the Blockbench MCP eval_code (it reads this file
// with Blockbench.read and runs it as an async function with SM_ONLY = null or a list of model names). For each model it
// opens (or rebuilds) its own tab "sound_<name>", builds the bones and the clips "form" (once), "loop" and "end", saves
// blockbench/sound_<name>.bbmodel and writes assets/maxi/geo/sound_<name>.geo.json and animations/sound_<name>.animation.json.
// The previously selected tab is selected again at the end. Units: 1/16 block, y up, front = -Z (SoundRenderer turns -Z
// to where the effect faces).
//
// Visual language: concentric rings, oscillating waveforms (rings whose radius ripples like a sine), pressure fronts,
// frequency bars like an equalizer, standing waves on the cage. No sparks, bolts or blobs.
// Bone name prefixes pick the colour in client/render/SoundRenderer: hot* = pale blue-white core, acc* = violet accent,
// dim* = deep indigo. Everything else takes the kind's base colour (mostly electric cyan). Texture: none (white, tinted).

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
/** A bar between two points (x, z) at height y. */
function seg(g, p, q, w, h, y) {
	const dx = q[0] - p[0], dz = q[1] - p[1], L = Math.hypot(dx, dz);
	box(g, [(p[0] + q[0]) / 2, y, (p[1] + q[1]) / 2], [w, h, L * 1.06], [0, Math.atan2(dx, dz) / D, 0]);
}
/**
 * A horizontal ring round the group's origin (x, z) at height y, radius R, made of cnt segments; amp/freq ripple the radius
 * like a sine (a waveform ring), phase turns the ripple.
 */
function wring(g, R, cnt, w, h, y, amp = 0, freq = 0, phase = 0) {
	const o = g.origin, pts = [];
	for (let i = 0; i <= cnt; i++) {
		const a = i * 360 / cnt, r = R + amp * sin(freq * a + phase);
		pts.push([o[0] + r * sin(a), o[2] + r * cos(a)]);
	}
	for (let i = 0; i < cnt; i++) seg(g, pts[i], pts[i + 1], w, h, y);
}
/** A vertical bar from y0 to y1 at (x, z). */
function post(g, x, z, y0, y1, w, rot = [0, 0, 0]) { box(g, [x, (y0 + y1) / 2, z], [w, y1 - y0, w], rot); }
/** A radial bar from r0 to r1 at angle a (0 = +Z) round the group origin, at height y. */
function radial(g, a, r0, r1, w, h, y) {
	const o = g.origin, r = (r0 + r1) / 2;
	box(g, [o[0] + r * sin(a), y, o[2] + r * cos(a)], [w, h, r1 - r0], [0, a, 0]);
}

function keys(anim, g, channel, list) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, interp] of list) ba.addKeyframe({ channel, time: t, interpolation: interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : (name === 'form' ? 'once' : 'hold'), snapping: 60 }).add(false);
}
/** Spin keys: a full turn over len seconds about axis (0 x, 1 y, 2 z), sign = direction. */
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

// ---------------------------------------------------------------- the travelling sonic boom: a cone of compressed rings
// Axis along Z (front -Z). A bright compressed lens at the front, three rippling rings widening behind it, a violet
// wake ring, all quivering. Radius of the largest ring 8 px (scaled by the effect size).
async function rings() {
	await project('sound_rings');
	const root = grp('boom', null, [0, 0, 0]);
	const spec = [[-7, 2.6, 'hot_lens', 0.5, 0.7], [-3, 4.4, 'ring1', 0.42, 0.9], [1.5, 6.2, 'ring2', 0.36, 1.1], [6, 8, 'dim_ring3', 0.3, 1.3]];
	const rs = [];
	for (const [z, R, name, w, amp] of spec) {
		// each ring lies in the XY plane: built flat round its own origin, then stood up (90 deg about X)
		const g = grp(name, root, [0, 0, z], [90, 0, 0]);
		wring(g, R, 28, w, w, 0, amp, 6);
		rs.push(g);
	}
	const lens = grp('hot_core', root, [0, 0, -8], [90, 0, 0]);
	wring(lens, 1.2, 12, 0.6, 0.6, 0);
	box(lens, [0, 0, -8], [1.2, 1.2, 1.2], [45, 45, 0]);
	const wake = grp('acc_wake', root, [0, 0, 9], [90, 0, 0]);
	wring(wake, 9.5, 32, 0.18, 0.18, 0, 0.5, 9);

	let a = clip('form', 0.12, false);
	keys(a, root, 'scale', [[0, [0.3, 0.3, 0.3]], [0.12, [1, 1, 1]]]);
	a = clip('loop', 0.4, true);
	// the rings breathe in turn (a pressure wave running back along the cone) and each spins a little: they quiver
	rs.forEach((g, i) => {
		const t0 = i * 0.1;
		keys(a, g, 'scale', [[0, [1, 1, 1]], [(t0 + 0.1) % 0.4, [1.18, 1.18, 1]], [(t0 + 0.2) % 0.4 || 0.4, [1, 1, 1]]].sort((x, y) => x[0] - y[0]));
		spin(a, g, 0.4, 1, i % 2 ? 1 : -1, [90, 0, 0]);
	});
	keys(a, wake, 'scale', [[0, [0.9, 0.9, 1]], [0.2, [1.12, 1.12, 1]], [0.4, [0.9, 0.9, 1]]]);
	a = clip('end', 0.2, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.2, [1.6, 1.6, 0.2]]]);
	save('sound_rings', [1.5, 1.5, 0]);
}

// ---------------------------------------------------------------- the impact cone: pressure fronts bursting forward (-Z)
async function shock() {
	await project('sound_shock');
	const root = grp('shock', null, [0, 0, 0]);
	const fronts = [];
	const spec = [[0, 3, 'hot_f0', 0.5], [-3, 6, 'f1', 0.42], [-6.5, 9, 'f2', 0.36], [-10, 12, 'acc_f3', 0.28], [-13.5, 15, 'dim_f4', 0.24]];
	for (const [z, R, name, w] of spec) {
		const g = grp(name, root, [0, 0, z], [90, 0, 0]);
		wring(g, R, 36, w, w, 0, R * 0.08, 8);
		fronts.push(g);
	}
	// streaks of pushed air along the cone's edge
	const st = grp('streaks', root, [0, 0, 0]);
	for (let i = 0; i < 12; i++) {
		const a = i * 30 + 15, r0 = 3.5, r1 = 14;
		const p = [r0 * sin(a), r0 * cos(a)], q = [r1 * sin(a), r1 * cos(a)];
		// from (x=p0, y=p1, z=-1) to (x=q0, y=q1, z=-13): a bar in 3D
		const c = [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, -7], d = [q[0] - p[0], q[1] - p[1], -12], L = Math.hypot(...d);
		const yaw = Math.atan2(d[0], d[2]) / D, pitch = -Math.atan2(d[1], Math.hypot(d[0], d[2])) / D;
		box(st, c, [0.18, 0.18, L], [pitch, yaw, 0]);
	}
	let a = clip('form', 0.25, false);
	fronts.forEach((g, i) => keys(a, g, 'scale', [[0, [0.15, 0.15, 1]], [0.05 + i * 0.04, [1.1, 1.1, 1]], [0.25, [1, 1, 1]]]));
	keys(a, st, 'scale', [[0, [0.2, 0.2, 0.2]], [0.15, [1, 1, 1]]]);
	a = clip('loop', 0.5, true);
	fronts.forEach((g, i) => keys(a, g, 'scale', [[0, [1, 1, 1]], [0.25, [1.08 + i * 0.03, 1.08 + i * 0.03, 1]], [0.5, [1, 1, 1]]]));
	keys(a, root, 'position', [[0, [0, 0, 0]], [0.5, [0, 0, -3]]]);
	a = clip('end', 0.2, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.2, [1.4, 1.4, 1.4]]]);
	save('sound_shock', [2, 2, 0]);
}

// ---------------------------------------------------------------- compression: three great circles collapsing into a point
async function compress() {
	await project('sound_compress');
	const root = grp('compress', null, [0, 0, 0]);
	const c1 = grp('c1', root, [0, 0, 0], [90, 0, 0]); wring(c1, 12, 32, 0.4, 0.4, 0, 0.8, 7);
	const c2 = grp('acc_c2', root, [0, 0, 0], [90, 0, 90]); wring(c2, 12, 32, 0.3, 0.3, 0, 0.8, 7, 30);
	const c3 = grp('c3', root, [0, 0, 0]); wring(c3, 12, 32, 0.4, 0.4, 0, 0.8, 7, 60);
	const inner = grp('hot_inner', root, [0, 0, 0], [45, 0, 0]); wring(inner, 4, 16, 0.5, 0.5, 0);
	const core = grp('hot_core', root, [0, 0, 0]); box(core, [0, 0, 0], [1.6, 1.6, 1.6], [45, 0, 45]);
	let a = clip('form', 0.3, false);
	keys(a, root, 'scale', [[0, [1.7, 1.7, 1.7]], [0.3, [0.25, 0.25, 0.25], 'catmullrom']]);
	keys(a, root, 'rotation', [[0, [0, 0, 0]], [0.3, [0, 220, 0]]]);
	keys(a, core, 'scale', [[0, [0.3, 0.3, 0.3]], [0.3, [2.4, 2.4, 2.4]]]);
	a = clip('loop', 0.2, true);
	keys(a, root, 'scale', [[0, [0.25, 0.25, 0.25]], [0.1, [0.32, 0.32, 0.32]], [0.2, [0.25, 0.25, 0.25]]]);
	spin(a, root, 0.2, 1);
	keys(a, core, 'scale', [[0, [2.4, 2.4, 2.4]], [0.1, [2.9, 2.9, 2.9]], [0.2, [2.4, 2.4, 2.4]]]);
	a = clip('end', 0.15, false);
	keys(a, root, 'scale', [[0, [0.25, 0.25, 0.25]], [0.15, [1.8, 1.8, 1.8]]]);
	save('sound_compress', [1.6, 1.6, 0]);
}

// ---------------------------------------------------------------- pressure ring on the ground (radius 16 px = 1 block)
async function ground() {
	await project('sound_ground');
	const root = grp('ground', null, [0, 0, 0]);
	const front = grp('hot_front', root, [0, 0, 0]); wring(front, 16, 64, 0.5, 0.3, 0.15, 0.7, 20);
	const mid = grp('front2', root, [0, 0, 0]); wring(mid, 15, 64, 0.35, 0.25, 0.12, 0.5, 20, 90);
	const back = grp('dim_back', root, [0, 0, 0]); wring(back, 12.5, 56, 0.6, 0.12, 0.06, 0.4, 14);
	const echo = grp('acc_echo', root, [0, 0, 0]); wring(echo, 9, 44, 0.2, 0.1, 0.05);
	let a = clip('form', 0.05, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.05, [1, 1, 1]]]);
	a = clip('loop', 0.3, true);
	spin(a, front, 0.3, 1, 1);
	spin(a, mid, 0.3, 1, -1);
	keys(a, front, 'scale', [[0, [1, 1.6, 1]], [0.15, [1, 0.7, 1]], [0.3, [1, 1.6, 1]]]);
	a = clip('end', 0.15, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.15, [1.2, 0.2, 1.2]]]);
	save('sound_ground', [2.5, 0.5, 0]);
}

// ---------------------------------------------------------------- the acoustic prison (radius 16 px = 1 block, 36 px tall)
// Eight standing waves stand round a base ring like the bars of a cage; each bar is a vertical string of sound drawn twice
// in opposite phase, and the clip flips between the two, so the bars vibrate. Rippling rings tie them at three heights, and
// eight arcs bend in over the top into a crown of rings. The air inside carries faint drifting rings.
async function cage() {
	await project('sound_cage');
	const root = grp('cage', null, [0, 0, 0]);
	const H = 36, R = 16, BARS = 8;
	const base = grp('hot_base', root, [0, 0, 0]); wring(base, R, 64, 0.6, 0.4, 0.2, 0.5, 16);
	const tie = grp('ties', root, [0, 0, 0]);
	for (const y of [12, 24]) wring(tie, R, 64, 0.22, 0.22, y, 0.6, 16, y * 5);
	const top = grp('acc_top', root, [0, 0, 0]); wring(top, R, 64, 0.35, 0.35, H, 0.4, 16);
	const barsA = grp('bars_a', root, [0, 0, 0]), barsB = grp('bars_b', root, [0, 0, 0]);
	for (let i = 0; i < BARS; i++) {
		const a = i * 360 / BARS;
		const out = [sin(a), cos(a)], side = [cos(a), -sin(a)];
		for (const [g, sign] of [[barsA, 1], [barsB, -1]]) {
			// a standing wave: the string bulges sideways (along the wall) in two loops between the rings
			const pts = [];
			for (let k = 0; k <= 18; k++) {
				const y = k * H / 18, off = sign * 1.6 * Math.sin(Math.PI * 3 * y / H);
				pts.push([R * out[0] + off * side[0], y, R * out[1] + off * side[1]]);
			}
			for (let k = 0; k < 18; k++) {
				const p = pts[k], q = pts[k + 1], c = [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2];
				const d = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...d);
				// a bar along d: stand a cube up (y) and tip it toward the sideways offset
				const tilt = Math.atan2(Math.hypot(d[0], d[2]), d[1]) / D, dir = Math.atan2(d[0], d[2]) / D;
				box(g, c, [0.34, L * 1.08, 0.34], [tilt, dir, 0]);
			}
		}
		// the nodes where the string is still: small bright knots on the ties
		const knot = grp('hot_knot' + i, root, [R * out[0], 0, R * out[1]]);
		for (const y of [0, 12, 24, 36]) box(knot, [R * out[0], y, R * out[1]], [0.9, 0.9, 0.9], [45, a, 45]);
	}
	// the crown: arcs from each bar top bending in to a ring over the middle
	const dome = grp('dome', root, [0, 0, 0]);
	for (let i = 0; i < BARS; i++) {
		const a = i * 360 / BARS;
		let p = [R * sin(a), H, R * cos(a)];
		for (let k = 1; k <= 6; k++) {
			const u = k / 6, r = R * (1 - 0.72 * u), y = H + 9 * Math.sin(Math.PI / 2 * u);
			const q = [r * sin(a), y, r * cos(a)], c = [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2];
			const d = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...d);
			box(dome, c, [0.3, L * 1.1, 0.3], [Math.atan2(Math.hypot(d[0], d[2]), d[1]) / D, Math.atan2(d[0], d[2]) / D, 0]);
			p = q;
		}
	}
	const cap = grp('hot_cap', root, [0, H + 9, 0]); wring(cap, R * 0.28, 20, 0.4, 0.4, H + 9, 0.3, 5);
	// rings drifting up inside: the distorted air of the prison
	const air = grp('dim_air', root, [0, 0, 0]);
	for (const [y, r] of [[6, 10], [18, 8], [30, 6]]) wring(air, r, 32, 0.15, 0.15, y, 0.8, 6, y * 12);

	let a = clip('form', 0.5, false);
	keys(a, root, 'scale', [[0, [1, 0.02, 1]], [0.35, [1, 1.05, 1], 'catmullrom'], [0.5, [1, 1, 1]]]);
	keys(a, dome, 'scale', [[0, [0.2, 0.2, 0.2]], [0.3, [0.2, 0.2, 0.2]], [0.5, [1, 1, 1]]]);
	keys(a, cap, 'scale', [[0, [0, 0, 0]], [0.4, [0, 0, 0]], [0.5, [1, 1, 1]]]);
	a = clip('loop', 0.2, true);
	// the strings flip between their two shapes: a vibrating wall
	keys(a, barsA, 'scale', [[0, [1, 1, 1], 'step'], [0.05, [0, 0, 0], 'step'], [0.1, [1, 1, 1], 'step'], [0.15, [0, 0, 0], 'step'], [0.2, [1, 1, 1], 'step']]);
	keys(a, barsB, 'scale', [[0, [0, 0, 0], 'step'], [0.05, [1, 1, 1], 'step'], [0.1, [0, 0, 0], 'step'], [0.15, [1, 1, 1], 'step'], [0.2, [0, 0, 0], 'step']]);
	spin(a, tie, 0.2, 1, 1);
	keys(a, air, 'position', [[0, [0, 0, 0]], [0.2, [0, 3, 0]]]);
	keys(a, air, 'rotation', [[0, [0, 0, 0]], [0.2, [0, -40, 0]]]);
	keys(a, top, 'scale', [[0, [1, 1, 1]], [0.1, [1.03, 1, 1.03]], [0.2, [1, 1, 1]]]);
	a = clip('end', 0.6, false);
	// collapse: the crown drops in, the walls burst outward and flatten
	keys(a, dome, 'scale', [[0, [1, 1, 1]], [0.15, [0.3, 0.3, 0.3]]]);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.15, [0.92, 1.05, 0.92]], [0.45, [1.45, 0.2, 1.45]], [0.6, [1.6, 0.02, 1.6]]]);
	save('sound_cage', [3, 3.5, 0]);
}

// ---------------------------------------------------------------- the quake's resonance circle (radius 16 px = 1 block)
// Concentric rings with an equalizer of frequency bars round the outside, spokes and a bright centre: a circle of
// resonance lying on the ground. The bars rise and fall in three groups.
async function sigil() {
	await project('sound_sigil');
	const root = grp('sigil', null, [0, 0, 0]);
	const r16 = grp('hot_outer', root, [0, 0, 0]); wring(r16, 16, 72, 0.4, 0.15, 0.08, 0.3, 24);
	const r12 = grp('r12', root, [0, 0, 0]); wring(r12, 11.6, 60, 0.3, 0.12, 0.06);
	const r8 = grp('acc_r8', root, [0, 0, 0]); wring(r8, 7.8, 48, 0.3, 0.12, 0.07, 0.6, 12);
	const r4 = grp('r4', root, [0, 0, 0]); wring(r4, 4, 28, 0.3, 0.12, 0.06);
	const eq = [grp('eq_a', root, [0, 0, 0]), grp('eq_b', root, [0, 0, 0]), grp('acc_eq_c', root, [0, 0, 0])];
	for (let i = 0; i < 48; i++) {
		const len = 1.2 + 2.6 * Math.abs(Math.sin(i * 1.7) * Math.cos(i * 0.6));
		radial(eq[i % 3], i * 7.5 + 3.75, 12.2, 12.2 + len, 0.32, 0.1, 0.07);
	}
	const spokes = grp('dim_spokes', root, [0, 0, 0]);
	for (let i = 0; i < 6; i++) radial(spokes, i * 60, 4.3, 11.3, 0.22, 0.08, 0.05);
	const core = grp('hot_core', root, [0, 0, 0]); wring(core, 1.4, 12, 0.5, 0.2, 0.1); box(core, [0, 0.1, 0], [1, 0.25, 1], [0, 45, 0]);
	let a = clip('form', 0.4, false);
	keys(a, root, 'scale', [[0, [0.05, 1, 0.05]], [0.3, [1.06, 1, 1.06], 'catmullrom'], [0.4, [1, 1, 1]]]);
	keys(a, root, 'rotation', [[0, [0, -90, 0]], [0.4, [0, 0, 0]]]);
	a = clip('loop', 0.6, true);
	spin(a, r8, 0.6 * 4, 1, 1);
	keys(a, r8, 'rotation', [[0, [0, 0, 0]], [0.6, [0, 90, 0]]]);
	keys(a, r12, 'rotation', [[0, [0, 0, 0]], [0.6, [0, -45, 0]]]);
	eq.forEach((g, i) => keys(a, g, 'scale', [[0, [1, 1, 1]], [0.1 + i * 0.13, [1.06, 1, 1.06]], [0.3 + i * 0.1, [0.97, 1, 0.97]], [0.6, [1, 1, 1]]]));
	keys(a, core, 'scale', [[0, [1, 1, 1]], [0.3, [1.5, 1, 1.5]], [0.6, [1, 1, 1]]]);
	a = clip('end', 0.3, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.3, [1.3, 1, 1.3]]]);
	save('sound_sigil', [2.5, 0.5, 0]);
}

// ---------------------------------------------------------------- the Resonance Overlord (on the player, feet at 0, 32 px tall)
// A crown of waveform prongs round the head and a rippling halo above it; two tilted resonance rings orbiting the body;
// vibrating ring bracers round both forearms with fins; waveform fragments circling at a distance; a faint ripple at the feet.
async function overlord() {
	await project('sound_overlord');
	const root = grp('overlord', null, [0, 0, 0]);
	// crown: a band round the head with prongs shaped like an equalizer, bright tips
	const crown = grp('crown', root, [0, 33, 0]);
	wring(crown, 5.4, 32, 0.4, 0.5, 33);
	const prongs = grp('crown_prongs', crown, [0, 33, 0]), tips = grp('hot_tips', crown, [0, 33, 0]);
	for (let i = 0; i < 12; i++) {
		const a = i * 30, h = [4.5, 2.5, 3.5, 2][i % 4], x = 5.4 * sin(a), z = 5.4 * cos(a);
		post(prongs, x, z, 33, 33 + h, 0.45, [0, a, 0]);
		box(tips, [x, 33 + h + 0.3, z], [0.7, 0.7, 0.7], [45, a, 45]);
	}
	const halo = grp('hot_halo', root, [0, 40, 0], [8, 0, 0]); wring(halo, 6.6, 36, 0.35, 0.35, 40, 0.5, 9);
	const halo2 = grp('acc_halo2', root, [0, 40.6, 0], [8, 0, 0]); wring(halo2, 7.6, 40, 0.15, 0.15, 40.6, 0.4, 9, 40);
	// two resonance rings orbiting the body, tilted against each other
	const orbA = grp('orbit_a', root, [0, 17, 0], [24, 0, 10]); wring(orbA, 13, 56, 0.35, 0.35, 17, 0.8, 10);
	const orbB = grp('acc_orbit_b', root, [0, 19, 0], [-20, 0, -14]); wring(orbB, 14.5, 60, 0.25, 0.25, 19, 0.6, 12, 45);
	// bracers: three rings stacked round each forearm (arms hang at x = +-6), with a fin of short bars outside
	const arms = [];
	for (const side of [-1, 1]) {
		const x = side * 6.2;
		const br = grp(side < 0 ? 'bracer_r' : 'bracer_l', root, [x, 16, 0]);
		for (const [y, r] of [[13, 2.9], [15.6, 3.2], [18.2, 2.9]]) { const g = grp((y === 15.6 ? 'hot_' : '') + 'br' + side + '_' + y, br, [x, y, 0]); wring(g, r, 16, 0.3, 0.3, y, 0.25, 4); }
		const fin = grp('acc_fin' + side, br, [x, 16, 0]);
		for (let k = 0; k < 4; k++) box(fin, [x + side * (3.8 + k * 0.6), 13.5 + k * 1.4, 0], [0.3, 2.2 - k * 0.35, 0.3], [0, 0, side * 22]);
		arms.push(br);
	}
	// fragments: short waveform pieces circling far out
	const frag = grp('fragments', root, [0, 0, 0]);
	const fr = [];
	for (let i = 0; i < 6; i++) {
		const a = i * 60 + 20, y = 10 + (i % 3) * 8, r = 17, cx = r * sin(a), cz = r * cos(a);
		const g = grp((i % 2 ? 'acc_' : '') + 'frag' + i, frag, [cx, y, cz], [0, a + 90, 0]);
		for (let k = 0; k < 5; k++) box(g, [cx + (k - 2) * 1.1 * cos(a), y + (k % 2 ? 0.8 : -0.8), cz - (k - 2) * 1.1 * sin(a)], [0.3, 1.9, 0.3], [0, a, k % 2 ? 40 : -40]);
		fr.push(g);
	}
	const feet = grp('dim_ripple', root, [0, 0, 0]); wring(feet, 10, 44, 0.3, 0.1, 0.1, 0.6, 12);

	let a = clip('form', 2, false);
	// the transformation: the ripple spreads, the rings swing out of the body, the crown rises out of the head, the fragments spiral out
	keys(a, feet, 'scale', [[0, [0.1, 1, 0.1]], [0.4, [1.4, 1, 1.4]], [2, [1, 1, 1]]]);
	keys(a, orbA, 'scale', [[0, [0, 0, 0]], [0.5, [0, 0, 0]], [1.1, [1.15, 1.15, 1.15], 'catmullrom'], [1.4, [1, 1, 1]]]);
	keys(a, orbB, 'scale', [[0, [0, 0, 0]], [0.6, [0, 0, 0]], [1.2, [1.15, 1.15, 1.15], 'catmullrom'], [1.5, [1, 1, 1]]]);
	keys(a, orbA, 'rotation', [[0, [24, 0, 10]], [2, [24, 360, 10]]]);
	keys(a, crown, 'scale', [[0, [0, 0, 0]], [0.9, [0, 0, 0]], [1.3, [1.2, 1.2, 1.2], 'catmullrom'], [1.6, [1, 1, 1]]]);
	keys(a, crown, 'position', [[0, [0, -4, 0]], [1.3, [0, -4, 0]], [1.6, [0, 0, 0]]]);
	keys(a, halo, 'scale', [[0, [0, 0, 0]], [1.3, [0, 0, 0]], [1.7, [1, 1, 1]]]);
	keys(a, halo2, 'scale', [[0, [0, 0, 0]], [1.4, [0, 0, 0]], [1.8, [1, 1, 1]]]);
	for (const br of arms) keys(a, br, 'scale', [[0, [0, 0, 0]], [0.7, [0, 0, 0]], [1.0, [1.3, 1.3, 1.3]], [1.2, [1, 1, 1]]]);
	keys(a, frag, 'scale', [[0, [0, 0, 0]], [1.0, [0.2, 0.2, 0.2]], [1.8, [1, 1, 1], 'catmullrom']]);
	keys(a, frag, 'rotation', [[0, [0, -180, 0]], [2, [0, 0, 0]]]);
	a = clip('loop', 4, true);
	spin(a, orbA, 4, 1, 1, [24, 0, 10]);
	spin(a, orbB, 2, 1, -1, [-20, 0, -14]);
	spin(a, frag, 4, 1, -1);
	spin(a, halo2, 1, 1, 1, [8, 0, 0]);
	keys(a, halo, 'rotation', [[0, [8, 0, 0]], [2, [8, -180, 0]], [4, [8, -360, 0]]]);
	// the crown prongs pulse like an equalizer, the bracers buzz
	const pulse = []; for (let i = 0; i <= 16; i++) pulse.push([i * 0.25, [1, i % 2 ? 1.25 : 0.85, 1]]);
	keys(a, prongs, 'scale', pulse);
	for (const br of arms) { const b = []; for (let i = 0; i <= 40; i++) b.push([i * 0.1, i % 2 ? [1.08, 1, 1.08] : [0.95, 1, 0.95]]); keys(a, br, 'scale', b); }
	keys(a, feet, 'scale', [[0, [1, 1, 1]], [1, [1.15, 1, 1.15]], [2, [1, 1, 1]], [3, [1.15, 1, 1.15]], [4, [1, 1, 1]]]);
	fr.forEach((g, i) => keys(a, g, 'position', [[0, [0, 0, 0]], [1 + i * 0.3, [0, 1.5, 0]], [4, [0, 0, 0]]]));
	a = clip('end', 0.8, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.2, [1.08, 1.08, 1.08]], [0.8, [0, 0, 0]]]);
	save('sound_overlord', [3, 3.5, 0]);
}

// ---------------------------------------------------------------- the frequency pulse: a rippling shell (radius 16 px = 1 block)
async function pulse() {
	await project('sound_pulse');
	const root = grp('pulse', null, [0, 0, 0]);
	const eq = grp('equator', root, [0, 0, 0]); wring(eq, 16, 64, 0.28, 0.28, 0, 0.8, 16);
	const m1 = grp('m1', root, [0, 0, 0], [90, 0, 0]); wring(m1, 16, 60, 0.32, 0.32, 0, 0.7, 14);
	const m2 = grp('acc_m2', root, [0, 0, 0], [90, 60, 0]); wring(m2, 16, 60, 0.26, 0.26, 0, 0.7, 14, 40);
	const m3 = grp('m3', root, [0, 0, 0], [90, 120, 0]); wring(m3, 16, 60, 0.32, 0.32, 0, 0.7, 14, 80);
	const lat = grp('dim_lat', root, [0, 0, 0]);
	for (const y of [-9, 9]) wring(lat, 13.2, 52, 0.25, 0.25, y, 0.5, 12);
	let a = clip('form', 0.05, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.05, [1, 1, 1]]]);
	a = clip('loop', 0.3, true);
	spin(a, root, 0.9, 1);
	keys(a, root, 'rotation', [[0, [0, 0, 0]], [0.3, [0, 120, 0]]]);
	keys(a, eq, 'scale', [[0, [1, 1, 1]], [0.15, [1.05, 1.3, 1.05]], [0.3, [1, 1, 1]]]);
	a = clip('end', 0.1, false);
	keys(a, root, 'scale', [[0, [1, 1, 1]], [0.1, [1.1, 1.1, 1.1]]]);
	save('sound_pulse', [2.5, 2.5, 0]);
}

const ALL = { rings, shock, compress, ground, cage, sigil, overlord, pulse };
const built = [];
for (const [name, fn] of Object.entries(ALL)) {
	if (typeof SM_ONLY !== 'undefined' && SM_ONLY && !SM_ONLY.includes(name)) continue;
	await fn();
	built.push(name + ':' + Cube.all.length);
}
const back = ModelProject.all.find(p => p.uuid === prev);
if (back) back.select();
return built;
