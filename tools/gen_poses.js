// Skill poses for PAL, built in Blockbench: run inside the open rig blockbench/light_hammer_swing.bbmodel through the
// Blockbench MCP eval_code (reads this file with Blockbench.read). For every pose file below it writes the clips into
// the Blockbench project (dense linear keyframes, to look at them there) and into assets/maxi/player_animations/<file>.json.
// Replaces the old Python pose generators. Clips are 1 s long; PlayerCasting stretches them to the skill's pose ticks,
// shows 0..78 % and fades out over the rest, so every clip should reach its end pose by about 0.6.
//
// Angles are Blockbench's (degrees): arms/legs +x swing forward (180 = straight up), right arm +z / left arm -z out to
// the side; body: lean forward+, yaw left+, roll (top to your left)+, lift = body up/down in px; head: +x looks up.
// Clips with hammer: true pose the light hammer like tools/gen_hammer_anim.js (phi/theta/psi or face, grip, lh) and the
// arms are solved onto it; otherwise ra/la/rl/ll give the limbs directly. fx = particle keyframes (time, effect, locator).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\player_animations\\';
const FPS = 40, D = Math.PI / 180;
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const SH_R = V(5, 22, 0), SH_L = V(-5, 22, 0), HAND_R = V(1, -10, -2), HAND_L = V(-1, -10, -2), REACH = HAND_R.length(), GAP = 7;
const EASE = {
	lin: u => u, sine: u => -(Math.cos(Math.PI * u) - 1) / 2, out: u => 1 - Math.pow(1 - u, 3), in: u => u * u * u,
	cubic: u => u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2,
	back: u => { const c1 = 1.6, c3 = c1 + 1; return 1 + c3 * Math.pow(u - 1, 3) + c1 * Math.pow(u - 1, 2); },
};

// neutral pose: every field a key may give
// kr/kl: knee bend of the right/left leg, er/el: elbow bend (degrees, Blockbench: + forward, so knees bend with -),
// keyed on the player rig's shins and forearms (tools/gen_player_rig.js)
const N = { lean: 0, yaw: 0, roll: 0, lift: 0, head: 0, ra: [0, 0, 6], la: [0, 0, -6], rl: [0, 0, 0], ll: [0, 0, 0], kr: 0, kl: 0, er: 0, el: 0 };
// the hammer held ready (only for hammer clips)
// the light blade held ready: low at the right side, tip forward and down (see gen_blade_anim.js)
const HG = { phi: -18, theta: -32, face: [0, -1, 0], grip: [8, 14, -4], lh: 0, lfree: [12, 0, -14] };

const FILES = {
	light: {
		// flash step: you are already through them: a low lunge, the blade swept out behind after the cut
		light_leap: { hammer: true, fx: [[0.15, 'flare', 'right_arm']], keys: [
			{ t: 0, ...N, ...HG },
			{ t: 0.14, e: 'out', yaw: -12, lean: 22, lift: -3.5, head: -4, rl: [-34, 0, 4], ll: [42, 0, -4], phi: -150, theta: -12, face: [0, 0, 1], grip: [9, 13, 3], lfree: [72, 0, -12] },
			{ t: 0.5, e: 'sine', yaw: -10, lean: 20, lift: -3.2, head: -3, rl: [-32, 0, 4], ll: [40, 0, -4], theta: -10, grip: [9, 13.4, 3] },
			{ t: 1, e: 'sine', yaw: -10, lean: 19, lift: -3, head: -2, rl: [-30, 0, 4], ll: [38, 0, -4], theta: -11, grip: [9, 13.2, 3] },
		] },
		// landing from the sky (angelfall): the blade driven point first into the ground, on one knee
		light_leap_land: { hammer: true, fx: [[0.25, 'flare', 'hands']], keys: [
			{ t: 0, ...N, lean: -6, lift: 2, head: 14, phi: 0, theta: 80, face: [0, 0, -1], grip: [3, 30, -4], lh: 1, lfree: HG.lfree },
			{ t: 0.22, e: 'in', lean: 18, lift: -6.2, head: -16, rl: [13, 0, 4], ll: [103, 0, -3], kr: -85, kl: -85, phi: 0, theta: -80, face: [0, 0, -1], grip: [2, 15, -8] },
			{ t: 0.3, e: 'out', lean: 16, lift: -5.8, head: -12 },
			{ t: 1, e: 'sine', lean: 17, lift: -6, head: -14 },
		] },
		// circle of light: the blade drawn right round you, then planted point down before you, on one knee
		light_consecrate: { hammer: true, fx: [[0.45, 'motes', 'hands']], keys: [
			{ t: 0, ...N, ...HG },
			{ t: 0.18, e: 'out', yaw: -35, lean: 6, lift: -1.5, head: 10, phi: -95, theta: 2, psi: 180, grip: [10, 16, -2], rl: [-8, 25, 3], ll: [16, 25, -3] },
			{ t: 0.38, e: 'cubic', yaw: 45, lean: 10, lift: -2, head: -10, phi: 100, theta: -2, psi: 180, grip: [-1, 15, -7], rl: [-8, -30, 3], ll: [16, -30, -3] },
			{ t: 0.56, e: 'in', yaw: 0, lean: 16, lift: -6.2, head: -18, rl: [11, 0, 4], ll: [101, 0, -3], kr: -85, kl: -85, phi: 0, theta: -82, face: [0, 0, -1], grip: [2, 15, -8], lh: 1 },
			{ t: 0.64, e: 'out', lean: 14, lift: -5.8, head: -14 },
			{ t: 1, e: 'sine', lean: 15, lift: -6, head: -18 },
		] },
		// blade throw: coil to the right with the arm far back, unwind and hurl it overhand, step through
		light_throw: { fx: [[0.55, 'sparks', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.32, e: 'out', yaw: -40, lean: -6, roll: -4, head: 6, ra: [-60, 0, 35], la: [80, 10, -10], rl: [-8, 25, 3], ll: [20, 25, -3] },
			{ t: 0.48, e: 'cubic', yaw: 32, lean: 16, roll: 5, head: 0, ra: [140, 0, 15], la: [20, 0, -35], rl: [-22, -20, 3], ll: [28, -20, -3] },
			{ t: 0.6, e: 'out', yaw: 38, lean: 20, roll: 6, ra: [55, -20, -35], la: [-30, 0, -30], rl: [-25, -24, 3], ll: [30, -24, -3] },
			{ t: 1, e: 'sine', yaw: 30, lean: 14, roll: 4, ra: [45, -15, -28], la: [-20, 0, -26], rl: [-20, -20, 3], ll: [24, -20, -3] },
		] },
		// judgement: both hands to the sky calling the light, then the right hand points it down on the foe
		light_judgement: { fx: [[0.35, 'flare', 'right_arm'], [0.8, 'flare', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: -10, lift: 1.5, head: 35, ra: [168, 0, 14], la: [164, 0, -18], rl: [-4, 0, 4], ll: [4, 0, -4] },
			{ t: 0.42, e: 'sine', lean: -12, lift: 2, head: 38, ra: [174, 0, 10], la: [170, 0, -14] },
			{ t: 0.56, e: 'back', lean: 12, lift: -1.5, head: -4, ra: [82, 0, 4], la: [-25, 0, -22], rl: [-14, 0, 4], ll: [22, 0, -4] },
			{ t: 1, e: 'sine', lean: 10, lift: -1.2, head: -2, ra: [78, 0, 4], la: [-20, 0, -20], rl: [-12, 0, 4], ll: [20, 0, -4] },
		] },
		// bastion: arms crossed, crouched, then flung wide as the barrier bursts out, chest open, feet planted wide
		light_bastion: { fx: [[0.35, 'motes', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.28, e: 'out', lean: 14, lift: -2.5, head: -12, ra: [75, 0, -45], la: [75, 0, 45], rl: [0, 0, 10], ll: [0, 0, -10] },
			{ t: 0.45, e: 'back', lean: -10, lift: 0.5, head: 16, ra: [20, 0, 95], la: [20, 0, -95], rl: [0, 0, 16], ll: [0, 0, -16] },
			{ t: 1, e: 'sine', lean: -7, lift: 0, head: 12, ra: [16, 0, 88], la: [16, 0, -88], rl: [0, 0, 15], ll: [0, 0, -15] },
		] },
		// avatar: gather the light curled up, then rise into it, arms flung up and out, head thrown back
		light_avatar: { fx: [[0.4, 'flare', 'hands'], [0.7, 'motes', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 22, lift: -3.5, head: -28, ra: [60, 0, -50], la: [60, 0, 50], rl: [24, 0, 2], ll: [-8, 0, -2] },
			{ t: 0.42, e: 'sine', lean: 24, lift: -4, head: -30, ra: [55, 0, -55], la: [55, 0, 55] },
			{ t: 0.62, e: 'back', lean: -16, lift: 4, head: 34, ra: [150, 0, 55], la: [150, 0, -55], rl: [-12, 0, 6], ll: [-4, 0, -6] },
			{ t: 1, e: 'sine', lean: -13, lift: 4.5, head: 30, ra: [145, 0, 50], la: [145, 0, -50], rl: [-10, 0, 5], ll: [-3, 0, -5] },
		] },
		// angelfall: crouch, then shoot up into the sky, both arms straight up
		light_angelfall: { fx: [[0.35, 'flare', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.28, e: 'out', lean: 18, lift: -4, head: -10, ra: [-40, 0, 12], la: [-40, 0, -12], rl: [28, 0, 3], ll: [28, 0, -3] },
			{ t: 0.45, e: 'cubic', lean: -6, lift: 5, head: 30, ra: [176, 0, 8], la: [176, 0, -8], rl: [-12, 0, 2], ll: [-8, 0, -2] },
			{ t: 1, e: 'sine', lean: -4, lift: 5, head: 26, ra: [172, 0, 6], la: [172, 0, -6], rl: [-10, 0, 2], ll: [-6, 0, -2] },
		] },
		// aegis: the left forearm brought up before you like a shield, braced, the right fist drawn back
		light_aegis: { fx: [[0.3, 'flare', 'left_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.26, e: 'back', yaw: -14, lean: 10, lift: -1.5, head: -6, ra: [-25, 0, 20], la: [100, -40, 30], rl: [-16, 10, 3], ll: [22, 10, -3] },
			{ t: 1, e: 'sine', yaw: -12, lean: 9, lift: -1.3, head: -4, ra: [-20, 0, 18], la: [96, -38, 28], rl: [-14, 8, 3], ll: [20, 8, -3] },
		] },
	},

	bone: {
		// bone spear: crouch with the right palm down toward the ground ahead, then wrench it up, clawed: the spike follows
		bone_spear: { fx: [[0.44, 'bone_burst', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.28, e: 'out', yaw: -10, lean: 20, lift: -3, head: -12, ra: [38, 0, -6], la: [-28, 0, -16], rl: [-14, 0, 4], ll: [26, 0, -4] },
			{ t: 0.46, e: 'back', yaw: 6, lean: -6, lift: 0.6, head: 14, ra: [152, -20, 12], la: [-32, 0, -22], rl: [-6, 0, 4], ll: [12, 0, -4] },
			{ t: 1, e: 'sine', yaw: 5, lean: -5, lift: 0.5, head: 12, ra: [148, -18, 10], la: [-28, 0, -20], rl: [-5, 0, 4], ll: [10, 0, -4] },
		] },
		// bone prison: both hands thrown at the foe, fingers spread, then clenched and pulled in: the ribs close
		bone_prison: { fx: [[0.46, 'bone_dust', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.26, e: 'out', lean: 10, lift: -1, head: -4, ra: [98, 0, -34], la: [98, 0, 34], rl: [-10, 0, 4], ll: [16, 0, -4] },
			{ t: 0.48, e: 'back', lean: -4, lift: 0, head: 4, ra: [82, 0, -6], la: [82, 0, 6], rl: [-6, 0, 4], ll: [10, 0, -4] },
			{ t: 1, e: 'sine', lean: -3, head: 3, ra: [78, 0, -5], la: [78, 0, 5], rl: [-5, 0, 4], ll: [8, 0, -4] },
		] },
		// bone wall: crouched, both hands low with the palms up, then heaved up high: the wall rises before you
		bone_armor: { fx: [[0.45, 'bone_burst', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.28, e: 'out', lean: 22, lift: -3.5, head: -10, ra: [35, 0, -14], la: [35, 0, 14], rl: [-18, 0, 6], ll: [26, 0, -6] },
			{ t: 0.48, e: 'back', lean: -6, lift: 0.5, head: 10, ra: [150, 0, -8], la: [150, 0, 8], rl: [-6, 0, 5], ll: [10, 0, -5] },
			{ t: 1, e: 'sine', lean: -5, lift: 0.4, head: 8, ra: [146, 0, -8], la: [146, 0, 8], rl: [-5, 0, 5], ll: [9, 0, -5] },
		] },
		// thrown bone spear: the right arm cocked back past the shoulder, then whipped over and forward, a step into it
		bone_m1: { fx: [[0.44, 'bone_dust', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.2, e: 'out', yaw: -24, lean: -4, head: 14, ra: [150, 0, 30], la: [40, 0, -20], rl: [-6, 12, 4], ll: [12, 12, -4] },
			{ t: 0.44, e: 'cubic', yaw: 16, lean: 12, head: -4, ra: [70, 0, -8], la: [-20, 0, -20], rl: [-14, -10, 4], ll: [20, -10, -4] },
			{ t: 1, e: 'sine', yaw: 12, lean: 9, head: -2, ra: [60, 0, -6], la: [-15, 0, -18], rl: [-12, -8, 4], ll: [18, -8, -4] },
		] },
		// drawing back a bone throw (held while left click is held): the right arm cocked far back past the shoulder
		bone_m1_charge: { fx: [], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', yaw: -30, lean: -6, head: 16, ra: [160, 0, 35], la: [50, 0, -24], rl: [-6, 14, 4], ll: [14, 14, -4] },
			{ t: 1, e: 'sine', yaw: -32, lean: -7, head: 17, ra: [164, 0, 36], la: [52, 0, -25], rl: [-6, 14, 4], ll: [14, 14, -4] },
		] },
		// skeleton rip: the right hand reaches out at the foe, clawed, closes, then wrenches back hard to the hip
		bone_rip: { fx: [[0.42, 'bone_burst', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.22, e: 'out', yaw: -10, lean: 12, lift: -1, head: -4, ra: [96, 0, -6], la: [-20, 0, -24], rl: [-12, 0, 4], ll: [18, 0, -4] },
			{ t: 0.32, e: 'sine', yaw: -12, lean: 14, lift: -1.2, head: -5, ra: [100, 0, -4], la: [-22, 0, -24], rl: [-14, 0, 4], ll: [20, 0, -4] },
			{ t: 0.44, e: 'in', yaw: 18, lean: -10, lift: 0.4, head: 8, ra: [-40, 0, 30], la: [30, 0, -30], rl: [10, 0, 4], ll: [-6, 0, -4] },
			{ t: 1, e: 'sine', yaw: 16, lean: -8, lift: 0.3, head: 6, ra: [-36, 0, 28], la: [26, 0, -28], rl: [8, 0, 4], ll: [-5, 0, -4] },
		] },
		// splinter storm: arms swept wide and low, the shards rising round you, then both palms driven forward
		bone_storm: { fx: [[0.3, 'bone_dust', 'hands'], [0.6, 'bone_red', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', yaw: -18, lean: 6, lift: -1.5, head: 6, ra: [24, 0, 72], la: [24, 0, -72], rl: [-8, 15, 4], ll: [14, 15, -4] },
			{ t: 0.58, e: 'back', yaw: 6, lean: 12, lift: -1, head: -4, ra: [92, -10, -6], la: [92, 10, 6], rl: [-12, -5, 4], ll: [18, -5, -4] },
			{ t: 1, e: 'sine', yaw: 5, lean: 10, lift: -0.8, head: -3, ra: [88, -8, -5], la: [88, 8, 5], rl: [-10, -4, 4], ll: [16, -4, -4] },
		] },
		// impaling row: the right arm raised high behind, then swept down and forward along the ground in a lunge
		bone_impale: { fx: [[0.5, 'bone_burst', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', yaw: -22, lean: -8, lift: 0.8, head: 10, ra: [165, 0, 22], la: [40, 0, -30], rl: [-6, 10, 4], ll: [10, 10, -4] },
			{ t: 0.5, e: 'in', yaw: 8, lean: 28, lift: -3.8, head: -10, ra: [38, 0, -4], la: [-30, 0, -24], rl: [-30, 0, 4], ll: [42, 0, -4] },
			{ t: 1, e: 'sine', yaw: 7, lean: 26, lift: -3.6, head: -8, ra: [42, 0, -4], la: [-26, 0, -22], rl: [-28, 0, 4], ll: [40, 0, -4] },
		] },
		// ascension of the bone sovereign: curled in on yourself, then rising into the crown, arms flung out, head back
		bone_sovereign: { fx: [[0.35, 'bone_dust', 'hands'], [0.62, 'bone_crown', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 28, lift: -4.6, head: -32, ra: [66, 0, -58], la: [66, 0, 58], rl: [26, 0, 2], ll: [-8, 0, -2] },
			{ t: 0.44, e: 'sine', lean: 30, lift: -5, head: -34, ra: [60, 0, -62], la: [60, 0, 62] },
			{ t: 0.64, e: 'back', lean: -14, lift: 3, head: 30, ra: [112, 0, 82], la: [112, 0, -82], rl: [-10, 0, 7], ll: [-4, 0, -7] },
			{ t: 1, e: 'sine', lean: -12, lift: 3.4, head: 26, ra: [108, 0, 78], la: [108, 0, -78], rl: [-8, 0, 6], ll: [-3, 0, -6] },
		] },
		// bone wings: crouch, then spring up with the arms thrown back like the wings themselves
		bone_wings: { fx: [[0.42, 'bone_dust', 'right_leg']], keys: [
			{ t: 0, ...N },
			{ t: 0.26, e: 'out', lean: 20, lift: -4, head: -8, ra: [-36, 0, 14], la: [-36, 0, -14], rl: [30, 0, 3], ll: [30, 0, -3] },
			{ t: 0.44, e: 'cubic', lean: -8, lift: 4, head: 22, ra: [-55, 0, 28], la: [-55, 0, -28], rl: [-14, 0, 2], ll: [-6, 0, -2] },
			{ t: 1, e: 'sine', lean: -6, lift: 4, head: 18, ra: [-50, 0, 26], la: [-50, 0, -26], rl: [-12, 0, 2], ll: [-5, 0, -2] },
		] },
		// bone sentinel: the right hand raised high, then slammed down open-palmed: the column tears up out of the earth
		bone_sentinel: { fx: [[0.48, 'bone_burst', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: -8, lift: 1, head: 16, ra: [166, 0, 10], la: [-10, 0, -20], rl: [-4, 0, 4], ll: [6, 0, -4] },
			{ t: 0.48, e: 'in', lean: 24, lift: -3.4, head: -12, ra: [48, 0, -6], la: [-24, 0, -22], rl: [-18, 0, 4], ll: [30, 0, -4] },
			{ t: 1, e: 'sine', lean: 22, lift: -3.2, head: -10, ra: [50, 0, -6], la: [-22, 0, -20], rl: [-16, 0, 4], ll: [28, 0, -4] },
		] },
	},

	nature: {
		// staff shot: a quick jab of the staff toward the target
		nature_m1: { fx: [[0.3, 'leaves', 'right_arm']], keys: [
			{ t: 0, ...N, ra: [60, 0, 8] },
			{ t: 0.18, e: 'out', yaw: -8, lean: -2, ra: [30, 0, 14], la: [10, 0, -10] },
			{ t: 0.36, e: 'back', yaw: 10, lean: 10, ra: [96, 0, 2], la: [-15, 0, -12], rl: [-8, 0, 0], ll: [12, 0, 0] },
			{ t: 1, e: 'sine', yaw: 8, lean: 8, ra: [90, 0, 4], la: [-12, 0, -12], rl: [-6, 0, 0], ll: [10, 0, 0] },
		] },
		// root grip: crouch and drive the right palm into the ground, then rise clenching the roots up
		nature_root_grip: { fx: [[0.6, 'growth', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 30, lift: -4.5, head: -18, ra: [40, 0, -6], la: [-30, 0, -18], rl: [-20, 0, 4], ll: [40, 0, -4] },
			{ t: 0.55, e: 'back', lean: 4, lift: -0.5, head: 8, ra: [115, -30, -12], la: [-20, 0, -16], rl: [-10, 0, 4], ll: [18, 0, -4] },
			{ t: 1, e: 'sine', lean: 3, lift: -0.3, head: 6, ra: [110, -28, -10], la: [-16, 0, -14], rl: [-8, 0, 4], ll: [16, 0, -4] },
		] },
		// tree of life: kneel, press a seed into the earth with both hands, then rise as it grows, arms lifted with it
		nature_lifetree: { fx: [[0.5, 'growth', 'hands'], [0.9, 'bloom', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 26, lift: -6, head: -20, ra: [30, 0, -8], la: [30, 0, 8], rl: [21, 0, 4], ll: [111, 0, -3], kr: -85, kl: -85 },
			{ t: 0.45, e: 'sine', lean: 28, lift: -6.3, head: -22, ra: [26, 0, -10], la: [26, 0, 10] },
			{ t: 0.7, e: 'cubic', lean: -10, lift: 1, head: 30, ra: [150, 0, 30], la: [150, 0, -30], rl: [-4, 0, 3], ll: [4, 0, -3], kr: 0, kl: 0 },
			{ t: 1, e: 'sine', lean: -8, lift: 1.2, head: 26, ra: [146, 0, 26], la: [146, 0, -26], rl: [-3, 0, 3], ll: [3, 0, -3] },
		] },
		// thorn wall: both hands sweep low from left to right, raising the wall along the ground
		nature_thornwall: { fx: [[0.4, 'leaves', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.25, e: 'out', yaw: 35, lean: 20, lift: -2.5, head: -10, ra: [50, 0, -40], la: [55, 0, -10], rl: [-12, -25, 3], ll: [22, -25, -3] },
			{ t: 0.5, e: 'cubic', yaw: -35, lean: 8, lift: -1, head: 0, ra: [75, 0, 30], la: [80, 0, 45], rl: [-12, 25, 3], ll: [22, 25, -3] },
			{ t: 1, e: 'sine', yaw: -30, lean: 6, lift: -0.8, head: 2, ra: [70, 0, 28], la: [74, 0, 40], rl: [-10, 22, 3], ll: [20, 22, -3] },
		] },
		// blossom blessing: hands gathered at the chest, then opened wide and up, the petals rising
		nature_blossom: { fx: [[0.7, 'bloom', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 8, head: -12, ra: [70, 0, -35], la: [70, 0, 35] },
			{ t: 0.6, e: 'back', lean: -8, lift: 1, head: 22, ra: [125, 0, 50], la: [125, 0, -50], rl: [0, 0, 4], ll: [0, 0, -4] },
			{ t: 1, e: 'sine', lean: -6, lift: 1, head: 18, ra: [120, 0, 46], la: [120, 0, -46], rl: [0, 0, 4], ll: [0, 0, -4] },
		] },
		// earth giant: both fists heaved high, then hammered down onto the ground
		nature_giant: { fx: [[0.6, 'leaves', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.32, e: 'out', lean: -12, lift: 1.5, head: 20, ra: [172, 0, -12], la: [172, 0, 12], rl: [-6, 0, 4], ll: [10, 0, -4] },
			{ t: 0.48, e: 'in', lean: 34, lift: -5, head: -14, ra: [40, 0, -8], la: [40, 0, 8], rl: [-24, 0, 6], ll: [34, 0, -6] },
			{ t: 0.56, e: 'out', lean: 30, lift: -4.4, head: -10, ra: [48, 0, -8], la: [48, 0, 8] },
			{ t: 1, e: 'sine', lean: 31, lift: -4.6, head: -12, ra: [44, 0, -8], la: [44, 0, 8] },
		] },
		// grove of the ancients: kneel with both palms on the ground, then rise slowly, arms spread high like branches
		nature_grove: { fx: [[0.4, 'growth', 'hands'], [0.8, 'bloom', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.28, e: 'out', lean: 32, lift: -6, head: -24, ra: [22, 0, -14], la: [22, 0, 14], rl: [27, 0, 4], ll: [117, 0, -3], kr: -85, kl: -85 },
			{ t: 0.4, e: 'sine', lean: 34, lift: -6.3, head: -26, ra: [18, 0, -16], la: [18, 0, 16] },
			{ t: 0.72, e: 'sine', lean: -14, lift: 2.5, head: 34, ra: [160, 0, 38], la: [160, 0, -38], rl: [-4, 0, 5], ll: [4, 0, -5], kr: 0, kl: 0 },
			{ t: 1, e: 'sine', lean: -12, lift: 2.8, head: 30, ra: [156, 0, 34], la: [156, 0, -34], rl: [-3, 0, 5], ll: [3, 0, -5] },
		] },
		// rebirth: the seed cupped at the chest, then held out and given away
		nature_rebirth: { fx: [[0.7, 'bloom', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 10, head: -16, ra: [60, 0, -38], la: [60, 0, 38] },
			{ t: 0.4, e: 'sine', lean: 11, head: -18, ra: [56, 0, -40], la: [56, 0, 40] },
			{ t: 0.65, e: 'back', lean: 8, head: 4, ra: [92, -20, -12], la: [92, 20, 12], rl: [-6, 0, 0], ll: [12, 0, 0] },
			{ t: 1, e: 'sine', lean: 7, head: 3, ra: [88, -18, -10], la: [88, 18, 10], rl: [-5, 0, 0], ll: [10, 0, 0] },
		] },
		// eternal spring: arms circle up from the sides, meet high, then open into the light
		nature_spring: { fx: [[0.4, 'growth', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'sine', lean: -4, head: 10, ra: [20, 0, 85], la: [20, 0, -85] },
			{ t: 0.5, e: 'sine', lean: -10, lift: 1.5, head: 28, ra: [176, 0, -6], la: [176, 0, 6] },
			{ t: 0.7, e: 'back', lean: -8, lift: 1.5, head: 24, ra: [140, 0, 45], la: [140, 0, -45] },
			{ t: 1, e: 'sine', lean: -7, lift: 1.3, head: 22, ra: [136, 0, 42], la: [136, 0, -42] },
		] },
	},

	blood: {
		// bat swarm: arms flung forward, then swept back like wings as the bats burst out
		blood_bats: { fx: [[0.1, 'mist', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.2, e: 'out', lean: 14, lift: -1.5, head: -6, ra: [100, 0, -15], la: [100, 0, 15] },
			{ t: 0.42, e: 'back', lean: -10, lift: 1, head: 18, ra: [-35, 0, 55], la: [-35, 0, -55], rl: [-8, 0, 3], ll: [6, 0, -3] },
			{ t: 1, e: 'sine', lean: -8, lift: 0.8, head: 14, ra: [-30, 0, 50], la: [-30, 0, -50], rl: [-6, 0, 3], ll: [4, 0, -3] },
		] },
		// blood drain: a clawed hand reaching for the foe, the other drawn to the chest, leaning in
		blood_drain: { fx: [[0.35, 'drops', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'back', yaw: -10, lean: 14, lift: -1, head: -4, ra: [98, -25, -4], la: [60, 0, 40], rl: [-12, 8, 3], ll: [20, 8, -3] },
			{ t: 1, e: 'sine', yaw: -8, lean: 12, lift: -0.8, head: -3, ra: [94, -22, -2], la: [58, 0, 38], rl: [-10, 6, 3], ll: [18, 6, -3] },
		] },
		// blood moon: both arms raised to the sky, head thrown back, rising on the toes
		blood_moon: { fx: [[0.55, 'blood', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.28, e: 'out', lean: 10, lift: -1.5, head: -14, ra: [40, 0, -20], la: [40, 0, 20] },
			{ t: 0.55, e: 'back', lean: -14, lift: 1.5, head: 40, ra: [165, 0, 22], la: [165, 0, -22] },
			{ t: 1, e: 'sine', lean: -12, lift: 1.4, head: 36, ra: [160, 0, 20], la: [160, 0, -20] },
		] },
		// blood chains: hands thrust at the ground ahead, then yanked back to the hips
		blood_chains: { fx: [[0.35, 'drops', 'hands'], [0.6, 'blood', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.32, e: 'back', lean: 22, lift: -2, head: -12, ra: [62, 0, -6], la: [62, 0, 6], rl: [-12, 0, 3], ll: [26, 0, -3] },
			{ t: 0.55, e: 'cubic', lean: -10, lift: 0, head: 10, ra: [-35, 0, 18], la: [-35, 0, -18], rl: [8, 0, 3], ll: [10, 0, -3] },
			{ t: 1, e: 'sine', lean: -8, head: 8, ra: [-30, 0, 16], la: [-30, 0, -16], rl: [6, 0, 3], ll: [8, 0, -3] },
		] },
		// night cloak: arms crossed over the chest as the cloak closes, curled slightly
		blood_cloak: { fx: [[0.35, 'mist', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.2, e: 'out', lean: -4, head: 6, ra: [40, 0, 60], la: [40, 0, -60] },
			{ t: 0.45, e: 'back', lean: 12, lift: -1.5, head: -14, ra: [82, 0, -48], la: [82, 0, 48] },
			{ t: 1, e: 'sine', lean: 11, lift: -1.4, head: -12, ra: [80, 0, -46], la: [80, 0, 46] },
		] },
		// vampire lord: curled, then arms flung wide and high as the wings unfold, rising
		blood_lord: { fx: [[0.45, 'mist', 'hands'], [0.5, 'blood', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 24, lift: -3.5, head: -24, ra: [70, 0, -50], la: [70, 0, 50], rl: [18, 0, 2], ll: [-6, 0, -2] },
			{ t: 0.5, e: 'back', lean: -16, lift: 4, head: 32, ra: [120, 0, 80], la: [120, 0, -80], rl: [-10, 0, 6], ll: [-4, 0, -6] },
			{ t: 1, e: 'sine', lean: -13, lift: 4.5, head: 28, ra: [115, 0, 76], la: [115, 0, -76], rl: [-8, 0, 5], ll: [-3, 0, -5] },
		] },
		// servants of the night: palms raised, then beckoning forward, calling the shadows out
		blood_servants: { fx: [[0.45, 'mist', 'hands']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: -6, head: 14, ra: [120, 30, 30], la: [120, -30, -30] },
			{ t: 0.55, e: 'back', lean: 10, head: -2, ra: [70, 30, 20], la: [70, -30, -20], rl: [-8, 0, 3], ll: [14, 0, -3] },
			{ t: 1, e: 'sine', lean: 8, head: 0, ra: [66, 28, 18], la: [66, -28, -18], rl: [-6, 0, 3], ll: [12, 0, -3] },
		] },
		// blood rain: the right fist raised high and opened, the other hand low, head up to the storm
		blood_rain: { fx: [[0.5, 'drops', 'right_arm']], keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 8, lift: -1.5, head: -10, ra: [50, 0, -15], la: [10, 0, -20] },
			{ t: 0.5, e: 'back', lean: -12, lift: 1.5, head: 34, ra: [175, 0, 10], la: [-20, 0, -30], rl: [-4, 0, 3], ll: [6, 0, -3] },
			{ t: 1, e: 'sine', lean: -10, lift: 1.3, head: 30, ra: [170, 0, 10], la: [-16, 0, -28], rl: [-3, 0, 3], ll: [5, 0, -3] },
		] },
	},

	casting: {
		// the generic poses every skill without its own clip falls back to
		channel: { keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'back', lean: 8, lift: -1, head: -2, ra: [88, -15, -10], la: [88, 15, 10], rl: [-8, 0, 3], ll: [14, 0, -3] },
			{ t: 1, e: 'sine', lean: 7, lift: -0.9, head: -2, ra: [86, -14, -9], la: [86, 14, 9], rl: [-7, 0, 3], ll: [12, 0, -3] },
		] },
		charge: { keys: [
			{ t: 0, ...N },
			{ t: 0.35, e: 'out', lean: 10, lift: -1.5, head: -8, ra: [70, 0, -34], la: [70, 0, 34], rl: [-6, 0, 6], ll: [10, 0, -6] },
			{ t: 1, e: 'sine', lean: 9, lift: -1.4, head: -6, ra: [66, 0, -32], la: [66, 0, 32], rl: [-5, 0, 6], ll: [8, 0, -6] },
		] },
		leap: { keys: [
			{ t: 0, ...N },
			{ t: 0.25, e: 'out', lean: 20, lift: -4, head: -8, ra: [-45, 0, 12], la: [-45, 0, -12], rl: [26, 0, 3], ll: [26, 0, -3] },
			{ t: 0.45, e: 'cubic', lean: -6, lift: 4, head: 20, ra: [165, 0, 14], la: [165, 0, -14], rl: [-16, 0, 2], ll: [6, 0, -2] },
			{ t: 1, e: 'sine', lean: -4, lift: 3.5, head: 16, ra: [160, 0, 12], la: [160, 0, -12], rl: [-12, 0, 2], ll: [4, 0, -2] },
		] },
		pull: { keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'back', lean: 16, head: -4, ra: [95, 0, -6], la: [95, 0, 6], rl: [-10, 0, 3], ll: [20, 0, -3] },
			{ t: 0.55, e: 'cubic', lean: -10, head: 8, ra: [-25, 0, 20], la: [-25, 0, -20], rl: [10, 0, 3], ll: [6, 0, -3] },
			{ t: 1, e: 'sine', lean: -8, head: 6, ra: [-22, 0, 18], la: [-22, 0, -18], rl: [8, 0, 3], ll: [5, 0, -3] },
		] },
		push: { keys: [
			{ t: 0, ...N },
			{ t: 0.25, e: 'out', lean: -6, head: 4, ra: [60, 0, -30], la: [60, 0, 30] },
			{ t: 0.45, e: 'back', lean: 14, lift: -1, head: -2, ra: [92, -10, -4], la: [92, 10, 4], rl: [-12, 0, 3], ll: [22, 0, -3] },
			{ t: 1, e: 'sine', lean: 12, lift: -0.8, head: -2, ra: [90, -10, -4], la: [90, 10, 4], rl: [-10, 0, 3], ll: [20, 0, -3] },
		] },
		raise: { keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 10, lift: -1.5, head: -10, ra: [30, 0, -14], la: [30, 0, 14] },
			{ t: 0.55, e: 'back', lean: -10, lift: 1.5, head: 28, ra: [160, 0, 24], la: [160, 0, -24] },
			{ t: 1, e: 'sine', lean: -8, lift: 1.3, head: 24, ra: [155, 0, 22], la: [155, 0, -22] },
		] },
		self: { keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: 10, head: -14, ra: [65, 0, -42], la: [65, 0, 42] },
			{ t: 0.55, e: 'back', lean: -8, lift: 1, head: 16, ra: [40, 0, 70], la: [40, 0, -70] },
			{ t: 1, e: 'sine', lean: -6, lift: 0.8, head: 12, ra: [36, 0, 66], la: [36, 0, -66] },
		] },
		slam: { keys: [
			{ t: 0, ...N },
			{ t: 0.3, e: 'out', lean: -12, lift: 1.5, head: 18, ra: [170, 0, -10], la: [170, 0, 10] },
			{ t: 0.45, e: 'in', lean: 30, lift: -4.5, head: -12, ra: [38, 0, -6], la: [38, 0, 6], rl: [-22, 0, 6], ll: [30, 0, -6] },
			{ t: 0.53, e: 'out', lean: 26, lift: -4, head: -8, ra: [46, 0, -6], la: [46, 0, 6] },
			{ t: 1, e: 'sine', lean: 27, lift: -4.2, head: -10, ra: [42, 0, -6], la: [42, 0, 6] },
		] },
		sweep: { keys: [
			{ t: 0, ...N },
			{ t: 0.28, e: 'out', yaw: -40, lean: 4, head: 10, ra: [60, 0, 70], la: [20, 0, -20], rl: [-8, 30, 3], ll: [16, 30, -3] },
			{ t: 0.5, e: 'cubic', yaw: 40, lean: 10, head: -6, ra: [80, 0, -50], la: [-20, 0, -30], rl: [-8, -30, 3], ll: [16, -30, -3] },
			{ t: 1, e: 'sine', yaw: 34, lean: 8, head: -4, ra: [76, 0, -46], la: [-16, 0, -28], rl: [-6, -26, 3], ll: [14, -26, -3] },
		] },
		thrust: { keys: [
			{ t: 0, ...N },
			{ t: 0.25, e: 'out', yaw: -16, lean: -4, ra: [-20, 0, 20], la: [50, 0, -10] },
			{ t: 0.42, e: 'back', yaw: 14, lean: 14, lift: -1, ra: [96, 0, 0], la: [-25, 0, -16], rl: [-12, 0, 3], ll: [22, 0, -3] },
			{ t: 1, e: 'sine', yaw: 12, lean: 12, lift: -0.8, ra: [92, 0, 2], la: [-20, 0, -14], rl: [-10, 0, 3], ll: [20, 0, -3] },
		] },
		// charging a path's resource: a slow breathing loop, each path with its own stance
		charge_earth: { len: 2, loop: true, keys: chargeLoop({ lean: 14, lift: -3, head: -6, ra: [20, 0, 18], la: [20, 0, -18], rl: [-10, 0, 14], ll: [14, 0, -14] }) },
		charge_blood: { len: 2, loop: true, keys: chargeLoop({ lean: 10, lift: -1, head: -10, ra: [75, -30, -20], la: [75, 30, 20], rl: [-6, 0, 4], ll: [10, 0, -4] }) },
		charge_necro: { len: 2, loop: true, keys: chargeLoop({ lean: -4, head: 8, ra: [150, 0, 10], la: [40, 0, -30], rl: [-4, 0, 3], ll: [6, 0, -3] }) },
		charge_water: { len: 2, loop: true, keys: chargeLoop({ lean: 4, head: 0, ra: [70, 0, 40], la: [70, 0, -40], rl: [-4, 0, 4], ll: [8, 0, -4] }) },
		charge_time: { len: 2, loop: true, keys: chargeLoop({ lean: 2, head: -4, ra: [80, 0, -35], la: [80, 0, 35], rl: [0, 0, 3], ll: [0, 0, -3] }) },
		// bone: a fighter's crouch on bent knees (the rig's shins): in the world the thighs 50 degrees forward and the shins 25
		// back from upright; the body leans 28 forward about the hips, so relative to it the thighs are at 50 + 28 = 78 and the
		// knees bend -75; the hips drop 12 - 6 cos 50 - 6 cos 25 = 2.7 px so the feet stay on the ground (steady: no bob).
		// Head up, both hands clawed out wide and low, elbows a little bent
		charge_bone: { len: 2, loop: true,
			keys: chargeLoop({ steady: true, lean: 28, lift: -2.7, head: 22, ra: [46, 0, 34], la: [46, 0, -34], rl: [78, 0, 7], ll: [78, 0, -7], kr: -75, kl: -75, er: 30, el: 30 }) },
		charge_light: { len: 2, loop: true, keys: chargeLoop({ lean: -8, lift: 0.5, head: 20, ra: [120, 30, 30], la: [120, -30, -30], rl: [0, 0, 4], ll: [0, 0, -4] }) },
		charge_nature: { len: 2, loop: true, keys: chargeLoop({ lean: 16, lift: -2, head: -12, ra: [35, 0, 22], la: [35, 0, -22], rl: [-8, 0, 6], ll: [12, 0, -6] }) },
		rest: { raw: { loop: false, animation_length: 2.0, bones: {} } },
	},
};

/** A 2 s breathing loop around a stance: settle in, breathe up, back down to where it started. */
function chargeLoop(st) {
	const at = (t, k) => ({ t, ...N, ...st, lift: (st.lift || 0) + (st.steady ? 0 : k * 0.6), head: (st.head || 0) + k * 2,
		ra: [st.ra[0] + k * 4, st.ra[1], st.ra[2] + k * 3], la: [st.la[0] + k * 4, st.la[1], st.la[2] - k * 3] });
	return [at(0, 0), { ...at(1, 1), e: 'sine' }, { ...at(2, 0), e: 'sine' }];
}

const dir = phi => V(-Math.sin(phi * D), 0, -Math.cos(phi * D));
const shaft = p => dir(p.phi).multiplyScalar(Math.cos(p.theta * D)).add(V(0, Math.sin(p.theta * D), 0)).normalize();

function prepare(keys) {
	let prev = null, last = null;
	for (const k of keys) {
		if (last) for (const f of Object.keys(last)) if (k[f] === undefined && f !== 'face' && f !== 't' && f !== 'e') k[f] = last[f];
		if (k.face && k.phi !== undefined) {
			const s = shaft(k), tg = dir(k.phi + 90), n = s.clone().cross(tg).normalize(), h = V(...k.face);
			k.psi = Math.atan2(h.dot(n), h.dot(tg)) / D;
			if (prev !== null) while (Math.abs(k.psi - prev) > 180) k.psi += k.psi > prev ? -360 : 360;
		}
		prev = k.psi ?? null;
		last = k;
	}
	return keys;
}

function sample(keys, t) {
	let k = 0;
	while (k < keys.length - 2 && t > keys[k + 1].t) k++;
	const a = keys[k], b = keys[k + 1] || a;
	const u = b === a ? 0 : EASE[b.e || 'sine'](Math.min(1, Math.max(0, (t - a.t) / (b.t - a.t))));
	const out = {};
	for (const f of Object.keys(a)) {
		if (f === 'face' || f === 't' || f === 'e') continue;
		const x = a[f], y = b[f] ?? x;
		out[f] = Array.isArray(x) ? x.map((v, i) => v + (y[i] - v) * u) : typeof x === 'number' ? x + (y - x) * u : x;
	}
	return out;
}


/** A particle keyframe in the Blockbench clip (exported as "particle_effects", played by the client's rig animator). */
function fxKey(anim, t, effect, locator) {
	let ea = anim.animators.effects;
	if (!ea) { ea = new EffectAnimator(anim); anim.animators.effects = ea; }
	ea.addKeyframe({ channel: 'particle', time: t, data_points: [{ effect, locator, script: '' }] });
}

const eul = m => { const e = new THREE.Euler().setFromRotationMatrix(m, 'ZYX'); return [e.x / D, e.y / D, e.z / D]; };

/** Bone angles for one pose (Blockbench degrees). */
function solve(p, hammer) {
	const out = { body: [-p.lean, p.yaw, p.roll], lift: p.lift, head: p.head, rl: p.rl, ll: p.ll, ra: p.ra, la: p.la, kr: p.kr || 0, kl: p.kl || 0, er: p.er || 0, el: p.el || 0 };
	if (!hammer) return out;
	const s = shaft(p), tg = dir(p.phi + 90), n = s.clone().cross(tg).normalize();
	const f = tg.clone().multiplyScalar(Math.cos(p.psi * D)).add(n.clone().multiplyScalar(Math.sin(p.psi * D))).normalize();
	const ham = new THREE.Matrix4().makeBasis(f, s, f.clone().cross(s).normalize());
	let R = V(...p.grip), L;
	for (let i = 0; i < 80; i++) {
		R = R.sub(SH_R).normalize().multiplyScalar(REACH).add(SH_R);
		L = R.clone().addScaledVector(s, GAP);
		L = L.sub(SH_L).normalize().multiplyScalar(REACH).add(SH_L);
		R = L.clone().addScaledVector(s, -GAP);
	}
	if (p.lh < 0.5) R = V(...p.grip);
	R = R.sub(SH_R).normalize().multiplyScalar(REACH).add(SH_R);
	L = R.clone().addScaledVector(s, GAP);
	const qR = new THREE.Quaternion().setFromUnitVectors(HAND_R.clone().normalize(), R.clone().sub(SH_R).normalize());
	const qL = new THREE.Quaternion().setFromUnitVectors(HAND_L.clone().normalize(), L.clone().sub(SH_L).normalize());
	if (p.lh < 1) qL.copy(new THREE.Quaternion().setFromEuler(new THREE.Euler(p.lfree[0] * D, p.lfree[1] * D, p.lfree[2] * D, 'ZYX')).slerp(qL, Math.max(0, p.lh)));
	const mR = new THREE.Matrix4().makeRotationFromQuaternion(qR);
	out.ra = eul(mR);
	out.la = eul(new THREE.Matrix4().makeRotationFromQuaternion(qL));
	out.item = mR.clone().transpose().multiply(ham);
	return out;
}

const S = new THREE.Matrix4().makeScale(-1, -1, 1);
const Q = new THREE.Matrix4().makeRotationX(-Math.PI / 2).multiply(new THREE.Matrix4().makeRotationY(Math.PI));
const Qi = Q.clone().invert();
function toPalItem(m) {
	const P = Qi.clone().multiply(S.clone().multiply(m).multiply(S)).multiply(Q);
	const e = new THREE.Euler().setFromRotationMatrix(P, 'ZYX');
	return [-e.x / D, -e.z / D, -e.y / D];
}

const r3 = v => v.map(n => typeof n === 'number' ? Math.round(n * 1000) / 1000 : n);
const group = name => Group.all.find(g => g.name === name);
const BONE = { body: 'body', ra: 'right_arm', la: 'left_arm', rl: 'right_leg', ll: 'left_leg', head: 'head' };

const done = {};
for (const [file, clips] of Object.entries(FILES)) {
	if (typeof POSE_ONLY !== 'undefined' && !POSE_ONLY.includes(file)) continue;
	const pal = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(clips)) {
		if (clip.raw) { if (typeof RIG_EXPORT === 'undefined') pal.animations[name] = clip.raw; continue; }
		prepare(clip.keys);
		const len = clip.len || 1;
		Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
		const anim = new Animation({ name, length: len, loop: clip.loop ? 'loop' : 'once', snapping: FPS }).add(false);
		const bones = { body: { rotation: {}, position: {} }, right_arm: { rotation: {} }, left_arm: { rotation: {} },
			right_leg: { rotation: {} }, left_leg: { rotation: {} }, head: { rotation: {} } };
		if (clip.hammer) bones.right_item = { rotation: {} };
		const frames = Math.round(len * FPS);
		const joints = clip.keys.some(k => k.kr || k.kl || k.er || k.el);
		for (let fr = 0; fr <= frames; fr++) {
			const t = fr / FPS, key = Number.isInteger(t) ? t.toFixed(1) : String(+t.toFixed(4));
			const s = solve(sample(clip.keys, t), clip.hammer);
			const put = (bone, v, pv) => {
				anim.getBoneAnimator(group(bone)).addKeyframe({ channel: 'rotation', time: t, interpolation: 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
				bones[bone].rotation[key] = { vector: r3(pv), easing: 'linear' };
			};
			for (const k of ['body', 'ra', 'la', 'rl', 'll']) put(BONE[k], s[k], [-s[k][0], -s[k][1], s[k][2]]);
			put('head', [s.head, 0, 0], [-s.head, 'pal.disabled', 'pal.disabled']);
			if (clip.hammer) put('right_item', eul(s.item), toPalItem(s.item));
			if (joints) for (const [k, bn] of [['kr', 'right_shin'], ['kl', 'left_shin'], ['er', 'right_forearm'], ['el', 'left_forearm']]) {
				const g = group(bn);
				if (g) anim.getBoneAnimator(g).addKeyframe({ channel: 'rotation', time: t, interpolation: 'linear', data_points: [{ x: s[k], y: 0, z: 0 }] });
			}
			anim.getBoneAnimator(group('body')).addKeyframe({ channel: 'position', time: t, interpolation: 'linear', data_points: [{ x: 0, y: s.lift, z: 0 }] });
			bones.body.position[key] = { vector: r3([0, s.lift, 0]), easing: 'linear' };
		}
		const out = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: len, bones };
		if (clip.fx) for (const [ft, effect, locator] of clip.fx) fxKey(anim, ft, effect, locator);
		if (clip.fx) out.particle_effects = Object.fromEntries(clip.fx.map(([t, effect, locator]) => [t.toFixed(2), { effect, locator }]));
		pal.animations[name] = out;
	}
	if (typeof RIG_EXPORT === 'undefined') Blockbench.writeFile(ROOT + file + '.json', { content: JSON.stringify(pal, null, 1) });
	done[file] = Object.keys(pal.animations);
}
return done;
