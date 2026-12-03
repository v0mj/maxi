// The Mirror path's body clips for the player rig (plan 2026-12-03-mirror-bloom): mirror_bloom, the Quecksilberblüte slam.
// Keyed in Blockbench like tools/gen_fate_poses.js (same rig, same angle conventions): run through the Blockbench MCP eval_code
// (Blockbench.read this file) with AP_MODE: 'build' makes the tab "mirror_poses" and keys the clips; 'export' writes
// animations/mirror.animation.json (PlayerRig: clips mirror_*) and blockbench/mirror_poses.bbmodel.
// Angles: body x = lean back+, y = turn left+; head x = look up+; arms/legs x = swing back+ (forward is minus), z = out;
// forearms x = elbow bend-; shins x = knee bend+; legs as seen in the world (the body's lean is taken off on keying). lift in px.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const read = p => { let s; Blockbench.read([p], { readtype: 'text' }, f => { s = f[0].content; }); return s; };
const C = 'catmullrom', L = 'linear';
const BONES = ['body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const LIMB = ['right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const N = { body: [0, 0, 0], lift: 0, head: [0, 0, 0], right_arm: [0, 0, 5], right_forearm: [0, 0, 0], left_arm: [0, 0, -5], left_forearm: [0, 0, 0],
	right_leg: [0, 0, 0], right_shin: [0, 0, 0], left_leg: [0, 0, 0], left_shin: [0, 0, 0] };
const P = o => Object.assign({}, N, o);
const W = (b, o) => Object.assign({}, b, o);

// arms overhead, spread wide, the chest open, up on the toes: the metal climbs the arms
const UP = P({ body: [8, 0, 0], lift: 1, head: [18, 0, 0], right_arm: [-158, 0, -34], right_forearm: [-10, 0, 0], left_arm: [-158, 0, 34], left_forearm: [-10, 0, 0] });
// down on the right knee, the left foot planted ahead, leaning far in, both fists driven into the ground before the knees
const KNEEL = P({ body: [-58, 0, 0], lift: -6.5, head: [48, 0, 0],
	right_arm: [-74, 0, 10], right_forearm: [0, 0, 0], left_arm: [-74, 0, -10], left_forearm: [0, 0, 0],
	right_leg: [8, 0, 4], right_shin: [92, 0, 0], left_leg: [-78, 0, -6], left_shin: [82, 0, 0] });

const CLIPS = {
	// Quecksilberblüte (30 pose ticks, PlayerCasting shows 0..78 %): gather (arms rise), the slam at ~0.46 (tick 14), kneel and look out over the bloom
	mirror_bloom: { len: 1.5, keys: [
		[0, P({})],
		[0.16, P({ head: [6, 0, 0], right_arm: [-95, 0, 8], right_forearm: [-30, 0, 0], left_arm: [-95, 0, -8], left_forearm: [-30, 0, 0] })],
		[0.38, UP],
		[0.56, W(UP, { body: [12, 0, 0], lift: 1.5, right_arm: [-166, 0, -26], left_arm: [-166, 0, 26] })],
		[0.66, KNEEL],
		[0.72, W(KNEEL, { body: [-62, 0, 0], lift: -7.2 })],
		[0.84, W(KNEEL, { head: [54, 0, 0] })],
		[1.2, W(KNEEL, { body: [-54, 0, 0], head: [56, 0, 4] })],
		[1.5, W(KNEEL, { body: [-52, 0, 0], head: [56, 0, 4] })]] },
};

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (AP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'mirror_poses');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'mirror_poses';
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
	ModelProject.all.find(p => p.name === 'mirror_poses').select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\mirror.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\mirror_poses.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
