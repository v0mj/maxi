// Time path effect models for GeckoLib, built in Blockbench: run through the Blockbench MCP eval_code (it reads this
// file with Blockbench.read, see tools/gen_poses.js). For each model it opens (or rebuilds) its own tab "time_<name>",
// builds the bones and the "loop" clip (plus "rewind" for the hourglass), saves blockbench/time_<name>.bbmodel and
// writes assets/maxi/geo/time_<name>.geo.json and animations/time_<name>.animation.json. The previously selected tab
// is selected again at the end. Units: 1/16 block, y up, front = -Z.
//
// Bone name prefixes pick the colour in client/render/TimeRenderer: hot* = white-gold core, acc* = the kind's accent
// colour (cyan for gold effects), dim* = the base colour at a third. Everything else is the kind's base colour.
// Texture: none (the renderer uses vanilla textures/misc/white.png, colour from the tint).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const D = Math.PI / 180;
const prev = Project ? Project.uuid : null;
let n = 0;
/** Centre offset (x, z) for ring / radial, used by the off-centre gears. */
let OFF = [0, 0];

function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
function box(g, c, s, rot = [0, 0, 0], color = 0) {
	const cube = new Cube({ name: 'c' + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2], to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2],
		origin: [c[0], c[1], c[2]], rotation: rot, box_uv: true, color });
	cube.addTo(g);
	cube.init();
	return cube;
}
const sin = a => Math.sin(a * D), cos = a => Math.cos(a * D);
/** Horizontal ring of n tangent bars at height y. */
function ring(g, R, cnt, w, h, y = 0, phase = 0, col = 0) {
	const L = 2 * Math.PI * R / cnt * 1.08;
	for (let i = 0; i < cnt; i++) { const a = phase + i * 360 / cnt; box(g, [OFF[0] + R * sin(a), y, OFF[1] + R * cos(a)], [L, h, w], [0, a, 0], col); }
}
/** Radial bar from r0 to r1 at angle a (0 = +Z, turning counter-clockwise seen from above). */
function radial(g, a, r0, r1, w, h, y = 0, col = 0) {
	const r = (r0 + r1) / 2;
	box(g, [OFF[0] + r * sin(a), y, OFF[1] + r * cos(a)], [w, h, r1 - r0], [0, a, 0], col);
}
/** A bar between two points in the XZ plane. */
function seg(g, p, q, w, h, y = 0, col = 0) {
	const dx = q[0] - p[0], dz = q[1] - p[1], L = Math.hypot(dx, dz);
	box(g, [(p[0] + q[0]) / 2, y, (p[1] + q[1]) / 2], [w, h, L * 1.04], [0, Math.atan2(dx, dz) / D, 0], col);
}
/** A clock hand pointing north (-Z) from the bone origin, with a diamond tip and a short tail. */
function hand(g, len, w, h, y) {
	box(g, [0, y, -len / 2], [w, h, len]);
	box(g, [0, y, -len], [w * 2.4, h, w * 2.4], [0, 45, 0]);
	box(g, [0, y, len * 0.11], [w * 1.3, h, len * 0.22]);
}
/** A flat gear: rim, teeth, spokes and hub. */
function gear(g, R, teeth, y = 0.1) {
	OFF = [g.origin[0], g.origin[2]];
	ring(g, R, Math.max(16, teeth * 2), 0.55, 0.3, y);
	ring(g, R * 0.55, 20, 0.25, 0.3, y);
	for (let k = 0; k < teeth; k++) radial(g, k * 360 / teeth, R + 0.1, R + 1.3, Math.max(0.5, 2 * Math.PI * R / teeth * 0.42), 0.3, y);
	for (let k = 0; k < 6; k++) radial(g, k * 60 + 15, R * 0.2, R - 0.25, 0.35, 0.28, y);
	const hub = grp('hot_' + g.name, g, g.origin.slice());
	box(hub, [g.origin[0], y + 0.05, g.origin[2]], [R * 0.3, 0.4, R * 0.3], [0, 45, 0]);
	OFF = [0, 0];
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

// ---------------------------------------------------------------- Time Stop: a clock face on the ground (radius 16 = 1 block, scaled by the radius)
async function clock() {
	await project('time_clock');
	const root = grp('clock');
	const rim = grp('rim', root);
	ring(rim, 16, 72, 0.16, 0.12, 0.06);
	ring(rim, 14.3, 64, 0.05, 0.1, 0.06);
	const hot = grp('hot_rim', root);
	ring(hot, 15.4, 72, 0.06, 0.14, 0.08);
	const dim = grp('dim_face', root);
	ring(dim, 11.8, 56, 0.04, 0.08, 0.04);
	ring(dim, 7.6, 40, 0.04, 0.08, 0.04);
	for (let i = 0; i < 12; i++) radial(dim, i * 30 + 15, 7.8, 11.6, 0.035, 0.06, 0.04);
	const num = grp('numerals', root), numHot = grp('hot_numerals', root);
	for (let i = 0; i < 12; i++) {
		const a = i * 30;
		if (i % 3 === 0) for (const off of [-0.5, 0, 0.5]) {
			// three strokes like a roman numeral, side by side along the rim
			const t = [cos(a) * off, -sin(a) * off];
			box(numHot, [13.5 * sin(a) + t[0], 0.09, 13.5 * cos(a) + t[1]], [0.1, 0.14, 1.9], [0, a, 0]);
		}
		else radial(num, a, 12.7, 14.1, 0.1, 0.12, 0.08);
	}
	const ticks = grp('ticks', root);
	for (let i = 0; i < 60; i++) if (i % 5) radial(ticks, i * 6, 14.6, 15.1, 0.04, 0.1, 0.07);
	const g = grp('acc_gear', root);
	ring(g, 4.6, 36, 0.12, 0.12, 0.1);
	for (let k = 0; k < 18; k++) radial(g, k * 360 / 18, 4.65, 5.3, 0.28, 0.12, 0.1);
	const hh = grp('hand_hour', root), hm = grp('hand_min', root), hs = grp('acc_hand_sec', root);
	hand(hh, 7.2, 0.22, 0.16, 0.16);
	hand(hm, 11.6, 0.14, 0.16, 0.2);
	hand(hs, 13.6, 0.06, 0.12, 0.24);
	hh.rotation = [0, -60, 0]; // ten o'clock-ish rest, so the hands do not overlap
	const hub = grp('hot_hub', root);
	box(hub, [0, 0.25, 0], [0.6, 0.4, 0.6], [0, 45, 0]);
	box(hub, [0, 0.25, 0], [0.35, 0.5, 0.35]);

	// the hands race, slow and stop dead: time stands still (the clip holds its last frame)
	const a = clip('loop', 1.2, false);
	keys(a, root, 'scale', [[0, [0.05, 1, 0.05]], [0.18, [1.06, 1, 1.06]], [0.3, [1, 1, 1]]]);
	keys(a, hs, 'rotation', [[0, [0, 0, 0]], [0.25, [0, -400, 0]], [0.55, [0, -620, 0]], [0.85, [0, -700, 0]], [1.05, [0, -720, 0]]]);
	keys(a, hm, 'rotation', [[0, [0, 0, 0]], [0.25, [0, -110, 0]], [0.55, [0, -165, 0]], [1.05, [0, -180, 0]]]);
	keys(a, hh, 'rotation', [[0, [0, 0, 0]], [0.5, [0, -12, 0]], [1.05, [0, -15, 0]]]);
	keys(a, g, 'rotation', [[0, [0, 0, 0]], [0.3, [0, 80, 0]], [1.05, [0, 120, 0]]]);
	save('time_clock', [3, 1, 0]);
}

// ---------------------------------------------------------------- bubble of slow time: a dome of meridians (radius 16 = 1 block, scaled by the radius)
async function bubble() {
	await project('time_bubble');
	const root = grp('bubble');
	const spin = grp('spin', root);
	for (let i = 0; i < 6; i++) ring(grp('meridian' + i, spin, [0, 0, 0], [90, i * 30, 0]), 16, 48, 0.1, 0.1);
	const lat = grp('dim_lat', root);
	for (const y of [5.5, 10.5, 14.2]) ring(lat, Math.sqrt(256 - y * y), 40, 0.09, 0.09, y);
	const band = grp('acc_band', root);
	ring(band, 16.3, 48, 0.18, 0.4, 0.3);
	const marks = grp('hot_marks', band);
	for (let i = 0; i < 24; i++) box(marks, [16.4 * sin(i * 15), 0.9, 16.4 * cos(i * 15)], [0.14, i % 2 ? 0.9 : 1.8, 0.14], [0, i * 15, 0]);
	const floor = grp('floor', root);
	for (let i = 0; i < 12; i++) radial(floor, i * 30, 13, i % 3 ? 14.8 : 15.6, i % 3 ? 0.18 : 0.32, 0.1, 0.08);
	ring(floor, 4, 24, 0.14, 0.1, 0.08);
	const fh = grp('hot_floor_hand', root);
	hand(fh, 11.5, 0.22, 0.1, 0.12);
	const cap = grp('hot_cap', root);
	ring(cap, 3, 16, 0.25, 0.25, 15.7);

	const a = clip('loop', 16, true);
	keys(a, spin, 'rotation', [[0, [0, 0, 0]], [8, [0, 180, 0]], [16, [0, 360, 0]]]);
	keys(a, band, 'rotation', [[0, [0, 0, 0]], [8, [0, -180, 0]], [16, [0, -360, 0]]]);
	keys(a, fh, 'rotation', [[0, [0, 0, 0]], [8, [0, -360, 0]], [16, [0, -720, 0]]]);
	const br = '1+math.sin(q.anim_time*45)*0.015';
	keys(a, root, 'scale', [[0, [br, br, br]]]);
	save('time_bubble', [3, 2, 0]);
}

// ---------------------------------------------------------------- stasis: a hexagonal crystal of frozen time (radius 10, 32 high; scaled to the target)
async function stasis() {
	await project('time_stasis');
	const root = grp('stasis');
	const R = 10, A = R * cos(30);
	const frame = grp('frame', root);
	for (let k = 0; k < 6; k++) {
		const c = 30 + k * 60, m = k * 60;
		box(frame, [R * sin(c), 16, R * cos(c)], [0.4, 30, 0.4]);
		for (const y of [1, 31]) box(frame, [A * sin(m), y, A * cos(m)], [R * 1.02, 0.35, 0.35], [0, m, 0]);
	}
	const panes = grp('dim_panes', root);
	for (let k = 0; k < 6; k++) { const m = k * 60; box(panes, [A * sin(m), 16, A * cos(m)], [R * 0.96, 29.4, 0.06], [0, m, 0]); }
	const mid = grp('dim_mid', root);
	for (let k = 0; k < 6; k++) { const m = k * 60; box(mid, [A * sin(m), 16, A * cos(m)], [R * 1.0, 0.2, 0.2], [0, m, 0]); }
	const tip = grp('hot_tip', root);
	[[31.6, 7], [32.6, 5], [33.6, 3.2], [34.6, 1.6], [35.4, 0.6]].forEach(([y, w]) => box(tip, [0, y, 0], [w, 1, w], [0, 30, 0]));
	const ra = grp('acc_ring_a', root, [0, 9, 0]);
	ring(ra, 13, 36, 0.3, 0.3, 9);
	for (let i = 0; i < 12; i++) radial(ra, i * 30, 13.2, i % 3 ? 14 : 14.8, 0.25, 0.25, 9);
	const rb = grp('acc_ring_b', root, [0, 23, 0], [7, 0, -6]);
	ring(rb, 12, 36, 0.3, 0.3, 23);
	for (let i = 0; i < 12; i++) radial(rb, i * 30, 12.2, i % 3 ? 13 : 13.8, 0.25, 0.25, 23);
	const orbit = grp('orbit', root, [0, 16, 0]);
	for (let k = 0; k < 4; k++) {
		const s = grp('hot_shard' + k, orbit, [15 * sin(k * 90), 16, 15 * cos(k * 90)]);
		box(s, [15 * sin(k * 90), 16 + (k % 2 ? 3 : -3), 15 * cos(k * 90)], [1.2, 2.6, 1.2], [0, 45, 0]);
	}
	const a = clip('loop', 4, true);
	keys(a, ra, 'rotation', [[0, [0, 0, 0]], [2, [0, 180, 0]], [4, [0, 360, 0]]]);
	keys(a, rb, 'rotation', [[0, [0, 0, 0]], [2, [0, -180, 0]], [4, [0, -360, 0]]]);
	keys(a, orbit, 'rotation', [[0, [0, 0, 0]], [4, [0, 180, 0]]]);
	keys(a, orbit, 'position', [[0, ['0', 'math.sin(q.anim_time*90)*1.5', '0']]]);
	save('time_stasis', [2, 3, 0]);
}

// ---------------------------------------------------------------- accelerate: gears racing on the ground (radius 16 = 1 block, scaled by the radius)
async function gears() {
	await project('time_gears');
	const root = grp('gears');
	const big = grp('gear_big', root);
	gear(big, 8.5, 16);
	const ga = grp('gear_a', root, [14.4 * sin(40), 0, 14.4 * cos(40)]);
	gear(ga, 3.6, 8);
	const gb = grp('gear_b', root, [14.4 * sin(220), 0, 14.4 * cos(220)]);
	gear(gb, 3.6, 8);
	const gc = grp('acc_gear_c', root, [12.6 * sin(130), 0, 12.6 * cos(130)]);
	gear(gc, 2.2, 6);
	const dial = grp('acc_dial', root);
	ring(dial, 16, 64, 0.18, 0.1, 0.06);
	for (let i = 0; i < 12; i++) radial(dial, i * 30, 16.2, i % 3 ? 17 : 17.8, i % 3 ? 0.18 : 0.32, 0.1, 0.06);
	const hd = grp('hot_hand', root);
	hand(hd, 15, 0.22, 0.12, 0.5);
	const a = clip('loop', 2, true);
	keys(a, big, 'rotation', [[0, [0, 0, 0]], [1, [0, -180, 0]], [2, [0, -360, 0]]]);
	keys(a, ga, 'rotation', [[0, [0, 0, 0]], [1, [0, 450, 0]], [2, [0, 900, 0]]]);
	keys(a, gb, 'rotation', [[0, [0, 0, 0]], [1, [0, 450, 0]], [2, [0, 900, 0]]]);
	keys(a, gc, 'rotation', [[0, [0, 0, 0]], [1, [0, -360, 0]], [2, [0, -720, 0]]]);
	keys(a, dial, 'rotation', [[0, [0, 0, 0]], [2, [0, 90, 0]]]);
	keys(a, hd, 'rotation', [[0, [0, 0, 0]], [1, [0, -360, 0]], [2, [0, -720, 0]]]);
	save('time_gears', [3, 1, 0]);
}

// ---------------------------------------------------------------- hourglass (16 high): "loop" runs the sand down, "rewind" runs it back up
async function hourglass() {
	await project('time_hourglass');
	const root = grp('hourglass', null, [0, 8, 0]);
	const flip = grp('flip', root, [0, 8, 0]);
	const frame = grp('frame', flip, [0, 8, 0]);
	box(frame, [0, 15.5, 0], [9, 1, 9], [0, 0, 0]);
	box(frame, [0, 0.5, 0], [9, 1, 9], [0, 0, 0]);
	box(frame, [0, 16.2, 0], [6, 0.5, 6], [0, 45, 0]);
	box(frame, [0, -0.2, 0], [6, 0.5, 6], [0, 45, 0]);
	for (let k = 0; k < 3; k++) box(frame, [4.2 * sin(k * 120 + 45), 8, 4.2 * cos(k * 120 + 45)], [0.6, 14, 0.6]);
	const bulbs = grp('dim_bulbs', flip, [0, 8, 0]);
	const layers = [[14.3, 6.4], [12.9, 6.9], [11.4, 5.9], [10, 3.8], [9, 1.4]];
	for (const [y, w] of layers) { box(bulbs, [0, y, 0], [w, 1.5, w], [0, 45, 0]); box(bulbs, [0, 16 - y, 0], [w, 1.5, w], [0, 45, 0]); }
	const top = grp('sand_top', flip, [0, 8.8, 0]);
	[[9.4, 1.2, 0.8], [10.4, 3, 1.2], [11.6, 4.6, 1.2], [12.7, 5.2, 1]].forEach(([y, w, h]) => box(top, [0, y, 0], [w, h, w], [0, 45, 0]));
	const bot = grp('sand_bot', flip, [0, 1, 0]);
	[[1.6, 5.6, 1.2], [2.7, 4.4, 1], [3.6, 2.6, 0.8], [4.3, 1, 0.6]].forEach(([y, w, h]) => box(bot, [0, y, 0], [w, h, w], [0, 45, 0]));
	const stream = grp('hot_stream', flip, [0, 8.8, 0]);
	box(stream, [0, 5.2, 0], [0.25, 7.2, 0.25]);

	const one = [1, 1, 1], low = [0.15, 0.05, 0.15], zero = [0, 0, 0];
	const a = clip('loop', 3, true);
	keys(a, root, 'rotation', [[0, [0, 0, 0]], [3, [0, 120, 0]]]);
	keys(a, flip, 'rotation', [[0, [0, 0, 0]], [2.6, [0, 0, 0]], [3, [0, 0, 180]]]);
	keys(a, top, 'scale', [[0, one], [2.5, low], [3, low]]);
	keys(a, bot, 'scale', [[0, low], [2.5, one], [3, one]]);
	keys(a, stream, 'scale', [[0, one], [2.5, one], [2.55, zero], [3, zero]]);
	// rewind: the sand climbs back up and the glass turns the other way
	const r = clip('rewind', 3, true);
	keys(r, root, 'rotation', [[0, [0, 0, 0]], [3, [0, -120, 0]]]);
	keys(r, flip, 'rotation', [[0, [0, 0, 0]], [2.6, [0, 0, 0]], [3, [0, 0, -180]]]);
	keys(r, top, 'scale', [[0, low], [2.5, one], [3, one]]);
	keys(r, bot, 'scale', [[0, one], [2.5, low], [3, low]]);
	keys(r, stream, 'scale', [[0, one], [2.5, one], [2.55, zero], [3, zero]]);
	save('time_hourglass', [1.5, 1.5, 0.5]);
}

// ---------------------------------------------------------------- halo: a ring of clock marks (radius 16 = 1 block, scaled by the radius)
async function halo() {
	await project('time_halo');
	const root = grp('halo');
	ring(root, 16, 48, 0.45, 0.3);
	const hot = grp('hot_ring', root);
	ring(hot, 15, 48, 0.12, 0.34);
	for (let i = 0; i < 12; i++) {
		if (i % 3 === 0) box(hot, [17.6 * sin(i * 30), 0, 17.6 * cos(i * 30)], [1.1, 1.1, 1.1], [45, i * 30, 0]);
		else radial(root, i * 30, 16.4, 17.5, 0.22, 0.3);
	}
	const inner = grp('acc_inner', root);
	ring(inner, 12.5, 40, 0.18, 0.22);
	for (let i = 0; i < 24; i++) radial(inner, i * 15 + 7.5, 11.5, 12.2, 0.14, 0.22);
	const a = clip('loop', 6, true);
	keys(a, root, 'rotation', [[0, [0, 0, 0]], [3, [0, -180, 0]], [6, [0, -360, 0]]]);
	keys(a, root, 'position', [[0, ['0', 'math.sin(q.anim_time*60)*0.6', '0']]]);
	keys(a, inner, 'rotation', [[0, [0, 0, 0]], [3, [0, 360, 0]], [6, [0, 720, 0]]]);
	save('time_halo', [2.5, 1, 0]);
}

// ---------------------------------------------------------------- rift: an upright clock-portal facing along -Z (radius 16 = 1 block, centred on its origin)
async function rift() {
	await project('time_rift');
	const root = grp('rift', null, [0, 0, 0], [90, 0, 0]);
	const outer = grp('spin_outer', root);
	ring(outer, 16, 48, 0.7, 0.4);
	const marks = grp('hot_marks', outer);
	for (let i = 0; i < 12; i++) radial(marks, i * 30, 16.6, i % 3 ? 18 : 19.2, i % 3 ? 0.3 : 0.55, 0.4);
	const inner = grp('acc_inner', root);
	ring(inner, 11, 36, 0.28, 0.3);
	const swirl = grp('dim_swirl', root);
	for (let k = 0; k < 6; k++) {
		let p = null;
		for (let j = 0; j <= 4; j++) {
			const r = 3 + j * 1.9, a = k * 60 + j * 22;
			const q = [r * sin(a), r * cos(a)];
			if (p) seg(swirl, p, q, 0.35, 0.3);
			p = q;
		}
	}
	const core = grp('hot_core', root);
	ring(core, 2.6, 16, 0.45, 0.4);
	box(core, [0, 0, 0], [1.4, 0.4, 1.4], [0, 45, 0]);
	const a = clip('loop', 1, true);
	keys(a, outer, 'rotation', [[0, [0, 0, 0]], [1, [0, -90, 0]]]);
	keys(a, inner, 'rotation', [[0, [0, 0, 0]], [1, [0, 180, 0]]]);
	keys(a, swirl, 'rotation', [[0, [0, 0, 0]], [0.5, [0, -180, 0]], [1, [0, -360, 0]]]);
	save('time_rift', [2.5, 2.5, 0]);
}

const built = [];
for (const [name, fn] of Object.entries({ clock, bubble, stasis, gears, hourglass, halo, rift })) {
	await fn();
	built.push(name + ':' + Cube.all.length);
}
const back = ModelProject.all.find(p => p.uuid === prev);
if (back) back.select();
return built;
