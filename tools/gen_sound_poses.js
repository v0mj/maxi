// The Sound path's body clips for the player rig, keyed in Blockbench like tools/gen_decay_poses.js (same rig, same angle
// conventions): run through the Blockbench MCP eval_code (Blockbench.read this file) with SP_MODE: 'build' makes the tab
// "sound_poses" (the rig's body from skeleton_rip.bbmodel) and keys the clips; 'export' writes animations/sound.animation.json
// (PlayerRig: clips sound_* and charge_sound) and blockbench/sound_poses.bbmodel. Cast clips are named after their skill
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

// Sonic Boom: the right hand cupped at the chest gathering the sound, then the palm driven out flat and the body set against the recoil
const BOOM = P({ body: [4, -14, 0], lift: -0.6, head: [0, 12, 0], right_arm: [-90, 8, 2], right_forearm: [-4, 0, 0], left_arm: [24, 0, -18], left_forearm: [-50, 0, 0],
	right_leg: [-12, 0, 3], right_shin: [10, 0, 0], left_leg: [16, 0, -3] });
// Vibration Fist: the fist straight out at the foe, shoulder behind it, the other arm pulled back hard
const PUNCH = P({ body: [-10, -24, 0], lift: -1.4, head: [-2, 22, 0], right_arm: [-88, 14, 0], right_forearm: [0, 0, 0], left_arm: [36, 0, -14], left_forearm: [-80, 0, 0],
	right_leg: [-26, 0, 3], right_shin: [24, 0, 0], left_leg: [22, 0, -3] });
// Worldquake: down on one knee, both palms pressed on the ground
const QUAKE = P({ body: [-34, 0, 0], lift: -6.5, head: [16, 0, 0], right_arm: [-52, 0, 10], right_forearm: [-14, 0, 0], left_arm: [-52, 0, -10], left_forearm: [-14, 0, 0],
	right_leg: [-60, 0, 4], right_shin: [100, 0, 0], left_leg: [30, 0, -4], left_shin: [70, 0, 0] });

const CLIPS = {
	sound_boom: { len: 1, keys: [[0, P({})],
		[0.25, P({ body: [6, 12, 0], head: [-4, -8, 0], right_arm: [-40, 0, -30], right_forearm: [-100, 0, 0], left_arm: [-30, 0, 20], left_forearm: [-95, 0, 0], right_leg: [4, 0, 2], left_leg: [-4, 0, -2] })],
		[0.42, W(BOOM, { body: [-6, -16, 0], right_arm: [-96, 8, 2] })],
		[0.6, BOOM], [1, W(BOOM, { body: [3, -13, 0], right_forearm: [-8, 0, 0] })]] },
	sound_fist: { len: 1, keys: [[0, P({})],
		// wind up: fist cocked back by the ear, the body coiled away
		[0.32, P({ body: [6, 34, 0], lift: -0.8, head: [-4, -28, 0], right_arm: [30, 0, 30], right_forearm: [-120, 0, 0], left_arm: [-60, 0, -10], left_forearm: [-30, 0, 0],
			right_leg: [10, 0, 4], left_leg: [-12, 0, -4], left_shin: [10, 0, 0] })],
		[0.36, P({ body: [6, 36, 2], lift: -0.9, head: [-4, -30, 0], right_arm: [32, 0, 32], right_forearm: [-124, 0, 0], left_arm: [-62, 0, -10], left_forearm: [-30, 0, 0],
			right_leg: [10, 0, 4], left_leg: [-12, 0, -4], left_shin: [10, 0, 0] })],
		[0.46, W(PUNCH, { right_arm: [-94, 14, 0] })], [0.6, PUNCH], [1, W(PUNCH, { body: [-8, -22, 0], lift: -1.2 })]] },
	sound_cage: { len: 1, keys: [[0, P({})],
		// both hands swept up and apart, then brought down as if closing the bars round the spot
		[0.3, P({ body: [10, 0, 0], lift: 0.4, head: [16, 0, 0], right_arm: [-160, 0, 40], right_forearm: [-20, 0, 0], left_arm: [-160, 0, -40], left_forearm: [-20, 0, 0] })],
		[0.55, P({ body: [-12, 0, 0], lift: -1.4, head: [-6, 0, 0], right_arm: [-80, 0, 32], right_forearm: [-40, 0, 0], left_arm: [-80, 0, -32], left_forearm: [-40, 0, 0],
			right_leg: [-12, 0, 5], right_shin: [20, 0, 0], left_leg: [-12, 0, -5], left_shin: [20, 0, 0] })],
		[0.65, P({ body: [-14, 0, 0], lift: -1.6, head: [-8, 0, 0], right_arm: [-76, 0, 22], right_forearm: [-50, 0, 0], left_arm: [-76, 0, -22], left_forearm: [-50, 0, 0],
			right_leg: [-12, 0, 5], right_shin: [22, 0, 0], left_leg: [-12, 0, -5], left_shin: [22, 0, 0] })],
		[1, P({ body: [-12, 0, 0], lift: -1.4, head: [-6, 0, 0], right_arm: [-74, 0, 22], right_forearm: [-52, 0, 0], left_arm: [-74, 0, -22], left_forearm: [-52, 0, 0],
			right_leg: [-10, 0, 5], right_shin: [20, 0, 0], left_leg: [-10, 0, -5], left_shin: [20, 0, 0] })]] },
	sound_break: { len: 1, keys: [[0, P({})],
		// arms crossed tight over the chest, hunched: the compression
		[0.25, P({ body: [-16, 0, 0], lift: -1.6, head: [-14, 0, 0], right_arm: [-60, 0, -40], right_forearm: [-110, 0, 0], left_arm: [-60, 0, 40], left_forearm: [-110, 0, 0],
			right_leg: [-14, 0, 4], right_shin: [26, 0, 0], left_leg: [-14, 0, -4], left_shin: [26, 0, 0] })],
		// thrown wide open: the pulse breaks out
		[0.4, P({ body: [12, 0, 0], lift: 0.3, head: [14, 0, 0], right_arm: [-20, 0, 95], right_forearm: [-6, 0, 0], left_arm: [-20, 0, -95], left_forearm: [-6, 0, 0],
			right_leg: [-4, 0, 9], left_leg: [4, 0, -9] })],
		[1, P({ body: [9, 0, 0], lift: 0.2, head: [10, 0, 0], right_arm: [-16, 0, 88], right_forearm: [-10, 0, 0], left_arm: [-16, 0, -88], left_forearm: [-10, 0, 0],
			right_leg: [-4, 0, 8], left_leg: [4, 0, -8] })]] },
	sound_quake: { len: 1, keys: [[0, P({})],
		// both fists raised high, up on the toes
		[0.22, P({ body: [12, 0, 0], lift: 0.8, head: [20, 0, 0], right_arm: [-170, 0, 16], right_forearm: [-30, 0, 0], left_arm: [-170, 0, -16], left_forearm: [-30, 0, 0] })],
		// down onto one knee, palms on the ground, and held there while the circle builds and the waves roll out
		[0.36, W(QUAKE, { lift: -7, body: [-38, 0, 0] })], [0.5, QUAKE],
		[0.7, W(QUAKE, { body: [-33, 0, 2], head: [14, 4, 0] })], [1, W(QUAKE, { body: [-35, 0, -2], head: [17, -4, 0] })]] },
	sound_overlord: { len: 1, keys: [[0, P({})],
		// gathered in: crouched, arms crossed, head bowed while the sound draws in
		[0.25, P({ body: [-24, 0, 0], lift: -3, head: [-24, 0, 0], right_arm: [-50, 0, -36], right_forearm: [-116, 0, 0], left_arm: [-50, 0, 36], left_forearm: [-116, 0, 0],
			right_leg: [-22, 0, 4], right_shin: [44, 0, 0], left_leg: [-22, 0, -4], left_shin: [44, 0, 0] })],
		[0.35, P({ body: [-22, 4, 2], lift: -2.8, head: [-22, 6, 0], right_arm: [-52, 0, -32], right_forearm: [-112, 0, 0], left_arm: [-48, 0, 40], left_forearm: [-118, 0, 0],
			right_leg: [-22, 0, 4], right_shin: [44, 0, 0], left_leg: [-22, 0, -4], left_shin: [44, 0, 0] })],
		// risen: arms flung up and out, chin raised, the crown forming
		[0.6, P({ body: [16, 0, 0], lift: 0.6, head: [26, 0, 0], right_arm: [-140, 0, 60], right_forearm: [-14, 0, 0], left_arm: [-140, 0, -60], left_forearm: [-14, 0, 0],
			right_leg: [-6, 0, 8], left_leg: [6, 0, -8] })],
		[1, P({ body: [12, 0, 0], lift: 0.4, head: [20, 0, 0], right_arm: [-130, 0, 58], right_forearm: [-20, 0, 0], left_arm: [-130, 0, -58], left_forearm: [-20, 0, 0],
			right_leg: [-6, 0, 8], left_leg: [6, 0, -8] })]] },
	// the gathering stance: palms turned out at the hips, a slow sway as the sound tightens round you
	charge_sound: { len: 2, loop: true, keys: [
		[0, P({ body: [-4, 0, 0], lift: -0.6, head: [-6, 0, 0], right_arm: [-20, 0, 34], right_forearm: [-40, 0, 0], left_arm: [-20, 0, -34], left_forearm: [-40, 0, 0], right_leg: [-6, 0, 6], right_shin: [12, 0, 0], left_leg: [-6, 0, -6], left_shin: [12, 0, 0] })],
		[1, P({ body: [-6, 0, 0], lift: -1, head: [-8, 0, 0], right_arm: [-26, 0, 40], right_forearm: [-48, 0, 0], left_arm: [-26, 0, -40], left_forearm: [-48, 0, 0], right_leg: [-8, 0, 6], right_shin: [16, 0, 0], left_leg: [-8, 0, -6], left_shin: [16, 0, 0] })],
		[2, P({ body: [-4, 0, 0], lift: -0.6, head: [-6, 0, 0], right_arm: [-20, 0, 34], right_forearm: [-40, 0, 0], left_arm: [-20, 0, -34], left_forearm: [-40, 0, 0], right_leg: [-6, 0, 6], right_shin: [12, 0, 0], left_leg: [-6, 0, -6], left_shin: [12, 0, 0] })]] },
};

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (SP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'sound_poses');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'sound_poses';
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
if (SP_MODE === 'export') {
	ModelProject.all.find(p => p.name === 'sound_poses').select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\sound.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\sound_poses.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
