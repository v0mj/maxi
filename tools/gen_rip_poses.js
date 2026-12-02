// Skeleton rip (bone_storm): the bodies of caster and victim, keyed in Blockbench. Run through the Blockbench MCP eval_code
// (Blockbench.read this file) with the tab "skeleton_rip" open (blockbench/skeleton_rip.bbmodel: the player rig's body as
// the caster, a copy as the victim (bones v_*) 37 px in front facing them, and the rip skeleton as it is torn out).
//
// One Blockbench clip per phase keys both bodies at once, so each phase can be looked at as a whole (rip_phase_*). The
// export writes animations/skeleton_rip.animation.json for the player rig (client/anim/PlayerRig, RipClient): the
// caster's half as rip_*, the victim's half (v_ bones renamed back) as ripv_*. The skeleton's keys are only for the
// preview: in the game the skeleton is a physical ragdoll (paths/bone/Ragdoll), never keyframed.
//
// Angles in degrees. Body x = lean back+, y = turn left+; head x = look up+ (as in Blockbench). Limbs are written the way
// a body bends, and flipped to Blockbench's sign on keying (gen_poses: there +x swings a limb forward): arms/legs x =
// swing back+ (forward-), z = out to the side; forearms x = elbow bend- ; shins x = knee bend+. Legs are given as seen in
// the world: the body's lean is taken off them, so they stay planted while the body leans (not when it lies down).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const C = 'catmullrom', L = 'linear';
const BONES = ['body', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
// neutral: rotation per bone, body position y (lift)
const N = { body: [0, 0, 0], lift: 0, head: [0, 0, 0], right_arm: [0, 0, 5], right_forearm: [0, 0, 0], left_arm: [0, 0, -5], left_forearm: [0, 0, 0],
	right_leg: [0, 0, 0], right_shin: [0, 0, 0], left_leg: [0, 0, 0], left_shin: [0, 0, 0] };
const P = o => Object.assign({}, N, o);

// ---------------------------------------------------------------- the caster
const CASTER = {
	grab: { len: 0.6, keys: [
		[0, P({})],
		// anticipation: the claw draws back, the body coils, eyes on the foe
		[0.1, P({ body: [6, 10, 0], lift: -0.6, head: [10, -6, 0], right_arm: [34, 0, 14], right_forearm: [-48, 0, 0], left_arm: [-14, 0, -16], left_forearm: [-20, 0, 0],
			right_leg: [-6, 0, 2], left_leg: [8, 0, -2], left_shin: [10, 0, 0] })],
		// the claw thrusts out at the foe, a step into it (overshoots a touch, then holds)
		[0.24, P({ body: [-14, -10, 0], lift: -1.1, head: [7, 9, 0], right_arm: [-98, 6, 0], right_forearm: [-4, 0, 0], left_arm: [26, 0, -18], left_forearm: [-30, 0, 0],
			right_leg: [16, 0, 2], left_leg: [-22, 0, -2], left_shin: [18, 0, 0] })],
		[0.34, P({ body: [-12, -8, 0], lift: -1, head: [6, 8, 0], right_arm: [-92, 6, 0], right_forearm: [-8, 0, 0], left_arm: [24, 0, -18], left_forearm: [-30, 0, 0],
			right_leg: [14, 0, 2], left_leg: [-20, 0, -2], left_shin: [16, 0, 0] })],
		[0.6, P({ body: [-10, -6, 0], lift: -1, head: [4, 6, 0], right_arm: [-90, 4, 2], right_forearm: [-14, 0, 0], left_arm: [22, 0, -18], left_forearm: [-32, 0, 0],
			right_leg: [12, 0, 2], left_leg: [-18, 0, -2], left_shin: [14, 0, 0] })],
	] },
	pull: { len: 1.4, keys: [
		[0, P({ body: [-10, -6, 0], lift: -1, head: [4, 6, 0], right_arm: [-90, 4, 2], right_forearm: [-14, 0, 0], left_arm: [22, 0, -18], left_forearm: [-32, 0, 0],
			right_leg: [12, 0, 2], left_leg: [-18, 0, -2], left_shin: [14, 0, 0] })],
		// leaning back into it, knees bent, the arm drawing in with the elbow
		[0.38, P({ body: [4, -4, 0], lift: -1.6, head: [-2, 4, 0], right_arm: [-72, 6, 4], right_forearm: [-30, 0, 0], left_arm: [-20, 0, -26], left_forearm: [-40, 0, 0],
			right_leg: [8, 0, 3], right_shin: [18, 0, 0], left_leg: [-22, 0, -3], left_shin: [26, 0, 0] })],
		// the three tugs: a hard jerk back each time
		[0.42, P({ body: [9, -6, 0], lift: -1.8, head: [-6, 4, 0], right_arm: [-58, 6, 6], right_forearm: [-44, 0, 0], left_arm: [-26, 0, -28], left_forearm: [-42, 0, 0],
			right_leg: [8, 0, 3], right_shin: [20, 0, 0], left_leg: [-22, 0, -3], left_shin: [28, 0, 0] })],
		[0.78, P({ body: [7, -4, 0], lift: -1.9, head: [-4, 4, 0], right_arm: [-56, 6, 6], right_forearm: [-46, 0, 0], left_arm: [-24, 0, -28], left_forearm: [-42, 0, 0],
			right_leg: [6, 0, 3], right_shin: [22, 0, 0], left_leg: [-24, 0, -3], left_shin: [30, 0, 0] })],
		[0.82, P({ body: [13, -7, 0], lift: -2.1, head: [-8, 4, 0], right_arm: [-44, 8, 8], right_forearm: [-60, 0, 0], left_arm: [-30, 0, -30], left_forearm: [-44, 0, 0],
			right_leg: [6, 0, 3], right_shin: [24, 0, 0], left_leg: [-24, 0, -3], left_shin: [32, 0, 0] })],
		[1.13, P({ body: [11, -6, 0], lift: -2.2, head: [-6, 4, 0], right_arm: [-42, 8, 8], right_forearm: [-60, 0, 0], left_arm: [-28, 0, -30], left_forearm: [-44, 0, 0],
			right_leg: [6, 0, 3], right_shin: [25, 0, 0], left_leg: [-24, 0, -3], left_shin: [33, 0, 0] })],
		[1.17, P({ body: [17, -9, 0], lift: -2.4, head: [-10, 4, 0], right_arm: [-28, 10, 10], right_forearm: [-70, 0, 0], left_arm: [-34, 0, -32], left_forearm: [-46, 0, 0],
			right_leg: [5, 0, 3], right_shin: [27, 0, 0], left_leg: [-25, 0, -3], left_shin: [35, 0, 0] })],
		[1.4, P({ body: [15, -8, 0], lift: -2.4, head: [-8, 4, 0], right_arm: [-30, 10, 10], right_forearm: [-68, 0, 0], left_arm: [-32, 0, -32], left_forearm: [-46, 0, 0],
			right_leg: [5, 0, 3], right_shin: [27, 0, 0], left_leg: [-25, 0, -3], left_shin: [35, 0, 0] })],
	] },
	tear: { len: 1.2, keys: [
		[0, P({ body: [15, -8, 0], lift: -2.4, head: [-8, 4, 0], right_arm: [-30, 10, 10], right_forearm: [-68, 0, 0], left_arm: [-32, 0, -32], left_forearm: [-46, 0, 0],
			right_leg: [5, 0, 3], right_shin: [27, 0, 0], left_leg: [-25, 0, -3], left_shin: [35, 0, 0] })],
		// the wrench: the whole body twists, the arm whipped back past the hip, the other thrown forward
		[0.14, P({ body: [10, 30, 0], lift: -2, head: [-4, -18, 0], right_arm: [48, 0, 32], right_forearm: [-10, 0, 0], left_arm: [-62, 0, -22], left_forearm: [-20, 0, 0],
			right_leg: [-6, 0, 4], right_shin: [10, 0, 0], left_leg: [-20, 0, -4], left_shin: [24, 0, 0] })],
		[0.5, P({ body: [4, 22, 0], lift: -1, head: [-2, -14, 0], right_arm: [36, 0, 26], right_forearm: [-16, 0, 0], left_arm: [-34, 0, -20], left_forearm: [-30, 0, 0],
			right_leg: [-4, 0, 3], right_shin: [6, 0, 0], left_leg: [-12, 0, -3], left_shin: [14, 0, 0] })],
		[1.2, P({ body: [2, 14, 0], lift: -0.4, head: [-8, -10, 0], right_arm: [24, 0, 18], right_forearm: [-14, 0, 0], left_arm: [-10, 0, -14], left_forearm: [-24, 0, 0],
			right_leg: [-2, 0, 2], right_shin: [3, 0, 0], left_leg: [-6, 0, -2], left_shin: [6, 0, 0] })],
	] },
	finish: { len: 2.0, keys: [
		[0, P({ body: [2, 14, 0], lift: -0.4, head: [-8, -10, 0], right_arm: [24, 0, 18], right_forearm: [-14, 0, 0], left_arm: [-10, 0, -14], left_forearm: [-24, 0, 0],
			right_leg: [-2, 0, 2], right_shin: [3, 0, 0], left_leg: [-6, 0, -2], left_shin: [6, 0, 0] })],
		// drawn up tall, chest out, turned to the bones at the right, looking down on them; the right hand open, low, out
		[0.7, P({ body: [6, -16, 0], lift: 0.4, head: [-26, -14, 0], right_arm: [-14, -10, 22], right_forearm: [-26, 0, 0], left_arm: [8, 0, -8], left_forearm: [-6, 0, 0],
			right_leg: [-4, 0, 6], left_leg: [4, 0, -4] })],
		[2.0, P({ body: [7, -18, 0], lift: 0.5, head: [-30, -16, 0], right_arm: [-12, -10, 20], right_forearm: [-24, 0, 0], left_arm: [8, 0, -8], left_forearm: [-6, 0, 0],
			right_leg: [-4, 0, 6], left_leg: [4, 0, -4] })],
	] },
};

// ---------------------------------------------------------------- the victim (keyed on the v_ bones, exported as the rig's)
const ARCH = { body: [24, 0, 0], lift: 0.6, head: [34, 0, 0], right_arm: [52, 0, 42], right_forearm: [-24, 0, 0], left_arm: [52, 0, -42], left_forearm: [-24, 0, 0],
	right_leg: [-8, 0, 2], right_shin: [12, 0, 0], left_leg: [-8, 0, -2], left_shin: [12, 0, 0] };
const LIE = { body: [90, 0, 4], lift: -10, head: [12, 0, 0], right_arm: [-12, 0, 66], right_forearm: [-18, 0, 0], left_arm: [8, 0, -58], left_forearm: [-30, 0, 0],
	right_leg: [-6, 0, 10], right_shin: [8, 0, 0], left_leg: [4, 0, -14], left_shin: [20, 0, 0] };
const VICTIM = {
	grab: { len: 0.6, keys: [
		[0, P({})],
		// seized: a jolt up onto the toes, head snapped back, the arms flung up and out
		[0.12, P({ body: [10, 0, 0], lift: 1, head: [26, 0, 0], right_arm: [24, 0, 52], right_forearm: [-34, 0, 0], left_arm: [30, 0, -48], left_forearm: [-30, 0, 0] })],
		[0.6, P({ body: [14, 0, 0], lift: 0.8, head: [26, 0, 0], right_arm: [10, 0, 46], right_forearm: [-26, 0, 0], left_arm: [10, 0, -46], left_forearm: [-26, 0, 0],
			right_leg: [-4, 0, 2], right_shin: [6, 0, 0], left_leg: [-4, 0, -2], left_shin: [6, 0, 0] })],
	] },
	pull: { len: 1.4, keys: [
		[0, P({ body: [14, 0, 0], lift: 0.8, head: [26, 0, 0], right_arm: [10, 0, 46], right_forearm: [-26, 0, 0], left_arm: [10, 0, -46], left_forearm: [-26, 0, 0],
			right_leg: [-4, 0, 2], right_shin: [6, 0, 0], left_leg: [-4, 0, -2], left_shin: [6, 0, 0] })],
		// bent back like a bow as the bones are drawn out of the chest; each tug snaps it further
		[0.38, P(ARCH)],
		[0.42, P(Object.assign({}, ARCH, { body: [32, 0, 0], head: [42, 0, 0], right_arm: [62, 0, 50], left_arm: [62, 0, -50] }))],
		[0.78, P(Object.assign({}, ARCH, { body: [30, 0, 0], head: [40, 0, 0] }))],
		[0.82, P(Object.assign({}, ARCH, { body: [38, 0, 0], lift: 0.4, head: [48, 0, 0], right_arm: [70, 0, 54], left_arm: [70, 0, -54], right_shin: [18, 0, 0], left_shin: [18, 0, 0] }))],
		[1.13, P(Object.assign({}, ARCH, { body: [36, 0, 0], lift: 0.4, head: [46, 0, 0], right_arm: [68, 0, 52], left_arm: [68, 0, -52], right_shin: [18, 0, 0], left_shin: [18, 0, 0] }))],
		[1.17, P(Object.assign({}, ARCH, { body: [44, 0, 0], lift: 0, head: [55, 0, 0], right_arm: [78, 0, 58], left_arm: [78, 0, -58], right_shin: [26, 0, 0], left_shin: [26, 0, 0] }))],
		[1.4, P(Object.assign({}, ARCH, { body: [42, 0, 0], lift: 0, head: [52, 0, 0], right_arm: [76, 0, 56], left_arm: [76, 0, -56], right_shin: [26, 0, 0], left_shin: [26, 0, 0] }))],
	] },
	// the skeleton gone: the knees give, the body folds and drops onto its back, a last small bounce
	tear: { len: 1.2, keys: [
		[0, P(Object.assign({}, ARCH, { body: [42, 0, 0], lift: 0, head: [52, 0, 0], right_arm: [76, 0, 56], left_arm: [76, 0, -56], right_shin: [26, 0, 0], left_shin: [26, 0, 0] }))],
		[0.08, P({ body: [-14, 0, 0], lift: -1, head: [-30, 0, 0], right_arm: [-10, 0, 18], right_forearm: [-10, 0, 0], left_arm: [-10, 0, -18], left_forearm: [-10, 0, 0],
			right_shin: [20, 0, 0], left_shin: [20, 0, 0] })],
		[0.3, P({ body: [-8, 0, 3], lift: -6, head: [-38, 0, 0], right_arm: [6, 0, 12], right_forearm: [-8, 0, 0], left_arm: [4, 0, -10], left_forearm: [-14, 0, 0],
			right_leg: [-56, 0, 8], right_shin: [84, 0, 0], left_leg: [-50, 0, -8], left_shin: [80, 0, 0] })],
		[0.62, P(Object.assign({}, LIE, { body: [94, 0, 4], lift: -10.4, head: [4, 0, 0] }))],
		[0.76, P(Object.assign({}, LIE, { body: [86, 0, 4], lift: -9.4, head: [16, 0, 0] }))],
		[1.2, P(LIE)],
	] },
	// lying limp; now and then a hand or a leg twitches
	finish: { len: 2.0, loop: true, keys: [
		[0, P(LIE)],
		[0.5, P(LIE)],
		[0.56, P(Object.assign({}, LIE, { right_arm: [-18, 0, 58], right_forearm: [-30, 0, 0] }))],
		[0.7, P(LIE)],
		[1.3, P(LIE)],
		[1.36, P(Object.assign({}, LIE, { left_leg: [10, 0, -12], left_shin: [30, 0, 0], head: [6, 0, 0] }))],
		[1.55, P(LIE)],
		[2.0, P(LIE)],
	] },
	// getting up again: sit up, onto a knee, up
	rise: { len: 1.2, keys: [
		[0, P(LIE)],
		[0.4, P({ body: [6, 0, 0], lift: -10, head: [-10, 0, 0], right_arm: [-20, 0, 20], right_forearm: [-30, 0, 0], left_arm: [-20, 0, -20], left_forearm: [-30, 0, 0],
			right_leg: [-86, 0, 6], right_shin: [40, 0, 0], left_leg: [-86, 0, -6], left_shin: [30, 0, 0] })],
		[0.8, P({ body: [-18, 0, 0], lift: -6.2, head: [-14, 0, 0], right_arm: [-20, 0, 8], right_forearm: [-30, 0, 0], left_arm: [-34, 0, -6], left_forearm: [-30, 0, 0],
			right_leg: [-13, 0, 4], right_shin: [85, 0, 0], left_leg: [-103, 0, -3], left_shin: [85, 0, 0] })],
		[1.2, P({})],
	] },
};

const PHASES = [['grab', 'rip_grab', 'ripv_grab'], ['pull', 'rip_pull', 'ripv_arch'], ['tear', 'rip_tear', 'ripv_collapse'], ['finish', 'rip_finish', 'ripv_down'], ['rise', null, 'ripv_rise']];
const LIMB = ['right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
const group = name => Group.all.find(g => g.name === name);

function key(anim, bone, channel, t, v, interp) {
	anim.getBoneAnimator(group(bone)).addKeyframe({ channel, time: t, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function keyBody(anim, prefix, clip) {
	clip.keys.forEach(([t, p], i) => {
		const interp = i === 0 ? L : C;
		// legs hang from the body: unless the body lies down, they are written as seen in the world (planted while it leans)
		const comp = Math.abs(p.body[0]) < 60 ? p.body[0] : 0;
		for (const b of BONES) {
			let v = p[b];
			if (b === 'right_leg' || b === 'left_leg') v = [v[0] + comp, v[1], v[2]];
			key(anim, prefix + b, 'rotation', t, LIMB.includes(b) ? [-v[0], v[1], v[2]] : v, interp);
		}
		key(anim, prefix + 'body', 'position', t, [0, p.lift, 0], interp);
	});
}

if (typeof RIP_EXPORT === 'undefined') {
	// key the phases (both bodies in each)
	for (const [ph] of PHASES) {
		const name = 'rip_phase_' + ph, c = CASTER[ph], v = VICTIM[ph];
		Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
		const anim = new Animation({ name, length: Math.max(c ? c.len : 0, v.len), loop: v.loop ? 'loop' : 'hold', snapping: 100 }).add(false);
		if (c) keyBody(anim, '', c);
		keyBody(anim, 'v_', v);
		// preview only: the skeleton inside the victim, dragged out towards the caster during the pull, gone after
		const sk = group('skeleton');
		if (sk) {
			const out = ph === 'grab' ? [[0, [0, 0, 0]], [0.6, [0, 0, 0]]] : ph === 'pull' ? [[0, [0, 0, 0]], [0.4, [0, 1.5, -6]], [0.8, [0, 2.5, -10]], [1.4, [0, 3.2, -15]]] : [[0, [0, 3.2, -15]]];
			out.forEach(([t, p], i) => key(anim, 'skeleton', 'position', t, p, i === 0 ? L : C));
			key(anim, 'skeleton', 'scale', 0, ph === 'grab' || ph === 'pull' ? [1, 1, 1] : [0, 0, 0], L);
		}
	}
	return Animation.all.map(a => a.name + ':' + a.length);
} else {
	// write the rig's clips: caster half as rip_*, victim half (v_ bones renamed) as ripv_*
	const file = Animator.buildFile(), out = { format_version: '1.8.0', animations: {} };
	for (const [ph, cname, vname] of PHASES) {
		const a = file.animations['rip_phase_' + ph];
		const c = CASTER[ph], v = VICTIM[ph];
		const pick = (prefix, len, loop) => {
			const bones = {};
			for (const [bn, data] of Object.entries(a.bones || {})) {
				if (prefix ? !bn.startsWith(prefix) : (bn.startsWith('v_') || bn === 'skeleton')) continue;
				bones[prefix ? bn.substring(prefix.length) : bn] = data;
			}
			return { loop: loop ? true : 'hold_on_last_frame', animation_length: len, bones };
		};
		if (cname) out.animations[cname] = pick('', c.len, false);
		out.animations[vname] = pick('v_', v.len, !!v.loop);
	}
	Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\animations\\skeleton_rip.animation.json', { content: JSON.stringify(out, null, '\t') });
	return Object.keys(out.animations);
}
