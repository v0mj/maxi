// Hand-drawn 8x8 particle sprites for the Life path (docs/life-style.md, "spring-green light in old wood"). Four frames each:
// life_leaf = a small spring-green leaf tumbling (face, foreshortened, underside, edge-on; dark midrib, light edge),
// life_petal = a pale blossom petal turning (face, turned, edge-on, back), life_pollen = a soft sap mote that grows and fades
// (frames follow the age, drawn for additive blending), life_splinter = a bark splinter with a pale heartwood tip, rotating.
// Clean shading only: no speckle, no dither. Run inside Blockbench through the MCP eval_code (Blockbench.read this file):
// paints each grid into assets/maxi/textures/particle/<name>.png and returns an enlarged preview sheet as a data URL.
const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\particle\\';
const PAL = {
	// leaf: light edge, body, shade, midrib, outline; s = stem
	a: '#A6D45A', b: '#7DB040', c: '#58872E', m: '#3A5E1F', o: '#2A4418', s: '#6B5038',
	// petal: white-pink, pink, rose, base
	P: '#FFF4F8', p: '#F6D6E4', q: '#E3A9C4', r: '#B97A98',
	// pollen (additive: darker reads as fainter)
	W: '#F2FFE8', Y: '#C8FF9A', G: '#7DEB4A', g: '#3FAE3A',
	// splinter: bark light -> outline, heartwood tip
	B: '#8A6A4A', n: '#6B5038', N: '#4E3A28', d: '#33261A', h: '#C9A878',
};
const SPRITES = {
	life_leaf_0: ['........', '.....abb', '....abmc', '...abmco', '..abmco.', '..amco..', '..moo...', '.s......'],
	life_leaf_1: ['........', '......ab', '.....amc', '....amc.', '...amco.', '...mco..', '..mo....', '.s......'],
	life_leaf_2: ['........', 'bcb.....', 'cacb....', 'ocacb...', '.ocacb..', '..ocab..', '...ooa..', '......s.'],
	life_leaf_3: ['........', '........', '.......a', '....aabc', '.aabbco.', 'sbcoo...', '........', '........'],
	life_petal_0: ['........', '..PP.Pp.', '.PPPPPpq', '.PPPPppq', '..Pppqq.', '...pqq..', '....r...', '........'],
	life_petal_1: ['........', '...P.P..', '...PPPp.', '...PPpq.', '...Ppqq.', '....pq..', '....r...', '........'],
	life_petal_2: ['........', '........', '......Pp', '...PPppq', '.Ppqq...', '.r......', '........', '........'],
	life_petal_3: ['........', '...r....', '..pqq...', '.Ppqqq..', '.ppppqq.', '.ppppqq.', '..pp.qq.', '........'],
	life_pollen_0: ['........', '........', '...gg...', '..gYYg..', '..gYYg..', '...gg...', '........', '........'],
	life_pollen_1: ['........', '...gg...', '..gGGg..', '.gGWYGg.', '.gGYYGg.', '..gGGg..', '...gg...', '........'],
	life_pollen_2: ['...gg...', '..gGGg..', '.gGYYGg.', 'gGYWWYGg', 'gGYWWYGg', '.gGYYGg.', '..gGGg..', '...gg...'],
	life_pollen_3: ['........', '........', '...gg...', '..gGGg..', '..gGGg..', '...gg...', '........', '........'],
	life_splinter_0: ['........', '......hh', '.....Bhn', '....BnN.', '...BnN..', '..BnN...', '.BNd....', '.d......'],
	life_splinter_1: ['........', '........', '........', '.BBnnnhh', '.nNNNNh.', '..dddd..', '........', '........'],
	life_splinter_2: ['........', '.nB.....', '.dnB....', '..dnB...', '...dnB..', '....dnh.', '.....dhh', '......h.'],
	life_splinter_3: ['........', '....h...', '...hhd..', '...BnN..', '...BnN..', '..BnNd..', '..BNd...', '...d....'],
};
const names = Object.keys(SPRITES);
const problems = [];
const sheet = document.createElement('canvas'); sheet.width = 96 * 4; sheet.height = 96 * 4;
const sc = sheet.getContext('2d'); sc.fillStyle = '#20242a'; sc.fillRect(0, 0, sheet.width, sheet.height);
names.forEach((name, k) => {
	const rows = SPRITES[name];
	if (rows.length !== 8) problems.push(`${name}: ${rows.length} rows`);
	const cv = document.createElement('canvas'); cv.width = 8; cv.height = 8;
	const ctx = cv.getContext('2d');
	const ox = (k % 4) * 96, oy = Math.floor(k / 4) * 96;
	rows.forEach((row, y) => {
		if (row.length !== 8) problems.push(`${name} row ${y}: ${row.length} px`);
		[...row].forEach((ch, x) => {
			if (ch === '.') return;
			if (!PAL[ch]) { problems.push(`${name} row ${y}: unknown colour ${ch}`); return; }
			ctx.fillStyle = PAL[ch]; ctx.fillRect(x, y, 1, 1);
			sc.fillStyle = PAL[ch]; sc.fillRect(ox + x * 12, oy + y * 12, 12, 12);
		});
	});
	Blockbench.writeFile(OUT + name + '.png', { content: cv.toDataURL(), savetype: 'image' });
});
if (problems.length) return { problems, preview: sheet.toDataURL() };
return sheet.toDataURL();
