// Blood scythe blows for PAL, built in Blockbench (run inside the open rig blockbench/blood_scythe_swing.bbmodel
// through the Blockbench MCP eval_code). Writes the three clips scythe_0..2 into the Blockbench project
// (dense linear keyframes, for previewing) and into assets/maxi/player_animations/scythe.json.
//
// Each blow is a list of key poses. The scythe is posed in the body frame by its shaft direction
// (azimuth phi, CCW from above, 0 = forward; elevation theta) and the roll psi of the blade about the shaft
// (0 = blade points along the CCW sweep, 180 = clockwise, -90 = "down"). Both hands are solved onto the shaft
// every frame (rigid 10.25 px arms), the right_item bone turns the scythe in the right hand.
// Blockbench rig axes: y up, the player faces -z, his right arm is at +x.
// PAL: limbs (-x, -y, z) of the Blockbench angles; right_item through the item-in-hand frame (see toPalItem).

const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\player_animations\\scythe.json';
const FPS = 40, D = Math.PI / 180;
const V = (x, y, z) => new THREE.Vector3(x, y, z);
const SH_R = V(5, 22, 0), SH_L = V(-5, 22, 0);
const HAND_R = V(1, -10, -2), HAND_L = V(-1, -10, -2);
const REACH = HAND_R.length(), GAP = 6;

const EASE = {
	lin: u => u,
	sine: u => -(Math.cos(Math.PI * u) - 1) / 2,
	out: u => 1 - Math.pow(1 - u, 3),
	in: u => u * u * u,
	quart: u => u < 0.5 ? 8 * u * u * u * u : 1 - Math.pow(-2 * u + 2, 4) / 2,
	cubic: u => u < 0.5 ? 4 * u * u * u : 1 - Math.pow(-2 * u + 2, 3) / 2,
	back: u => { const c1 = 1.4, c3 = c1 + 1; return 1 + c3 * Math.pow(u - 1, 3) + c1 * Math.pow(u - 1, 2); },
};

// t: seconds; e: easing INTO this key; yaw/lean/roll: body (deg, yaw CCW+, lean forward+); lift: body y (px);
// phi/theta/psi: scythe; grip: preferred right hand point (px, body frame); legL/legR: leg swing (forward+); head: head yaw;
// lh: how much the left hand holds the shaft (1) or takes its free pose lfree (Blockbench angles, 0)
const G = { yaw: 0, lean: 0, roll: 0, lift: 0, phi: -35, theta: 55, blade: [-0.4, 0.1, -1], grip: [5, 14, -4], legL: 6, legR: -4, head: 0, lh: 1, lfree: [35, 0, -28] };
const BLOWS = {
	// 0: the reap, right to left, blade leading
	scythe_0: { len: 0.7, impact: 0.245, trail: [0.13, 0.44], keys: [
		{ t: 0, ...G },
		{ t: 0.15, e: 'out', yaw: -58, lean: -5, roll: 3, lift: 0.6, phi: -72, theta: 14, psi: 12, grip: [5, 16, -3], legL: 4, legR: -8, head: 36 },
		{ t: 0.34, e: 'cubic', yaw: 52, lean: 9, roll: -4, lift: -2.2, phi: 62, theta: -9, psi: -8, grip: [-2, 14, -7], legL: 16, legR: -12, head: -32 },
		{ t: 0.43, e: 'out', yaw: 58, lean: 10, roll: -5, lift: -2.6, phi: 70, theta: -12, psi: -12, grip: [-3, 14, -7], legL: 17, legR: -13, head: -35 },
		{ t: 0.7, e: 'sine', ...G },
	] },
	// 1: the backhand, left to right, the blade turned round over the shaft while winding up
	scythe_1: { len: 0.7, impact: 0.245, trail: [0.13, 0.44], keys: [
		{ t: 0, ...G },
		{ t: 0.15, e: 'out', yaw: 58, lean: -5, roll: -3, lift: 0.6, phi: 74, theta: 16, psi: 168, grip: [-1, 16, -4], legL: -6, legR: 6, head: -36 },
		{ t: 0.34, e: 'cubic', yaw: -52, lean: 9, roll: 4, lift: -2.2, phi: -60, theta: -9, psi: 188, grip: [5, 14, -6], legL: -12, legR: 16, head: 32 },
		{ t: 0.43, e: 'out', yaw: -58, lean: 10, roll: 5, lift: -2.6, phi: -68, theta: -12, psi: 192, grip: [6, 14, -6], legL: -13, legR: 17, head: 35 },
		{ t: 0.7, e: 'sine', ...G },
	] },
	// 2: the overhead slam that throws the blood wave
	scythe_2: { len: 0.9, impact: 0.3, trail: [0.18, 0.46], keys: [
		{ t: 0, ...G },
		{ t: 0.2, e: 'out', yaw: 14, lean: -8, roll: 4, lift: 1.2, phi: -14, theta: 106, psi: -90, grip: [7, 26, -3], legL: 10, legR: -6, head: -8, lh: 0 },
		{ t: 0.36, e: 'cubic', yaw: 0, lean: 14, roll: 0, lift: -2.6, phi: 0, theta: -12, psi: -90, grip: [1, 13, -8], legL: 24, legR: -14, head: 0 },
		{ t: 0.46, e: 'out', yaw: 0, lean: 16, roll: 0, lift: -3, phi: 0, theta: -15, psi: -90, grip: [1, 12.5, -8], legL: 25, legR: -15, head: 0 },
		{ t: 0.6, e: 'sine', yaw: 0, lean: 12, roll: 0, lift: -2.4, phi: 0, theta: -10, psi: -90, grip: [1, 13, -8], legL: 22, legR: -13, head: 0 },
		{ t: 0.9, e: 'sine', ...G },
	] },
};

/** Keys may give the blade's direction as a hint instead of psi; psi is unwrapped to turn the short way. */
function prepare(keys) {
	let prev = null, last = null;
	for (const k of keys) {
		// a field a key leaves out carries over from the key before
		if (last) for (const f of Object.keys(G)) if (k[f] === undefined && f !== 'blade') k[f] = last[f];
		last = k;
		if (k.blade) {
			const s = dir(k.phi).multiplyScalar(Math.cos(k.theta * D)).add(V(0, Math.sin(k.theta * D), 0)).normalize();
			const tg = dir(k.phi + 90), n = s.clone().cross(tg).normalize(), h = V(...k.blade);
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
	for (const f of Object.keys(G).filter(f => f !== 'blade').concat('psi')) out[f] = Array.isArray(a[f]) ? a[f].map((v, i) => v + (b[f][i] - v) * u) : a[f] + (b[f] - a[f]) * u;
	return out;
}

const dir = phi => V(-Math.sin(phi * D), 0, -Math.cos(phi * D));

/** All bone angles (Blockbench, degrees) for one pose. */
function solve(p) {
	const s = dir(p.phi).multiplyScalar(Math.cos(p.theta * D)).add(V(0, Math.sin(p.theta * D), 0)).normalize();
	const tg = dir(p.phi + 90);
	const n = s.clone().cross(tg).normalize();
	const b = tg.clone().multiplyScalar(Math.cos(p.psi * D)).add(n.clone().multiplyScalar(Math.sin(p.psi * D))).normalize();
	const z = b.clone().negate(), x = s.clone().cross(z).normalize();
	const scy = new THREE.Matrix4().makeBasis(x, s, z);
	// both hands on the shaft, each on its arm's reach sphere (alternating projections)
	let R = V(...p.grip), L;
	for (let i = 0; i < 80; i++) {
		R = R.sub(SH_R).normalize().multiplyScalar(REACH).add(SH_R);
		L = R.clone().addScaledVector(s, GAP);
		L = L.sub(SH_L).normalize().multiplyScalar(REACH).add(SH_L);
		R = L.clone().addScaledVector(s, -GAP);
	}
	R = R.sub(SH_R).normalize().multiplyScalar(REACH).add(SH_R);
	L = R.clone().addScaledVector(s, GAP);
	const qR = new THREE.Quaternion().setFromUnitVectors(HAND_R.clone().normalize(), R.clone().sub(SH_R).normalize());
	const qL = new THREE.Quaternion().setFromUnitVectors(HAND_L.clone().normalize(), L.clone().sub(SH_L).normalize());
	if (p.lh < 1) qL.copy(new THREE.Quaternion().setFromEuler(new THREE.Euler(p.lfree[0] * D, p.lfree[1] * D, p.lfree[2] * D, 'ZYX')).slerp(qL, Math.max(0, p.lh)));
	const mR = new THREE.Matrix4().makeRotationFromQuaternion(qR);
	const item = mR.clone().transpose().multiply(scy);
	const eul = m => { const e = new THREE.Euler().setFromRotationMatrix(m, 'ZYX'); return [e.x / D, e.y / D, e.z / D]; };
	const leg = v => [v + p.lean * 0.9, -p.yaw * 0.75, 0];
	return {
		body: [-p.lean, p.yaw, p.roll], body_pos: [0, p.lift, 0],
		right_arm: eul(mR), left_arm: eul(new THREE.Matrix4().makeRotationFromQuaternion(qL)),
		right_item: eul(item), itemMatrix: item,
		left_leg: leg(p.legL), right_leg: leg(p.legR), head: [0, p.head, 0],
		miss: p.lh < 1 ? 0 : L.distanceTo(SH_L) - REACH,
	};
}

// PAL's item frame: the hand after Rx(-90)·Ry(180) (model space = Blockbench with x and y flipped);
// PAL's ItemInHandLayerMixin turns it by ZP(-rotY)·YP(-rotZ)·XP(-rotX).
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
const BONES = ['body', 'right_arm', 'left_arm', 'right_item', 'left_leg', 'right_leg', 'head'];

const pal = { format_version: '1.8.0', animations: {} };
let worst = 0;
for (const [name, blow] of Object.entries(BLOWS)) {
	prepare(blow.keys);
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	const anim = new Animation({ name, length: blow.len, loop: 'once', snapping: FPS }).add(false);
	const bones = { body: { rotation: {}, position: {} }, right_arm: { rotation: {} }, left_arm: { rotation: {} },
		right_item: { rotation: {} }, left_leg: { rotation: {} }, right_leg: { rotation: {} }, head: { rotation: {} } };
	const frames = Math.round(blow.len * FPS);
	for (let f = 0; f <= frames; f++) {
		// keys always carry a decimal point: an integer-like key ("1") would be listed first by JS and break PAL's order
		const t = f / FPS, key = Number.isInteger(t) ? t.toFixed(1) : String(+t.toFixed(4));
		const s = solve(sample(blow.keys, t));
		worst = Math.max(worst, Math.abs(s.miss));
		for (const bn of BONES) {
			const an = anim.getBoneAnimator(group(bn));
			const v = s[bn];
			an.addKeyframe({ channel: 'rotation', time: t, interpolation: 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
			let pv;
			if (bn === 'right_item') pv = r3(toPalItem(s.itemMatrix));
			else if (bn === 'head') pv = ['pal.disabled', r3([-v[1]])[0], 'pal.disabled'];
			else pv = palLimb(v);
			bones[bn].rotation[key] = { vector: pv, easing: 'linear' };
		}
		group('body') && anim.getBoneAnimator(group('body')).addKeyframe({ channel: 'position', time: t, interpolation: 'linear', data_points: [{ x: 0, y: s.body_pos[1], z: 0 }] });
		bones.body.position[key] = { vector: r3([0, s.body_pos[1], 0]), easing: 'linear' };
	}
	pal.animations[name] = { loop: 'hold_on_last_frame', animation_length: blow.len, bones };
}
if (typeof RIG_EXPORT === 'undefined') Blockbench.writeFile(OUT, { content: JSON.stringify(pal, null, 1) });
return { written: OUT, clips: Object.keys(pal.animations), worstLeftHandMiss: +worst.toFixed(2) };
