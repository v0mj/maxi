// The Decay path's spell models (DecayEntity, client DecayRenderer), built in Blockbench: run through the Blockbench MCP
// eval_code (Blockbench.read this file) with DM_MODEL set to one of ground, roots, cloud, wave, hand, blight and DM_MODE:
//   'build'  a bedrock tab "decay_<model>": the geometry, a texture laid out and painted by part (rot, bark, bone, fungus,
//            puffs of plague, glowing veins), and the clips rise (once), loop, end (the last DecayEntity.END ticks)
//   'save'   writes geo/decay_<model>.geo.json, textures/entity/decay_<model>.png, animations/decay_<model>.animation.json
//            and blockbench/decay_<model>.bbmodel
// Units are px (1/16 block), ground at y = 0, the front is -z (the entity turns to its caster's yaw).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const D = Math.PI / 180;
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }

function grp(name, parent, origin, rotation = [0, 0, 0]) {
	const g = new Group({ name, origin, rotation });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
let n = 0;
/** A block from its centre and size; rot turns it round its centre. Its name picks the paint (see PAINT). */
function box(g, kind, c, s, rot = [0, 0, 0]) {
	const cube = new Cube({ name: kind + '_' + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2], to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2],
		origin: c.slice(), rotation: rot, box_uv: false });
	cube.addTo(g); cube.init();
	return cube;
}
/** A segment standing on base, len long along +y turned by rot (degrees) round base. */
function seg(g, kind, base, w, len, rot) {
	const cube = new Cube({ name: kind + '_' + (n++), from: [base[0] - w / 2, base[1], base[2] - w / 2], to: [base[0] + w / 2, base[1] + len, base[2] + w / 2],
		origin: base.slice(), rotation: rot, box_uv: false });
	cube.addTo(g); cube.init();
	return cube;
}
/** Where the top of a segment ends up: +y turned by X then Z (Blockbench's order for cubes). */
function tip(base, len, rot) {
	const a = rot[0] * D, c = rot[2] * D;
	return [base[0] - Math.cos(a) * Math.sin(c) * len, base[1] + Math.cos(a) * Math.cos(c) * len, base[2] + Math.sin(a) * len];
}

// ---------------------------------------------------------------- the models
const BUILD = {
	ground() {
		const r = rng(11), root = grp('rot', null, [0, 0, 0]), spread = grp('spread', root, [0, 0, 0]);
		for (let k = 0; k < 30; k++) {
			const a = r() * Math.PI * 2, d = Math.sqrt(r()) * 38, w = 14 + r() * 14, l = 12 + r() * 14;
			box(spread, k % 3 ? 'rot' : 'mire', [Math.cos(a) * d, 0.3 + r() * 0.5, Math.sin(a) * d], [w, 0.6 + r() * 0.6, l], [0, r() * 90, 0]);
		}
		// glowing cracks running out from the middle (the light lives low, in the ground)
		for (let k = 0; k < 9; k++) {
			const a = k / 9 * Math.PI * 2 + r() * 0.4, len = 18 + r() * 20;
			box(spread, 'crack', [Math.cos(a) * len / 2, 1.5, Math.sin(a) * len / 2], [len, 0.3, 1.4], [0, -a / D, 0]);
		}
		const fungi = grp('fungi', root, [0, 0, 0]);
		for (let k = 0; k < 11; k++) {
			const a = r() * Math.PI * 2, d = 10 + r() * 34, x = Math.cos(a) * d, z = Math.sin(a) * d, h = 1.5 + r() * 3, cap = 2.5 + r() * 2.5;
			const f = grp('fungus' + k, fungi, [x, 0, z]);
			box(f, 'stem', [x, h / 2, z], [1, h, 1]);
			box(f, 'cap', [x, h + 0.5, z], [cap, 1, cap], [0, r() * 45, 0]);
			if (k % 3 === 0) { box(f, 'stem', [x + 1.5, 0.8, z + 1], [0.8, 1.6, 0.8]); box(f, 'cap', [x + 1.5, 1.9, z + 1], [1.8, 0.7, 1.8]); }
		}
		const bones = grp('bones', root, [0, 0, 0]);
		for (let k = 0; k < 6; k++) { const a = r() * Math.PI * 2, d = 8 + r() * 30; box(bones, 'bone', [Math.cos(a) * d, 0.9, Math.sin(a) * d], [1, 1, 3 + r() * 3], [0, r() * 180, 0]); }
		const bub = grp('bubbles', root, [0, 0, 0]);
		for (let k = 0; k < 8; k++) { const a = r() * Math.PI * 2, d = r() * 36, x = Math.cos(a) * d, z = Math.sin(a) * d; const b = grp('bubble' + k, bub, [x, 1, z]); box(b, 'bubble', [x, 1.4, z], [1.6, 1.6, 1.6]); }
	},
	roots() {
		const r = rng(23), root = grp('roots', null, [0, 0, 0]);
		for (let k = 0; k < 7; k++) {
			const a = k / 7 * Math.PI * 2 + r() * 0.3, d = 28 + r() * 10;
			let base = [Math.cos(a) * d, -2, Math.sin(a) * d];
			const g = grp('root' + k, root, base.slice());
			// lean in over the middle, curling
			const inward = [-Math.cos(a), -Math.sin(a)];
			let w = 4.5, lean = 8;
			for (let s = 0; s < 4; s++) {
				const len = 11 - s * 1.5;
				lean += 14 + r() * 10;
				// rot X tips +y towards +z, rot Z towards -x: point the segment inward
				const rot = [inward[1] * lean, 0, -inward[0] * lean];
				seg(g, s === 3 ? 'tip' : 'bark', base, w, len, rot);
				if (s === 1) seg(g, 'thorn', tip(base, len * 0.5, rot), 1.2, 4, [rot[0] - 40 * inward[1], 0, rot[2] + 40 * inward[0]]);
				base = tip(base, len - 0.6, rot);
				w *= 0.75;
			}
			box(g, 'clod', [Math.cos(a) * d, 0.5, Math.sin(a) * d], [7, 1.5, 7], [0, r() * 90, 0]);
		}
	},
	cloud() {
		const r = rng(37), root = grp('cloud', null, [0, 20, 0]), spin = grp('spin', root, [0, 20, 0]);
		for (let k = 0; k < 22; k++) {
			const a = r() * Math.PI * 2, d = r() * 24, s = 5 + r() * 8;
			const p = grp('puff' + k, spin, [Math.cos(a) * d, 14 + r() * 18, Math.sin(a) * d]);
			box(p, k % 4 ? 'puff' : 'puffdark', [Math.cos(a) * d, 14 + r() * 18, Math.sin(a) * d], [s, s * 0.8, s], [r() * 30, r() * 90, r() * 30]);
		}
		// a skull that surfaces in the front of the smoke: a bright core, dark sockets, nose and jaw gap
		const skull = grp('skull', root, [0, 26, -10]);
		box(skull, 'core', [0, 27, -8], [16, 13, 10]);
		for (const sx of [1, -1]) box(skull, 'puffdark', [sx * 4, 29, -13.2], [4.5, 4, 1.2]);
		box(skull, 'puffdark', [0, 25, -13.2], [2, 3, 1.2]);
		box(skull, 'puffdark', [0, 21.8, -12.6], [9, 1.2, 1.2]);
	},
	wave() {
		const r = rng(41), root = grp('wave', null, [0, 0, 0]);
		for (let k = -4; k <= 4; k++) {
			const x = k * 10, z = Math.abs(k) * Math.abs(k) * 0.9, h = 16 - Math.abs(k) * 1.4;
			const g = grp('crest' + (k + 4), root, [x, 0, z]);
			box(g, 'crest', [x, h / 2, z], [11, h, 6], [-14, 0, 0]);
			box(g, 'crest', [x + (r() - 0.5) * 3, h + 1, z - 2], [8, 4, 4], [-30, r() * 20, 0]);
			for (let b = 0; b < 2; b++) box(g, b ? 'bone' : 'flake', [x + (r() - 0.5) * 8, h + 3 + r() * 3, z - 3 - r() * 2], [1.5, 1.5, 1.5], [r() * 90, r() * 90, 0]);
		}
	},
	hand() {
		const root = grp('hands', null, [0, 0, 0]);
		for (const s of [1, -1]) {
			// a hand rising at the side, palm towards the middle; fingers curl over the top (rot about z)
			const side = s > 0 ? 'r' : 'l';
			const h = grp('hand_' + side, root, [s * 14, -2, 0]);
			const arm = box(h, 'bone', [s * 14, 4, 0], [4, 12, 4]);
			box(h, 'flesh', [s * 14.3, 6, 0.5], [4.6, 5, 4.6]);
			const palm = grp('palm_' + side, h, [s * 14, 10, 0]);
			box(palm, 'bone', [s * 13.5, 15, 0], [3, 10, 12]);
			box(palm, 'flesh', [s * 14, 13, 0], [3.4, 4, 10]);
			for (let f = 0; f < 4; f++) {
				const z = -4.5 + f * 3;
				let base = [s * 13.5, 20, z], fg = grp('finger_' + side + f, palm, base.slice());
				const lens = [6, 5, 4.5];
				for (let k = 0; k < 3; k++) {
					const pg = k === 0 ? fg : grp('joint_' + side + f + k, fg, base.slice());
					seg(pg, k === 2 ? 'claw' : 'bone', base, 2.2 - k * 0.35, lens[k], [0, 0, 0]);
					fg = pg;
					base = [base[0], base[1] + lens[k] - 0.3, base[2]];
				}
			}
			const th = grp('thumb_' + side, palm, [s * 13.5, 13, -6]);
			seg(th, 'bone', [s * 13.5, 13, -6], 2.2, 6, [-40, 0, 0]);
			seg(th, 'claw', tip([s * 13.5, 13, -6], 5.7, [-40, 0, 0]), 1.8, 4.5, [-70, 0, 0]);
		}
	},
	// The Verdict (docs/decay-style.md): an executioner's cleaver that falls through a condemned creature. Edge down, origin
	// on the ground under the victim; drawn at the victim's size.
	verdict() {
		// a guillotine blade: the slanted edge reads as execution at any distance; a heavy weight on top carries the brand and
		// two crown hooks. Built as columns whose bottoms climb along the slant (no frame: the blade alone falls).
		const root = grp('verdict', null, [0, 0, 0]), fall = grp('fall', root, [0, 0, 0]);
		const rise = 7, W = 22;
		for (let i = 0; i < 11; i++) {
			const x = -10 + i * 2, yb = rise * (i / 10) + 0.4;
			box(fall, 'blade', [x, (yb + 16) / 2, 0], [2, 16 - yb, i % 2 ? 1.5 : 1.7]);
		}
		box(fall, 'edge', [0, rise / 2 + 0.2, 0], [Math.hypot(W, rise) + 0.4, 0.7, 1.1], [0, 0, Math.atan2(rise, W) / D]);
		box(fall, 'blade', [0, 18.5, 0], [24, 5, 4]);
		box(fall, 'brandglow', [0, 18.5, -2.15], [4, 4, 0.4]);
		box(fall, 'brandglow', [0, 18.5, 2.15], [4, 4, 0.4]);
		for (const sx of [1, -1]) box(fall, 'blade', [sx * 11, 22.5, 0], [2, 3.5, 2], [0, 0, sx * -20]);
	},
	blight() {
		const r = rng(53), root = grp('blight', null, [0, 0, 0]), spread = grp('spread', root, [0, 0, 0]);
		for (let k = 0; k < 22; k++) {
			const a = k / 22 * Math.PI * 2 + r() * 0.2, len = 50 + r() * 60;
			box(spread, k % 2 ? 'rot' : 'vein', [Math.cos(a) * len / 2, 0.3, Math.sin(a) * len / 2], [len, 0.5, 5 + r() * 6], [0, -a / D, 0]);
		}
		for (let k = 0; k < 10; k++) { const a = r() * Math.PI * 2, d = Math.sqrt(r()) * 80; box(spread, 'mire', [Math.cos(a) * d, 0.4, Math.sin(a) * d], [16 + r() * 20, 0.6, 14 + r() * 18], [0, r() * 90, 0]); }
		const ring = grp('ring', root, [0, 0, 0]);
		for (let k = 0; k < 16; k++) {
			const a = k / 16 * Math.PI * 2 + r() * 0.15, d = 104 + r() * 16, x = Math.cos(a) * d, z = Math.sin(a) * d;
			const g = grp('spike' + k, ring, [x, 0, z]);
			const lean = 18 + r() * 25;
			seg(g, k % 3 ? 'bark' : 'bone', [x, -1, z], 3.5, 10 + r() * 10, [-Math.sin(a) * lean, 0, Math.cos(a) * lean]);
		}
	},
};

// ---------------------------------------------------------------- paint: a ramp per part kind (top lit, rough), veins glow
const PAINT = {
	rot: ['#3d2b18', '#2c1f11', '#4b3820', '#5a7a2a'], mire: ['#2f3a17', '#232c11', '#41501f', '#7ea83a'],
	stem: ['#c9bd9c', '#a89c7c', '#8a7e60', null], cap: ['#6d5a3a', '#544428', '#8a7448', '#a8c060'],
	bone: ['#e2d7bb', '#c6b897', '#9a8c6c', '#6e3a33'], bubble: ['#9cc84a', '#7ea83a', '#c8e86a', null],
	bark: ['#1d1712', '#140f0b', '#2b221a', '#6f9a2c'], tip: ['#2b221a', '#1d1712', '#3a2e22', '#8db83a'], thorn: ['#1d1712', '#0f0c09', '#2b221a', null],
	clod: ['#3d2b18', '#2c1f11', '#4b3820', null], puff: ['#6f7f45', '#5a6838', '#839455', '#2c2a1c'], puffdark: ['#3e4527', '#2e341d', '#4c5530', '#1a1810'],
	crest: ['#3d2b18', '#2b1f11', '#56411f', '#8db83a'], flake: ['#5a4126', '#3d2b18', '#6d5232', null],
	flesh: ['#6e3a33', '#552a25', '#8a4b40', '#3d2b18'], claw: ['#2a1d10', '#1c140b', '#3d2b18', null], vein: ['#2c3a14', '#1e2a0d', '#3f5a1a', '#a6dc4a'],
};
function paint() {
	const tex = Texture.all[0], ctx = tex.canvas.getContext('2d'), r = rng(99), k0 = tex.width / (tex.uv_width || tex.width);
	const shade = { up: 1.1, north: 1, west: 0.92, east: 0.86, south: 0.82, down: 0.62 };
	const hx = c => [parseInt(c.slice(1, 3), 16), parseInt(c.slice(3, 5), 16), parseInt(c.slice(5, 7), 16)];
	for (const c of Cube.all) {
		const ramp = PAINT[c.name.replace(/_\d+$/, '')] || PAINT.rot;
		for (const f in c.faces) {
			const uv = c.faces[f].uv.map(v => v * k0), x0 = Math.floor(Math.min(uv[0], uv[2])), y0 = Math.floor(Math.min(uv[1], uv[3]));
			const w = Math.max(1, Math.round(Math.abs(uv[2] - uv[0]))), h = Math.max(1, Math.round(Math.abs(uv[3] - uv[1])));
			for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
				const q = r();
				let col = hx(ramp[q < 0.55 ? 0 : q < 0.85 ? 1 : 2]).map(v => v * shade[f] * (0.94 + r() * 0.12));
				// the accent: glowing veins in the rot, green tips, a little crimson on bone
				if (ramp[3] && r() < (c.name.startsWith('vein') ? 0.35 : 0.06)) col = hx(ramp[3]);
				ctx.fillStyle = `rgb(${col.map(v => Math.max(0, Math.min(255, Math.round(v)))).join(',')})`;
				ctx.fillRect(x0 + x, y0 + y, 1, 1);
			}
		}
	}
	tex.updateChangesAfterEdit();
}

// ---------------------------------------------------------------- clips
function key(anim, bone, channel, t, v, interp = 'catmullrom') {
	const g = Group.all.find(g => g.name === bone);
	if (!g) throw new Error('no bone ' + bone);
	anim.getBoneAnimator(g).addKeyframe({ channel, time: Math.round(t * 1000) / 1000, interpolation: interp, data_points: [{ x: v[0], y: v[1], z: v[2] }] });
}
const s3 = k => [k, k, k];
const CLIPS = {
	ground(A) {
		key(A.rise, 'spread', 'scale', 0, s3(0), 'linear'); key(A.rise, 'spread', 'scale', 0.35, s3(1.08)); key(A.rise, 'spread', 'scale', 0.5, s3(1));
		key(A.rise, 'fungi', 'scale', 0, s3(0), 'linear'); key(A.rise, 'fungi', 'scale', 0.25, s3(0), 'linear'); key(A.rise, 'fungi', 'scale', 0.5, s3(1.15)); key(A.rise, 'fungi', 'scale', 0.6, s3(1));
		for (let k = 0; k < 8; k++) { const o = k * 0.23; key(A.loop, 'bubble' + k, 'scale', 0, s3(0.4), 'linear'); key(A.loop, 'bubble' + k, 'scale', 0.6 + o % 1, s3(1.3)); key(A.loop, 'bubble' + k, 'scale', 1.0 + o % 1, s3(0.2)); key(A.loop, 'bubble' + k, 'scale', 2, s3(0.4)); }
		key(A.end, 'rot', 'position', 0, [0, 0, 0], 'linear'); key(A.end, 'rot', 'position', 0.6, [0, -2.5, 0]);
		key(A.end, 'rot', 'scale', 0, s3(1), 'linear'); key(A.end, 'rot', 'scale', 0.6, s3(0.6));
	},
	roots(A) {
		for (let k = 0; k < 7; k++) {
			const g = 'root' + k, o = (k % 4) * 0.05;
			key(A.rise, g, 'position', 0, [0, -24, 0], 'linear'); key(A.rise, g, 'position', o, [0, -24, 0], 'linear'); key(A.rise, g, 'position', o + 0.22, [0, 2, 0]); key(A.rise, g, 'position', o + 0.32, [0, 0, 0]);
			key(A.rise, g, 'scale', 0, [0.6, 0.2, 0.6], 'linear'); key(A.rise, g, 'scale', o + 0.25, [1, 1.08, 1]); key(A.rise, g, 'scale', o + 0.35, s3(1));
			key(A.loop, g, 'rotation', 0, [0, 0, 0], 'linear'); key(A.loop, g, 'rotation', 0.6 + (k % 3) * 0.2, [2 * (k % 2 ? 1 : -1), 0, 2]); key(A.loop, g, 'rotation', 1.6, [0, 0, 0]);
			key(A.end, g, 'position', 0, [0, 0, 0], 'linear'); key(A.end, g, 'position', 0.6, [0, -26, 0]);
		}
	},
	cloud(A) {
		key(A.rise, 'cloud', 'scale', 0, s3(0.1), 'linear'); key(A.rise, 'cloud', 'scale', 0.4, s3(1.1)); key(A.rise, 'cloud', 'scale', 0.6, s3(1));
		key(A.loop, 'spin', 'rotation', 0, [0, 0, 0], 'linear'); key(A.loop, 'spin', 'rotation', 4, [0, 360, 0], 'linear');
		for (let k = 0; k < 22; k++) { const o = (k * 0.37) % 1.5; key(A.loop, 'puff' + k, 'position', 0, [0, 0, 0], 'linear'); key(A.loop, 'puff' + k, 'position', 1 + o, [0, 2.5, 0]); key(A.loop, 'puff' + k, 'position', 4, [0, 0, 0]);
			key(A.loop, 'puff' + k, 'scale', 0, s3(1), 'linear'); key(A.loop, 'puff' + k, 'scale', 2 + o, s3(1.15)); key(A.loop, 'puff' + k, 'scale', 4, s3(1)); }
		// the skull breathes: it swells out of the smoke and sinks back in
		key(A.loop, 'skull', 'scale', 0, s3(0.85), 'linear'); key(A.loop, 'skull', 'scale', 1.6, s3(1.06)); key(A.loop, 'skull', 'scale', 2.4, s3(1.0)); key(A.loop, 'skull', 'scale', 4, s3(0.85));
		key(A.loop, 'skull', 'position', 0, [0, 0, 0], 'linear'); key(A.loop, 'skull', 'position', 1.6, [0, 1.2, -0.8]); key(A.loop, 'skull', 'position', 4, [0, 0, 0]);
		key(A.end, 'cloud', 'scale', 0, s3(1), 'linear'); key(A.end, 'cloud', 'scale', 0.6, s3(0.2));
		key(A.end, 'cloud', 'position', 0, [0, 0, 0], 'linear'); key(A.end, 'cloud', 'position', 0.6, [0, 8, 0]);
	},
	wave(A) {
		for (let k = 0; k < 9; k++) {
			const g = 'crest' + k, o = Math.abs(k - 4) * 0.03;
			key(A.rise, g, 'scale', 0, [1, 0, 1], 'linear'); key(A.rise, g, 'scale', o, [1, 0, 1], 'linear'); key(A.rise, g, 'scale', o + 0.2, [1, 1.15, 1]); key(A.rise, g, 'scale', o + 0.3, s3(1));
			key(A.loop, g, 'rotation', 0, [0, 0, 0], 'linear'); key(A.loop, g, 'rotation', 0.25 + (k % 2) * 0.1, [-8, 0, 0]); key(A.loop, g, 'rotation', 0.5, [0, 0, 0]);
			key(A.end, g, 'rotation', 0, [0, 0, 0], 'linear'); key(A.end, g, 'rotation', 0.5, [-70, 0, 0]);
			key(A.end, g, 'scale', 0, s3(1), 'linear'); key(A.end, g, 'scale', 0.6, [1, 0.1, 1]);
		}
	},
	hand(A) {
		// rise: up out of the ground (0.45 s), the fingers open; then they close over the middle (crush at 0.7 s = tick 14)
		for (const s of [1, -1]) {
			const side = s > 0 ? 'r' : 'l', h = 'hand_' + side, curl = s;
			key(A.rise, h, 'position', 0, [0, -34, 0], 'linear'); key(A.rise, h, 'position', 0.4, [0, 2, 0]); key(A.rise, h, 'position', 0.5, [0, 0, 0]);
			key(A.rise, h, 'rotation', 0, [0, 0, s * -20], 'linear'); key(A.rise, h, 'rotation', 0.45, [0, 0, s * -18]); key(A.rise, h, 'rotation', 0.7, [0, 0, s * 4]);
			for (let f = 0; f < 4; f++) for (let k = 0; k < 3; k++) {
				const b = k === 0 ? 'finger_' + side + f : 'joint_' + side + f + k;
				key(A.rise, b, 'rotation', 0, [0, 0, curl * -25], 'linear'); key(A.rise, b, 'rotation', 0.5, [0, 0, curl * -30]); key(A.rise, b, 'rotation', 0.7, [0, 0, curl * (k === 0 ? 55 : 48)]);
				key(A.loop, b, 'rotation', 0, [0, 0, curl * (k === 0 ? 55 : 48)], 'linear'); key(A.loop, b, 'rotation', 0.25, [0, 0, curl * (k === 0 ? 60 : 52)]); key(A.loop, b, 'rotation', 0.5, [0, 0, curl * (k === 0 ? 55 : 48)]);
				key(A.end, b, 'rotation', 0, [0, 0, curl * (k === 0 ? 55 : 48)], 'linear'); key(A.end, b, 'rotation', 0.3, [0, 0, curl * -20]);
			}
			key(A.loop, h, 'rotation', 0, [0, 0, s * 4], 'linear'); key(A.loop, h, 'rotation', 0.12, [2, 0, s * 5]); key(A.loop, h, 'rotation', 0.25, [0, 0, s * 4]);
			key(A.end, h, 'rotation', 0, [0, 0, s * 4], 'linear'); key(A.end, h, 'rotation', 0.3, [0, 0, s * -18]);
			key(A.end, h, 'position', 0, [0, 0, 0], 'linear'); key(A.end, h, 'position', 0.3, [0, 0, 0], 'linear'); key(A.end, h, 'position', 0.6, [0, -36, 0]);
		}
	},
	verdict(A) {
		// materialises high above, hangs (a beat of dread), lifts a touch, then falls through the victim in two ticks (lands at
		// 0.25 s = tick 5, the moment Decompose deals its damage)
		key(A.rise, 'fall', 'position', 0, [0, 46, 0], 'linear'); key(A.rise, 'fall', 'position', 0.12, [0, 38, 0]);
		key(A.rise, 'fall', 'position', 0.18, [0, 40, 0]); key(A.rise, 'fall', 'position', 0.25, [0, 0, 0], 'linear');
		key(A.rise, 'fall', 'scale', 0, s3(0.5), 'linear'); key(A.rise, 'fall', 'scale', 0.12, s3(1)); key(A.rise, 'fall', 'scale', 0.25, s3(1));
		key(A.rise, 'fall', 'rotation', 0, [0, 0, 0], 'linear'); key(A.rise, 'fall', 'rotation', 0.25, [0, 0, 0], 'linear');
		key(A.rise, 'fall', 'rotation', 0.3, [0, 0, 2.5]); key(A.rise, 'fall', 'rotation', 0.36, [0, 0, -1]); key(A.rise, 'fall', 'rotation', 0.42, [0, 0, 0]);
		key(A.loop, 'fall', 'rotation', 0, [0, 0, 0], 'linear'); key(A.loop, 'fall', 'rotation', 0.5, [0, 0, 0.6]); key(A.loop, 'fall', 'rotation', 1, [0, 0, 0]);
		key(A.end, 'fall', 'position', 0, [0, 0, 0], 'linear'); key(A.end, 'fall', 'position', 0.6, [0, -8, 0]);
	},
	blight(A) {
		key(A.rise, 'spread', 'scale', 0, s3(0), 'linear'); key(A.rise, 'spread', 'scale', 0.8, s3(1.05)); key(A.rise, 'spread', 'scale', 1, s3(1));
		key(A.rise, 'ring', 'position', 0, [0, -22, 0], 'linear'); key(A.rise, 'ring', 'position', 0.5, [0, -22, 0], 'linear'); key(A.rise, 'ring', 'position', 0.9, [0, 1, 0]); key(A.rise, 'ring', 'position', 1, [0, 0, 0]);
		key(A.loop, 'spread', 'scale', 0, s3(1), 'linear'); key(A.loop, 'spread', 'scale', 1, [1.03, 1, 1.03]); key(A.loop, 'spread', 'scale', 2, s3(1));
		key(A.loop, 'ring', 'rotation', 0, [0, 0, 0], 'linear'); key(A.loop, 'ring', 'rotation', 2, [0, 6, 0]);
		key(A.end, 'blight', 'scale', 0, s3(1), 'linear'); key(A.end, 'blight', 'scale', 0.6, s3(0.05));
	},
};
const LEN = { verdict: [0.45, 1, 0.6], ground: [0.6, 2, 0.6], roots: [0.7, 1.6, 0.6], cloud: [0.6, 4, 0.6], wave: [0.4, 0.5, 0.6], hand: [0.7, 0.5, 0.6], blight: [1, 2, 0.6] };

const name = 'decay_' + DM_MODEL;
if (DM_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = Project.model_identifier = Project.geometry_name = name;
	Project.box_uv = false;
	BUILD[DM_MODEL]();
	Canvas.updateAll();
	return Cube.all.length;
}
if (DM_MODE === 'paint') { paint(); return 'painted'; }
if (DM_MODE === 'anim') {
	Animation.all.slice().forEach(a => a.remove(false));
	const [lr, ll, le] = LEN[DM_MODEL];
	const A = { rise: new Animation({ name: 'rise', length: lr, loop: 'hold', snapping: 100 }).add(false),
		loop: new Animation({ name: 'loop', length: ll, loop: 'loop', snapping: 100 }).add(false),
		end: new Animation({ name: 'end', length: le, loop: 'hold', snapping: 100 }).add(false) };
	CLIPS[DM_MODEL](A);
	// GeckoLib wants at least one keyframe in every clip
	for (const a of Object.values(A)) if (!Object.keys(a.animators).length) key(a, Group.all[0].name, 'rotation', 0, [0, 0, 0], 'linear');
	return Animation.all.map(a => a.name);
}
if (DM_MODE === 'save') {
	ModelProject.all.find(p => p.name === name).select();
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + name + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\' + name + '.png', { content: Texture.all[0].getDataURL(), savetype: 'image' });
	const file = Animator.buildFile();
	Blockbench.writeFile(ASSETS + 'animations\\' + name + '.animation.json', { content: JSON.stringify(file, null, '\t') });
	const path = ROOT + 'blockbench\\' + name + '.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return 'saved ' + name;
}
