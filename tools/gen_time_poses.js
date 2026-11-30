// Time path skill poses for PAL, built in Blockbench like tools/gen_poses.js (same conventions, same keys/easing table,
// baked at 40 Hz), but writes ONLY assets/maxi/player_animations/time.json. Run through the Blockbench MCP eval_code
// (reads this file with Blockbench.read). It works in its own tab "time_pose_rig" (blockbench/time_pose_rig.bbmodel, a
// copy of the light_blade_swing rig) and selects the previously open tab again at the end; the rig file is not saved.
// Clips are 1 s long; PlayerCasting stretches them to the skill's pose ticks, shows 0..78 % and fades out over the rest,
// so every clip reaches its end pose by about 0.6. The Time path has no weapon and no left-click attack.
//
// Angles are Blockbench's (degrees): arms/legs +x swing forward (180 = straight up), right arm +z / left arm -z out to
// the side; body: lean forward+, yaw left+, roll (top to your left)+, lift = body up/down in px; head: +x looks up.
// Limbs are exported to PAL as (-x, -y, z). fx = particle keyframes (time, effect, locator), effects from HolyFxClient.

const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\player_animations\\time.json';
const RIG = 'time_pose_rig';
const FPS = 40;
const EASE = {
	lin: u => u, sine: u => -(Math.cos(Math.PI * u) - 1) / 2, out: u => 1 - Math.pow(1 - u, 3), in: u => u * u * u,
	cubic: u => u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2,
	back: u => { const c1 = 1.6, c3 = c1 + 1; return 1 + c3 * Math.pow(u - 1, 3) + c1 * Math.pow(u - 1, 2); },
};
const N = { lean: 0, yaw: 0, roll: 0, lift: 0, head: 0, ra: [0, 0, 6], la: [0, 0, -6], rl: [0, 0, 0], ll: [0, 0, 0] };

const CLIPS = {
	// bubble: the right hand drawn across the chest, then the palm pushed out flat, holding the world back
	time_slow: { fx: [[0.42, 'motes', 'right_arm']], keys: [
		{ t: 0, ...N },
		{ t: 0.22, e: 'out', yaw: 18, lean: -4, head: 4, ra: [55, 0, -30], la: [60, 0, 25] },
		{ t: 0.42, e: 'back', yaw: -8, lean: 10, lift: -1.2, head: -2, ra: [96, -15, -2], la: [25, 0, -28], rl: [-12, 0, 3], ll: [20, 0, -3] },
		{ t: 1, e: 'sine', yaw: -6, lean: 9, lift: -1, head: -2, ra: [92, -15, -2], la: [22, 0, -26], rl: [-10, 0, 3], ll: [18, 0, -3] },
	] },
	// rewind: the right arm winds the clock back, a sweep from high right across to the left, then you are yanked upright
	time_rewind: { fx: [[0.55, 'flare', 'hands']], keys: [
		{ t: 0, ...N },
		{ t: 0.2, e: 'out', yaw: -20, lean: -4, head: 10, ra: [160, 0, 30], la: [30, 0, -20] },
		{ t: 0.4, e: 'cubic', yaw: 25, lean: 6, head: 0, ra: [90, 0, -45], la: [20, 0, -25] },
		{ t: 0.55, e: 'back', yaw: 0, lean: -10, lift: 1.2, head: 18, ra: [40, 0, 40], la: [40, 0, -40], rl: [0, 0, 4], ll: [0, 0, -4] },
		{ t: 1, e: 'sine', lean: -8, lift: 1, head: 14, ra: [36, 0, 36], la: [36, 0, -36] },
	] },
	// haste: a sprinter's launch, low, one arm forward, one back
	time_haste: { fx: [[0.3, 'motes', 'right_leg']], keys: [
		{ t: 0, ...N },
		{ t: 0.25, e: 'out', lean: 22, lift: -2.5, head: -10, ra: [-45, 0, 10], la: [65, 0, -10], rl: [-35, 0, 3], ll: [40, 0, -3] },
		{ t: 0.45, e: 'back', lean: 14, lift: -1, head: -4, ra: [-55, 0, 14], la: [75, 0, -14], rl: [-28, 0, 3], ll: [30, 0, -3] },
		{ t: 1, e: 'sine', lean: 12, lift: -0.8, head: -3, ra: [-50, 0, 12], la: [70, 0, -12], rl: [-24, 0, 3], ll: [26, 0, -3] },
	] },
	// blink: already through, a low lunge with the right hand still reaching where you were going
	time_blink: { fx: [[0.15, 'flare', 'right_arm']], keys: [
		{ t: 0, ...N },
		{ t: 0.18, e: 'out', yaw: -14, lean: 20, lift: -2, head: -6, ra: [75, 0, -8], la: [-45, 0, -16], rl: [-30, 0, 4], ll: [40, 0, -4] },
		{ t: 0.5, e: 'sine', yaw: -12, lean: 17, lift: -1.7, head: -4 },
		{ t: 1, e: 'sine', yaw: -10, lean: 15, lift: -1.5, head: -3, ra: [70, 0, -8], la: [-40, 0, -15], rl: [-26, 0, 4], ll: [34, 0, -4] },
	] },
	// echo: two fingers point hard at the target, the other arm swept back, listening for the echo
	time_echo: { fx: [[0.45, 'motes', 'right_arm']], keys: [
		{ t: 0, ...N },
		{ t: 0.25, e: 'out', yaw: 12, lean: -2, head: 6, ra: [40, 0, -10], la: [30, 0, -20] },
		{ t: 0.45, e: 'back', yaw: -8, lean: 8, head: -2, ra: [98, 0, -6], la: [-35, 0, -25], rl: [-8, 0, 3], ll: [14, 0, -3] },
		{ t: 1, e: 'sine', yaw: -6, lean: 7, head: -1, ra: [95, 0, -6], la: [-30, 0, -24], rl: [-7, 0, 3], ll: [12, 0, -3] },
	] },
	// foresight: a hand raised to the brow, chin up, seeing what comes
	time_foresight: { fx: [[0.55, 'motes', 'right_arm']], keys: [
		{ t: 0, ...N },
		{ t: 0.3, e: 'out', lean: 4, head: -10, ra: [130, 0, 12], la: [20, 0, -15] },
		{ t: 0.55, e: 'back', lean: -6, lift: 0.8, head: 18, ra: [162, 0, 24], la: [30, 0, -30] },
		{ t: 1, e: 'sine', lean: -5, lift: 0.6, head: 15, ra: [158, 0, 22], la: [28, 0, -28] },
	] },
	// wither away: a claw reaching out, then twisted and crushed downward
	time_age: { fx: [[0.3, 'motes', 'right_arm']], keys: [
		{ t: 0, ...N },
		{ t: 0.3, e: 'out', yaw: 6, lean: -2, head: 4, ra: [115, 0, -12], la: [40, 0, -30] },
		{ t: 0.55, e: 'back', yaw: -4, lean: 14, lift: -1.5, head: -8, ra: [70, 30, -6], la: [30, 0, -30], rl: [-12, 0, 3], ll: [22, 0, -3] },
		{ t: 1, e: 'sine', yaw: -3, lean: 12, lift: -1.3, head: -6, ra: [72, 28, -6], la: [28, 0, -28], rl: [-10, 0, 3], ll: [20, 0, -3] },
	] },
	// stasis: both hands frame the target, then close in like the walls of the crystal
	time_stasis: { fx: [[0.5, 'flare', 'hands']], keys: [
		{ t: 0, ...N },
		{ t: 0.28, e: 'out', lean: 2, head: 2, ra: [110, 0, -30], la: [110, 0, 30] },
		{ t: 0.5, e: 'back', lean: 10, lift: -1, head: -2, ra: [92, 0, -6], la: [92, 0, 6], rl: [-10, 0, 4], ll: [18, 0, -4] },
		{ t: 1, e: 'sine', lean: 9, lift: -0.8, head: -2, ra: [90, 0, -6], la: [90, 0, 6], rl: [-8, 0, 4], ll: [16, 0, -4] },
	] },
	// time stop: arms crossed, hunched, gathering, then thrown open: right hand straight up, left flung out, chin high
	time_stop: { fx: [[0.5, 'flare', 'right_arm'], [0.52, 'motes', 'left_arm']], keys: [
		{ t: 0, ...N },
		{ t: 0.25, e: 'out', lean: 14, lift: -2.5, head: -18, ra: [70, 0, -45], la: [70, 0, 45], rl: [-8, 0, 6], ll: [14, 0, -6] },
		{ t: 0.38, e: 'sine', lean: 16, lift: -2.8, head: -20, ra: [66, 0, -48], la: [66, 0, 48] },
		{ t: 0.5, e: 'back', lean: -12, lift: 2, head: 26, ra: [176, 0, 6], la: [30, 0, -85], rl: [0, 0, 8], ll: [0, 0, -8] },
		{ t: 1, e: 'sine', lean: -10, lift: 1.8, head: 24, ra: [174, 0, 6], la: [28, 0, -82], rl: [0, 0, 8], ll: [0, 0, -8] },
	] },
	// accelerate: both arms wind round like a clock in fast-forward, then both palms pushed down over the ground
	time_accelerate: { fx: [[0.48, 'motes', 'hands']], keys: [
		{ t: 0, ...N },
		{ t: 0.12, e: 'sine', lean: 4, ra: [150, 0, 15], la: [30, 0, -15] },
		{ t: 0.24, e: 'sine', lean: 4, ra: [40, 0, 15], la: [150, 0, -15] },
		{ t: 0.36, e: 'sine', lean: 4, ra: [150, 0, 15], la: [40, 0, -15] },
		{ t: 0.48, e: 'back', lean: 10, lift: -1.2, head: -8, ra: [70, 0, -20], la: [70, 0, 20], rl: [-6, 0, 5], ll: [10, 0, -5] },
		{ t: 1, e: 'sine', lean: 9, lift: -1, head: -7, ra: [68, 0, -18], la: [68, 0, 18], rl: [-5, 0, 5], ll: [8, 0, -5] },
	] },
	// dilation: gather low, then spread both arms wide and stand tall as the field swells out round you
	time_dilation: { fx: [[0.55, 'motes', 'hands']], keys: [
		{ t: 0, ...N },
		{ t: 0.3, e: 'out', lean: 10, lift: -1.8, head: -10, ra: [30, 0, -30], la: [30, 0, 30] },
		{ t: 0.55, e: 'back', lean: -6, lift: 0.6, head: 10, ra: [60, 0, 80], la: [60, 0, -80], rl: [0, 0, 10], ll: [0, 0, -10] },
		{ t: 1, e: 'sine', lean: -5, lift: 0.5, head: 8, ra: [58, 0, 76], la: [58, 0, -76], rl: [0, 0, 9], ll: [0, 0, -9] },
	] },
};

function prepare(keys) {
	let last = null;
	for (const k of keys) {
		if (last) for (const f of Object.keys(last)) if (k[f] === undefined && f !== 't' && f !== 'e') k[f] = last[f];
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
		if (f === 't' || f === 'e') continue;
		const x = a[f], y = b[f] ?? x;
		out[f] = Array.isArray(x) ? x.map((v, i) => v + (y[i] - v) * u) : typeof x === 'number' ? x + (y - x) * u : x;
	}
	return out;
}

const prev = Project ? Project.uuid : null;
// in the player rig (tools/gen_player_rig.js) it keys the open project; on its own it needs its old rig tab
const rig = typeof RIG_EXPORT !== 'undefined' ? ModelProject.all.find(p => p.uuid === prev) : ModelProject.all.find(p => p.name === RIG);
if (!rig) throw new Error('open blockbench/time_pose_rig.bbmodel first');
rig.select();
/** A particle keyframe in the Blockbench clip (exported as "particle_effects", played by the client's rig animator). */
function fxKey(anim, t, effect, locator) {
	let ea = anim.animators.effects;
	if (!ea) { ea = new EffectAnimator(anim); anim.animators.effects = ea; }
	ea.addKeyframe({ channel: 'particle', time: t, data_points: [{ effect, locator, script: '' }] });
}


const r3 = v => v.map(n => typeof n === 'number' ? Math.round(n * 1000) / 1000 : n);
const group = name => Group.all.find(g => g.name === name);
const BONE = { body: 'body', ra: 'right_arm', la: 'left_arm', rl: 'right_leg', ll: 'left_leg' };

const pal = { format_version: '1.8.0', animations: {} };
for (const [name, clip] of Object.entries(CLIPS)) {
	prepare(clip.keys);
	const len = 1;
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	const anim = new Animation({ name, length: len, loop: 'once', snapping: FPS }).add(false);
	const bones = { body: { rotation: {}, position: {} }, right_arm: { rotation: {} }, left_arm: { rotation: {} },
		right_leg: { rotation: {} }, left_leg: { rotation: {} }, head: { rotation: {} } };
	for (let fr = 0; fr <= len * FPS; fr++) {
		const t = fr / FPS, key = Number.isInteger(t) ? t.toFixed(1) : String(+t.toFixed(4));
		const p = sample(clip.keys, t);
		const s = { body: [-p.lean, p.yaw, p.roll], ra: p.ra, la: p.la, rl: p.rl, ll: p.ll };
		const put = (bone, v, pv) => {
			anim.getBoneAnimator(group(bone)).addKeyframe({ channel: 'rotation', time: t, interpolation: 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
			bones[bone].rotation[key] = { vector: r3(pv), easing: 'linear' };
		};
		for (const k of ['body', 'ra', 'la', 'rl', 'll']) put(BONE[k], s[k], [-s[k][0], -s[k][1], s[k][2]]);
		put('head', [p.head, 0, 0], [-p.head, 'pal.disabled', 'pal.disabled']);
		anim.getBoneAnimator(group('body')).addKeyframe({ channel: 'position', time: t, interpolation: 'linear', data_points: [{ x: 0, y: p.lift, z: 0 }] });
		bones.body.position[key] = { vector: r3([0, p.lift, 0]), easing: 'linear' };
	}
	const out = { loop: 'hold_on_last_frame', animation_length: len, bones };
	if (clip.fx) for (const [ft, effect, locator] of clip.fx) fxKey(anim, ft, effect, locator);
	if (clip.fx) out.particle_effects = Object.fromEntries(clip.fx.map(([t, effect, locator]) => [t.toFixed(2), { effect, locator }]));
	pal.animations[name] = out;
}
if (typeof RIG_EXPORT === 'undefined') Blockbench.writeFile(OUT, { content: JSON.stringify(pal, null, 1) });
const back = ModelProject.all.find(p => p.uuid === prev);
if (back && back !== rig) back.select();
return Object.keys(pal.animations);
