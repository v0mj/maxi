// Body clips for the player rig of the two oldest paths, Earth and Necromancy (they only had the generic poses).
// Keyed in Blockbench like tools/gen_wind_poses.js (same rig, same angle conventions): run through the Blockbench MCP eval_code
// (Blockbench.read this file) with AP_PATH ('earth' | 'necro') and AP_MODE: 'build' makes the tab "<path>_poses" and keys the
// clips; 'export' writes animations/<path>.animation.json (PlayerRig: clips <path>_*) and blockbench/<path>_poses.bbmodel.
// Every clip is 1 s long: PlayerCasting stretches it over the pose ticks the server sends and shows 0..78 %, so the strike sits
// at about 0.4 and the rest is held. Earth is heavy and grounded (wide stance, stomps, heaves); Necromancy is hunched and
// clawed (fingers spread, slow, sinister).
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

// Earth: a wide horse stance; the knees bent, the weight low
const HORSE = P({ lift: -2.5, right_leg: [-26, 0, 16], right_shin: [44, 0, 0], left_leg: [-26, 0, -16], left_shin: [44, 0, 0] });
// Necromancy: hunched, one foot back, the head low and forward
const HUNCH = P({ body: [-10, 0, 0], head: [6, 0, 0], lift: -1, right_leg: [12, 0, 4], right_shin: [16, 0, 0], left_leg: [-18, 0, -4], left_shin: [18, 0, 0],
	right_arm: [-12, 0, 10], right_forearm: [-20, 0, 0], left_arm: [-12, 0, -10], left_forearm: [-20, 0, 0] });

const EARTH = {
	// Erdgriff: down into a deep squat, palms to the ground, then heave the earth up to the chest with clenched fists
	earth_grasp: [
		[0, P({})],
		[0.26, W(HORSE, { body: [-24, 0, 0], lift: -4.5, right_arm: [-44, 0, 22], right_forearm: [-12, 0, 0], left_arm: [-44, 0, -22], left_forearm: [-12, 0, 0],
			right_leg: [-44, 0, 18], right_shin: [74, 0, 0], left_leg: [-44, 0, -18], left_shin: [74, 0, 0] })],
		[0.46, W(HORSE, { body: [10, 0, 0], head: [8, 0, 0], right_arm: [-70, 0, 34], right_forearm: [-96, 0, 0], left_arm: [-70, 0, -34], left_forearm: [-96, 0, 0] })],
		[1, W(HORSE, { body: [6, 0, 0], head: [4, 0, 0], right_arm: [-64, 0, 30], right_forearm: [-90, 0, 0], left_arm: [-64, 0, -30], left_forearm: [-90, 0, 0] })]],
	// Felsgeschoss: the right fist cocks back at the hip, the body coils, then a straight punch that hurls the stone
	earth_shot: [
		[0, P({})],
		[0.2, W(HORSE, { body: [0, 30, 0], right_arm: [24, 0, 12], right_forearm: [-90, 0, 0], left_arm: [-60, 0, -10], left_forearm: [-30, 0, 0] })],
		[0.4, W(HORSE, { body: [-8, -26, 0], right_arm: [-92, 0, -2], right_forearm: [0, 0, 0], left_arm: [-14, 0, -16], left_forearm: [-84, 0, 0],
			right_leg: [10, 0, 14], right_shin: [20, 0, 0], left_leg: [-40, 0, -16], left_shin: [46, 0, 0] })],
		[1, W(HORSE, { body: [-6, -22, 0], right_arm: [-86, 0, 0], right_forearm: [-6, 0, 0], left_arm: [-14, 0, -16], left_forearm: [-84, 0, 0],
			right_leg: [10, 0, 14], right_shin: [20, 0, 0], left_leg: [-40, 0, -16], left_shin: [46, 0, 0] })]],
	// Erdstachel: the right knee comes up high, then a stomp; the right hand points the spikes down the line
	earth_spike: [
		[0, P({})],
		[0.22, P({ body: [4, 0, 0], lift: 1, right_leg: [-84, 0, 8], right_shin: [92, 0, 0], left_shin: [8, 0, 0], right_arm: [-40, 0, 40], left_arm: [-30, 0, -44] })],
		[0.38, W(HORSE, { body: [-22, 0, 0], head: [-10, 0, 0], right_arm: [-70, 0, 6], right_forearm: [-8, 0, 0], left_arm: [10, 0, -30], left_forearm: [-30, 0, 0] })],
		[1, W(HORSE, { body: [-18, 0, 0], head: [-8, 0, 0], right_arm: [-64, 0, 6], right_forearm: [-10, 0, 0], left_arm: [10, 0, -30], left_forearm: [-30, 0, 0] })]],
	// Steinhagel (held): a barrage of alternating palm strikes, each one hurls a stone
	earth_barrage: [
		[0, W(HORSE, { body: [0, 10, 0] })],
		[0.12, W(HORSE, { body: [-6, -18, 0], right_arm: [-90, 0, 0], right_forearm: [0, 0, 0], left_arm: [-20, 0, -14], left_forearm: [-90, 0, 0] })],
		[0.26, W(HORSE, { body: [-6, 18, 0], right_arm: [-20, 0, 14], right_forearm: [-90, 0, 0], left_arm: [-90, 0, 0], left_forearm: [0, 0, 0] })],
		[0.4, W(HORSE, { body: [-6, -18, 0], right_arm: [-90, 0, 0], right_forearm: [0, 0, 0], left_arm: [-20, 0, -14], left_forearm: [-90, 0, 0] })],
		[0.54, W(HORSE, { body: [-6, 18, 0], right_arm: [-20, 0, 14], right_forearm: [-90, 0, 0], left_arm: [-90, 0, 0], left_forearm: [0, 0, 0] })],
		[0.68, W(HORSE, { body: [-6, -18, 0], right_arm: [-90, 0, 0], right_forearm: [0, 0, 0], left_arm: [-20, 0, -14], left_forearm: [-90, 0, 0] })],
		[0.82, W(HORSE, { body: [-6, 18, 0], right_arm: [-20, 0, 14], right_forearm: [-90, 0, 0], left_arm: [-90, 0, 0], left_forearm: [0, 0, 0] })],
		[1, W(HORSE, { body: [-6, -18, 0], right_arm: [-90, 0, 0], right_forearm: [0, 0, 0], left_arm: [-20, 0, -14], left_forearm: [-90, 0, 0] })]],
	// Steinhaut: the arms cross before the chest, then the body flexes, fists pulled down and out, chest up: the stone closes on
	earth_skin: [
		[0, P({})],
		[0.22, P({ body: [-8, 0, 0], head: [-10, 0, 0], lift: -1, right_arm: [-70, 0, -40], right_forearm: [-70, 0, 0], left_arm: [-70, 0, 40], left_forearm: [-70, 0, 0] })],
		[0.44, W(HORSE, { body: [8, 0, 0], head: [10, 0, 0], right_arm: [-20, 0, 40], right_forearm: [-80, 0, 0], left_arm: [-20, 0, -40], left_forearm: [-80, 0, 0] })],
		[1, W(HORSE, { body: [6, 0, 0], head: [6, 0, 0], right_arm: [-16, 0, 36], right_forearm: [-76, 0, 0], left_arm: [-16, 0, -36], left_forearm: [-76, 0, 0] })]],
	// Steinwall: low with palms up, then both arms lift the wall out of the ground in one heave
	earth_wall: [
		[0, P({})],
		[0.24, W(HORSE, { body: [-18, 0, 0], lift: -4, right_arm: [-36, 0, 10], right_forearm: [-30, 0, 0], left_arm: [-36, 0, -10], left_forearm: [-30, 0, 0],
			right_leg: [-40, 0, 16], right_shin: [68, 0, 0], left_leg: [-40, 0, -16], left_shin: [68, 0, 0] })],
		[0.46, P({ body: [10, 0, 0], head: [16, 0, 0], right_arm: [-160, 0, 14], right_forearm: [-10, 0, 0], left_arm: [-160, 0, -14], left_forearm: [-10, 0, 0],
			right_leg: [-6, 0, 10], left_leg: [-6, 0, -10] })],
		[1, P({ body: [8, 0, 0], head: [12, 0, 0], right_arm: [-150, 0, 16], right_forearm: [-14, 0, 0], left_arm: [-150, 0, -16], left_forearm: [-14, 0, 0],
			right_leg: [-6, 0, 10], left_leg: [-6, 0, -10] })]],
	// Felssprung: a deep crouch, then launched upward, arms thrown up, legs tucked
	earth_leap: [
		[0, P({})],
		[0.18, W(HORSE, { body: [-26, 0, 0], lift: -5, right_arm: [30, 0, 16], left_arm: [30, 0, -16], right_leg: [-50, 0, 12], right_shin: [86, 0, 0], left_leg: [-50, 0, -12], left_shin: [86, 0, 0] })],
		[0.42, P({ body: [10, 0, 0], head: [20, 0, 0], lift: 1, right_arm: [-170, 0, 20], left_arm: [-170, 0, -20], right_leg: [-40, 0, 6], right_shin: [70, 0, 0], left_leg: [-10, 0, -6], left_shin: [50, 0, 0] })],
		[1, P({ body: [0, 0, 0], head: [6, 0, 0], right_arm: [-120, 0, 30], left_arm: [-120, 0, -30], right_leg: [-30, 0, 6], right_shin: [60, 0, 0], left_leg: [-10, 0, -6], left_shin: [40, 0, 0] })]],
	// Beben: a hop with both fists overhead, then down on one knee, both fists into the ground
	earth_tremor: [
		[0, P({})],
		[0.22, P({ body: [12, 0, 0], head: [16, 0, 0], lift: 2, right_arm: [-176, 0, 10], right_forearm: [-20, 0, 0], left_arm: [-176, 0, -10], left_forearm: [-20, 0, 0], right_shin: [20, 0, 0], left_shin: [20, 0, 0] })],
		[0.4, P({ body: [-34, 0, 0], head: [-10, 0, 0], lift: -6, right_arm: [-58, 0, 8], right_forearm: [0, 0, 0], left_arm: [-58, 0, -8], left_forearm: [0, 0, 0],
			right_leg: [10, 0, 8], right_shin: [100, 0, 0], left_leg: [-70, 0, -10], left_shin: [74, 0, 0] })],
		[1, P({ body: [-30, 0, 0], head: [-6, 0, 0], lift: -6, right_arm: [-56, 0, 10], right_forearm: [-4, 0, 0], left_arm: [-56, 0, -10], left_forearm: [-4, 0, 0],
			right_leg: [10, 0, 8], right_shin: [100, 0, 0], left_leg: [-70, 0, -10], left_shin: [74, 0, 0] })]],
	// Meteor: the right hand reaches to the sky and calls the stone, then drags it down onto the target
	earth_meteor: [
		[0, P({})],
		[0.3, P({ body: [14, 0, 0], head: [34, 0, 0], right_arm: [-172, 0, 8], right_forearm: [-6, 0, 0], left_arm: [-20, 0, -30], left_forearm: [-40, 0, 0], right_leg: [-10, 0, 8], left_leg: [6, 0, -8] })],
		[0.56, W(HORSE, { body: [-16, 0, 0], head: [-6, 0, 0], right_arm: [-76, 0, 4], right_forearm: [-4, 0, 0], left_arm: [10, 0, -28], left_forearm: [-30, 0, 0] })],
		[1, W(HORSE, { body: [-12, 0, 0], head: [-4, 0, 0], right_arm: [-72, 0, 4], right_forearm: [-6, 0, 0], left_arm: [10, 0, -28], left_forearm: [-30, 0, 0] })]],
	// Magmakern: hands pressed toward the ground before the body, straining, the stance trembling
	earth_magma: [
		[0, P({})],
		[0.3, W(HORSE, { body: [-20, 0, 0], head: [-10, 0, 0], right_arm: [-56, 0, 18], right_forearm: [-50, 0, 0], left_arm: [-56, 0, -18], left_forearm: [-50, 0, 0] })],
		[0.5, W(HORSE, { body: [-22, 2, 0], head: [-12, 0, 0], lift: -3, right_arm: [-50, 0, 16], right_forearm: [-36, 0, 0], left_arm: [-50, 0, -16], left_forearm: [-36, 0, 0] })],
		[0.7, W(HORSE, { body: [-20, -2, 0], head: [-10, 0, 0], right_arm: [-56, 0, 18], right_forearm: [-50, 0, 0], left_arm: [-56, 0, -18], left_forearm: [-50, 0, 0] })],
		[1, W(HORSE, { body: [-22, 0, 0], head: [-12, 0, 0], lift: -3, right_arm: [-50, 0, 16], right_forearm: [-36, 0, 0], left_arm: [-50, 0, -16], left_forearm: [-36, 0, 0] })]],
	// Schwerkraftbrunnen (held): the right hand raised, palm up, holding the well; the left hand presses down
	earth_gravity: [
		[0, P({})],
		[0.3, W(HORSE, { body: [6, 0, 0], head: [10, 0, 0], right_arm: [-150, 0, 26], right_forearm: [-30, 0, 0], left_arm: [-44, 0, -30], left_forearm: [-40, 0, 0] })],
		[0.65, W(HORSE, { body: [8, 4, 0], head: [12, 0, 0], right_arm: [-156, 0, 22], right_forearm: [-24, 0, 0], left_arm: [-40, 0, -34], left_forearm: [-36, 0, 0] })],
		[1, W(HORSE, { body: [6, 0, 0], head: [10, 0, 0], right_arm: [-150, 0, 26], right_forearm: [-30, 0, 0], left_arm: [-44, 0, -30], left_forearm: [-40, 0, 0] })]],
};

const NECRO = {
	// Seelenernte: both hands on an unseen scythe, swung from behind the right shoulder across to the left
	necro_reap: [
		[0, P({})],
		[0.2, W(HUNCH, { body: [0, 46, 0], right_arm: [-40, 0, 34], right_forearm: [-50, 0, 0], left_arm: [-70, 0, 20], left_forearm: [-60, 0, 0] })],
		[0.42, W(HUNCH, { body: [-14, -40, 0], right_arm: [-96, 0, -20], right_forearm: [-10, 0, 0], left_arm: [-90, 0, -40], left_forearm: [-20, 0, 0] })],
		[1, W(HUNCH, { body: [-12, -34, 0], right_arm: [-80, 0, -16], right_forearm: [-14, 0, 0], left_arm: [-76, 0, -36], left_forearm: [-24, 0, 0] })]],
	// Erwecken: palms up over the corpses, then the hands rise slowly, lifting the dead with them
	necro_raise: [
		[0, P({})],
		[0.3, W(HUNCH, { body: [-18, 0, 0], head: [-8, 0, 0], right_arm: [-40, 0, 26], right_forearm: [-30, 0, 0], left_arm: [-40, 0, -26], left_forearm: [-30, 0, 0] })],
		[0.62, P({ body: [8, 0, 0], head: [18, 0, 0], right_arm: [-140, 0, 34], right_forearm: [-24, 0, 0], left_arm: [-140, 0, -34], left_forearm: [-24, 0, 0] })],
		[1, P({ body: [6, 0, 0], head: [14, 0, 0], right_arm: [-134, 0, 36], right_forearm: [-26, 0, 0], left_arm: [-134, 0, -36], left_forearm: [-26, 0, 0] })]],
	// Seelengeschoss (held): the right claw thrust out at the target, the left hand drawn to the chest, the arm trembling
	necro_bolt: [
		[0, P({})],
		[0.2, W(HUNCH, { body: [-12, -16, 0], right_arm: [-92, 0, -4], right_forearm: [-6, 0, 0], left_arm: [-30, 0, -14], left_forearm: [-100, 0, 0] })],
		[0.45, W(HUNCH, { body: [-12, -18, 0], right_arm: [-88, 2, -2], right_forearm: [-10, 0, 0], left_arm: [-30, 0, -14], left_forearm: [-100, 0, 0] })],
		[0.7, W(HUNCH, { body: [-12, -16, 0], right_arm: [-93, -2, -4], right_forearm: [-6, 0, 0], left_arm: [-30, 0, -14], left_forearm: [-100, 0, 0] })],
		[1, W(HUNCH, { body: [-12, -18, 0], right_arm: [-90, 0, -2], right_forearm: [-8, 0, 0], left_arm: [-30, 0, -14], left_forearm: [-100, 0, 0] })]],
	// Opfergabe: the claw reaches for the servant, grips, and tears its life back into the chest
	necro_sacrifice: [
		[0, P({})],
		[0.22, W(HUNCH, { body: [-16, -10, 0], right_arm: [-96, 0, 0], right_forearm: [-8, 0, 0] })],
		[0.5, W(HUNCH, { body: [10, 14, 0], head: [10, 0, 0], right_arm: [-60, 0, 16], right_forearm: [-100, 0, 0], left_arm: [-40, 0, -14], left_forearm: [-70, 0, 0] })],
		[1, W(HUNCH, { body: [8, 12, 0], head: [8, 0, 0], right_arm: [-56, 0, 18], right_forearm: [-104, 0, 0], left_arm: [-40, 0, -14], left_forearm: [-70, 0, 0] })]],
	// Totenruf: arms flung out wide to the sides, head thrown back: the call
	necro_call: [
		[0, P({})],
		[0.24, W(HUNCH, { body: [-16, 0, 0], right_arm: [-50, 0, -10], right_forearm: [-80, 0, 0], left_arm: [-50, 0, 10], left_forearm: [-80, 0, 0] })],
		[0.46, P({ body: [14, 0, 0], head: [30, 0, 0], right_arm: [-20, 0, 86], right_forearm: [-10, 0, 0], left_arm: [-20, 0, -86], left_forearm: [-10, 0, 0] })],
		[1, P({ body: [12, 0, 0], head: [26, 0, 0], right_arm: [-24, 0, 80], right_forearm: [-12, 0, 0], left_arm: [-24, 0, -80], left_forearm: [-12, 0, 0] })]],
	// Verderbnis: one bony finger points the curse at the foe, the other hand turned up at the hip
	necro_curse: [
		[0, P({})],
		[0.2, W(HUNCH, { body: [0, 20, 0], right_arm: [-40, 0, 30], right_forearm: [-80, 0, 0] })],
		[0.4, W(HUNCH, { body: [-10, -12, 0], head: [-4, 0, 0], right_arm: [-94, 0, -2], right_forearm: [0, 0, 0], left_arm: [-10, 0, -20], left_forearm: [-60, 0, 0] })],
		[1, W(HUNCH, { body: [-8, -10, 0], head: [-4, 0, 0], right_arm: [-90, 0, -2], right_forearm: [-4, 0, 0], left_arm: [-10, 0, -20], left_forearm: [-60, 0, 0] })]],
	// Knochenkäfig: the right claw rises, then drives down and closes: the bones snap shut round the target
	necro_cage: [
		[0, P({})],
		[0.22, W(HUNCH, { body: [8, 0, 0], head: [10, 0, 0], right_arm: [-160, 0, 10], right_forearm: [-20, 0, 0] })],
		[0.4, W(HUNCH, { body: [-24, 0, 0], head: [-10, 0, 0], right_arm: [-64, 0, 0], right_forearm: [-30, 0, 0], left_arm: [-30, 0, -20], left_forearm: [-50, 0, 0] })],
		[1, W(HUNCH, { body: [-20, 0, 0], head: [-8, 0, 0], right_arm: [-60, 0, 0], right_forearm: [-40, 0, 0], left_arm: [-30, 0, -20], left_forearm: [-50, 0, 0] })]],
	// Leichenexplosion: the fists clench before the chest, then fling open outward: the corpses burst
	necro_corpse_burst: [
		[0, P({})],
		[0.3, W(HUNCH, { body: [-18, 0, 0], head: [-10, 0, 0], right_arm: [-60, 0, -30], right_forearm: [-100, 0, 0], left_arm: [-60, 0, 30], left_forearm: [-100, 0, 0] })],
		[0.46, P({ body: [10, 0, 0], head: [12, 0, 0], right_arm: [-80, 0, 70], right_forearm: [-6, 0, 0], left_arm: [-80, 0, -70], left_forearm: [-6, 0, 0] })],
		[1, P({ body: [8, 0, 0], head: [10, 0, 0], right_arm: [-70, 0, 66], right_forearm: [-10, 0, 0], left_arm: [-70, 0, -66], left_forearm: [-10, 0, 0] })]],
	// Seelensturm (held): arms raised and spread, head back, swaying while the souls whirl round
	necro_soulstorm: [
		[0, P({})],
		[0.3, P({ body: [10, 10, 0], head: [24, 0, 0], right_arm: [-150, 0, 40], right_forearm: [-20, 0, 0], left_arm: [-150, 0, -40], left_forearm: [-20, 0, 0] })],
		[0.65, P({ body: [10, -10, 0], head: [24, 0, 0], right_arm: [-156, 0, 34], right_forearm: [-26, 0, 0], left_arm: [-144, 0, -46], left_forearm: [-14, 0, 0] })],
		[1, P({ body: [10, 10, 0], head: [24, 0, 0], right_arm: [-150, 0, 40], right_forearm: [-20, 0, 0], left_arm: [-150, 0, -40], left_forearm: [-20, 0, 0] })]],
};

const CLIPS = AP_PATH === 'earth' ? EARTH : NECRO;
const TAB = AP_PATH + '_poses';
const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}

if (AP_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === TAB);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = TAB;
	Project.save_path = '';
	Animation.all.slice().forEach(a => a.remove(false));
	for (const g of Group.all.slice().filter(g => /^(v_|victim|skeleton)/.test(g.name) && g.parent === 'root')) g.remove(false);
	for (const t of Texture.all.slice().filter(t => t.name !== 'event_horizon_preview')) t.remove(false);
	const t2 = group('torso2'); if (t2) t2.name = 'torso';
	for (const [name, keys] of Object.entries(CLIPS)) {
		const anim = new Animation({ name, length: 1, loop: 'hold', snapping: 100 }).add(false);
		keys.forEach(([t, p], i) => {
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
	ModelProject.all.find(p => p.name === TAB).select();
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const name of Object.keys(CLIPS)) {
		const a = file.animations[name];
		out.animations[name] = { loop: 'hold_on_last_frame', animation_length: 1, bones: a.bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\' + AP_PATH + '.animation.json', { content: JSON.stringify(out, null, '\t') });
	const path = ROOT + 'blockbench\\' + TAB + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return Object.keys(out.animations);
}
