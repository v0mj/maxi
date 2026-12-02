// Crimson curse cracks for the Decay stages II-IV (docs/decay-style.md): 64x64 emissive masks in normalised texture space,
// so they land on any creature's skin (client DecayLayer draws the creature's own model again with the mask through
// maxi:decay/corruption). Branching cracks, more and longer per stage; crimson core, darker edge. Run inside Blockbench
// (MCP eval_code, Blockbench.read this file): writes textures/entity/decay_cracks_2..4.png, returns a preview sheet.
const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\entity\\';
let seed = 17;
function rng() { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296; }
const sheet = document.createElement('canvas'); sheet.width = 64 * 4 * 3; sheet.height = 64 * 4;
const sc = sheet.getContext('2d'); sc.fillStyle = '#2A2222'; sc.fillRect(0, 0, sheet.width, sheet.height);
const COUNT = { 2: 16, 3: 28, 4: 44 }, LEN = { 2: [8, 14], 3: [10, 20], 4: [12, 26] };
for (const s of [2, 3, 4]) {
	seed = 17 + s; // stage 3 grows out of stage 2's cracks: same starts, longer, more
	const cv = document.createElement('canvas'); cv.width = 64; cv.height = 64;
	const ctx = cv.getContext('2d');
	const dot = (x, y, col) => { if (x < 0 || y < 0 || x > 63 || y > 63) return; ctx.fillStyle = col; ctx.fillRect(x, y, 1, 1); };
	function crack(x, y, dx, dy, len, depth) {
		for (let k = 0; k < len; k++) {
			dot(x, y, k < len * 0.6 ? '#FF5A3C' : '#C21E1E');
			// a crack runs mostly straight and jogs sideways by a pixel now and then (jagged, never a squiggle)
			x += dx; y += dy;
			if (rng() < 0.3) { const side = rng() < 0.5 ? 1 : -1; x += dy * side; y += dx * side; }
			if (depth < 2 && rng() < 0.08) crack(x, y, rng() < 0.5 ? dy : -dy, rng() < 0.5 ? dx : -dx, Math.floor(len * 0.45), depth + 1);
		}
		dot(x, y, '#6E0E10');
	}
	for (let k = 0; k < COUNT[s]; k++) {
		const dirs = [[1, 0], [-1, 0], [0, 1], [0, -1]], d = dirs[Math.floor(rng() * 4)];
		// start on the upper half: most creature skins (64x32 layouts, zombies, husks) only use it
		crack(Math.floor(rng() * 64), Math.floor(rng() * 32), d[0], d[1], LEN[s][0] + Math.floor(rng() * (LEN[s][1] - LEN[s][0])), 0);
	}
	Blockbench.writeFile(OUT + 'decay_cracks_' + s + '.png', { content: cv.toDataURL(), savetype: 'image' });
	sc.imageSmoothingEnabled = false;
	sc.drawImage(cv, (s - 2) * 256, 0, 256, 256);
}
return sheet.toDataURL();
