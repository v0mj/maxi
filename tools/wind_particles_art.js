// Hand-drawn particle sprites for the Wind path (plan docs/superpowers/plans/2026-12-03-wind-path.md, "Jade-Wind"). Four frames
// each: wind_wisp = a thin thread of air that curls up and frays away (drawn for additive blending: darker reads fainter),
// wind_leaf = a jade leaf tumbling in the wind (face, foreshortened, edge-on, underside), wind_puff = a soft ball of air that
// swells and thins (additive, follows the age), wind_ring = a ring of air that opens and thins (32x32, additive).
// Clean shading only: no speckle, no dither. Run inside Blockbench through the MCP eval_code (Blockbench.read this file):
// paints each grid into assets/maxi/textures/particle/<name>.png and returns an enlarged preview sheet as a data URL.
const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\particle\\';
const PAL = {
	// air, additive (bright -> faint)
	W: '#FFFFFF', w: '#D8FFF0', a: '#A8F0D8', s: '#5FB8A0', t: '#2A6A5A',
	// leaf: light edge, body, shade, midrib, outline, stem
	A: '#A8F0D8', b: '#3FCFA0', c: '#2AA882', m: '#1F7A63', o: '#124A3C', S: '#5A7A60',
};
const SPRITES = {
	wind_wisp_0: ['........', '........', '........', '.aww....', 'a...wa..', '.....wa.', '......a.', '........'],
	wind_wisp_1: ['........', '........', '..aww...', '.a...w..', '.a..wa..', '..aa..a.', '.......s', '........'],
	wind_wisp_2: ['........', '...sas..', '..s...a.', '.s..aa.a', '.s.s..a.', '..s..s..', '...ss...', '........'],
	wind_wisp_3: ['........', '...tt...', '..t...t.', '.t..t..t', '..t..t..', '...tt...', '........', '........'],
	wind_leaf_0: ['........', '.....AAb', '....Abmc', '...Abmco', '..Abmco.', '..Amco..', '..moo...', '.S......'],
	wind_leaf_1: ['........', '......Ab', '.....Amc', '....Amc.', '...Amco.', '...mco..', '..mo....', '.S......'],
	wind_leaf_2: ['........', '........', '.......A', '....AAbc', '.AAbbco.', 'Sbcoo...', '........', '........'],
	wind_leaf_3: ['........', 'bcb.....', 'cAcb....', 'ocAcb...', '.ocAcb..', '..ocAb..', '...ooA..', '......S.'],
	wind_puff_0: ['........', '........', '...ss...', '..saas..', '..saas..', '...ss...', '........', '........'],
	wind_puff_1: ['........', '...ss...', '..sawas.', '.sawWas.', '.saWwas.', '..sawas.', '...ss...', '........'],
	wind_puff_2: ['..tsst..', '.tsaast.', 'tsawwast', 'saw..was', 'saw..was', 'tsawwast', '.tsaast.', '..tsst..'],
	wind_puff_3: ['.tt..tt.', 't..ss..t', 't.s..s.t', '.s....s.', '.s....s.', 't.s..s.t', 't..ss..t', '.tt..tt.'],
};
// the ring frames are drawn, not typed: a 32 px circle of radius r, thickness th, bright in the middle of the band fading to
// both edges (cols runs centre -> edge; additive: darker reads fainter). 32 px so the ring stays fine when a particle is wide.
function ringFrame(r, th, cols) {
	const N = 32, g = Array.from({ length: N }, () => Array(N).fill('.'));
	for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
		const d = Math.hypot(x + 0.5 - N / 2, y + 0.5 - N / 2) - r;
		if (Math.abs(d) <= th) g[y][x] = cols[Math.min(cols.length - 1, Math.floor(Math.abs(d) / th * cols.length))];
	}
	return g.map(row => row.join(''));
}
SPRITES.wind_ring_0 = ringFrame(6, 1.8, 'wast');
SPRITES.wind_ring_1 = ringFrame(9.2, 1.7, 'wast');
SPRITES.wind_ring_2 = ringFrame(12, 1.5, 'ast');
SPRITES.wind_ring_3 = ringFrame(14.4, 1.2, 'st');

const names = Object.keys(SPRITES);
const problems = [];
const sheet = document.createElement('canvas'); sheet.width = 200 * 4; sheet.height = 200 * 4;
const sc = sheet.getContext('2d'); sc.fillStyle = '#20242a'; sc.fillRect(0, 0, sheet.width, sheet.height);
names.forEach((name, k) => {
	const rows = SPRITES[name], N = rows.length, S = Math.floor(192 / N);
	rows.forEach((row, y) => { if (row.length !== N) problems.push(`${name} row ${y}: ${row.length} px`); });
	const cv = document.createElement('canvas'); cv.width = N; cv.height = N;
	const ctx = cv.getContext('2d');
	const ox = (k % 4) * 200, oy = Math.floor(k / 4) * 200;
	rows.forEach((row, y) => [...row].forEach((ch, x) => {
		if (ch === '.') return;
		if (!PAL[ch]) { problems.push(`${name} row ${y}: unknown colour ${ch}`); return; }
		ctx.fillStyle = PAL[ch]; ctx.fillRect(x, y, 1, 1);
		sc.fillStyle = PAL[ch]; sc.fillRect(ox + x * S, oy + y * S, S, S);
	}));
	if (typeof WP_DRY === 'undefined' || !WP_DRY) Blockbench.writeFile(OUT + name + '.png', { content: cv.toDataURL(), savetype: 'image' });
});
if (problems.length) return { problems, preview: sheet.toDataURL() };
return sheet.toDataURL();
