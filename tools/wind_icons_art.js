// Hand-drawn 16x16 icons for the Wind path (textures/gui/skill/wind_*.png): white air streaks round a jade core, open palms,
// a foe's dark silhouette, a grey storm cloud. Same helpers and look as tools/life_icons_art.js (shaded fills lit from the top
// left, 1px dark outline round solid things); air streaks stay unoutlined so they read light and loose. Clean ramps only, no
// speckle, no dither, nothing random.
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read, runs as an AsyncFunction body).
// Returns { written, problems, names, __images } with every icon enlarged 8x. WI_DRY = true only draws the previews.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const SKILL = ROOT + 'src\\main\\resources\\assets\\maxi\\textures\\gui\\skill\\';
const DRY = typeof WI_DRY !== 'undefined' && WI_DRY;
const PAL = {
	o: '#0f2a24',
	// air (bright -> shade): never outlined
	W: '#FFFFFF', w: '#E6FFF6', a: '#BFEFDF', s: '#8FD9C2',
	// jade (light -> deep)
	J: '#6FE0BC', j: '#3FCFA0', d: '#2AA882', D: '#1F7A63',
	// skin (an open palm)
	K: '#F0CFA8', k: '#C99E78', n: '#8A6448',
	// a foe's dark silhouette
	F: '#4a4d57', f: '#33353d',
	// storm cloud
	C: '#C4CDD4', c: '#8A96A0', x: '#5A6670',
	// air bubbles
	b: '#B8ECF8', B: '#6FC0DC',
	// loose glow motes (never outlined)
	'+': '#FFFFFF', '*': '#A8F0D8',
};
const SOFT = 'Wwas+*';

// ---- helpers ----------------------------------------------------------------------------------------------------------------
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
/** An arc of radius r round (cx, cy) from angle a0 to a1 (degrees, 0 = right, 90 = down); chars may ramp along it. */
function arc(g, cx, cy, r, a0, a1, chars) {
	const steps = Math.max(8, Math.ceil(Math.abs(a1 - a0) / 180 * Math.PI * r * 2));
	for (let i = 0; i <= steps; i++) {
		const t = i / steps, a = (a0 + (a1 - a0) * t) * Math.PI / 180;
		const ch = chars[Math.min(chars.length - 1, Math.floor(t * chars.length))];
		px(g, [[Math.round(cx + r * Math.cos(a)), Math.round(cy + r * Math.sin(a))]], ch);
	}
}
/** A spiral from radius r0 to r1 over turns, starting at angle a0. */
function spiral(g, cx, cy, r0, r1, a0, turns, chars) {
	const steps = 140;
	for (let i = 0; i <= steps; i++) {
		const t = i / steps, a = (a0 + 360 * turns * t) * Math.PI / 180, r = r0 + (r1 - r0) * t;
		px(g, [[Math.round(cx + r * Math.cos(a)), Math.round(cy + r * Math.sin(a))]], chars[Math.min(chars.length - 1, Math.floor(t * chars.length))]);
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
/** An open palm facing right, heel at the bottom left: four fingers up, the thumb out to the right. */
function palm(g, x, y) {
	// four fingers, alternately lit and shaded so they read apart, the middle two longest
	for (let i = 1; i <= 4; i++) for (let j = (i === 2 || i === 3 ? 0 : 1); j <= 3; j++) px(g, [[x + i, y + j]], i % 2 ? 'K' : 'k');
	fill(g, R(x, y + 4, x + 5, y + 8), 'KKk');
	px(g, [[x + 6, y + 5], [x + 6, y + 6]], 'K'); px(g, [[x + 7, y + 5]], 'k'); // the thumb
	fill(g, R(x + 1, y + 9, x + 4, y + 10), 'kkn');
}
/** A ball of wound-up air: a jade core with a white glint inside a broken white ring. */
function gust(g, cx, cy, r) {
	fill(g, E(cx, cy, r * 0.62, r * 0.62), 'Jjd');
	px(g, [[Math.round(cx - r * 0.25), Math.round(cy - r * 0.25)]], 'W');
	arc(g, cx, cy, r, 200, 330, 'wW');
	arc(g, cx, cy, r, 20, 150, 'as');
}

const ICONS = {
	wind_palm: () => { // a palm thrusts a ball of air forward, streaks behind it
		const g = mk();
		palm(g, 0, 5);
		gust(g, 11, 8, 3.6);
		line(g, 6, 7, 7, 7, 'a'); line(g, 7, 10, 8, 10, 's');
		px(g, [[15, 3], [14, 13]], '+');
		return out(g);
	},
	wind_dash: () => { // three chevrons of wind, the front one jade, speed lines trailing
		const g = mk();
		line(g, 1, 4, 4, 7, 's'); line(g, 4, 8, 1, 11, 's');
		line(g, 5, 3, 9, 7, 'a'); line(g, 9, 8, 5, 12, 'a');
		line(g, 9, 2, 14, 7, 'J', 'j'); line(g, 14, 8, 9, 13, 'j', 'd');
		line(g, 0, 7, 2, 7, 'w'); line(g, 0, 9, 1, 9, 'a');
		px(g, [[15, 7]], 'W');
		return out(g);
	},
	wind_ward: () => { // a jade figure inside a ring of wind, an arrow flung aside
		const g = mk();
		fill(g, E(7.5, 5, 1.6, 1.6), 'Jjd'); fill(g, R(6, 7, 9, 11), 'Jjd'); px(g, [[6, 12], [9, 12]], 'D');
		arc(g, 7.5, 8, 6.6, 150, 390, 'wWwa');
		arc(g, 7.5, 8, 5.4, -30, 120, 'as');
		line(g, 15, 1, 13, 3, 'F'); line(g, 13, 3, 15, 4, 'F'); px(g, [[15, 0]], 'f');
		return out(g);
	},
	wind_breath: () => { // a foe's head, its breath pulled out of its mouth into a clawed hand; air bubbles escape
		const g = mk();
		fill(g, E(4, 7, 3.6, 4.2), 'FFf');
		px(g, [[5, 5]], 'W'); px(g, [[6, 9], [7, 9]], 'D');
		line(g, 8, 9, 10, 10, 'w'); line(g, 10, 10, 12, 9, 'W'); line(g, 8, 10, 10, 11, 'a');
		fill(g, R(13, 8, 15, 12), 'KKk');
		line(g, 13, 7, 11, 5, 'K'); line(g, 14, 7, 13, 4, 'k'); line(g, 15, 7, 15, 5, 'K'); px(g, [[12, 11]], 'k');
		px(g, [[2, 1]], 'b'); px(g, [[4, 0], [5, 0]], 'B'); px(g, [[1, 2]], 'B');
		return out(g);
	},
	wind_sickle: () => { // a jade crescent of wind cutting forward, streaks trailing off its horns
		const g = mk();
		fill(g, and(E(8, 9, 7.2, 6), not(E(8, 12.6, 6.2, 5.8))), 'WJj');
		line(g, 1, 12, 0, 14, 'a'); line(g, 14, 12, 15, 14, 'a');
		line(g, 4, 13, 3, 15, 's'); line(g, 11, 13, 12, 15, 's');
		px(g, [[8, 2]], 'W');
		return out(g);
	},
	wind_tornado: () => { // a funnel of slanted streaks, narrow at the ground, a jade core and a leaf caught in it
		const g = mk();
		for (let y = 1; y <= 14; y++) {
			const w = Math.max(0.6, 6.8 - (y - 1) * 0.46), cx = 7.5 + Math.sin(y * 0.45) * 0.8;
			for (let x = Math.round(cx - w); x <= Math.round(cx + w); x++) {
				const k = Math.floor((x + y * 1.6) / 2) % 3;
				px(g, [[x, y]], k === 0 ? 'w' : k === 1 ? 'a' : 's');
			}
		}
		line(g, 8, 3, 7, 13, 'j');
		px(g, [[12, 5], [13, 5]], 'J'); px(g, [[13, 6]], 'd');
		return out(g);
	},
	wind_burst: () => { // a stomp: two flat rings of wind rush out over the ground, foes flung away at the edges
		const g = mk();
		fill(g, R(6, 6, 9, 9), 'Kkk'); fill(g, R(5, 10, 10, 11), 'kkn'); // a foot slamming down
		fill(g, Ering(7.5, 12, 7.4, 2.6, 0.62), 'WwJ');
		fill(g, Ering(7.5, 12, 4.4, 1.5, 0.45), 'Jjd');
		px(g, [[0, 6], [1, 5]], 'F'); px(g, [[15, 6], [14, 5]], 'F'); px(g, [[0, 7], [15, 7]], 'f');
		line(g, 2, 2, 4, 4, 'a'); line(g, 13, 2, 11, 4, 'a');
		return out(g);
	},
	wind_form: () => { // the body become wind: a figure of air rising, legs dissolving into a jade spiral
		const g = mk();
		fill(g, E(7.5, 2.5, 1.8, 1.8), 'Www');
		fill(g, R(6, 5, 9, 9), 'wwa');
		line(g, 5, 6, 2, 3, 'a'); line(g, 10, 6, 13, 3, 'a'); px(g, [[1, 2], [14, 2]], 'W');
		spiral(g, 7.5, 12, 0.5, 3.6, 270, 1.4, 'JJjjd');
		px(g, [[7, 2]], 'J'); px(g, [[8, 2]], 'J');
		return out(g);
	},
	wind_spirit: () => { // the wind spirit: a porcelain mask with jade slits, hair of wind streaming back, a tail swirl
		const g = mk();
		fill(g, E(6, 6, 3.6, 4.4), 'wwa');
		px(g, [[4, 6], [5, 6]], 'D'); px(g, [[7, 6], [8, 6]], 'D'); px(g, [[6, 3], [6, 4]], 'j');
		line(g, 9, 3, 15, 2, 'a'); line(g, 10, 5, 15, 5, 's'); line(g, 9, 1, 13, 0, 'W');
		spiral(g, 7, 12.5, 0.5, 3.2, 180, 1.2, 'aaJjd');
		return out(g);
	},
	wind_vacuum: () => { // a sphere of air drawn inward to a dark core
		const g = mk();
		fill(g, Ering(7.5, 7.5, 7.2, 7.2, 0.72), 'Wwa');
		fill(g, E(7.5, 7.5, 2.2, 2.2), 'jDD'); px(g, [[7, 7]], 'J');
		line(g, 2, 2, 4, 4, 's'); line(g, 13, 2, 11, 4, 's'); line(g, 2, 13, 4, 11, 's'); line(g, 13, 13, 11, 11, 's');
		return out(g);
	},
	wind_sonic: () => { // a clap: two palms meet, a jade cone of sound bursts out to the right
		const g = mk();
		fill(g, R(1, 5, 4, 10), 'KKk'); fill(g, R(4, 4, 5, 11), 'Kkn');
		arc(g, 3, 7.5, 6, -40, 40, 'J'); arc(g, 3, 7.5, 9, -38, 38, 'Ww'); arc(g, 3, 7.5, 12, -34, 34, 'as');
		px(g, [[6, 2], [6, 13]], '+');
		return out(g);
	},
	wind_crown: () => { // a storm cloud, a jade lightning bolt striking down out of it
		const g = mk();
		fill(g, or(E(5, 4.5, 3.8, 2.8), E(10.5, 4, 4.4, 3.2)), 'CCc');
		fill(g, R(1, 6, 14, 7), 'cxx');
		line(g, 8, 8, 6, 11, 'J'); line(g, 6, 11, 9, 11, 'J'); line(g, 9, 11, 7, 15, 'J');
		px(g, [[8, 9], [8, 12]], 'W');
		return out(g);
	},
	wind_p_cap: () => { // deep breath: two lungs full of air, a jade core in each
		const g = mk();
		line(g, 7, 0, 7, 4, 's'); line(g, 8, 0, 8, 4, 'a');
		fill(g, E(4.5, 9, 3.4, 5.2), 'wwa'); fill(g, E(11, 9, 3.4, 5.2), 'wwa');
		fill(g, E(4.5, 9.5, 1.2, 2), 'Jjd'); fill(g, E(11, 9.5, 1.2, 2), 'Jjd');
		px(g, [[6, 5], [9, 5]], 's');
		return out(g);
	},
	wind_p_feather: () => { // feather fall: a white feather drifting down on lines of air
		const g = mk();
		const L = Math.hypot(9, 11), ux = 9 / L, uy = -11 / L, qx = -uy, qy = ux; // along the shaft, and across it (down right)
		for (let i = 1; i <= 12; i++) {
			const t = i / 12, cx = 3 + ux * L * t, cy = 13 + uy * L * t, wl = t < 0.2 ? 1 : t > 0.85 ? 1 : 2.4, wr = t > 0.85 ? 0 : 1.4;
			for (let d = 1; d <= wl; d++) px(g, [[Math.round(cx - qx * d), Math.round(cy - qy * d)]], d > 1.5 ? 'a' : 'w');
			for (let d = 1; d <= wr; d++) px(g, [[Math.round(cx + qx * d), Math.round(cy + qy * d)]], 'a');
		}
		line(g, 3, 13, 12, 2, 'j');
		px(g, [[12, 1], [13, 2]], 'W');
		line(g, 0, 15, 2, 15, 's'); line(g, 10, 13, 13, 13, 'a'); line(g, 12, 15, 15, 15, 's');
		return out(g);
	},
	wind_p_tailwind: () => { // tailwind: broad streaks sweep in from behind and push a jade chevron forward
		const g = mk();
		arc(g, 4, 8, 5, 200, 270, 'sa'); arc(g, 4, 8, 5, 90, 160, 'as');
		line(g, 0, 7, 8, 7, 'w'); line(g, 0, 9, 7, 9, 'a'); line(g, 1, 5, 6, 5, 's'); line(g, 1, 11, 6, 11, 's');
		line(g, 9, 3, 14, 8, 'J', 'j'); line(g, 14, 9, 9, 13, 'j', 'd');
		px(g, [[15, 8]], 'W');
		return out(g);
	},
	wind_p_stillness: () => { // long silence: the last air bubbles rising and shrinking out of reach
		const g = mk();
		fill(g, Ering(4.5, 11, 3.2, 3.2, 0.45), 'bbB'); px(g, [[3, 10]], 'W');
		fill(g, Ering(10, 6.5, 2.2, 2.2, 0.3), 'bbB'); px(g, [[9, 6]], 'W');
		fill(g, E(13.5, 2, 1, 1), 'bB');
		line(g, 2, 15, 7, 15, 'j');
		return out(g);
	},
	wind_p_power: () => { // lord of the winds: four gusts curl in from the corners to a jade star
		const g = mk();
		arc(g, 7.5, 7.5, 6.6, 180, 250, 'sw'); arc(g, 7.5, 7.5, 6.6, 270, 340, 'sw');
		arc(g, 7.5, 7.5, 6.6, 0, 70, 'sw'); arc(g, 7.5, 7.5, 6.6, 90, 160, 'sw');
		arc(g, 7.5, 7.5, 4.2, 200, 260, 'a'); arc(g, 7.5, 7.5, 4.2, 20, 80, 'a');
		px(g, [[7, 5], [8, 5], [5, 7], [10, 7], [5, 8], [10, 8], [7, 10], [8, 10]], 'j');
		fill(g, R(6, 6, 9, 9), 'WJj');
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
// one contact sheet, 6 per row, so the whole set can be judged at a glance
const sheet = document.createElement('canvas'); sheet.width = 6 * 132; sheet.height = Math.ceil(images.length / 6) * 132;
const sc = sheet.getContext('2d'); sc.fillStyle = '#22262c'; sc.fillRect(0, 0, sheet.width, sheet.height);
const imgs = await Promise.all(images.map(u => new Promise(r => { const i = new Image(); i.onload = () => r(i); i.src = u; })));
imgs.forEach((im, i) => sc.drawImage(im, (i % 6) * 132 + 2, Math.floor(i / 6) * 132 + 2));
return { written: written.length, problems, names, __image: sheet.toDataURL('image/png') };
