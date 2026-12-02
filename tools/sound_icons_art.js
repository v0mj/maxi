// Hand-drawn 16x16 icons for the Sound path (skills, passives, mastery), as pixel grids drawn with the same small helpers and
// the same look as tools/decay_icons_art.js (shaded fills lit from the top left, 1px dark outline). Run inside Blockbench
// (MCP eval_code, reads this file with Blockbench.read): SI_MODE 'preview' returns an enlarged sheet, 'write' paints each
// grid into assets/maxi/textures/gui/skill/<id>.png.
// Palette of the path: electric cyan waves over deep indigo, pale blue-white cores, violet accents.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\';
const PAL = { o: '#0b0820',
	c: '#5ce8ff', C: '#2fb0d8', k: '#1d7aa0',                    // cyan, light to dark
	w: '#e8f6ff', W: '#ffffff',                                  // pale core
	I: '#5040c0', i: '#3a2c9c', j: '#261c6a',                    // indigo
	v: '#b08cff', V: '#9a6cff', u: '#6a44c8',                    // violet
	s: '#e0b08a', S: '#c08a64', T: '#8e6044',                    // skin (the fist)
	g: '#a4a8b8', G: '#6c7084', H: '#45485a',                    // stone, debris
	b: '#7a6650', B: '#55463a', n: '#3a2f26',                    // earth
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

const ICONS = {
	sound_boom: () => { // compressed rings leaving a bright point, widening to the upper right
		const g = mk();
		fill(g, E(3, 12, 2, 2), 'Wwc');
		arc(g, 3, 12, 4, 255, 375, 'c');
		arc(g, 3, 12, 7, 250, 380, 'C');
		arc(g, 3, 12, 10, 252, 378, 'i');
		arc(g, 3, 12, 5, 260, 370, 'w');
		px(g, [[13, 2], [14, 4], [11, 1]], 'V');
		px(g, [[6, 6], [9, 9]], '+');
		return out(g);
	},
	sound_fist: () => { // a fist punching forward inside racing rings, vibration ticks on either side
		const g = mk();
		fill(g, Ering(8, 8, 7.4, 7.4, 0.78), 'cCk');
		fill(g, R(4, 5, 11, 11), 'sST');                       // fist
		px(g, [[5, 5], [7, 5], [9, 5]], 'T'); px(g, [[6, 5], [8, 5], [10, 5]], 's');   // knuckle grooves
		px(g, [[4, 8], [5, 8], [6, 8], [7, 8]], 'T');           // thumb line
		fill(g, R(6, 12, 9, 14), 'iij');                         // wrist / sleeve
		px(g, [[2, 5], [1, 7], [2, 9], [13, 5], [14, 7], [13, 9]], 'w');
		px(g, [[3, 3], [12, 3], [3, 12], [12, 12]], 'V');
		return out(g);
	},
	sound_cage: () => { // a cage of standing waves on a ring, a dome on top, a violet core trapped inside
		const g = mk();
		fill(g, E(7.5, 14, 6.5, 1.4), 'Iij');                    // base ring
		for (const x of [2, 5, 10, 13]) for (let y = 5; y <= 13; y++) px(g, [[x + ((y >> 1) % 2 ? 1 : 0) - (x > 7 ? 1 : 0), y]], y % 3 ? 'c' : 'C');
		arc(g, 7.5, 6, 5.5, 180, 360, 'c');
		arc(g, 7.5, 6, 3, 200, 340, 'C');
		px(g, [[7, 0], [8, 0]], 'w');
		fill(g, E(7.5, 10, 1.6, 1.6), 'vVu');
		px(g, [[7, 9]], '+');
		return out(g);
	},
	sound_break: () => { // a bright point breaking out as a shell of broken ring pieces, violet shards flying
		const g = mk();
		fill(g, E(7.5, 7.5, 1.5, 1.5), 'WWw');
		arc(g, 7.5, 7.5, 4, 0, 70, 'c'); arc(g, 7.5, 7.5, 4, 110, 160, 'c'); arc(g, 7.5, 7.5, 4, 200, 250, 'c'); arc(g, 7.5, 7.5, 4, 290, 340, 'c');
		arc(g, 7.5, 7.5, 6.6, 20, 60, 'C'); arc(g, 7.5, 7.5, 6.6, 120, 170, 'C'); arc(g, 7.5, 7.5, 6.6, 210, 245, 'C'); arc(g, 7.5, 7.5, 6.6, 300, 340, 'C');
		px(g, [[1, 1], [14, 1], [1, 14], [14, 14], [0, 7], [15, 8]], 'V');
		px(g, [[2, 2], [13, 13]], 'u');
		return out(g);
	},
	sound_quake: () => { // the ground with concentric rings spreading on it, chunks thrown up
		const g = mk();
		fill(g, R(0, 9, 15, 15), 'bBn');
		fill(g, Ering(7.5, 11.5, 7.5, 3.2, 0.7), 'cCk');
		fill(g, Ering(7.5, 11.5, 4.4, 1.9, 0.55), 'wcC');
		px(g, [[7, 11], [8, 11]], 'W');
		px(g, [[3, 5], [4, 5], [3, 6]], 'G'); px(g, [[11, 3], [12, 3], [12, 4]], 'g'); px(g, [[7, 2], [8, 2]], 'G'); px(g, [[13, 6]], 'H'); px(g, [[1, 7]], 'H');
		px(g, [[5, 7], [10, 6]], 'V');
		return out(g);
	},
	sound_overlord: () => { // a crown of waveform prongs over a rippling halo, a violet gem
		const g = mk();
		arc(g, 7.5, 4, 6, 200, 340, 'w');                       // halo
		fill(g, R(2, 10, 13, 13), 'cCk');                        // band
		const prong = [6, 4, 8, 5, 3, 8, 5, 4, 6, 8, 4, 6];
		for (let x = 2; x <= 13; x++) for (let y = prong[x - 2] + 1; y <= 9; y++) px(g, [[x, y]], x % 2 ? 'C' : 'c');
		for (let x = 2; x <= 13; x++) px(g, [[x, prong[x - 2]]], 'w');
		fill(g, E(7.5, 11.5, 1.4, 1.2), 'vVu');
		px(g, [[4, 12], [11, 12]], 'i');
		return out(g);
	},
	sound_p_power: () => { // equalizer bars rising left to right, bright caps, an arrow climbing over them
		const g = mk();
		const h = [3, 5, 7, 9, 11];
		h.forEach((hh, i) => { const x = 1 + i * 3; fill(g, R(x, 15 - hh, x + 1, 14), 'cCk'); px(g, [[x, 14 - hh], [x + 1, 14 - hh]], 'w'); });
		line(g, 2, 7, 10, 1, 'V'); px(g, [[11, 0], [10, 0], [11, 1], [11, 2]], 'v');
		return out(g);
	},
	sound_p_feedback: () => { // two arrows chasing each other round a cyan core: the loop
		const g = mk();
		fill(g, E(7.5, 7.5, 2, 2), 'wcC');
		arc(g, 7.5, 7.5, 5.5, 200, 340, 'c'); arc(g, 7.5, 7.5, 5.5, 20, 160, 'V');
		px(g, [[12, 6], [13, 5], [14, 7]], 'c');                 // arrow head (top run, pointing down right)
		px(g, [[3, 9], [2, 10], [1, 8]], 'V');                  // arrow head (bottom run, pointing up left)
		px(g, [[7, 7]], '+');
		return out(g);
	},
	sound_p_movement: () => { // a boot in motion, soft indigo waves trailing behind it
		const g = mk();
		fill(g, R(8, 4, 11, 10), 'IiJ'.replace('J', 'j'));       // shaft
		fill(g, R(8, 10, 14, 12), 'Iij');                        // foot
		px(g, [[14, 10], [13, 10]], '.');
		px(g, [[8, 13], [9, 13], [10, 13], [11, 13], [12, 13], [13, 13]], 'j');
		arc(g, 9, 8, 4, 140, 220, 'c'); arc(g, 9, 8, 6.5, 145, 215, 'C'); arc(g, 9, 8, 9, 150, 210, 'k');
		px(g, [[9, 5], [9, 6]], 'w');
		return out(g);
	},
	sound_p_disrupt: () => { // a clean wave snapped in the middle into a jagged spike, a violet break
		const g = mk();
		for (let x = 0; x <= 5; x++) px(g, [[x, Math.round(8 - 2 * Math.sin(x * 1.2))]], 'c');
		for (let x = 10; x <= 15; x++) px(g, [[x, Math.round(8 - 2 * Math.sin(x * 1.2))]], 'c');
		line(g, 5, 8, 7, 2, 'V'); line(g, 7, 2, 8, 13, 'v'); line(g, 8, 13, 10, 7, 'V');
		px(g, [[7, 1], [8, 14]], 'w');
		px(g, [[3, 12], [12, 3]], 'u');
		return out(g);
	},
	sound_p_deep: () => { // rings sinking inward, darker toward a violet heart
		const g = mk();
		fill(g, Ering(7.5, 7.5, 7.4, 7.4, 0.8), 'cCC');
		fill(g, Ering(7.5, 7.5, 5.4, 5.4, 0.72), 'CkK'.replace('K', 'k'));
		fill(g, Ering(7.5, 7.5, 3.4, 3.4, 0.6), 'Iij');
		fill(g, E(7.5, 7.5, 1.3, 1.3), 'vVu');
		px(g, [[3, 3], [12, 12]], 'w');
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
const mode = typeof SI_MODE === 'undefined' ? 'preview' : SI_MODE;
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
