// Hand-drawn 16x16 icons for the Illusion path (skills, passives, mastery), as pixel grids drawn with the same small helpers
// and the same look as tools/decay_icons_art.js (shaded fills lit from the top left, 1px dark outline). Run inside Blockbench
// (MCP eval_code, reads this file with Blockbench.read): II_MODE 'preview' returns an enlarged sheet, 'write' paints each grid
// into assets/maxi/textures/gui/skill/<id>.png. Palette: deep violet, silver, pale lavender, dark indigo, a little cyan.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\';
const PAL = { o: '#0c0a1c',
	c: '#7fe8ff', C: '#4fb8d8',                                  // cyan glints
	w: '#ece6ff', W: '#ffffff', l: '#c8b8f0', L: '#9a88d0',      // glass: lavender-white to lavender
	v: '#a07cf0', V: '#7a50d8', u: '#4e3296',                    // violet
	i: '#3a2c7c', j: '#22184e',                                  // indigo
	g: '#d8dce8', G: '#9aa0b4',                                  // silver
	s: '#e0b08a', S: '#c08a64',                                  // skin
	b: '#6a5a48', m: '#c83a4a', M: '#8a2030',                    // hilt, a foe's red eye
	'+': '#f4ffff', '*': '#c8fbff' };

// ---- helpers (as in decay_icons_art.js) ---------------------------------------------------------------------------------
const mk = () => Array.from({ length: 16 }, () => Array(16).fill('.'));
const E = (cx, cy, rx, ry) => (x, y) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
const Ering = (cx, cy, rx, ry, k) => (x, y) => { const v = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2; return v <= 1 && v >= k; };
const R = (x0, y0, x1, y1) => (x, y) => x >= x0 && x <= x1 && y >= y0 && y <= y1;
const and = (a, b) => (x, y) => a(x, y) && b(x, y);
const not = a => (x, y) => !a(x, y);
function fill(g, pred, c) {
	const pts = [];
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (pred(x, y)) pts.push([x, y]);
	if (!pts.length) return;
	const x0 = Math.min(...pts.map(p => p[0])), x1 = Math.max(...pts.map(p => p[0]));
	const y0 = Math.min(...pts.map(p => p[1])), y1 = Math.max(...pts.map(p => p[1]));
	for (const [x, y] of pts) {
		const t = ((x - x0) / Math.max(1, x1 - x0) + (y - y0) / Math.max(1, y1 - y0)) / 2;
		g[y][x] = t < 0.3 ? c[0] : t > 0.62 ? c[2] : c[1];
	}
}
const px = (g, list, ch) => { for (const [x, y] of list) if (x >= 0 && x < 16 && y >= 0 && y < 16) g[y][x] = ch; };
function line(g, x0, y0, x1, y1, ch) {
	const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
	for (let i = 0; i <= n; i++) px(g, [[Math.round(x0 + (x1 - x0) * i / (n || 1)), Math.round(y0 + (y1 - y0) * i / (n || 1))]], ch);
}
/** An arc of a circle (centre cx, cy, radius r) from angle a0 to a1 (degrees, 0 = right, 90 = down). */
function arc(g, cx, cy, r, a0, a1, ch) {
	for (let a = a0; a <= a1; a += 2) px(g, [[Math.round(cx + r * Math.cos(a * Math.PI / 180)), Math.round(cy + r * Math.sin(a * Math.PI / 180))]], ch);
}
function out(g) {
	const o = g.map(r => r.slice());
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		if (g[y][x] !== '.') continue;
		for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
			const c = g[y + dy] && g[y + dy][x + dx];
			if (c && c !== '.' && c !== '+' && c !== '*') { o[y][x] = 'o'; break; }
		}
	}
	return o;
}

/** A small standing figure 5 px wide, 12 px tall, top-left at (x, y): head and arms in top, body and legs in bottom. */
function fig(g, x, y, top, bottom = top) {
	fill(g, R(x + 1, y, x + 3, y + 2), top);
	fill(g, R(x + 1, y + 3, x + 3, y + 7), bottom);
	fill(g, R(x, y + 3, x, y + 6), top); fill(g, R(x + 4, y + 3, x + 4, y + 6), top);
	fill(g, R(x + 1, y + 8, x + 1, y + 11), bottom); fill(g, R(x + 3, y + 8, x + 3, y + 11), bottom);
}

const ICONS = {
	illusion_doubles: () => { // the real figure in front, two reflections stepping out of it to either side
		const g = mk();
		fig(g, 0, 3, 'wlL', 'lLL'); fig(g, 11, 3, 'wlL', 'lLL');
		fig(g, 5, 1, 'sSs', 'vVu');
		px(g, [[1, 1], [14, 1], [7, 14]], 'c');
		return out(g);
	},
	illusion_step: () => { // a fading reflection left behind, the real one already ahead, a mirror pane between them
		const g = mk();
		fig(g, 0, 3, 'uuu');
		fill(g, R(6, 1, 8, 14), 'wlL'); px(g, [[6, 0], [7, 0], [8, 0], [6, 15], [7, 15], [8, 15]], 'G'); px(g, [[7, 3], [7, 4]], 'W');
		fig(g, 10, 2, 'sSs', 'iij');
		px(g, [[4, 6], [5, 8], [4, 10]], 'L');
		return out(g);
	},
	illusion_assault: () => { // four blades converging on one point: three of glass, one real and bright
		const g = mk();
		line(g, 1, 1, 6, 6, 'L'); line(g, 14, 1, 9, 6, 'L'); line(g, 1, 14, 6, 9, 'L');
		line(g, 14, 14, 9, 9, 'W'); line(g, 15, 13, 10, 8, 'G'); px(g, [[13, 14], [14, 13]], 'G');
		px(g, [[0, 0], [15, 0], [0, 15]], 'u'); px(g, [[15, 15]], 'V');
		fill(g, E(7.5, 7.5, 1.6, 1.6), 'mMm');
		return out(g);
	},
	illusion_prison: () => { // a ring of standing mirrors seen from above at an angle, a small figure trapped inside
		const g = mk();
		const panes = [[1, 6], [4, 3], [8, 2], [12, 4], [14, 8], [11, 12], [6, 13], [2, 10]];
		for (const [x, y] of panes) { fill(g, R(x - 1, y - 1, x, y + 1), 'wlL'); px(g, [[x - 1, y - 2], [x, y - 2]], 'G'); }
		fill(g, E(7.5, 8.5, 1, 1), 'sSs'); fill(g, R(7, 10, 8, 11), 'iij');
		px(g, [[4, 8], [11, 8]], 'c');
		return out(g);
	},
	illusion_misdirect: () => { // a smiling mask, cracked down the middle like a mirror, the right half silver
		const g = mk();
		const face = E(7.5, 7.5, 6, 6.5);
		fill(g, and(face, (x) => x <= 7), 'vVu');
		fill(g, and(face, (x) => x >= 8), 'wlL');
		px(g, [[4, 6], [5, 6], [5, 5]], 'j'); px(g, [[10, 6], [11, 6], [10, 5]], 'j');
		px(g, [[4, 10], [5, 11], [6, 11], [7, 11], [8, 11], [9, 11], [10, 10]], 'j');
		line(g, 7, 1, 8, 4, 'W'); line(g, 8, 4, 7, 8, 'W'); line(g, 7, 8, 8, 13, 'W');
		px(g, [[13, 2]], 'c');
		return out(g);
	},
	illusion_infinite: () => { // a crown of mirror slivers floating over two glinting eyes
		const g = mk();
		const h = [5, 3, 6, 2, 6, 3, 5];
		h.forEach((hh, i) => { const x = 2 + i * 2; fill(g, R(x, 8 - hh, x + 1, 8), 'wlL'); px(g, [[x, 8 - hh]], 'W'); });
		fill(g, R(1, 9, 14, 10), 'GgG');
		px(g, [[7, 9], [8, 9]], 'V');
		px(g, [[4, 13], [5, 13], [10, 13], [11, 13]], 'c'); px(g, [[4, 14], [11, 14]], 'C');
		return out(g);
	},
	illusion_p_replication: () => { // two identical figures, one solid, one of glass, a bright mark between
		const g = mk();
		fig(g, 1, 2, 'sSs', 'iij'); fig(g, 10, 2, 'wlL', 'lLL');
		px(g, [[7, 6], [8, 6], [7, 8], [8, 8]], 'c');
		return out(g);
	},
	illusion_p_presence: () => { // a foe's eye drawn aside to a glass figure
		const g = mk();
		fill(g, E(4, 5, 3.4, 2.2), 'wwg'); fill(g, E(5, 5, 1.2, 1.2), 'mMm');
		fig(g, 10, 4, 'wlL', 'lLL');
		line(g, 7, 7, 9, 9, 'V'); px(g, [[9, 8], [8, 9]], 'V');
		return out(g);
	},
	illusion_p_momentum: () => { // a blade with a trail of three glassy afterimages behind it
		const g = mk();
		line(g, 13, 2, 7, 8, 'W'); line(g, 14, 2, 8, 8, 'g'); px(g, [[6, 9], [5, 10], [7, 10], [5, 8]], 'G'); px(g, [[4, 11], [3, 12]], 'b');
		line(g, 10, 2, 5, 7, 'L'); line(g, 7, 2, 3, 6, 'u'); line(g, 4, 2, 1, 5, 'j');
		px(g, [[13, 4], [12, 6]], 'c');
		return out(g);
	},
	illusion_p_shatter: () => { // an eye seen through cracked glass
		const g = mk();
		fill(g, E(7.5, 7.5, 6.5, 4), 'wwg'); fill(g, E(7.5, 7.5, 2.4, 2.4), 'vVu'); fill(g, E(7.5, 7.5, 1, 1), 'jjj');
		line(g, 2, 1, 7, 7, 'W'); line(g, 7, 7, 13, 3, 'W'); line(g, 7, 7, 9, 14, 'W'); line(g, 7, 7, 1, 11, 'W');
		return out(g);
	},
	illusion_p_endless: () => { // two mirrors facing each other: frames inside frames, receding forever
		const g = mk();
		for (let k = 0; k < 4; k++) {
			const a = k * 2, ch = ['G', 'g', 'L', 'V'][k];
			line(g, a, a, 15 - a, a, ch); line(g, a, 15 - a, 15 - a, 15 - a, ch); line(g, a, a, a, 15 - a, ch); line(g, 15 - a, a, 15 - a, 15 - a, ch);
		}
		fill(g, R(7, 7, 8, 8), 'WWc');
		return out(g);
	},
};

const problems = [];
const grids = {};
for (const [id, def] of Object.entries(ICONS)) {
	const rows = def().map(r => r.join(''));
	rows.forEach((row, y) => [...row].forEach((ch, x) => { if (ch !== '.' && !PAL[ch]) problems.push(`${id} ${x},${y}: no colour ${ch}`); }));
	grids[id] = rows;
}
if (problems.length) return { problems };
function draw(ctx, rows, ox, oy, s) {
	rows.forEach((row, y) => [...row].forEach((ch, x) => { if (ch === '.') return; ctx.fillStyle = PAL[ch]; ctx.fillRect(ox + x * s, oy + y * s, s, s); }));
}
const mode = typeof II_MODE === 'undefined' ? 'preview' : II_MODE;
if (mode === 'write') {
	const written = [];
	for (const [id, rows] of Object.entries(grids)) {
		const c = document.createElement('canvas'); c.width = c.height = 16;
		draw(c.getContext('2d'), rows, 0, 0, 1);
		Blockbench.writeFile(ROOT + 'gui\\skill\\' + id + '.png', { content: c.toDataURL('image/png'), savetype: 'image' });
		written.push(id);
	}
	return { written };
}
const ids = Object.keys(grids), S = 10, T = 16 * S + 12;
const c = document.createElement('canvas'); c.width = 6 * T; c.height = 2 * T + 50;
const ctx = c.getContext('2d');
ctx.fillStyle = '#2a2a33'; ctx.fillRect(0, 0, c.width, c.height);
ids.forEach((id, i) => draw(ctx, grids[id], (i % 6) * T + 6, Math.floor(i / 6) * T + 6, S));
ctx.fillStyle = '#8b8b8b'; ctx.fillRect(0, 2 * T, c.width, 50);
ids.forEach((id, i) => draw(ctx, grids[id], 8 + i * 40, 2 * T + 9, 2));
return c.toDataURL('image/png');
