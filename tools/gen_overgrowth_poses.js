// Skeletal overgrowth (bone_armor): the clips, keyed in Blockbench. Run through the Blockbench MCP eval_code (Blockbench.read
// this file) with the tab "bone_overgrowth_anim" open (tools/gen_overgrowth.js 'anim': the player rig with the growth hung
// into its bones). OVG_EXPORT unset: keys the clips; set: writes animations/bone_overgrowth.animation.json.
//
// One file serves both: the player rig plays a clip's body bones (PlayerRig, clips ovg_*), the growth model plays the same
// clip at the same time for its g_* bones (client render/OvergrowthRenderer). The growth's rest pose is the full monster,
// so only ovg_mutate (it grows) and ovg_shed (it breaks away) key the g_* bones.
//   ovg_cast     the caster (1 s, stretched to the cast pose): the claw reaches out, clenches and twists the bone into growing
//   ovg_mutate   the victim, 4 s = BoneOvergrowthEntity.FORMED: activation 0-0.7, growth 0.7-1.7, mutation 1.7-2.9, roar 2.9-4
//   ovg_idle     overgrown, standing (loop 3 s): hunched and heavy, breathing hard, a twitch of the head
//   ovg_walk     overgrown, walking (loop 1.2 s): heavy stomping steps, the body rolling over each foot
//   ovg_attack / ovg_attack2   overgrown blows (0.7 s): an overhead rake of the right claw / a hammer of the left fist
//   ovg_shed     1.5 s = BoneOvergrowthEntity.SHED: the bone cracks and falls away piece by piece, the body staggers free
//
// Angles in degrees, as in gen_rip_poses.js: body x = lean back+, y = turn left+, z = roll; head x = look up+. Limbs are
// written the way a body bends (arms/legs x = swing back+, z = out to the side; forearms x = elbow bend-; shins x = knee
// bend+) and flipped to Blockbench's sign on keying; legs are given as seen in the world (the body's lean is taken off).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const C = 'catmullrom', L = 'linear';
const BONES = ['body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const LIMB = ['right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const N = { body: [0, 0, 0], lift: 0, head: [0, 0, 0], right_arm: [0, 0, 5], right_forearm: [0, 0, 0], left_arm: [0, 0, -5], left_forearm: [0, 0, 0],
	right_leg: [0, 0, 0], right_shin: [0, 0, 0], left_leg: [0, 0, 0], left_shin: [0, 0, 0] };
const P = o => Object.assign({}, N, o);
const W = (base, o) => Object.assign({}, base, o);

// the monster's stance: hunched forward, wide on bent legs, the heavy arms hanging out from the body
const HUNCH = P({ body: [-14, 0, 0], lift: -1.6, head: [12, 0, 0], right_arm: [-12, 0, 24], right_forearm: [-26, 0, 0], left_arm: [-8, 0, -20], left_forearm: [-32, 0, 0],
	right_leg: [-10, 0, 9], right_shin: [22, 0, 0], left_leg: [8, 0, -9], left_shin: [16, 0, 0] });

const CLIPS = {
	ovg_cast: { len: 1.0, keys: [
		[0, P({})],
		// the claw thrusts out at the foe
		[0.22, P({ body: [-10, -10, 0], lift: -0.6, head: [4, 8, 0], right_arm: [-88, 4, 6], right_forearm: [-6, 0, 0], left_arm: [20, 0, -16], left_forearm: [-30, 0, 0],
			right_leg: [12, 0, 2], left_leg: [-16, 0, -2], left_shin: [14, 0, 0] })],
		// the fingers clench, the hand twists as if wringing the bones, drawn up a little
		[0.5, P({ body: [-6, -14, 4], lift: -1, head: [8, 10, 0], right_arm: [-100, 10, 14], right_forearm: [-34, 30, 0], left_arm: [26, 0, -20], left_forearm: [-40, 0, 0],
			right_leg: [10, 0, 3], right_shin: [8, 0, 0], left_leg: [-16, 0, -3], left_shin: [18, 0, 0] })],
		[0.62, P({ body: [-4, -16, 6], lift: -1.1, head: [10, 12, 0], right_arm: [-112, 12, 16], right_forearm: [-48, 50, 0], left_arm: [26, 0, -22], left_forearm: [-42, 0, 0],
			right_leg: [10, 0, 3], right_shin: [10, 0, 0], left_leg: [-16, 0, -3], left_shin: [20, 0, 0] })],
		[1.0, P({ body: [-4, -12, 4], lift: -0.9, head: [8, 10, 0], right_arm: [-106, 10, 14], right_forearm: [-44, 46, 0], left_arm: [22, 0, -20], left_forearm: [-38, 0, 0],
			right_leg: [10, 0, 3], right_shin: [8, 0, 0], left_leg: [-14, 0, -3], left_shin: [18, 0, 0] })],
	] },
	ovg_mutate: { len: 4.0, keys: [
		[0, P({})],
		// activation: seized; twitches, the posture going wrong
		[0.08, P({ body: [6, 8, -6], lift: 0.4, head: [18, -24, 10], right_arm: [14, 0, 30], right_forearm: [-40, 0, 0], left_arm: [-10, 0, -12], left_forearm: [-12, 0, 0] })],
		[0.2, P({ body: [-4, -6, 5], lift: -0.4, head: [-10, 18, -14], right_arm: [-8, 0, 14], right_forearm: [-18, 0, 0], left_arm: [16, 0, -34], left_forearm: [-48, 0, 0],
			right_shin: [10, 0, 0] })],
		[0.3, P({ body: [8, 4, -8], lift: 0.2, head: [24, -8, 18], right_arm: [24, 0, 40], right_forearm: [-60, 0, 0], left_arm: [-4, 0, -24], left_forearm: [-20, 0, 0],
			left_shin: [12, 0, 0] })],
		[0.42, P({ body: [-10, -10, 10], lift: -1, head: [-18, 26, -20], right_arm: [-20, 0, 18], right_forearm: [-30, 0, 0], left_arm: [30, 0, -40], left_forearm: [-70, 0, 0],
			right_leg: [-6, 0, 4], right_shin: [24, 0, 0], left_leg: [4, 0, -4], left_shin: [8, 0, 0] })],
		[0.55, P({ body: [12, 6, -4], lift: 0.4, head: [34, -10, 6], right_arm: [36, 0, 48], right_forearm: [-50, 0, 0], left_arm: [34, 0, -48], left_forearm: [-50, 0, 0] })],
		// growth: it doubles over as the spine swells, the back heaving up
		[0.75, P({ body: [-22, 4, 4], lift: -1.6, head: [-8, 6, 0], right_arm: [-20, 0, 26], right_forearm: [-50, 0, 0], left_arm: [-24, 0, -22], left_forearm: [-56, 0, 0],
			right_leg: [-8, 0, 6], right_shin: [26, 0, 0], left_leg: [6, 0, -6], left_shin: [20, 0, 0] })],
		[1.0, P({ body: [-34, -4, -6], lift: -2.6, head: [6, -10, 0], right_arm: [-34, 0, 30], right_forearm: [-70, 0, 0], left_arm: [-30, 0, -26], left_forearm: [-74, 0, 0],
			right_leg: [-14, 0, 8], right_shin: [36, 0, 0], left_leg: [6, 0, -8], left_shin: [30, 0, 0] })],
		[1.12, P({ body: [-28, 6, 6], lift: -2.2, head: [16, 12, 0], right_arm: [-26, 0, 34], right_forearm: [-64, 0, 0], left_arm: [-24, 0, -30], left_forearm: [-70, 0, 0],
			right_leg: [-14, 0, 8], right_shin: [34, 0, 0], left_leg: [6, 0, -8], left_shin: [28, 0, 0] })],
		[1.4, P({ body: [-38, 0, 0], lift: -3, head: [4, 0, 0], right_arm: [-40, 0, 32], right_forearm: [-80, 0, 0], left_arm: [-36, 0, -28], left_forearm: [-80, 0, 0],
			right_leg: [-16, 0, 9], right_shin: [40, 0, 0], left_leg: [6, 0, -9], left_shin: [34, 0, 0] })],
		// mutation: convulsing as the spikes tear out, arms bent and clawing
		[1.7, P({ body: [-30, -8, 8], lift: -2.6, head: [22, -14, 0], right_arm: [-10, 0, 44], right_forearm: [-90, 0, 0], left_arm: [-14, 0, -40], left_forearm: [-86, 0, 0],
			right_leg: [-16, 0, 10], right_shin: [38, 0, 0], left_leg: [8, 0, -10], left_shin: [32, 0, 0] })],
		[1.9, P({ body: [-40, 6, -6], lift: -3.2, head: [-6, 10, 0], right_arm: [-44, 0, 28], right_forearm: [-70, 0, 0], left_arm: [-40, 0, -34], left_forearm: [-76, 0, 0],
			right_leg: [-16, 0, 10], right_shin: [44, 0, 0], left_leg: [8, 0, -10], left_shin: [36, 0, 0] })],
		[2.15, P({ body: [-26, -6, 6], lift: -2.4, head: [26, -8, 6], right_arm: [-4, 0, 50], right_forearm: [-96, 0, 0], left_arm: [-10, 0, -46], left_forearm: [-92, 0, 0],
			right_leg: [-16, 0, 10], right_shin: [38, 0, 0], left_leg: [8, 0, -10], left_shin: [32, 0, 0] })],
		[2.4, P({ body: [-36, 4, -4], lift: -3, head: [0, 6, 0], right_arm: [-36, 0, 34], right_forearm: [-80, 0, 0], left_arm: [-34, 0, -32], left_forearm: [-82, 0, 0],
			right_leg: [-16, 0, 10], right_shin: [42, 0, 0], left_leg: [8, 0, -10], left_shin: [36, 0, 0] })],
		[2.7, P({ body: [-30, -2, 2], lift: -2.8, head: [10, -4, 0], right_arm: [-24, 0, 40], right_forearm: [-86, 0, 0], left_arm: [-22, 0, -38], left_forearm: [-86, 0, 0],
			right_leg: [-16, 0, 10], right_shin: [40, 0, 0], left_leg: [8, 0, -10], left_shin: [34, 0, 0] })],
		// roar: rears up, chest out, arms flung wide, head thrown back
		[2.95, P({ body: [-40, 0, 0], lift: -3.4, head: [-4, 0, 0], right_arm: [-30, 0, 30], right_forearm: [-70, 0, 0], left_arm: [-30, 0, -30], left_forearm: [-70, 0, 0],
			right_leg: [-16, 0, 10], right_shin: [46, 0, 0], left_leg: [8, 0, -10], left_shin: [40, 0, 0] })],
		[3.15, P({ body: [14, 0, 0], lift: -0.6, head: [34, 0, 0], right_arm: [30, 0, 70], right_forearm: [-40, 0, 0], left_arm: [30, 0, -70], left_forearm: [-40, 0, 0],
			right_leg: [-12, 0, 12], right_shin: [16, 0, 0], left_leg: [8, 0, -12], left_shin: [12, 0, 0] })],
		[3.5, P({ body: [16, 0, 0], lift: -0.8, head: [38, 0, 0], right_arm: [34, 0, 74], right_forearm: [-46, 0, 0], left_arm: [34, 0, -74], left_forearm: [-46, 0, 0],
			right_leg: [-12, 0, 12], right_shin: [18, 0, 0], left_leg: [8, 0, -12], left_shin: [14, 0, 0] })],
		// and drops into its stance with a heavy stomp
		[3.75, W(HUNCH, { lift: -2.2, right_shin: [28, 0, 0], left_shin: [22, 0, 0] })],
		[4.0, HUNCH],
	] },
	ovg_idle: { len: 3.0, loop: true, keys: [
		[0, HUNCH],
		[0.9, W(HUNCH, { body: [-11, 0, 0], lift: -1.3, right_arm: [-10, 0, 27], left_arm: [-6, 0, -23] })],
		[1.6, HUNCH],
		[1.75, W(HUNCH, { head: [16, 16, -8] })],
		[1.95, W(HUNCH, { head: [8, -6, 4] })],
		[2.3, W(HUNCH, { body: [-12, 0, 0], lift: -1.4, right_arm: [-11, 0, 26], left_arm: [-7, 0, -22] })],
		[3.0, HUNCH],
	] },
	ovg_walk: { len: 1.2, loop: true, keys: [
		[0, W(HUNCH, { body: [-16, 6, 6], lift: -2.2, right_leg: [-30, 0, 9], right_shin: [16, 0, 0], left_leg: [22, 0, -9], left_shin: [30, 0, 0], right_arm: [10, 0, 26], left_arm: [-26, 0, -20] })],
		[0.3, W(HUNCH, { body: [-14, 2, 2], lift: -1.0, right_leg: [-6, 0, 9], right_shin: [24, 0, 0], left_leg: [-10, 0, -9], left_shin: [60, 0, 0], right_arm: [0, 0, 25], left_arm: [-10, 0, -21] })],
		[0.6, W(HUNCH, { body: [-16, -6, -6], lift: -2.2, right_leg: [22, 0, 9], right_shin: [30, 0, 0], left_leg: [-30, 0, -9], left_shin: [16, 0, 0], right_arm: [-26, 0, 24], left_arm: [10, 0, -22] })],
		[0.9, W(HUNCH, { body: [-14, -2, -2], lift: -1.0, right_leg: [-10, 0, 9], right_shin: [60, 0, 0], left_leg: [-6, 0, -9], left_shin: [24, 0, 0], right_arm: [-10, 0, 25], left_arm: [0, 0, -21] })],
		[1.2, W(HUNCH, { body: [-16, 6, 6], lift: -2.2, right_leg: [-30, 0, 9], right_shin: [16, 0, 0], left_leg: [22, 0, -9], left_shin: [30, 0, 0], right_arm: [10, 0, 26], left_arm: [-26, 0, -20] })],
	] },
	ovg_attack: { len: 0.7, keys: [
		[0, HUNCH],
		// the right claw drawn up and back over the shoulder, the body twisted away
		[0.22, W(HUNCH, { body: [-4, 26, 4], lift: -1.2, head: [10, -16, 0], right_arm: [-160, 0, 30], right_forearm: [-40, 0, 0], left_arm: [-30, 0, -26], left_forearm: [-50, 0, 0] })],
		// the rake: down and across in one heavy blow
		[0.34, W(HUNCH, { body: [-30, -24, -6], lift: -2.6, head: [16, 14, 0], right_arm: [-40, 0, -10], right_forearm: [-10, 0, 0], left_arm: [10, 0, -30], left_forearm: [-30, 0, 0],
			right_leg: [-24, 0, 9], right_shin: [30, 0, 0] })],
		[0.48, W(HUNCH, { body: [-32, -28, -6], lift: -2.8, head: [18, 16, 0], right_arm: [-12, 0, -16], right_forearm: [-14, 0, 0], left_arm: [14, 0, -30], left_forearm: [-30, 0, 0],
			right_leg: [-24, 0, 9], right_shin: [32, 0, 0] })],
		[0.7, HUNCH],
	] },
	ovg_attack2: { len: 0.7, keys: [
		[0, HUNCH],
		// the club fist raised high
		[0.24, W(HUNCH, { body: [2, -18, -4], lift: -1, head: [14, 14, 0], left_arm: [-170, 0, -10], left_forearm: [-50, 0, 0], right_arm: [-20, 0, 30], right_forearm: [-40, 0, 0] })],
		// brought down like a hammer
		[0.36, W(HUNCH, { body: [-34, 10, 0], lift: -3, head: [20, -6, 0], left_arm: [-70, 0, -8], left_forearm: [-6, 0, 0], right_arm: [-10, 0, 30], right_forearm: [-30, 0, 0],
			left_leg: [-20, 0, -9], left_shin: [30, 0, 0] })],
		[0.5, W(HUNCH, { body: [-36, 12, 0], lift: -3.2, head: [22, -8, 0], left_arm: [-58, 0, -8], left_forearm: [-8, 0, 0], right_arm: [-8, 0, 30], right_forearm: [-30, 0, 0],
			left_leg: [-20, 0, -9], left_shin: [32, 0, 0] })],
		[0.7, HUNCH],
	] },
	ovg_shed: { len: 1.5, keys: [
		[0, HUNCH],
		// the bone cracks: a shudder; it falls away and the body staggers out of it, upright again
		[0.12, W(HUNCH, { body: [-10, 6, 8], head: [20, -12, 0] })],
		[0.24, W(HUNCH, { body: [-18, -6, -8], head: [0, 14, 0] })],
		[0.5, P({ body: [-20, 0, 0], lift: -2.4, head: [-10, 0, 0], right_arm: [-20, 0, 18], right_forearm: [-30, 0, 0], left_arm: [-20, 0, -18], left_forearm: [-30, 0, 0],
			right_leg: [-10, 0, 6], right_shin: [30, 0, 0], left_leg: [6, 0, -6], left_shin: [26, 0, 0] })],
		[0.9, P({ body: [-6, 0, 2], lift: -0.8, head: [-6, 0, 0], right_arm: [-6, 0, 10], right_forearm: [-14, 0, 0], left_arm: [-4, 0, -10], left_forearm: [-16, 0, 0],
			right_shin: [10, 0, 0], left_shin: [8, 0, 0] })],
		[1.5, P({})],
	] },
};

// growth: [group, start s, length s] in ovg_mutate; the same groups break away in ovg_shed in their own order
const GROW = [
	['g_spine', 0.7, 0.5], ['g_ribs', 0.95, 0.45], ['g_shoulder_r', 1.05, 0.5], ['g_shoulder_l', 1.2, 0.45], ['g_bracer_r', 1.35, 0.35], ['g_bracer_l', 1.45, 0.35],
	['g_back1', 1.7, 0.35], ['g_back2', 1.82, 0.3], ['g_gauntlet_r', 1.8, 0.35], ['g_back3', 1.94, 0.3], ['g_shoulder_r_spikes', 1.95, 0.4], ['g_fist_l', 2.0, 0.35],
	['g_back4', 2.06, 0.28], ['g_shoulder_l_spikes', 2.1, 0.35], ['g_back5', 2.18, 0.26], ['g_claws_r', 2.2, 0.3], ['g_thigh_r', 2.22, 0.3], ['g_thigh_l', 2.3, 0.3],
	['g_back_side', 2.36, 0.28], ['g_shin_r', 2.4, 0.3], ['g_shin_l', 2.48, 0.3], ['g_skull', 2.5, 0.35], ['g_horns', 2.72, 0.3],
];

const group = name => Group.all.find(g => g.name === name);
function key(anim, bone, channel, t, v, interp) {
	const g = group(bone);
	if (!g) throw new Error('no bone ' + bone);
	anim.getBoneAnimator(g).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function keyBody(anim, clip) {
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
/** A growth bursts out: nothing, then out past its size with a jolt, then settles. */
function grow(anim, g, t0, len) {
	const s = (t, k) => key(anim, g, 'scale', t, [k, k, k], L);
	s(0, 0); if (t0 > 0.01) s(t0, 0);
	key(anim, g, 'scale', t0 + len * 0.6, [1.18, 1.18, 1.18], C);
	key(anim, g, 'scale', t0 + len, [1, 1, 1], C);
	key(anim, g, 'scale', 4.0, [1, 1, 1], L);
	// it shudders as it pushes out
	key(anim, g, 'rotation', 0, [0, 0, 0], L);
	key(anim, g, 'rotation', t0 + len * 0.3, [8, -6, 5], L);
	key(anim, g, 'rotation', t0 + len * 0.6, [-5, 4, -4], L);
	key(anim, g, 'rotation', t0 + len, [0, 0, 0], C);
}
/** A growth breaks away: a crack-jolt, then it drops and tumbles off, crumbling to nothing. */
function shed(anim, g, t0, k) {
	const fall = [((k * 37) % 9) - 4, -6 - (k % 3) * 2, ((k * 53) % 9) - 4], spin = [((k * 71) % 120) - 60, ((k * 29) % 90) - 45, ((k * 43) % 140) - 70];
	key(anim, g, 'position', 0, [0, 0, 0], L);
	key(anim, g, 'position', t0, [0, 0, 0], L);
	key(anim, g, 'position', t0 + 0.06, [fall[0] * 0.08, 0.4, fall[2] * 0.08], L);
	key(anim, g, 'position', t0 + 0.5, fall, L);
	key(anim, g, 'rotation', 0, [0, 0, 0], L);
	key(anim, g, 'rotation', t0, [0, 0, 0], L);
	key(anim, g, 'rotation', t0 + 0.5, spin, L);
	key(anim, g, 'scale', 0, [1, 1, 1], L);
	key(anim, g, 'scale', t0 + 0.2, [1, 1, 1], L);
	key(anim, g, 'scale', t0 + 0.5, [0, 0, 0], L);
}

if (typeof OVG_EXPORT === 'undefined') {
	for (const [name, clip] of Object.entries(CLIPS)) {
		Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
		const anim = new Animation({ name, length: clip.len, loop: clip.loop ? 'loop' : 'hold', snapping: 100 }).add(false);
		keyBody(anim, clip);
		if (name === 'ovg_cast') for (const [g] of GROW) key(anim, g, 'scale', 0, [0, 0, 0], L); // the caster grows nothing (preview only)
		if (name === 'ovg_mutate') for (const [g, t0, len] of GROW) grow(anim, g, t0, len);
		if (name === 'ovg_shed') {
			// the outermost break first: spikes, then plates, the skull last
			const order = GROW.slice().reverse();
			order.forEach(([g], k) => shed(anim, g, 0.08 + k * 0.035, k));
		}
	}
	return Animation.all.map(a => a.name + ':' + a.length);
} else {
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [name, clip] of Object.entries(CLIPS)) {
		const a = file.animations[name];
		const bones = Object.assign({}, a.bones);
		if (name === 'ovg_cast') for (const [g] of GROW) delete bones[g];
		out.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones };
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\bone_overgrowth.animation.json', { content: JSON.stringify(out, null, '\t') });
	Blockbench.writeFile(ROOT + 'blockbench\\bone_overgrowth_anim.bbmodel', { content: Codecs.project.compile() });
	Project.saved = true;
	return Object.keys(out.animations);
}
