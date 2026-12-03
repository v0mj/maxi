// Hand-drawn 16x16 icons for the Fate path (skills and passives), as pixel grids drawn with the same small helpers and the
// same look as the other *_icons_art.js (shaded fills lit from the top left, 1px dark outline).
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read): it paints each grid pixel for pixel into a
// PNG under assets/maxi/textures/gui/skill/. Palette: charcoal coat, bone-white mask, thin gold (the spirit's crack).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\';
const PAL = { o: '#0d0c10',
	c: '#4a4a55', C: '#34343c', d: '#22222a',                     // charcoal coat
	w: '#f2eee5', k: '#dcd7cb', K: '#b9b3a6',                     // bone-white mask
	g: '#f6dc95', G: '#d9b45a', H: '#9a7a30',                     // gold
	i: '#a2a2ad', I: '#72727d', j: '#4c4c56',                     // iron
	t: '#a07a4c', u: '#6e5232',                                   // wood
	a: '#7a7a86', b: '#55555f',                                   // ash
	e: '#5a1c22',                                                 // a dark red (the pursuer)
	'+': '#fff2c4', '*': '#fffbe8' };

// ---- helpers (as in the other *_icons_art.js) -------------------------------------------------------------------------------------
const mk = () => Array.from({ length: 16 }, () => Array(16).fill('.'));
const E = (cx, cy, rx, ry) => (x, y) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
const Ering = (cx, cy, rx, ry, k) => (x, y) => { const v = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2; return v <= 1 && v >= k; };
const R = (x0, y0, x1, y1) => (x, y) => x >= x0 && x <= x1 && y >= y0 && y <= y1;
const and = (a, b) => (x, y) => a(x, y) && b(x, y);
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
function line(g, x0, y0, x1, y1, ch, thick) {
	const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
	for (let i = 0; i <= n; i++) {
		const x = Math.round(x0 + (x1 - x0) * i / (n || 1)), y = Math.round(y0 + (y1 - y0) * i / (n || 1));
		px(g, [[x, y]], ch);
		if (thick) px(g, [[x + 1, y]], thick);
	}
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

// ---- shared shapes ----------------------------------------------------------------------------------------------------------
/** The spirit's smooth oval mask with its one gold crack, centre (cx, cy). */
function mask(g, cx, cy, rx, ry) {
	fill(g, E(cx, cy, rx, ry), 'wkK');
	const x = Math.round(cx), y0 = Math.round(cy - ry) + 1;
	px(g, [[x, y0], [x, y0 + 1], [x + 1, y0 + 2], [x, y0 + 3], [x - 1, y0 + 4], [x - 1, y0 + 5]], 'G');
	px(g, [[x, y0 + 1], [x - 1, y0 + 5]], 'g');
}
/** The spirit seen whole: dark collar and long coat from row top down, the mask above it. */
function figure(g, cx, top, h) {
	fill(g, R(cx - 2, top + 4, cx + 2, top + 4 + Math.floor(h * 0.35)), 'cCd');
	fill(g, and(R(cx - 4, top + 5 + Math.floor(h * 0.3), cx + 4, top + h), (x, y) => Math.abs(x - cx) <= 2 + (y - top - 5) * 0.2), 'cCd');
	px(g, [[cx - 1, top + 5], [cx + 1, top + 5]], 'G');
	line(g, cx, top + 6, cx, top + h - 1, 'H');
	mask(g, cx, top + 2, 1.7, 2.3);
}
/** A gold coin-orb of omen, filled from below to fraction f. */
function orb(g, f) {
	fill(g, E(7.5, 8, 6, 6), 'Cdd');
	const lvl = 14 - Math.round(f * 12);
	fill(g, and(E(7.5, 8, 5, 5), (x, y) => y >= lvl), 'gGH');
	fill(g, Ering(7.5, 8, 6.4, 6.4, 0.78), 'GHH');
	px(g, [[5, 4], [4, 5]], '+');
}
const arrow = (g, x0, y0, x1, y1) => { line(g, x0, y0, x1, y1, 't'); px(g, [[x1, y1]], 'i'); px(g, [[x0, y0]], 'w'); };

const ICONS = {
	fate_send: () => { // the mask looks right; a dotted gold gaze reaches a small dark-red pursuer
		const g = mk();
		mask(g, 4.5, 7.5, 3.6, 5);
		px(g, [[8, 7], [10, 7], [12, 8]], 'G'); px(g, [[9, 7], [11, 8]], 'g');
		fill(g, R(13, 6, 15, 12), 'eee'); px(g, [[13, 5], [14, 5], [15, 5], [14, 4]], 'e');
		px(g, [[14, 7]], 'g');
		return out(g);
	},
	fate_swap: () => { // two figures, dark coat and you, with gold arrows turning between them
		const g = mk();
		figure(g, 3, 3, 12);
		fill(g, R(11, 7, 14, 14), 'abb'); fill(g, E(12.5, 5, 1.8, 1.8), 'kkK');
		line(g, 6, 3, 10, 3, 'G'); px(g, [[9, 2], [9, 4]], 'G'); px(g, [[7, 3]], 'g');
		line(g, 10, 15, 6, 15, 'G'); px(g, [[7, 14]], 'G'); px(g, [[9, 15]], 'g');
		return out(g);
	},
	fate_possess: () => { // a big mask, and inside the crack a tiny gold figure of you
		const g = mk();
		fill(g, E(7.5, 8, 6.2, 7.5), 'wkK');
		fill(g, R(7, 6, 8, 12), 'GGH'); fill(g, E(7.5, 4.3, 1.4, 1.3), 'ggG');
		px(g, [[6, 8], [9, 8]], 'G'); px(g, [[7, 13], [8, 13]], 'H');
		px(g, [[2, 2], [13, 2]], '+');
		return out(g);
	},
	fate_trip: () => { // a boot snagged on a stone, toppling, little gold strain lines
		const g = mk();
		fill(g, R(0, 13, 15, 15), 'bbb');
		fill(g, E(9.5, 12, 2.2, 1.5), 'iIj');
		fill(g, R(3, 5, 6, 10), 'dCd'); fill(g, R(3, 9, 9, 11), 'dCd'); px(g, [[9, 10], [10, 11]], 'd');
		px(g, [[4, 11], [6, 11], [8, 11]], 'G');
		line(g, 11, 6, 13, 4, 'G'); line(g, 12, 8, 14, 7, 'G'); px(g, [[10, 4]], 'g');
		return out(g);
	},
	fate_burden: () => { // an anvil falling, gold speed lines above, the shadow below
		const g = mk();
		fill(g, R(3, 6, 12, 7), 'iIj'); fill(g, R(1, 6, 3, 6), 'iIj');
		fill(g, R(6, 8, 9, 9), 'iIj'); fill(g, R(4, 10, 11, 11), 'iIj');
		px(g, [[4, 6], [5, 6]], 'w');
		line(g, 5, 0, 5, 3, 'G'); line(g, 8, 0, 8, 4, 'g'); line(g, 11, 1, 11, 3, 'G');
		fill(g, R(3, 14, 12, 14), 'bbb'); px(g, [[5, 14], [9, 14]], 'a');
		return out(g);
	},
	fate_stray: () => { // three arrows from three directions converging on a dark-red point
		const g = mk();
		fill(g, E(8, 9, 1.6, 1.6), 'eee');
		arrow(g, 1, 1, 6, 7); arrow(g, 15, 3, 10, 8); arrow(g, 8, 15, 8, 11);
		px(g, [[0, 1], [1, 0], [15, 2], [14, 2], [7, 15], [9, 15]], 'a');
		px(g, [[8, 9]], 'g');
		return out(g);
	},
	fate_reckoning: () => { // a gold balance, one pan heavy with a dark-red drop, the other light
		const g = mk();
		line(g, 7, 2, 7, 13, 'G'); fill(g, R(5, 13, 9, 14), 'GHH');
		line(g, 2, 3, 12, 5, 'g');
		line(g, 2, 3, 1, 8, 'H'); line(g, 2, 3, 4, 8, 'H'); fill(g, R(0, 8, 5, 9), 'GGH');
		line(g, 12, 5, 11, 11, 'H'); line(g, 12, 5, 14, 11, 'H'); fill(g, R(10, 11, 15, 12), 'GGH');
		fill(g, E(12.5, 9.5, 1.3, 1.3), 'eee');
		px(g, [[7, 1]], '+');
		return out(g);
	},
	fate_dread: () => { // the mask tilted far to one side, everything around it stopped mid-motion
		const g = mk();
		fill(g, (x, y) => { const X = (x - 8) * 0.9 + (y - 8) * 0.43, Y = -(x - 8) * 0.43 + (y - 8) * 0.9; return (X / 4.4) ** 2 + (Y / 6) ** 2 <= 1; }, 'wkK');
		px(g, [[9, 3], [9, 4], [10, 5], [9, 6], [8, 7], [8, 8]], 'G'); px(g, [[9, 4], [8, 8]], 'g');
		px(g, [[1, 3], [2, 3], [1, 12], [2, 12], [14, 5], [13, 5], [14, 13], [13, 13]], 'a');
		px(g, [[3, 3], [3, 12], [12, 5], [12, 13]], 'b');
		return out(g);
	},
	fate_inevitable: () => { // the whole spirit, rays of gold behind it
		const g = mk();
		for (const [x, y] of [[0, 2], [2, 0], [15, 2], [13, 0], [0, 9], [15, 9]]) line(g, x, y, 7, 6, 'H');
		figure(g, 7, 1, 14);
		px(g, [[7, 0]], '+');
		return out(g);
	},
	fate_p_cap1: () => { const g = mk(); orb(g, 0.45); return out(g); },
	fate_p_cap2: () => { const g = mk(); orb(g, 0.9); px(g, [[11, 3], [12, 2]], '+'); return out(g); },
	fate_p_regen: () => { // the orb, and gold motes rising out of it
		const g = mk(); orb(g, 0.55);
		px(g, [[3, 1], [7, 0], [12, 1]], 'g'); px(g, [[3, 2], [12, 2]], 'G');
		return out(g);
	},
	fate_p_ward: () => { // a dark shield split by the gold crack
		const g = mk();
		fill(g, (x, y) => y >= 1 && y <= 14 && Math.abs(x - 7.5) <= (y < 9 ? 6 : 6 - (y - 9) * 1.1), 'cCd');
		px(g, [[8, 1], [8, 2], [9, 3], [8, 4], [7, 5], [7, 6], [8, 7], [7, 8], [7, 9], [8, 10], [7, 11]], 'G');
		px(g, [[8, 2], [7, 6], [7, 9]], 'g');
		fill(g, Ering(7.5, 7, 6.6, 7.6, 0.8), 'GHH');
		return out(g);
	},
	fate_p_gaze: () => { // a single eye with long gold lines of sight
		const g = mk();
		fill(g, and(E(6, 8, 5.5, 3), R(0, 0, 15, 15)), 'wkK');
		fill(g, E(6.5, 8, 1.8, 1.8), 'GGH'); px(g, [[6, 7]], 'g');
		line(g, 11, 6, 15, 4, 'G'); line(g, 12, 8, 15, 8, 'g'); line(g, 11, 10, 15, 12, 'G');
		return out(g);
	},
	fate_p_luck: () => { // an arrow bending away round a small grey figure: it misses
		const g = mk();
		fill(g, R(5, 7, 8, 14), 'abb'); fill(g, E(6.5, 5, 1.8, 1.8), 'kkK');
		px(g, [[0, 4], [1, 4], [2, 3], [3, 2], [4, 1], [5, 1], [6, 1], [7, 1], [8, 1], [9, 2], [10, 3], [11, 4], [12, 5]], 't');
		px(g, [[13, 6]], 'i'); px(g, [[0, 3], [0, 5]], 'w');
		px(g, [[9, 4], [10, 6]], 'G'); px(g, [[11, 7]], 'g');
		return out(g);
	},
};

const problems = [], written = [];
function paint(path, rows, id) {
	rows = rows.map(r => (typeof r === 'string' ? r : r.join('')));
	if (rows.length !== 16) { problems.push(`${id}: ${rows.length} rows`); return; }
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 16;
	const ctx = canvas.getContext('2d');
	rows.forEach((row, y) => {
		if (row.length !== 16) problems.push(`${id} row ${y}: ${row.length} px`);
		[...row].forEach((ch, x) => {
			if (ch === '.') return;
			if (!PAL[ch]) { problems.push(`${id} row ${y}: unknown colour ${ch}`); return; }
			ctx.fillStyle = PAL[ch];
			ctx.fillRect(x, y, 1, 1);
		});
	});
	Blockbench.writeFile(path, { content: canvas.toDataURL('image/png'), savetype: 'image' });
	written.push(id);
}
for (const [id, def] of Object.entries(ICONS)) paint(ROOT + 'gui\\skill\\' + id + '.png', def(), id);
return { written: written.length, problems };
