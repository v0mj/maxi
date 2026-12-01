// The Decay path's rotting player body, carved in Blockbench: run through the Blockbench MCP eval_code (Blockbench.read this
// file) with DC_MODE 'build' (one tier into the tab "decay_carve", DC_TIER 0..4, DC_SLIM true/false, for looking at) or
// 'export' (every tier, wide and slim, written as geo/decay_shell_<t>[_slim].geo.json + geo/decay_anat_<t>[_slim].geo.json,
// the anatomy texture textures/entity/decay_anatomy.png and blockbench/decay_carve.bbmodel for tier 4 wide).
//
// Chunks of the body are really gone. Each body part is a grid of 1 px voxels; carves (rough ellipsoids at the surface,
// jagged by per-voxel noise) take voxels out. Two models come of it, both with the player rig's bone names and pivots so
// they ride the body as it is drawn (client DecayBody):
//   decay_shell   the skin that is left: only the outer faces of the part that still stand, as flat pieces at the part's
//                 surface, each mapped to its own pixels of the player's skin (base layer and the outer layer, hat and
//                 jacket); drawn with the player's own skin texture. Where a carve opens the surface, there is no skin.
//   decay_anat    what the hole shows: every face of the part's remaining flesh that looks into a carved space (walls and
//                 floor of the cavity, with real depth), coloured by how deep it lies (raw muscle, dark muscle, black
//                 rot, bone, brain), plus the anatomy that sits in the cavities: ribs across the chest opening, teeth and
//                 jaw bone in the torn cheek, the bones of the hand and the forearm, the brain bulging from the open skull.
// Tiers grow from the outside in: 1 small wounds (hand, neck, cheek); 2 deeper wounds with the forearm bone showing;
// 3 the chest open on its ribs, the cheek torn to the teeth, the right hand stripped to the bone; 4 the skull open on the
// brain, the chest and belly gaping, bone in the arms and legs. Axes as the rig: y up, the figure faces -z, its right is +x.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const SKIN = 'C:\\Users\\v0mj\\AppData\\Local\\Temp\\claude\\82bbc19a0c84611c\\ede4260f-3ae5-49af-9f94-8b6eef1bde13\\scratchpad\\mcskin\\assets\\minecraft\\textures\\entity\\player\\wide\\steve.png';

function parts(slim) {
	const w = slim ? 3 : 4;
	return [
		{ id: 'head', bones: [['head', -99]], min: [-4, 24, -4], size: [8, 8, 8], uv: [0, 0], ouv: [32, 0], infl: 0.5 },
		{ id: 'torso', bones: [['torso', -99]], min: [-4, 12, -2], size: [8, 12, 4], uv: [16, 16], ouv: [16, 32], infl: 0.25 },
		{ id: 'rarm', bones: [['right_arm', 18], ['right_forearm', -99]], min: [4, 12, -2], size: [w, 12, 4], uv: [40, 16], ouv: [40, 32], infl: 0.25 },
		{ id: 'larm', bones: [['left_arm', 18], ['left_forearm', -99]], min: [-4 - w, 12, -2], size: [w, 12, 4], uv: [32, 48], ouv: [48, 48], infl: 0.25 },
		{ id: 'rleg', bones: [['right_leg', 6], ['right_shin', -99]], min: [-0.1, 0, -2], size: [4, 12, 4], uv: [0, 16], ouv: [0, 32], infl: 0.25 },
		{ id: 'lleg', bones: [['left_leg', 6], ['left_shin', -99]], min: [-3.9, 0, -2], size: [4, 12, 4], uv: [16, 48], ouv: [0, 48], infl: 0.25 },
	];
}
/** The bone a point of a part belongs to (arms and legs split at the elbow and the knee). */
const boneAt = (part, y) => part.bones.find(([, from]) => y >= from)[0];

/**
 * Carves per tier (cumulative: a tier has its own and every earlier one, the later ones grown). c centre and r radii in px
 * (world, rig axes), mat what the hole opens on, jag how ragged its edge is.
 */
function carves(t, slim) {
	const ax = slim ? 0.5 : 0; // the slim arms are half a pixel narrower on the outside
	const C = [];
	const add = (from, part, c, r, mat, jag = 0.35) => { if (t >= from) C.push({ part, c, r, mat, jag }); };
	// 1: small wounds: the back of the right hand, the side of the neck, the left cheek
	add(1, 'rarm', [8 - ax, 14.2, 0.2], t >= 2 ? [1.7, 2.6, 1.7] : [1.2, 1.5, 1.2], t >= 2 ? 'bone' : 'flesh');
	add(1, 'torso', [-2.2, 23.6, -2], t >= 2 ? [1.8, 1.5, 1.6] : [1.2, 1.0, 1.0], 'flesh');
	add(1, 'head', [-3.2, 25.8, -4], t >= 3 ? [1.4, 1.3, 1.4] : [1.0, 1.0, 1.0], 'flesh');
	// 2: deeper wounds, the forearm bone showing; the shoulder, the thigh
	add(2, 'larm', [-6 + ax, 14.6, -2], t >= 4 ? [1.6, 2.4, 1.8] : [1.3, 1.8, 1.4], t >= 4 ? 'bone' : 'flesh');
	add(2, 'rarm', [6 - ax / 2, 24, 0.3], [1.6, 1.2, 1.5], 'flesh');
	add(2, 'rleg', [2.2, 9, -2], t >= 3 ? [1.5, 1.9, 1.7] : [1.2, 1.5, 1.3], t >= 3 ? 'bone' : 'flesh');
	// 3: the chest open on its ribs, the right cheek and jaw torn to the teeth, the right hand stripped to the bone, the back
	add(3, 'torso', [-1.0, 19.2, -2], t >= 4 ? [3.2, 3.7, 2.7] : [2.6, 2.9, 2.3], 'dark', 0.25);
	add(3, 'head', [2.4, 25.1, -4], t >= 4 ? [1.9, 1.5, 1.9] : [1.6, 1.3, 1.6], 'bone', 0.25);
	add(3, 'rarm', [6 - ax / 2, 12.2, 0], [3.2 - ax, 1.5, 2.6], 'bone', 0.15);
	add(3, 'torso', [2.2, 16.8, 2], [1.8, 2.0, 1.4], 'flesh');
	// 4: the skull broken open at the top right, the brain under it; the belly; bone in the upper arm and the shin
	add(4, 'head', [1.9, 32, 0.4], [2.7, 1.4, 3.0], 'bone', 0.3);
	add(4, 'head', [1.9, 32, 0.4], [1.9, 2.4, 2.2], 'brain', 0.2);
	add(4, 'torso', [1.6, 14, -2], [1.6, 1.4, 1.6], 'dark');
	add(4, 'larm', [-8 + ax, 20.5, 0], [1.6, 2.0, 1.7], 'bone');
	add(4, 'rleg', [3.9, 3.2, 0], [1.4, 2.0, 1.6], 'bone');
	add(4, 'lleg', [-1.8, 7.5, 2], [1.5, 1.8, 1.4], 'flesh');
	return C;
}

/** Anatomy that sits in the cavities (whole blocks, all faces): bone, teeth, brain. */
function inside(t, slim) {
	const ax = slim ? 0.5 : 0, O = [];
	const add = (from, bone, mat, c, s) => { if (t >= from) O.push({ bone, mat, c, s }); };
	// the ulna in the right forearm's wound, the finger bones of the stripped hand
	add(2, 'right_forearm', 'bone', [6.8 - ax, 14.6, 0.2], [0.8, 3.4, 0.8]);
	if (t >= 3) for (let k = 0; k < 4; k++) add(3, 'right_forearm', 'bone', [4.6 + k * (slim ? 0.65 : 0.95), 12.4, -0.8 + (k % 2) * 0.5], [0.55, 1.5, 0.55]);
	add(3, 'right_forearm', 'bone', [6 - ax / 2, 13.4, 0], [2.6 - ax, 0.6, 2.2]);
	// the ribs across the chest opening, a sternum, the spine at the back of the cavity
	if (t >= 3) for (const y of [17.4, 19.1, 20.8]) add(3, 'torso', 'bone', [-1.0, y, -0.9], [t >= 4 ? 5.2 : 4.4, 0.6, 0.6]);
	add(3, 'torso', 'bone', [-1.0, 19.1, -1.15], [0.8, 4.2, 0.5]);
	add(4, 'torso', 'bone', [-1.0, 18, 0.9], [1.0, 7, 0.8]);
	// teeth and the jaw bone in the torn cheek
	if (t >= 3) for (let k = 0; k < 4; k++) add(3, 'head', 'teeth', [1.2 + k * 0.75, 25.35, -3.25], [0.5, 0.7, 0.4]);
	add(3, 'head', 'bone', [2.4, 24.55, -3.0], [3.4, 0.6, 1.0]);
	add(3, 'head', 'bone', [3.3, 26.6, -3.2], [1.4, 0.6, 0.6]);
	// the brain bulging in the open skull: folds of it
	if (t >= 4) {
		add(4, 'head', 'brain', [1.9, 31.2, 0.4], [3.0, 1.2, 3.6]);
		add(4, 'head', 'brain', [1.3, 31.7, -0.5], [1.4, 0.8, 1.4]);
		add(4, 'head', 'brain', [2.6, 31.75, 1.3], [1.2, 0.8, 1.6]);
		add(4, 'head', 'brain', [2.4, 31.6, -0.7], [0.9, 0.7, 1.0]);
		add(4, 'head', 'brain', [1.1, 31.6, 1.4], [1.0, 0.7, 1.2]);
	}
	// the radius in the left forearm, the humerus in the upper arm, the shin bone
	add(4, 'left_forearm', 'bone', [-6.6 + ax, 14.6, -1.0], [0.8, 3.2, 0.8]);
	add(4, 'left_arm', 'bone', [-6 + ax / 2, 20.5, 0], [0.9, 4, 0.9]);
	add(4, 'right_shin', 'bone', [2.9, 3, 0], [0.9, 4.2, 0.9]);
	add(3, 'right_leg', 'bone', [2.2, 9, -0.8], [0.9, 3.2, 0.9]);
	return O;
}

// ---------------------------------------------------------------- the anatomy texture (64 x 64): 16 px swatches
const SW = { flesh1: [0, 0], flesh2: [16, 0], dark: [32, 0], bone: [48, 0], brain: [0, 16], teeth: [16, 16], rim: [32, 16] };
function paintAnatomy(tex) {
	const ctx = tex.canvas.getContext('2d');
	let s = 7; const r = () => (s = (s * 16807) % 2147483647) / 2147483647;
	const sw = (key, ramp, f) => { const [x0, y0] = SW[key]; for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { ctx.fillStyle = f(x, y, ramp); ctx.fillRect(x0 + x, y0 + y, 1, 1); } };
	const pick = (ramp, k) => ramp[Math.min(ramp.length - 1, Math.floor(k * ramp.length))];
	// raw muscle: striated fibres, darker seams
	sw('flesh1', ['#9a3d32', '#86322a', '#a8493b', '#6e2822'], (x, y, m) => (y + (x % 3 === 0 ? 1 : 0)) % 4 === 0 ? m[3] : pick(m.slice(0, 3), r()));
	sw('flesh2', ['#6a2620', '#57201b', '#7a2e26', '#3e1712'], (x, y, m) => (y + (x % 4 === 0 ? 2 : 0)) % 4 === 0 ? m[3] : pick(m.slice(0, 3), r()));
	sw('dark', ['#2a110d', '#1c0b08', '#36160f', '#4a2a12'], (x, y, m) => r() < 0.08 ? m[3] : pick(m.slice(0, 3), r()));
	sw('bone', ['#e2d7bb', '#c9bd9c', '#d8cdb0', '#8f8166'], (x, y, m) => r() < 0.1 ? m[3] : pick(m.slice(0, 3), r()));
	sw('brain', ['#c98a8a', '#b67678', '#d9a2a0', '#7d4a4f'], (x, y, m) => ((x + Math.floor(y / 2)) % 4 === 0 || (y + x) % 7 === 0) ? m[3] : pick(m.slice(0, 3), r()));
	sw('teeth', ['#efe7d2', '#d9cfb4', '#c2b597', '#5a4a36'], (x, y, m) => x % 3 === 2 ? m[3] : pick(m.slice(0, 3), r()));
	sw('rim', ['#7a3029', '#5e221d', '#8f3f35', '#3d2b18'], (x, y, m) => r() < 0.15 ? m[3] : pick(m.slice(0, 3), r()));
	tex.updateChangesAfterEdit();
}

// ---------------------------------------------------------------- carving
function hash(x, y, z) { let h = (x * 374761393 + y * 668265263 + z * 2147483647) | 0; h = (h ^ (h >>> 13)) * 1274126177 | 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; }

/** The voxels of a part and which carve took each (or -1). */
function voxels(part, cs) {
	const [W, H, Dp] = part.size, grid = [];
	for (let i = 0; i < W; i++) for (let j = 0; j < H; j++) for (let k = 0; k < Dp; k++) {
		const p = [part.min[0] + i + 0.5, part.min[1] + j + 0.5, part.min[2] + k + 0.5];
		let by = -1;
		cs.forEach((c, n) => {
			if (c.part !== part.id) return;
			const q = ((p[0] - c.c[0]) / c.r[0]) ** 2 + ((p[1] - c.c[1]) / c.r[1]) ** 2 + ((p[2] - c.c[2]) / c.r[2]) ** 2;
			if (q <= 1 + (hash(i + n * 17, j, k) - 0.5) * 2 * c.jag) by = n;
		});
		grid.push(by);
	}
	const at = (i, j, k) => (i < 0 || j < 0 || k < 0 || i >= W || j >= H || k >= Dp) ? -2 : grid[(i * H + j) * Dp + k];
	// depth of a voxel below the part's surface (0 = on it)
	const depth = (i, j, k) => Math.min(i, j, k, W - 1 - i, H - 1 - j, Dp - 1 - k);
	return { at, depth, W, H, Dp };
}

/** Greedy rectangles over a 2D grid of keys (equal keys merge); returns [a0, b0, a1, b1, key]. */
function rects(A, B, keyAt) {
	const used = Array.from({ length: A }, () => new Array(B).fill(false)), out = [];
	for (let a = 0; a < A; a++) for (let b = 0; b < B; b++) {
		const k = keyAt(a, b);
		if (k == null || used[a][b]) continue;
		let b1 = b;
		while (b1 + 1 < B && !used[a][b1 + 1] && keyAt(a, b1 + 1) === k) b1++;
		let a1 = a;
		outer: while (a1 + 1 < A) { for (let bb = b; bb <= b1; bb++) if (used[a1 + 1][bb] || keyAt(a1 + 1, bb) !== k) break outer; a1++; }
		for (let aa = a; aa <= a1; aa++) for (let bb = b; bb <= b1; bb++) used[aa][bb] = true;
		out.push([a, b, a1 + 1, b1 + 1, k]);
	}
	return out;
}

// the six faces: axis index, sign, and the two in-plane axes (a, b)
const FACES = { east: [0, 1, 1, 2], west: [0, -1, 1, 2], up: [1, 1, 0, 2], down: [1, -1, 0, 2], south: [2, 1, 0, 1], north: [2, -1, 0, 1] };

/** The skin pixels of a piece (from..to) lying on a face of a part (base layer, or the outer layer inflated by infl). */
function skinUv(part, face, from, to, U, infl) {
	const lo = part.min;
	const frac = (i, v) => (v - (lo[i] - infl)) / (part.size[i] + 2 * infl);
	let s0, s1, t0, t1;
	if (face === 'north') { s0 = 1 - frac(0, to[0]); s1 = 1 - frac(0, from[0]); t0 = 1 - frac(1, to[1]); t1 = 1 - frac(1, from[1]); }
	else if (face === 'south') { s0 = frac(0, from[0]); s1 = frac(0, to[0]); t0 = 1 - frac(1, to[1]); t1 = 1 - frac(1, from[1]); }
	else if (face === 'east') { s0 = 1 - frac(2, to[2]); s1 = 1 - frac(2, from[2]); t0 = 1 - frac(1, to[1]); t1 = 1 - frac(1, from[1]); }
	else if (face === 'west') { s0 = frac(2, from[2]); s1 = frac(2, to[2]); t0 = 1 - frac(1, to[1]); t1 = 1 - frac(1, from[1]); }
	else if (face === 'up') { s0 = frac(0, from[0]); s1 = frac(0, to[0]); t0 = frac(2, from[2]); t1 = frac(2, to[2]); }
	else { s0 = frac(0, from[0]); s1 = frac(0, to[0]); t0 = 1 - frac(2, to[2]); t1 = 1 - frac(2, from[2]); }
	const L = (x0, x1, k) => x0 + (x1 - x0) * k;
	return [L(U[0], U[2], s0), L(U[1], U[3], t0), L(U[0], U[2], s1), L(U[1], U[3], t1)];
}

function grp(name, parent, origin) { const g = new Group({ name, origin, rotation: [0, 0, 0] }); if (parent) g.addTo(parent); else g.addTo(); g.init(); return g; }

/** A flat piece (zero thick) on one face; only that face is drawn, with uv on tex. */
function plate(g, name, face, from, to, uv, tex) {
	const c = new Cube({ name, from, to, origin: g.origin.slice(), box_uv: false });
	c.addTo(g); c.init();
	for (const f in c.faces) { c.faces[f].texture = null; c.faces[f].uv = [0, 0, 0, 0]; }
	c.faces[face].texture = tex.uuid;
	c.faces[face].uv = uv;
	return c;
}

function build(t, slim) {
	// free format: the skin and the anatomy show side by side (bedrock would show one texture); exported as bedrock geometry
	newProject(Formats.free);
	Project.name = Project.model_identifier = Project.geometry_name = 'decay_carve';
	Project.box_uv = false;
	Project.texture_width = 64; Project.texture_height = 64;
	const skin = new Texture({ name: 'skin' }).fromPath(SKIN).add(false); skin.name = 'skin';
	const anat = new Texture({ name: 'decay_anatomy', width: 64, height: 64 }).add(false);
	anat.canvas.width = anat.canvas.height = 64;
	anat.width = anat.height = anat.uv_width = anat.uv_height = 64;
	paintAnatomy(anat);
	anat.updateSource(anat.canvas.toDataURL());
	// the rig's bones
	const w = slim ? 3 : 4, G = {};
	G.body = grp('body', null, [0, 12, 0]);
	for (const [n, p, o] of [['torso', 'body', [0, 24, 0]], ['head', 'body', [0, 24, 0]], ['right_arm', 'body', [5, 22, 0]], ['right_forearm', 'right_arm', [4 + w / 2, 18, 0]],
		['left_arm', 'body', [-5, 22, 0]], ['left_forearm', 'left_arm', [-4 - w / 2, 18, 0]], ['right_leg', 'body', [1.9, 12, 0]], ['right_shin', 'right_leg', [1.9, 6, 0]],
		['left_leg', 'body', [-1.9, 12, 0]], ['left_shin', 'left_leg', [-1.9, 6, 0]]]) G[n] = grp(n, G[p], o);
	const S = {}, A = {};
	for (const n of Object.keys(G)) if (n !== 'body') { S[n] = grp('s_' + n, G[n], G[n].origin.slice()); A[n] = grp('a_' + n, G[n], G[n].origin.slice()); }
	const cs = carves(t, slim);
	let count = 0;
	for (const part of parts(slim)) {
		const vx = voxels(part, cs), N = [vx.W, vx.H, vx.Dp];
		// the full part with box uv, for each face's skin rect (base and outer layer)
		const ref = (uvOff, infl) => {
			const c = new Cube({ from: part.min.slice(), to: part.min.map((m, i) => m + part.size[i]), box_uv: true, uv_offset: uvOff, inflate: infl });
			c.addTo(); c.init(); c.updateUV && c.updateUV();
			const r = {}; for (const f in c.faces) r[f] = c.faces[f].uv.slice();
			c.remove(); return r;
		};
		const base = ref(part.uv, 0), over = ref(part.ouv, part.infl);
		for (const [face, [ax, sg, ia, ib]] of Object.entries(FACES)) {
			// ---- skin: surface pixels of this face that still stand
			const layer = sg > 0 ? N[ax] - 1 : 0;
			const vAt = (a, b) => { const q = [0, 0, 0]; q[ax] = layer; q[ia] = a; q[ib] = b; return vx.at(q[0], q[1], q[2]); };
			const yOf = (a, b) => part.min[1] + (ia === 1 ? a + 0.5 : ib === 1 ? b + 0.5 : (ax === 1 && sg > 0 ? N[1] : 0));
			for (const [layerUv, infl, tag] of [[base, 0, 'b'], [over, part.infl, 'o']]) {
				const rs = rects(N[ia], N[ib], (a, b) => vAt(a, b) === -1 ? boneAt(part, yOf(a, b)) : null);
				for (const [a0, b0, a1, b1, bone] of rs) {
					const lo = part.min.slice(), hi = part.min.map((m, i) => m + part.size[i]);
					const from = [0, 0, 0], to = [0, 0, 0];
					from[ax] = to[ax] = sg > 0 ? hi[ax] + infl : lo[ax] - infl;
					const sz = (i) => (part.size[i] + 2 * infl) / part.size[i];
					from[ia] = lo[ia] - infl + a0 * sz(ia); to[ia] = lo[ia] - infl + a1 * sz(ia);
					from[ib] = lo[ib] - infl + b0 * sz(ib); to[ib] = lo[ib] - infl + b1 * sz(ib);
					const uv = skinUv(part, face, from, to, layerUv[face], infl);
					const g = S[bone];
					plate(g, 's' + tag + '_' + face + '_' + (count++), face, from, to, uv, skin);
				}
			}
		}
		// ---- the walls and floor of every cavity: faces of remaining voxels that look into a carved one
		for (const [face, [ax, sg, ia, ib]] of Object.entries(FACES)) {
			for (let l = 0; l < N[ax]; l++) {
				const keyAt = (a, b) => {
					const q = [0, 0, 0]; q[ax] = l; q[ia] = a; q[ib] = b;
					if (vx.at(q[0], q[1], q[2]) !== -1) return null;         // this voxel must still stand
					const n = q.slice(); n[ax] += sg;
					const by = vx.at(n[0], n[1], n[2]);
					if (by < 0) return null;                                  // and look into a carved one
					const c = cs[by], d = vx.depth(n[0], n[1], n[2]);
					const mat = c.mat === 'bone' ? (d >= 1 ? 'bone' : 'rim') : c.mat === 'brain' ? (d >= 1 ? 'brain' : 'bone') : c.mat === 'dark' ? (d >= 1 ? 'dark' : 'flesh2') : (d >= 2 ? 'dark' : d >= 1 ? 'flesh2' : 'flesh1');
					return boneAt(part, part.min[1] + q[1] + 0.5) + '|' + mat;
				};
				for (const [a0, b0, a1, b1, key] of rects(N[ia], N[ib], keyAt)) {
					const [bone, mat] = key.split('|');
					const from = [0, 0, 0], to = [0, 0, 0];
					from[ax] = to[ax] = part.min[ax] + l + (sg > 0 ? 1 : 0);
					from[ia] = part.min[ia] + a0; to[ia] = part.min[ia] + a1;
					from[ib] = part.min[ib] + b0; to[ib] = part.min[ib] + b1;
					const [sx, sy] = SW[mat], wA = Math.min(16, a1 - a0), wB = Math.min(16, b1 - b0), ox = (count * 5) % (17 - wA), oy = (count * 3) % (17 - wB);
					plate(A[bone], 'a_' + face + '_' + (count++), face, from, to, [sx + ox, sy + oy, sx + ox + wA, sy + oy + wB], anat);
				}
			}
		}
	}
	// ---- the anatomy in the cavities
	for (const o of inside(t, slim)) {
		const c = new Cube({ name: 'x_' + o.mat + '_' + (count++), from: o.c.map((v, i) => v - o.s[i] / 2), to: o.c.map((v, i) => v + o.s[i] / 2), origin: G[o.bone].origin.slice(), box_uv: false });
		c.addTo(A[o.bone]); c.init();
		const [sx, sy] = SW[o.mat];
		for (const f in c.faces) { c.faces[f].texture = anat.uuid; c.faces[f].uv = [sx + (count % 8), sy + (count * 3 % 8), sx + (count % 8) + 4, sy + (count * 3 % 8) + 4]; }
	}
	// ---- the chunks that fall away on the way from the last tier to this one (DecayBody plays them falling, crumbling):
	// every voxel this tier carves that the last one still had, grouped by the carve that takes it; each chunk is its own
	// bone c<n> (pivot at its middle) under the rig bone, with its raw flesh (c<n>_f, anatomy texture) and the skin it
	// carried (c<n>_s, the player's skin, a hair outside so it never flickers against the flesh)
	if (t >= 1) {
		const before = carves(t - 1, slim);
		let chunkId = 0;
		for (const part of parts(slim)) {
			const vx = voxels(part, cs), vp = voxels(part, before), N = [vx.W, vx.H, vx.Dp];
			const byChunk = {};
			for (let i = 0; i < N[0]; i++) for (let j = 0; j < N[1]; j++) for (let k = 0; k < N[2]; k++)
				if (vx.at(i, j, k) >= 0 && vp.at(i, j, k) === -1) (byChunk[vx.at(i, j, k)] = byChunk[vx.at(i, j, k)] || []).push([i, j, k]);
			const bc = new Cube({ from: part.min.slice(), to: part.min.map((m, i) => m + part.size[i]), box_uv: true, uv_offset: part.uv });
			bc.addTo(); bc.init(); bc.updateUV && bc.updateUV();
			const base = {}; for (const f in bc.faces) base[f] = bc.faces[f].uv.slice();
			bc.remove();
			for (const vox of Object.values(byChunk)) {
				const id = chunkId++, cen = [0, 0, 0];
				vox.forEach(v => { for (let q = 0; q < 3; q++) cen[q] += part.min[q] + v[q] + 0.5; });
				for (let q = 0; q < 3; q++) cen[q] /= vox.length;
				const parent = G[boneAt(part, cen[1])];
				const cg = grp('c' + id, parent, cen), cf = grp('c' + id + '_f', cg, cen), csk = grp('c' + id + '_s', cg, cen);
				const set = new Set(vox.map(v => v.join(',')));
				// the flesh: runs of voxels along x
				for (const [i, j, k] of vox) {
					if (set.has((i - 1) + ',' + j + ',' + k)) continue;
					let i1 = i; while (set.has((i1 + 1) + ',' + j + ',' + k)) i1++;
					const from = [part.min[0] + i, part.min[1] + j, part.min[2] + k], to = [part.min[0] + i1 + 1, part.min[1] + j + 1, part.min[2] + k + 1];
					const c = new Cube({ name: 'cf_' + (count++), from, to, origin: cen.slice(), box_uv: false });
					c.addTo(cf); c.init();
					const [sx, sy] = SW[vp.depth(i, j, k) >= 1 ? 'flesh2' : 'flesh1'];
					const ox = count % 10, oy = count * 7 % 10, w = Math.min(6, i1 - i + 1);
					for (const f in c.faces) { c.faces[f].texture = anat.uuid; c.faces[f].uv = [sx + ox, sy + oy, sx + ox + w, sy + oy + 1]; }
				}
				// the skin it carried: the surface pixels among its voxels, face by face
				for (const [face, [ax, sg, ia, ib]] of Object.entries(FACES)) {
					const layer = sg > 0 ? N[ax] - 1 : 0;
					const keyAt = (a, b) => { const q = [0, 0, 0]; q[ax] = layer; q[ia] = a; q[ib] = b; return set.has(q.join(',')) ? 'x' : null; };
					for (const [a0, b0, a1, b1] of rects(N[ia], N[ib], keyAt)) {
						const lo = part.min, hi = part.min.map((m, i) => m + part.size[i]), from = [0, 0, 0], to = [0, 0, 0];
						from[ax] = to[ax] = sg > 0 ? hi[ax] + 0.02 : lo[ax] - 0.02;
						from[ia] = lo[ia] + a0; to[ia] = lo[ia] + a1; from[ib] = lo[ib] + b0; to[ib] = lo[ib] + b1;
						plate(csk, 'cs_' + (count++), face, from, to, skinUv(part, face, from, to, base[face], 0), skin);
					}
				}
			}
		}
	}
	Canvas.updateAll();
	return { skin, anat, count };
}

/** Bedrock geometry of the open tab, keeping the rig's bones and those the test keeps. */
const RIG = ['body', 'torso', 'head', 'right_arm', 'right_forearm', 'left_arm', 'left_forearm', 'right_leg', 'right_shin', 'left_leg', 'left_shin'];
function geoOf(id, keep) {
	let geo = Codecs.bedrock.compile();
	geo = typeof geo === 'string' ? JSON.parse(geo) : JSON.parse(JSON.stringify(geo));
	for (const g of geo['minecraft:geometry']) {
		g.description.identifier = 'geometry.' + id;
		g.bones = g.bones.filter(b => RIG.includes(b.name) || keep(b.name));
	}
	return geo;
}

async function closeTab() { const old = ModelProject.all.find(p => p.name === 'decay_carve'); if (old) { old.select(); Project.saved = true; await old.close(true); } }

if (DC_MODE === 'build') {
	await closeTab();
	const r = build(DC_TIER, !!DC_SLIM);
	// to look at the carved body, the chunks that fall away are hidden (they fill the holes)
	Group.all.filter(g => /^c\d+$/.test(g.name)).forEach(g => g.visibility = false);
	Canvas.updateAll();
	return { cubes: Cube.all.length };
}
if (DC_MODE === 'export') {
	const written = [];
	for (const slim of [false, true]) for (let t = 0; t <= 4; t++) {
		await closeTab();
		const { anat } = build(t, slim);
		const sfx = (t) + (slim ? '_slim' : '');
		const w = (name, keep) => Blockbench.writeFile(ASSETS + 'geo\\' + name + '_' + sfx + '.geo.json', { content: JSON.stringify(geoOf(name + '_' + sfx, keep), null, '\t') });
		w('decay_shell', n => n.startsWith('s_'));
		w('decay_anat', n => n.startsWith('a_'));
		if (t >= 1) {
			w('decay_fall_skin', n => /^c\d+(_s)?$/.test(n));
			w('decay_fall_flesh', n => /^c\d+(_f)?$/.test(n));
		}
		written.push(sfx + ':' + Cube.all.length);
		if (t === 4 && !slim) {
			Blockbench.writeFile(ASSETS + 'textures\\entity\\decay_anatomy.png', { content: anat.getDataURL(), savetype: 'image' });
			const path = ROOT + 'blockbench\\decay_carve.bbmodel';
			Blockbench.writeFile(path, { content: Codecs.project.compile() });
		}
	}
	return written;
}
