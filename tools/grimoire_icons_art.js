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
	grimoire_water: book({
		pal: { O: '#08142a', h: '#7cc2f6', l: '#4a92da', m: '#2c66ac', d: '#1d4884', k: '#12315e', f: '#dcf6ff',
			w: '#ffffff', P: '#f6eef6', e: '#c4b4d6', S: '#d4e2ee', s: '#8aa2ba', p: '#e4ecf0', q: '#a8bccc' },
		spine: 'sSssSssSssSs',
		face: ['Sllllllls', 'lmmsSsmmd', 'lmSPwPsmd', 'lmSPPesmd', 'lmmsesmmd', 'mmmmmmmmd', 'mmmmmfffd', 'mmmmfhhhf', 'mmmfhmmdh', 'fffhmfhdh', 'hhhhhhhhd', 'skkkkkkks'],
		edge: 'dddddddddddk',
		page: PAGES,
		over: [[12, 0, 'f'], [13, 0, 'h'], [13, 1, 'f'], [14, 1, 'O'], [14, 2, 'O'],
			[14, 6, 's'], [15, 6, 'O'], [14, 7, 'P'], [15, 7, 'e'], [14, 8, 's'], [15, 8, 'O'],
			[5, 14, 'h'], [5, 15, 'O'], [6, 15, 'O'], [4, 15, 'O'], [10, 14, 'h'], [10, 15, 'O']],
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
	// rotting leather with holes, sickly mould, mushrooms growing from the top, ooze dripping, stained pages
	grimoire_decay: book({
		pal: { O: '#12140a', h: '#6c6c4a', l: '#58583a', m: '#46462e', d: '#363622', k: '#26261a', x: '#0a0a06',
			g: '#8db83a', G: '#5a7a20', s: '#cde674', M: '#9a5a36', N: '#c8784a', P: '#e4d2b0', o: '#a8d850',
			p: '#cfc4a0', q: '#9c9070', r: '#7a7048' },
		spine: 'kGkkdkGkkdkk',
		face: ['hhlhhhlhh', 'lkxmmmmmd', 'lxxdmmmmd', 'lmdmmGGmd', 'lmmmGgsGd', 'lmmGgsgGd', 'lmmGggGmd', 'lmmmGGmmd', 'lGmmmmmkd', 'GsGmmmkxd', 'lGmmmmdxk', 'kkdkkkdkk'],
		edge: 'dddddGdddddk',
		page: 'pqrprqprqrp',
		over: [[3, 0, 'M'], [4, 0, 'N'], [5, 0, 'N'], [6, 0, 'M'], [2, 0, 'O'], [7, 0, 'O'], [4, 1, 'M'], [5, 1, 'P'],
			[10, 1, 'N'], [10, 0, 'O'], [11, 1, '.'], [12, 1, '.'], [12, 2, 'O'], [13, 2, '.'], [11, 2, 'G'],
			[5, 14, 'o'], [5, 15, 'G'], [10, 14, 'g'], [13, 9, 'x']],
	}),
	// deep indigo cover with a cyan resonance emblem (concentric rings round a violet core) and a waveform under it,
	// a tuning fork rising from the top, sound arcs leaving the page side
	grimoire_sound: book({
		pal: { O: '#0b0820', h: '#4a3cb0', l: '#3a2c9c', m: '#2a1f78', d: '#1e1660', k: '#130e44',
			c: '#5ce8ff', C: '#2fb0d8', w: '#e8f6ff', v: '#9a6cff', V: '#6a44c8', p: '#e4ecf8', q: '#a8b4d0' },
		spine: 'VddcddcddcdV',
		face: ['vhhhhhhhv', 'lmmmmmmmd', 'lmmCcCmmd', 'lmCmmmCmd', 'lCmmcmmCd', 'lcmcwcmcd', 'lCmmcmmCd', 'lmCmmmCmd', 'lmmCcCmmd', 'lmcmmmcmd', 'lcmcmcmcd', 'vkkkkkkkv'],
		edge: 'dddddddddddk',
		page: 'pqpqpqpqpqp',
		over: [[7, 7, 'v'], [6, 0, 'c'], [8, 0, 'c'], [5, 0, 'O'], [9, 0, 'O'], [7, 0, 'O'], [6, 1, 'C'], [7, 1, 'w'], [8, 1, 'C'],
			[15, 6, 'c'], [15, 7, 'C'], [15, 8, 'c'], [15, 5, 'O'], [15, 9, 'O']],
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
c.width = 5 * T; c.height = 2 * T + 60;
const ctx = c.getContext('2d');
ctx.fillStyle = '#3c3c3c'; ctx.fillRect(0, 0, c.width, c.height);
ids.forEach((id, i) => draw(ctx, BOOKS[id], (i % 5) * T + 8, Math.floor(i / 5) * T + 8, S));
ctx.fillStyle = '#8b8b8b'; ctx.fillRect(0, 2 * T, c.width, 60);
ids.forEach((id, i) => draw(ctx, BOOKS[id], 10 + i * 44, 2 * T + 14, 2));
return c.toDataURL('image/png');
