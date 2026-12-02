// The Alchemist's body clips for the player rig, keyed in Blockbench like tools/gen_decay_poses.js (same rig, same angle
// conventions): run through the Blockbench MCP eval_code (Blockbench.read this file) with AP_MODE: 'build' makes the tab
// "alchemy_poses" (the rig's body from skeleton_rip.bbmodel) and keys the clips; 'export' writes animations/alchemy.animation.json
// (PlayerRig: clips alchemy_* and charge_alchemy) and blockbench/alchemy_poses.bbmodel. Cast clips are named after their skill
// (PlayerCasting plays them stretched to the skill's pose ticks, shows 0..78 % and blends out over the rest).
// Angles: body x = lean back+, y = turn left+; head x = look up+; arms/legs x = swing back+ (forward is minus), z = out;
// forearms x = elbow bend-; shins x = knee bend+; legs as seen in the world (the body's lean is taken off on keying).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const read = p => { let s; Blockbench.read([p], { readtype: 'text' }, f => { s = f[0].content; }); return s; };
const C = 'catmullrom', L = 'linear';
const BONES = ['body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const LIMB = ['right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const N = { body: [0, 0, 0], lift: 0, head: [0, 0, 0], right_arm: [0, 0, 5], right_forearm: [0, 0, 0], left_arm: [0, 0, -5], left_forearm: [0, 0, 0],
	right_leg: [0, 0, 0], right_shin: [0, 0, 0], left_leg: [0, 0, 0], left_shin: [0, 0, 0] };
const P = o => Object.assign({}, N, o);
const W = (b, o) => Object.assign({}, b, o);

// an overhand throw: wound back by the ear, then the arm whipped forward and down, the body following through
const THROWN = P({ body: [-12, -18, 0], lift: -1, head: [-4, 16, 0], right_arm: [-120, 10, 0], right_forearm: [-10, 0, 0], left_arm: [10, 0, -30], left_forearm: [-40, 0, 0],
	right_leg: [-18, 0, 3], right_shin: [16, 0, 0], left_leg: [16, 0, -3] });

const CLIPS = {
	alchemy_vial: { len: 1, keys: [[0, P({})],
		[0.25, P({ body: [8, 26, 0], head: [-6, -20, 0], right_arm: [40, 0, 20], right_forearm: [-110, 0, 0], left_arm: [-50, 0, -10], left_forearm: [-20, 0, 0], left_leg: [-10, 0, -3], right_leg: [8, 0, 3] })],
		[0.45, W(THROWN, { right_arm: [-140, 10, 0] })], [0.6, THROWN], [1, W(THROWN, { body: [-8, -14, 0], right_arm: [-100, 10, 0], right_forearm: [-20, 0, 0] })]] },
	// Transmutation: the left hand open toward the foe, the right tracing a circle in the air beside it
	alchemy_transmute: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [2, -10, 0], head: [0, 8, 0], left_arm: [-90, 0, 10], left_forearm: [-10, 0, 0], right_arm: [-120, 0, 30], right_forearm: [-60, 0, 0] })],
		[0.5, P({ body: [-6, -14, 0], lift: -0.6, head: [-2, 12, 0], left_arm: [-92, 0, 6], left_forearm: [-4, 0, 0], right_arm: [-70, 0, 50], right_forearm: [-70, 0, 0], right_leg: [-10, 0, 3], left_leg: [10, 0, -3] })],
		[1, P({ body: [-4, -12, 0], lift: -0.5, head: [-2, 10, 0], left_arm: [-90, 0, 6], left_forearm: [-6, 0, 0], right_arm: [-76, 0, 46], right_forearm: [-66, 0, 0], right_leg: [-8, 0, 3], left_leg: [8, 0, -3] })]] },
	// the Cauldron: both hands lifted and brought down, palms toward the ground, as if setting the pot down
	alchemy_cauldron: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [10, 0, 0], lift: 0.4, head: [12, 0, 0], right_arm: [-140, 0, 20], right_forearm: [-30, 0, 0], left_arm: [-140, 0, -20], left_forearm: [-30, 0, 0] })],
		[0.55, P({ body: [-24, 0, 0], lift: -2.4, head: [12, 0, 0], right_arm: [-60, 0, 22], right_forearm: [-20, 0, 0], left_arm: [-60, 0, -22], left_forearm: [-20, 0, 0], right_leg: [-18, 0, 5], right_shin: [34, 0, 0], left_leg: [-18, 0, -5], left_shin: [34, 0, 0] })],
		[1, P({ body: [-20, 0, 0], lift: -2, head: [10, 0, 0], right_arm: [-58, 0, 24], right_forearm: [-24, 0, 0], left_arm: [-58, 0, -24], left_forearm: [-24, 0, 0], right_leg: [-16, 0, 5], right_shin: [30, 0, 0], left_leg: [-16, 0, -5], left_shin: [30, 0, 0] })]] },
	// the Elixir: the right hand brings the flask to the mouth, head tipped back, the left hand on the hip
	alchemy_elixir: { len: 1, keys: [[0, P({})],
		[0.3, P({ head: [6, 0, 0], right_arm: [-100, 0, -20], right_forearm: [-100, 0, 0], left_arm: [10, 0, -30], left_forearm: [-70, 0, 0] })],
		[0.5, P({ body: [6, 0, 0], head: [34, 0, 0], right_arm: [-150, 0, -24], right_forearm: [-110, 0, 0], left_arm: [10, 0, -34], left_forearm: [-80, 0, 0] })],
		[1, P({ body: [5, 0, 0], head: [30, 0, 0], right_arm: [-146, 0, -24], right_forearm: [-108, 0, 0], left_arm: [10, 0, -34], left_forearm: [-80, 0, 0] })]] },
	// the Catalyst: a heavy two-handed lob from behind the head
	alchemy_catalyst: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [16, 0, 0], lift: 0.3, head: [18, 0, 0], right_arm: [-170, 0, 16], right_forearm: [-60, 0, 0], left_arm: [-170, 0, -16], left_forearm: [-60, 0, 0], right_leg: [6, 0, 3], left_leg: [-10, 0, -3] })],
		[0.5, P({ body: [-20, 0, 0], lift: -1.4, head: [4, 0, 0], right_arm: [-100, 0, 12], right_forearm: [-6, 0, 0], left_arm: [-100, 0, -12], left_forearm: [-6, 0, 0], right_leg: [-20, 0, 3], right_shin: [20, 0, 0], left_leg: [18, 0, -3] })],
		[1, P({ body: [-16, 0, 0], lift: -1.2, head: [4, 0, 0], right_arm: [-90, 0, 14], right_forearm: [-10, 0, 0], left_arm: [-90, 0, -14], left_forearm: [-10, 0, 0], right_leg: [-18, 0, 3], right_shin: [18, 0, 0], left_leg: [16, 0, -3] })]] },
	// the Philosopher's Stone: both hands cupped low, then raised high together as the stone rises over the head
	alchemy_stone: { len: 1, keys: [[0, P({})],
		[0.25, P({ body: [-12, 0, 0], lift: -1.2, head: [-14, 0, 0], right_arm: [-40, 0, -10], right_forearm: [-60, 0, 0], left_arm: [-40, 0, 10], left_forearm: [-60, 0, 0], right_leg: [-10, 0, 4], right_shin: [20, 0, 0], left_leg: [-10, 0, -4], left_shin: [20, 0, 0] })],
		[0.6, P({ body: [12, 0, 0], lift: 0.5, head: [30, 0, 0], right_arm: [-170, 0, 12], right_forearm: [-20, 0, 0], left_arm: [-170, 0, -12], left_forearm: [-20, 0, 0], right_leg: [-4, 0, 6], left_leg: [4, 0, -6] })],
		[1, P({ body: [9, 0, 0], lift: 0.3, head: [26, 0, 0], right_arm: [-160, 0, 16], right_forearm: [-26, 0, 0], left_arm: [-160, 0, -16], left_forearm: [-26, 0, 0], right_leg: [-4, 0, 6], left_leg: [4, 0, -6] })]] },
	// Homunculus: a flask held out and uncorked toward the ground
	alchemy_homunculus: { len: 1, keys: [[0, P({})],
		[0.35, P({ body: [-10, 0, 0], lift: -0.8, head: [10, 0, 0], right_arm: [-80, 0, 10], right_forearm: [-30, 0, 0], left_arm: [-70, 0, -10], left_forearm: [-60, 0, 0] })],
		[1, P({ body: [-14, 0, 0], lift: -1, head: [14, 0, 0], right_arm: [-60, 0, 14], right_forearm: [-10, 0, 0], left_arm: [-60, 0, -12], left_forearm: [-60, 0, 0] })]] },
	// Acid Rain: one arm flung up at the sky, the other spread
	alchemy_acidrain: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [-6, 0, 0], head: [-6, 0, 0], right_arm: [-30, 0, 10], right_forearm: [-90, 0, 0] })],
		[0.55, P({ body: [10, 0, 0], lift: 0.4, head: [30, 0, 0], right_arm: [-175, 0, 10], right_forearm: [-6, 0, 0], left_arm: [-30, 0, -50], left_forearm: [-10, 0, 0] })],
		[1, P({ body: [8, 0, 0], lift: 0.3, head: [26, 0, 0], right_arm: [-170, 0, 12], right_forearm: [-10, 0, 0], left_arm: [-30, 0, -48], left_forearm: [-14, 0, 0] })]] },
	// the gathering stance: stirring an unseen pot with the right hand, the left steadying it
	charge_alchemy: { len: 2, loop: true, keys: [
		[0, P({ body: [-10, 0, 0], lift: -0.6, head: [10, 0, 0], right_arm: [-50, 0, 10], right_forearm: [-40, 0, 0], left_arm: [-40, 0, -20], left_forearm: [-50, 0, 0], right_leg: [-6, 0, 5], left_leg: [-6, 0, -5] })],
		[0.5, P({ body: [-10, 8, 0], lift: -0.6, head: [10, -6, 0], right_arm: [-60, 0, 30], right_forearm: [-30, 0, 0], left_arm: [-40, 0, -20], left_forearm: [-50, 0, 0], right_leg: [-6, 0, 5], left_leg: [-6, 0, -5] })],
		[1, P({ body: [-10, 0, 0], lift: -0.6, head: [10, 0, 0], right_arm: [-50, 0, 40], right_forearm: [-50, 0, 0], left_arm: [-40, 0, -20], left_forearm: [-50, 0, 0], right_leg: [-6, 0, 5], left_leg: [-6, 0, -5] })],
		[1.5, P({ body: [-10, -8, 0], lift: -0.6, head: [10, 6, 0], right_arm: [-40, 0, 20], right_forearm: [-60, 0, 0], left_arm: [-40, 0, -20], left_forearm: [-50, 0, 0], right_leg: [-6, 0, 5], left_leg: [-6, 0, -5] })],
		[2, P({ body: [-10, 0, 0], lift: -0.6, head: [10, 0, 0], right_arm: [-50, 0, 10], right_forearm: [-40, 0, 0], left_arm: [-40, 0, -20], left_forearm: [-50, 0, 0], right_leg: [-6, 0, 5], left_leg: [-6, 0, -5] })]] },
};

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (AP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'alchemy_poses');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'alchemy_poses';
	Project.save_path = '';
	Animation.all.slice().forEach(a => a.remove(false));
	for (const g of Group.all.slice().filter(g => /^(v_|victim|skeleton)/.test(g.name) && g.parent === 'root')) g.remove(false);
	for (const t of Texture.all.slice().filter(t => t.name !== 'event_horizon_preview')) t.remove(false);
	const t2 = group('torso2'); if (t2) t2.name = 'torso';
	for (const [name, clip] of Object.entries(CLIPS)) {
		const anim = new Animation({ name, length: clip.len, loop: clip.loop ? 'loop' : 'hold', snapping: 100 }).add(false);
		clip.keys.forEach(([t, p], i) => {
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
if (AP_MODE === 'export') {
	ModelProject.all.find(p => p.name === 'alchemy_poses').select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\alchemy.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\alchemy_poses.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
