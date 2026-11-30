// Bone path models for GeckoLib, built in Blockbench in a vanilla style: run through the Blockbench MCP eval_code (it
// reads this file with Blockbench.read). Each model gets its own tab "bone_<name>", is saved to
// blockbench/bone_<name>.bbmodel and written to assets/maxi/geo/bone_<name>.geo.json + animations/bone_<name>.animation.json.
// Units: 1/16 block, y up, front = -Z.
//
// Vanilla look: chunky, mostly axis-aligned cubes with per-face UVs at 1 texel per pixel (no face larger than 16), so the
// vanilla bone block texture sits on them like on a block. Materials by bone-name prefix (client/render/BonePasses):
// bone* = bone block side, end* = bone block top (the ring of a cut bone, on the ends). No glow.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
let n = 0;

function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
/** A cube from its centre and size, per-face UVs at 1 texel per pixel. */
function box(g, c, s, rot = [0, 0, 0]) {
	const cube = new Cube({ name: 'c' + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2], to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2],
		origin: [c[0], c[1], c[2]], rotation: rot, box_uv: false, autouv: 1 });
	cube.addTo(g);
	cube.init();
	cube.mapAutoUV();
	return cube;
}
/** A cube from its lower corner (block-like building). */
function blk(g, from, size, rot = [0, 0, 0]) {
	return box(g, [from[0] + size[0] / 2, from[1] + size[1] / 2, from[2] + size[2] / 2], size, rot);
}

function keys(anim, g, channel, list) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, interp] of list) ba.addKeyframe({ channel, time: t, interpolation: interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 60 }).add(false);
}
/** GeckoLib needs at least one keyframe in every clip. */
function still(root) { keys(clip('loop', 1, true), root, 'rotation', [[0, [0, 0, 0]], [1, [0, 0, 0]]]); }

async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name;
	Project.model_identifier = name;
	Project.geometry_name = name;
	Project.box_uv = false;
	Project.texture_width = 16;
	Project.texture_height = 16;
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

// ---------------------------------------------------------------- the thrown bone spear: small, like an arrow or a trident, point first (-Z)
async function javelin() {
	await project('bone_javelin');
	const root = grp('javelin');
	const spin = grp('spin', root);
	const b = grp('bone_javelin', spin), e = grp('end_javelin', spin);
	box(b, [0, 0, 1], [1.5, 1.5, 12]);
	box(b, [0, 0, -5.5], [2.5, 2.5, 2]);
	box(b, [0, 0, -7.5], [1.5, 1.5, 2]);
	box(b, [0, 0, -9.25], [0.75, 0.75, 1.5]);
	box(e, [0, 0, 7.75], [2.5, 2.5, 1.5]);
	still(root); // flies steady, point first: no roll
	save('bone_javelin', [6, 6, 20]);
}

// ---------------------------------------------------------------- the bone pillar: a crooked stack of bone, narrowing to a point
// Base on y = 0, about 2.6 blocks high at size 1. The renderer drives it up out of the ground.
async function pillar() {
	await project('bone_pillar');
	const root = grp('pillar');
	const b = grp('bone_pillar', root), e = grp('end_pillar', root);
	// [width, height, x offset, z offset]: each piece a little narrower and a little off-centre, like a grown bone
	const parts = [[10, 8, 0, 0], [8, 10, 0.5, -0.5], [6, 10, 1, -1], [4, 8, 1.5, -1], [2, 6, 2, -1.5]];
	let y = 0;
	for (const [w, h, x, z] of parts) {
		blk(b, [x - w / 2, y, z - w / 2], [w, h, w]);
		blk(e, [x - w / 2 - 0.05, y + h - 0.5, z - w / 2 - 0.05], [w + 0.1, 0.55, w + 0.1]); // the ring of the cut bone on top
		y += h;
	}
	// chunks of bone thrown up round the foot
	for (const [x, z, s, r] of [[7, 2, 4, 22.5], [-6, 5, 3, -22.5], [-4, -7, 4, 45], [5, -6, 3, 22.5], [1, 8, 3, 0]])
		box(b, [x, s / 2 - 0.5, z], [s, s, s], [r / 2, r, 0]);
	still(root);
	save('bone_pillar', [24, 44, 24]);
}

// ---------------------------------------------------------------- the bone prison: a ribcage closed round the victim
// A spine of vertebrae behind the victim, five pairs of ribs growing from it round both sides to a breastbone in front,
// an arch over the top. 1 block wide inside and 2 blocks high at scale 1; the renderer scales it to the caged mob.
/** A bar from p to q (3D), w thick: rotated about X then Y. */
function seg(g, p, q, w) {
	const v = [q[0] - p[0], q[1] - p[1], q[2] - p[2]], L = Math.hypot(...v);
	const pitch = Math.asin(v[1] / L) * 180 / Math.PI, yaw = Math.atan2(v[0], v[2]) * 180 / Math.PI;
	return box(g, [(p[0] + q[0]) / 2, (p[1] + q[1]) / 2, (p[2] + q[2]) / 2], [w, w, L + w * 0.6], [-pitch, yaw, 0]);
}
async function prison() {
	await project('bone_prison');
	const root = grp('prison');
	const R = 9, H = 32;
	const a = clip('rise', 0.7, false);
	// the spine, rising out of the ground first
	const spine = grp('spine', root, [0, 0, R]);
	const sb = grp('bone_spine', spine), se = grp('end_spine', spine);
	for (let y = 0; y < H - 2; y += 3) {
		blk(sb, [-2, y, R - 2], [4, 2, 4]);
		blk(se, [-1.5, y + 2, R - 1.5], [3, 1, 3]);
		blk(sb, [-0.5, y + 0.5, R + 2], [1, 1.5, 2]); // the spinous process, pointing out behind
	}
	keys(a, spine, 'position', [[0, [0, -H, 0]], [0.25, [0, 1, 0], 'catmullrom'], [0.32, [0, 0, 0], 'catmullrom']]);
	// five pairs of ribs, each growing out of the spine round both sides, sloping down toward the front
	for (let i = 0; i < 4; i++) {
		const y = 14 + i * 5.5;
		const rib = grp('rib' + i, root, [0, y, R]);
		const rb = grp('bone_rib' + i, rib), re = grp('end_rib' + i, rib);
		for (const s of [1, -1]) {
			let prev = null;
			for (let k = 0; k <= 8; k++) {
				const th = k * 22.5 * Math.PI / 180, rr = R * (1 - 0.08 * Math.sin(th));
				const pt = [s * rr * Math.sin(th), y - 9 * Math.pow(k / 8, 1.4), rr * Math.cos(th)];
				if (prev) seg(rb, prev, pt, i === 0 ? 1.4 : 1.8);
				prev = pt;
			}
		}
		box(re, [0, y - 9, -R], [2.6, 2.6, 2.6]); // where the ribs meet the breastbone
		const d0 = 0.2 + i * 0.07;
		keys(a, rib, 'scale', [[0, [0, 1, 0]], [d0, [0, 1, 0]], [d0 + 0.2, [1.08, 1, 1.08], 'catmullrom'], [d0 + 0.28, [1, 1, 1], 'catmullrom']]);
	}
	// the breastbone in front and the arch over the top, last
	const top = grp('top', root, [0, H, 0]);
	const tb = grp('bone_top', top), te = grp('end_top', top);
	blk(tb, [-1, 3, -R - 1], [2, 24, 2]);
	let prev = [0, H - 2, R];
	for (let k = 1; k <= 8; k++) {
		const th = k * 22.5 * Math.PI / 180;
		const pt = [0, (H - 2) + 4 * Math.sin(th) - (k / 8) * 4, R * Math.cos(th)];
		seg(tb, prev, pt, 2);
		prev = pt;
	}
	box(te, [0, H + 1.5, 0], [3, 3, 3]);
	keys(a, top, 'scale', [[0, [0, 0, 0]], [0.5, [0, 0, 0]], [0.62, [1.1, 1.1, 1.1], 'catmullrom'], [0.7, [1, 1, 1], 'catmullrom']]);
	// chunks of the ground the ribs broke through
	const ground = grp('bone_ground', root);
	for (const [x, z, sz] of [[R, 2, 3], [-R, -2, 3], [6, -R + 1, 2.5], [-6, R - 1, 2.5], [-R + 1, 6, 2], [R - 1, -6, 2]])
		box(ground, [x, sz / 2 - 0.5, z], [sz, sz, sz], [0, 22.5, 0]);
	keys(clip('loop', 2, true), top, 'scale', [[0, [1, 1, 1]], [1, [1.03, 1.03, 1.03], 'catmullrom'], [2, [1, 1, 1], 'catmullrom']]);
	save('bone_prison', [24, 38, 26]);
}

// ---------------------------------------------------------------- a piece of the bone wall: a slab of bone a block wide with a jagged top
async function wall() {
	await project('bone_wall');
	const root = grp('wall');
	const b = grp('bone_wall', root), e = grp('end_wall', root);
	blk(b, [-8, 0, -3], [16, 8, 6]);
	blk(b, [-7, 8, -2.5], [14, 8, 5]);
	blk(b, [-6, 16, -2.5], [6, 7, 5]);
	blk(b, [1, 16, -2], [5, 5, 4]);
	blk(b, [-5, 23, -2], [3, 4, 3]);
	blk(b, [3, 21, -1.5], [2, 5, 2]);
	blk(e, [-6.05, 22.5, -2.55], [6.1, 0.55, 5.1]);
	blk(e, [0.95, 20.5, -2.05], [5.1, 0.55, 4.1]);
	blk(e, [-5.05, 26.5, -2.05], [3.1, 0.55, 3.1]);
	blk(e, [2.95, 25.5, -1.55], [2.1, 0.55, 2.1]);
	still(root);
	save('bone_wall', [18, 28, 8]);
}

// ---------------------------------------------------------------- the bone sentinel: a column of vertebrae; the renderer sets a vanilla skeleton skull on top (y = 31)
async function sentinel() {
	await project('bone_sentinel');
	const root = grp('sentinel');
	const body = grp('body', root);
	const b = grp('bone_column', body), e = grp('end_column', body);
	blk(b, [-5, 0, -5], [10, 5, 10]);
	let y = 5;
	for (const [w, h, r] of [[8, 6, 0], [6, 2, 45], [8, 6, 0], [6, 2, 45], [7, 6, 0], [5, 2, 45], [6, 4, 0]]) {
		box(b, [0, y + h / 2, 0], [w, h, w], [0, r, 0]);
		if (h > 2) box(e, [0, y + h - 0.25, 0], [w + 0.1, 0.55, w + 0.1], [0, r, 0]);
		y += h;
	}
	// two ribs reaching up round the column
	for (const s of [1, -1]) {
		blk(b, [s * 4 - 1, 12, -1], [2, 6, 2]);
		blk(b, [s * 6 - 1, 16, -1], [2, 6, 2]);
		blk(b, [s * 6.5 - 1, 22, -1], [2, 4, 2]);
		blk(b, [s * 4 - 1, 26, -1], [2, 2, 2]);
	}
	const a = clip('rise', 0.7, false);
	keys(a, body, 'position', [[0, [0, -34, 0]], [0.38, [0, 2, 0], 'catmullrom'], [0.55, [0, -0.5, 0], 'catmullrom'], [0.7, [0, 0, 0], 'catmullrom']]);
	keys(clip('loop', 1, true), body, 'position', [[0, [0, 0, 0]], [1, [0, 0, 0]]]);
	save('bone_sentinel', [16, 40, 16]);
}

// ---------------------------------------------------------------- the ripped skeleton: the vanilla skeleton's shape and UV layout,
// drawn with textures/entity/skeleton/skeleton.png (64 x 32, box UV); "rip": torn out arched back with the limbs trailing,
// flailing, hanging limp before the caster and twitching, then falling forward in a heap (3 s, holds the last frame)
async function skeleton() {
	await project('bone_skeleton');
	Project.box_uv = true;
	Project.texture_width = 64;
	Project.texture_height = 32;
	const cube = (g, from, size, uv, mirror) => {
		const c = new Cube({ name: 'c' + (n++), from, to: [from[0] + size[0], from[1] + size[1], from[2] + size[2]], origin: g.origin.slice(), box_uv: true, uv_offset: uv, mirror_uv: !!mirror });
		c.addTo(g); c.init(); return c;
	};
	const root = grp('skeleton', null, [0, 12, 0]);
	const body = grp('body', root, [0, 24, 0]);
	cube(body, [-4, 12, -2], [8, 12, 4], [16, 16]);
	const head = grp('head', body, [0, 24, 0]);
	cube(head, [-4, 24, -4], [8, 8, 8], [0, 0]);
	const ra = grp('right_arm', body, [-5, 22, 0]), la = grp('left_arm', body, [5, 22, 0]);
	cube(ra, [-6, 12, -1], [2, 12, 2], [40, 16]);
	cube(la, [4, 12, -1], [2, 12, 2], [40, 16], true);
	const rl = grp('right_leg', root, [-2, 12, 0]), ll = grp('left_leg', root, [2, 12, 0]);
	cube(rl, [-3, 0, -1], [2, 12, 2], [0, 16]);
	cube(ll, [1, 0, -1], [2, 12, 2], [0, 16], true);
	const a = clip('rip', 3, false);
	const C = 'catmullrom';
	keys(a, root, 'rotation', [[0, [-25, 0, 0]], [0.35, [-38, 0, 0], C], [0.8, [10, 0, 0], C], [1.0, [16, 0, 0], C], [2.2, [14, 0, 0], C], [2.6, [82, 0, 0], C], [3.0, [86, 0, 0], C]]);
	keys(a, root, 'position', [[0, [0, 0, 0]], [2.2, [0, 0, 0]], [2.6, [0, -9, -2], C], [3.0, [0, -10, -2], C]]);
	keys(a, head, 'rotation', [[0, [-35, 0, 0]], [0.35, [-42, 10, 0], C], [0.8, [25, 0, 0], C], [1.3, [35, -8, 0], C], [1.45, [18, 6, 0], C], [1.6, [36, 0, 0], C], [2.6, [20, 0, 0], C]]);
	keys(a, body, 'rotation', [[0, [0, 0, 0]], [0.35, [-8, 0, 0], C], [0.8, [6, 0, 4], C], [1.3, [6, 0, -3], C], [1.45, [10, 0, 5], C], [1.6, [6, 0, 0], C]]);
	keys(a, ra, 'rotation', [[0, [-60, 0, 25]], [0.2, [-120, 0, 35], C], [0.35, [-150, 0, 30], C], [0.8, [15, 0, 8], C], [1.2, [5, 0, 5], C], [1.4, [-30, 0, 15], C], [1.55, [20, 0, 10], C], [2.6, [-160, 0, 15], C]]);
	keys(a, la, 'rotation', [[0, [-55, 0, -25]], [0.2, [-110, 0, -40], C], [0.35, [-145, 0, -30], C], [0.8, [12, 0, -8], C], [1.2, [5, 0, -5], C], [1.4, [-20, 0, -12], C], [1.55, [18, 0, -10], C], [2.6, [-150, 0, -20], C]]);
	keys(a, rl, 'rotation', [[0, [30, 0, 5]], [0.35, [42, 0, 10], C], [0.8, [-6, 0, 3], C], [1.2, [8, 0, 0], C], [1.45, [-12, 0, 2], C], [1.6, [6, 0, 0], C], [2.6, [-40, 0, 6], C]]);
	keys(a, ll, 'rotation', [[0, [24, 0, -5]], [0.35, [36, 0, -10], C], [0.8, [4, 0, -3], C], [1.2, [-6, 0, 0], C], [1.45, [10, 0, -2], C], [1.6, [-4, 0, 0], C], [2.6, [-30, 0, -8], C]]);
	save('bone_skeleton', [20, 34, 20]);
}

// ---------------------------------------------------------------- legs with knees for the bone charge stance (B)
// The vanilla player model has no knees and PAL's bend does not draw on it, so during the stance the vanilla legs are hidden
// and these are drawn instead (client BoneStanceLegs), with the player's own skin (64 x 64, box UV: legs and trousers),
// in the same frame as the body after PAL's body transform (hip at y = 12, front -Z, the right leg at +x).
// Pose, in the world: thighs 50 degrees forward, shins 25 degrees back from upright; the body leans 28 forward about the
// hip (PAL), so relative to it the thighs are at 50 + 28 and the knees bent by -75; feet on the ground with the body lowered
// by 12 - 6 cos 50 - 6 cos 25 = 2.7 px (charge_bone in gen_poses.js).
async function legs() {
	await project('bone_stance_legs');
	Project.box_uv = true;
	Project.texture_width = 64;
	Project.texture_height = 64;
	const cube = (g, from, size, uv, inflate) => {
		const c = new Cube({ name: 'c' + (n++), from, to: [from[0] + size[0], from[1] + size[1], from[2] + size[2]], origin: g.origin.slice(), box_uv: true, uv_offset: uv, inflate: inflate || 0 });
		c.addTo(g); c.init(); return c;
	};
	const root = grp('legs');
	for (const [s, name, skin, pants] of [[1, 'right', [0, 16], [0, 32]], [-1, 'left', [16, 48], [0, 48]]]) {
		const thigh = grp(name + '_thigh', root, [s * 2, 12, 0], [78, 0, s * 7]);
		const x0 = s > 0 ? 0 : -4;
		cube(thigh, [x0, 6, -2], [4, 6, 4], skin);
		cube(thigh, [x0, 6, -2], [4, 6, 4], pants, 0.25);
		const shin = grp(name + '_shin', thigh, [s * 2, 6, 0], [-75, 0, 0]);
		cube(shin, [x0, 0, -2], [4, 6, 4], [skin[0], skin[1] + 6]);
		cube(shin, [x0, 0, -2], [4, 6, 4], [pants[0], pants[1] + 6], 0.25);
	}
	keys(clip('loop', 1, true), root, 'rotation', [[0, [0, 0, 0]], [1, [0, 0, 0]]]);
	save('bone_stance_legs', [16, 16, 16]);
}

const only = typeof BONE_ONLY !== 'undefined' ? BONE_ONLY : null;
const all = { javelin, pillar, prison, wall, sentinel, skeleton, legs };
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) { await f(); done.push(k + ':' + Cube.all.length); }
return done;
