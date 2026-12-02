// The Decay path's body clips for the player rig, keyed in Blockbench: run through the Blockbench MCP eval_code
// (Blockbench.read this file) with DP_MODE: 'build' makes the tab "decay_poses" (the rig's body from skeleton_rip.bbmodel)
// and keys the clips; 'export' writes animations/decay.animation.json (PlayerRig: clips decay_* and dcv_*) and
// blockbench/decay_poses.bbmodel. Cast clips are named after their skill (PlayerCasting plays them stretched to the pose).
// Angles as in gen_rip_poses.js / gen_overgrowth_poses.js: body x = lean back+, y = turn left+; head x = look up+; limbs
// written as a body bends (arms/legs x = swing back+, z = out; forearms x = elbow bend-; shins x = knee bend+), flipped
// on keying; legs given as seen in the world (the body's lean taken off).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const read = p => { let s; Blockbench.read([p], { readtype: 'text' }, f => { s = f[0].content; }); return s; };
const C = 'catmullrom', L = 'linear';
const BONES = ['body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const LIMB = ['right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const N = { body: [0, 0, 0], lift: 0, head: [0, 0, 0], right_arm: [0, 0, 5], right_forearm: [0, 0, 0], left_arm: [0, 0, -5], left_forearm: [0, 0, 0],
	right_leg: [0, 0, 0], right_shin: [0, 0, 0], left_leg: [0, 0, 0], left_shin: [0, 0, 0] };
const P = o => Object.assign({}, N, o);
const W = (b, o) => Object.assign({}, b, o);

// the drain: the right claw thrust at the foe, fingers hooked, the body leaning back against the pull
const DRAIN = P({ body: [6, -12, 0], lift: -0.8, head: [-2, 10, 0], right_arm: [-86, 6, 4], right_forearm: [-14, 0, 0], left_arm: [26, 0, -20], left_forearm: [-48, 0, 0],
	right_leg: [10, 0, 3], left_leg: [-16, 0, -3], left_shin: [16, 0, 0] });
const CLIPS = {
	decay_flesh: { len: 1, keys: [[0, P({})], [0.25, W(DRAIN, { body: [-4, -10, 0], right_arm: [-96, 6, 4] })], [0.6, DRAIN], [1, W(DRAIN, { right_forearm: [-20, 0, 0], body: [8, -12, 0] })]] },
	decay_ground: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [6, 0, 0], lift: 0.6, head: [10, 0, 0], right_arm: [-150, 0, 10], right_forearm: [-30, 0, 0], left_arm: [-20, 0, -25], left_forearm: [-30, 0, 0] })],
		[0.5, P({ body: [-40, 0, 0], lift: -5, head: [20, 0, 0], right_arm: [-40, 0, 8], right_forearm: [-6, 0, 0], left_arm: [10, 0, -30], left_forearm: [-40, 0, 0],
			right_leg: [-30, 0, 4], right_shin: [70, 0, 0], left_leg: [20, 0, -4], left_shin: [40, 0, 0] })],
		[1, P({ body: [-36, 0, 0], lift: -4.6, head: [18, 0, 0], right_arm: [-44, 0, 8], right_forearm: [-8, 0, 0], left_arm: [8, 0, -30], left_forearm: [-40, 0, 0],
			right_leg: [-28, 0, 4], right_shin: [64, 0, 0], left_leg: [18, 0, -4], left_shin: [36, 0, 0] })]] },
	decay_decompose: { len: 1, keys: [[0, P({})],
		[0.2, P({ body: [-8, -12, 0], head: [4, 10, 0], right_arm: [-92, 0, 6], right_forearm: [-4, 0, 0], left_arm: [20, 0, -15], left_forearm: [-30, 0, 0], left_leg: [-14, 0, 0], left_shin: [12, 0, 0] })],
		[0.45, P({ body: [10, 14, 0], lift: -0.6, head: [-4, -6, 0], right_arm: [-40, 0, 20], right_forearm: [-110, 0, 0], left_arm: [10, 0, -20], left_forearm: [-30, 0, 0], right_leg: [8, 0, 3], left_leg: [-12, 0, -3] })],
		[1, P({ body: [8, 12, 0], lift: -0.5, head: [-2, -4, 0], right_arm: [-36, 0, 22], right_forearm: [-114, 0, 0], left_arm: [8, 0, -18], left_forearm: [-28, 0, 0], right_leg: [6, 0, 3], left_leg: [-10, 0, -3] })]] },
	decay_roots: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [-24, 0, 0], lift: -3, head: [10, 0, 0], right_arm: [-20, 0, 30], right_forearm: [-20, 0, 0], left_arm: [-20, 0, -30], left_forearm: [-20, 0, 0],
			right_leg: [-20, 0, 6], right_shin: [40, 0, 0], left_leg: [-20, 0, -6], left_shin: [40, 0, 0] })],
		[0.6, P({ body: [14, 0, 0], lift: 0.6, head: [24, 0, 0], right_arm: [-160, 0, 30], right_forearm: [-30, 0, 0], left_arm: [-160, 0, -30], left_forearm: [-30, 0, 0] })],
		[1, P({ body: [10, 0, 0], lift: 0.4, head: [18, 0, 0], right_arm: [-150, 0, 34], right_forearm: [-40, 0, 0], left_arm: [-150, 0, -34], left_forearm: [-40, 0, 0] })]] },
	decay_plague: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [12, 0, 0], head: [10, 0, 0], right_arm: [-30, 0, 10], right_forearm: [-110, 0, 0], left_arm: [-30, 0, -10], left_forearm: [-110, 0, 0] })],
		[0.55, P({ body: [-16, 0, 0], lift: -0.8, head: [-4, 0, 0], right_arm: [-86, 0, 12], right_forearm: [-6, 0, 0], left_arm: [-86, 0, -12], left_forearm: [-6, 0, 0], right_leg: [16, 0, 2], left_leg: [-20, 0, -2], left_shin: [16, 0, 0] })],
		[1, P({ body: [-14, 0, 0], lift: -0.7, head: [-2, 0, 0], right_arm: [-82, 0, 14], right_forearm: [-10, 0, 0], left_arm: [-82, 0, -14], left_forearm: [-10, 0, 0], right_leg: [14, 0, 2], left_leg: [-18, 0, -2], left_shin: [14, 0, 0] })]] },
	decay_wave: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [0, 40, 0], lift: -1, head: [0, -20, 0], right_arm: [-70, 0, -40], right_forearm: [-30, 0, 0], left_arm: [20, 0, -30], left_forearm: [-40, 0, 0], right_leg: [6, 0, 3], left_leg: [-6, 0, -3] })],
		[0.55, P({ body: [-10, -40, 0], lift: -1.6, head: [6, 20, 0], right_arm: [-80, 0, 70], right_forearm: [-6, 0, 0], left_arm: [30, 0, -20], left_forearm: [-30, 0, 0], right_leg: [-10, 0, 4], right_shin: [20, 0, 0], left_leg: [14, 0, -4] })],
		[1, P({ body: [-8, -36, 0], lift: -1.4, head: [4, 18, 0], right_arm: [-70, 0, 74], right_forearm: [-10, 0, 0], left_arm: [26, 0, -20], left_forearm: [-30, 0, 0], right_leg: [-8, 0, 4], right_shin: [18, 0, 0], left_leg: [12, 0, -4] })]] },
	decay_grasp: { len: 1, keys: [[0, P({})],
		[0.35, P({ body: [16, 0, 0], lift: 0.4, head: [20, 0, 0], right_arm: [-170, 0, 20], right_forearm: [-20, 0, 0], left_arm: [-170, 0, -20], left_forearm: [-20, 0, 0] })],
		[0.6, P({ body: [-20, 0, 0], lift: -2.4, head: [10, 0, 0], right_arm: [-70, 0, 26], right_forearm: [-80, 0, 0], left_arm: [-70, 0, -26], left_forearm: [-80, 0, 0],
			right_leg: [-16, 0, 6], right_shin: [34, 0, 0], left_leg: [-16, 0, -6], left_shin: [34, 0, 0] })],
		[1, P({ body: [-18, 0, 0], lift: -2.2, head: [8, 0, 0], right_arm: [-66, 0, 26], right_forearm: [-90, 0, 0], left_arm: [-66, 0, -26], left_forearm: [-90, 0, 0],
			right_leg: [-14, 0, 6], right_shin: [32, 0, 0], left_leg: [-14, 0, -6], left_shin: [32, 0, 0] })]] },
	decay_collapse: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [14, 0, 0], lift: 0.4, head: [18, 0, 0], right_arm: [-90, 0, 80], right_forearm: [-10, 0, 0], left_arm: [-90, 0, -80], left_forearm: [-10, 0, 0] })],
		[0.5, P({ body: [-22, 0, 0], lift: -2.6, head: [-6, 0, 0], right_arm: [-60, 0, -4], right_forearm: [-100, 0, 0], left_arm: [-60, 0, 4], left_forearm: [-100, 0, 0],
			right_leg: [-18, 0, 6], right_shin: [38, 0, 0], left_leg: [-18, 0, -6], left_shin: [38, 0, 0] })],
		[1, P({ body: [-20, 0, 0], lift: -2.4, head: [-4, 0, 0], right_arm: [-56, 0, -2], right_forearm: [-104, 0, 0], left_arm: [-56, 0, 2], left_forearm: [-104, 0, 0],
			right_leg: [-16, 0, 6], right_shin: [36, 0, 0], left_leg: [-16, 0, -6], left_shin: [36, 0, 0] })]] },
	decay_transform: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [-30, 0, 0], lift: -3, head: [-20, 0, 0], right_arm: [-40, 0, -30], right_forearm: [-110, 0, 0], left_arm: [-40, 0, 30], left_forearm: [-110, 0, 0],
			right_leg: [-20, 0, 4], right_shin: [44, 0, 0], left_leg: [-20, 0, -4], left_shin: [44, 0, 0] })],
		[0.42, P({ body: [-26, 6, 6], lift: -2.8, head: [-16, 10, 0], right_arm: [-44, 0, -26], right_forearm: [-104, 0, 0], left_arm: [-36, 0, 34], left_forearm: [-114, 0, 0],
			right_leg: [-20, 0, 4], right_shin: [44, 0, 0], left_leg: [-20, 0, -4], left_shin: [44, 0, 0] })],
		[0.7, P({ body: [18, 0, 0], lift: 0.2, head: [30, 0, 0], right_arm: [20, 0, 76], right_forearm: [-30, 0, 0], left_arm: [20, 0, -76], left_forearm: [-30, 0, 0], right_leg: [-6, 0, 8], left_leg: [6, 0, -8] })],
		[1, P({ body: [14, 0, 0], lift: 0, head: [24, 0, 0], right_arm: [16, 0, 70], right_forearm: [-34, 0, 0], left_arm: [16, 0, -70], left_forearm: [-34, 0, 0], right_leg: [-6, 0, 8], left_leg: [6, 0, -8] })]] },
	// two seconds of the body coming apart: it convulses, buckles at the knees, then rises with arms flung wide as the blight bursts
	decay_final: { len: 2, keys: [[0, P({})],
		[0.2, P({ body: [10, 10, -8], head: [30, -20, 10], right_arm: [10, 0, 40], right_forearm: [-60, 0, 0], left_arm: [-20, 0, -20], left_forearm: [-80, 0, 0] })],
		[0.4, P({ body: [-14, -10, 8], lift: -1, head: [-20, 20, -14], right_arm: [-30, 0, 20], right_forearm: [-100, 0, 0], left_arm: [20, 0, -50], left_forearm: [-40, 0, 0], right_shin: [20, 0, 0] })],
		[0.6, P({ body: [12, 6, -6], head: [36, -10, 0], right_arm: [30, 0, 50], right_forearm: [-50, 0, 0], left_arm: [30, 0, -50], left_forearm: [-50, 0, 0] })],
		[1.0, P({ body: [-44, 0, 0], lift: -6, head: [10, 0, 0], right_arm: [-40, 0, 20], right_forearm: [-110, 0, 0], left_arm: [-40, 0, -20], left_forearm: [-110, 0, 0],
			right_leg: [-60, 0, 8], right_shin: [100, 0, 0], left_leg: [-40, 0, -8], left_shin: [90, 0, 0] })],
		[1.5, P({ body: [-40, 0, 0], lift: -5.6, head: [6, 0, 0], right_arm: [-36, 0, 22], right_forearm: [-112, 0, 0], left_arm: [-36, 0, -22], left_forearm: [-112, 0, 0],
			right_leg: [-58, 0, 8], right_shin: [96, 0, 0], left_leg: [-38, 0, -8], left_shin: [88, 0, 0] })],
		[1.75, P({ body: [20, 0, 0], lift: 0.6, head: [36, 0, 0], right_arm: [30, 0, 84], right_forearm: [-20, 0, 0], left_arm: [30, 0, -84], left_forearm: [-20, 0, 0], right_leg: [-8, 0, 10], left_leg: [8, 0, -10] })],
		[2, P({ body: [16, 0, 0], lift: 0.4, head: [30, 0, 0], right_arm: [24, 0, 80], right_forearm: [-24, 0, 0], left_arm: [24, 0, -80], left_forearm: [-24, 0, 0], right_leg: [-8, 0, 10], left_leg: [8, 0, -10] })]] },
	// a body being drained: it twists and jerks, an arm up against the stream, the knees giving a little
	dcv_struggle: { len: 1, loop: true, keys: [
		[0, P({ body: [-8, 8, 4], lift: -0.8, head: [-10, 10, 0], right_arm: [-70, 0, 20], right_forearm: [-80, 0, 0], left_arm: [20, 0, -30], left_forearm: [-40, 0, 0], right_shin: [14, 0, 0], left_shin: [10, 0, 0] })],
		[0.12, P({ body: [6, -6, -6], lift: -1.2, head: [16, -14, 6], right_arm: [-50, 0, 30], right_forearm: [-100, 0, 0], left_arm: [30, 0, -40], left_forearm: [-30, 0, 0], right_shin: [18, 0, 0], left_shin: [14, 0, 0] })],
		[0.3, P({ body: [-10, 12, 6], lift: -0.9, head: [-14, 14, -4], right_arm: [-76, 0, 16], right_forearm: [-70, 0, 0], left_arm: [16, 0, -26], left_forearm: [-50, 0, 0], right_shin: [12, 0, 0], left_shin: [8, 0, 0] })],
		[0.55, P({ body: [-4, 4, 2], lift: -1, head: [-6, 6, 0], right_arm: [-66, 0, 24], right_forearm: [-84, 0, 0], left_arm: [24, 0, -32], left_forearm: [-44, 0, 0], right_shin: [16, 0, 0], left_shin: [12, 0, 0] })],
		[0.62, P({ body: [8, -10, -8], lift: -1.4, head: [20, -16, 8], right_arm: [-40, 0, 36], right_forearm: [-104, 0, 0], left_arm: [34, 0, -44], left_forearm: [-26, 0, 0], right_shin: [20, 0, 0], left_shin: [16, 0, 0] })],
		[1, P({ body: [-8, 8, 4], lift: -0.8, head: [-10, 10, 0], right_arm: [-70, 0, 20], right_forearm: [-80, 0, 0], left_arm: [20, 0, -30], left_forearm: [-40, 0, 0], right_shin: [14, 0, 0], left_shin: [10, 0, 0] })]] },
};

// The organic overlay every cast gets (docs/decay-style.md, "unsettling"): before the cast starts the head snaps to a wrong
// angle and a shoulder hitches (a tic), and in the final hold the head twitches and the body sags a little.
function organic(clip) {
	const ks = clip.keys.map(k => [k[0], k[1]]);
	const first = ks[0][1], next = ks[1][0];
	const tic = W(first, { head: [first.head[0] - 8, first.head[1] + 6, 14], body: [first.body[0], first.body[1], -5],
		right_arm: [first.right_arm[0], first.right_arm[1], first.right_arm[2] + 10] });
	ks.splice(1, 0, [Math.min(0.07 * clip.len, next * 0.4), tic]);
	const last = ks[ks.length - 1], prev = ks[ks.length - 2];
	if (last[0] - prev[0] > 0.2) {
		const lp = last[1];
		ks.splice(ks.length - 1, 0, [prev[0] + (last[0] - prev[0]) * 0.55, W(lp, { head: [lp.head[0] + 6, lp.head[1] - 8, -10], lift: lp.lift - 0.3 })]);
	}
	return ks;
}

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (DP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'decay_poses');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'decay_poses';
	Project.save_path = '';
	Animation.all.slice().forEach(a => a.remove(false));
	for (const g of Group.all.slice().filter(g => /^(v_|victim|skeleton)/.test(g.name) && g.parent === 'root')) g.remove(false);
	for (const t of Texture.all.slice().filter(t => t.name !== 'event_horizon_preview')) t.remove(false);
	const t2 = group('torso2'); if (t2) t2.name = 'torso';
	for (const [name, clip] of Object.entries(CLIPS)) {
		const anim = new Animation({ name, length: clip.len, loop: clip.loop ? 'loop' : 'hold', snapping: 100 }).add(false);
		(clip.loop ? clip.keys : organic(clip)).forEach(([t, p], i) => {
			const interp = i === 0 ? L : C;
			const comp = Math.abs(p.body[0]) < 60 ? p.body[0] : 0;
			for (const b of BONES) {
				let v = p[b];
				if (b === 'right_leg' || b === 'left_leg') v = [v[0] + comp, v[1], v[2]];
				key(anim, b, 'rotation', t, LIMB.includes(b) ? [-v[0], v[1], v[2]] : v, interp);
			}
			key(anim, 'body', 'position', t, [0, p.lift, 0], interp);
		});
	}
	Canvas.updateAll();
	return Animation.all.map(a => a.name);
}
if (DP_MODE === 'export') {
	ModelProject.all.find(p => p.name === 'decay_poses').select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\decay.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\decay_poses.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
