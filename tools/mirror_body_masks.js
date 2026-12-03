// The Mirror path's chrome body (plan docs/superpowers/plans/2026-12-03-mirror-path.md, "The chrome body"): four masks on the
// 64x64 player-skin layout, opaque white where the skin has turned to liquid chrome. Tier 1 fingertips, 2 hands and forearms,
// 3 whole arms, shoulders and a seam up the right side of the neck, 4 adds the right half of the face (the eye included).
// The edge is never straight: it wanders column by column, and a few beads sit just above it, as if the metal is still
// creeping up. Arms are masked by rows, so the same mask fits wide and slim arms.
// Run inside Blockbench (MCP eval_code reads this file): writes textures/entity/mirror_body_t1..t4.png and returns a preview.
const DIR = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\entity\\';
function rng(seed) { let s = seed; return () => (s = (s * 16807) % 2147483647) / 2147483647; }

/** Rows of an arm's side faces: y0 = shoulder row, 12 rows down to the hand. depth = rows of chrome from the hand up. */
function arm(set, x0, y0, depth, r, top, bottom) {
	if (depth <= 0) return;
	for (let x = x0; x < x0 + 16; x++) {
		const wob = Math.round(Math.sin(x * 1.7 + y0) * 0.9 + (r() - 0.5) * 1.4);
		const d = Math.max(1, Math.min(12, depth + wob));
		for (let y = y0 + 12 - d; y < y0 + 12; y++) set(x, y);
		// a bead or two just above the edge
		if (d < 12 && r() < 0.18) set(x, y0 + 12 - d - 2);
	}
	for (let y = 0; y < 4; y++) for (let x = 0; x < 4; x++) set(bottom[0] + x, bottom[1] + y);   // the hand's underside
	if (depth >= 12) for (let y = 0; y < 4; y++) for (let x = 0; x < 4; x++) set(top[0] + x, top[1] + y); // the shoulder top
}

function tier(t) {
	const on = new Set(), set = (x, y) => on.add(x + ',' + y), r = rng(17 + t * 31);
	const depth = [0, 2, 7, 12, 12][t];
	arm(set, 40, 20, depth, r, [44, 16], [48, 16]);   // right arm
	arm(set, 32, 52, depth, r, [36, 48], [40, 48]);   // left arm
	if (t >= 3) {
		// shoulders: the outer corners of the body's front and back, spreading in a ragged curve
		for (const [bx, dir] of [[20, 1], [27, -1], [32, 1], [39, -1]]) {
			for (let i = 0; i < 4; i++) { const h = 3 - i + Math.round(r() * 1.2); for (let y = 20; y < 20 + h; y++) set(bx + dir * i, y); }
		}
		// the seam up the right side of the neck: body front top, then the head's right side face, bottom rows
		set(21, 20); set(21, 21); set(22, 20);
		for (let x = 2; x < 7; x++) { const h = 1 + Math.round(r() * 2); for (let y = 16 - h; y < 16; y++) set(x, y); }
		set(4, 12); set(3, 13);
	}
	if (t >= 4) {
		// the right half of the face (skin x 8..11 of the front 8..15) with a wandering edge, the eye included
		for (let y = 8; y < 16; y++) { const w = 4 + Math.round(Math.sin(y * 1.3) * 0.8 + (r() - 0.5)); for (let x = 8; x < 8 + w; x++) set(x, y); }
		set(13, 9); set(12, 14);
		for (let y = 8; y < 16; y++) for (let x = 0; x < 8; x++) set(x, y);           // the right side of the head
		for (let y = 0; y < 8; y++) { const w = 3 + Math.round(r() * 2); for (let x = 8; x < 8 + w; x++) set(x, y); } // top, right half
		for (let y = 0; y < 8; y++) { const w = 3 + Math.round(r() * 2); for (let x = 16; x < 16 + w; x++) set(x, y); } // bottom, right half
		for (let y = 8; y < 16; y++) { const w = 3 + Math.round(r() * 2); for (let x = 32 - w; x < 32; x++) set(x, y); } // back, right half
	}
	return on;
}

const out = {}, cvs = [];
for (let t = 1; t <= 4; t++) {
	const on = tier(t), c = document.createElement('canvas');
	c.width = c.height = 64;
	const ctx = c.getContext('2d');
	ctx.fillStyle = '#ffffff';
	for (const k of on) { const [x, y] = k.split(',').map(Number); ctx.fillRect(x, y, 1, 1); }
	if (typeof PREVIEW_ONLY === 'undefined') Blockbench.writeFile(DIR + 'mirror_body_t' + t + '.png', { content: c.toDataURL('image/png'), savetype: 'image' });
	out['t' + t] = on.size;
	cvs.push(c);
}
// preview: each mask (white) over the skin's used regions (dark grey), 4x
const S = 4, sheet = document.createElement('canvas');
sheet.width = 4 * (64 * S + 8); sheet.height = 64 * S;
const sc = sheet.getContext('2d');
sc.fillStyle = '#1b1e26'; sc.fillRect(0, 0, sheet.width, sheet.height);
const used = [[8, 0, 16, 8], [0, 8, 32, 8], [4, 16, 8, 4], [0, 20, 16, 12], [20, 16, 16, 4], [16, 20, 24, 12], [44, 16, 8, 4], [40, 20, 16, 12], [20, 48, 8, 4], [16, 52, 16, 12], [36, 48, 8, 4], [32, 52, 16, 12]];
cvs.forEach((c, i) => {
	const ox = i * (64 * S + 8);
	sc.fillStyle = '#4a505a';
	for (const [x, y, w, h] of used) sc.fillRect(ox + x * S, y * S, w * S, h * S);
	sc.imageSmoothingEnabled = false;
	sc.drawImage(c, ox, 0, 64 * S, 64 * S);
});
return { __image: sheet.toDataURL('image/png'), out };
