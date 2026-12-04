// Hand-drawn 16x16 icons for the Life path (skills and passives, textures/gui/skill/nature_*.png), in the palette of
// docs/life-style.md: old bark, moss, layered leaves, spring-green sap glow, a rare pale blossom. No gold, no yellow-orange.
// Same helpers and look as tools/bone_icons_art.js (shaded fills lit from the top left, 1px dark outline); clean ramps only,
// no speckle, no dither, nothing random.
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read, runs as an AsyncFunction body). The first run
// copies the old icons to blockbench/old/icons/<name>.png (a file already there is never overwritten). Returns
// { written, backedUp, problems, names, __images } with every icon enlarged 8x as a data URL, in the order of names.
// LI_DRY = true only draws the previews (writes nothing, no backup).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const SKILL = ROOT + 'src\\main\\resources\\assets\\maxi\\textures\\gui\\skill\\';
const BACKUP = ROOT + 'blockbench\\old\\icons\\';
const DRY = typeof LI_DRY !== 'undefined' && LI_DRY;
const PAL = {
	o: '#1a130b',
	// old bark (light -> shadow), groove
	B: '#8A6A4A', b: '#6B5038', n: '#4E3A28', N: '#33261A', x: '#22190F',
	// heartwood
	H: '#C9A878', h: '#A88658',
	// moss
	M: '#7FA048', m: '#5E7F34', v: '#3F5A24',
	// leaves (light -> shadow)
	L: '#A6D45A', l: '#7DB040', e: '#58872E', E: '#3A5E1F',
	// blossom
	P: '#FFF4F8', p: '#F6D6E4', q: '#E3A9C4',
	// sap glow (core -> edge)
	W: '#F2FFE8', Y: '#C8FF9A', G: '#7DEB4A', g: '#3FAE3A',
	// a foe's dark silhouette
	F: '#4a4d57', f: '#33353d',
	// loose glow motes (never outlined)
	'+': '#F2FFE8', '*': '#C8FF9A',
};

// ---- helpers (as in bone_icons_art.js) --------------------------------------------------------------------------------------
const mk = () => Array.from({ length: 16 }, () => Array(16).fill('.'));
const E = (cx, cy, rx, ry) => (x, y) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
const Ering = (cx, cy, rx, ry, k) => (x, y) => { const v = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2; return v <= 1 && v >= k; };
const R = (x0, y0, x1, y1) => (x, y) => x >= x0 && x <= x1 && y >= y0 && y <= y1;
const and = (a, b) => (x, y) => a(x, y) && b(x, y);
const or = (a, b) => (x, y) => a(x, y) || b(x, y);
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
	// a lone glow mote with nothing next to it reads as a speck of noise at 16 px: only motes that touch something stay
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		if (g[y][x] !== '+' && g[y][x] !== '*') continue;
		let near = false;
		for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) if ((dx || dy) && g[y + dy] && g[y + dy][x + dx] && g[y + dy][x + dx] !== '.') near = true;
		if (!near) g[y][x] = '.';
	}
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
/** Points of a polyline, pixel by pixel. */
function trace(pts) {
	const r = [];
	for (let k = 0; k + 1 < pts.length; k++) {
		const [x0, y0] = pts[k], [x1, y1] = pts[k + 1];
		const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		for (let i = k ? 1 : 0; i <= n; i++) r.push([Math.round(x0 + (x1 - x0) * i / (n || 1)), Math.round(y0 + (y1 - y0) * i / (n || 1)), Math.abs(x1 - x0) >= Math.abs(y1 - y0)]);
	}
	return r;
}
/** A 2px root or vine along a polyline: lit side `hi` on the top/left, shaded side `lo` below/right; the last `tip` px are 1px. */
function root(g, pts, hi, lo, tip = 2) {
	const t = trace(pts);
	t.forEach(([x, y, flat], i) => { if (i < t.length - tip) px(g, [flat ? [x, y + 1] : [x + 1, y]], lo); });
	t.forEach(([x, y]) => px(g, [[x, y]], hi));
}
/** Old bark: a ramp lit from the top left with one wandering groove (1 px step every 3 rows). */
function trunk(g, x0, x1, y0, y1) {
	fill(g, R(x0, y0, x1, y1), 'Bbn');
	if (x1 - x0 < 2) return;
	for (let y = y0 + 1; y <= y1; y++) px(g, [[x0 + 1 + (Math.floor((y - y0) / 3) % 2), y]], 'N');
}
/** A leaf clump: three tones lit from the top left, a dark underside row, a few lighter leaf tips on top. */
function crown(g, pred, tips = []) {
	fill(g, pred, 'Lle');
	for (let x = 0; x < 16; x++) for (let y = 15; y >= 0; y--) if (pred(x, y)) { g[y][x] = 'E'; break; }
	px(g, tips, 'L');
}
/** Mossy ground from row y down: a moss top, soil below. */
function ground(g, y) { fill(g, R(0, y, 15, y), 'MMm'); if (y < 15) fill(g, R(0, y + 1, 15, 15), 'nNN'); }
/** A small pale blossom: four petals round a rose centre at (x, y). */
function blossom(g, x, y) { px(g, [[x, y - 1], [x - 1, y]], 'P'); px(g, [[x + 1, y], [x, y + 1]], 'p'); px(g, [[x, y]], 'q'); }
/** A two-leaf sprout with its stem foot at (x, y). */
function sprout(g, x, y, h = 2) {
	for (let i = 0; i < h; i++) px(g, [[x, y - i]], 'e');
	px(g, [[x - 1, y - h], [x - 2, y - h]], 'L'); px(g, [[x + 1, y - h], [x + 2, y - h - 1]], 'l');
}

const ICONS = {
	nature_root_grip: () => { // roots burst from the ground and coil round a foe's legs
		const g = mk();
		ground(g, 13);
		fill(g, R(6, 0, 9, 10), 'FFf'); fill(g, R(5, 11, 10, 12), 'FFf');
		root(g, [[1, 12], [3, 10], [12, 5], [13, 2]], 'B', 'n');
		root(g, [[14, 12], [12, 10], [4, 6], [2, 3]], 'B', 'n');
		px(g, [[8, 8]], 'G'); px(g, [[7, 8]], 'Y');
		px(g, [[1, 0], [14, 0]], '+');
		return out(g);
	},
	nature_lifetree: () => { // a tree with a glowing sap heart, healing fruit hanging from the crown
		const g = mk();
		ground(g, 14);
		trunk(g, 6, 9, 8, 13);
		px(g, [[5, 13], [10, 13]], 'b');
		crown(g, E(7.5, 5, 6.5, 4.4), [[4, 2], [7, 1], [10, 2]]);
		px(g, [[7, 10]], 'Y'); px(g, [[8, 10], [7, 11]], 'G');
		px(g, [[3, 9], [12, 8]], 'Y'); px(g, [[3, 10], [12, 9]], 'g');
		blossom(g, 11, 4);
		px(g, [[1, 1], [14, 0]], '+');
		return out(g);
	},
	nature_thornwall: () => { // a wall of thorny vines
		const g = mk();
		ground(g, 14);
		for (const x of [2, 7, 12]) { root(g, [[x, 13], [x, x === 7 ? 1 : 2]], 'l', 'e', 1); }
		for (const x of [2, 7, 12]) { px(g, [[x - 1, 3], [x - 1, 10]], 'H'); px(g, [[x + 3, 5], [x + 2, 11]], 'H'); }
		px(g, [[1, 2], [3, 1], [7, 0], [8, 0], [13, 1], [14, 2]], 'L');
		return out(g);
	},
	nature_blossom: () => { // a whirl of petals round a pale blossom
		const g = mk();
		const ring = Ering(7.5, 7.5, 7.4, 7.4, 0.58);
		fill(g, and(ring, (x, y) => y < 7 && x > 4), 'PPp');
		fill(g, and(ring, (x, y) => y > 8 && x < 11), 'ppq');
		fill(g, and(E(7.5, 7.5, 3.3, 3.3), (x, y) => !(Math.abs(x - 7.5) > 1 && Math.abs(y - 7.5) > 1)), 'Ppq');
		px(g, [[7, 7], [8, 7], [7, 8], [8, 8]], 'q'); px(g, [[7, 7]], 'p');
		px(g, [[4, 2], [11, 13]], 'l'); px(g, [[3, 3], [12, 12]], 'e');
		px(g, [[1, 1], [14, 14], [14, 3]], '+');
		return out(g);
	},
	nature_giant: () => { // a giant fist of roots slamming into the ground
		const g = mk();
		ground(g, 13);
		fill(g, and(R(8, 0, 15, 8), (x, y) => x + y >= 12 && x + y <= 18), 'Bbn');
		line(g, 10, 6, 15, 1, 'N');
		px(g, [[12, 1], [13, 0], [14, 0]], 'M'); px(g, [[11, 2]], 'm');
		fill(g, R(3, 6, 10, 12), 'Bbn');
		px(g, [[5, 9], [5, 10], [5, 11], [7, 9], [7, 10], [7, 11]], 'N');
		px(g, [[3, 9], [4, 9], [5, 9], [6, 9], [7, 9], [8, 9]], 'N');
		px(g, [[4, 6], [5, 6], [6, 6]], 'M');
		px(g, [[9, 10]], 'G');
		px(g, [[1, 13], [12, 13], [2, 14], [13, 14]], 'x');
		px(g, [[1, 10], [13, 10], [0, 7]], 'h'); px(g, [[14, 12]], 'H');
		return out(g);
	},
	nature_grove: () => { // a ring of ancient trees round a glowing circle
		const g = mk();
		fill(g, Ering(7.5, 12.5, 7.4, 2.6, 0.45), 'YGg');
		trunk(g, 7, 8, 5, 11);
		crown(g, E(7.5, 3, 3.5, 2.8), [[6, 1], [8, 0]]);
		trunk(g, 2, 3, 8, 13);
		crown(g, E(2.5, 6, 2.6, 2.4), [[1, 4], [3, 4]]);
		trunk(g, 12, 13, 8, 13);
		crown(g, E(12.5, 6, 2.6, 2.4), [[12, 4], [14, 4]]);
		px(g, [[5, 1], [10, 9]], '+');
		return out(g);
	},
	nature_rebirth: () => { // a cocoon of woven roots, a glowing seam, a sprout and a blossom on top
		const g = mk();
		fill(g, E(7.5, 9.5, 4.6, 5.6), 'Bbn');
		for (const y of [6, 9, 12]) for (let x = 3; x <= 12; x++) if (E(7.5, 9.5, 4.6, 5.6)(x, y)) px(g, [[x, y + (x < 5 || x > 10 ? 1 : 0)]], 'N');
		px(g, [[7, 6], [7, 7], [8, 8], [8, 9], [7, 10], [7, 11], [8, 12]], 'G');
		px(g, [[8, 9], [7, 10]], 'Y'); px(g, [[8, 8]], 'W');
		px(g, [[5, 5], [10, 5]], 'M');
		sprout(g, 7, 3, 1);
		blossom(g, 11, 2);
		px(g, [[2, 3], [14, 8], [1, 12]], '+');
		return out(g);
	},
	nature_spring: () => { // a circle where everything grows: a glowing ring round moss, sprouts and a blossom
		const g = mk();
		fill(g, Ering(7.5, 7.5, 7.4, 7.4, 0.72), 'YGg');
		fill(g, E(7.5, 7.5, 5.4, 5.4), 'Mmv');
		sprout(g, 5, 7); sprout(g, 10, 11); sprout(g, 10, 5, 1);
		blossom(g, 5, 10);
		return out(g);
	},
	nature_p_cap1: () => { // deep roots: a sprout above, pale roots running deep into a clod of soil
		const g = mk();
		fill(g, and(E(7.5, 10.5, 7.4, 5.4), R(0, 6, 15, 15)), 'nNN');
		fill(g, and(E(7.5, 10.5, 7.4, 5.4), R(0, 6, 15, 6)), 'MMm');
		sprout(g, 7, 5, 2);
		line(g, 7, 7, 7, 14, 'H');
		line(g, 7, 9, 4, 11, 'h'); line(g, 7, 10, 11, 12, 'h');
		return out(g);
	},
	nature_p_cap2: () => { // deeper roots: more of them, sap glowing at the tips
		const g = mk();
		fill(g, and(E(7.5, 10.5, 7.4, 5.4), R(0, 6, 15, 15)), 'nNN');
		fill(g, and(E(7.5, 10.5, 7.4, 5.4), R(0, 6, 15, 6)), 'MMm');
		sprout(g, 7, 5, 2);
		blossom(g, 11, 2);
		line(g, 7, 7, 7, 15, 'H');
		line(g, 7, 8, 3, 10, 'h'); line(g, 3, 10, 2, 12, 'h');
		line(g, 7, 9, 11, 11, 'h'); line(g, 11, 11, 13, 12, 'h');
		line(g, 7, 12, 5, 14, 'h');
		px(g, [[7, 15], [2, 12], [13, 12], [5, 14]], 'G');
		return out(g);
	},
	nature_p_regen: () => { // green thumb: a glowing drop of sap with a sprout, rising fast
		const g = mk();
		const drop = (x, y) => (y >= 9 && E(7.5, 10, 4.4, 4.2)(x, y)) || (y < 9 && y >= 4 && Math.abs(x - 7.5) <= (y - 3.2) * 0.85);
		fill(g, drop, 'WYG');
		for (let x = 0; x < 16; x++) for (let y = 15; y >= 0; y--) if (drop(x, y)) { g[y][x] = 'g'; break; }
		px(g, [[6, 7], [5, 9]], 'W');
		sprout(g, 7, 3, 1);
		px(g, [[13, 3], [12, 4], [14, 4], [13, 7], [12, 8], [14, 8]], '*');
		return out(g);
	},
	nature_p_heal: () => { // herbalist: a bundle of herbs tied with bark, a blossom on top
		const g = mk();
		line(g, 7, 14, 3, 4, 'e'); line(g, 8, 14, 8, 2, 'e'); line(g, 9, 14, 13, 4, 'e');
		px(g, [[2, 4], [3, 3], [4, 6], [2, 7]], 'L'); px(g, [[5, 5], [3, 6], [4, 8]], 'l');
		px(g, [[14, 4], [13, 3], [12, 6], [14, 7]], 'l'); px(g, [[11, 5], [13, 6], [12, 8]], 'L');
		px(g, [[7, 4], [9, 5], [7, 7], [9, 8]], 'L');
		blossom(g, 8, 1);
		fill(g, R(6, 10, 10, 11), 'BBn');
		px(g, [[1, 11], [14, 11], [11, 13]], '+');
		return out(g);
	},
	nature_p_seeds: () => { // overgrowth: a seed hits and two new seeds leap on, trailing sap
		const g = mk();
		line(g, 0, 15, 3, 12, 'g');
		fill(g, E(5, 10.5, 2.4, 2), 'HhB'); px(g, [[6, 11], [5, 12]], 'b');
		line(g, 7, 8, 10, 4, 'G'); line(g, 7, 10, 11, 11, 'G');
		fill(g, E(11.5, 3, 1.6, 1.6), 'Hhb'); fill(g, E(13, 11.5, 1.6, 1.6), 'Hhb');
		px(g, [[8, 6]], 'Y'); px(g, [[9, 10]], 'Y');
		px(g, [[3, 7], [8, 13], [14, 6]], '+');
		return out(g);
	},
	nature_p_roots: () => { // ancient roots: a gnarled mossy root arching out of the ground and back in, a sap knot inside
		const g = mk();
		ground(g, 13);
		fill(g, and(Ering(7.5, 13, 6.4, 8.6, 0.42), R(0, 0, 15, 12)), 'Bbn');
		px(g, [[4, 6], [5, 5], [6, 5], [7, 4], [8, 4], [9, 4], [10, 5]], 'M'); px(g, [[11, 6], [3, 7]], 'm');
		px(g, [[4, 9], [4, 10], [5, 7], [10, 7], [11, 9], [11, 10]], 'N');
		px(g, [[7, 5]], 'G'); px(g, [[8, 5]], 'Y');
		px(g, [[0, 12], [15, 12]], 'b');
		return out(g);
	},
	nature_p_power: () => { // wildness: two crossed thorned branches, leaves at the ends
		const g = mk();
		line(g, 2, 13, 13, 2, 'B', 'n'); line(g, 2, 2, 13, 13, 'B', 'n');
		px(g, [[4, 9], [6, 12], [11, 6], [9, 3], [4, 6], [6, 3], [11, 9], [9, 12]], 'H');
		px(g, [[1, 14], [0, 13], [14, 1], [15, 2]], 'L'); px(g, [[1, 1], [0, 2], [14, 14], [15, 13]], 'l');
		px(g, [[7, 7], [8, 8]], 'G');
		return out(g);
	},
};

// ---- write ------------------------------------------------------------------------------------------------------------------
const readImg = path => new Promise(res => {
	try {
		Blockbench.read([path], { readtype: 'binary', errorbox: false }, files => {
			if (!files || !files[0] || !files[0].content) return res(null);
			const url = URL.createObjectURL(new Blob([files[0].content], { type: 'image/png' }));
			const img = new Image(); img.onload = () => res(img); img.onerror = () => res(null); img.src = url;
		});
		setTimeout(() => res(null), 3000);
	} catch (e) { res(null); }
});
const toUrl = img => { const cv = document.createElement('canvas'); cv.width = img.width; cv.height = img.height; cv.getContext('2d').drawImage(img, 0, 0); return cv.toDataURL('image/png'); };

const names = Object.keys(ICONS);
const problems = [], written = [], backedUp = [], images = [];
if (!DRY) for (const id of names) {
	if (await readImg(BACKUP + id + '.png')) continue;
	const old = await readImg(SKILL + id + '.png');
	if (!old) continue;
	Blockbench.writeFile(BACKUP + id + '.png', { content: toUrl(old), savetype: 'image' });
	backedUp.push(id);
}
for (const id of names) {
	const rows = ICONS[id]().map(r => (typeof r === 'string' ? r : r.join('')));
	if (rows.length !== 16) { problems.push(`${id}: ${rows.length} rows`); continue; }
	const canvas = document.createElement('canvas'); canvas.width = canvas.height = 16;
	const ctx = canvas.getContext('2d');
	const big = document.createElement('canvas'); big.width = big.height = 128;
	const bc = big.getContext('2d'); bc.fillStyle = '#3a3f47'; bc.fillRect(0, 0, 128, 128);
	rows.forEach((row, y) => {
		if (row.length !== 16) problems.push(`${id} row ${y}: ${row.length} px`);
		[...row].forEach((ch, x) => {
			if (ch === '.') return;
			if (!PAL[ch]) { problems.push(`${id} row ${y}: unknown colour ${ch}`); return; }
			ctx.fillStyle = PAL[ch]; ctx.fillRect(x, y, 1, 1);
			bc.fillStyle = PAL[ch]; bc.fillRect(x * 8, y * 8, 8, 8);
		});
	});
	if (!DRY) { Blockbench.writeFile(SKILL + id + '.png', { content: canvas.toDataURL('image/png'), savetype: 'image' }); written.push(id); }
	images.push(big.toDataURL('image/png'));
}
return { written: written.length, backedUp, problems, names, __images: images };
