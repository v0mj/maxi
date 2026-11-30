// Light hammer blows and the drag pose for PAL, built in Blockbench (run inside the open rig
// blockbench/light_hammer_swing.bbmodel through the Blockbench MCP eval_code, like gen_scythe_anim.js).
// Writes hammer_0..2 (blows) and hammer_drag (loop: the hammer dragged behind you while it is out) into the
// Blockbench project and into assets/maxi/player_animations/hammer.json.
//
// The hammer is posed in the body frame by its shaft direction (azimuth phi, CCW from above, 0 = forward;
// elevation theta) and the roll psi of the striking face about the shaft (0 = the face leads a CCW sweep,
// -90 = it leads a downward chop). Hands are solved onto the shaft every frame (rigid 10.25 px arms); lh blends
// the left hand between the shaft (1) and a free pose (0). Rig axes and PAL conversion: see gen_scythe_anim.js.

const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\player_animations\\hammer.json';
const FPS = 40, D = Math.PI / 180;
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const SH_R = V(5, 22, 0), SH_L = V(-5, 22, 0);
const HAND_R = V(1, -10, -2), HAND_L = V(-1, -10, -2);
const REACH = HAND_R.length(), GAP = 7;

const EASE = {
	lin: u => u,
	sine: u => -(Math.cos(Math.PI * u) - 1) / 2,
	out: u => 1 - Math.pow(1 - u, 3),
	in: u => u * u * u,
	cubic: u => u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2,
};

// t: seconds; e: easing INTO this key; yaw/lean/roll: body (deg); lift: body y (px); phi/theta/psi (or face hint):
// hammer; grip: preferred right hand point (px, body frame); legL/legR: leg swing; head: head yaw; lh/lfree: left hand
// G = how the hammer rests between blows: dragged behind on the right, the hand at the hip (same as hammer_drag),
// so every blow heaves it up off the ground and every blow ends by pulling it back behind you
const G = { yaw: 0, lean: 0, roll: 0, lift: 0, phi: -160, theta: -14, face: [1, 0, 0], grip: [10, 13, 2], legL: 0, legR: 0, head: 0, lh: 0, lfree: [8, 0, -10] };
const CLIPS = {
	// 0: overhead smash. Heaved up over the right shoulder one-handed, brought down two-handed onto the ground ahead
	hammer_0: { len: 0.8, keys: [
		{ t: 0, ...G, phi: 20, theta: 194 },
		{ t: 0.2, e: 'sine', yaw: 16, lean: -9, roll: 4, lift: 1, phi: -18, theta: 118, psi: -90, grip: [7, 26, -3], legL: 10, legR: -6, head: -10, lh: 0 },
		{ t: 0.3, e: 'in', yaw: 0, lean: 20, roll: 0, lift: -3, phi: 0, theta: -21, psi: -90, grip: [1, 13, -8], legL: 24, legR: -14, head: 0, lh: 1 },
		{ t: 0.35, e: 'out', lean: 17, lift: -2.6, theta: -13 },
		{ t: 0.48, e: 'sine', lean: 19, lift: -2.8, theta: -19 },
		{ t: 0.8, e: 'sine', ...G },
	] },
	// 1: the giant sweep, right to left at waist height, the whole body turning behind it
	hammer_1: { len: 0.8, keys: [
		{ t: 0, ...G },
		{ t: 0.2, e: 'sine', yaw: -62, lean: -5, roll: 3, lift: 0.8, phi: -72, theta: 12, psi: 0, grip: [5, 16, -3], legL: 4, legR: -8, head: 38, lh: 1 },
		{ t: 0.42, e: 'cubic', yaw: 56, lean: 9, roll: -4, lift: -2.4, phi: 62, theta: -6, psi: -6, grip: [-2, 14, -7], legL: 16, legR: -12, head: -34 },
		{ t: 0.52, e: 'out', yaw: 64, lean: 10, roll: -5, lift: -2.8, phi: 72, theta: -9, psi: -10, grip: [-3, 14, -7], legL: 17, legR: -13, head: -36 },
		{ t: 0.8, e: 'sine', ...G, phi: 200 },
	] },
	// 2: windmill slam. Swung up from behind in a full arc over the head, a hop, and down with everything
	hammer_2: { len: 1.1, keys: [
		{ t: 0, ...G, phi: 20, theta: 194 },
		{ t: 0.12, e: 'sine', yaw: -10, lean: 8, lift: -2.5, phi: -12, theta: 172, psi: -90, grip: [7, 13, 2], legL: 8, legR: -8, head: 8, lh: 0 },
		{ t: 0.32, e: 'sine', yaw: 10, lean: -10, roll: 3, lift: 5, phi: -10, theta: 96, psi: -90, grip: [6, 27, -4], legL: 14, legR: 2, head: -6, lh: 0.2 },
		{ t: 0.5, e: 'in', yaw: 0, lean: 22, roll: 0, lift: -3.6, phi: 0, theta: -22, psi: -90, grip: [1, 13, -8], legL: 26, legR: -16, head: 0, lh: 1 },
		{ t: 0.56, e: 'out', lean: 19, lift: -3, theta: -13 },
		{ t: 0.72, e: 'sine', lean: 21, lift: -3.3, theta: -20 },
		{ t: 1.1, e: 'sine', ...G },
	] },
	// dragged behind you while it is out: only the right arm and the hammer (legs, head and left arm stay vanilla)
	hammer_drag: { len: 1.0, loop: true, bones: ['right_arm', 'right_item'], keys: [
		// the hand hangs out at the right hip (never behind the back), the hammer trails back and to the right on its side
		{ t: 0, ...G, phi: -160, theta: -14, face: [1, 0, 0], grip: [10, 13, 2] },
		{ t: 0.5, e: 'sine', theta: -12.8, grip: [10, 13.5, 2] },
		{ t: 1.0, e: 'sine', theta: -14, grip: [10, 13, 2] },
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

function sample(keys, t) {
	let k = 0;
	while (k < keys.length - 2 && t > keys[k + 1].t) k++;
	const a = keys[k], b = keys[k + 1];
	const u = EASE[b.e || 'sine'](Math.min(1, Math.max(0, (t - a.t) / (b.t - a.t))));
	const out = {};
	for (const f of Object.keys(G).filter(f => f !== 'face').concat('psi')) out[f] = Array.isArray(a[f]) ? a[f].map((v, i) => v + (b[f][i] - v) * u) : a[f] + (b[f] - a[f]) * u;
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
	const leg = v => [v + p.lean * 0.9, -p.yaw * 0.75, 0];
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
			bones[bn].rotation[key] = { vector: pv, easing: 'linear' };
		}
		if (use.includes('body')) {
			anim.getBoneAnimator(group('body')).addKeyframe({ channel: 'position', time: t, interpolation: 'linear', data_points: [{ x: 0, y: s.body_pos[1], z: 0 }] });
			bones.body.position[key] = { vector: r3([0, s.body_pos[1], 0]), easing: 'linear' };
		}
	}
	pal.animations[name] = { loop: !!clip.loop, animation_length: clip.len, bones };
}
Blockbench.writeFile(OUT, { content: JSON.stringify(pal, null, 1) });
return { written: OUT, clips: Object.keys(pal.animations) };
