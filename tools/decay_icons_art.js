// Hand-drawn 16x16 icons for the Decay path (skills and passives), as pixel grids drawn with the same
// small helpers and the same look as tools/bone_icons_art.js (shaded fills lit from the top left, 1px dark outline).
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read): it paints each grid pixel for pixel into a
// PNG under assets/maxi/textures/gui/skill/.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\';
// withered flesh, exposed bone, blackened skin, sickly green energy, dark rot browns, a little crimson
const PAL = { o: '#14100b',
	a: '#8db83a', b: '#5f8a24', c: '#3c5a17', v: '#c8e86a',      // sickly greens, bright venom
	t: '#5a4126', u: '#3d2b18', y: '#2a1d10',                    // rot browns
	e: '#c07a6c', f: '#9c5a4e', F: '#6e3a33',                    // withered flesh
	X: '#3b3329', x: '#1c1712',                                  // blackened skin
	w: '#f2ecd8', k: '#e6dcc0', K: '#c9bd9c', d: '#9c9077', h: '#4a4234', // bone, dark sockets
	m: '#7a1a1c', M: '#a83034',                                  // crimson
	p: '#c98a8a', q: '#a86a6c', Q: '#7d4a4f',                    // brain
	'+': '#d8f08a', '*': '#f4ffc0' };

// ---- helpers (as in bone_icons_art.js) --------------------------------------------------------------------------------------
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
/** Rotten soil from row y down, with a few green-furred tufts on the top row. */
function soil(g, y) {
	fill(g, R(0, y, 15, 15), 'tuy');
	px(g, [[1, y], [4, y], [8, y], [11, y], [14, y]], 'b');
	px(g, [[3, y + 2], [10, y + 2], [6, y + 1]], 'c');
}
/** A face half withered flesh (left), half bare skull (right) with one green glowing eye, centre (8, cy). */
function face(g, cy, rx, ry) {
	const head = E(7.5, cy, rx, ry);
	fill(g, and(head, (x) => x <= 7), 'efF');
	fill(g, and(head, (x) => x >= 8), 'wkK');
	px(g, [[4, cy - 1], [5, cy - 1], [4, cy - 2]], 'x');                      // sunken flesh eye
	px(g, [[9, cy - 2], [10, cy - 2], [11, cy - 2], [9, cy - 1], [10, cy - 1], [11, cy - 1], [9, cy], [10, cy], [11, cy]], 'h');
	px(g, [[10, cy - 1]], 'v'); px(g, [[10, cy - 2], [10, cy]], 'a');          // the green glow in the socket
	px(g, [[7, cy + 2], [8, cy + 2], [8, cy + 3]], 'h');                       // nose hole
	px(g, [[4, cy + 4], [5, cy + 4], [6, cy + 4]], 'F');                       // slack lips
	px(g, [[8, cy + 4], [10, cy + 4]], 'k'); px(g, [[9, cy + 4], [11, cy + 4]], 'h'); // teeth
	px(g, [[4, cy + 1], [5, cy + 2]], 'm');                                    // sore
	px(g, [[7, cy - 3], [7, cy - 4], [6, cy - 5]], 'F');                       // split down the middle
}
/** A tiny three-pixel leaf, withered. */
const leaf = (g, x, y) => { px(g, [[x, y]], 't'); px(g, [[x + 1, y + 1]], 'u'); };

const ICONS = {
	decay_flesh: () => { // a clawed black hand on the left, a wavy green-black stream to an arm that flakes apart
		const g = mk();
		fill(g, R(0, 6, 3, 9), 'Xxx');
		line(g, 3, 6, 5, 5, 'X'); line(g, 3, 9, 5, 10, 'X'); px(g, [[3, 5], [3, 10]], 'x');
		px(g, [[6, 4], [6, 11], [5, 6], [5, 9]], 'k');                          // claws
		px(g, [[4, 7], [5, 7], [6, 8], [7, 8], [8, 7], [9, 7]], 'b');           // the stream
		px(g, [[5, 8], [7, 7], [9, 8]], 'c'); px(g, [[6, 7], [8, 8]], 'a'); px(g, [[9, 6]], 'v');
		fill(g, R(10, 2, 13, 13), 'efF');
		px(g, [[11, 5], [12, 5], [11, 6]], 'k'); px(g, [[12, 6]], 'K');         // bone showing
		px(g, [[12, 9], [11, 10], [12, 10]], 'm');                              // wound
		px(g, [[10, 12], [13, 11]], '.');                                       // ragged edge
		px(g, [[14, 1], [15, 4], [14, 8], [15, 11], [14, 13]], 'F');            // flakes
		px(g, [[15, 7], [14, 5]], 'f');
		px(g, [[8, 3], [2, 12]], '+');
		return out(g);
	},
	decay_ground: () => { // rotten ground with fungus caps and green mist rising
		const g = mk();
		soil(g, 11);
		fill(g, and(E(4, 8, 3, 2.2), R(0, 0, 15, 9)), 'efF'); px(g, [[3, 7], [5, 8]], 'k'); px(g, [[4, 9]], 'F');
		fill(g, R(4, 10, 4, 10), 'KKd');
		fill(g, and(E(11, 7, 3.2, 2.5), R(0, 0, 15, 8)), 'kKd'); px(g, [[10, 6], [12, 7]], 'm');
		fill(g, R(11, 9, 11, 10), 'KKd'); px(g, [[11, 8]], 'd');
		px(g, [[8, 10], [7, 10]], 'f'); px(g, [[8, 9]], 'e');                   // a small cap in the dirt
		px(g, [[7, 1], [8, 2], [7, 3], [8, 4], [7, 5], [2, 3], [3, 4], [2, 5], [13, 2], [12, 4], [13, 5]], 'a');
		px(g, [[7, 2], [8, 3], [3, 3], [12, 3]], 'v');
		return out(g);
	},
	decay_decompose: () => { // a heart bursting in a green-brown splat, bone chips flying
		const g = mk();
		fill(g, E(7.5, 8, 6, 5.2), 'bcc');
		fill(g, E(7.5, 8, 4.2, 3.4), 'tuy');
		px(g, [[1, 7], [14, 9], [7, 1], [8, 14], [2, 3], [13, 3], [2, 13], [13, 13]], 'b');
		px(g, [[0, 8], [15, 8], [8, 0], [7, 15]], 'a');
		px(g, [[6, 6], [7, 6], [9, 6], [10, 6], [6, 7], [7, 7], [8, 7], [9, 7], [10, 7], [7, 8], [8, 8], [9, 8], [8, 9]], 'M');
		px(g, [[9, 7], [10, 7], [8, 8], [9, 8], [8, 9]], 'm');
		px(g, [[7, 6]], 'e');
		px(g, [[3, 5], [12, 11], [11, 2], [4, 12]], 'k'); px(g, [[3, 6], [12, 12], [12, 2]], 'K');
		px(g, [[5, 4], [10, 12]], 'v');
		return out(g);
	},
	decay_roots: () => { // black twisted roots curling out of dark soil, gripping
		const g = mk();
		soil(g, 12);
		px(g, [[4, 12], [4, 11], [3, 10], [3, 9], [3, 8], [4, 7], [5, 6], [6, 6], [7, 5], [7, 4], [6, 3]], 'X');
		px(g, [[8, 12], [8, 11], [9, 10], [9, 9], [8, 8], [8, 7], [9, 6], [10, 5], [11, 5], [12, 6], [12, 7]], 'X');
		px(g, [[12, 12], [12, 11], [13, 10], [13, 9], [12, 8], [11, 8], [10, 8]], 'X');
		px(g, [[5, 11], [4, 9], [4, 8], [5, 7], [9, 11], [10, 9], [9, 7], [13, 11], [13, 8]], 'x');   // shaded side
		px(g, [[5, 12], [9, 12], [13, 12]], 'x');
		px(g, [[6, 3], [12, 7], [10, 8]], 'a'); px(g, [[5, 3], [13, 7]], 'b');                       // the tips, green
		px(g, [[2, 5], [14, 4], [8, 3]], '+');
		return out(g);
	},
	decay_plague: () => { // a sickly green cloud with dark specks, drifting
		const g = mk();
		fill(g, and((x, y) => E(5.5, 8, 3.2, 3)(x, y) || E(9, 6, 4, 3.8)(x, y) || E(11.5, 9, 3.3, 3)(x, y) || R(5, 9, 12, 11)(x, y), R(0, 0, 15, 11)), 'abc');
		px(g, [[6, 7], [9, 8], [11, 5], [8, 10], [12, 9], [5, 10]], 'y');
		px(g, [[7, 4], [8, 4], [6, 6], [10, 3]], 'v');
		px(g, [[0, 5], [1, 5], [0, 8], [1, 8], [0, 11], [1, 11], [2, 11]], 'b');          // motion lines
		px(g, [[13, 13], [14, 13], [10, 14], [11, 14], [15, 7]], 'c');
		px(g, [[3, 2], [12, 1]], '+');
		return out(g);
	},
	decay_wave: () => { // a curved arc of rot sweeping right, crumbling behind
		const g = mk();
		fill(g, (x, y) => E(4, 8, 10, 7.4)(x, y) && !E(1.5, 8, 8.8, 6.2)(x, y) && x >= 4, 'abc');
		px(g, [[13, 5], [14, 8], [13, 11]], 'v');
		px(g, [[6, 4], [7, 12]], 'y');
		px(g, [[3, 3], [2, 6], [1, 9], [3, 12], [5, 14], [4, 7], [2, 11]], 'b');          // crumbling bits
		px(g, [[1, 4], [4, 10], [6, 15]], 't'); px(g, [[0, 7]], 'c');
		px(g, [[8, 0], [14, 14]], '+');
		return out(g);
	},
	decay_grasp: () => { // a huge skeletal hand rising from the ground, fingers curled
		const g = mk();
		soil(g, 13);
		fill(g, R(7, 10, 8, 12), 'kKd');
		fill(g, R(5, 7, 10, 9), 'kKd'); px(g, [[5, 9], [10, 9]], 'd');
		px(g, [[3, 8], [3, 9], [4, 8], [4, 9], [2, 7]], 'K');                                   // thumb
		px(g, [[5, 6], [5, 5], [5, 4], [6, 3]], 'k'); px(g, [[7, 6], [7, 5], [7, 4], [7, 3], [8, 2]], 'k');
		px(g, [[9, 6], [9, 5], [9, 4], [10, 3]], 'k'); px(g, [[10, 6], [10, 5], [10, 4]], 'K');
		px(g, [[5, 5], [7, 5], [9, 5], [8, 9]], 'd'); px(g, [[6, 3], [8, 2], [10, 3]], 'w');
		px(g, [[6, 13], [10, 13], [4, 14]], 'b'); px(g, [[7, 12], [8, 12]], 'K');
		px(g, [[3, 4], [12, 5], [13, 9], [2, 11]], '+');
		return out(g);
	},
	decay_collapse: () => { // a figure caving in, rot bursting outward in rays
		const g = mk();
		for (const [x, y] of [[0, 0], [15, 0], [0, 15], [15, 15], [8, 0], [8, 15], [0, 8], [15, 8], [0, 4], [15, 11]]) {
			line(g, 8, 8, x, y, 'b'); px(g, [[x, y]], 'v');
		}
		fill(g, R(7, 3, 8, 4), 'Xxx');
		fill(g, R(5, 5, 10, 11), 'Xxx');
		fill(g, R(5, 12, 7, 13), 'Xxx'); fill(g, R(8, 12, 10, 13), 'Xxx');
		line(g, 5, 5, 10, 11, 'a'); px(g, [[10, 7], [6, 10], [8, 5]], 'a'); px(g, [[7, 8]], 'v');
		px(g, [[4, 13], [11, 13], [3, 10]], 'y'); px(g, [[6, 2]], 'x');
		px(g, [[2, 2], [13, 13]], '+');
		return out(g);
	},
	decay_transform: () => { // half withered flesh, half skull, one glowing green eye
		const g = mk();
		face(g, 8, 5.5, 6.5);
		px(g, [[14, 4], [15, 6], [1, 12]], 'e');
		px(g, [[13, 2]], '+');
		return out(g);
	},
	decay_final: () => { // the master icon: a skull with the cranium open on a pinkish-grey brain, green sockets, green ring
		const g = mk();
		fill(g, Ering(7.5, 7.5, 7.5, 7.5, 0.7), 'abc');
		px(g, [[7, 0], [8, 0], [0, 7], [15, 8]], 'v');
		fill(g, E(7.5, 6.5, 4.6, 4.6), 'wkK');
		fill(g, R(5, 10, 10, 12), 'kKd');
		fill(g, E(7.5, 4.2, 3.3, 2.4), 'pqQ');
		px(g, [[7, 3], [8, 4], [6, 4], [9, 3], [7, 5]], 'Q'); px(g, [[6, 3], [9, 4]], 'p');
		px(g, [[5, 7], [6, 7], [5, 8], [6, 8], [9, 7], [10, 7], [9, 8], [10, 8]], 'h');
		px(g, [[6, 8], [9, 8]], 'v'); px(g, [[5, 7], [10, 7]], 'a');
		px(g, [[7, 9], [8, 9]], 'h');
		px(g, [[6, 11], [8, 11]], 'h'); px(g, [[5, 12], [7, 12], [9, 12]], 'h');
		px(g, [[13, 1], [1, 14], [14, 14]], '+');
		return out(g);
	},

	decay_p_cap1: () => { // a cracked glass vessel brimming with green rot
		const g = mk();
		fill(g, Ering(7.5, 8, 5.8, 6, 0.55), 'wkK');
		fill(g, and(E(7.5, 8.5, 4.6, 4.8), R(0, 6, 15, 15)), 'vab');
		px(g, [[5, 5], [6, 5], [9, 5], [10, 5]], 'a'); px(g, [[7, 4]], 'v');           // brimming over the rim
		px(g, [[9, 2], [8, 3], [9, 4], [8, 5], [8, 6]], 'h');                           // the crack
		px(g, [[6, 8], [9, 10], [7, 11]], '+');
		px(g, [[12, 12], [12, 13], [13, 14]], 'b');
		return out(g);
	},
	decay_p_aura: () => { // a small figure inside a faint green haze ring with motes
		const g = mk();
		fill(g, Ering(7.5, 8, 7, 7, 0.62), 'bcc');
		fill(g, R(7, 5, 8, 6), 'efF');
		fill(g, R(6, 7, 9, 10), 'Xxx');
		fill(g, R(6, 11, 7, 12), 'Xxx'); fill(g, R(8, 11, 9, 12), 'Xxx');
		px(g, [[2, 3], [13, 4], [3, 12], [12, 13], [14, 9]], 'v');
		return out(g);
	},
	decay_p_aura2: () => { // a larger, denser ring of green-black, withered leaves falling
		const g = mk();
		fill(g, Ering(7.5, 7.5, 7.5, 7.5, 0.42), 'abc');
		px(g, [[4, 4], [10, 3], [11, 11], [3, 10]], 'x');
		fill(g, R(7, 5, 8, 6), 'efF');
		fill(g, R(6, 7, 9, 10), 'Xxx');
		px(g, [[6, 11], [9, 11]], 'x');
		leaf(g, 1, 1); leaf(g, 13, 2); leaf(g, 14, 11); leaf(g, 0, 13); leaf(g, 7, 13); leaf(g, 4, 3); leaf(g, 11, 12);
		return out(g);
	},
	decay_p_regen: () => { // a blackened heart with green veins
		const g = mk();
		fill(g, (x, y) => E(5.5, 5.5, 3.2, 3)(x, y) || E(10.5, 5.5, 3.2, 3)(x, y) || (y >= 6 && y <= 13 && Math.abs(x - 8) <= (13.5 - y) * 0.75), 'Xxx');
		px(g, [[4, 4], [5, 3]], 'F');
		line(g, 5, 4, 7, 8, 'a'); line(g, 10, 4, 9, 8, 'a'); line(g, 8, 8, 8, 11, 'a'); line(g, 7, 8, 5, 8, 'b');
		px(g, [[5, 4], [10, 4], [8, 11]], 'v');
		px(g, [[2, 1], [13, 1], [14, 8]], '+');
		return out(g);
	},
	decay_p_spread: () => { // three small rotting blobs linked by green tendrils
		const g = mk();
		line(g, 5, 9, 7, 6, 'a'); line(g, 10, 9, 9, 6, 'a'); line(g, 7, 12, 9, 12, 'a'); px(g, [[8, 7], [8, 11]], 'b');
		fill(g, E(4, 11, 3, 3), 'tuy'); fill(g, E(11.5, 11, 3, 3), 'tuy'); fill(g, E(8, 4, 2.8, 2.8), 'tuy');
		px(g, [[3, 10], [5, 12], [10, 10], [12, 12], [7, 3], [9, 5]], 'a'); px(g, [[4, 10], [11, 11], [8, 4]], 'v');
		px(g, [[1, 13], [14, 13]], 'c');
		px(g, [[1, 7], [14, 3]], '+');
		return out(g);
	},
	decay_p_accel: () => { // an hourglass with rotting sand, fast-running
		const g = mk();
		fill(g, R(3, 0, 12, 1), 'tuy'); fill(g, R(3, 14, 12, 15), 'tuy');
		const hw = (y) => Math.max(0.6, y <= 7 ? 4.6 - (y - 2) * 0.8 : (y - 8) * 0.8 + 0.6);
		const glass = (x, y) => y >= 2 && y <= 13 && Math.abs(x - 7.5) <= hw(y);
		fill(g, glass, 'wkK');
		fill(g, and(glass, R(0, 4, 15, 7)), 'abc');                                       // the sand above
		fill(g, and(glass, R(0, 11, 15, 13)), 'abc');                                    // the heap below
		px(g, [[7, 8], [8, 9], [7, 10]], 'v'); px(g, [[6, 12], [9, 12]], 'y');
		px(g, [[1, 5], [14, 9], [14, 4], [1, 11]], '+');
		return out(g);
	},
	decay_p_lasting: () => { // a clock ring with a long rot stain dripping slowly from it
		const g = mk();
		fill(g, Ering(7.5, 6, 6, 6, 0.55), 'wkK');
		fill(g, E(7.5, 6, 4, 4), 'tuy');
		px(g, [[7, 3], [7, 4], [7, 5], [7, 6], [8, 6], [9, 6], [10, 6]], 'k');
		px(g, [[7, 2], [7, 10], [2, 6], [13, 6]], 'd');
		fill(g, R(7, 12, 8, 13), 'abc'); px(g, [[7, 11], [8, 11]], 'b'); px(g, [[7, 14], [8, 14]], 'b'); px(g, [[7, 15]], 'v');
		px(g, [[3, 12], [3, 13]], 'b'); px(g, [[12, 12]], 'c'); px(g, [[12, 13]], 'a');
		return out(g);
	},
	decay_p_resist: () => { // a cracked bone shield with a green vein
		const g = mk();
		fill(g, (x, y) => y >= 1 && y <= 14 && Math.abs(x - 7.5) <= (y <= 8 ? 5.4 : 5.4 - (y - 8) * 0.9), 'wkK');
		px(g, [[3, 2], [12, 2]], 'd');
		px(g, [[9, 2], [8, 3], [9, 4], [8, 5], [7, 6], [8, 7], [7, 8], [7, 9], [6, 10]], 'h');
		px(g, [[9, 3], [9, 5], [8, 6], [8, 8], [8, 9], [7, 10], [7, 11]], 'a'); px(g, [[8, 6], [8, 9]], 'v');
		px(g, [[4, 4], [4, 5], [11, 5]], 'K');
		return out(g);
	},
	decay_p_power: () => { // a fist of exposed bone wreathed in green fire
		const g = mk();
		px(g, [[2, 5], [3, 4], [2, 7], [3, 8], [2, 10], [13, 5], [12, 4], [13, 8], [12, 9], [13, 11], [5, 1], [7, 0], [10, 1], [8, 1]], 'a');
		px(g, [[3, 5], [3, 7], [12, 6], [12, 10], [6, 1], [9, 0]], 'v'); px(g, [[1, 9], [14, 7], [4, 2], [11, 2]], 'b');
		fill(g, R(5, 4, 6, 6), 'kKd'); fill(g, R(7, 3, 8, 6), 'kKd'); fill(g, R(9, 4, 10, 6), 'kKd');
		fill(g, R(5, 7, 10, 11), 'kKd');
		fill(g, R(3, 8, 4, 10), 'kKd');
		px(g, [[5, 3], [8, 2], [10, 3]], 'w'); px(g, [[5, 7], [7, 7], [9, 7]], 'd'); px(g, [[6, 5], [8, 5]], 'K');
		fill(g, R(6, 12, 9, 14), 'KKd');
		return out(g);
	},
	decay_p_transform: () => { // the transformation face with a brighter green crown
		const g = mk();
		fill(g, and(Ering(7.5, 6, 7.5, 5.8, 0.55), R(0, 0, 15, 4)), 'vab');
		px(g, [[2, 1], [5, 0], [10, 0], [13, 1], [7, 0], [8, 0]], 'v');
		face(g, 9, 4.6, 5.6);
		px(g, [[1, 3], [14, 3]], '+');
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
