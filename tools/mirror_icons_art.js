// Hand-drawn 16x16 icons for the Mirror path (skills and passives), drawn with the same small helpers and the same look
// as tools/fate_icons_art.js (shaded fills, 1px dark outline). Chrome is drawn the way pixel art shows a mirror: a bright
// top, a dark horizon band across the middle, a light reflection below, white glints, a thin cyan rim.
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read): it paints each grid into a PNG under
// assets/maxi/textures/gui/skill/ and returns a preview sheet (8x scale) to judge them.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\';
const PAL = { o: '#0b0d12',
	s: '#f4f7fb', S: '#c9ced6', t: '#8d949f', T: '#565c67', u: '#30353e',   // chrome ramp
	c: '#8fe3ff', C: '#3fb4e0',                                             // cyan rim / glow
	b: '#4a5260', B: '#343a46',                                             // you (dark clothes)
	k: '#e0b48c',                                                           // your skin
	e: '#a0283a', E: '#6a1826',                                             // the foe (dark red)
	g: '#5aa646', G: '#3a7a2c',                                             // a creeper
	w: '#a07a4c', W: '#6e5232',                                             // arrow shaft
	'+': '#ffffff' };

// ---- helpers ---------------------------------------------------------------------------------------------------------------
const mk = () => Array.from({ length: 16 }, () => Array(16).fill('.'));
const El = (cx, cy, rx, ry) => (x, y) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
const Ring = (cx, cy, rx, ry, k) => (x, y) => { const v = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2; return v <= 1 && v >= k; };
const Rc = (x0, y0, x1, y1) => (x, y) => x >= x0 && x <= x1 && y >= y0 && y <= y1;
const and = (a, b) => (x, y) => a(x, y) && b(x, y);
const not = a => (x, y) => !a(x, y);
function pts(pred) { const p = []; for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (pred(x, y)) p.push([x, y]); return p; }
/** A plain shaded fill, lit from the top left (three shades). */
function fill(g, pred, c) {
	const p = pts(pred); if (!p.length) return;
	const x0 = Math.min(...p.map(q => q[0])), x1 = Math.max(...p.map(q => q[0])), y0 = Math.min(...p.map(q => q[1])), y1 = Math.max(...p.map(q => q[1]));
	for (const [x, y] of p) { const t = ((x - x0) / Math.max(1, x1 - x0) + (y - y0) / Math.max(1, y1 - y0)) / 2; g[y][x] = t < 0.3 ? c[0] : t > 0.62 ? c[2] : c[1]; }
}
/** Chrome: bright sky on top, a dark horizon band a little above the middle, a light reflection of the ground below. */
function chrome(g, pred, tilt = 0.25) {
	const p = pts(pred); if (!p.length) return;
	const x0 = Math.min(...p.map(q => q[0])), x1 = Math.max(...p.map(q => q[0])), y0 = Math.min(...p.map(q => q[1])), y1 = Math.max(...p.map(q => q[1]));
	for (const [x, y] of p) {
		const t = (y - y0) / Math.max(1, y1 - y0) + tilt * ((x - x0) / Math.max(1, x1 - x0) - 0.5);
		g[y][x] = t < 0.18 ? 's' : t < 0.4 ? 'S' : t < 0.52 ? 'u' : t < 0.62 ? 'T' : t < 0.82 ? 't' : 'S';
	}
}
const px = (g, list, ch) => { for (const [x, y] of list) if (x >= 0 && x < 16 && y >= 0 && y < 16) g[y][x] = ch; };
function line(g, x0, y0, x1, y1, ch, thick) {
	const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
	for (let i = 0; i <= n; i++) {
		const x = Math.round(x0 + (x1 - x0) * i / (n || 1)), y = Math.round(y0 + (y1 - y0) * i / (n || 1));
		px(g, [[x, y]], ch); if (thick) px(g, [[x + 1, y]], thick);
	}
}
function out(g) {
	const o = g.map(r => r.slice());
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		if (g[y][x] !== '.') continue;
		for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const c = g[y + dy] && g[y + dy][x + dx]; if (c && c !== '.' && c !== '+' && c !== 'c') { o[y][x] = 'o'; break; } }
	}
	return o;
}
/** A small standing figure: head at (cx, top), body below; kind 'you' (dark, skin face) or 'chrome' or 'foe'. */
function figure(g, cx, top, kind, h = 9) {
	const body = Rc(cx - 1, top + 3, cx + 1, top + h - 3), legs = (x, y) => y > top + h - 3 && y <= top + h && (x === cx - 1 || x === cx + 1);
	const arms = (x, y) => y >= top + 3 && y <= top + 5 && (x === cx - 2 || x === cx + 2);
	const head = Rc(cx - 1, top, cx + 1, top + 2);
	const all = (x, y) => body(x, y) || legs(x, y) || arms(x, y) || head(x, y);
	if (kind === 'chrome') chrome(g, all, 0);
	else if (kind === 'foe') fill(g, all, 'eEE');
	else { fill(g, (x, y) => all(x, y) && !head(x, y), 'bBB'); fill(g, head, 'kkk'); }
}
/** A chrome droplet (vial of mercury) filled to f. */
function drop(g, f) {
	const shape = (x, y) => (y >= 6 && El(7.5, 10, 5, 5)(x, y)) || (y < 7 && y >= 1 && Math.abs(x - 7.5) <= (y - 1) * 0.75);
	fill(g, shape, 'TuB');
	const lvl = 15 - Math.round(f * 13);
	chrome(g, (x, y) => shape(x, y) && y >= lvl);
	px(g, [[5, 8], [5, 9]], '+');
}
const arrow = (g, x0, y0, x1, y1) => { line(g, x0, y0, x1, y1, 'w'); px(g, [[x1, y1]], 'S'); px(g, [[x0, y0]], 'W'); };

const ICONS = {
	mirror_parry: () => { // a round chrome mirror; an arrow strikes it and bounces back with a cyan flash
		const g = mk();
		chrome(g, El(6, 8.5, 5, 6.5));
		fill(g, Ring(6, 8.5, 5, 6.5, 0.72), 'SSt');
		px(g, [[4, 4], [4, 5], [3, 6]], '+');
		arrow(g, 15, 2, 11, 6); arrow(g, 11, 9, 15, 13);
		px(g, [[11, 7], [12, 8], [10, 8]], 'c'); px(g, [[11, 8]], '+');
		return out(g);
	},
	mirror_copy: () => { // a creeper face and its chrome copy beside it, a cyan spark between
		const g = mk();
		fill(g, Rc(0, 3, 6, 9), 'gGG'); px(g, [[1, 5], [2, 5], [4, 5], [5, 5], [3, 6], [2, 7], [3, 7], [4, 7], [2, 8], [4, 8]], 'o');
		chrome(g, Rc(9, 6, 15, 12), 0); px(g, [[10, 8], [11, 8], [13, 8], [14, 8], [12, 9], [11, 10], [12, 10], [13, 10], [11, 11], [13, 11]], 'T');
		px(g, [[7, 2], [8, 3], [7, 4], [6, 3]], 'c'); px(g, [[7, 3]], '+');
		px(g, [[10, 6]], '+');
		return out(g);
	},
	mirror_doubles: () => { // you in the middle, a chrome double mirrored on each side
		const g = mk();
		figure(g, 2, 4, 'chrome'); figure(g, 13, 4, 'chrome'); figure(g, 7, 3, 'you', 11);
		px(g, [[0, 14], [1, 14], [3, 14], [4, 14], [11, 14], [12, 14], [14, 14], [15, 14]], 'c');
		return out(g);
	},
	mirror_shards: () => { // chrome blades fanning out from a hand, one bouncing off a wall
		const g = mk();
		fill(g, Rc(14, 0, 15, 9), 'TTu');
		chrome(g, El(2, 13, 2, 2));
		line(g, 3, 11, 9, 5, 'S', 's'); line(g, 4, 12, 12, 9, 'S'); line(g, 3, 10, 5, 2, 's', 'S');
		line(g, 13, 4, 9, 1, 't'); px(g, [[13, 4], [13, 5]], 'c');
		px(g, [[9, 5], [12, 9], [5, 2]], '+');
		return out(g);
	},
	mirror_wall: () => { // a curved chrome wall rising from a pool, an arrow turned back off it
		const g = mk();
		chrome(g, (x, y) => y >= 2 && y <= 13 && x >= 7 + Math.round(((y - 8) / 6) ** 2 * 2) && x <= 10 + Math.round(((y - 8) / 6) ** 2 * 2), 0);
		px(g, [[8, 1], [10, 1], [9, 0]], 'S');
		fill(g, Rc(4, 14, 14, 15), 'StT');
		arrow(g, 0, 5, 6, 6); arrow(g, 6, 8, 1, 11);
		px(g, [[6, 7]], 'c');
		return out(g);
	},
	mirror_lance: () => { // the arm stretched into a long liquid spike through a foe
		const g = mk();
		fill(g, Rc(0, 12, 2, 15), 'kkk'); fill(g, Rc(0, 14, 3, 15), 'bBB');
		line(g, 2, 12, 14, 1, 'S', 's'); line(g, 3, 13, 13, 3, 't');
		fill(g, El(10, 5.5, 1.6, 1.6), 'eEE'); px(g, [[10, 4]], 'S');
		px(g, [[15, 0]], '+'); px(g, [[6, 8], [12, 1]], 'c');
		return out(g);
	},
	mirror_prison: () => { // four chrome panels boxing a foe, its chrome reflection punching it
		const g = mk();
		chrome(g, Rc(0, 1, 1, 15), 0); chrome(g, Rc(14, 1, 15, 15), 0); fill(g, Rc(2, 0, 13, 1), 'sSS'); fill(g, Rc(2, 14, 13, 15), 'tTT');
		figure(g, 5, 4, 'foe'); figure(g, 10, 4, 'chrome');
		px(g, [[7, 7], [8, 7]], 'c');
		return out(g);
	},
	mirror_flow: () => { // a puddle streaming along the ground into a figure that re-forms from it
		const g = mk();
		chrome(g, El(3, 13.5, 3, 1.5)); fill(g, Rc(3, 13, 11, 14), 'StT');
		figure(g, 12, 3, 'chrome', 10);
		px(g, [[6, 11], [8, 11], [7, 10]], 'c'); px(g, [[2, 12]], '+');
		return out(g);
	},
	mirror_liquid: () => { // a chrome head and shoulder with a hole flowing shut, the arm running into a blade
		const g = mk();
		chrome(g, El(6, 5, 3.6, 4));
		chrome(g, Rc(1, 9, 11, 15), 0.1);
		fill(g, El(7, 12, 1.6, 1.6), 'uuu'); fill(g, Ring(7, 12, 2.4, 2.4, 0.55), 'ccC');
		px(g, [[5, 5], [7, 5]], 's');
		line(g, 12, 9, 15, 1, 'S', 's'); px(g, [[15, 0]], '+');
		px(g, [[3, 2]], '+');
		return out(g);
	},
	mirror_bloom: () => { // you kneeling at the heart of a chrome bloom: tapering spikes burst out of a mercury floor, longer and more tilted outward
		const g = mk();
		chrome(g, El(7.5, 14.6, 8, 1.7), 0);
		// a spike: a cone from a 2.2 px base at (bx, 13.5) to its tip, lit on the left (s), dark on the right (t)
		const spike = (bx, tx, ty) => {
			const dx = tx - bx, dy = ty - 13.5, len = Math.hypot(dx, dy);
			for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
				const u = ((x + 0.5 - bx) * dx + (y + 0.5 - 13.5) * dy) / (len * len);
				if (u < 0 || u > 1) continue;
				const side = ((x + 0.5 - bx) * dy - (y + 0.5 - 13.5) * dx) / len;
				if (Math.abs(side) <= 1.15 * (1 - u) + 0.35) g[y][x] = side > 0.25 ? 's' : side < -0.4 ? 't' : 'S';
			}
			px(g, [[Math.round(tx - 0.5), Math.round(ty - 0.5)]], '+');
		};
		spike(1.5, 0.5, 1.5); spike(4.5, 3, 5.5); spike(11.5, 13, 5.5); spike(14.5, 15.5, 1.5);
		spike(6.2, 5.6, 10.5); spike(9.8, 10.4, 10.5);
		figure(g, 8, 7, 'you', 7);
		px(g, [[6, 14], [10, 14]], 'c');
		return out(g);
	},
	mirror_p_cap1: () => { const g = mk(); drop(g, 0.45); return out(g); },
	mirror_p_cap2: () => { const g = mk(); drop(g, 0.92); px(g, [[12, 2], [13, 1]], '+'); return out(g); },
	mirror_p_regen: () => { // the drop, and beads rising back into it
		const g = mk(); drop(g, 0.55);
		px(g, [[1, 3], [14, 5], [2, 8]], 'S'); px(g, [[1, 2], [14, 4], [2, 7]], 's'); px(g, [[13, 1]], 'c');
		return out(g);
	},
	mirror_p_window: () => { // the mirror with a cyan arc of the parry window and a glint at its start
		const g = mk();
		chrome(g, El(7.5, 8, 4.5, 5.5));
		fill(g, and(Ring(7.5, 8, 7.4, 7.4, 0.8), (x, y) => y < 8 || x > 9), 'cCC');
		px(g, [[7, 0], [8, 0]], '+'); px(g, [[5, 5]], '+');
		return out(g);
	},
	mirror_p_third: () => { // three chrome figures
		const g = mk();
		figure(g, 2, 5, 'chrome'); figure(g, 7, 3, 'chrome', 11); figure(g, 13, 5, 'chrome');
		return out(g);
	},
	mirror_p_fourth: () => { // four chrome figures, two in the back
		const g = mk();
		figure(g, 4, 1, 'chrome', 8); figure(g, 11, 1, 'chrome', 8);
		figure(g, 1, 6, 'chrome'); figure(g, 14, 6, 'chrome'); figure(g, 7, 6, 'you');
		return out(g);
	},
	mirror_p_skin: () => { // a forearm sheathed in chrome, a fist striking it is thrown back
		const g = mk();
		chrome(g, (x, y) => Math.abs((x - y * 0.55) - 3) <= 2 && y >= 2 && y <= 15, 0.1);
		fill(g, Rc(10, 3, 14, 7), 'eEE');
		line(g, 9, 5, 7, 5, 'c'); px(g, [[12, 9], [13, 10], [14, 11]], 'E');
		px(g, [[4, 4]], '+');
		return out(g);
	},
	mirror_p_memory: () => { // two stored copies: a fireball and a creeper face, each in a chrome frame
		const g = mk();
		chrome(g, and(Rc(0, 0, 8, 8), not(Rc(2, 2, 6, 6))), 0); fill(g, El(4, 4, 2, 2), 'eEE'); px(g, [[3, 3]], '+');
		chrome(g, and(Rc(7, 7, 15, 15), not(Rc(9, 9, 13, 13))), 0); fill(g, Rc(9, 9, 13, 13), 'gGG'); px(g, [[10, 10], [12, 10], [11, 11], [10, 12], [12, 12]], 'o');
		return out(g);
	},
};

const problems = [], written = [], rendered = {};
function paint(path, rows, id) {
	rows = rows.map(r => (typeof r === 'string' ? r : r.join('')));
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 16;
	const ctx = canvas.getContext('2d');
	rows.forEach((row, y) => [...row].forEach((ch, x) => {
		if (ch === '.') return;
		if (!PAL[ch]) { problems.push(`${id} row ${y}: unknown colour ${ch}`); return; }
		ctx.fillStyle = PAL[ch]; ctx.fillRect(x, y, 1, 1);
	}));
	if (typeof PREVIEW_ONLY === 'undefined') Blockbench.writeFile(path, { content: canvas.toDataURL('image/png'), savetype: 'image' });
	written.push(id); rendered[id] = canvas;
}
for (const [id, def] of Object.entries(ICONS)) paint(ROOT + 'gui\\skill\\' + id + '.png', def(), id);
// preview sheet: every icon at 8x on a dark slot, as the skill tree shows them
const ids = Object.keys(rendered), S = 8, cell = 16 * S + 12, cols = 6;
const sheet = document.createElement('canvas');
sheet.width = cols * cell; sheet.height = Math.ceil(ids.length / cols) * cell;
const sc = sheet.getContext('2d');
sc.fillStyle = '#1b1e26'; sc.fillRect(0, 0, sheet.width, sheet.height);
sc.imageSmoothingEnabled = false;
ids.forEach((id, i) => sc.drawImage(rendered[id], (i % cols) * cell + 6, Math.floor(i / cols) * cell + 6, 16 * S, 16 * S));
return { __image: sheet.toDataURL('image/png'), written: written.length, problems };
