// Bomb path spirit (DESIGN.md, "Zündung"): voxels become GeckoLib cubes. The voxels come from
//   tools/gen_stand_sdf.js  (blockbench/src/stand_vox.json): "Zündgeist", the own design sculpted from shapes, with bone and glow
//                           flag per voxel (the one in use);
//   tools/voxelize_meshy.py (blockbench/src/bomb_spirit_vox.json): a Meshy model, bones by region (set SRC to use it).
// The inside is filled, voxels of one bone are merged into solid boxes (greedy), and every shown box face gets its own texels in
// an atlas (one texel per voxel face, drawn on a Blockbench canvas), so the colours stay voxel-exact with few cubes; glowing voxels
// are copied into the _glow texture. Other models of the path (tools/gen_bomb_models_sdf.js) go through the same build with a job set
// before the script runs: globalThis.VOX_JOB = { src: 'bomb_seeker_vox.json', name: 'bomb_seeker', texDir: 'entity\\bomb\\',
// scale: 0.4, clips: 'seeker' } (clips: spirit | seeker | bubble | coin). Run through the Blockbench MCP eval_code:
//
//   const txt = await new Promise(r => Blockbench.read(['C:\\Users\\v0mj\\Pictures\\Magic mod\\tools\\gen_bomb_spirit_vox.js'], { readtype: 'text' }, f => r(f[0].content)));
//   const AF = Object.getPrototypeOf(async function () {}).constructor;
//   return await new AF(txt)();
//
// Writes blockbench/bomb_spirit.bbmodel, geo/bomb_spirit.geo.json, animations/bomb_spirit.animation.json,
// textures/entity/bomb_spirit.png and bomb_spirit_glow.png (empty). 1 voxel = 1 unit (1/16 block), front = -z; the renderer scales it.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const JOB = globalThis.VOX_JOB || {};
globalThis.VOX_JOB = undefined; // one run only
const NAME = JOB.name || 'bomb_spirit', TEXDIR = JOB.texDir || 'entity\\', SC = JOB.scale || 1, CLIPS = JOB.clips || 'spirit';
const SRC = JOB.src || 'stand_vox.json';
const data = await new Promise(res => Blockbench.read([ROOT + 'blockbench\\src\\' + SRC], { readtype: 'text' }, f => res(JSON.parse(f[0].content))));
const r3 = v => Math.round(v * 1000) / 1000;

// ---------------------------------------------------------------- voxels: colours, the inside filled, bones by region
const [NX, NH, NZ] = data.size, S = NH / 64; // the regions below were measured on a 64 tall grid
const key = (x, y, z) => x + ',' + y + ',' + z;
const SCULPT = !!data.bones; // gen_stand_sdf.js: bone and glow per voxel, colours final
const lift = c => { if (SCULPT) return c; const l = (c[0] + c[1] + c[2]) / 3; const k = l < 110 ? 1.45 : 1; return c.map(v => Math.min(255, Math.round(v * k))); }; // the wine red reads too dark under Minecraft's shading
const cell = new Map();
data.vox.forEach(v => cell.set(key(v[0], v[1], v[2]), SCULPT ? { col: v.length > 8 ? [v[3], v[4], v[5], v[8]] : [v[3], v[4], v[5]], b: data.bones[v[6]].name, glow: v[7] } : { col: lift([v[3], v[4], v[5]]), part: v[6] || 0 }));
if (!data.hollow) { // flood the outside; whatever it does not reach is inside and gets filled, so the boxes can be solid
	const ext = i => data.vox.reduce((m, v) => [Math.min(m[0], v[i] - 1), Math.max(m[1], v[i] + 1)], [Infinity, -Infinity]);
	const [x0, x1] = ext(0), [y0, y1] = ext(1), [z0, z1] = ext(2);
	const out = new Set([key(x0, y0, z0)]), st = [[x0, y0, z0]];
	while (st.length) {
		const [x, y, z] = st.pop();
		for (const [dx, dy, dz] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) {
			const X = x + dx, Y = y + dy, Z = z + dz, k = key(X, Y, Z);
			if (X < x0 || X > x1 || Y < y0 || Y > y1 || Z < z0 || Z > z1 || out.has(k) || cell.has(k)) continue;
			out.add(k); st.push([X, Y, Z]);
		}
	}
	for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) { const k = key(x, y, z); if (!out.has(k) && !cell.has(k)) cell.set(k, { col: [200, 200, 200], inside: true }); }
}
const BONES = SCULPT ? Object.fromEntries(data.bones.map(b => [b.name, { pivot: b.pivot, parent: b.parent }])) : {
	root: { pivot: [0, 0, 0] }, body: { pivot: [0, 30 * S, 0], parent: 'root' }, head: { pivot: [0, 50 * S, 0], parent: 'body' },
	arm_l: { pivot: [8.8 * S, 48 * S, 0], parent: 'body' }, forearm_l: { pivot: [10 * S, 36 * S, 0], parent: 'arm_l' },
	arm_r: { pivot: [-8.8 * S, 48 * S, 0], parent: 'body' }, forearm_r: { pivot: [-10 * S, 36 * S, 0], parent: 'arm_r' },
	leg_l: { pivot: [3 * S, 27 * S, 0], parent: 'body' }, leg_r: { pivot: [-3 * S, 27 * S, 0], parent: 'body' },
	cape_l: { pivot: [8.8 * S, 48 * S, 0], parent: 'body' }, cape_r: { pivot: [-8.8 * S, 48 * S, 0], parent: 'body' },
};
const boneOf = (x, y, part) => {
	const ax = Math.abs(x + 0.5), s = x + 0.5 > 0 ? 'l' : 'r';
	if (part === 1) return y < 36 * S ? 'forearm_' + s : 'arm_' + s; // the arm itself (voxelize_meshy.py fold)
	if (part === 2) return 'cape_' + s; // the cape strips that hung from it
	if (y >= 50 * S && ax <= 7.5 * S) return 'head';
	if (y < 27 * S && ax <= 6.5 * S) return 'leg_' + s;
	return 'body';
};
for (const [k, e] of cell) { if (e.inside || SCULPT) continue; const [x, y] = k.split(',').map(Number); e.b = boneOf(x, y, e.part); }
// a filled inside cell takes the bone of the nearest surface voxel in its column (front or back)
for (const [k, e] of cell) {
	if (!e.inside) continue;
	const [x, y, z] = k.split(',').map(Number);
	for (let d = 1; d < 40 && !e.b; d++) for (const zz of [z - d, z + d]) { const o = cell.get(key(x, y, zz)); if (o && !o.inside) { e.b = o.b; break; } }
	if (!e.b) e.b = SCULPT ? 'body' : boneOf(x, y, 0);
}

// ---------------------------------------------------------------- greedy boxes per bone (shape only; the colours go in the texture)
const same = (x, y, z, b) => { const e = cell.get(key(x, y, z)); return e && !e.used && e.b === b; };
const boxes = [];
for (const [k0, e] of cell) {
	if (e.used) continue;
	const [x0, y0, z0] = k0.split(',').map(Number), b = e.b;
	let x1 = x0; while (same(x1 + 1, y0, z0, b)) x1++;
	const rowOk = (y, z) => { for (let x = x0; x <= x1; x++) if (!same(x, y, z, b)) return false; return true; };
	let y1 = y0; while (rowOk(y1 + 1, z0)) y1++;
	const slabOk = z => { for (let y = y0; y <= y1; y++) if (!rowOk(y, z)) return false; return true; };
	let z1 = z0; while (slabOk(z1 + 1)) z1++;
	for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) cell.get(key(x, y, z)).used = true;
	boxes.push({ x0, y0, z0, x1, y1, z1, b });
}

// ---------------------------------------------------------------- faces: one texel per voxel face, hidden faces share one texel
// Blockbench face UVs (checked): north u from +x, south u from -x, east u from +z, west u from -z, all v from the top;
// up u from -x, v from -z; down u from -x, v from +z.
const FACES = {
	north: b => ({ w: b.x1 - b.x0 + 1, h: b.y1 - b.y0 + 1, at: (i, j) => [b.x1 - i, b.y1 - j, b.z0], n: [0, 0, -1] }),
	south: b => ({ w: b.x1 - b.x0 + 1, h: b.y1 - b.y0 + 1, at: (i, j) => [b.x0 + i, b.y1 - j, b.z1], n: [0, 0, 1] }),
	east: b => ({ w: b.z1 - b.z0 + 1, h: b.y1 - b.y0 + 1, at: (i, j) => [b.x1, b.y1 - j, b.z1 - i], n: [1, 0, 0] }),
	west: b => ({ w: b.z1 - b.z0 + 1, h: b.y1 - b.y0 + 1, at: (i, j) => [b.x0, b.y1 - j, b.z0 + i], n: [-1, 0, 0] }),
	up: b => ({ w: b.x1 - b.x0 + 1, h: b.z1 - b.z0 + 1, at: (i, j) => [b.x0 + i, b.y1, b.z0 + j], n: [0, 1, 0] }),
	down: b => ({ w: b.x1 - b.x0 + 1, h: b.z1 - b.z0 + 1, at: (i, j) => [b.x0 + i, b.y0, b.z1 - j], n: [0, -1, 0] }),
};
const rects = [];
for (const b of boxes) {
	b.f = {};
	for (const [d, F] of Object.entries(FACES)) {
		const f = F(b);
		let shown = false;
		for (let i = 0; i < f.w && !shown; i++) for (let j = 0; j < f.h && !shown; j++) { const p = f.at(i, j); if (!cell.has(key(p[0] + f.n[0], p[1] + f.n[1], p[2] + f.n[2]))) shown = true; }
		if (shown) { f.box = b; f.d = d; rects.push(f); b.f[d] = f; }
	}
}
// shelf packing, tallest first, into a 512 wide atlas; texel (0,0) is the shared one for hidden faces
const AW = 512; // 112 cells tall needs about 512 x 256
rects.sort((a, b) => b.h - a.h || b.w - a.w);
let sx = 1, sy = 0, sh = 1;
for (const r of rects) {
	if (sx + r.w > AW) { sx = 0; sy += sh; sh = 0; }
	r.u = sx; r.v = sy; sx += r.w; sh = Math.max(sh, r.h);
}
let AH = 16; while (AH < sy + sh) AH *= 2;

// ---------------------------------------------------------------- build
const old = ModelProject.all.find(p => p.name === NAME);
if (old) { old.select(); Project.saved = true; await old.close(true); }
newProject(Formats.bedrock);
Project.name = NAME; Project.model_identifier = NAME; Project.geometry_name = NAME;
Project.box_uv = false;
Project.texture_width = AW; Project.texture_height = AH;
const G = {};
for (const [name, def] of Object.entries(BONES)) {
	const g = new Group({ name, origin: def.pivot.map(v => r3(v * SC)), rotation: [0, 0, 0] });
	g.addTo(def.parent ? G[def.parent] : undefined); g.init(); G[name] = g;
}
const cv = document.createElement('canvas'); cv.width = AW; cv.height = AH;
const ctx = cv.getContext('2d');
if (!data.hollow) { ctx.fillStyle = '#C8C8C8'; ctx.fillRect(0, 0, 1, 1); } // a hollow model's hidden faces stay clear
for (const r of rects) for (let i = 0; i < r.w; i++) for (let j = 0; j < r.h; j++) {
	const e = cell.get(key(...r.at(i, j)));
	ctx.fillStyle = e.col.length > 3 ? 'rgba(' + e.col.slice(0, 3).join(',') + ',' + (e.col[3] / 255) + ')' : 'rgb(' + e.col.join(',') + ')'; ctx.fillRect(r.u + i, r.v + j, 1, 1);
}
const gv = document.createElement('canvas'); gv.width = AW; gv.height = AH;
const gtx = gv.getContext('2d');
for (const r of rects) for (let i = 0; i < r.w; i++) for (let j = 0; j < r.h; j++) {
	const e = cell.get(key(...r.at(i, j)));
	if (e.glow) { gtx.fillStyle = 'rgb(' + e.col.slice(0, 3).join(',') + ')'; gtx.fillRect(r.u + i, r.v + j, 1, 1); }
}
Texture.all.slice().forEach(t => t.remove(false));
const tex = new Texture({ name: NAME + '.png' }).fromDataURL(cv.toDataURL()).add(false);
new Texture({ name: NAME + '_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
let n = 0;
for (const b of boxes) {
	const cube = new Cube({ name: 'v_' + (n++), from: [b.x0, b.y0, b.z0].map(v => r3(v * SC)), to: [b.x1 + 1, b.y1 + 1, b.z1 + 1].map(v => r3(v * SC)), box_uv: false });
	cube.addTo(G[b.b]); cube.init();
	for (const d of Object.keys(FACES)) {
		const r = b.f[d];
		cube.faces[d].uv = r ? [r.u, r.v, r.u + r.w, r.v + r.h] : [0, 0, 1, 1];
		cube.faces[d].texture = tex.uuid;
	}
}
Canvas.updateAll();

// ---------------------------------------------------------------- clips
function Kf(a, bone, ch, t, v, interp = 'catmullrom') {
	if (!G[bone]) return; // a clip may name bones only one of the models has
	a.getBoneAnimator(G[bone]).addKeyframe({ channel: ch, time: r3(t), interpolation: interp, data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }] });
}
const loopKeys = (a, bone, ch, L, N, f) => { for (let i = 0; i <= N; i++) { const t = i * L / N; Kf(a, bone, ch, t, f(i === N ? 0 : t)); } };
Animation.all.slice().forEach(a => a.remove(false));
const mk = (name, length, loop) => new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 100 }).add(false);
const TAU = Math.PI * 2;
if (CLIPS === 'spirit') { // idle: floats, the arms and their cape strips sway, the head tilts, the legs dangle
	const L = 4, a = mk('idle', L, true), w = t => TAU * t / L;
	loopKeys(a, 'body', 'position', L, 8, t => [0, 0.8 * Math.sin(w(t)), 0]);
	loopKeys(a, 'body', 'rotation', L, 8, t => [1.5 * Math.sin(w(t) + 1), 2 * Math.sin(w(t)), 0]);
	loopKeys(a, 'head', 'rotation', L, 8, t => [2 * Math.sin(w(t) + 2), -3 * Math.sin(w(t) + 0.5), 3 + 1.5 * Math.sin(w(t))]);
	loopKeys(a, 'arm_l', 'rotation', L, 8, t => [3 * Math.sin(w(t)), 0, 2 + 1.5 * Math.sin(w(t) - 0.6)]);
	loopKeys(a, 'arm_r', 'rotation', L, 8, t => [3 * Math.sin(w(t) + 1.5), 0, -2 - 1.5 * Math.sin(w(t) - 0.6)]);
	loopKeys(a, 'forearm_l', 'rotation', L, 8, t => [4 + 3 * Math.sin(w(t) - 1.2), 0, 0]);
	loopKeys(a, 'forearm_r', 'rotation', L, 8, t => [4 + 3 * Math.sin(w(t) + 0.3), 0, 0]);
	loopKeys(a, 'cape_l', 'rotation', L, 8, t => [-2 * (0.5 + 0.5 * Math.sin(w(t) - 1.4)), 0, 1.5 * (0.5 + 0.5 * Math.sin(w(t) - 1))]);
	loopKeys(a, 'cape_r', 'rotation', L, 8, t => [-2 * (0.5 + 0.5 * Math.sin(w(t) - 1.6)), 0, -1.5 * (0.5 + 0.5 * Math.sin(w(t) - 1.2))]);
	loopKeys(a, 'leg_l', 'rotation', L, 8, t => [4 * Math.sin(w(t) + 0.5), 0, 0]);
	loopKeys(a, 'leg_r', 'rotation', L, 8, t => [-3 * Math.sin(w(t) + 0.5), 0, 0]);
	loopKeys(a, 'shin_l', 'rotation', L, 8, t => [5 + 4 * Math.sin(w(t) - 0.3), 0, 0]);
	loopKeys(a, 'shin_r', 'rotation', L, 8, t => [5 + 4 * Math.sin(w(t) + 1.2), 0, 0]);
	// the fuse halo turns one knot (45 degrees) per loop, so the loop is seamless
	for (let i = 0; i <= 8; i++) Kf(a, 'halo', 'rotation', i * L / 8, [0, 0, -45 * i / 8], 'linear');
}
if (CLIPS === 'spirit') { // flicker: 0.25 s, squeezed thin, then back (the renderer hides it in between)
	const a = mk('flicker', 0.25, false);
	Kf(a, 'root', 'scale', 0, [1, 1, 1], 'linear'); Kf(a, 'root', 'scale', 0.1, [0.15, 1.35, 0.15], 'linear'); Kf(a, 'root', 'scale', 0.25, [1, 1, 1], 'linear');
}
if (CLIPS === 'spirit') { // gaze: leans in, the head tilts far and stays, the arms come a little forward
	const L = 2, a = mk('gaze', L, true), w = t => TAU * t / L;
	loopKeys(a, 'body', 'rotation', L, 4, t => [8 + 0.5 * Math.sin(w(t)), 0, 0]);
	loopKeys(a, 'head', 'rotation', L, 4, t => [8, 0, 14 + Math.sin(w(t))]);
	loopKeys(a, 'arm_l', 'rotation', L, 4, t => [14, 0, 4]);
	loopKeys(a, 'arm_r', 'rotation', L, 4, t => [14, 0, -4]);
}
if (CLIPS === 'spirit') { // point (touch): the right arm swings up forward and reaches, holds, drops back
	const a = mk('point', 1.6, false);
	[[0, [0, 0, 0]], [0.4, [80, -10, -6]], [1.15, [80, -10, -6]], [1.6, [0, 0, 0]]].forEach(([t, v]) => Kf(a, 'arm_r', 'rotation', t, v));
	[[0, [0, 0, 0]], [0.4, [12, 0, 0]], [1.15, [12, 0, 0]], [1.6, [0, 0, 0]]].forEach(([t, v]) => Kf(a, 'forearm_r', 'rotation', t, v));
	[[0, [0, 0, 3]], [0.4, [4, -10, 8]], [1.15, [4, -10, 8]], [1.6, [0, 0, 3]]].forEach(([t, v]) => Kf(a, 'head', 'rotation', t, v));
}
if (CLIPS === 'spirit') { // cast: both arms open wide with their cape strips, the body arches back, then all settles
	const a = mk('cast', 1.0, false);
	for (const [b, s] of [['arm_l', 1], ['arm_r', -1]]) [[0, [0, 0, 0]], [0.3, [-15, 0, s * 60]], [0.65, [-15, 0, s * 60]], [1.0, [0, 0, 0]]].forEach(([t, v]) => Kf(a, b, 'rotation', t, v));
	for (const [b, s] of [['cape_l', 1], ['cape_r', -1]]) [[0, [0, 0, 0]], [0.3, [-8, 0, s * 25]], [0.65, [-8, 0, s * 25]], [1.0, [0, 0, 0]]].forEach(([t, v]) => Kf(a, b, 'rotation', t, v));
	[[0, [0, 0, 0]], [0.3, [-10, 0, 0]], [0.65, [-10, 0, 0]], [1.0, [0, 0, 0]]].forEach(([t, v]) => Kf(a, 'body', 'rotation', t, v));
	[[0, [1, 1, 1]], [0.3, [1.15, 1.15, 1.15]], [0.65, [1.15, 1.15, 1.15]], [1.0, [1, 1, 1]]].forEach(([t, v]) => Kf(a, 'halo', 'scale', t, v));
}

if (CLIPS === 'seeker') {
	{ // walk: a tripod gait (front and back leg of one side with the middle leg of the other), the body bobs
		const L = 0.5, a = mk('walk', L, true), w = t => TAU * t / L;
		for (const s of ['l', 'r']) for (let i = 0; i < 3; i++) {
			const ph = (s === 'l') === (i !== 1) ? 0 : Math.PI, sg = s === 'l' ? 1 : -1;
			loopKeys(a, 'leg_' + s + i, 'rotation', L, 8, t => [0, 20 * Math.sin(w(t) + ph), sg * 14 * Math.max(0, Math.cos(w(t) + ph))]);
		}
		loopKeys(a, 'body', 'position', L, 8, t => [0, 0.25 * Math.abs(Math.sin(w(t))), 0]);
		loopKeys(a, 'body', 'rotation', L, 8, t => [0, 0, 3 * Math.sin(w(t))]);
	}
	{ // idle: breathes, the legs twitch now and then
		const L = 2, a = mk('idle', L, true), w = t => TAU * t / L;
		loopKeys(a, 'body', 'scale', L, 8, t => [1 + 0.03 * Math.sin(w(t)), 1 - 0.03 * Math.sin(w(t)), 1 + 0.03 * Math.sin(w(t))]);
		for (const s of ['l', 'r']) for (let i = 0; i < 3; i++) loopKeys(a, 'leg_' + s + i, 'rotation', L, 8, t => [0, 5 * Math.sin(w(t) * 2 + i + (s === 'l' ? 0 : 2)), 0]);
	}
}
if (CLIPS === 'bubble') { // idle: the film wobbles, the spark turns
	const L = 2, a = mk('idle', L, true), w = t => TAU * t / L;
	loopKeys(a, 'shell', 'scale', L, 8, t => [1 + 0.05 * Math.sin(w(t)), 1 - 0.05 * Math.sin(w(t)), 1 + 0.05 * Math.cos(w(t))]);
	for (let i = 0; i <= 8; i++) Kf(a, 'core', 'rotation', i * L / 8, [0, 360 * i / 8, 0], 'linear');
}
if (CLIPS === 'coin') { // spin: a full turn round the vertical axis, seamless
	const L = 0.5, a = mk('spin', L, true);
	for (let i = 0; i <= 8; i++) Kf(a, 'coin', 'rotation', i * L / 8, [0, 360 * i / 8, 0], 'linear');
}

// ---------------------------------------------------------------- write
Project.visible_box = JOB.box || (SCULPT ? [3.4, 7.6, 2] : [5.6, 5.4, 2]);
const geo = Codecs.bedrock.compile(), geoText = typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t');
Blockbench.writeFile(ASSETS + 'geo\\' + NAME + '.geo.json', { content: geoText });
Blockbench.writeFile(ASSETS + 'animations\\' + NAME + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
Blockbench.writeFile(ASSETS + 'textures\\' + TEXDIR + NAME + '.png', { content: tex.getDataURL(), savetype: 'image' });
Blockbench.writeFile(ASSETS + 'textures\\' + TEXDIR + NAME + '_glow.png', { content: Texture.all.find(t => t.name.includes('_glow')).getDataURL(), savetype: 'image' });
const path = ROOT + 'blockbench\\' + NAME + '.bbmodel';
Blockbench.writeFile(path, { content: Codecs.project.compile() });
Project.save_path = path; Project.saved = true;
const count = {}; boxes.forEach(b => count[b.b] = (count[b.b] || 0) + 1);
return 'voxels ' + data.vox.length + ' cells ' + cell.size + ' cubes ' + boxes.length + ' faces ' + rects.length + ' atlas ' + AW + 'x' + AH + ' ' + JSON.stringify(count);
