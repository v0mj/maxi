// Hand-drawn 16x16 icons for the Alchemist (skills, passives, mastery, secret scrolls), as pixel grids drawn with the same small
// helpers and the same look as the other *_icons_art.js (shaded fills lit from the top left, 1px dark outline). Run inside
// Blockbench (MCP eval_code, reads this file with Blockbench.read): AI_MODE 'preview' returns an enlarged sheet, 'write' paints
// each grid into assets/maxi/textures/gui/skill/<id>.png. Palette: glass, cork, brass, black iron and the four element colours.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\';
const PAL = { o: '#120c14',
	g: '#dff0f2', G: '#a8c4cc', W: '#ffffff',                    // glass, highlight
	a: '#8ce03a', A: '#5aa82a',                                  // acid
	f: '#ff7a2a', F: '#c84a18', y: '#ffd23a',                    // flame, spark yellow
	c: '#8fe8ff', C: '#4ab8d8',                                  // frost
	v: '#b060ff', V: '#7a38c8',                                  // volatile
	p: '#e060b0', P: '#ff9ad6',                                  // the path's pink potion
	b: '#e0b05a', B: '#a87a2e',                                  // brass
	i: '#5a5e68', I: '#34363e',                                  // black iron
	k: '#9a6a40', K: '#6a4628',                                  // cork, leather
	s: '#9a9a96', S: '#6a6a66', w: '#f2f0e8',                    // stone, wool
	r: '#ff4a3a', R: '#a82020', n: '#ffd84a',                    // the stone's red, gold
	'+': '#f4ffff', '*': '#c8fbff' };

// ---- helpers (as in the other *_icons_art.js) ---------------------------------------------------------------------------------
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

/** A round-bottomed flask: cork at (cx, top), neck below it, a glass ball of radius 4 under that, liquid in its lower part. */
function flask(g, cx, top, liq, r = 4) {
	fill(g, R(cx - 1, top, cx, top + 1), 'kkK');
	fill(g, R(cx - 1, top + 2, cx, top + 4), 'gGG');
	const cy = top + 4 + r;
	fill(g, E(cx - 0.5, cy, r, r), 'gGG');
	fill(g, and(E(cx - 0.5, cy, r - 1, r - 1), (x, y) => y >= cy - 1), liq);
	px(g, [[cx - 3, cy - 2], [cx - 3, cy - 1]], 'W');
}

const ICONS = {
	alchemy_vial: () => { // a flask of green acid flying, liquid spraying from its mouth, motion streaks behind
		const g = mk();
		flask(g, 9, 1, 'aaA', 4);
		px(g, [[2, 9], [1, 11], [3, 12]], 'a'); px(g, [[4, 8], [2, 13]], 'A');
		line(g, 0, 6, 3, 6, 'G'); line(g, 0, 15, 3, 15, 'G');
		return out(g);
	},
	alchemy_transmute: () => { // a sheep's head inside a glowing transmutation circle
		const g = mk();
		fill(g, Ering(7.5, 7.5, 7.4, 7.4, 0.8), 'pPp');
		fill(g, E(7.5, 7, 3.6, 3.2), 'wwW');
		fill(g, R(6, 8, 9, 11), 'sSS');
		px(g, [[6, 9], [9, 9]], 'I'); px(g, [[7, 11], [8, 11]], 'S');
		px(g, [[3, 6], [12, 6]], 'w');
		px(g, [[7, 0], [8, 0], [0, 7], [15, 8], [7, 15]], 'P');
		return out(g);
	},
	alchemy_cauldron: () => { // a black iron cauldron bubbling with green brew, bubbles rising
		const g = mk();
		fill(g, E(7.5, 10.5, 6.5, 4.5), 'iIi');
		fill(g, R(1, 6, 14, 7), 'iiI');
		fill(g, R(2, 6, 13, 6), 'aAa');
		fill(g, R(4, 14, 5, 15), 'III'); fill(g, R(10, 14, 11, 15), 'III');
		fill(g, R(2, 10, 13, 10), 'bBB');
		px(g, [[5, 4], [9, 3], [11, 5]], 'a'); px(g, [[7, 1], [10, 0]], 'A');
		return out(g);
	},
	alchemy_elixir: () => { // a tall bottle of pink elixir with a cork and a sparkle
		const g = mk();
		fill(g, R(6, 0, 9, 1), 'kkK'); fill(g, R(6, 2, 9, 4), 'gGG');
		fill(g, R(4, 5, 11, 15), 'gGG'); fill(g, R(5, 8, 10, 14), 'pPp');
		px(g, [[5, 6], [5, 7]], 'W'); px(g, [[13, 2], [14, 3], [13, 4], [12, 3]], 'P');
		return out(g);
	},
	alchemy_catalyst: () => { // a big brass-bound flask with three layered elements and a spark at the neck
		const g = mk();
		fill(g, R(6, 0, 9, 1), 'kkK'); fill(g, R(6, 2, 9, 3), 'gGG');
		fill(g, E(7.5, 9.5, 6.5, 6), 'gGG');
		fill(g, and(E(7.5, 9.5, 5.5, 5), (x, y) => y >= 7 && y <= 8), 'cCc');
		fill(g, and(E(7.5, 9.5, 5.5, 5), (x, y) => y >= 9 && y <= 11), 'fFf');
		fill(g, and(E(7.5, 9.5, 5.5, 5), (x, y) => y >= 12), 'aAa');
		fill(g, R(1, 9, 14, 9), 'bBB'); px(g, [[4, 4], [11, 4]], 'b');
		px(g, [[11, 0], [12, 1], [13, 0]], 'y');
		return out(g);
	},
	alchemy_stone: () => { // the Philosopher's Stone: a faceted red gem inside a tilted brass ring
		const g = mk();
		fill(g, and(E(7.5, 7.5, 7, 3), (x, y) => !E(7.5, 7.5, 5.6, 2)(x, y)), 'bBb');
		fill(g, E(7.5, 7.5, 3.6, 4.6), 'rRR');
		px(g, [[6, 5], [7, 4]], 'W'); px(g, [[7, 7], [8, 8]], 'R');
		px(g, [[2, 2], [13, 13]], 'n');
		return out(g);
	},
	alchemy_homunculus: () => { // a little glass flask-creature with a cork head, glowing eyes and brass arms
		const g = mk();
		fill(g, R(5, 0, 10, 3), 'kkK'); px(g, [[6, 1], [9, 1]], 'y');
		fill(g, E(7.5, 9.5, 4.6, 4.6), 'gGG'); fill(g, and(E(7.5, 9.5, 3.5, 3.5), (x, y) => y >= 9), 'pPp');
		line(g, 2, 8, 0, 12, 'B'); line(g, 13, 8, 15, 12, 'B');
		fill(g, R(5, 14, 6, 15), 'BBB'); fill(g, R(9, 14, 10, 15), 'BBB');
		return out(g);
	},
	alchemy_acidrain: () => { // a poison-green cloud with acid falling
		const g = mk();
		fill(g, E(5, 4, 4, 3), 'IiI'); fill(g, E(10, 3.5, 4.5, 3.2), 'IiI'); fill(g, R(2, 5, 13, 7), 'iII');
		fill(g, R(3, 7, 12, 7), 'aAA');
		for (const [x, y] of [[3, 9], [6, 11], [9, 9], [12, 11], [4, 13], [10, 14], [7, 14]]) { px(g, [[x, y]], 'a'); px(g, [[x, y + 1]], 'A'); }
		return out(g);
	},
	alchemy_p_cap1: () => { // a leather pouch with one vial poking out
		const g = mk();
		fill(g, E(7.5, 10.5, 6, 5), 'kKK'); fill(g, R(3, 6, 12, 7), 'cCc');
		fill(g, R(9, 1, 11, 6), 'gGG'); fill(g, R(9, 3, 11, 6), 'aAA'); px(g, [[9, 0], [10, 0], [11, 0]], 'k');
		fill(g, R(6, 9, 9, 10), 'bBB');
		return out(g);
	},
	alchemy_p_cap2: () => { // the pouch full: three vials of three elements
		const g = mk();
		fill(g, E(7.5, 10.5, 6, 5), 'kKK'); fill(g, R(3, 6, 12, 7), 'cCc');
		for (const [x, ch] of [[3, 'aAA'], [7, 'fFF'], [11, 'cCC']]) { fill(g, R(x, 1, x + 1, 6), 'gGG'); fill(g, R(x, 3, x + 1, 6), ch); px(g, [[x, 0], [x + 1, 0]], 'k'); }
		fill(g, R(6, 9, 9, 10), 'bBB');
		return out(g);
	},
	alchemy_p_regen: () => { // an alembic: a round still with a curved spout dripping into a little flask
		const g = mk();
		fill(g, E(5, 9, 4, 4), 'gGG'); fill(g, and(E(5, 9, 3, 3), (x, y) => y >= 9), 'pPp');
		fill(g, R(4, 2, 6, 5), 'bBB');
		line(g, 6, 2, 12, 6, 'B'); px(g, [[12, 8]], 'p'); px(g, [[12, 10]], 'P');
		fill(g, R(10, 12, 14, 15), 'gGG'); fill(g, R(11, 14, 13, 15), 'pPp');
		return out(g);
	},
	alchemy_p_potent: () => { // two flasks tipped together, their streams meeting in a bright burst
		const g = mk();
		fill(g, E(3, 4, 2.5, 2.5), 'gGG'); fill(g, E(3, 5, 1.6, 1.4), 'aAA');
		fill(g, E(12, 4, 2.5, 2.5), 'gGG'); fill(g, E(12, 5, 1.6, 1.4), 'fFF');
		line(g, 5, 6, 7, 9, 'a'); line(g, 10, 6, 8, 9, 'f');
		fill(g, E(7.5, 11.5, 3, 3), 'yWy'); px(g, [[7, 7], [3, 11], [12, 11], [7, 15]], 'y');
		return out(g);
	},
	alchemy_p_splash: () => { // a vial bursting, droplets flung far out in a ring
		const g = mk();
		fill(g, E(7.5, 7.5, 2.4, 2.4), 'aAA'); px(g, [[7, 7]], 'W');
		for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4, x = Math.round(7.5 + Math.cos(a) * 6), y = Math.round(7.5 + Math.sin(a) * 6); px(g, [[x, y]], 'a'); px(g, [[Math.round(7.5 + Math.cos(a) * 4.2), Math.round(7.5 + Math.sin(a) * 4.2)]], 'g'); }
		return out(g);
	},
	alchemy_p_volatile: () => { // a violet flask cracked and spitting sparks
		const g = mk();
		flask(g, 8, 1, 'vVV', 4);
		line(g, 6, 7, 8, 10, 'W'); line(g, 8, 10, 7, 13, 'W');
		px(g, [[1, 4], [14, 3], [2, 13], [14, 12], [12, 1]], 'v'); px(g, [[3, 2], [13, 14]], 'y');
		return out(g);
	},
	alchemy_p_power: () => { // the four elements as drops round a brass rune
		const g = mk();
		const drop = (x, y, ch) => { px(g, [[x, y]], ch[0]); fill(g, R(x - 1, y + 1, x + 1, y + 3), ch); };
		drop(7, 0, 'aAA'); drop(7, 11, 'fFF'); drop(2, 6, 'cCC'); drop(13, 6, 'vVV');
		fill(g, Ering(7.5, 8, 3, 3, 0.4), 'bBB');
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
const mode = typeof AI_MODE === 'undefined' ? 'preview' : AI_MODE;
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
