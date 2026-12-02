// The Illusion path's body clips for the player rig, keyed in Blockbench like tools/gen_decay_poses.js (same rig, same angle
// conventions): run through the Blockbench MCP eval_code (Blockbench.read this file) with IP_MODE: 'build' makes the tab
// "illusion_poses" (the rig's body from skeleton_rip.bbmodel) and keys the clips; 'export' writes animations/illusion.animation.json
// (PlayerRig: clips illusion_* and charge_illusion) and blockbench/illusion_poses.bbmodel. Cast clips are named after their skill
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

// Phantom Step: thrown forward low, arms swept back, the body already through
const STEP = P({ body: [-30, 0, 0], lift: -2.2, head: [22, 0, 0], right_arm: [50, 0, 20], right_forearm: [-20, 0, 0], left_arm: [50, 0, -20], left_forearm: [-20, 0, 0],
	right_leg: [-40, 0, 3], right_shin: [40, 0, 0], left_leg: [30, 0, -3], left_shin: [20, 0, 0] });

const CLIPS = {
	// Mirror Doubles: both hands drawn in front of the face, then parted outward like opening a mirror, palms out
	illusion_doubles: { len: 1, keys: [[0, P({})],
		[0.25, P({ body: [-4, 0, 0], head: [-6, 0, 0], right_arm: [-100, 0, -24], right_forearm: [-60, 0, 0], left_arm: [-100, 0, 24], left_forearm: [-60, 0, 0] })],
		[0.5, P({ body: [6, 0, 0], lift: 0.2, head: [8, 0, 0], right_arm: [-80, 0, 70], right_forearm: [-10, 0, 0], left_arm: [-80, 0, -70], left_forearm: [-10, 0, 0], right_leg: [-4, 0, 6], left_leg: [4, 0, -6] })],
		[1, P({ body: [4, 0, 0], head: [6, 0, 0], right_arm: [-70, 0, 66], right_forearm: [-14, 0, 0], left_arm: [-70, 0, -66], left_forearm: [-14, 0, 0], right_leg: [-4, 0, 6], left_leg: [4, 0, -6] })]] },
	illusion_step: { len: 1, keys: [[0, P({})], [0.18, W(STEP, { body: [-34, 0, 0], lift: -2.6 })], [0.5, STEP], [1, W(STEP, { body: [-22, 0, 0], lift: -1.4, right_leg: [-24, 0, 3], left_leg: [16, 0, -3] })]] },
	// False Assault: the right hand flung out at the foe, two fingers pointing, the left hand sweeping wide - a command to the doubles
	illusion_assault: { len: 1, keys: [[0, P({})],
		[0.25, P({ body: [6, 20, 0], head: [0, -14, 0], right_arm: [-40, 0, -30], right_forearm: [-90, 0, 0], left_arm: [-60, 0, -20], left_forearm: [-40, 0, 0] })],
		[0.45, P({ body: [-8, -16, 0], lift: -0.8, head: [-2, 14, 0], right_arm: [-94, 6, 0], right_forearm: [0, 0, 0], left_arm: [-30, 0, -80], left_forearm: [-10, 0, 0], right_leg: [-16, 0, 3], right_shin: [14, 0, 0], left_leg: [16, 0, -3] })],
		[1, P({ body: [-6, -14, 0], lift: -0.6, head: [-2, 12, 0], right_arm: [-90, 6, 0], right_forearm: [-4, 0, 0], left_arm: [-26, 0, -76], left_forearm: [-14, 0, 0], right_leg: [-14, 0, 3], right_shin: [12, 0, 0], left_leg: [14, 0, -3] })]] },
	// Mirror Prison: both hands raised to frame a pane in the air, then pushed apart and down as the mirrors rise
	illusion_prison: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [8, 0, 0], lift: 0.3, head: [12, 0, 0], right_arm: [-150, 0, 14], right_forearm: [-40, 0, 0], left_arm: [-150, 0, -14], left_forearm: [-40, 0, 0] })],
		[0.55, P({ body: [-10, 0, 0], lift: -1.2, head: [-4, 0, 0], right_arm: [-60, 0, 60], right_forearm: [-20, 0, 0], left_arm: [-60, 0, -60], left_forearm: [-20, 0, 0], right_leg: [-10, 0, 6], right_shin: [16, 0, 0], left_leg: [-10, 0, -6], left_shin: [16, 0, 0] })],
		[1, P({ body: [-8, 0, 0], lift: -1, head: [-2, 0, 0], right_arm: [-56, 0, 62], right_forearm: [-24, 0, 0], left_arm: [-56, 0, -62], left_forearm: [-24, 0, 0], right_leg: [-8, 0, 6], right_shin: [14, 0, 0], left_leg: [-8, 0, -6], left_shin: [14, 0, 0] })]] },
	// Reality Misdirection: the left hand held before the face like a mask, the right hand turned aside, offering the false self
	illusion_misdirect: { len: 1, keys: [[0, P({})],
		[0.3, P({ body: [2, -10, 0], head: [0, 10, 0], left_arm: [-120, 0, 20], left_forearm: [-100, 0, 0], right_arm: [-30, 0, 20], right_forearm: [-30, 0, 0] })],
		[0.55, P({ body: [4, 16, 0], head: [-2, -12, 0], left_arm: [-128, 0, 26], left_forearm: [-108, 0, 0], right_arm: [-50, 0, 80], right_forearm: [-6, 0, 0], right_leg: [4, 0, 6], left_leg: [-6, 0, -4] })],
		[1, P({ body: [3, 14, 0], head: [-2, -10, 0], left_arm: [-124, 0, 24], left_forearm: [-104, 0, 0], right_arm: [-46, 0, 78], right_forearm: [-10, 0, 0], right_leg: [4, 0, 6], left_leg: [-6, 0, -4] })]] },
	// Infinite Reflections: arms crossed before the face, the body splitting - then flung up and wide, chin raised under the crown
	illusion_infinite: { len: 1, keys: [[0, P({})],
		[0.25, P({ body: [-14, 0, 0], lift: -1.6, head: [-16, 0, 0], right_arm: [-110, 0, -40], right_forearm: [-90, 0, 0], left_arm: [-110, 0, 40], left_forearm: [-90, 0, 0], right_leg: [-12, 0, 4], right_shin: [24, 0, 0], left_leg: [-12, 0, -4], left_shin: [24, 0, 0] })],
		[0.35, P({ body: [-12, 6, 2], lift: -1.4, head: [-14, 6, 0], right_arm: [-112, 0, -36], right_forearm: [-86, 0, 0], left_arm: [-106, 0, 44], left_forearm: [-94, 0, 0], right_leg: [-12, 0, 4], right_shin: [24, 0, 0], left_leg: [-12, 0, -4], left_shin: [24, 0, 0] })],
		[0.6, P({ body: [14, 0, 0], lift: 0.5, head: [24, 0, 0], right_arm: [-150, 0, 50], right_forearm: [-10, 0, 0], left_arm: [-150, 0, -50], left_forearm: [-10, 0, 0], right_leg: [-6, 0, 7], left_leg: [6, 0, -7] })],
		[1, P({ body: [10, 0, 0], lift: 0.3, head: [18, 0, 0], right_arm: [-140, 0, 48], right_forearm: [-16, 0, 0], left_arm: [-140, 0, -48], left_forearm: [-16, 0, 0], right_leg: [-6, 0, 7], left_leg: [6, 0, -7] })]] },
	// the gathering stance: hands circling before the chest as if polishing an unseen mirror
	charge_illusion: { len: 2, loop: true, keys: [
		[0, P({ body: [-4, 0, 0], lift: -0.4, head: [-4, 0, 0], right_arm: [-70, 0, -10], right_forearm: [-50, 0, 0], left_arm: [-50, 0, 14], left_forearm: [-70, 0, 0], right_leg: [-4, 0, 5], left_leg: [-4, 0, -5] })],
		[0.5, P({ body: [-4, 6, 0], lift: -0.6, head: [-4, -4, 0], right_arm: [-80, 0, 6], right_forearm: [-40, 0, 0], left_arm: [-60, 0, -2], left_forearm: [-60, 0, 0], right_leg: [-4, 0, 5], left_leg: [-4, 0, -5] })],
		[1, P({ body: [-4, 0, 0], lift: -0.4, head: [-4, 0, 0], right_arm: [-50, 0, 14], right_forearm: [-70, 0, 0], left_arm: [-70, 0, -10], left_forearm: [-50, 0, 0], right_leg: [-4, 0, 5], left_leg: [-4, 0, -5] })],
		[1.5, P({ body: [-4, -6, 0], lift: -0.6, head: [-4, 4, 0], right_arm: [-60, 0, -2], right_forearm: [-60, 0, 0], left_arm: [-80, 0, 6], left_forearm: [-40, 0, 0], right_leg: [-4, 0, 5], left_leg: [-4, 0, -5] })],
		[2, P({ body: [-4, 0, 0], lift: -0.4, head: [-4, 0, 0], right_arm: [-70, 0, -10], right_forearm: [-50, 0, 0], left_arm: [-50, 0, 14], left_forearm: [-70, 0, 0], right_leg: [-4, 0, 5], left_leg: [-4, 0, -5] })]] },
};

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (IP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'illusion_poses');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'illusion_poses';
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
if (IP_MODE === 'export') {
	ModelProject.all.find(p => p.name === 'illusion_poses').select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\illusion.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\illusion_poses.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
