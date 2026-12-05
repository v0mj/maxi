// Hand-drawn 16x16 icons for the bomb path "Zündung" (internal id fate; textures/gui/skill/fate_*.png): round night-blue bombs with
// a brass cap and a burning fuse, ember fire, grey smoke, brass. Same helpers and look as tools/wind_icons_art.js (shaded fills lit
// from the top left, 1px dark outline round solid things); fire, sparks, smoke and the bubble film stay unoutlined so they read
// light and loose. Clean ramps only, no speckle, no dither, nothing random.
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read, runs as an AsyncFunction body).
// Returns { written, problems, names, __image } with every icon enlarged 8x on one sheet. BI_DRY = true only draws the previews.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const SKILL = ROOT + 'src\\main\\resources\\assets\\maxi\\textures\\gui\\skill\\';
const DRY = typeof BI_DRY !== 'undefined' && BI_DRY;
const PAL = {
	o: '#120d0a',
	// the bomb shell, night blue (light -> deep)
	B: '#6475A8', b: '#3B4772', n: '#262E4A', N: '#171B2B',
	// brass
	Y: '#F4D68A', y: '#D2A955', h: '#A57F36', H: '#6E4F1E',
	// fuse cord
	c: '#7C5433', C: '#4A3020',
	// fire and sparks (never outlined)
	W: '#FFFFFF', E: '#FFF0C8', e: '#FFB45A', r: '#FF6A22', R: '#C83A12',
	// smoke (never outlined)
	S: '#9A9AA2', s: '#66666e',
	// a foe's dark silhouette
	F: '#4a4d57', f: '#33353d',
	// creeper green
	G: '#6CC75A', g: '#3F9A32', k: '#16300f',
	// heart red
	P: '#E8505E', p: '#A42838',
	// bubble film (never outlined)
	q: '#FFF2E6', Q: '#F0C8B0',
	// clock face, iron shards
	w: '#F2EEE5', K: '#B9B3A6', i: '#A2A2AD', I: '#6A6A75',
	// loose motes
	'+': '#FFFFFF', '*': '#FFB45A',
};
const SOFT = 'WEerRSsqQ+*';

// ---- helpers (as in wind_icons_art.js) ---------------------------------------------------------------------------------------
const mk = () => Array.from({ length: 16 }, () => Array(16).fill('.'));
const E = (cx, cy, rx, ry) => (x, y) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
const Ering = (cx, cy, rx, ry, k) => (x, y) => { const v = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2; return v <= 1 && v >= k; };
const R = (x0, y0, x1, y1) => (x, y) => x >= x0 && x <= x1 && y >= y0 && y <= y1;
const and = (a, b) => (x, y) => a(x, y) && b(x, y);
const or = (a, b) => (x, y) => a(x, y) || b(x, y);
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
function line(g, x0, y0, x1, y1, ch, thick) {
	const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
	for (let i = 0; i <= n; i++) {
		const x = Math.round(x0 + (x1 - x0) * i / (n || 1)), y = Math.round(y0 + (y1 - y0) * i / (n || 1));
		px(g, [[x, y]], ch);
		if (thick) px(g, [[x, y + 1]], thick);
	}
}
function arc(g, cx, cy, r, a0, a1, chars) {
	const steps = Math.max(8, Math.ceil(Math.abs(a1 - a0) / 180 * Math.PI * r * 2));
	for (let i = 0; i <= steps; i++) {
		const t = i / steps, a = (a0 + (a1 - a0) * t) * Math.PI / 180;
		const ch = chars[Math.min(chars.length - 1, Math.floor(t * chars.length))];
		px(g, [[Math.round(cx + r * Math.cos(a)), Math.round(cy + r * Math.sin(a))]], ch);
	}
}
function out(g) {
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
			if (c && c !== '.' && !SOFT.includes(c)) { o[y][x] = 'o'; break; }
		}
	}
	return o;
}

// ---- shared shapes ----------------------------------------------------------------------------------------------------------
/** A round bomb: night-blue shell lit from the top left, a white glint, a brass cap top right, a short fuse with a spark. */
function bomb(g, cx, cy, r, fuse = 2) {
	fill(g, E(cx, cy, r, r), 'Bbn');
	px(g, [[Math.round(cx - r * 0.45), Math.round(cy - r * 0.45)]], 'W');
	if (r >= 3) px(g, [[Math.round(cx - r * 0.45) + 1, Math.round(cy - r * 0.45)], [Math.round(cx - r * 0.45), Math.round(cy - r * 0.45) + 1]], 'B');
	const kx = Math.round(cx + r * 0.62), ky = Math.round(cy - r * 0.62);
	px(g, [[kx, ky]], 'y'); if (r >= 3) px(g, [[kx + 1, ky], [kx, ky - 1]], 'h'), px(g, [[kx + 1, ky - 1]], 'Y');
	if (fuse > 0) {
		let x = kx + (r >= 3 ? 1 : 0), y = ky - (r >= 3 ? 1 : 0);
		for (let i = 0; i < fuse; i++) { x++; y--; px(g, [[x, y]], 'c'); }
		px(g, [[x + 1, y - 1]], 'e'); px(g, [[x + 1, y - 2], [x + 2, y - 1]], '*');
	}
}
/** A fireball: a white-hot core, orange round it, red at the rim, a few rays with spark tips. */
function burst(g, cx, cy, r, rays = 8) {
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const d = Math.hypot(x - cx, y - cy) / r;
		if (d <= 1) g[y][x] = d < 0.38 ? 'E' : d < 0.7 ? 'e' : 'r';
	}
	for (let i = 0; i < rays; i++) {
		const a = (i / rays) * Math.PI * 2 + 0.3, x1 = cx + Math.cos(a) * (r + 2), y1 = cy + Math.sin(a) * (r + 2);
		line(g, Math.round(cx + Math.cos(a) * r), Math.round(cy + Math.sin(a) * r), Math.round(x1), Math.round(y1), 'r');
		px(g, [[Math.round(cx + Math.cos(a) * (r + 3)), Math.round(cy + Math.sin(a) * (r + 3))]], '*');
	}
}
/** A grey smoke puff. */
const smoke = (g, cx, cy, rx, ry) => fill(g, E(cx, cy, rx, ry), 'SSs');
/** A soap bubble: clear film with a pale rim, a white glint, an ember spark inside. */
function bubble(g, cx, cy, r) {
	fill(g, Ering(cx, cy, r, r, 0.55), 'qqQ');
	px(g, [[Math.round(cx - r * 0.5), Math.round(cy - r * 0.5)]], 'W');
	px(g, [[Math.round(cx), Math.round(cy)]], 'e');
	if (r >= 3) px(g, [[Math.round(cx) + 1, Math.round(cy)], [Math.round(cx), Math.round(cy) + 1]], 'r');
}
/** A foe's dark silhouette: head and shoulders. */
function foe(g, x, y) {
	fill(g, E(x + 2, y + 2, 2, 2), 'FFf');
	fill(g, R(x, y + 5, x + 4, y + 9), 'FFf');
}

const ICONS = {
	fate_blast: () => { // the plain blast: a big fireball with rays, black smoke rolling off the top
		const g = mk();
		smoke(g, 4, 3, 3, 2.2); smoke(g, 11, 2.6, 3.2, 2.2);
		burst(g, 7.5, 9, 3.4, 8);
		return out(g);
	},
	fate_combo: () => { // the spirit's night-blue fist with a brass knuckle ring strikes; an ember impact star
		const g = mk();
		fill(g, R(2, 5, 8, 11), 'Bbn');
		px(g, [[3, 6], [4, 6]], 'B'); line(g, 4, 5, 4, 11, 'n'); line(g, 6, 5, 6, 11, 'n'); // the fingers
		fill(g, R(0, 6, 1, 10), 'yhH'); // the brass cuff
		burst(g, 12, 8, 2, 6);
		line(g, 0, 3, 2, 3, 'S'); line(g, 0, 13, 2, 13, 's');
		return out(g);
	},
	fate_bomb: () => { // a long night-blue finger with an ember nail touches a mark: an ember ring that is now a bomb
		const g = mk();
		line(g, 0, 1, 7, 8, 'b', 'n'); line(g, 0, 2, 6, 8, 'n');
		px(g, [[8, 9], [8, 8]], 'r'); px(g, [[7, 9]], 'e');
		fill(g, Ering(11.5, 11.5, 3.6, 3.6, 0.5), 'eer');
		px(g, [[11, 11], [12, 12], [11, 12], [12, 11]], 'E');
		px(g, [[15, 7], [7, 15]], '*');
		return out(g);
	},
	fate_seeker: () => { // the bomb beetle: a bomb on six brass legs, one ember eye, skittering forward
		const g = mk();
		bomb(g, 7.5, 8, 4.3, 1);
		px(g, [[5, 8], [6, 8]], 'k'); px(g, [[5, 8]], 'r'); // the eye
		for (const [x0, y0, x1, y1] of [[4, 11, 2, 14], [7, 12, 6, 15], [10, 12, 11, 15], [12, 10, 14, 13], [3, 9, 1, 11]]) line(g, x0, y0, x1, y1, 'h');
		line(g, 0, 15, 1, 15, 'S');
		return out(g);
	},
	fate_bubbles: () => { // three bubbles drifting up, each with a spark inside
		const g = mk();
		bubble(g, 5, 10.5, 4); bubble(g, 11.5, 5, 3.2); bubble(g, 12.5, 12.5, 2);
		return out(g);
	},
	fate_jump: () => { // a blast at the feet throws a white chevron high up
		const g = mk();
		burst(g, 7.5, 13, 2.2, 5); smoke(g, 2, 14, 2, 1.4); smoke(g, 13, 14, 2, 1.4);
		line(g, 4, 6, 7, 2, 'W'); line(g, 11, 6, 8, 2, 'W');
		line(g, 5, 9, 7, 6, 'E'); line(g, 10, 9, 8, 6, 'E');
		return out(g);
	},
	fate_chain: () => { // three small bombs on one fuse line, the first one already going off
		const g = mk();
		line(g, 3, 12, 13, 3, 'c');
		bomb(g, 8, 8, 2.4, 0); bomb(g, 12.5, 3.6, 2.2, 0);
		burst(g, 3, 12.5, 2, 6);
		return out(g);
	},
	fate_coin: () => { // a brass coin flipped up, bursting into iron shards
		const g = mk();
		fill(g, E(5.5, 9.5, 3.6, 4.3), 'Yyh'); fill(g, E(5.5, 9.5, 1.6, 2.2), 'hHH'); px(g, [[4, 7]], 'W');
		for (const [x, y] of [[11, 3], [13, 6], [14, 10], [10, 1], [12, 13]]) { px(g, [[x, y], [x + 1, y]], 'i'); px(g, [[x + 1, y + 1]], 'I'); }
		px(g, [[9, 5], [10, 8]], '*');
		return out(g);
	},
	fate_loop: () => { // a clock face whose ember arrow runs backward, a bomb in its middle
		const g = mk();
		fill(g, E(7.5, 8, 7, 7), 'wwK');
		arc(g, 7.5, 8, 6, 300, 40, 'rre'); px(g, [[12, 1], [13, 2], [11, 2]], 'r'); // the backward arrow head
		bomb(g, 7.5, 8.5, 3, 0);
		line(g, 7, 8, 7, 5, 'k');
		return out(g);
	},
	fate_rain: () => { // bombs falling from the sky in a slant, streaks behind them
		const g = mk();
		bomb(g, 4, 4, 2.4, 0); bomb(g, 11, 6, 2.6, 0); bomb(g, 6, 12, 2.6, 0);
		line(g, 1, 0, 2, 1, 'S'); line(g, 8, 1, 9, 3, 'S'); line(g, 3, 8, 4, 9, 'S');
		px(g, [[13, 14], [14, 13], [1, 15]], '*');
		return out(g);
	},
	fate_twin: () => { // one fuse splits in two, a spark burning on each end
		const g = mk();
		line(g, 7, 15, 7, 9, 'c'); line(g, 7, 9, 3, 4, 'c'); line(g, 7, 9, 12, 4, 'c');
		burst(g, 3, 3, 1.4, 4); burst(g, 12, 3, 1.4, 4);
		fill(g, R(6, 13, 8, 15), 'yhH');
		return out(g);
	},
	fate_silent: () => { // only a white flash: a four-point star, no fire, no smoke
		const g = mk();
		line(g, 7, 0, 7, 15, 'E'); line(g, 0, 7, 15, 7, 'E'); line(g, 8, 1, 8, 14, 'q'); line(g, 1, 8, 14, 8, 'q');
		fill(g, E(7.5, 7.5, 2.6, 2.6), 'WWE');
		px(g, [[3, 3], [12, 3], [3, 12], [12, 12]], '+');
		return out(g);
	},
	fate_creeper: () => { // a creeper face with an ember mark on its brow
		const g = mk();
		fill(g, R(1, 2, 14, 15), 'Ggg');
		fill(g, R(3, 6, 5, 8), 'kkk'); fill(g, R(10, 6, 12, 8), 'kkk');
		fill(g, R(6, 9, 9, 11), 'kkk'); fill(g, R(5, 11, 6, 13), 'kkk'); fill(g, R(9, 11, 10, 13), 'kkk');
		fill(g, Ering(7.5, 3.5, 2, 1.6, 0.3), 'eer');
		return out(g);
	},
	fate_heart: () => { // a red heart of powder with a brass cap and a burning fuse
		const g = mk();
		fill(g, or(or(E(5, 7, 3.4, 3.2), E(10, 7, 3.4, 3.2)), and(R(2, 8, 13, 14), (x, y) => Math.abs(x - 7.5) <= 14 - y)), 'PPp');
		px(g, [[4, 5], [5, 5]], 'W');
		fill(g, R(7, 3, 8, 4), 'Yyh');
		line(g, 8, 2, 10, 0, 'c'); px(g, [[11, 0]], 'e');
		return out(g);
	},
	fate_clock: () => { // the death clock: a brass pocket watch, its hands at twelve, two ember anchors on its face
		const g = mk();
		fill(g, E(7.5, 9, 6, 6), 'Yyh'); fill(g, E(7.5, 9, 4.6, 4.6), 'wwK');
		fill(g, R(6, 1, 9, 2), 'yhH'); px(g, [[7, 0], [8, 0]], 'h');
		line(g, 7, 9, 7, 5, 'k'); line(g, 8, 9, 8, 6, 'k');
		px(g, [[5, 11], [10, 11]], 'r');
		return out(g);
	},
	fate_ember: () => { // ember night: a dark red crescent moon, embers drifting down
		const g = mk();
		fill(g, and(E(8, 6.5, 5.5, 5.5), not(E(10.5, 4.5, 4.6, 4.6))), 'rRR');
		px(g, [[4, 13], [9, 14], [13, 12], [6, 15], [12, 15]], '*'); px(g, [[11, 11], [2, 10]], 'e');
		return out(g);
	},
	fate_fuse: () => { // a living fuse: a foe-dark figure with a lit fuse wound round it
		const g = mk();
		foe(g, 4, 4);
		line(g, 3, 10, 10, 9, 'c'); line(g, 3, 13, 10, 12, 'c'); line(g, 10, 9, 12, 7, 'c');
		burst(g, 13, 5, 1.3, 4);
		return out(g);
	},
	fate_p_powder: () => { // black powder: a keg with brass hoops, a heap of powder spilling out
		const g = mk();
		fill(g, E(7, 7.5, 4.6, 6), 'cCC');
		line(g, 3, 3, 11, 3, 'y'); line(g, 2, 7, 12, 7, 'y'); line(g, 3, 12, 11, 12, 'y');
		fill(g, E(13, 14, 2.6, 1.4), 'nNN');
		return out(g);
	},
	fate_p_short: () => { // short fuse: a bomb whose fuse is nearly burnt down, a big spark, speed lines
		const g = mk();
		bomb(g, 7, 9, 5, 0);
		burst(g, 12.5, 3.5, 1.6, 6);
		line(g, 0, 3, 3, 3, 'S'); line(g, 0, 5, 2, 5, 's');
		return out(g);
	},
	fate_p_proof: () => { // blast-proof: a night-blue shield with a brass rim, the blast breaking on it
		const g = mk();
		burst(g, 12, 4, 2.4, 6);
		fill(g, or(R(2, 3, 10, 9), and(R(2, 10, 10, 14), (x, y) => Math.abs(x - 6) <= 14 - y)), 'yhH');
		fill(g, or(R(3, 4, 9, 9), and(R(3, 10, 9, 13), (x, y) => Math.abs(x - 6) <= 13 - y)), 'Bbn');
		px(g, [[4, 5]], 'W');
		return out(g);
	},
	fate_p_glow: () => { // ember: two flames, the heat doubled
		const g = mk();
		for (const cx of [4.5, 11]) {
			fill(g, and(E(cx, 10, 3.2, 4.6), (x, y) => y >= 5), 'err');
			fill(g, E(cx, 11.5, 1.4, 2.4), 'EEe');
			px(g, [[Math.round(cx), 4]], 'r');
		}
		return out(g);
	},
	fate_p_second: () => { // a second charge: two bombs, one behind the other
		const g = mk();
		bomb(g, 10.5, 6, 3.4, 1);
		bomb(g, 5.5, 10.5, 4, 1);
		return out(g);
	},
	fate_p_bubbles: () => { // invisible bubbles: only a broken pale outline is left, and the spark inside
		const g = mk();
		arc(g, 7.5, 8, 5.6, 200, 280, 'q'); arc(g, 7.5, 8, 5.6, 20, 100, 'Q'); arc(g, 7.5, 8, 5.6, 130, 160, 'q'); arc(g, 7.5, 8, 5.6, 310, 340, 'Q');
		burst(g, 7.5, 8, 1.2, 4);
		return out(g);
	},
	fate_p_shrapnel: () => { // a mantle of shrapnel: iron shards in a ring round a small blast
		const g = mk();
		burst(g, 7.5, 7.5, 1.8, 0);
		for (let i = 0; i < 8; i++) {
			const a = i / 8 * Math.PI * 2 + 0.2, x = Math.round(7.5 + Math.cos(a) * 6), y = Math.round(7.5 + Math.sin(a) * 6);
			px(g, [[x, y]], 'i'); px(g, [[x + (Math.cos(a) > 0 ? -1 : 1), y]], 'I');
		}
		return out(g);
	},
	fate_p_master: () => { // the blast master: a big bomb wearing a brass star
		const g = mk();
		bomb(g, 7, 9, 5.4, 1);
		px(g, [[7, 7], [6, 8], [7, 8], [8, 8], [5, 9], [9, 9], [7, 9], [6, 10], [8, 10]], 'Y'); px(g, [[7, 10]], 'y');
		return out(g);
	},
};

// ---- write ------------------------------------------------------------------------------------------------------------------
const names = Object.keys(ICONS);
const problems = [], written = [], images = [];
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
const sheet = document.createElement('canvas'); sheet.width = 6 * 132; sheet.height = Math.ceil(images.length / 6) * 132;
const sc = sheet.getContext('2d'); sc.fillStyle = '#22262c'; sc.fillRect(0, 0, sheet.width, sheet.height);
const imgs = await Promise.all(images.map(u => new Promise(r => { const i = new Image(); i.onload = () => r(i); i.src = u; })));
imgs.forEach((im, i) => sc.drawImage(im, (i % 6) * 132 + 2, Math.floor(i / 6) * 132 + 2));
return { written: written.length, problems, names, __image: sheet.toDataURL('image/png') };
