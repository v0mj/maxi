// The Decay curse mark (docs/decay-style.md, "The Verdict"): one GeckoLib model the client draws on every cursed creature
// (DecayMarkRenderer, placed per part from the creature's size, so it is never a floating particle):
//   brand_front / brand_back : the brand (textures/entity/decay_brand.png) on chest and back      (stage I+)
//   binds (bind0..2)         : bruise-dark restraints rising from the ground into the body          (stage III+)
//   ground                   : the brand burned into the ground under the doomed                    (stage IV)
// Authored for a player-sized body (1.8 high, 0.6 wide); front = -Z. Run inside Blockbench (MCP eval_code, Blockbench.read
// this file): builds the tab "decay_mark", paints decay_mark.png (solid: restraints) and decay_mark_glow.png (brand + fissures),
// writes geo/decay_mark.geo.json, animations/decay_mark.animation.json (a still loop), the textures and the bbmodel.
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const D = Math.PI / 180;
let seed = 3;
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
function grp(name, parent, origin) { const g = new Group({ name, origin }); if (parent) g.addTo(parent); else g.addTo(); g.init(); return g; }
let n = 0;
function cube(g, name, from, to, origin, rot = [0, 0, 0]) {
	const c = new Cube({ name: name + '_' + (n++), from, to, origin, rotation: rot, box_uv: false });
	c.addTo(g); c.init(); return c;
}
function tip(base, len, rot) { const a = rot[0] * D, c = rot[2] * D; return [base[0] - Math.cos(a) * Math.sin(c) * len, base[1] + Math.cos(a) * Math.cos(c) * len, base[2] + Math.sin(a) * len]; }

const old = ModelProject.all.find(p => p.name === 'decay_mark'); if (old) { old.select(); old.saved = true; await old.close(true); }
newProject(Formats.bedrock);
Project.name = Project.model_identifier = Project.geometry_name = 'decay_mark';
Project.box_uv = false;
Project.texture_width = 64; Project.texture_height = 64;
const root = grp('mark', null, [0, 0, 0]);
const BR = [0, 0, 16, 16], EMPTY = [63, 63, 64, 64];
const plane = (g, name, from, to) => { const c = cube(g, name, from, to, [0, 0, 0]); for (const f in c.faces) c.faces[f].uv = EMPTY.slice(); return c; };
const front = grp('brand_front', root, [0, 0, 0]), back = grp('brand_back', root, [0, 0, 0]), ground = grp('ground', root, [0, 0, 0]);
for (const g of [front, back]) { const c = plane(g, 'brand', [-4, -4, 0], [4, 4, 0]); c.faces.north.uv = BR.slice(); c.faces.south.uv = [16, 0, 0, 16]; }
{ const c = plane(ground, 'brand', [-12, 0, -12], [12, 0, 12]); c.faces.up.uv = BR.slice(); c.faces.down.uv = BR.slice(); }
// three restraints: from the ground a little away from the feet, leaning in and curling round the body up to the chest
const binds = grp('binds', root, [0, 0, 0]);
const segs = [];
for (let k = 0; k < 3; k++) {
	const a = (k * 120 + 30) * D, inward = [-Math.cos(a), -Math.sin(a)];
	const g = grp('bind' + k, binds, [Math.cos(a) * 11, 0, Math.sin(a) * 11]);
	let base = [Math.cos(a) * 11, 0, Math.sin(a) * 11], w = 2.2, lean = 2;
	for (let s = 0; s < 5; s++) {
		const len = [5, 5, 4.5, 4, 3.5][s];
		lean += [10, 6, 6, 6, 6][s]; // ends about 2.5 px from the middle at chest height (y 20)
		const rot = [inward[1] * lean, 0, -inward[0] * lean];
		const c = cube(g, 'bind', [base[0] - w / 2, base[1], base[2] - w / 2], [base[0] + w / 2, base[1] + len, base[2] + w / 2], base.slice(), rot);
		segs.push(c);
		base = tip(base, len - 0.4, rot);
		w = Math.max(0.9, w * 0.82);
	}
}
// UVs for the restraints below the brand region: every face its own rect, shelf packed from y = 16
const faces = [];
for (const c of segs) for (const d of ['north', 'south', 'east', 'west', 'up', 'down']) {
	const s = [c.to[0] - c.from[0], c.to[1] - c.from[1], c.to[2] - c.from[2]].map(v => Math.max(1, Math.round(v)));
	const [w, h] = d === 'north' || d === 'south' ? [s[0], s[1]] : d === 'east' || d === 'west' ? [s[2], s[1]] : [s[0], s[2]];
	faces.push({ c, d, w, h });
}
faces.sort((a, b) => b.h - a.h);
let x = 0, y = 16, row = 0;
for (const f of faces) { if (x + f.w > 64) { x = 0; y += row; row = 0; } f.x = x; f.y = y; f.c.faces[f.d].uv = [x, y, x + f.w, y + f.h]; x += f.w; row = Math.max(row, f.h); }
// paint: restraints = charcoal and bruise purple, lit from the top, with a crimson fissure in the glow; the brand only glows
const mk = () => { const cv = document.createElement('canvas'); cv.width = 64; cv.height = 64; return cv; };
const cv = mk(), gv = mk(), ctx = cv.getContext('2d'), glow = gv.getContext('2d');
const RAMP = ['#4A2A44', '#2E1A2C', '#1A1515', '#0D0B0B'];
for (const f of faces) {
	for (let j = 0; j < f.h; j++) for (let i = 0; i < f.w; i++) {
		let s = (f.d === 'up' ? 0.4 : f.d === 'down' ? 2.6 : 1 + j / Math.max(1, f.h - 1)) + (rng() - 0.5) * 0.8;
		ctx.fillStyle = RAMP[Math.max(0, Math.min(3, Math.round(s)))]; ctx.fillRect(f.x + i, f.y + j, 1, 1);
	}
	// the faces are only 1-2 px wide: a full fissure would light the whole restraint, so only a few sparks of crimson
	if (f.d !== 'up' && f.d !== 'down') for (let j = 0; j < f.h; j++) for (let i = 0; i < f.w; i++) if (rng() < 0.07) {
		glow.fillStyle = rng() < 0.3 ? '#FF5A3C' : '#6E0E10'; glow.fillRect(f.x + i, f.y + j, 1, 1);
		ctx.fillStyle = '#0D0B0B'; ctx.fillRect(f.x + i, f.y + j, 1, 1);
	}
}
const brand = await new Promise(r => { const im = new Image(); im.onload = () => r(im); im.src = ASSETS + 'textures\\entity\\decay_brand.png'; });
glow.drawImage(brand, 0, 0);
Texture.all.slice().forEach(t => t.remove(false));
const tex = new Texture({ name: 'decay_mark.png' }).fromDataURL(cv.toDataURL()).add(false);
new Texture({ name: 'decay_mark_glow.png' }).fromDataURL(gv.toDataURL()).add(false);
for (const c of Cube.all) for (const d in c.faces) c.faces[d].texture = tex.uuid;
Animation.all.slice().forEach(a => a.remove(false));
const loop = new Animation({ name: 'loop', length: 1, loop: 'loop', snapping: 100 }).add(false);
loop.getBoneAnimator(root).addKeyframe({ channel: 'rotation', time: 0, data_points: [{ x: 0, y: 0, z: 0 }] });
Project.visible_box = [2, 2.4, 1];
Canvas.updateAll();
const geo = Codecs.bedrock.compile();
Blockbench.writeFile(ASSETS + 'geo\\decay_mark.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
Blockbench.writeFile(ASSETS + 'animations\\decay_mark.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
Blockbench.writeFile(ASSETS + 'textures\\entity\\decay_mark.png', { content: cv.toDataURL(), savetype: 'image' });
Blockbench.writeFile(ASSETS + 'textures\\entity\\decay_mark_glow.png', { content: gv.toDataURL(), savetype: 'image' });
Blockbench.writeFile(ROOT + 'blockbench\\decay_mark.bbmodel', { content: Codecs.project.compile() });
Project.saved = true;
return Cube.all.length + ' cubes';
