// Hand-drawn 16x16 icons for the Bone path (skills and passives), as pixel grids drawn with the same
// small helpers and the same look as tools/skill_icons_art.js (shaded fills lit from the top left, 1px dark outline).
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read): it paints each grid pixel for pixel into a
// PNG under assets/maxi/textures/gui/skill/.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\';
// vanilla bone block tones, dirt for the ground, a little marrow red
const PAL = { o: '#2a2620', w: '#ffffff', k: '#ece6d2', K: '#cfc7ab', d: '#9c947a', h: '#4a4234', G: '#8a7650', g: '#6b5a3d', n: '#4a3d29',
	S: '#a9aeb8', s: '#6f7580', m: '#c4553f', M: '#e08a6e', l: '#f4efe0', h2: '#6b4520', p: '#f0e6c8', P: '#d8c79c', q: '#a8925e',
	'+': '#fffbe6', '*': '#ffffff' };

// ---- helpers (as in skill_icons_art.js) -----------------------------------------------------------------------------------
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
/** A stepped pillar of bone standing on y = base: [x0, x1, height] per piece from the bottom up; each piece's top row is the cut ring. */
function pillar(g, base, steps) {
	let y = base;
	for (const [x0, x1, h] of steps) {
		fill(g, R(x0, y - h + 1, x1, y), 'kKd');
		px(g, Array.from({ length: x1 - x0 + 1 }, (_, i) => [x0 + i, y - h + 1]), 'w');
		y -= h;
	}
}
/** A small bone spear from (x0,y0) to the tip (x1,y1). */
function spear(g, x0, y0, x1, y1) {
	line(g, x0, y0, x1, y1, 'K');
	px(g, [[x1, y1]], 'w');
	px(g, [[x0, y0]], 'd');
}
/** A bone lying from (x0,y0) to (x1,y1) with knobbed ends. */
function bone(g, x0, y0, x1, y1) {
	line(g, x0, y0, x1, y1, 'k', 'K');
	for (const [x, y] of [[x0, y0], [x1, y1]]) fill(g, (a, b) => Math.abs(a - x) + Math.abs(b - y) <= 1 || (Math.abs(a - x) <= 1 && Math.abs(b - y) <= 1 && (a + b) % 2 === 0), 'kkK');
}
function ground(g, y) { fill(g, R(0, y, 15, 15), 'Ggn'); }
/** A small vanilla-like skeleton skull, top left corner at (x, y), 6 wide. */
function skull(g, x, y) {
	fill(g, R(x, y, x + 5, y + 4), 'kKd');
	px(g, [[x + 1, y + 2], [x + 4, y + 2], [x + 1, y + 3], [x + 4, y + 3]], 'h');
	px(g, [[x + 2, y + 4], [x + 3, y + 4]], 'd');
	px(g, [[x + 1, y + 5], [x + 3, y + 5]], 'K'); px(g, [[x + 2, y + 5], [x + 4, y + 5]], 'd');
}
const FLASK = ['................', '.....oooooo.....', '.....oHHHHo.....', '......olgo......', '......olgo......', '.....olwlgo.....', '....olwllggo....',
	'...olwlggggdo...', '..olwlggggggdo..', '..ollggggggddo..', '..ogggggggdddo..', '..odgggddddddo..', '...oddddddddo...', '....oooooooo....', '................', '................'];
const flask = (extra) => { const g = FLASK.map(r => r.replace(/H/g, 'q').replace(/l/g, 'w').replace(/g/g, 'k').replace(/d/g, 'K').split('')); if (extra) extra(g); return g; };

const ICONS = {
	bone_spear: () => { // a stepped pillar of bone bursting up, clods flying
		const g = mk();
		ground(g, 13);
		pillar(g, 13, [[5, 10, 4], [6, 9, 4], [7, 8, 3], [7, 7, 1]]);
		px(g, [[2, 10], [13, 9], [3, 7]], 'G'); px(g, [[12, 11]], 'g');
		px(g, [[2, 2], [13, 3], [12, 5]], '+');
		return out(g);
	},
	bone_storm: () => { // a skeleton torn out of a dark silhouette, toward the reaching hand
		const g = mk();
		fill(g, R(1, 3, 4, 6), 'hhh'); fill(g, R(1, 7, 4, 11), 'hhh'); fill(g, R(1, 12, 1, 14), 'hhh'); fill(g, R(4, 12, 4, 14), 'hhh');
		fill(g, R(7, 2, 10, 5), 'kKd'); px(g, [[8, 4], [10, 4]], 'h');
		fill(g, R(8, 6, 9, 10), 'kKK'); px(g, [[7, 7], [10, 7], [7, 9], [10, 9]], 'K');
		line(g, 7, 6, 5, 9, 'K'); line(g, 10, 6, 12, 3, 'K');
		px(g, [[8, 11], [8, 12], [8, 13], [9, 11], [10, 12], [11, 13]], 'K');
		fill(g, R(12, 1, 14, 2), 'MMm'); px(g, [[15, 2], [13, 0]], 'M');
		px(g, [[5, 2], [6, 12], [5, 14]], 'm');
		return out(g);
	},
	bone_prison: () => { // ribs closing over a cage
		const g = mk();
		ground(g, 14);
		fill(g, and(Ering(7.5, 10, 6.5, 9, 0.7), R(0, 0, 15, 13)), 'kKd');
		fill(g, R(5, 4, 5, 13), 'kKK'); fill(g, R(10, 4, 10, 13), 'kKK');
		fill(g, R(6, 0, 9, 2), 'wkK');
		return out(g);
	},
	bone_armor: () => { // skeletal overgrowth: a dark hunched body, bone bursting out of its shoulders and back, a claw
		const g = mk();
		fill(g, R(6, 4, 9, 7), 'hhh'); fill(g, R(4, 8, 11, 12), 'hhh'); fill(g, R(5, 13, 6, 15), 'hhh'); fill(g, R(9, 13, 10, 15), 'hhh');
		fill(g, R(2, 9, 3, 12), 'hhh');
		// the bone: plates over the shoulders and the skull, spikes tearing out
		fill(g, R(9, 6, 12, 8), 'kKd'); fill(g, R(3, 7, 5, 8), 'kKd'); fill(g, R(6, 3, 9, 4), 'wkK'); fill(g, R(6, 9, 8, 10), 'kKd');
		line(g, 12, 6, 15, 1, 'k', 'K'); px(g, [[15, 0], [14, 1]], 'w');
		line(g, 3, 6, 1, 2, 'K'); px(g, [[1, 1]], 'w');
		line(g, 7, 2, 7, 0, 'K'); line(g, 9, 2, 10, 0, 'K'); px(g, [[7, 0], [10, 0]], 'w');
		line(g, 11, 12, 13, 15, 'K'); line(g, 12, 11, 14, 13, 'K');
		px(g, [[12, 8], [4, 8], [8, 4], [11, 12]], 'm');
		px(g, [[13, 4], [2, 5]], '+');
		return out(g);
	},
	bone_impale: () => { // a row of pillars, each one taller
		const g = mk();
		ground(g, 14);
		pillar(g, 13, [[0, 2, 2], [1, 1, 1]]);
		pillar(g, 13, [[5, 8, 3], [6, 7, 3], [6, 6, 1]]);
		pillar(g, 13, [[10, 15, 4], [11, 14, 4], [12, 13, 3], [12, 12, 1]]);
		px(g, [[4, 3], [9, 1]], '+');
		return out(g);
	},
	bone_sovereign: () => { // a skull ringed by pillars of bone
		const g = mk();
		ground(g, 14);
		pillar(g, 13, [[0, 2, 4], [1, 1, 2]]);
		pillar(g, 13, [[13, 15, 4], [14, 14, 2]]);
		skull(g, 5, 3);
		px(g, [[4, 2], [11, 2], [7, 1], [8, 1]], 'k');
		px(g, [[2, 1], [13, 1]], '+');
		return out(g);
	},
	bone_wings: () => { // a pillar shooting up, throwing you into the air
		const g = mk();
		ground(g, 14);
		pillar(g, 13, [[5, 10, 3], [6, 9, 2]]);
		fill(g, R(7, 3, 8, 8), 'wkk');
		px(g, [[5, 4], [6, 3], [9, 3], [10, 4], [7, 2], [8, 2]], 'w');
		px(g, [[3, 9], [12, 9], [2, 6], [13, 6]], '+');
		return out(g);
	},
	bone_sentinel: () => { // a column of bone with a skull on top
		const g = mk();
		ground(g, 14);
		pillar(g, 13, [[5, 10, 2], [6, 9, 2], [5, 10, 2], [6, 9, 2]]);
		px(g, [[3, 8], [3, 9], [12, 8], [12, 9], [4, 7], [11, 7]], 'K');
		skull(g, 5, 0);
		return out(g);
	},
	bone_p_cap1: () => flask(),
	bone_p_cap2: () => flask(g => { px(g, [[13, 1]], 'k'); px(g, [[12, 2], [14, 2]], 'k'); px(g, [[13, 2]], 'w'); px(g, [[13, 3]], 'k'); }),
	bone_p_regen: () => { // a bone, glowing with life
		const g = mk();
		bone(g, 3, 12, 12, 3);
		px(g, [[2, 3], [3, 2], [3, 4], [4, 3], [12, 11], [13, 10], [13, 12], [14, 11]], '+');
		return out(g);
	},
	bone_p_marrow: () => { // a bone broken open, the marrow showing
		const g = mk();
		bone(g, 2, 13, 6, 9); bone(g, 9, 6, 13, 2);
		px(g, [[6, 8], [7, 8], [7, 7], [8, 7]], 'm'); px(g, [[7, 8]], 'M');
		px(g, [[10, 10], [5, 4]], '+');
		return out(g);
	},
	bone_p_brittle: () => { // a bone cracking through
		const g = mk();
		bone(g, 3, 12, 12, 3);
		line(g, 6, 6, 9, 9, 'h');
		px(g, [[8, 6], [6, 9]], 'h');
		px(g, [[11, 9], [12, 10], [10, 11]], 'K');
		return out(g);
	},
	bone_p_splinter: () => { // a pillar bursting into spears
		const g = mk();
		ground(g, 14);
		pillar(g, 13, [[5, 10, 3], [6, 9, 2]]);
		spear(g, 5, 7, 2, 2); spear(g, 7, 7, 7, 1); spear(g, 10, 7, 13, 2);
		return out(g);
	},
	bone_p_power: () => { // two crossed bones
		const g = mk();
		bone(g, 3, 3, 12, 12); bone(g, 3, 12, 12, 3);
		px(g, [[7, 1], [1, 7], [14, 7]], '+');
		return out(g);
	},
};

// the two bone scrolls are drawn with the other scrolls in tools/item_icons_art.js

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
