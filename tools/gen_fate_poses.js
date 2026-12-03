// Fate's body clips for the player rig: every cast is a calm pointing gesture, the right arm straight out at the foe
// (the rig has no fingers, so the straight arm and still hand read as the point). Keyed in Blockbench like tools/gen_alchemy_poses.js (same rig, same angle
// conventions): run through the Blockbench MCP eval_code (Blockbench.read this file) with AP_MODE: 'build' makes the tab
// "fate_poses" (the rig's body from skeleton_rip.bbmodel) and keys the clips; 'export' writes animations/fate.animation.json
// (PlayerRig: clips fate_* and charge_fate) and blockbench/fate_poses.bbmodel. Cast clips are named after their skill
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

// the point: right arm level and straight at the foe, left arm loose, head tipped a little, as if asking politely
const PT = P({ head: [-2, 0, 6], right_arm: [-90, 0, 2], right_forearm: [0, 0, 0], left_arm: [6, 0, -6], left_forearm: [-12, 0, 0] });
const RAISE = P({ head: [0, 0, 3], right_arm: [-40, 0, 6], right_forearm: [-30, 0, 0], left_arm: [6, 0, -6], left_forearm: [-12, 0, 0] });

const CLIPS = {
	// Hinsehen: the arm comes up unhurried and stops dead on the target
	fate_send: { len: 1, keys: [[0, P({})], [0.25, RAISE], [0.45, W(PT, { right_arm: [-93, 0, 2] })], [0.6, PT], [1, PT]] },
	// Platztausch: point, then a small flick of the hand, the places are already traded
	fate_swap: { len: 1, keys: [[0, P({})], [0.3, PT], [0.5, W(PT, { right_arm: [-98, 0, 2], right_forearm: [-14, 0, 0] })], [0.62, PT], [1, PT]] },
	// Geist-Modus: point, then the head bows as the eyes leave the body
	fate_possess: { len: 1, keys: [[0, P({})], [0.3, PT], [0.7, W(PT, { head: [-22, 0, 8], body: [-4, 0, 0] })], [1, W(PT, { head: [-24, 0, 8], body: [-4, 0, 0] })]] },
	// Stolperstein: the finger drops to the foe's feet
	fate_trip: { len: 1, keys: [[0, P({})], [0.3, PT], [0.5, W(PT, { head: [-12, 0, 6], right_arm: [-55, 0, 2] })], [1, W(PT, { head: [-12, 0, 6], right_arm: [-52, 0, 2] })]] },
	// Fallende Last: point above the foe, then bring it down as the load falls
	fate_burden: { len: 1, keys: [[0, P({})], [0.3, W(PT, { head: [14, 0, 6], right_arm: [-135, 0, 2] })], [0.5, W(PT, { head: [10, 0, 6], right_arm: [-140, 0, 2] })], [0.62, W(PT, { right_arm: [-82, 0, 2] })], [1, PT]] },
	// Verirrter Pfeil: point, and the hand ticks once for every arrow that will come
	fate_stray: { len: 1, keys: [[0, P({})], [0.25, PT], [0.38, W(PT, { right_arm: [-94, 0, 6] })], [0.5, W(PT, { right_arm: [-88, 0, -2] })], [0.62, W(PT, { right_arm: [-94, 0, 6] })], [0.75, PT], [1, PT]] },
	// Lähmende Stille: point very slowly, leaning back a touch, the world holds still
	fate_dread: { len: 1, keys: [[0, P({})], [0.5, W(PT, { body: [4, 0, 0], head: [2, 0, 10] })], [1, W(PT, { body: [4, 0, 0], head: [2, 0, 10] })]] },
	// Abrechnung (channel): the point held, the arm barely trembling
	fate_reckoning: { len: 1, keys: [[0, P({})], [0.2, PT], [0.45, W(PT, { right_arm: [-91, 0, 3] })], [0.7, W(PT, { right_arm: [-89, 0, 1] })], [1, PT]] },
	// Das Unausweichliche: one long, slow point, the head tilting further, the left arm spreading a little
	fate_inevitable: { len: 1, keys: [[0, P({})], [0.35, RAISE], [0.7, W(PT, { head: [0, 0, 14], left_arm: [6, 0, -18] })], [1, W(PT, { head: [0, 0, 16], left_arm: [6, 0, -20] })]] },
	// the gathering stance: the right hand half raised, finger ready, a slow sway
	charge_fate: { len: 2, loop: true, keys: [
		[0, W(RAISE, { right_arm: [-60, 0, 6] })], [1, W(RAISE, { right_arm: [-64, 0, 4], head: [0, 0, 7] })], [2, W(RAISE, { right_arm: [-60, 0, 6] })]] },
};

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (AP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'fate_poses');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'fate_poses';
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
	ModelProject.all.find(p => p.name === 'fate_poses').select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\fate.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\fate_poses.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
