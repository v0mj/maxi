// Hand-drawn 16x16 grimoire icons: one closed book per path, each with its own cover, ornaments and silhouette, plus the
// blank grimoire. Run inside Blockbench (MCP eval_code reads this file): GRIM_MODE 'preview' returns an enlarged sheet,
// 'write' writes assets/maxi/textures/item/<id>.png.
//
// Every book shares only its frame: left spine (x2), a 9x12 cover (x3..11, y2..13), the cover's right edge (x12) and the
// page block seen from the side (x13), outlined. Everything else - cover, spine, pages, corners and what breaks out of the
// outline (crystals, straps, leaves, rays, mushrooms...) - is drawn per book.

const DIR = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\item\\';

function book(o) {
	const g = Array.from({ length: 16 }, () => Array(16).fill('.'));
	for (let x = 2; x <= 12; x++) g[1][x] = 'O';
	for (let y = 2; y <= 13; y++) {
		g[y][1] = 'O';
		g[y][2] = o.spine[y - 2];
		for (let i = 0; i < 9; i++) g[y][3 + i] = o.face[y - 2][i];
		g[y][12] = o.edge[y - 2];
	}
	g[2][13] = 'O';
	for (let y = 3; y <= 13; y++) { g[y][13] = o.page[y - 3]; g[y][14] = 'O'; }
	for (let x = 2; x <= 14; x++) g[14][x] = 'O';
	for (const [x, y, c] of o.over || []) g[y][x] = c;
	return { rows: g.map(r => r.join('')), pal: o.pal, check: o };
}
const PAGES = 'pqpqpqpqpqp';

const BOOKS = {
	// stone slab, an amber crystal bursting through a crack, an emerald, bronze-banded spine, chipped corners
	grimoire_earth: book({
		pal: { O: '#1d1914', h: '#bdb5a6', l: '#988f82', m: '#766e63', d: '#575047', k: '#3b352e', c: '#211c17',
			A: '#ffe7a0', a: '#f2a93b', b: '#a35d12', E: '#8cf5bc', e: '#2b9e60', r: '#4a3a2e', B: '#c08a48', p: '#ece0c2', q: '#c2b38f' },
		spine: 'rBrrrBBrrrBr',
		face: ['hhhAabhhh', 'hlmAabclm', 'lmcaabcmm', 'lmmcbcmmm', 'lmmmcmmmm', 'lmmmmcmEm', 'lmmmmcEEe', 'lmmmcmmem', 'lmmcmmmmd', 'lmcmmmmdd', 'lcmmmdddd', 'dkkkkkkkk'],
		edge: 'dkkkkkkkkkkk',
		page: PAGES,
		over: [[7, 0, 'A'], [6, 0, 'O'], [8, 0, 'O'], [6, 1, 'A'], [7, 1, 'a'], [8, 1, 'b'],
			[12, 1, '.'], [12, 2, 'O'], [13, 2, '.'], [1, 13, '.'], [2, 13, 'O'], [2, 14, '.'],
			[1, 9, 'a'], [0, 9, 'O'], [1, 10, 'b']],
	}),
	// crimson leather with gold corner caps, a ruby drop in a gold bezel, veins, a strap with a buckle, a dripping drop
	grimoire_blood: book({
		pal: { O: '#1c0508', h: '#d8404c', l: '#b0202e', m: '#861522', d: '#5c0c16', k: '#3c0610', v: '#4a0812',
			g: '#f2c84a', G: '#a8741a', y: '#fff2a8', R: '#ff6a74', r: '#d0142c', x: '#700a18', w: '#ffe0e4',
			t: '#2a0a0e', T: '#4a161c', p: '#efe0c4', q: '#bfa888' },
		spine: 'kgkkkgkkkgkk',
		face: ['yghhhhhgy', 'gvllllvlG', 'llvlllvmd', 'lmmvgvmmd', 'lmmgRgmmd', 'lmgRrxgmd', 'lvgwrxgvd', 'lmgrrxGmd', 'lmmGxGmmd', 'lmvmGmvmd', 'gmvmmmvdG', 'yGddddkGG'],
		edge: 'dddddddddddk',
		page: PAGES,
		over: [[2, 1, '.'], [1, 2, '.'], [2, 2, 'O'],
			[12, 7, 'T'], [13, 7, 'T'], [14, 7, 'y'], [15, 7, 'O'], [12, 8, 't'], [13, 8, 't'], [14, 8, 'G'], [15, 8, 'O'],
			[6, 14, 'r'], [6, 15, 'x'], [9, 14, 'x']],
	}),
	// black-violet aged cover, a bone skull with soul-fire eyes, corner bones, soul runes, torn bottom edge
	grimoire_necro: book({
		pal: { O: '#0e0b12', h: '#4a4458', l: '#3a3342', m: '#2a2530', d: '#1d1a22', k: '#121016',
			B: '#efe6cc', b: '#c9bc98', n: '#8a7f64', S: '#b0fff4', s: '#3ce0c8', t: '#168a7a', p: '#d8d2bc', q: '#9e9682' },
		spine: 'bmmmbmmmbmmm',
		face: ['Bhhhhhhhb', 'hbmmmmmbl', 'lmbBBBbml', 'lbBBBBBnl', 'lbStBStnd', 'lbBBnBBnd', 'lmbBnBnmd', 'lmnBnBnmd', 'lmmnnnmmd', 'lbmmmmmbd', 'bmmtstmmb', 'bdddtdddb'],
		edge: 'dddddddddddd',
		page: 'pqpqqpqpqqp',
		over: [[4, 14, '.'], [4, 13, 'O'], [9, 14, '.'], [10, 14, '.'], [9, 13, 'O'], [10, 13, 'O'], [13, 12, 'O'], [13, 13, '.'], [14, 13, '.']],
	}),
	// deep blue cover with foam-crested waves, a pearl in a silver setting, a shell clasp, a wave curling off the top
	// dark leather with brass corners and a brass-ringed round flask of pink potion on the cover, a stoppered vial
	// hanging from the spine, a drip of potion running down the page side
	grimoire_alchemy: book({
		pal: { O: '#140c0a', h: '#7a4a32', l: '#5e3a28', m: '#48291c', d: '#341d14', k: '#22120c',
			b: '#e0b05a', B: '#a87a2e', g: '#dff0f2', G: '#a8c4cc', p: '#e060b0', P: '#ff9ad6', W: '#ffffff', c: '#9a6a40',
			q: '#ece0c2', r: '#c2b38f' },
		spine: 'bmmBmmBmmBmb',
		face: ['bhhhhhhhb', 'lmmmcmmmd', 'lmmmgmmmd', 'lmmGgGmmd', 'lmGgWgGmd', 'lmGPPpGmd', 'lmGpppGmd', 'lmmGpGmmd', 'lmmmbmmmd', 'lmmmmmmmd', 'lmmmmmmmd', 'bkkkkkkkb'],
		edge: 'dddddddddddk',
		page: 'qrqrqrqrqrq',
		over: [[1, 6, 'B'], [0, 6, 'O'], [1, 7, 'g'], [0, 7, 'O'], [1, 8, 'p'], [0, 8, 'O'], [1, 9, 'O'],
			[13, 9, 'p'], [13, 10, 'P'], [13, 11, 'p']],
	}),
	// wooden plank cover, a vine winding up with leaves, a pink blossom, leaves breaking out of the corners
	grimoire_nature: book({
		pal: { O: '#1a1208', h: '#c48e56', l: '#a4703e', m: '#87562a', d: '#68401e', k: '#4a2c12',
			v: '#2f7d32', V: '#4caf50', L: '#9be86a', F: '#ffa8d0', f: '#e0609c', Y: '#ffe060', p: '#ece0c2', q: '#c2b38f' },
		spine: 'kdkdVvkdkdkd',
		face: ['hhlhhhlhv', 'lmdlmmdVL', 'lmdlmmvLm', 'lmdlmvmdm', 'lmdlvLmdm', 'lmdvmfFfm', 'lmLvmFYFm', 'lmvdmfFfm', 'lvLdmmmdm', 'lvmdmmmdm', 'vLmdmmmdk', 'vkkkkkkkk'],
		edge: 'Ldddddddddkk',
		page: PAGES,
		over: [[11, 0, 'L'], [12, 0, 'V'], [12, 1, 'v'], [13, 1, 'L'], [13, 2, 'V'],
			[2, 14, 'v'], [1, 14, 'L'], [1, 15, 'V'], [2, 13, 'L'], [0, 6, 'L'], [1, 6, 'V'], [0, 5, 'V']],
	}),
	// midnight cover, a gold clock dial with hands and gear teeth, gold corners, a cog breaking out, a hanging chain
	grimoire_time: book({
		pal: { O: '#0a0a14', h: '#3a3a64', l: '#2a2a4c', m: '#1e1e38', d: '#15152a', k: '#0d0d1c',
			g: '#f0c040', G: '#a8741a', y: '#fff0a0', c: '#ece4cc', C: '#b8ac88', n: '#3a2a10', p: '#ece0c2', q: '#c2b38f' },
		spine: 'GdddGgGdddGd',
		face: ['yghhGhhgy', 'glmGgGmlg', 'lmGgggGmd', 'lGccnccGd', 'lgccnccgd', 'GgccynCgG', 'lgcccCCgd', 'lGcCCCCGd', 'lmGgggGmd', 'lmmGgGmmd', 'gmmmGmmmg', 'yGdddddGy'],
		edge: 'dddddddddddk',
		page: PAGES,
		over: [[12, 0, 'G'], [13, 0, 'O'], [11, 0, 'O'], [12, 1, 'g'], [13, 1, 'G'], [14, 1, 'O'], [13, 2, 'g'], [14, 2, 'O'],
			[7, 14, 'g'], [7, 15, 'G'], [6, 15, 'O'], [8, 15, 'O']],
	}),
	// ivory cover with gold filigree corners, a radiant star whose rays reach past the book, gilded page edges
	grimoire_light: book({
		pal: { O: '#4a3410', w: '#ffffff', i: '#fffaf0', I: '#f4ead0', j: '#e0d2a8', J: '#c4b282',
			g: '#f6c83a', G: '#c08a1a', y: '#fff3a8', Y: '#fffbe0', p: '#fff3a8', q: '#f6c83a' },
		spine: 'GgjjGgjjGgjj',
		face: ['ygiiyiigy', 'giIIyIIjg', 'iIIIgIIIj', 'iIyIgIyIj', 'iIIgygIIj', 'yygywygyy', 'iIIgygIIj', 'iIyIgIyIj', 'iIIIgIIIj', 'jIIIyIIjJ', 'gjjjjjjjg', 'yGJJJJJGy'],
		edge: 'jjjjjjjjjjjJ',
		page: PAGES,
		over: [[7, 0, 'y'], [6, 0, 'O'], [8, 0, 'O'], [7, 1, 'w'],
			[1, 7, 'y'], [0, 7, 'g'], [14, 7, 'y'], [15, 7, 'g'],
			[1, 1, 'g'], [1, 14, 'g']],
	}),
	// dark leather crossed by ribs on a sternum, a vertebra spine whose knobs stick out, a bone clasp
	grimoire_bone: book({
		pal: { O: '#120c08', h: '#5e4838', l: '#4a372a', m: '#382a1f', d: '#2a1e15', k: '#1c130c',
			B: '#f4ecd6', b: '#d6caa8', n: '#9a8c6a', N: '#6a5e44', p: '#e8dcc0', q: '#b8a888' },
		spine: 'BnBBnBBnBBnB',
		face: ['hhhhbhhhh', 'lmmmBmmmd', 'nbBBBBBbn', 'Nmmmbmmmn', 'nbBBBBBbn', 'Nmmmbmmmn', 'nbBBBBBbn', 'Nmmmbmmmn', 'lmmmbmmmd', 'lmmbBbmmd', 'lmmmnmmmd', 'kkkkkkkkk'],
		edge: 'dddddddddddk',
		page: PAGES,
		over: [[0, 3, 'b'], [0, 6, 'b'], [0, 9, 'b'], [0, 12, 'b'], [1, 3, 'B'], [1, 6, 'B'], [1, 9, 'B'], [1, 12, 'B'],
			[2, 0, 'b'], [2, 1, 'B'], [2, 15, 'n'], [2, 14, 'b'],
			[13, 7, 'b'], [14, 7, 'B'], [15, 7, 'n'], [15, 6, 'O'], [15, 8, 'O']],
	}),
	// charcoal coat-cloth, the spirit's pale oval mask with two dark eyes, a thin gold crack running through the whole cover
	// and out past the top and bottom, gold-banded spine, a few ash flakes drifting off the spine
	grimoire_fate: book({
		pal: { O: '#0c0c10', h: '#4a4a52', l: '#34343c', m: '#2a2a31', d: '#202026', k: '#141418',
			B: '#e8e4da', b: '#b8b2a4', g: '#d9b45a', G: '#8a6a2a', y: '#f4dc8a', p: '#d8d2c4', q: '#a8a294' },
		spine: 'kgkkdkkgkkdk',
		face: ['hhhhhhhhh', 'lmmmmgmmd', 'lmmbBbmmd', 'lmbBBgbmd', 'lmBBgBBmd', 'lmBkgkBmd', 'lmBBBgBmd', 'lmbBgBbmd', 'lmmbgbmmd', 'lmmmgmmmd', 'lGmmmgmGd', 'kkkkkgkkk'],
		edge: 'dddddddddddk',
		page: 'pqpqpgpqpqp',
		over: [[8, 1, 'g'], [8, 0, 'y'], [7, 0, 'O'], [9, 0, 'O'], [8, 14, 'g'], [8, 15, 'y'], [0, 8, 'h'], [0, 11, 'l'], [1, 15, 'h']],
	}),
	// liquid chrome: a dark steel cover with a bright edge, an oval mirror in the middle (sky, white glint, the dark horizon
	// band, the ground below) in a cyan rim, a steel spine with a cyan bead, and two drops of metal running off the bottom edge
	grimoire_mirror: book({
		pal: { O: '#0b0d12', h: '#f4f7fb', l: '#c9ced6', m: '#8d949f', d: '#565c67', k: '#30353e', w: '#ffffff', c: '#8fe3ff', C: '#3fb4e0',
			p: '#e6e9ee', q: '#b4bac4' },
		spine: 'lddmdkdmddcd',
		face: ['lllllllll', 'ldddddddk', 'dddCCCddk', 'ddChwhCdk', 'dChhhhhCk', 'dClllllCk', 'dCkkkkkCk', 'dCmmmmmCk', 'ddCllmCdk', 'dddCCCddk', 'dmdddddmk', 'kkkkkkkkk'],
		edge: 'lddddddddddk',
		page: 'pqpqpcpqpqp',
		over: [[5, 14, 'l'], [5, 15, 'm'], [9, 14, 'l'], [9, 15, 'O'], [0, 5, 'c'], [11, 0, 'w'], [12, 0, 'O'], [10, 0, 'O'], [11, 1, 'c']],
	}),
	// the blank grimoire: violet leather, silver corners, a dull amethyst that has not chosen yet, a locked clasp
	grimoire: book({
		pal: { O: '#140a1e', h: '#8a5ac4', l: '#6a3aa0', m: '#52288a', d: '#3a1a68', k: '#240f46',
			S: '#e8ecf4', s: '#9aa0b4', a: '#b88ae0', A: '#e6d4ff', D: '#6a40a0', p: '#ece0c2', q: '#c2b38f' },
		spine: 'sddsddsddsdd',
		face: ['SShhhhhSS', 'Slllllllk', 'lmmmmmmmd', 'lmmmDmmmd', 'lmmDaDmmd', 'lmDaAaDmd', 'lmmDaDmmd', 'lmmmDmmmd', 'lmmmmmmmd', 'lmmmmmmmd', 'smmmmmmms', 'SSdddddSS'],
		edge: 'Sddddddddddk',
		page: PAGES,
		over: [[12, 6, 's'], [13, 6, 'S'], [14, 6, 'S'], [15, 6, 'O'], [12, 7, 's'], [13, 7, 's'], [14, 7, 'O'], [15, 7, 's'],
			[12, 8, 's'], [13, 8, 'S'], [14, 8, 'S'], [15, 8, 'O']],
	}),
};

// wind: pale jade-white leather, a jade spiral of wind on the cover running out into a gust along the bottom, air streaks
// breaking out of the page side, a white feather hanging from the spine
BOOKS.grimoire_wind = book({
	pal: { O: '#0c2420', W: '#ffffff', h: '#e6fff6', l: '#bfefdf', m: '#8fd9c2', d: '#5fb8a0', k: '#3a8a75',
		J: '#3fcfa0', j: '#1f7a63', s: '#2aa882', f: '#f2fffa', F: '#bfd8d0', p: '#ece0c2', q: '#c2b38f' },
	spine: 'sddsddsddsdd',
	face: ['Whhhhhhhh', 'hllllllld', 'hlljJJlld', 'hljllljld', 'hlJljlJld', 'hlJlJjJld', 'hljlllJld', 'hlljJJjld', 'hllllllld', 'hjJJllmmd', 'hmmmjJJmd', 'dkkkkkkkk'],
	edge: 'dddddddddddk',
	page: PAGES,
	over: [[12, 4, 'W'], [13, 4, 'W'], [14, 4, 'f'], [15, 4, 'O'], [12, 6, 'f'], [13, 6, 'l'], [14, 6, 'O'],
		[1, 7, 'f'], [0, 7, 'O'], [1, 8, 'F'], [0, 8, 'O'], [1, 9, 'O']],
});

const problems = [];
for (const [id, b] of Object.entries(BOOKS)) {
	const o = b.check;
	if (o.face.length !== 12) problems.push(`${id}: ${o.face.length} face rows`);
	o.face.forEach((r, i) => { if (r.length !== 9) problems.push(`${id} face ${i}: ${r.length}`); });
	if (o.spine.length !== 12) problems.push(`${id} spine ${o.spine.length}`);
	if (o.edge.length !== 12) problems.push(`${id} edge ${o.edge.length}`);
	if (o.page.length !== 11) problems.push(`${id} page ${o.page.length}`);
	b.rows.forEach((row, y) => [...row].forEach((ch, x) => { if (ch !== '.' && !b.pal[ch]) problems.push(`${id} ${x},${y}: no colour ${ch}`); }));
}

function draw(ctx, b, ox, oy, s) {
	b.rows.forEach((row, y) => [...row].forEach((ch, x) => {
		if (ch === '.') return;
		ctx.fillStyle = b.pal[ch];
		ctx.fillRect(ox + x * s, oy + y * s, s, s);
	}));
}

const mode = typeof GRIM_MODE === 'undefined' ? 'preview' : GRIM_MODE;
if (problems.length) return { problems };
if (mode === 'write') {
	const written = [];
	for (const [id, b] of Object.entries(BOOKS)) {
		const c = document.createElement('canvas');
		c.width = c.height = 16;
		draw(c.getContext('2d'), b, 0, 0, 1);
		Blockbench.writeFile(DIR + id + '.png', { content: c.toDataURL('image/png'), savetype: 'image' });
		written.push(id);
	}
	return { written };
}
// preview: big tiles (12x) on a dark slot colour, and a strip at inventory size (2x) on the slot grey
const ids = Object.keys(BOOKS), S = 12, T = 16 * S + 16;
const c = document.createElement('canvas');
c.width = 5 * T; c.height = 3 * T + 60;
const ctx = c.getContext('2d');
ctx.fillStyle = '#3c3c3c'; ctx.fillRect(0, 0, c.width, c.height);
ids.forEach((id, i) => draw(ctx, BOOKS[id], (i % 5) * T + 8, Math.floor(i / 5) * T + 8, S));
ctx.fillStyle = '#8b8b8b'; ctx.fillRect(0, 3 * T, c.width, 60);
ids.forEach((id, i) => draw(ctx, BOOKS[id], 10 + i * 44, 3 * T + 14, 2));
return c.toDataURL('image/png');
