// The Decay path's rot on bodies, built and painted in Blockbench (run through the Blockbench MCP eval_code, Blockbench.read
// this file) with DB_MODE set:
//   'build'  the tab "decay_body": the player body (rig bones and the base-layer cubes of the 64x64 skin, box UV) in Steve's
//            skin, the texture "body" with one layer per overlay (rot_1..4: decay on any creature, in normalised texture
//            space so it lands on every model's skin; self_1..4: a Decay walker's own body in the player skin layout), and the
//   'head'   the tab "decay_head" (bedrock): the head parts (DecayHead), texture laid out with generate_texture_template
//   'paint'  paints every overlay layer (seeded patches, the drawn details: veins, the bare jaw and cheekbone, the open skull)
//   'save'   writes textures/entity/decay_rot_1..4.png, decay_self_1..4.png, decay_head.png, geo/decay_head.geo.json,
//            animations/decay_head.animation.json and blockbench/decay_body.bbmodel
// Axes as the rig: y up, the figure faces -z, its right side is +x. Skin layout (base layer): head 0..32 x 0..16 (front
// 8..16 x 8..16), torso 16..40 x 16..32 (front 20..28 x 20..32), right arm 40..56 x 16..32 (front 44..48), right leg
// 0..16 x 16..32, left leg 16..32 x 48..64, left arm 32..48 x 48..64. The second layer (hat, jacket, sleeves) stays clear.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const SKIN = 'C:\\Users\\v0mj\\AppData\\Local\\Temp\\claude\\82bbc19a0c84611c\\ede4260f-3ae5-49af-9f94-8b6eef1bde13\\scratchpad\\mcskin\\assets\\minecraft\\textures\\entity\\player\\wide\\steve.png';
const LAYERS = ['rot_1', 'rot_2', 'rot_3', 'rot_4', 'self_1', 'self_2', 'self_3', 'self_4'];

function grp(name, parent, origin) {
	const g = new Group({ name, origin, rotation: [0, 0, 0] });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
function boxuv(g, from, size, uv) {
	const c = new Cube({ name: g.name + '_c', from, to: [from[0] + size[0], from[1] + size[1], from[2] + size[2]], origin: g.origin.slice(), box_uv: true, uv_offset: uv });
	c.addTo(g); c.init();
	return c;
}
/** A head part: centre, size (px), own UV laid out later. */
function part(g, name, c, s, rot = [0, 0, 0]) {
	const cube = new Cube({ name, from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2], to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2],
		origin: c.slice(), rotation: rot, box_uv: false });
	cube.addTo(g); cube.init();
	return cube;
}

if (DB_MODE === 'head') {
	// the head parts (DecayHead) in their own bedrock tab "decay_head": bone head (the rig's name and pivot), under it
	// t3_parts, t4_skull, t4_brain, eye_r, eye_l, a hair proud of the head's faces; preview_head is Steve's head, only to look at
	const old = ModelProject.all.find(p => p.name === 'decay_head');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = Project.model_identifier = Project.geometry_name = 'decay_head';
	Project.box_uv = false;
	Project.texture_width = 64; Project.texture_height = 64;
	const head = grp('head', null, [0, 24, 0]);
	const prev = grp('preview_head', head, [0, 24, 0]);
	const pc = new Cube({ name: 'preview_skull', from: [-4, 24, -4], to: [4, 32, 4], origin: [0, 24, 0], box_uv: true, uv_offset: [0, 0] });
	pc.addTo(prev); pc.init();
	const t3 = grp('t3_parts', head, [0, 24, 0]), sk = grp('t4_skull', head, [0, 24, 0]), br = grp('t4_brain', head, [0, 32, 0]);
	// tier 3: the right cheek and jaw rotted down to the bone, a bare patch of temple
	part(t3, 't3_jaw', [2.2, 24.45, -4.12], [4.0, 0.9, 0.3]);
	[0.8, 1.6, 2.4, 3.2].forEach((x, i) => part(t3, 't3_tooth' + i, [x, 25.15, -4.1], [0.5, 0.6, 0.25]));
	part(t3, 't3_jaw_side', [4.12, 25.1, -1.8], [0.3, 1.6, 4.4]);
	part(t3, 't3_cheekbone', [3.2, 26.7, -4.12], [1.8, 0.8, 0.3]);
	part(t3, 't3_cheek_side', [4.12, 26.9, -2.6], [0.3, 0.9, 2.6]);
	part(t3, 't3_temple', [4.12, 29.6, -0.6], [0.3, 1.8, 2.2]);
	// tier 4: the cranium broken open at the top right, the brain bulging in the gap, jagged bone round the rim
	part(br, 't4_brain_a', [1.9, 32.25, 0.4], [3.4, 0.6, 4.2]);
	part(br, 't4_brain_b', [1.4, 32.55, -0.6], [1.6, 0.5, 1.6]);
	part(br, 't4_brain_c', [2.6, 32.6, 1.4], [1.4, 0.5, 1.8]);
	part(br, 't4_brain_d', [3.0, 32.45, -0.8], [1.0, 0.4, 1.2]);
	part(br, 't4_brain_side', [4.15, 30.9, 0.6], [0.35, 2.0, 3.4]);
	part(sk, 't4_rim_front', [1.8, 32.15, -1.95], [4.6, 0.5, 0.5], [0, 0, 4]);
	part(sk, 't4_rim_back', [2.1, 32.15, 2.75], [4.0, 0.5, 0.5], [0, 0, -3]);
	part(sk, 't4_rim_left', [-0.15, 32.2, 0.4], [0.5, 0.6, 4.6]);
	part(sk, 't4_rim_shard', [4.25, 32.4, -1.3], [0.5, 1.1, 0.5], [12, 0, -18]);
	part(sk, 't4_rim_shard2', [0.2, 32.5, 2.6], [0.5, 0.9, 0.5], [-14, 0, 10]);
	part(sk, 't4_skull_side', [4.15, 28.6, 1.6], [0.3, 2.6, 3.4]);
	// eyes that burn green (transformed / the Final Decay)
	part(grp('eye_r', head, [0, 24, 0]), 'eye_r_c', [2.0, 27.5, -4.06], [2.0, 1.0, 0.12]);
	part(grp('eye_l', head, [0, 24, 0]), 'eye_l_c', [-2.0, 27.5, -4.06], [2.0, 1.0, 0.12]);
	const skin = new Texture({ name: 'skin' }).fromPath(SKIN).add(false);
	skin.name = 'skin';
	for (const f in pc.faces) pc.faces[f].texture = skin.uuid;
	Canvas.updateAll();
	return Cube.all.filter(c => c !== pc).map(c => c.name);
}

if (DB_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'decay_body');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.free);
	Project.name = 'decay_body';
	const body = grp('body', null, [0, 12, 0]);
	const torso = grp('torso', body, [0, 24, 0]); boxuv(torso, [-4, 12, -2], [8, 12, 4], [16, 16]);
	const head = grp('head', body, [0, 24, 0]); boxuv(head, [-4, 24, -4], [8, 8, 8], [0, 0]);
	for (const [s, side, skin] of [[1, 'right', [40, 16]], [-1, 'left', [32, 48]]]) {
		const x0 = s > 0 ? 4 : -8;
		const arm = grp(side + '_arm', body, [s * 5, 22, 0]); boxuv(arm, [x0, 18, -2], [4, 6, 4], skin);
		const fore = grp(side + '_forearm', arm, [s * 6, 18, 0]); boxuv(fore, [x0, 12, -2], [4, 6, 4], [skin[0], skin[1] + 6]);
	}
	for (const [s, side, skin] of [[1, 'right', [0, 16]], [-1, 'left', [16, 48]]]) {
		const x0 = s > 0 ? -0.1 : -3.9;
		const leg = grp(side + '_leg', body, [s * 1.9, 12, 0]); boxuv(leg, [x0, 6, -2], [4, 6, 4], skin);
		const shin = grp(side + '_shin', leg, [s * 1.9, 6, 0]); boxuv(shin, [x0, 0, -2], [4, 6, 4], [skin[0], skin[1] + 6]);
	}
	// the body texture: Steve's skin under the overlay layers
	const tex = new Texture({ name: 'body' }).fromPath(SKIN).add(false);
	tex.name = 'body';
	tex.uv_width = 64; tex.uv_height = 64;
	for (const c of Cube.all) for (const f in c.faces) c.faces[f].texture = tex.uuid;
	Canvas.updateAll();
	return Cube.all.length;
}

/** Seeded random (the same rot every run). */
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }
const hex = c => [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)];
/** The base-layer rects of the skin (for the walker's own body: rot only where skin is). */
const BASE = [[0, 0, 32, 16], [16, 16, 40, 32], [40, 16, 56, 32], [0, 16, 16, 32], [16, 48, 32, 64], [32, 48, 48, 64]];
const inBase = (x, y) => BASE.some(([a, b, c, d]) => x >= a && x < c && y >= b && y < d);

if (DB_MODE === 'paint') {
	const p = ModelProject.all.find(p => p.name === 'decay_body');
	p.select();
	const tex = Texture.all.find(t => t.name === 'body');
	if (!tex.layers_enabled) tex.activateLayers(false);
	const layer = name => {
		let l = tex.layers.find(l => l.name === name);
		if (!l) { l = new TextureLayer({ name }, tex); l.setSize(64, 64); l.addForEditing(); }
		l.ctx.clearRect(0, 0, 64, 64);
		return l;
	};
	const put = (ctx, x, y, col, a = 1) => { if (x < 0 || y < 0 || x > 63 || y > 63) return; ctx.globalAlpha = a; ctx.fillStyle = col; ctx.fillRect(x, y, 1, 1); ctx.globalAlpha = 1; };
	const FLESH = ['#80412f', '#663025', '#4a2219'], BONE = ['#e2d7bb', '#c6b897', '#9a8c6c'], HOLE = ['#1a120c', '#2a1a10'], TINT = '#3b2a17',
		SICK = ['#6f7d3a', '#566331', '#7f8a48'], VEIN = '#2b3a17';
	/** A blob of radius r at (cx, cy): edge dark, inside the given ramp, bone or a hole in the middle when asked. */
	const blob = (ctx, r1, cx, cy, r, ramp, core, mask) => {
		for (let y = Math.floor(cy - r - 1); y <= cy + r + 1; y++) for (let x = Math.floor(cx - r - 1); x <= cx + r + 1; x++) {
			if (mask && !mask(x, y)) continue;
			const d = Math.hypot((x - cx) * 1.0, (y - cy) * 1.15) + (r1() - 0.5) * 1.1;
			if (d > r) continue;
			const k = d / r;
			let col = k > 0.78 ? ramp[2] : k > 0.45 ? ramp[1] : ramp[0];
			if (core && k < 0.64) col = core[k < 0.32 ? 0 : 1];
			put(ctx, x, y, col, k > 0.9 ? 0.75 : 1);
		}
	};
	// ---- rot on any creature: whole-texture coverage growing stage by stage
	const STAGE = [
		{ tint: 0.28, sick: 70, flesh: 0, bone: 0, hole: 0, rmax: 0 },
		{ tint: 0.38, sick: 90, flesh: 16, bone: 0, hole: 0, rmax: 3.8 },
		{ tint: 0.48, sick: 100, flesh: 18, bone: 12, hole: 4, rmax: 4.6 },
		{ tint: 0.6, sick: 110, flesh: 14, bone: 26, hole: 12, rmax: 5.6 },
	];
	STAGE.forEach((st, i) => {
		const l = layer('rot_' + (i + 1)), ctx = l.ctx, r = rng(101);
		// darkening over everything, mottled
		for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) put(ctx, x, y, TINT, st.tint * (0.75 + r() * 0.5));
		// sickly grey-green discoloured flecks and dark veins
		for (let k = 0; k < st.sick; k++) { const x = Math.floor(r() * 64), y = Math.floor(r() * 64); put(ctx, x, y, SICK[k % 3], 0.85); if (k % 4 === 0) put(ctx, x + 1, y, SICK[(k + 1) % 3], 0.7); }
		for (let k = 0; k < 10 + i * 6; k++) { let x = Math.floor(r() * 64), y = Math.floor(r() * 64); for (let s = 0; s < 4 + i; s++) { put(ctx, x, y, VEIN, 0.8); x += r() < 0.5 ? 1 : 0; y += r() < 0.6 ? 1 : -1; } }
		// raw flesh, then bone showing through, then blackened holes (each stage keeps the earlier ones in place: same seed order)
		const rp = rng(202), rb = rng(303), rh = rng(404);
		for (let k = 0; k < st.flesh; k++) blob(ctx, rp, rp() * 64, rp() * 64, 1.4 + rp() * (st.rmax - 1.2), FLESH, null);
		for (let k = 0; k < st.bone; k++) blob(ctx, rb, rb() * 64, rb() * 64, 1.6 + rb() * (st.rmax - 1.6), FLESH, BONE);
		for (let k = 0; k < st.hole; k++) blob(ctx, rh, rh() * 64, rh() * 64, 1.4 + rh() * (st.rmax - 2), FLESH, HOLE);
	});
	// ---- a Decay walker's own body, in the skin layout
	const selfLayers = [1, 2, 3, 4].map(t => layer('self_' + t));
	for (let t = 1; t <= 4; t++) {
		const ctx = selfLayers[t - 1].ctx, r = rng(500), rp = rng(600), rb = rng(700);
		// discoloured skin and dark veins: hands, neck, cheek first, spreading tier by tier
		const veinRuns = [[45, 28, 6], [53, 27, 5], [37, 60, 5], [21, 21, 4], [26, 21, 4], [9, 14, 3], [14, 13, 3], [5, 27, 5], [21, 58, 5], [33, 24, 6], [24, 28, 5]];
		veinRuns.slice(0, 3 + t * 2).forEach(([x0, y0, n]) => { let x = x0, y = y0; for (let s = 0; s < n + t; s++) { put(ctx, x, y, VEIN, 0.85); x += r() < 0.5 ? 1 : -1; y += r() < 0.55 ? 1 : 0; } });
		const mask = (x, y) => inBase(x, y) && !(x >= 8 && x < 16 && y >= 8 && y < 16 && x > 10 && y < 13); // never over the eyes
		const sickN = [24, 50, 80, 120][t - 1];
		for (let k = 0; k < sickN; k++) { const x = Math.floor(r() * 64), y = Math.floor(r() * 64); if (mask(x, y)) put(ctx, x, y, SICK[k % 3], 0.8); }
		// raw patches on the forearms and the neck (tier 2+), more of the body after
		const spots = [[46, 29, 2.2], [52, 30, 2], [38, 61, 2.2], [23, 21, 1.8], [10, 30, 2], [22, 61, 1.8], [30, 27, 2.4], [35, 22, 2.2], [6, 22, 2], [2, 12, 2], [27, 12, 2.2], [42, 57, 2]];
		if (t >= 2) spots.slice(0, t === 2 ? 4 : t === 3 ? 8 : 12).forEach(([x, y, s]) => blob(ctx, rp, x, y, s + (t - 2) * 0.5, FLESH, null, mask));
		// fingers down to the bone (the bottom rows of the forearms), tier 3+
		if (t >= 3) {
			for (let x = 44; x < 48; x++) for (let y = 30; y < 32; y++) put(ctx, x, y, BONE[(x + y) % 2]);
			for (let x = 36; x < 40; x++) for (let y = 62; y < 64; y++) put(ctx, x, y, BONE[(x + y) % 2]);
			for (const [x, y] of [[44, 29], [47, 29], [36, 61], [39, 61]]) put(ctx, x, y, FLESH[1]);
		}
		// the face: tier 3 the right cheek and jaw to the bone (left on the texture is the right of the face)
		if (t >= 3) {
			for (let x = 8; x < 13; x++) put(ctx, x, 15, BONE[x % 2 ? 0 : 1]);            // jaw line
			for (const x of [9, 10, 11]) put(ctx, x, 14, x % 2 ? '#efe7d2' : BONE[1]);   // teeth
			put(ctx, 12, 14, FLESH[2]); put(ctx, 8, 14, FLESH[1]);
			for (let x = 8; x < 11; x++) put(ctx, x, 13, BONE[0]); put(ctx, 11, 13, FLESH[0]); // cheekbone
			put(ctx, 8, 12, FLESH[2]); put(ctx, 13, 15, FLESH[1]); put(ctx, 13, 13, FLESH[2]);
			for (let y = 12; y < 16; y++) for (let x = 0; x < 8; x++) if (x > 2 || y > 13) put(ctx, x, y, y > 13 && x > 3 ? BONE[(x + y) % 3] : FLESH[(x + y) % 2]); // right side of the head
			for (let x = 3; x < 7; x++) put(ctx, x, 11, FLESH[2], 0.8);
		}
		// tier 4: the top of the skull open over the brain at the right, bone showing round it
		if (t >= 4) {
			const BRAIN = ['#c98a8a', '#a86a6c', '#7d4a4f'];
			for (let y = 0; y < 5; y++) for (let x = 8; x < 13; x++) put(ctx, x, y, (x + y * 2) % 3 === 0 ? BRAIN[2] : (x + y) % 2 ? BRAIN[0] : BRAIN[1]);
			for (let x = 8; x < 14; x++) put(ctx, x, 5, BONE[1]); for (let y = 0; y < 5; y++) put(ctx, 13, y, BONE[y % 2 ? 0 : 2]);
			for (let y = 8; y < 12; y++) for (let x = 0; x < 6; x++) put(ctx, x, y, (x + y) % 4 === 0 ? FLESH[2] : BONE[(x * 3 + y) % 3]); // temple
			for (const [x, y] of [[8, 8], [9, 8], [10, 8], [14, 8], [15, 9]]) put(ctx, x, y, BONE[0]); // brow
			// ribs through the chest at the right
			for (const y of [22, 24, 26]) for (let x = 20; x < 24; x++) put(ctx, x, y, BONE[(x + y) % 2]);
			for (const y of [23, 25]) for (let x = 20; x < 24; x++) put(ctx, x, y, HOLE[1]);
		}
	}
	tex.layers.forEach(l => l.visible = l === tex.layers[0]);
	tex.updateLayerChanges ? tex.updateLayerChanges(true) : tex.updateChangesAfterEdit();
	// ---- the head parts' texture (tab decay_head): bone, raw edges, brain, green eyes
	ModelProject.all.find(p => p.name === 'decay_head').select();
	const ht = Texture.all.find(t => t.name === 'decay_head');
	if (ht) {
		const ctx = ht.canvas.getContext('2d'), rr = rng(900);
		const fillFace = (c, f, ramp, speck) => {
			const k0 = ht.width / (ht.uv_width || ht.width), uv = c.faces[f].uv.map(v => v * k0), x0 = Math.floor(Math.min(uv[0], uv[2])), y0 = Math.floor(Math.min(uv[1], uv[3]));
			const w = Math.max(1, Math.round(Math.abs(uv[2] - uv[0]))), h = Math.max(1, Math.round(Math.abs(uv[3] - uv[1])));
			for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
				const k = rr();
				ctx.fillStyle = speck && k < 0.18 ? speck : ramp[k < 0.5 ? 0 : k < 0.85 ? 1 : 2];
				ctx.fillRect(x0 + x, y0 + y, 1, 1);
			}
		};
		for (const c of Cube.all.filter(c => c.name !== 'preview_skull')) for (const f in c.faces) {
			if (c.name.includes('brain')) fillFace(c, f, ['#c98a8a', '#a86a6c', '#d8a0a0'], '#7d4a4f');
			else if (c.name.startsWith('eye')) fillFace(c, f, ['#c8f070', '#a6dc4a', '#e4ff9a'], null);
			else fillFace(c, f, BONE, f === 'down' ? FLESH[1] : '#6e3a33');
		}
		ht.updateChangesAfterEdit();
	}
	return tex.layers.map(l => l.name);
}

if (DB_MODE === 'save') {
	const p = ModelProject.all.find(p => p.name === 'decay_body');
	p.select();
	const tex = Texture.all.find(t => t.name === 'body');
	for (const name of LAYERS) {
		const l = tex.layers.find(l => l.name === name);
		const file = name.startsWith('rot') ? 'decay_rot_' + name.slice(4) : 'decay_self_' + name.slice(5);
		Blockbench.writeFile(ASSETS + 'textures\\entity\\' + file + '.png', { content: l.canvas.toDataURL(), savetype: 'image' });
	}
	const path = ROOT + 'blockbench\\decay_body.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	// the head parts: bedrock geometry without the preview head
	ModelProject.all.find(p => p.name === 'decay_head').select();
	const ht = Texture.all.find(t => t.name === 'decay_head');
	Blockbench.writeFile(ASSETS + 'textures\\entity\\decay_head.png', { content: ht.getDataURL(), savetype: 'image' });
	let geo = Codecs.bedrock.compile();
	geo = typeof geo === 'string' ? JSON.parse(geo) : geo;
	for (const g of geo['minecraft:geometry']) g.bones = g.bones.filter(b => b.name !== 'preview_head');
	Blockbench.writeFile(ASSETS + 'geo\\decay_head.geo.json', { content: JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\decay_head.animation.json', { content: JSON.stringify({ format_version: '1.8.0', animations: {
		idle: { loop: true, animation_length: 1, bones: { head: { rotation: { '0.0': [0, 0, 0] } } } } } }, null, '\t') });
	const hpath = ROOT + 'blockbench\\decay_head.bbmodel';
	Blockbench.writeFile(hpath, { content: Codecs.project.compile() });
	Project.save_path = hpath;
	Project.saved = true;
	return 'saved';
}
