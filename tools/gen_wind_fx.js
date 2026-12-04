// Wind path effects, second generation ("Jade Gale"): GeckoLib models for the Veil material maxi:wind/gale.
// Run inside Blockbench through the MCP eval_code (Blockbench.read this file, then run it as an async function). Each model gets
// its own tab, is saved to blockbench/wind/wind_<name>.bbmodel and written to geo/wind_<name>.geo.json,
// animations/wind_<name>.animation.json, textures/entity/wind/wind_<name>.png (FLOW) and wind_<name>_shape.png (SHAPE).
// WF_ONLY = ['tornado', ...] limits the run. Replaces tools/gen_wind_models.js for these kinds (the cloud and the spirit stay there).
//
// How the air is drawn
//   Every piece of air is a paper card (a cube 0.1 thick). Only its north face is mapped; the render type draws it from both sides.
//   The face's U runs along the wind, V across it. Both textures are a stack of BANDS: rows that span the whole texture width.
//   FLOW (Sampler0) holds streaks: comet-shaped speed lines (white head, pale jade, jade tail, alpha fading behind the head). Every
//     band is seamless along U (it wraps round the full width), the spiral bands also across V (their lanes run slanted and wrap).
//     The shader scrolls it along U (fract), twice at two speeds, so the streaks race along the card.
//   SHAPE (Sampler1) is not scrolled: alpha = the envelope (soft edges, fades), rgb = the colour of the haze between the streaks.
//   Rings of cards take consecutive U spans of one band (span = W / m, m | N), so a streak runs on unbroken from card to card all
//   the way round; stacked tiers of a cone use the whole band height, so the slanted spiral lanes run on from tier to tier.
//   Unused faces point at a clear corner (shape alpha 0: discarded).
// Units 1/16 block, y up, front = -Z. Smooth ramps only, no noise, no dither (user rule).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const W = 256;          // texture width: one band period along U
const DENS = 4;         // texels per model pixel along U (sets the span of a card)
const rad = d => d * Math.PI / 180;
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const sstep = (a, b, x) => { const t = clamp((x - a) / (b - a), 0, 1); return t * t * (3 - 2 * t); };
let seed = 1, n = 0;
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const V3 = (x, y, z) => new THREE.Vector3(x, y, z);

// ---------------------------------------------------------------- palette
const hex = c => { const v = parseInt(c.slice(1), 16); return [v >> 16, v >> 8 & 255, v & 255]; };
const lerpC = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
function rampC(stops, t) { // stops: [[pos, '#rrggbb'], ...]
	t = clamp(t, 0, 1);
	for (let i = 1; i < stops.length; i++) if (t <= stops[i][0]) {
		const [p0, c0] = stops[i - 1], [p1, c1] = stops[i];
		return lerpC(hex(c0), hex(c1), (t - p0) / Math.max(1e-6, p1 - p0));
	}
	return hex(stops[stops.length - 1][1]);
}
const STREAK = [[0, '#FFFFFF'], [0.18, '#F0FFF9'], [0.5, '#B4F3DE'], [1, '#55D6AC']];
const DUST = [[0, '#FBF6EC'], [0.3, '#E0D5C1'], [1, '#A89A84']];
const HAZE = { jade: ['#C8F7E6', '#7FE3C2'], white: ['#FFFFFF', '#D8FBEF'], dust: ['#D9CDB8', '#B3A58D'], core: ['#FFFFFF', '#A8F0D8'] };

// ---------------------------------------------------------------- bands
// flow: fine | spiral | spiral2 | broad | dust     shape: solid | soft | fadeTop | fadeBottom | edge | tipTaper
let BANDS = [], CARDS = [];
function band(flow, shape, opt = {}) {
	const key = [flow, shape, opt.alpha ?? 1, opt.tint ?? 'jade', opt.BH ?? 32, opt.heat ?? 1].join('|');
	let b = BANDS.find(b => b.key === key);
	if (!b) BANDS.push(b = { key, flow, shape, alpha: opt.alpha ?? 1, tint: opt.tint ?? 'jade', BH: opt.BH ?? 32, heat: opt.heat ?? 1 });
	return b;
}

// ---------------------------------------------------------------- Blockbench helpers
function grp(name, parent, origin = [0, 0, 0], rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
/**
 * A card: centre c, the wind runs along `along` (U), `up` points at the card's top edge (V = 0), L long, H tall.
 * u0/span: its U range in the band (texels). North face shows the band; the local x axis is -along (north face U runs to -x).
 */
function card(g, b, c, along, up, L, H, u0, span) {
	const x = along.clone().normalize().negate(), y = up.clone().sub(along.clone().normalize().multiplyScalar(up.dot(along.clone().normalize()))).normalize();
	const z = new THREE.Vector3().crossVectors(x, y).normalize();
	const m = new THREE.Matrix4().makeBasis(x, y, z);
	const e = new THREE.Euler().setFromRotationMatrix(m, 'ZYX');
	const rot = [e.x, e.y, e.z].map(v => Math.round(v * 180 / Math.PI * 100) / 100);
	const cube = new Cube({ name: 'air_' + (n++), from: [c.x - L / 2, c.y - H / 2, c.z - 0.05], to: [c.x + L / 2, c.y + H / 2, c.z + 0.05],
		origin: [c.x, c.y, c.z], rotation: rot, box_uv: false });
	cube.addTo(g);
	cube.init();
	CARDS.push({ cube, band: b, u0, span });
	return cube;
}
/** The span (texels) for cards L px long in a loop of N cards: W / m with m dividing N (so a loop closes seamlessly). */
function loopSpan(N, L) {
	let best = 1;
	for (const m of [1, 2, 4, 8, 16, 32, 64]) if (N % m === 0 && Math.abs(W / m - L * DENS) < Math.abs(W / best - L * DENS)) best = m;
	return W / best;
}
/**
 * A ring of N cards round an axis: a frustum band from radius r0 at height y0 to radius r1 at height y1 (both in the ring's own
 * frame: y along the axis), the wind running round it (clockwise seen from +y when dir = 1). xf (THREE.Matrix4) places the ring.
 * opt.phase (degrees), opt.overlap (chord factor), opt.u (start offset in spans, so stacked tiers line up).
 */
function ring(g, b, N, r0, y0, r1, y1, opt = {}) {
	const xf = opt.xf || new THREE.Matrix4();
	const dir = opt.dir ?? 1, step = 360 / N;
	const rm = (r0 + r1) / 2, ym = (y0 + y1) / 2;
	const L = 2 * rm * Math.sin(rad(step / 2)) * (opt.overlap ?? 1.07) + 0.3;
	const H = Math.hypot(r1 - r0, y1 - y0) * 1.02;
	const span = opt.span || loopSpan(N, L);
	for (let i = 0; i < N; i++) {
		const a = rad((opt.phase || 0) + (i + 0.5) * step);
		const s = Math.sin(a), co = -Math.cos(a);           // radial direction in the ring frame (x, z)
		const c = V3(rm * s, ym, rm * co).applyMatrix4(xf);
		const tangent = V3(Math.cos(a) * dir, 0, Math.sin(a) * dir).transformDirection(xf);
		const up = V3((r1 - r0) * s, y1 - y0, (r1 - r0) * co).transformDirection(xf);
		const k = dir > 0 ? i : N - 1 - i;
		card(g, b, c, tangent, up, L, H, ((k + (opt.u || 0)) * span) % W, span);
	}
}
/** An arc of cards (a crescent): centre ctr, radius R (outer rim), from angle a0 to a1 (degrees from -Z toward +X), in the
 *  plane of x/z unless xf; width(f) across (inward from the rim). The wind runs from a0 to a1. */
function arc(g, b, ctr, R, a0, a1, K, width, opt = {}) {
	const xf = opt.xf || new THREE.Matrix4();
	const da = (a1 - a0) / K, L = 2 * R * Math.sin(rad(Math.abs(da) / 2)) * 1.08 + 0.2, span = loopSpan(64, L);
	for (let i = 0; i < K; i++) {
		const f = (i + 0.5) / K, a = rad(a0 + (i + 0.5) * da), H = width(f), r = opt.vertical ? R : R - H / 2;
		const radial = V3(Math.sin(a), 0, -Math.cos(a));
		const c = V3(ctr[0], ctr[1], ctr[2]).add(radial.clone().multiplyScalar(r)).applyMatrix4(xf);
		const tangent = V3(Math.cos(a), 0, Math.sin(a)).multiplyScalar(Math.sign(da)).transformDirection(xf);
		const up = opt.vertical ? V3(0, 1, 0).transformDirection(xf) : radial.clone().transformDirection(xf);
		card(g, b, c, tangent, up, L, H, (i * span) % W, span);
	}
}
/** A single straight card from p to q (the wind runs p -> q), H wide, its face turned toward `face`. */
function streak(g, b, p, q, H, face) {
	const along = q.clone().sub(p), L = along.length();
	const up = new THREE.Vector3().crossVectors(along, face).normalize();
	const span = loopSpan(64, L);
	return card(g, b, p.clone().add(q).multiplyScalar(0.5), along, up, L, H, Math.floor(rng() * (W / span)) * span, span);
}

function keys(anim, g, channel, list) {
	const ba = anim.getBoneAnimator(g);
	for (const [t, v, interp] of list) ba.addKeyframe({ channel, time: t, interpolation: interp || 'linear', data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
function clip(name, length, loop) {
	Animation.all.filter(a => a.name === name).forEach(a => a.remove(false));
	return new Animation({ name, length, loop: loop ? 'loop' : 'hold', snapping: 60 }).add(false);
}
/** Turns `turns` times round axis (0 x, 1 y, 2 z) over len, linear, keyed every quarter so no key pair spans 180 degrees. */
function spinKeys(anim, g, len, turns, axis = 1, from = 0) {
	const k = [];
	const steps = Math.max(4, Math.ceil(Math.abs(turns) * 4));
	for (let i = 0; i <= steps; i++) { const v = [0, 0, 0]; v[axis] = from - 360 * turns * i / steps; k.push([len * i / steps, v]); }
	keys(anim, g, 'rotation', k);
}
const CR = 'catmullrom';
const S = v => [v, v, v];

async function project(name) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); old.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name; Project.model_identifier = name; Project.geometry_name = name;
	Project.box_uv = false;
	n = 0; seed = 7; BANDS = []; CARDS = [];
}

// ---------------------------------------------------------------- painting
function paintFlow(img, b) {
	const { ctx } = img, y0 = b.y0, BH = b.BH;
	const isDust = b.flow === 'dust', broad = b.flow === 'broad' || isDust;
	// wraps of the band height across the width: the lanes run slanted, so on a cone they spiral up from tier to tier
	const slope = { spiral: 1, spiral2: 2, broad: 1 }[b.flow] || 0;
	// the lanes depend only on the flow kind and band height (own seed), so every band of one flow has the same lanes and a
	// lane leaving the bottom of one tier comes in at the top of the next
	const keep = seed;
	seed = 1000 + ['fine', 'spiral', 'spiral2', 'broad', 'dust'].indexOf(b.flow) * 97 + BH;
	const lanes = [];
	let v = rng() * 3;
	while (v < BH - 1) {
		const lw = broad ? 5 + rng() * 4 : 2 + rng() * 1.6;
		const comets = [], k = broad ? 1 : 1 + Math.floor(rng() * 2);
		for (let i = 0; i < k; i++) comets.push({ x: (i + 0.1 + rng() * 0.8) * W / k, L: broad ? 130 + rng() * 100 : 70 + rng() * 90, s: broad ? 0.35 + rng() * 0.2 : 0.7 + rng() * 0.3 });
		lanes.push({ v: v + lw / 2, lw, comets });
		v += lw + (broad ? 2 + rng() * 3 : 3 + rng() * 4);
	}
	seed = keep;
	const data = ctx.getImageData(0, y0, W, BH);
	for (let y = 0; y < BH; y++) for (let x = 0; x < W; x++) {
		let best = 0, col = null;
		for (const ln of lanes) {
			let c = ln.v + x * slope * BH / W;
			let dv = Math.abs(((y + 0.5 - c) % BH + BH * 1.5) % BH - BH / 2);
			const half = ln.lw / 2 + 0.35;
			if (dv > half) continue;
			const across = 1 - Math.pow(dv / half, 2);
			for (const cm of ln.comets) {
				const d = ((cm.x - x) % W + W) % W; // texels behind the head
				if (d > cm.L) continue;
				const f = d / cm.L;
				const a = cm.s * across * Math.pow(1 - f, 1.4) * (d < 2 ? 1.15 : 1);
				if (a > best) { best = a; col = rampC(isDust ? DUST : STREAK, f); }
			}
		}
		const i = (y * W + x) * 4;
		if (best > 0.01) { data.data[i] = col[0]; data.data[i + 1] = col[1]; data.data[i + 2] = col[2]; data.data[i + 3] = Math.round(clamp(best, 0, 1) * 255); }
	}
	ctx.putImageData(data, 0, y0);
}
function paintShape(img, b) {
	const { sctx } = img, y0 = b.y0, BH = b.BH;
	const data = sctx.getImageData(0, y0, W, BH);
	const [ci, co] = HAZE[b.tint];
	for (let y = 0; y < BH; y++) {
		const v = (y + 0.5) / BH; // 0 = top edge (the card's `up` side)
		let a, t = Math.abs(v - 0.5) * 2, white = 0, hot = 0;
		switch (b.shape) {
			case 'solid': a = 1; break;
			case 'soft': a = sstep(0, 0.3, v) * sstep(1, 0.7, v); break;
			case 'fadeTop': a = sstep(0.02, 0.75, v) * sstep(1, 0.92, v); t = 1 - v; break;
			case 'fadeBottom': a = sstep(0.98, 0.25, v) * sstep(0, 0.08, v); t = v; break;
			case 'edge': a = sstep(0, 0.04, v) * sstep(1, 0.12, v); hot = sstep(0.28, 0.06, v) * sstep(0, 0.05, v); white = hot; t = v; break;
			case 'blade': a = sstep(0, 0.22, v) * sstep(1, 0.78, v); hot = Math.pow(sstep(0.5, 0.1, Math.abs(v - 0.5)), 1.5); white = hot; break;
			default: a = 1;
		}
		const rgb = lerpC(lerpC(hex(ci), hex(co), t), [255, 255, 255], white);
		for (let x = 0; x < W; x++) {
			const i = (y * W + x) * 4;
			// alpha: 0..0.5 = the envelope, 0.5..1 = heat (a bright rim that glows whatever the streaks do); gale.fsh splits it
			const env = a * b.alpha, heat = env >= 0.999 ? hot * (b.heat ?? 1) : 0;
			data.data[i] = rgb[0]; data.data[i + 1] = rgb[1]; data.data[i + 2] = rgb[2]; data.data[i + 3] = Math.round((env * 0.5 + heat * 0.5) * 255);
		}
	}
	sctx.putImageData(data, 0, y0);
}
function paint(name) {
	let y = 0;
	for (const b of BANDS) { b.y0 = y; y += b.BH; }
	const clearY = y; y += 4;
	const H = [32, 64, 128, 256, 512, 1024].find(h => h >= y);
	Project.texture_width = W; Project.texture_height = H;
	const mk = () => { const cv = document.createElement('canvas'); cv.width = W; cv.height = H; return cv; };
	const cv = mk(), sv = mk();
	const img = { cv, sv, ctx: cv.getContext('2d'), sctx: sv.getContext('2d'), W, H };
	for (const b of BANDS) { paintFlow(img, b); paintShape(img, b); }
	for (const c of CARDS) {
		for (const d of ['north', 'south', 'east', 'west', 'up', 'down']) c.cube.faces[d].uv = [0, clearY, 2, clearY + 2];
		c.cube.faces.north.uv = [c.u0, c.band.y0, c.u0 + c.span, c.band.y0 + c.band.BH];
	}
	Texture.all.slice().forEach(t => t.remove(false));
	// Blockbench shows the flow over the shape's alpha (a rough preview: the game scrolls the flow and adds the haze)
	const pv = mk(), pctx = pv.getContext('2d');
	pctx.drawImage(sv, 0, 0); pctx.globalAlpha = 1; pctx.globalCompositeOperation = 'source-atop'; pctx.drawImage(cv, 0, 0);
	const tex = new Texture({ name: name + '.png' }).fromDataURL(pv.toDataURL()).add(false);
	for (const c of Cube.all) for (const d of ['north', 'south', 'east', 'west', 'up', 'down']) c.faces[d].texture = tex.uuid;
	Canvas.updateAll();
	return img;
}
function save(name, bounds, img) {
	const file = 'wind_' + name;
	Project.visible_box = bounds.map(v => Math.ceil(v / 16 * 10) / 10);
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + file + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'animations\\' + file + '.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\wind\\' + file + '.png', { content: img.cv.toDataURL(), savetype: 'image' });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\wind\\' + file + '_shape.png', { content: img.sv.toDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\wind\\' + file + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path; Project.saved = true;
}

// ---------------------------------------------------------------- Wirbelsturm (TORNADO): six blocks tall, 5 wide at the top.
// An outer funnel of spiral streaks (haze, turning), an inner funnel turning twice as fast with fine bright streaks, a thin
// bright core of air rising up the middle, a lip that flares out at the top, and a skirt of dust whipped flat round the foot.
// Clips: spin (loop), form (rises out of the ground, the skirt bursts out first), fade (flings wide and flattens).
async function tornado() {
	await project('wind_tornado');
	seed = 11;
	const Hh = 92, rOut = y => 4.5 + 34 * Math.pow(y / Hh, 1.35), rIn = y => 2.2 + 20 * Math.pow(y / Hh, 1.3);
	const root = grp('root', null, [0, 0, 0]);
	const sway = grp('sway', root, [0, 0, 0]);
	const outer = grp('outer', sway, [0, 0, 0]), inner = grp('inner', sway, [0, 0, 0]), core = grp('core', sway, [0, 0, 0]);
	const lip = grp('lip', sway, [0, Hh, 0]), skirt = grp('skirt', root, [0, 0, 0]);
	const T = [0, 8, 18, 30, 44, 60, 76, Hh];
	for (let i = 0; i < T.length - 1; i++) {
		const sh = i === 0 ? 'fadeBottom' : i === T.length - 2 ? 'fadeTop' : 'solid';
		ring(outer, band('spiral', sh, { alpha: 0.95 }), 16, rOut(T[i]), T[i], rOut(T[i + 1]), T[i + 1], { span: 32 });
		ring(outer, band('broad', sh, { alpha: 0.7 }), 16, rOut(T[i]) + 1.6, T[i], rOut(T[i + 1]) + 1.6, T[i + 1], { phase: 11, span: 32 });
	}
	const TI = [4, 20, 40, 62, 84];
	for (let i = 0; i < TI.length - 1; i++) {
		const sh = i === 0 ? 'fadeBottom' : i === TI.length - 2 ? 'fadeTop' : 'solid';
		ring(inner, band('spiral', sh, { tint: 'white', BH: 24 }), 16, rIn(TI[i]), TI[i], rIn(TI[i + 1]), TI[i + 1], { phase: 5, span: 32 });
	}
	for (let k = 0; k < 4; k++) { // the bright core: crossed cards, wind rising
		const a = rad(k * 45), face = V3(Math.cos(a), 0, Math.sin(a));
		streak(core, band('fine', 'soft', { tint: 'core' }), V3(0, 2, 0), V3(0, Hh - 6, 0), 2.6, face);
	}
	ring(lip, band('spiral', 'fadeTop', { alpha: 0.9 }), 16, rOut(Hh) - 1, Hh - 3, rOut(Hh) + 12, Hh + 6, { u: 2 });
	ring(lip, band('fine', 'fadeTop', { tint: 'white', alpha: 0.8 }), 16, rOut(Hh) - 2, Hh - 6, rOut(Hh) + 7, Hh - 1, { phase: 7 });
	ring(skirt, band('dust', 'fadeTop', { tint: 'dust', alpha: 0.85 }), 16, 6, 0.4, 30, 4, { u: 1 });
	ring(skirt, band('fine', 'fadeTop', { alpha: 0.75 }), 16, 5, 1.2, 20, 7, { phase: 11, u: 3 });
	const img = paint('wind_tornado');

	const L = 1.2, s = clip('spin', L, true);
	spinKeys(s, outer, L, 1); spinKeys(s, inner, L, 2); spinKeys(s, core, L, 3); spinKeys(s, lip, L, 1); spinKeys(s, skirt, L, 2);
	keys(s, sway, 'rotation', [0, 0.3, 0.6, 0.9, 1.2].map(t => [t, [3 * Math.sin(t / L * 2 * Math.PI), 0, 3 * Math.cos(t / L * 2 * Math.PI)], CR]));
	const f = clip('form', 0.7, false);
	keys(f, skirt, 'scale', [[0, [0.2, 1, 0.2]], [0.18, [1.25, 1.3, 1.25], CR], [0.4, S(1), CR]]);
	keys(f, outer, 'scale', [[0, [0.35, 0, 0.35]], [0.1, [0.35, 0.05, 0.35]], [0.45, [1.08, 1.12, 1.08], CR], [0.7, S(1), CR]]);
	keys(f, inner, 'scale', [[0, [0.3, 0, 0.3]], [0.05, [0.3, 0.05, 0.3]], [0.38, [1.1, 1.15, 1.1], CR], [0.62, S(1), CR]]);
	keys(f, core, 'scale', [[0, [1, 0, 1]], [0.3, [1, 1.1, 1], CR], [0.5, S(1), CR]]);
	keys(f, lip, 'scale', [[0, [0, 0, 0]], [0.35, [0, 0, 0]], [0.55, [1.2, 1.4, 1.2], CR], [0.7, S(1), CR]]);
	spinKeys(f, outer, 0.7, 0.6); spinKeys(f, inner, 0.7, 1.2); spinKeys(f, skirt, 0.7, 1.2);
	const e = clip('fade', 0.6, false);
	keys(e, outer, 'scale', [[0, S(1)], [0.6, [1.5, 0.8, 1.5], CR]]);
	keys(e, inner, 'scale', [[0, S(1)], [0.4, [1.2, 0.5, 1.2], CR], [0.6, [0.6, 0.1, 0.6], CR]]);
	keys(e, lip, 'scale', [[0, S(1)], [0.6, [1.8, 0.4, 1.8], CR]]);
	keys(e, skirt, 'scale', [[0, S(1)], [0.6, [1.7, 0.3, 1.7], CR]]);
	keys(e, core, 'scale', [[0, S(1)], [0.3, [1, 0.2, 1], CR], [0.6, [0, 0, 0]]]);
	spinKeys(e, outer, 0.6, 0.6); spinKeys(e, inner, 0.6, 1.2); spinKeys(e, lip, 0.6, 0.6);
	save('tornado', [96, 104, 96], img);
	return 'tornado ' + img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Windsichel (SICKLE): a crescent three blocks wide flying toward -Z.
// The blade is a white-hot rim on its convex front edge melting into jade behind, widest in the middle, needle tips; a bright inner
// edge runs along it; two fainter echoes trail behind. Clips: spin (loop: it shivers, the echoes breathe).
async function sickle() {
	await project('wind_sickle');
	seed = 23;
	const root = grp('root', null, [0, 4, 0]);
	const blade = grp('blade', root, [0, 4, 0]), trail = grp('trail', root, [0, 4, 6]);
	const ctr = [0, 4, 9], R = 25;
	const wd = (m, k) => f => k + m * Math.pow(Math.sin(Math.PI * f), 0.75);
	arc(blade, band('fine', 'edge', { tint: 'jade' }), ctr, R, -78, 78, 16, wd(8, 0.6));
	// the cutting edge also stands up as a ribbon, so the blade reads from behind at eye height too (a flat crescent is a line)
	arc(blade, band('fine', 'blade', { tint: 'white' }), ctr, R - 0.3, -76, 76, 16, wd(6, 0.5), { vertical: true });
	arc(blade, band('spiral', 'soft', { tint: 'white' }), ctr, R - 1.2, -70, 70, 14, wd(3.2, 0.4));
	// a thin second sheet just under the first, tilted, so the blade has a body from a low angle too
	arc(blade, band('broad', 'soft', { alpha: 0.7 }), ctr, R - 0.5, -74, 74, 14, wd(6, 0.4), { xf: new THREE.Matrix4().makeRotationZ(rad(8)) });
	arc(trail, band('fine', 'edge', { alpha: 0.55 }), [0, 4, 15], R + 1, -66, 66, 12, wd(5, 0.4));
	arc(trail, band('fine', 'blade', { tint: 'white', heat: 0.35 }), [0, 4, 15], R + 0.7, -64, 64, 12, wd(3.5, 0.3), { vertical: true });
	arc(trail, band('broad', 'soft', { alpha: 0.4 }), [0, 4, 21], R + 2, -56, 56, 10, wd(4, 0.3));
	const img = paint('wind_sickle');
	const L = 0.5, s = clip('spin', L, true);
	keys(s, blade, 'rotation', [[0, [0, 0, -3], CR], [0.25, [0, 0, 3], CR], [0.5, [0, 0, -3], CR]]);
	keys(s, trail, 'scale', [[0, [1, 1, 1], CR], [0.25, [1.08, 1, 1.2], CR], [0.5, [1, 1, 1], CR]]);
	save('sickle', [56, 12, 40], img);
	return 'sickle ' + img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Wirbelwand (WARD): round the caster. Three bands of wind orbit the body
// on tilted planes like a gyroscope, a faint drum of haze stands round them, a flat whirl runs over the ground.
// Clips: spin (loop), form (snaps out of the body), fade (blown wide).
async function ward() {
	await project('wind_ward');
	seed = 31;
	const root = grp('root', null, [0, 0, 0]);
	for (let k = 0; k < 3; k++) {
		const t = grp('tilt' + k, root, [0, 16, 0], [k === 1 ? -28 : 28, k * 120, 0]);
		const b = grp('band' + k, t, [0, 16, 0]);
		ring(b, band('spiral', 'soft', { tint: k === 1 ? 'white' : 'jade' }), 16, 19 + k, 13.5, 19 + k, 18.5, { u: k * 3, dir: k === 1 ? -1 : 1 });
		ring(b, band('fine', 'soft', { tint: 'white', alpha: 0.9 }), 16, 18.4 + k, 15.4, 18.4 + k, 16.6, { u: k * 5, phase: 6, dir: k === 1 ? -1 : 1 });
	}
	const drum = grp('drum', root, [0, 0, 0]);
	ring(drum, band('broad', 'fadeBottom', { alpha: 0.55 }), 16, 22.5, 0.5, 22.5, 15, { u: 1 });
	ring(drum, band('broad', 'fadeTop', { alpha: 0.55 }), 16, 22.5, 15, 21, 30, { u: 9 });
	const floor = grp('floor', root, [0, 0, 0]);
	ring(floor, band('spiral', 'fadeTop', { alpha: 0.8 }), 16, 10, 0.5, 27, 2.5, { u: 4 });
	const img = paint('wind_ward');
	const L = 1, s = clip('spin', L, true);
	spinKeys(s, grp_('band0'), L, 1); spinKeys(s, grp_('band1'), L, -1.5); spinKeys(s, grp_('band2'), L, 1);
	spinKeys(s, drum, L, 0.5); spinKeys(s, floor, L, 1);
	const f = clip('form', 0.3, false);
	keys(f, root, 'scale', [[0, S(0.2)], [0.18, S(1.12), CR], [0.3, S(1), CR]]);
	spinKeys(f, drum, 0.3, 0.3);
	const e = clip('fade', 0.4, false);
	keys(e, root, 'scale', [[0, S(1)], [0.4, [1.45, 1.1, 1.45], CR]]);
	save('ward', [60, 36, 60], img);
	return 'ward ' + img.W + 'x' + img.H;
}
const grp_ = name => Group.all.find(g => g.name === name);

// ---------------------------------------------------------------- Vakuum (VACUUM): a sphere 4.5 blocks across, centred on its origin,
// where the air is torn out: streaks race inward from all round to a white-hot pressure point, latitude bands of wind spiral round
// the shell, two great rings tumble. Clips: form (the sphere snaps open), idle (loop: it breathes in), collapse (implodes).
async function vacuum() {
	await project('wind_vacuum');
	seed = 41;
	const R = 34;
	const root = grp('root', null, [0, 0, 0]);
	const shell = grp('shell', root, [0, 0, 0]);
	for (const [lat, k] of [[-58, 0], [-30, 1], [0, 2], [30, 3], [58, 4]]) {
		const r = R * Math.cos(rad(lat)), y = R * Math.sin(rad(lat)), h = 5.5;
		ring(shell, band(k % 2 ? 'spiral' : 'spiral2', 'soft', { tint: k === 2 ? 'white' : 'jade', alpha: 0.85 }), 16, r, y - h / 2, r, y + h / 2, { u: k * 3, dir: k % 2 ? 1 : -1 });
	}
	const ringA = grp('ring_a', root, [0, 0, 0], [90, 0, 0]), ringB = grp('ring_b', root, [0, 0, 0], [90, 0, 90]);
	ring(ringA, band('fine', 'soft', { tint: 'white' }), 16, R + 2, -1.5, R + 2, 1.5, { u: 2 });
	ring(ringB, band('fine', 'soft', { tint: 'white' }), 16, R + 2, -1.5, R + 2, 1.5, { u: 6, dir: -1 });
	const pull = grp('pull', root, [0, 0, 0]);
	const golden = Math.PI * (3 - Math.sqrt(5));
	for (let i = 0; i < 26; i++) { // streaks racing inward, spread evenly over the sphere
		const y = 1 - (i + 0.5) / 26 * 2, r = Math.sqrt(1 - y * y), a = i * golden;
		const d = V3(Math.cos(a) * r, y, Math.sin(a) * r);
		const side = new THREE.Vector3().crossVectors(d, Math.abs(d.y) > 0.9 ? V3(1, 0, 0) : V3(0, 1, 0)).normalize();
		streak(pull, band('fine', 'soft', { tint: 'white' }), d.clone().multiplyScalar(R * 0.95), d.clone().multiplyScalar(R * 0.25), 2.4, side);
	}
	const core = grp('core', root, [0, 0, 0]);
	for (let k = 0; k < 3; k++) {
		const xf = new THREE.Matrix4().makeRotationFromEuler(new THREE.Euler(rad(k * 60), rad(k * 50), rad(90 * (k % 2))));
		ring(core, band('spiral2', 'soft', { tint: 'core' }), 8, 4.5, -1.5, 4.5, 1.5, { xf, u: k });
	}
	const img = paint('wind_vacuum');
	const f = clip('form', 0.5, false);
	keys(f, root, 'scale', [[0, S(0.05)], [0.3, S(1.1), CR], [0.5, S(1), CR]]);
	const L = 2, s = clip('idle', L, true);
	spinKeys(s, shell, L, 0.5); spinKeys(s, ringA, L, 1, 1); spinKeys(s, ringB, L, -1, 1); spinKeys(s, pull, L, -0.25); spinKeys(s, core, L, 2);
	keys(s, pull, 'scale', [[0, S(1), CR], [1, S(0.9), CR], [2, S(1), CR]]);
	keys(s, core, 'scale', [[0, S(1), CR], [0.5, S(1.25), CR], [1, S(1), CR], [1.5, S(1.25), CR], [2, S(1), CR]]);
	const c = clip('collapse', 0.45, false);
	for (const g of [shell, ringA, ringB, pull]) keys(c, g, 'scale', [[0, S(1)], [0.12, S(1.06), CR], [0.4, S(0.03), CR]]);
	keys(c, core, 'scale', [[0, S(1)], [0.3, S(2.4), CR], [0.45, S(0)]]);
	save('vacuum', [76, 76, 76], img);
	return 'vacuum ' + img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Druckwelle (RING): the stomp's shock ring on the ground (radius 16 at
// rest, expand stretches it to 48 = three blocks at scale 1). A wall of wind with a white crest, dust thrown flat outside it, a whirl
// on the floor inside. Clip: expand (bursts out, the wall rises and then lies flat).
async function ringModel() {
	await project('wind_ring');
	seed = 53;
	const root = grp('root', null, [0, 0, 0]);
	const g = grp('ring', root, [0, 0, 0]);
	const wall = grp('wall', g, [0, 0, 0]);
	ring(wall, band('spiral2', 'edge', { tint: 'jade' }), 16, 15, 0, 17.5, 8, { u: 0 });
	ring(wall, band('fine', 'soft', { tint: 'white' }), 16, 15.6, 1.5, 17.2, 6, { phase: 7, u: 5 });
	const dust = grp('dust', g, [0, 0, 0]);
	ring(dust, band('dust', 'fadeTop', { tint: 'dust', alpha: 0.85 }), 16, 15, 0.6, 26, 2.2, { u: 3 });
	const floor = grp('floor', g, [0, 0, 0]);
	ring(floor, band('spiral', 'soft', { alpha: 0.6 }), 16, 5, 0.3, 14, 0.9, { u: 6 });
	const img = paint('wind_ring');
	const e = clip('expand', 0.5, false);
	keys(e, g, 'scale', [[0, [0.15, 1.6, 0.15]], [0.12, [1.5, 1.3, 1.5], CR], [0.5, [3, 0.45, 3], CR]]);
	spinKeys(e, wall, 0.5, 0.35); spinKeys(e, floor, 0.5, 0.6); spinKeys(e, dust, 0.5, 0.25);
	save('ring', [56, 12, 56], img);
	return 'ring ' + img.W + 'x' + img.H;
}

// ---------------------------------------------------------------- Luftstoß (GUST): the palm blast, a spinning horn of wind flying toward -Z
// (about 12 px long), mouth forward with a white crest, a hot core at the throat. Also the dash's trail (scaled up round the body).
// Clip: spin (loop: the horn rolls round its flight axis).
async function gust() {
	await project('wind_gust');
	seed = 67;
	const root = grp('root', null, [0, 4, 0]);
	const swirl = grp('swirl', root, [0, 4, 0]);
	// rings round the flight axis: ring frame y = -Z (forward), placed at the gust's centre height
	const xf = new THREE.Matrix4().makeTranslation(0, 4, 0).multiply(new THREE.Matrix4().makeRotationX(rad(-90)));
	const Z = [-6, -2, 2, 5], rr = z => 1.2 + 4.6 * Math.pow((z + 6) / 11, 0.8);
	for (let i = 0; i < Z.length - 1; i++)
		ring(swirl, band('spiral2', i === 0 ? 'fadeBottom' : 'solid', { tint: i === 2 ? 'white' : 'jade' }), 8, rr(Z[i]), Z[i], rr(Z[i + 1]), Z[i + 1], { xf, u: i * 2 });
	ring(swirl, band('fine', 'edge', { tint: 'jade' }), 8, rr(5) - 0.4, 4, rr(5) + 2.4, 6.5, { xf, u: 3 });
	const core = grp('core', root, [0, 4, 0]);
	for (let k = 0; k < 3; k++) {
		const cx = new THREE.Matrix4().makeTranslation(0, 4, 1).multiply(new THREE.Matrix4().makeRotationFromEuler(new THREE.Euler(rad(k * 60), rad(k * 45), 0)));
		ring(core, band('spiral2', 'soft', { tint: 'core' }), 8, 1.6, -0.8, 1.6, 0.8, { xf: cx, u: k });
	}
	const img = paint('wind_gust');
	const L = 0.5, s = clip('spin', L, true);
	spinKeys(s, swirl, L, 1, 2); spinKeys(s, core, L, -2, 1);
	save('gust', [16, 16, 16], img);
	return 'gust ' + img.W + 'x' + img.H;
}

const only = typeof WF_ONLY !== 'undefined' ? WF_ONLY : null;
const all = { tornado, sickle, ward, vacuum, ring: ringModel, gust };
const done = [];
for (const [k, f] of Object.entries(all)) if (!only || only.includes(k)) done.push((await f()) + ' cubes ' + Cube.all.length);
return done;
