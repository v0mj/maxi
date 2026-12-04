// The Wind path's body clips for the player rig (plan docs/superpowers/plans/2026-12-03-wind-path.md): the bending gestures.
// Keyed in Blockbench like tools/gen_mirror_poses.js (same rig, same angle conventions): run through the Blockbench MCP eval_code
// (Blockbench.read this file) with AP_MODE: 'build' makes the tab "wind_poses" and keys the clips; 'export' writes
// animations/wind.animation.json (PlayerRig: clips wind_*) and blockbench/wind_poses.bbmodel.
// Every clip is 1 s long: PlayerCasting stretches it over the pose ticks the server sends and shows 0..78 %, so the strike sits
// at about 0.4 and the rest is held. Every gesture is circular (draw a circle, then push), the stance low and wide.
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

const STANCE = P({ lift: -1, right_leg: [16, 0, 4], right_shin: [18, 0, 0], left_leg: [-24, 0, -4], left_shin: [22, 0, 0] });

const CLIPS = {
	// Luftstoß 1: the right palm draws back past the hip, then drives straight out, the body turning into it
	wind_palm_1: { len: 1, keys: [
		[0, P({})],
		[0.2, W(STANCE, { body: [0, 25, 0], right_arm: [-30, 0, 14], right_forearm: [-80, 0, 0], left_arm: [-70, 0, -12], left_forearm: [-40, 0, 0] })],
		[0.42, W(STANCE, { body: [-6, -22, 0], right_arm: [-92, 0, 0], right_forearm: [0, 0, 0], left_arm: [-24, 0, -22], left_forearm: [-70, 0, 0] })],
		[1, W(STANCE, { body: [-4, -18, 0], right_arm: [-84, 0, 4], right_forearm: [-6, 0, 0], left_arm: [-24, 0, -22], left_forearm: [-66, 0, 0] })]] },
	// Luftstoß 2: a sweeping round kick with the right leg, the arms thrown out for balance
	wind_palm_2: { len: 1, keys: [
		[0, P({})],
		[0.18, P({ body: [0, -20, 0], lift: 1, right_arm: [-30, 0, 40], left_arm: [-60, 0, -30], right_leg: [-60, 0, 14], right_shin: [80, 0, 0], left_shin: [10, 0, 0] })],
		[0.42, P({ body: [6, 32, -10], lift: 1, right_arm: [-20, 0, 52], left_arm: [-82, 0, -20], left_forearm: [-30, 0, 0], right_leg: [-86, 0, 40], right_shin: [6, 0, 0], left_shin: [12, 0, 0] })],
		[1, W(STANCE, { body: [0, 20, 0], right_arm: [-30, 0, 40], left_arm: [-60, 0, -24], left_forearm: [-30, 0, 0] })]] },
	// Luftstoß 3: both hands gather at the chest in a low stance, then push out together, the whole body behind them
	wind_palm_3: { len: 1, keys: [
		[0, P({})],
		[0.24, P({ body: [8, 0, 0], lift: -1.5, right_arm: [-34, 0, 12], right_forearm: [-104, 0, 0], left_arm: [-34, 0, -12], left_forearm: [-104, 0, 0],
			right_leg: [-16, 0, 6], right_shin: [32, 0, 0], left_leg: [-16, 0, -6], left_shin: [32, 0, 0] })],
		[0.44, P({ body: [-14, 0, 0], lift: -1.5, head: [-6, 0, 0], right_arm: [-92, 0, -8], right_forearm: [0, 0, 0], left_arm: [-92, 0, 8], left_forearm: [0, 0, 0],
			right_leg: [26, 0, 4], right_shin: [10, 0, 0], left_leg: [-36, 0, -4], left_shin: [16, 0, 0] })],
		[1, P({ body: [-10, 0, 0], lift: -1.2, right_arm: [-86, 0, -4], right_forearm: [-8, 0, 0], left_arm: [-86, 0, 4], left_forearm: [-8, 0, 0],
			right_leg: [22, 0, 4], right_shin: [10, 0, 0], left_leg: [-30, 0, -4], left_shin: [16, 0, 0] })]] },
	// Windsprung: a crouch, then streamlined and leaning far into the rush, the arms swept back
	wind_dash: { len: 1, keys: [
		[0, P({})],
		[0.14, P({ body: [-28, 0, 0], lift: -2, right_arm: [30, 0, 14], left_arm: [30, 0, -14], right_leg: [20, 0, 0], right_shin: [40, 0, 0], left_leg: [-40, 0, 0], left_shin: [60, 0, 0] })],
		[0.4, P({ body: [-30, 0, 0], head: [16, 0, 0], right_arm: [58, 0, 20], left_arm: [58, 0, -20], right_leg: [18, 0, 0], right_shin: [56, 0, 0], left_leg: [-12, 0, 0], left_shin: [64, 0, 0] })],
		[1, P({ body: [-20, 0, 0], head: [10, 0, 0], right_arm: [44, 0, 20], left_arm: [44, 0, -20], right_leg: [10, 0, 0], right_shin: [30, 0, 0], left_leg: [-10, 0, 0], left_shin: [36, 0, 0] })]] },
	// Luftsprung: one ninja leap off thin air, tree to tree (no running legs, the legs never cross):
	// coil (knees snap up, body curls, arms forward and bent) -> push (both legs drive down and back, the body pitches far forward,
	// the arms whip straight back, elbows still lagging) -> stretch (one long line from heel to head, arms fully straight back,
	// the head comes up last) -> flight (the knees gather under the body, the right one leading, the arms still trailing)
	// -> landing-ready (the body rises, the arms swing forward and out for balance, the feet reach ahead, eased into the hold)
	wind_air_jump: { len: 1, keys: [
		[0, P({})],
		[0.06, P({ body: [-22, 0, 0], lift: 1, head: [-8, 0, 0], right_arm: [-50, 0, 10], right_forearm: [-56, 0, 0], left_arm: [-50, 0, -10], left_forearm: [-56, 0, 0],
			right_leg: [-62, 0, 3], right_shin: [104, 0, 0], left_leg: [-56, 0, -3], left_shin: [108, 0, 0] })],
		[0.14, P({ body: [-46, 0, 0], lift: -0.5, head: [10, 0, 0], right_arm: [16, 0, 14], right_forearm: [-44, 0, 0], left_arm: [16, 0, -14], left_forearm: [-44, 0, 0],
			right_leg: [28, 0, 3], right_shin: [6, 0, 0], left_leg: [34, 0, -3], left_shin: [4, 0, 0] })],
		[0.26, P({ body: [-54, 0, 0], head: [34, 0, 0], right_arm: [52, 0, 14], right_forearm: [0, 0, 0], left_arm: [52, 0, -14], left_forearm: [0, 0, 0],
			right_leg: [40, 0, 3], right_shin: [16, 0, 0], left_leg: [46, 0, -3], left_shin: [10, 0, 0] })],
		[0.42, P({ body: [-44, 0, 0], head: [32, 0, 0], right_arm: [58, 0, 16], right_forearm: [-4, 0, 0], left_arm: [58, 0, -16], left_forearm: [-4, 0, 0],
			right_leg: [-36, 0, 4], right_shin: [92, 0, 0], left_leg: [-18, 0, -4], left_shin: [84, 0, 0] })],
		[0.56, P({ body: [-30, 0, 0], head: [22, 0, 0], right_arm: [46, 0, 22], right_forearm: [-12, 0, 0], left_arm: [46, 0, -22], left_forearm: [-12, 0, 0],
			right_leg: [-50, 0, 4], right_shin: [84, 0, 0], left_leg: [-36, 0, -4], left_shin: [90, 0, 0] })],
		[0.68, P({ body: [-16, 0, 0], head: [10, 0, 0], right_arm: [-34, 0, 30], right_forearm: [-20, 0, 0], left_arm: [-34, 0, -30], left_forearm: [-20, 0, 0],
			right_leg: [-38, 0, 4], right_shin: [54, 0, 0], left_leg: [-22, 0, -4], left_shin: [48, 0, 0] })],
		[0.78, P({ body: [-12, 0, 0], head: [6, 0, 0], right_arm: [-26, 0, 26], right_forearm: [-24, 0, 0], left_arm: [-26, 0, -26], left_forearm: [-24, 0, 0],
			right_leg: [-32, 0, 4], right_shin: [46, 0, 0], left_leg: [-18, 0, -4], left_shin: [40, 0, 0] })],
		[1, P({ body: [-11, 0, 0], head: [6, 0, 0], right_arm: [-24, 0, 26], right_forearm: [-24, 0, 0], left_arm: [-24, 0, -26], left_forearm: [-24, 0, 0],
			right_leg: [-30, 0, 4], right_shin: [44, 0, 0], left_leg: [-17, 0, -4], left_shin: [38, 0, 0] })]] },
	// Wirbelwand: the arms cross before the chest, then sweep out wide in a circle that becomes the vortex
	wind_ward: { len: 1, keys: [
		[0, P({})],
		[0.16, W(STANCE, { right_arm: [-82, 0, -38], right_forearm: [-20, 0, 0], left_arm: [-82, 0, 38], left_forearm: [-20, 0, 0] })],
		[0.44, W(STANCE, { body: [6, 0, 0], head: [6, 0, 0], right_arm: [-104, 0, 72], right_forearm: [-16, 0, 0], left_arm: [-104, 0, -72], left_forearm: [-16, 0, 0] })],
		[1, W(STANCE, { right_arm: [-44, 0, 60], right_forearm: [-24, 0, 0], left_arm: [-44, 0, -60], left_forearm: [-24, 0, 0] })]] },
	// Atemraub: the right hand reaches out like a claw, then pulls back to the chest, drawing the breath out of the foe
	wind_breath: { len: 1, keys: [
		[0, P({})],
		[0.2, W(STANCE, { body: [-8, -10, 0], right_arm: [-96, 0, -4], right_forearm: [-12, 0, 0], left_arm: [-30, 0, -20], left_forearm: [-30, 0, 0] })],
		[0.6, W(STANCE, { body: [6, 12, 0], head: [-4, 0, 0], right_arm: [-78, 0, 12], right_forearm: [-74, 0, 0], left_arm: [-20, 0, -24], left_forearm: [-44, 0, 0] })],
		[1, W(STANCE, { body: [8, 14, 0], head: [-4, 0, 0], right_arm: [-74, 0, 14], right_forearm: [-82, 0, 0], left_arm: [-20, 0, -24], left_forearm: [-44, 0, 0] })]] },
	// the one whose breath is taken: lifted, hands at the throat, back arched, legs kicking
	// a loop (WindVictimClient plays it while the breath is taken): the first and the last key are the same pose
	wind_breath_victim: { len: 1, loop: true, keys: [
		[0, P({ body: [16, 0, 4], head: [30, 0, -4], right_arm: [-122, 0, -28], right_forearm: [-112, 0, 0], left_arm: [-130, 0, 24], left_forearm: [-104, 0, 0],
			right_leg: [10, 0, 0], right_shin: [20, 0, 0], left_leg: [-12, 0, 0], left_shin: [38, 0, 0] })],
		[0.15, P({ body: [10, 0, 0], head: [24, 0, 0], right_arm: [-128, 0, -26], right_forearm: [-108, 0, 0], left_arm: [-128, 0, 26], left_forearm: [-108, 0, 0],
			right_leg: [-12, 0, 0], right_shin: [34, 0, 0], left_leg: [10, 0, 0], left_shin: [18, 0, 0] })],
		[0.4, P({ body: [16, 0, 6], head: [32, 0, -8], right_arm: [-120, 0, -30], right_forearm: [-116, 0, 0], left_arm: [-134, 0, 22], left_forearm: [-100, 0, 0],
			right_leg: [12, 0, 0], right_shin: [18, 0, 0], left_leg: [-14, 0, 0], left_shin: [40, 0, 0] })],
		[0.65, P({ body: [12, 0, -6], head: [26, 0, 8], right_arm: [-130, 0, -22], right_forearm: [-104, 0, 0], left_arm: [-124, 0, 30], left_forearm: [-112, 0, 0],
			right_leg: [-14, 0, 0], right_shin: [36, 0, 0], left_leg: [12, 0, 0], left_shin: [16, 0, 0] })],
		[1, P({ body: [16, 0, 4], head: [30, 0, -4], right_arm: [-122, 0, -28], right_forearm: [-112, 0, 0], left_arm: [-130, 0, 24], left_forearm: [-104, 0, 0],
			right_leg: [10, 0, 0], right_shin: [20, 0, 0], left_leg: [-12, 0, 0], left_shin: [38, 0, 0] })]] },
	// Windsichel: the right arm winds out to the side, then slashes across the body in a flat arc
	wind_sickle: { len: 1, keys: [
		[0, P({})],
		[0.2, W(STANCE, { body: [0, -36, 0], right_arm: [-82, 0, 62], right_forearm: [-20, 0, 0], left_arm: [-50, 0, -16], left_forearm: [-50, 0, 0] })],
		[0.42, W(STANCE, { body: [-4, 40, 0], right_arm: [-86, 0, -42], right_forearm: [0, 0, 0], left_arm: [-24, 0, -34], left_forearm: [-30, 0, 0] })],
		[1, W(STANCE, { body: [-2, 34, 0], right_arm: [-78, 0, -36], right_forearm: [-6, 0, 0], left_arm: [-24, 0, -34], left_forearm: [-30, 0, 0] })]] },
	// Wirbelsturm: low with the arms circling down, then rising as both arms wind up overhead
	wind_tornado: { len: 1, keys: [
		[0, P({})],
		[0.2, P({ body: [-10, 0, 0], lift: -2, right_arm: [-30, 0, 36], left_arm: [-30, 0, -36], right_leg: [-18, 0, 8], right_shin: [36, 0, 0], left_leg: [-18, 0, -8], left_shin: [36, 0, 0] })],
		[0.5, P({ body: [4, 0, 0], lift: 0.5, head: [14, 0, 0], right_arm: [-168, 0, 20], right_forearm: [-16, 0, 0], left_arm: [-168, 0, -20], left_forearm: [-16, 0, 0] })],
		[1, P({ body: [2, 0, 0], head: [8, 0, 0], right_arm: [-130, 0, 24], right_forearm: [-14, 0, 0], left_arm: [-112, 0, -26], left_forearm: [-22, 0, 0] })]] },
	// Druckwelle: the right knee rises high with the arms up, then the foot stamps down and the arms throw out low and wide
	wind_burst: { len: 1, keys: [
		[0, P({})],
		[0.2, P({ lift: 1, right_arm: [-150, 0, 30], left_arm: [-150, 0, -30], right_leg: [-82, 0, 0], right_shin: [92, 0, 0] })],
		[0.4, P({ body: [-16, 0, 0], lift: -3, right_arm: [-22, 0, 70], left_arm: [-22, 0, -70], right_leg: [-14, 0, 6], right_shin: [12, 0, 0], left_leg: [-30, 0, -6], left_shin: [60, 0, 0] })],
		[1, P({ body: [-12, 0, 0], lift: -2.6, right_arm: [-18, 0, 64], left_arm: [-18, 0, -64], right_leg: [-12, 0, 6], right_shin: [12, 0, 0], left_leg: [-26, 0, -6], left_shin: [52, 0, 0] })]] },
	// Sturmgestalt: the arms spread, the head lifts, the body rises off the ground as it turns to wind
	wind_form: { len: 1, keys: [
		[0, P({})],
		[0.3, P({ head: [20, 0, 0], lift: 1, right_arm: [-88, 0, 80], left_arm: [-88, 0, -80] })],
		[0.7, P({ body: [6, 0, 0], head: [26, 0, 0], lift: 3, right_arm: [-130, 0, 60], left_arm: [-130, 0, -60], right_shin: [24, 0, 0], left_shin: [12, 0, 0] })],
		[1, P({ body: [6, 0, 0], head: [24, 0, 0], lift: 3, right_arm: [-124, 0, 58], left_arm: [-124, 0, -58], right_shin: [24, 0, 0], left_shin: [12, 0, 0] })]] },
	// Windgeist: the hands cup together before the chest, then the right one lifts and opens to let the spirit go
	wind_spirit: { len: 1, keys: [
		[0, P({})],
		[0.25, P({ right_arm: [-70, 0, -16], right_forearm: [-60, 0, 0], left_arm: [-70, 0, 16], left_forearm: [-60, 0, 0] })],
		[0.55, P({ head: [16, 0, 0], right_arm: [-160, 0, 12], right_forearm: [-8, 0, 0], left_arm: [-60, 0, -40], left_forearm: [-24, 0, 0] })],
		[1, P({ head: [12, 0, 0], right_arm: [-150, 0, 14], right_forearm: [-10, 0, 0], left_arm: [-54, 0, -38], left_forearm: [-24, 0, 0] })]] },
	// Vakuum: both hands hold an unseen ball out front, then squeeze it, leaning in
	wind_vacuum: { len: 1, keys: [
		[0, P({})],
		[0.25, W(STANCE, { right_arm: [-88, 0, 22], right_forearm: [-12, 0, 0], left_arm: [-88, 0, -22], left_forearm: [-12, 0, 0] })],
		[0.55, W(STANCE, { body: [-8, 0, 0], head: [-6, 0, 0], right_arm: [-84, 0, -6], right_forearm: [-42, 0, 0], left_arm: [-84, 0, 6], left_forearm: [-42, 0, 0] })],
		[1, W(STANCE, { body: [-6, 0, 0], head: [-6, 0, 0], right_arm: [-82, 0, -8], right_forearm: [-48, 0, 0], left_arm: [-82, 0, 8], left_forearm: [-48, 0, 0] })]] },
	// Schallbruch: the arms fly wide, then clap together straight out front, the body jolted back by the boom
	wind_sonic: { len: 1, keys: [
		[0, P({})],
		[0.2, W(STANCE, { body: [6, 0, 0], right_arm: [-90, 0, 76], left_arm: [-90, 0, -76] })],
		[0.34, W(STANCE, { body: [-10, 0, 0], right_arm: [-92, 0, -12], right_forearm: [0, 0, 0], left_arm: [-92, 0, 12], left_forearm: [0, 0, 0] })],
		[0.46, W(STANCE, { body: [6, 0, 0], head: [8, 0, 0], right_arm: [-86, 0, -8], left_arm: [-86, 0, 8], lift: -1.5 })],
		[1, W(STANCE, { body: [4, 0, 0], right_arm: [-80, 0, -6], right_forearm: [-6, 0, 0], left_arm: [-80, 0, 6], left_forearm: [-6, 0, 0] })]] },
	// Sturmkrone: the right arm rises straight up to call the storm, the head thrown back
	wind_crown: { len: 1, keys: [
		[0, P({})],
		[0.3, P({ body: [6, 0, 0], head: [24, 0, 0], right_arm: [-150, 0, 6], right_forearm: [-30, 0, 0], left_arm: [-30, 0, -40] })],
		[0.55, P({ body: [10, 0, 0], head: [36, 0, 0], right_arm: [-176, 0, -4], right_forearm: [0, 0, 0], left_arm: [-34, 0, -44] })],
		[1, P({ body: [8, 0, 0], head: [32, 0, 0], right_arm: [-172, 0, -2], right_forearm: [-4, 0, 0], left_arm: [-30, 0, -42] })]] },
};

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (AP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'wind_poses');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'wind_poses';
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
	ModelProject.all.find(p => p.name === 'wind_poses').select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\wind.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\wind_poses.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
