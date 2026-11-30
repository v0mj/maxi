// Light blade (katana of light) blows for PAL, built in Blockbench: run inside the open rig
// blockbench/light_blade_swing.bbmodel through the Blockbench MCP eval_code (like gen_scythe_anim.js).
// Writes blade_0..2 into the Blockbench project and into assets/maxi/player_animations/blade.json.
// The blade is posed in the body frame by its axis (azimuth phi, CCW from above, 0 = forward; elevation theta) and
// the roll psi of its edge about the axis (0 = the edge leads a CCW sweep, 180 = a clockwise one, -90 = a downward cut),
// or a 'face' hint = the direction the edge should point. One-handed (lh 0) unless lh says otherwise.
// Body yaw may run past +-180 (the whirlwind); the export wraps it without a visible jump.

const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\player_animations\\blade.json';
const FPS = 40, D = Math.PI / 180;
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const SH_R = V(5, 22, 0), SH_L = V(-5, 22, 0);
const HAND_R = V(1, -10, -2), HAND_L = V(-1, -10, -2);
const REACH = HAND_R.length(), GAP = -4.5; // negative: the left hand below the right one, toward the pommel

const EASE = {
	lin: u => u,
	sine: u => -(Math.cos(Math.PI * u) - 1) / 2,
	out: u => 1 - Math.pow(1 - u, 3),
	in: u => u * u * u,
	cubic: u => u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2,
	spring: u => 1 - Math.exp(-5.5 * u) * Math.cos(Math.PI * 2.6 * u),
	whip: u => u < 0.5 ? 2 * u * u : 1 - Math.pow(-2 * u + 2, 2) / 2,
};

// t: seconds; e: easing INTO this key; yaw/lean/roll: body (deg); lift: body y (px); phi/theta/psi (or face hint): blade;
// grip: preferred right hand point (px, body frame); legL/legR: leg swing; legYaw: how much the legs turn back against
// the body yaw (0.75 = feet stay planted, 0 = they spin with it); head: head yaw; lh/lfree: left hand
// G = ready, chudan: both hands low before the belly, the blade forward and up toward the foe's throat, edge down
const G = { yaw: 0, lean: 2, roll: 0, lift: -0.5, phi: 0, theta: 26, face: [0, -1, 0], grip: [1, 13.5, -7], legL: -6, legR: 10, legYaw: 0.75, head: 0, lh: 1, lfree: [12, 0, -14] };
const CLIPS = {
	// 0: kesa-giri, both hands raised to the right shoulder, then a diagonal cut down through the front to low left
	blade_0: { len: 0.6, keys: [
		{ t: 0, ...G },
		{ t: 0.14, e: 'out', yaw: -22, lean: -3, roll: 2, lift: 0.5, phi: -150, theta: 55, face: [-0.5, -0.3, -1], grip: [6, 22, -4], legL: -4, legR: 8, head: 12 },
		{ t: 0.3, e: 'whip', yaw: 26, lean: 14, roll: -3, lift: -2, phi: 45, theta: -35, face: [-1, -0.6, 0.3], grip: [-2, 11, -8], legL: -10, legR: 18, head: -14 },
		{ t: 0.38, e: 'spring', yaw: 30, lean: 15, lift: -2.2, theta: -44, phi: 58, legL: -11, legR: 19, head: -16 },
		{ t: 0.6, e: 'spring', ...G },
	] },
	// 1: the reverse diagonal, both hands to the left shoulder, then down through the front to low right
	blade_1: { len: 0.6, keys: [
		{ t: 0, ...G },
		{ t: 0.14, e: 'out', yaw: 22, lean: -3, roll: -2, lift: 0.5, phi: 150, theta: 55, face: [0.5, -0.3, -1], grip: [-3, 22, -4], legL: -4, legR: 8, head: -12 },
		{ t: 0.3, e: 'whip', yaw: -26, lean: 14, roll: 3, lift: -2, phi: -45, theta: -35, face: [1, -0.6, 0.3], grip: [4, 11, -8], legL: -10, legR: 18, head: 14 },
		{ t: 0.38, e: 'spring', yaw: -30, lean: 15, lift: -2.2, theta: -44, phi: -58, legL: -11, legR: 19, head: 16 },
		{ t: 0.6, e: 'spring', ...G },
	] },
	// 2: jodan to men-giri, both hands lift the blade high behind the head, then it comes straight down before you
	blade_2: { len: 0.75, keys: [
		{ t: 0, ...G },
		{ t: 0.15, e: 'out', yaw: 0, lean: -7, lift: 1, phi: 0, theta: 122, psi: -90, grip: [1, 29, -3], legL: -6, legR: 12, head: 12 },
		{ t: 0.3, e: 'whip', yaw: 0, lean: 16, lift: -2.2, phi: 0, theta: -30, psi: -90, grip: [1, 14, -9], legL: -12, legR: 22, head: -10 },
		{ t: 0.4, e: 'spring', lean: 17, lift: -2.4, theta: -36, legL: -13, legR: 23, head: -12 },
		{ t: 0.75, e: 'spring', ...G },
	] },
};

const dir = phi => V(-Math.sin(phi * D), 0, -Math.cos(phi * D));
const shaft = p => dir(p.phi).multiplyScalar(Math.cos(p.theta * D)).add(V(0, Math.sin(p.theta * D), 0)).normalize();

/** Keys may give the face's direction as a hint instead of psi; psi is unwrapped to turn the short way. Left-out fields carry over. */
function prepare(keys) {
	let prev = null, last = null;
	for (const k of keys) {
		if (last) for (const f of Object.keys(G)) if (k[f] === undefined && f !== 'face') k[f] = last[f];
		if (k.psi === undefined && !k.face) k.psi = last.psi;
		last = k;
		if (k.face) {
			const s = shaft(k), tg = dir(k.phi + 90), n = s.clone().cross(tg).normalize(), h = V(...k.face);
			k.psi = Math.atan2(h.dot(n), h.dot(tg)) / D;
			if (prev !== null) while (Math.abs(k.psi - prev) > 180) k.psi += k.psi > prev ? -360 : 360;
		}
		prev = k.psi;
	}
	return keys;
}

// overlapping action (seconds): the hips lead, the legs follow them, the hands and the blade drag a little behind,
// the head comes last; so nothing starts or stops all at once
const LAG = { yaw: -0.03, lean: -0.025, roll: -0.025, lift: -0.02, legL: 0, legR: 0, phi: 0.02, theta: 0.02, psi: 0.03, grip: 0.015, head: 0.06, lfree: 0.02 };

function sampleOne(keys, t, f) {
	let k = 0;
	while (k < keys.length - 2 && t > keys[k + 1].t) k++;
	const a = keys[k], b = keys[k + 1];
	const u = EASE[b.e || 'sine'](Math.min(1, Math.max(0, (t - a.t) / (b.t - a.t))));
	return Array.isArray(a[f]) ? a[f].map((v, i) => v + (b[f][i] - v) * u) : a[f] + (b[f] - a[f]) * u;
}

function sample(keys, t) {
	const len = keys[keys.length - 1].t, out = {};
	for (const f of Object.keys(G).filter(f => f !== 'face').concat('psi'))
		out[f] = sampleOne(keys, Math.min(len, Math.max(0, t - (LAG[f] || 0))), f);
	return out;
}

/** All bone angles (Blockbench, degrees) for one pose. */
function solve(p) {
	const s = shaft(p), tg = dir(p.phi + 90), n = s.clone().cross(tg).normalize();
	const f = tg.clone().multiplyScalar(Math.cos(p.psi * D)).add(n.clone().multiplyScalar(Math.sin(p.psi * D))).normalize();
	const z = f.clone().cross(s).normalize();
	const ham = new THREE.Matrix4().makeBasis(f, s, z);
	let R = V(...p.grip), L;
	for (let i = 0; i < 80; i++) {
		R = R.sub(SH_R).normalize().multiplyScalar(REACH).add(SH_R);
		L = R.clone().addScaledVector(s, GAP);
		L = L.sub(SH_L).normalize().multiplyScalar(REACH).add(SH_L);
		R = L.clone().addScaledVector(s, -GAP);
	}
	if (p.lh < 0.5) R = V(...p.grip); // one-handed: the right hand goes where it is told
	R = R.sub(SH_R).normalize().multiplyScalar(REACH).add(SH_R);
	L = R.clone().addScaledVector(s, GAP);
	const qR = new THREE.Quaternion().setFromUnitVectors(HAND_R.clone().normalize(), R.clone().sub(SH_R).normalize());
	const qL = new THREE.Quaternion().setFromUnitVectors(HAND_L.clone().normalize(), L.clone().sub(SH_L).normalize());
	if (p.lh < 1) qL.copy(new THREE.Quaternion().setFromEuler(new THREE.Euler(p.lfree[0] * D, p.lfree[1] * D, p.lfree[2] * D, 'ZYX')).slerp(qL, Math.max(0, p.lh)));
	const mR = new THREE.Matrix4().makeRotationFromQuaternion(qR);
	const item = mR.clone().transpose().multiply(ham);
	const eul = m => { const e = new THREE.Euler().setFromRotationMatrix(m, 'ZYX'); return [e.x / D, e.y / D, e.z / D]; };
	const leg = v => [v + p.lean * 0.9, -p.yaw * p.legYaw, 0];
	return {
		body: [-p.lean, p.yaw, p.roll], body_pos: [0, p.lift, 0],
		right_arm: eul(mR), left_arm: eul(new THREE.Matrix4().makeRotationFromQuaternion(qL)),
		right_item: eul(item), itemMatrix: item,
		left_leg: leg(p.legL), right_leg: leg(p.legR), head: [0, p.head, 0],
	};
}

const S = new THREE.Matrix4().makeScale(-1, -1, 1);
const Q = new THREE.Matrix4().makeRotationX(-Math.PI / 2).multiply(new THREE.Matrix4().makeRotationY(Math.PI));
const Qi = Q.clone().invert();
function toPalItem(m) {
	const P = Qi.clone().multiply(S.clone().multiply(m).multiply(S)).multiply(Q);
	const e = new THREE.Euler().setFromRotationMatrix(P, 'ZYX');
	return [-e.x / D, -e.z / D, -e.y / D];
}

const r3 = v => v.map(n => Math.round(n * 1000) / 1000);
const palLimb = v => r3([-v[0], -v[1], v[2]]);
const group = name => Group.all.find(g => g.name === name);
const ALL = ['body', 'right_arm', 'left_arm', 'right_item', 'left_leg', 'right_leg', 'head'];

const pal = { format_version: '1.8.0', animations: {} };
for (const [name, clip] of Object.entries(CLIPS)) {
	prepare(clip.keys);
	const use = clip.bones || ALL;
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	const anim = new Animation({ name, length: clip.len, loop: clip.loop ? 'loop' : 'once', snapping: FPS }).add(false);
	const bones = {};
	for (const bn of use) bones[bn] = { rotation: {} };
	if (use.includes('body')) bones.body.position = {};
	const frames = Math.round(clip.len * FPS);
	let lastYaw = null;
	for (let f = 0; f <= frames; f++) {
		// keys always carry a decimal point: an integer-like key ("1") would be listed first by JS and break PAL's order
		const t = f / FPS, key = Number.isInteger(t) ? t.toFixed(1) : String(+t.toFixed(4));
		const s = solve(sample(clip.keys, t));
		for (const bn of use) {
			const v = s[bn];
			anim.getBoneAnimator(group(bn)).addKeyframe({ channel: 'rotation', time: t, interpolation: 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
			let pv;
			if (bn === 'right_item') pv = r3(toPalItem(s.itemMatrix));
			else if (bn === 'head') pv = ['pal.disabled', r3([-v[1]])[0], 'pal.disabled'];
			else pv = palLimb(v);
			if (bn === 'body') {
				// keep the yaw in -180..180: where it wraps, a key a hair earlier carries on unwrapped, so nothing jumps
				let y = ((pv[1] + 180) % 360 + 360) % 360 - 180;
				if (lastYaw !== null && Math.abs(y - lastYaw) > 180) {
					const before = String(+(t - 0.0005).toFixed(4));
					bones.body.rotation[before] = { vector: r3([pv[0], y + (y < lastYaw ? 360 : -360), pv[2]]), easing: 'linear' };
				}
				pv = r3([pv[0], y, pv[2]]);
				lastYaw = y;
			}
			bones[bn].rotation[key] = { vector: pv, easing: 'linear' };
		}
		if (use.includes('body')) {
			anim.getBoneAnimator(group('body')).addKeyframe({ channel: 'position', time: t, interpolation: 'linear', data_points: [{ x: 0, y: s.body_pos[1], z: 0 }] });
			bones.body.position[key] = { vector: r3([0, s.body_pos[1], 0]), easing: 'linear' };
		}
	}
	pal.animations[name] = { loop: clip.loop ? true : 'hold_on_last_frame', animation_length: clip.len, bones };
}
if (typeof RIG_EXPORT === 'undefined') Blockbench.writeFile(OUT, { content: JSON.stringify(pal, null, 1) });
return { written: OUT, clips: Object.keys(pal.animations) };
