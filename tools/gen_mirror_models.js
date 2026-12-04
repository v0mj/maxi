// The Mirror path's liquid-chrome objects (plan docs/superpowers/plans/2026-12-03-mirror-path.md, Models): the parry disc,
// a droplet that stretches into a blade, the mirror wall, the lance, a prison panel, the mastery's arm blade, a puddle and a
// crown splash. In game they are drawn with the chrome shader (maxi:mirror/chrome), which makes the reflection itself: the
// texture here is only a light/dark mask (15 % of the look) and the alpha cutout. Organic shapes come from overlapping
// rounded blobs, so the metal reads as liquid, never as boxes.
// Run through the Blockbench MCP eval_code (Blockbench.read this file, run it as an AsyncFunction); MIR_ONLY = ['disc', ...]
// limits the run. Each model: geo/mirror_<m>.geo.json, animations/mirror_<m>.animation.json, textures/entity/mirror_<m>.png,
// blockbench/mirror/<m>.bbmodel. Units 1/16 block, y up, front = -z. Blockbench canvases only, no raw PNG writing.
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const r3 = v => Math.round(v * 1000) / 1000;
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }

let G = {}, n = 0, seen = new Set();
function grp(name, origin, parent) {
	const g = new Group({ name, origin: origin.map(r3), rotation: [0, 0, 0] });
	g.addTo(parent || undefined);
	g.init();
	G[name] = g;
	return g;
}
/** A box from its centre and size, turned by rot (degrees, about its centre). kind (name before '_') picks the tile. */
function box(g, kind, c, size, rot) {
	const cube = new Cube({ name: kind + '_' + (n++), from: [0, 1, 2].map(i => r3(c[i] - size[i] / 2)), to: [0, 1, 2].map(i => r3(c[i] + size[i] / 2)),
		origin: c.map(r3), rotation: (rot || [0, 0, 0]).map(r3), box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}
/** A rounded voxel bead: a core and three crossing slabs, radius r (stretched by s = [sx, sy, sz]). */
function blob(g, kind, c, r, s = [1, 1, 1], rot) {
	box(g, kind, c, [1.55 * r * s[0], 1.55 * r * s[1], 1.55 * r * s[2]], rot);
	box(g, kind, c, [2 * r * s[0], 1.1 * r * s[1], 1.1 * r * s[2]], rot);
	box(g, kind, c, [1.1 * r * s[0], 2 * r * s[1], 1.1 * r * s[2]], rot);
	box(g, kind, c, [1.1 * r * s[0], 1.1 * r * s[1], 2 * r * s[2]], rot);
}
function K(a, bone, ch, t, v, interp = 'linear') {
	t = r3(t);
	const id = a.name + '|' + bone + '|' + ch + '|' + t;
	if (seen.has(id)) return;
	seen.add(id);
	a.getBoneAnimator(G[bone]).addKeyframe({ channel: ch, time: t, interpolation: interp, data_points: [{ x: r3(v[0]), y: r3(v[1]), z: r3(v[2]) }] });
}
const clip = (name, length, loop) => new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 100 }).add(false);
function spin(a, bone, axis, L, turns) {
	const steps = Math.abs(turns) * 4;
	for (let i = 0; i <= steps; i++) { const v = [0, 0, 0]; v[axis] = 90 * i * Math.sign(turns); K(a, bone, 'rotation', L * i / steps, v); }
}
function loopKeys(a, bone, ch, L, N, f, interp = 'catmullrom') { for (let i = 0; i <= N; i++) { const t = i * L / N; K(a, bone, ch, t, f(i === N ? 0 : t), interp); } }
const TAU = Math.PI * 2;

// ---------------------------------------------------------------- painting: one shared silver mask atlas
function put(ctx, x, y, col) { ctx.fillStyle = col; ctx.fillRect(x, y, 1, 1); }
// Tiles are stretched over whole faces, so they are soft gradients, never per-pixel random (random pixels grow into blotches):
// neighbouring tile pixels differ by one colour step at most.
const TILES = {
	// mid: soft vertical banding (one smooth wave across the tile, phase per model), so the shader's 15 % detail shows flowing streaks
	m: (ctx, x0, y0, r) => {
		const ph = r() * TAU;
		for (let i = 0; i < 8; i++) { const b = 0.5 + 0.38 * Math.sin(i / 8 * TAU + ph); for (let j = 0; j < 8; j++) put(ctx, x0 + i, y0 + j, b < 0.25 ? '#A8AEB8' : b > 0.8 ? '#D4D9E0' : '#BCC2CB'); }
	},
	// underside: lighter at the top edge, darker below
	d: (ctx, x0, y0) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x0 + i, y0 + j, j < 4 ? '#70767F' : '#5E646E'); },
	// highlight: bright, a soft grey band only along the bottom edge
	h: (ctx, x0, y0) => { for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) put(ctx, x0 + i, y0 + j, j < 6 ? '#F0F3F7' : '#E2E6EC'); },
};
function paint(name) {
	const W = 32, cv = document.createElement('canvas');
	cv.width = cv.height = W;
	const ctx = cv.getContext('2d'), r = rng(name.length * 131 + 7), at = {};
	Object.keys(TILES).forEach((k, i) => { at[k] = [(i % 4) * 8, Math.floor(i / 4) * 8]; TILES[k](ctx, at[k][0], at[k][1], r); });
	Project.texture_width = W; Project.texture_height = W;
	Texture.all.slice().forEach(t => t.remove(false));
	const tex = new Texture({ name: 'mirror_' + name + '.png' }).fromDataURL(cv.toDataURL()).add(false);
	for (const c of Cube.all) {
		const p = at[c.name.split('_')[0]] || at.m;
		for (const d of ['north', 'south', 'east', 'west', 'up', 'down']) {
			// undersides darker, tops lighter: the mask follows the light the shader also gives
			const q = c.name.startsWith('m') && d === 'down' ? at.d : c.name.startsWith('m') && d === 'up' ? at.h : p;
			c.faces[d].uv = [q[0], q[1], q[0] + 8, q[1] + 8];
			c.faces[d].texture = tex.uuid;
		}
	}
	Canvas.updateAll();
}

// ---------------------------------------------------------------- the models
const M = {};

// the parry disc: a slightly convex round mirror held up in front (faces -z, centre at the origin), a thicker boss in the
// middle, a beaded rim (bone ring, wobbles) and a few drops hanging from the lower edge
M.disc = () => {
	const root = grp('disc', [0, 0, 0]);
	const R = 9.5;
	for (let y = -R + 0.75; y < R; y += 1.5) { const w = 2 * Math.sqrt(Math.max(0, R * R - y * y)); box(root, 'm', [0, y, 0], [w, 1.6, 1.2]); }
	for (let y = -5 + 0.75; y < 5; y += 1.5) { const w = 2 * Math.sqrt(Math.max(0, 25 - y * y)); box(root, 'h', [0, y, -0.55], [w, 1.6, 0.6]); }
	box(root, 'h', [0, 0, -0.9], [3, 3, 0.4], [0, 0, 45]);
	const ring = grp('ring', [0, 0, 0], root);
	for (let k = 0; k < 22; k++) { const t = k / 22 * TAU; blob(ring, 'm', [Math.cos(t) * R, Math.sin(t) * R, 0], 0.95 + (k % 3) * 0.12); }
	const drips = grp('drips', [0, -R, 0], root);
	[[-3.5, 1.6], [1.2, 2.6], [4.4, 1.1]].forEach(([x, len]) => {
		const y0 = -Math.sqrt(R * R - x * x);
		box(drips, 'm', [x, y0 - len / 2, 0], [0.7, len, 0.7]);
		blob(drips, 'm', [x, y0 - len - 0.4, 0], 0.55, [1, 1.3, 1]);
	});
	paint('disc');
	const a = clip('idle', 2, true);
	spin(a, 'ring', 2, 2, 1);
	loopKeys(a, 'disc', 'scale', 2, 4, t => { const s = 1 + 0.025 * Math.sin(TAU * t / 2); return [s, 2 - s, 1]; });
	loopKeys(a, 'drips', 'scale', 2, 4, t => [1, 1 + 0.25 * Math.sin(TAU * t / 2 + 1), 1]);
	const f = clip('form', 0.25, false);
	K(f, 'disc', 'scale', 0, [0.05, 0.05, 1]); K(f, 'disc', 'scale', 0.16, [1.12, 1.12, 1], 'catmullrom'); K(f, 'disc', 'scale', 0.25, [1, 1, 1], 'catmullrom');
};

// a chrome droplet flung from the hand that stretches into a blade in flight: bone drop (the bead), bone edge (diamond
// section, tapering to a point along -z), a liquid tail behind; clip stretch turns the bead into the blade
M.blade = () => {
	const root = grp('blade', [0, 0, 0]);
	const drop = grp('drop', [0, 0, 0], root);
	blob(drop, 'm', [0, 0, 0], 1.6);
	const blade = grp('edge', [0, 0, 0], root);
	[[1.9, 0.75, 3.5], [1.6, 0.65, 3], [1.2, 0.5, 3], [0.8, 0.4, 2.5], [0.45, 0.3, 2]].reduce((z, [w, th, len]) => {
		box(blade, 'm', [0, 0, z - len / 2], [w, th, len], [0, 0, 0]);
		box(blade, 'h', [0, 0.18, z - len / 2], [w * 0.35, th * 0.6, len], [0, 0, 0]);
		return z - len;
	}, 1);
	blob(blade, 'm', [0, 0, 2.2], 0.9, [0.8, 0.6, 1.6]);
	blob(blade, 'm', [0, 0, 3.8], 0.5, [0.7, 0.6, 1.4]);
	paint('blade');
	const a = clip('idle', 1, true);
	loopKeys(a, 'edge', 'scale', 1, 4, t => [1, 1, 1 + 0.04 * Math.sin(TAU * t)]);
	const s = clip('stretch', 0.25, false);
	K(s, 'drop', 'scale', 0, [1, 1, 1]); K(s, 'drop', 'scale', 0.25, [0.3, 0.3, 0.3], 'catmullrom');
	K(s, 'edge', 'scale', 0, [0.4, 0.4, 0.05]); K(s, 'edge', 'scale', 0.18, [1, 1, 1.1], 'catmullrom'); K(s, 'edge', 'scale', 0.25, [1, 1, 1], 'catmullrom');
};

// the mirror wall: five curved segments (bones seg_0..seg_4, pivots at the ground) on an arc that bows toward the caster,
// a wavy crest, drips running down the face, a pool at the foot; clips rise (surges up from the middle out), melt, idle
M.wall = () => {
	const root = grp('wall', [0, 0, 0]);
	const r = rng(11), RAD = 56;
	for (let i = 0; i < 5; i++) {
		const ang = (i - 2) * 16.5, t = ang * Math.PI / 180;
		const cx = Math.sin(t) * RAD, cz = RAD - Math.cos(t) * RAD;
		const seg = grp('seg_' + i, [cx, 0, cz], root);
		const H = 44 + (i === 2 ? 4 : i % 2 ? 2 : 0);
		box(seg, 'm', [cx, H / 2, cz], [16.6, H, 2.4], [0, -ang, 0]);
		box(seg, 'h', [cx, H / 2, cz - 1.25 * Math.cos(t)], [14, H - 4, 0.2], [0, -ang, 0]);
		// the crest: beads along the top, uneven, as if still flowing up
		for (let k = 0; k < 5; k++) {
			const u = (k - 2) * 3.4, px = cx + Math.cos(t) * u, pz = cz + Math.sin(t) * u;
			blob(seg, 'm', [px, H + 0.6 + r() * 1.6, pz], 1.5 + r() * 0.6, [1, 0.8, 0.9]);
		}
		// drips down the face
		for (let k = 0; k < 3; k++) {
			const u = (r() - 0.5) * 12, len = 6 + r() * 14, px = cx + Math.cos(t) * u, pz = cz + Math.sin(t) * u - 1.5 * Math.cos(t);
			box(seg, 'm', [px, H - len / 2 - 1, pz], [0.9, len, 0.8], [0, -ang, 0]);
			blob(seg, 'm', [px, H - len - 1.4, pz], 0.7, [1, 1.4, 1]);
		}
		// the foot: a pool the wall grows out of
		box(seg, 'm', [cx, 0.5, cz], [18, 1, 6], [0, -ang, 0]);
		box(seg, 'm', [cx, 1.3, cz], [17, 1.2, 4], [0, -ang, 0]);
	}
	paint('wall');
	const order = [2, 1, 3, 0, 4];
	const rise = clip('rise', 0.6, false);
	order.forEach((i, k) => {
		const d = k * 0.05, b = 'seg_' + i;
		K(rise, b, 'scale', 0, [1.2, 0.02, 1.2]); if (d > 0) K(rise, b, 'scale', d, [1.2, 0.02, 1.2]);
		K(rise, b, 'scale', d + 0.3, [0.95, 1.1, 0.95], 'catmullrom'); K(rise, b, 'scale', Math.min(0.6, d + 0.42), [1, 1, 1], 'catmullrom');
	});
	const melt = clip('melt', 0.7, false);
	order.slice().reverse().forEach((i, k) => {
		const d = k * 0.05, b = 'seg_' + i;
		K(melt, b, 'scale', 0, [1, 1, 1]); if (d > 0) K(melt, b, 'scale', d, [1, 1, 1]);
		K(melt, b, 'scale', Math.min(0.7, d + 0.45), [1.35, 0.02, 1.35], 'catmullrom');
	});
	const idle = clip('idle', 2, true);
	for (let i = 0; i < 5; i++) loopKeys(idle, 'seg_' + i, 'scale', 2, 4, t => [1, 1 + 0.012 * Math.sin(TAU * t / 2 + i * 1.1), 1]);
};

// the lance: the arm stretched into a 12 block liquid spike along -z, eight segments (bones seg_0..seg_7, pivots at their
// back ends) with a bead at every joint, a cuff at the wrist; clip grow shoots it out segment by segment
M.lance = () => {
	const root = grp('lance', [0, 0, 0]);
	blob(root, 'm', [0, 0, 0.8], 2.6, [1, 1, 1.2]);
	const L = 24;
	for (let i = 0; i < 8; i++) {
		const z0 = -i * L, seg = grp('seg_' + i, [0, 0, z0], root);
		const w0 = 3.4 - i * 0.3, w1 = 3.4 - (i + 1) * 0.3;
		const w = (w0 + w1) / 2;
		if (i < 7) {
			box(seg, 'm', [0, 0, z0 - L / 2], [w, w, L], [0, 0, 45]);
			box(seg, 'h', [0, w * 0.42, z0 - L / 2], [w * 0.35, 0.3, L * 0.96]);
			blob(seg, 'm', [0, 0, z0 - L], w1 * 0.62);
		} else {
			// the point: three tapering pieces and a fine needle
			[[w0, 9], [w0 * 0.66, 7], [w0 * 0.36, 5], [0.35, 3]].reduce((z, [s, len]) => { box(seg, 'm', [0, 0, z - len / 2], [s, s, len], [0, 0, 45]); return z - len; }, z0);
		}
	}
	paint('lance');
	const g = clip('grow', 0.3, false);
	for (let i = 0; i < 8; i++) {
		const b = 'seg_' + i, d = i * 0.03;
		K(g, b, 'scale', 0, [1.4, 1.4, 0.01]); if (d > 0) K(g, b, 'scale', d, [1.4, 1.4, 0.01]);
		K(g, b, 'scale', d + 0.06, [1.15, 1.15, 1.05], 'catmullrom'); K(g, b, 'scale', Math.min(0.3, d + 0.12), [1, 1, 1], 'catmullrom');
	}
	const idle = clip('idle', 1, true);
	for (let i = 0; i < 8; i++) loopKeys(idle, 'seg_' + i, 'scale', 1, 4, t => { const s = 1 + 0.04 * Math.sin(TAU * t - i * 0.8); return [s, s, 1]; });
};

// a prison panel: a tall mirror slab (pivot at the ground, face toward -z) with thick liquid edges, a beaded top and a
// rippling face (bone face); clips rise, melt, idle
M.panel = () => {
	const root = grp('panel', [0, 0, 0]);
	const r = rng(23), H = 40;
	box(root, 'm', [0, H / 2, 0], [16, H, 1.6]);
	box(root, 'm', [-8.2, H / 2, 0], [1.8, H + 1, 2.4]);
	box(root, 'm', [8.2, H / 2, 0], [1.8, H + 1, 2.4]);
	for (let k = 0; k < 6; k++) blob(root, 'm', [-7 + k * 2.8, H + 0.6 + r() * 1.4, 0], 1.4 + r() * 0.5, [1, 0.8, 1]);
	box(root, 'm', [0, 0.6, 0], [19, 1.2, 4]);
	const face = grp('face', [0, H / 2, -0.9], root);
	box(face, 'h', [0, H / 2, -0.9], [14, H - 3, 0.25]);
	for (let k = 0; k < 2; k++) { const x = -4 + k * 7 + r() * 2, len = 8 + r() * 10; box(root, 'm', [x, H - len / 2, -0.95], [0.8, len, 0.5]); blob(root, 'm', [x, H - len - 0.4, -0.95], 0.6, [1, 1.4, 1]); }
	paint('panel');
	const rise = clip('rise', 0.45, false);
	K(rise, 'panel', 'scale', 0, [1.25, 0.02, 1.25]); K(rise, 'panel', 'scale', 0.3, [0.95, 1.08, 0.95], 'catmullrom'); K(rise, 'panel', 'scale', 0.45, [1, 1, 1], 'catmullrom');
	const melt = clip('melt', 0.5, false);
	K(melt, 'panel', 'scale', 0, [1, 1, 1]); K(melt, 'panel', 'scale', 0.5, [1.4, 0.02, 1.4], 'catmullrom');
	const idle = clip('idle', 1.6, true);
	loopKeys(idle, 'face', 'scale', 1.6, 4, t => [1 + 0.015 * Math.sin(TAU * t / 1.6), 1 + 0.01 * Math.cos(TAU * t / 1.6), 1]);
};

// the mastery's arm blade: grows out of the hand (origin = hand, blade along -y, edge toward -z), a sleeve of liquid metal
// over the hand, a long curved blade; clip form runs it out of the hand
M.arm_blade = () => {
	const root = grp('arm_blade', [0, 0, 0]);
	blob(root, 'm', [0, 0.5, 0], 2.5, [1, 1.3, 1]);
	box(root, 'm', [0, 3, 0], [4.4, 4, 4.4]);
	const blade = grp('steel', [0, -1.5, 0], root);
	const segs = [[3.4, 4], [3.1, 4], [2.7, 4], [2.2, 3.5], [1.6, 3], [0.9, 2.5], [0.4, 2]];
	let y = -1.5, x = 0, rot = 0;
	for (const [w, len] of segs) {
		box(blade, 'm', [x, y - len / 2, -w * 0.15], [0.8, len + 0.3, w], [rot, 0, 0]);
		box(blade, 'h', [x, y - len / 2, -w * 0.5 - 0.05], [0.5, len + 0.3, 0.3], [rot, 0, 0]);
		y -= len * Math.cos(rot * Math.PI / 180); rot += 3.5;
	}
	paint('arm_blade');
	const f = clip('form', 0.25, false);
	K(f, 'steel', 'scale', 0, [1, 0.02, 1]); K(f, 'steel', 'scale', 0.18, [1, 1.1, 1], 'catmullrom'); K(f, 'steel', 'scale', 0.25, [1, 1, 1], 'catmullrom');
	const idle = clip('idle', 1, true);
	loopKeys(idle, 'steel', 'scale', 1, 4, t => [1, 1 + 0.015 * Math.sin(TAU * t), 1]);
};

// a puddle: flat, irregular, a few raised beads and satellite drops (forming, melting, flowing); bone ripple is a ring
// that runs outward in idle
M.puddle = () => {
	const root = grp('puddle', [0, 0, 0]);
	const r = rng(37);
	for (let k = 0; k < 9; k++) {
		const t = k / 9 * TAU + r() * 0.4, d = k === 0 ? 0 : 3 + r() * 4, s = 8 + r() * 5;
		box(root, 'm', [Math.cos(t) * d, 0.3, Math.sin(t) * d], [s, 0.6, s * (0.7 + r() * 0.4)], [0, r() * 90, 0]);
	}
	for (let k = 0; k < 4; k++) { const t = r() * TAU, d = r() * 3; blob(root, 'm', [Math.cos(t) * d, 0.8, Math.sin(t) * d], 1.2 + r(), [1.4, 0.45, 1.4]); }
	for (let k = 0; k < 6; k++) { const t = r() * TAU, d = 9 + r() * 3; blob(root, 'm', [Math.cos(t) * d, 0.35, Math.sin(t) * d], 0.6 + r() * 0.4, [1, 0.6, 1]); }
	const ripple = grp('ripple', [0, 0, 0], root);
	for (let k = 0; k < 16; k++) { const t = k / 16 * TAU; box(ripple, 'h', [Math.cos(t) * 5, 0.7, Math.sin(t) * 5], [2.2, 0.25, 0.5], [0, -k * 22.5 + 90, 0]); }
	paint('puddle');
	const a = clip('idle', 1.2, true);
	K(a, 'ripple', 'scale', 0, [0.4, 1, 0.4]); K(a, 'ripple', 'scale', 1.2, [1.6, 1, 1.6]);
	loopKeys(a, 'puddle', 'scale', 1.2, 4, t => { const s = 1 + 0.02 * Math.sin(TAU * t / 1.2); return [s, 1, s]; });
};

// a crown splash: a ring at the ground, twelve spikes leaning out with a bead on each tip; clip burst throws it up and lets
// it fall back (pivot on the ground)
M.splash = () => {
	const root = grp('splash', [0, 0, 0]);
	const crown = grp('crown', [0, 0, 0], root);
	const r = rng(41);
	for (let k = 0; k < 14; k++) { const t = k / 14 * TAU; box(crown, 'm', [Math.cos(t) * 5, 0.6, Math.sin(t) * 5], [2.6, 1.2, 1.2], [0, -k * 360 / 14 + 90, 0]); }
	for (let k = 0; k < 12; k++) {
		const t = (k + 0.3) / 12 * TAU, h = 5 + r() * 4, lean = 22 + r() * 10;
		const tx = Math.cos(t), tz = Math.sin(t), base = [tx * 5.2, 0, tz * 5.2];
		const off = Math.sin(lean * Math.PI / 180) * h / 2, mid = [base[0] + tx * off, h / 2 * Math.cos(lean * Math.PI / 180), base[2] + tz * off];
		// lean outward: rotate about the tangent axis (z rot for the x direction, x rot for the z direction)
		box(crown, 'm', mid, [0.8, h, 0.8], [tz * lean, 0, -tx * lean]);
		const off2 = Math.sin(lean * Math.PI / 180) * h;
		blob(crown, 'm', [base[0] + tx * off2, h * Math.cos(lean * Math.PI / 180) + 0.4, base[2] + tz * off2], 0.75 + r() * 0.3);
	}
	paint('splash');
	const b = clip('burst', 0.5, false);
	K(b, 'crown', 'scale', 0, [0.4, 0.05, 0.4]); K(b, 'crown', 'scale', 0.14, [1, 1.15, 1], 'catmullrom');
	K(b, 'crown', 'scale', 0.32, [1.2, 0.8, 1.2], 'catmullrom'); K(b, 'crown', 'scale', 0.5, [1.45, 0.05, 1.45], 'catmullrom');
	const idle = clip('idle', 1, true);
	K(idle, 'crown', 'scale', 0, [1, 1, 1]);
};

// ---------------------------------------------------------------- run
const only = typeof MIR_ONLY !== 'undefined' ? MIR_ONLY : Object.keys(M);
const out = {};
for (const m of only) {
	const NAME = 'mirror_' + m;
	const old = ModelProject.all.find(p => p.name === NAME);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = NAME; Project.model_identifier = NAME; Project.geometry_name = NAME;
	Project.box_uv = false;
	G = {}; n = 0; seen = new Set();
	M[m]();
	const geo = Codecs.bedrock.compile(), geoText = typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t');
	Blockbench.writeFile(ASSETS + 'geo\\' + NAME + '.geo.json', { content: geoText });
	Blockbench.writeFile(ASSETS + 'animations\\' + NAME + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\' + NAME + '.png', { content: Texture.all[0].getDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\mirror\\' + m + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
	out[m] = 'bones ' + Group.all.length + ' cubes ' + Cube.all.length + ' clips ' + Animation.all.map(a => a.name).join(',');
}
return out;
