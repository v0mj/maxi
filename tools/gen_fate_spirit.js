// Fate path spirit "Der Unausweichliche" (plan docs/superpowers/plans/2026-12-03-fate-path.md, task 3).
// Builds, paints, animates and exports the spirit in Blockbench from cubes, after the Meshy reference blockbench/ref/fate.glb
// (own design: tall thin figure, long charcoal coat with gold trim, stiff collar, smooth bone-white mask with one gold crack,
// hands folded behind the back, coat hem breaking into loose cubes). Run through the Blockbench MCP eval_code:
//
//   const txt = await new Promise(r => Blockbench.read(['C:\\Users\\v0mj\\Pictures\\Magic mod\\tools\\gen_fate_spirit.js'], { readtype: 'text' }, f => r(f[0].content)));
//   const AF = Object.getPrototypeOf(async function () {}).constructor;
//   return await new AF(txt)();
//
// Writes blockbench/fate_spirit.bbmodel, geo/fate_spirit.geo.json, animations/fate_spirit.animation.json,
// textures/entity/fate_spirit.png and fate_spirit_glow.png (only the gold: trim, buttons, the crack).
// Units 1/16 block, y up, ground at y = 0, front = -z, 42 px tall. Clips: idle (loop), flicker, gaze (loop), point, cast.
// Paint: a 64x64 atlas of small tiles (coat, trim, cuff, vest, ash, mask, glove, dark, boot); every face of a cube kind points
// at its tile. Blockbench canvases only, no raw PNG writing.
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const NAME = 'fate_spirit';
const D = Math.PI / 180;
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }
const r3 = v => Math.round(v * 1000) / 1000;

// ---------------------------------------------------------------- vectors and rotations (Blockbench: v' = Rz Ry Rx v)
const V = {
	add: (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]],
	sub: (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]],
	mul: (a, k) => [a[0] * k, a[1] * k, a[2] * k],
	dot: (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2],
	cross: (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]],
	len: a => Math.hypot(a[0], a[1], a[2]),
	norm: a => { const l = Math.hypot(a[0], a[1], a[2]) || 1; return [a[0] / l, a[1] / l, a[2] / l]; },
	lerp: (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t],
};
const IDM = [[1, 0, 0], [0, 1, 0], [0, 0, 1]];
const rotX = a => { const c = Math.cos(a * D), s = Math.sin(a * D); return [[1, 0, 0], [0, c, -s], [0, s, c]]; };
const rotY = a => { const c = Math.cos(a * D), s = Math.sin(a * D); return [[c, 0, s], [0, 1, 0], [-s, 0, c]]; };
const rotZ = a => { const c = Math.cos(a * D), s = Math.sin(a * D); return [[c, -s, 0], [s, c, 0], [0, 0, 1]]; };
const mm = (A, B) => A.map(r => [0, 1, 2].map(j => r[0] * B[0][j] + r[1] * B[1][j] + r[2] * B[2][j]));
const mv = (M, v) => [0, 1, 2].map(i => M[i][0] * v[0] + M[i][1] * v[1] + M[i][2] * v[2]);
function euler(M) {
	const sb = -M[2][0];
	let a, b, c;
	if (Math.abs(sb) < 0.99999) { b = Math.asin(sb); a = Math.atan2(M[2][1], M[2][2]); c = Math.atan2(M[1][0], M[0][0]); }
	else { b = sb > 0 ? Math.PI / 2 : -Math.PI / 2; a = 0; c = Math.atan2(-M[0][1], M[1][1]); }
	return [r3(a / D), r3(b / D), r3(c / D)];
}
/** A rotation whose local +y points along yd and whose local +z leans towards hint. */
function basisFromY(yd, hint = [0, 0, 1]) {
	const y = V.norm(yd);
	let z = V.sub(hint, V.mul(y, V.dot(hint, y)));
	if (V.len(z) < 1e-3) { const alt = Math.abs(y[0]) < 0.9 ? [1, 0, 0] : [0, 0, 1]; z = V.sub(alt, V.mul(y, V.dot(alt, y))); }
	z = V.norm(z);
	const x = V.cross(y, z);
	return [[x[0], y[0], z[0]], [x[1], y[1], z[1]], [x[2], y[2], z[2]]];
}

// ---------------------------------------------------------------- scene helpers
let n = 0;
const G = {};
function grp(name, origin, parent) {
	const g = new Group({ name, origin: origin.map(r3), rotation: [0, 0, 0] });
	g.addTo(parent || undefined);
	g.init();
	G[name] = g;
	return g;
}
/** An axis-aligned box from its centre and size (optionally turned by M about its centre). kind picks the paint tile. */
function box(g, kind, c, size, M) {
	const cube = new Cube({ name: kind + '_' + (n++), from: [0, 1, 2].map(i => r3(c[i] - size[i] / 2)), to: [0, 1, 2].map(i => r3(c[i] + size[i] / 2)),
		origin: c.map(r3), rotation: M ? euler(M) : [0, 0, 0], box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
/** A limb segment from p0 to p1, w wide and d deep (local x / z), its front looking towards hint. */
function seg(g, kind, p0, p1, w, d, hint = [0, 0, -1]) {
	const dir = V.sub(p1, p0);
	return box(g, kind, V.lerp(p0, p1, 0.5), [w, V.len(dir), d], basisFromY(dir, hint));
}

// ---------------------------------------------------------------- the figure
function build() {
	const root = grp('root', [0, 0, 0]);
	// legs and boots, mostly hidden under the coat
	for (const s of [-1, 1]) {
		const leg = grp(s < 0 ? 'leg_r' : 'leg_l', [s * 1.1, 16, 0], root);
		box(leg, 'coat', [s * 1.1, 9.5, 0], [1.7, 13, 1.7]);
		box(leg, 'boot', [s * 1.1, 1.5, -0.25], [2, 3, 2.6]);
	}
	const body = grp('body', [0, 22, 0], root);
	// torso: waist, chest, shoulder line, the dark vest in the open front
	box(body, 'coat', [0, 25.5, 0], [5.4, 5, 3.2]);
	box(body, 'coat', [0, 31, 0], [6.6, 6, 3.6]);
	box(body, 'coat', [0, 33.9, 0], [8.2, 1.4, 3.8]);
	box(body, 'vest', [0, 28.5, -1.75], [2.2, 11, 0.4]);
	// lapels: two gold-edged strips down the front of the chest
	box(body, 'trimR', [-1.6, 30.5, -1.95], [1.1, 7, 0.4], rotZ(-6));
	box(body, 'trimL', [1.6, 30.5, -1.95], [1.1, 7, 0.4], rotZ(6));
	// the stiff, tall collar, open at the front
	box(body, 'coat', [0, 35.6, 1.9], [4.6, 4.4, 0.6], rotX(-8));
	for (const s of [-1, 1]) box(body, s < 0 ? 'trimR' : 'trimL', [s * 2.25, 35.6, 0.3], [0.6, 4.4, 3.4], rotZ(-s * 9));
	box(body, 'dark', [0, 35.2, 0.2], [1.4, 1.6, 1.4]);
	// the coat skirt: three tiers of panels, each wider and deeper, open at the front; panels are bones so they can breathe
	const tiers = [[23, 17.5, 2.8, 1.8], [17.5, 11.5, 3.6, 2.5], [11.5, 6.5, 4.5, 3.2]];
	const panel = (name, pivot) => grp(name, pivot, body);
	const cl = panel('coat_l', [-1.4, 23, -1.6]), cr = panel('coat_r', [1.4, 23, -1.6]), cb = panel('coat_back', [0, 23, 1.6]);
	const csl = panel('coat_side_l', [-2.7, 23, 0]), csr = panel('coat_side_r', [2.7, 23, 0]);
	tiers.forEach(([y0, y1, hw, hd], i) => {
		// each panel leans out at the bottom (8 deg), so the tiers read as one flaring coat, not a stepped cake
		const yc = (y0 + y1) / 2, h = y0 - y1 + 1.4, gap = 0.5 + i * 0.35, A = 8;
		// front halves: inner edge trimmed in gold
		box(cl, 'trimR', [-(gap + (hw - gap) / 2), yc, -hd], [hw - gap, h, 0.7], rotX(A));
		box(cr, 'trimL', [gap + (hw - gap) / 2, yc, -hd], [hw - gap, h, 0.7], rotX(A));
		box(csl, 'coat', [-hw, yc, 0], [0.7, h, hd * 2], rotZ(-A));
		box(csr, 'coat', [hw, yc, 0], [0.7, h, hd * 2], rotZ(A));
		box(cb, 'coat', [0, yc, hd], [hw * 2, h, 0.7], rotX(-A));
	});
	// a ragged lower edge on the back and the sides: short tails of different length
	const r = rng(11);
	for (let k = 0; k < 7; k++) { const x = -4 + k * 1.33, l = 1 + r() * 2.2; box(cb, 'ash', [x, 6.5 - l / 2, 3.2], [1.2, l, 0.7]); }
	for (const [g, s] of [[csl, -1], [csr, 1]]) for (let k = 0; k < 4; k++) { const z = -2.4 + k * 1.6, l = 0.8 + r() * 1.8; box(g, 'ash', [s * 4.5, 6.5 - l / 2, z], [0.7, l, 1.3]); }
	// the hem breaking into loose cubes that hang in the air below it
	const hem = grp('hem', [0, 5, 0], root);
	for (let k = 0; k < 16; k++) {
		const a = r() * Math.PI * 2, rad = 3.2 + r() * 2, s = 0.5 + r() * 0.7;
		box(hem, 'ash', [Math.cos(a) * rad, 1.2 + r() * 4.2, Math.sin(a) * rad * 0.8 + 0.4], [s, s, s], mm(rotY(r() * 90), rotX(r() * 40)));
	}
	// arms: long, hanging down and back, hands folded behind the waist
	for (const s of [-1, 1]) {
		const side = s < 0 ? 'r' : 'l';
		const sh = [s * 4.3, 33.8, 0.2], el = [s * 4.6, 27.6, 1.5], hand = [s * 0.9, 23.6, 2.7];
		const arm = grp('arm_' + side, sh, body);
		seg(arm, 'coat', sh, el, 1.8, 1.9);
		const fore = grp('forearm_' + side, el, arm);
		const wrist = V.lerp(el, hand, 0.78);
		seg(fore, 'coat', el, wrist, 1.7, 1.8, [0, -1, 0]);
		seg(fore, 'cuff', V.lerp(el, hand, 0.66), wrist, 1.9, 2.0, [0, -1, 0]);
		seg(fore, 'glove', wrist, V.add(hand, [s * 0.2, 0, 0]), 1.6, 1.2, [0, -1, 0]);
	}
	// the head: small and dark at the back, the smooth bone-white oval mask in front
	const head = grp('head', [0, 35.5, 0], body);
	box(head, 'dark', [0, 38.6, 0.15], [3.6, 4.6, 3.4]);
	box(head, 'dark', [0, 41.1, 0.2], [2.8, 0.6, 2.8]);
	box(head, 'mask', [0, 38.7, -1.65], [2.6, 4.8, 0.4]);
	box(head, 'maskS', [0, 38.7, -1.55], [3.4, 3.6, 0.4]);
	box(head, 'maskS', [0, 38.7, -1.45], [3.8, 2.4, 0.4]);
}

// ---------------------------------------------------------------- paint
const T = { coat: [0, 0, 8, 8], trimR: [8, 0, 8, 8], trimL: [16, 0, 8, 8], cuff: [24, 0, 8, 8], vest: [32, 0, 8, 8], ash: [40, 0, 8, 8],
	mask: [0, 8, 8, 12], maskS: [8, 8, 8, 8], glove: [16, 8, 8, 8], dark: [24, 8, 8, 8], boot: [32, 8, 8, 8] };
const GOLD = '#D9B45A', GOLD_HI = '#F2D58A';
function put(ctx, x, y, col) { ctx.fillStyle = col; ctx.fillRect(x, y, 1, 1); }
// ---- soft shading (as in gen_life_painted.js): smooth value noise and a ramp dithered only at the band edges, so the
// tiles are calm gradients (lit from the top) and neighbouring pixels differ by one colour step at most; no per-pixel random
function hash(a, b, c) { let h = Math.imul(a * 374761393 + b * 668265263 + c * 2147483647, 1274126177); h ^= h >>> 13; h = Math.imul(h, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; }
const fade = t => t * t * (3 - 2 * t);
function vnoise(x, y, z) {
	const xi = Math.floor(x), yi = Math.floor(y), zi = Math.floor(z), xf = fade(x - xi), yf = fade(y - yi), zf = fade(z - zi);
	const L = (a, b, t) => a + (b - a) * t, c = (dx, dy, dz) => hash(xi + dx, yi + dy + 7919, zi + dz + 104729);
	return L(L(L(c(0, 0, 0), c(1, 0, 0), xf), L(c(0, 1, 0), c(1, 1, 0), xf), yf), L(L(c(0, 0, 1), c(1, 0, 1), xf), L(c(0, 1, 1), c(1, 1, 1), xf), yf), zf);
}
const fbm = (x, y, z, s) => 0.65 * vnoise(x / s, y / s, z / s) + 0.35 * vnoise(x / (s / 2) + 31, y / (s / 2), z / (s / 2));
// no Bayer dither here: the tiles are stretched over whole faces, a dither checker would grow into big blotchy pixels
const ramp = (pal, t) => pal[Math.max(0, Math.min(pal.length - 1, Math.floor(Math.max(0, Math.min(0.999, t)) * pal.length)))];
function paint() {
	const W = 64, mk = () => { const c = document.createElement('canvas'); c.width = W; c.height = W; return c; };
	const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), gl = gv.getContext('2d');
	/** A tile shaded from t0 (top) to t1 (bottom) over pal (index 0 first), a little soft noise (seed s) bends the band edges;
	 *  folds > 0 adds soft lengthwise fold shadows (one gentle wave across the tile). */
	const soft = (rc, pal, t0, t1, s, folds = 0) => {
		const [X, Y, Wd, H] = rc;
		for (let j = 0; j < H; j++) for (let i = 0; i < Wd; i++)
			put(ctx, X + i, Y + j, ramp(pal, t0 + (t1 - t0) * (j + 0.5) / H + folds * Math.sin((i + 0.5) / Wd * Math.PI * 2) + 0.1 * (fbm(i, j, s, 3) - 0.5)));
	};
	const gold = (x, y, hi) => { put(ctx, x, y, hi ? GOLD_HI : GOLD); put(gl, x, y, hi ? GOLD_HI : GOLD); };
	// coat: lighter at the top, darker at the hem, soft lengthwise folds; every coat-based tile shares it so the seams match
	const COAT = ['#34343C', '#2A2A31', '#202026']; // light .. dark; mostly the middle tone
	const coat = rc => soft(rc, COAT, 0.3, 0.72, 1, 0.1);
	coat(T.coat);
	coat(T.trimR); for (let j = 0; j < 8; j++) gold(T.trimR[0] + 7, j, j % 3 === 0);
	coat(T.trimL); for (let j = 0; j < 8; j++) gold(T.trimL[0], j, j % 3 === 0);
	coat(T.cuff); for (let i = 0; i < 8; i++) { gold(T.cuff[0] + i, 0, i % 3 === 0); gold(T.cuff[0] + i, 2); }
	soft(T.vest, ['#131316', '#0F0F12'], 0.2, 0.85, 2); for (const j of [1, 4, 7]) gold(T.vest[0] + 3, j, true), gold(T.vest[0] + 4, j);
	soft(T.ash, ['#2A2A30', '#33333A', '#3C3C44', '#4A4A52'], 0.05, 0.95, 3); // dark at the coat, paler where it falls to ash
	{ // mask: bone white, a faint shade ring inside the rim (sides and chin), one jagged gold crack from the brow down to the left cheek
		const [X, Y, Wd, H] = T.mask;
		for (let j = 0; j < H; j++) for (let i = 0; i < Wd; i++) {
			const rim = i === 0 || i === Wd - 1 || j === 0 || j === H - 1, ring = i === 1 || i === Wd - 2 || j === H - 2;
			put(ctx, X + i, Y + j, rim ? '#CFC9BC' : ring ? '#DED9CE' : '#E8E4DA');
		}
		const crack = [[4, 0], [4, 1], [5, 2], [4, 3], [4, 4], [3, 5], [3, 6], [2, 7], [3, 8], [2, 9]];
		crack.forEach(([i, j], k) => gold(X + i, Y + j, k % 2 === 0));
		gold(X + 5, Y + 3); gold(X + 6, Y + 4);
	}
	{ const [X, Y, Wd, H] = T.maskS; for (let j = 0; j < H; j++) for (let i = 0; i < Wd; i++) put(ctx, X + i, Y + j, (i === 0 || i === Wd - 1) ? '#CFC9BC' : '#E2DED3'); }
	{ const [X, Y, Wd, H] = T.glove; for (let j = 0; j < H; j++) for (let i = 0; i < Wd; i++) put(ctx, X + i, Y + j, (i % 3 === 2) ? '#BDB7AA' : '#D8D3C7'); }
	soft(T.dark, ['#1B1B20', '#141418'], 0.2, 0.85, 4);
	soft(T.boot, ['#0E0E11', '#09090B'], 0.2, 0.85, 5); gold(T.boot[0] + 3, T.boot[1] + 2); gold(T.boot[0] + 4, T.boot[1] + 2, true);

	Project.texture_width = W; Project.texture_height = W;
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: NAME + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	new Texture({ name: NAME + '_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
	const uv = rc => [rc[0], rc[1], rc[0] + rc[2], rc[1] + rc[3]];
	for (const c of Cube.all) {
		const kind = c.name.split('_')[0];
		for (const d of ['north', 'south', 'east', 'west', 'up', 'down']) {
			let rc = T[kind] || T.coat;
			// trims only show gold on the front; their other faces are plain coat, the mask only faces forward
			if ((kind === 'trimR' || kind === 'trimL') && d !== 'north') rc = T.coat;
			if ((kind === 'mask' || kind === 'maskS') && d !== 'north') rc = T.maskS;
			if (kind === 'cuff' && (d === 'up' || d === 'down')) rc = T.coat;
			c.faces[d].uv = uv(rc);
			c.faces[d].texture = tex.uuid;
		}
	}
	Canvas.updateAll();
}

// ---------------------------------------------------------------- clips
const seen = new Set();
function K(a, bone, ch, t, v, interp = 'catmullrom') {
	const g = G[bone];
	if (!g) throw new Error('no bone ' + bone);
	t = r3(t);
	const id = a.name + '|' + bone + '|' + ch + '|' + t;
	if (seen.has(id)) return;
	seen.add(id);
	a.getBoneAnimator(g).addKeyframe({ channel: ch, time: t, interpolation: interp, data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }] });
}
/** Samples f(t) -> [x, y, z] at N+1 even steps of a loop of length L (first and last key equal: seamless). */
function loopKeys(a, bone, ch, L, N, f) { for (let i = 0; i <= N; i++) { const t = i * L / N; K(a, bone, ch, t, f(i === N ? 0 : t)); } }
function clips() {
	Animation.all.slice().forEach(a => a.remove(false));
	const mk = (name, length, loop) => new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 100 }).add(false);
	const TAU = Math.PI * 2;
	{ // idle: floats and breathes, calm; head a little tilted, the coat sways late behind the body
		const L = 4, a = mk('idle', L, true), w = t => TAU * t / L;
		loopKeys(a, 'body', 'position', L, 8, t => [0, 0.5 + 0.4 * Math.sin(w(t)), 0]);
		loopKeys(a, 'body', 'rotation', L, 8, t => [1.5 * Math.sin(w(t) + 1), 0, 1.2 * Math.sin(w(t) * 0.5 * 2)]);
		loopKeys(a, 'head', 'rotation', L, 8, t => [2 * Math.sin(w(t) + 2), 3 * Math.sin(w(t) * 0.5 * 2 + 0.5), 7 + 1.5 * Math.sin(w(t))]);
		for (const [b, ph, s] of [['coat_l', 0.8, 1], ['coat_r', 1.2, 1], ['coat_back', 1.6, -1], ['coat_side_l', 1.0, 1], ['coat_side_r', 1.4, 1]])
			loopKeys(a, b, 'rotation', L, 8, t => [s * 3 * Math.sin(w(t) - ph), 0, (b.endsWith('_l') ? -1 : b.endsWith('_r') ? 1 : 0) * 2 * (0.5 + 0.5 * Math.sin(w(t) - ph))]);
		loopKeys(a, 'hem', 'position', L, 8, t => [0, 0.3 + 0.4 * Math.sin(w(t) - 0.6), 0]);
		loopKeys(a, 'hem', 'rotation', L, 8, t => [0, 360 * t / L * 0 + 8 * Math.sin(w(t)), 0]);
		loopKeys(a, 'arm_l', 'rotation', L, 4, t => [1 * Math.sin(w(t)), 0, 0]);
		loopKeys(a, 'arm_r', 'rotation', L, 4, t => [1 * Math.sin(w(t)), 0, 0]);
	}
	{ // flicker: 0.25 s, squeezed thin and tall, the hem cubes thrown out, then back (the renderer hides it in between)
		const a = mk('flicker', 0.25, false);
		K(a, 'root', 'scale', 0, [1, 1, 1], 'linear'); K(a, 'root', 'scale', 0.1, [0.15, 1.35, 0.15], 'linear'); K(a, 'root', 'scale', 0.25, [1, 1, 1], 'linear');
		K(a, 'hem', 'scale', 0, [1, 1, 1], 'linear'); K(a, 'hem', 'scale', 0.1, [2.4, 1.6, 2.4], 'linear'); K(a, 'hem', 'scale', 0.25, [1, 1, 1], 'linear');
		K(a, 'hem', 'position', 0, [0, 0, 0], 'linear'); K(a, 'hem', 'position', 0.1, [0, 3, 0], 'linear'); K(a, 'hem', 'position', 0.25, [0, 0, 0], 'linear');
	}
	{ // gaze: leans in, the head tilts far to one side and stays there; barely breathing
		const L = 2, a = mk('gaze', L, true), w = t => TAU * t / L;
		loopKeys(a, 'body', 'rotation', L, 4, t => [7 + 0.5 * Math.sin(w(t)), 0, 0]);
		loopKeys(a, 'body', 'position', L, 4, t => [0, 0.5 + 0.15 * Math.sin(w(t)), -0.6]);
		loopKeys(a, 'head', 'rotation', L, 4, t => [9, 0, 18 + 1 * Math.sin(w(t))]);
		loopKeys(a, 'coat_back', 'rotation', L, 4, t => [-5, 0, 0]);
	}
	{ // point: the right arm comes slowly round and forward, a long finger of a gesture, held, then back behind the back
		const a = mk('point', 1.6, false);
		const arm = [[0, [0, 0, 0]], [0.45, [95, -18, -12]], [1.15, [95, -18, -12]], [1.6, [0, 0, 0]]];
		const fore = [[0, [0, 0, 0]], [0.45, [60, 35, 0]], [1.15, [60, 35, 0]], [1.6, [0, 0, 0]]];
		arm.forEach(([t, v]) => K(a, 'arm_r', 'rotation', t, v)); fore.forEach(([t, v]) => K(a, 'forearm_r', 'rotation', t, v));
		[[0, [0, 0, 7]], [0.45, [6, -10, 14]], [1.15, [6, -10, 14]], [1.6, [0, 0, 7]]].forEach(([t, v]) => K(a, 'head', 'rotation', t, v));
	}
	{ // cast: both arms rise and open, palms out, then fold back behind the back
		const a = mk('cast', 1.0, false);
		for (const [b, s] of [['arm_l', 1], ['arm_r', -1]]) {
			[[0, [0, 0, 0]], [0.3, [150, 0, s * 28]], [0.65, [150, 0, s * 28]], [1.0, [0, 0, 0]]].forEach(([t, v]) => K(a, b, 'rotation', t, v));
			[[0, [0, 0, 0]], [0.3, [70, s * -20, 0]], [0.65, [70, s * -20, 0]], [1.0, [0, 0, 0]]].forEach(([t, v]) => K(a, 'fore' + b, 'rotation', t, v));
		}
		[[0, [0, 0, 0]], [0.3, [-6, 0, 0]], [0.65, [-6, 0, 0]], [1.0, [0, 0, 0]]].forEach(([t, v]) => K(a, 'body', 'rotation', t, v));
		[[0, [0, 0, 7]], [0.3, [-14, 0, 0]], [0.65, [-14, 0, 0]], [1.0, [0, 0, 7]]].forEach(([t, v]) => K(a, 'head', 'rotation', t, v));
	}
}

// ---------------------------------------------------------------- run
const old = ModelProject.all.find(p => p.name === NAME);
if (old) { old.select(); Project.saved = true; await old.close(true); }
newProject(Formats.bedrock);
Project.name = NAME; Project.model_identifier = NAME; Project.geometry_name = NAME;
Project.box_uv = false;
build();
paint();
clips();
Project.visible_box = [2, 3, 1.5];
const geo = Codecs.bedrock.compile(), geoText = typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t');
Blockbench.writeFile(ASSETS + 'geo\\' + NAME + '.geo.json', { content: geoText });
Blockbench.writeFile(ASSETS + 'animations\\' + NAME + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
const solid = Texture.all.find(t => !t.name.includes('_glow')), glow = Texture.all.find(t => t.name.includes('_glow'));
Blockbench.writeFile(ASSETS + 'textures\\entity\\' + NAME + '.png', { content: solid.getDataURL(), savetype: 'image' });
Blockbench.writeFile(ASSETS + 'textures\\entity\\' + NAME + '_glow.png', { content: glow.getDataURL(), savetype: 'image' });
const path = ROOT + 'blockbench\\' + NAME + '.bbmodel';
Blockbench.writeFile(path, { content: Codecs.project.compile() });
Project.save_path = path; Project.saved = true;
// self-check: the bones the renderer and the clips need, and no empty clip
const bones = JSON.parse(geoText)['minecraft:geometry'][0].bones.map(b => b.name);
const need = ['root', 'body', 'head', 'arm_l', 'arm_r', 'forearm_l', 'forearm_r', 'coat_l', 'coat_r', 'coat_back', 'hem'];
const miss = need.filter(b => !bones.includes(b));
if (miss.length) throw new Error('missing bones ' + miss.join(','));
const clipInfo = Animation.all.map(a => a.name + ':' + Object.values(a.animators).reduce((s, an) => s + (an.keyframes ? an.keyframes.length : 0), 0));
if (clipInfo.some(c => c.endsWith(':0'))) throw new Error('empty clip ' + clipInfo.join(' '));
return 'bones ' + bones.length + ' cubes ' + Cube.all.length + ' clips ' + clipInfo.join(' ');
