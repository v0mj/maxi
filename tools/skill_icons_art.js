// Hand-drawn 16x16 skill icons for the Light and Life paths, as pixel grids (one character per pixel, '.' = clear).
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read): it copies each grid pixel for pixel into
// a PNG under assets/maxi/textures/gui/skill/. Edit a grid here (or the PNG in Blockbench/Aseprite) and run it again.
// An entry is either a list of 16 row strings, or a function that draws with the small helpers below (shaded fills with
// the light from the top left, plus an automatic 1px dark outline). '+' and '*' are glint pixels that get no outline.

const DIR = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\gui\\skill\\';
const PAL = {
	light: { o: '#2b1d07', d: '#a8740f', g: '#f0b92a', l: '#ffe27a', w: '#fffbe6', s: '#6f7580', S: '#b9bfcc', h: '#6b4520', H: '#9a6a35',
		b: '#3f7fc4', B: '#9fd2ff', r: '#c83a3a', k: '#e8e3d3', K: '#a8a290', f: '#ff9f1c', '+': '#ffe27a', '*': '#ffffff' },
	nature: { o: '#13230f', G: '#2f7d32', g: '#4caf50', l: '#a5e36b', h: '#6b4520', H: '#9a6a35', p: '#e57fae', P: '#ffd3e6', y: '#ffe066',
		r: '#d23c3c', m: '#3f8f5a', M: '#8bc34a', E: '#9cf2d6', e: '#1fbf8f', T: '#0f7a5c', k: '#c9b78b', K: '#8c7a4f', s: '#6f7580', S: '#a9aeb8', w: '#ffffff',
		'+': '#ffe066', '*': '#ffffff' },
};

// ---- helpers -------------------------------------------------------------------------------------------------------------
const mk = () => Array.from({ length: 16 }, () => Array(16).fill('.'));
const E = (cx, cy, rx, ry) => (x, y) => ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
const Ering = (cx, cy, rx, ry, k) => (x, y) => { const v = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2; return v <= 1 && v >= k; };
const R = (x0, y0, x1, y1) => (x, y) => x >= x0 && x <= x1 && y >= y0 && y <= y1;
// fills the pixels where pred is true with c = [light, mid, dark] chars, light coming from the top left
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
const fromRows = rows => rows.map(r => [...r]);
const caps = (rows) => rows;

// ---- shared shapes ---------------------------------------------------------------------------------------------------------
const FLASK = ['................', '.....oooooo.....', '.....ohHHho.....', '......olgo......', '......olgo......', '.....olwlgo.....', '....olwllggo....',
	'...olwlggggdo...', '..olwlggggggdo..', '..ollggggggddo..', '..ogggggggdddo..', '..odgggddddddo..', '...oddddddddo...', '....oooooooo....', '................', '................'];
const FLASK2 = FLASK.map(r => r.split(''));
px(FLASK2, [[13, 1]], 'l'); px(FLASK2, [[12, 2], [14, 2]], 'l'); px(FLASK2, [[13, 2]], 'w'); px(FLASK2, [[13, 3]], 'l'); px(FLASK2, [[2, 6]], 'l');
const HEART = ['................', '................', '...ooo....ooo...', '..ollgo..olggo..', '.olllggoogggddo.', '.olwlggwwgggddo.', '.olllggwwgggddo.',
	'.olggwwwwwwgddo.', '.ogggggwwgggddo.', '..oggggggggddo..', '...oggggggddo...', '....oggggddo....', '.....ogdddo.....', '......oddo......', '.......oo.......', '................'];
const toNature = rows => rows.map(r => (typeof r === 'string' ? r : r.join('')).replace(/d/g, 'G'));

const ICONS = {
	// ---------------------------------------------------------------- Light
	light_leap: () => { // hammer swung back, golden shockwave ring below
		const g = mk();
		fill(g, R(7, 1, 13, 5), 'lgd');
		px(g, [[8, 2], [9, 2]], 'w');
		line(g, 9, 6, 3, 12, 'H', 'h');
		fill(g, Ering(7.5, 13, 7.2, 1.9, 0.5), 'lgd');
		px(g, [[2, 2], [2, 3], [2, 5], [14, 6], [14, 7], [4, 4]], '+');
		return out(g);
	},
	light_consecrate: () => { // runic disc with the hammer planted in it
		const g = mk();
		fill(g, E(7.5, 10.5, 7.2, 3.4), 'lgd');
		fill(g, E(7.5, 10.5, 5.2, 2.0), 'wll');
		px(g, [[2, 10], [13, 10], [4, 12], [11, 12], [7, 13]], 'd');
		fill(g, R(4, 1, 11, 4), 'lgd');
		px(g, [[5, 2], [6, 2]], 'w');
		fill(g, R(7, 5, 8, 10), 'Hhh');
		px(g, [[2, 3], [13, 3], [3, 6], [12, 6]], '+');
		return out(g);
	},
	light_throw: [
		'................', '.........oooooo.', '.l.l.....owllgo.', '..l......owlggo.', '.........olgggo.', '.ooooooooolggdo.',
		'.ohHHHHHHHlggdo.', '.ohhhhhhhhlggdo.', '.ooooooooolggdo.', '.........olgddo.', '..l......oddddo.', '.l.l.....oooooo.',
		'................', '................', '................', '................'],
	light_judgement: [
		'....lwwwwwwl....', '....lwwwwwwl....', '.....lwwwwl.....', '.....lwwwwl.....', '.....lwwwwl.....', '.....lwwwwl.....',
		'.....lwwwwl.....', '.....lwwwwl.....', '.....gwwwwg.....', '....gllwwllg....', '..l.gllwwllg.l..', '..oggllwwllggo..',
		'.olggwwwwwwggdo.', '.oddggggggggddo.', '..oooooooooooo..', '................'],
	light_bastion: [
		'................', '................', '.....oooooo.....', '...ooggllggoo...', '..oglwwBBBBBgo..', '.ogwwBBlgBBBbgo.',
		'.ogwBBBlgBBBbgo.', '.ogBBllggggBbgo.', '.ogBBBBlgBBbbgo.', '.ogBBBBlgBBbbgo.', '.ogBBBBggBbbbgo.', '.ogBBBBBBbbbbgo.',
		'.ollggggggggddo.', '.oooooooooooooo.', '................', '................'],
	light_avatar: [
		'................', '....oooooooo....', '....owwlllgo....', '....owlggggo....', '....oggggddo....', '....oooooooo....',
		'oo....ohHo....oo', 'owoo..ohHo..oowo', 'owwwooohHooowwwo', 'owlwwwohHowwwlwo', 'owwlwwohHowwlwwo', '.owwwwohHowwwwo.',
		'..oowwohHowwoo..', '....ooohHooo....', '......ohHo......', '......oddo......'],
	light_angelfall: [
		'................', '.lw.............', '..lwl...........', '..lwgl..........', '...lwgl.........', '...lwggl........',
		'....lwgggl......', '.....lwgloooo...', '........owwwlo..', '.......owwwwllo.', '.......owwwlgdo.', '.......owwlggdo.',
		'.......olggggdo.', '........oggddo..', '.........oooo...', '................'],
	light_aegis: [
		'................', '...oooooooooo...', '...ollllllggo...', '...olwBggBbgo...', '...olwBggBbgo...', '...olwggggbgo...',
		'...olwBggBbgo...', '...olwBggBbgo...', '...olBBggBbgo...', '...olBBggbbgo...', '....olBggbgo....', '.....olggdo.....',
		'......olgo......', '.......oo.......', '................', '................'],
	light_p_cap1: FLASK,
	light_p_cap2: FLASK2,
	light_p_regen: [
		'................', '.......ll.......', '..w....ll....w..', '...l.......l....', '......oooo......', '.....owllgo.....',
		'....owllgggo....', '.ll.owlgggdo.ll.', '.ll.olggggdo.ll.', '....oggggddo....', '.....oggddo.....', '......oooo......',
		'...l.......l....', '..l....ll....l..', '.......ll.......', '................'],
	light_p_combo_heal: HEART,
	light_p_double: [
		'..lwl...........', '..lwl...........', '..lwl...........', '..lwl.....lwl...', '..lwl.....lwl...', '..lwl.....lwl...',
		'..lwl.....lwl...', '..lwl.....lwl...', '..lwl.....lwl...', '..lwl.....lwl...', '.glwlg...glwlg..', 'gglwlgg.gglwlgg.',
		'ogggllggggllgggo', '.oddddggggddddo.', '..oooooooooooo..', '................'],
	light_p_holy: ['.......f........', '......ffl.......', '.....flgf.......', '....flggfl......', '....flgglf......', '....oooooooo....',
			'...okkkkkkkko...', '..okkkkkkkkkKo..', '..okooKkkooKKo..', '..okooKkkooKKo..', '..okkkkoKkkKKo..', '...okkkkkkKKo...',
			'....okokokoo....', '.....oooooo.....', '................', '................'],
	light_p_power: [
		'................', '..l..........l..', '....oooooooo....', '...owwwllgggo...', '..owwllllgggdo..', '.oooooooooooooo.',
		'.owllllgggggddo.', '..owllllggggdo..', '...owlllgggdo...', '....owllggdo....', '.....owlgdo.....', '......ogdo......',
		'.......oo.......', '................', '................', '................'],

	// ---------------------------------------------------------------- Life (internal id nature)
	nature_root_grip: () => out(fromRows([
		'................', '.....HHhhHH.....', '...hHhhhhhhHh...', '..hHh......hHh..', '..hH...gl...Hh..', '..hH...Gg...Hh..',
		'..hH...hH...Hh..', '..hH...hH...Hh..', '..hH...hH...Hh..', '..hHh..hH..hHh..', '..hHhh.hH.hhHh..', '.hHhhhhhHhhhhHh.',
		'kkkkkkkkkkkkkkkk', 'KKKkKKKKKKKkKKKK', '................', '................'])),
	nature_lifetree: ['................', '.....oooooo.....', '...oogllgggoo...', '..ogllgggggGGo..', '.oglgggrgggGGGo.', '.ogggrggggggGGo.',
			'.ogggggggrgGGGo.', '..oGgggggggGGo..', '...ooGGhHGGoo...', '......ohHo......', '......ohHo......', '.....ohhHHo.....',
			'....ohhooHHo....', '....oo....oo....', '................', '................'],
	nature_thornwall: () => out(fromRows([
		'................', '..lg...lg...lg..', '.kgG..kgG..kgG..', '..gG...gG...gG..', '..gGk..gGk..gGk.', '..gG...gG...gG..',
		'.kgG..kgG..kgG..', '..gGgGgGgGgGgG..', '..gGk..gGk..gGk.', '..gG...gG...gG..', '.kgG..kgG..kgG..', '..gG...gG...gG..',
		'hHhHhHhHhHhHhHhH', 'hhhhhhhhhhhhhhhh', '................', '................'])),
	nature_blossom: ['................', '......oooo......', '.....oPPPpo.....', '.....oPPppo.....', '..oooopPpooooo..', '.oPPPpoppoPPPpo.',
			'.oPPpppyyppPppo.', '.oPppppyyppppPo.', '.oPPPpoppoPPPpo.', '..oooopPpooooo..', '.....oPppPo.....', '.....oPPppo.....',
			'......oooo......', '.......Gg.......', '......lGg.......', '................'],
	nature_giant: ['................', '................', '...oooooooooo...', '..oMMlMMMMlMMo..', '..omMmMMMmMmmo..', '..oSSSSSSSSSso..',
			'..oSoooSSoooso..', '..oSoEeSSoEeso..', '..oSSSSSSSSSso..', '..oSSSSssSSSso..', '..oSsooooooSso..', '..oSSSSSSSSsso..',
			'..ommMMmmMMmmo..', '...oooooooooo...', '................', '................'],
	nature_grove: () => { // a ring of old trees: big one in front, two behind
		const g = mk();
		fill(g, E(3.5, 7.5, 3.4, 2.9), 'gGG'); fill(g, R(3, 10, 4, 12), 'Hhh');
		fill(g, E(12.5, 7.5, 3.4, 2.9), 'gGG'); fill(g, R(11, 10, 12, 12), 'Hhh');
		fill(g, R(0, 13, 15, 14), 'MMm');
		fill(g, E(7.5, 5, 4.7, 4.1), 'lgG'); fill(g, R(7, 9, 8, 12), 'Hhh');
		px(g, [[2, 1], [13, 2], [1, 4]], '+');
		return out(g);
	},
	nature_rebirth: () => { // glowing seed pod with a sprout
		const g = mk();
		fill(g, E(7.5, 9.5, 4.6, 4.6), 'lgG');
		fill(g, E(7.5, 9.5, 2.2, 2.4), 'wyy');
		px(g, [[7, 3], [7, 4]], 'G'); px(g, [[5, 2], [6, 2], [6, 3]], 'l'); px(g, [[8, 2], [9, 2], [8, 3]], 'g'); px(g, [[7, 2]], 'l');
		px(g, [[2, 5], [13, 4], [1, 11], [14, 10]], '+'); px(g, [[2, 4], [14, 3]], '*');
		return out(g);
	},
	nature_spring: () => { // flowering circle with sun glints
		const g = mk();
		fill(g, E(7.5, 12, 7.2, 2.6), 'lgG');
		fill(g, E(7.5, 12, 4.4, 1.2), 'Mll');
		fill(g, R(7, 6, 8, 11), 'GGG');
		fill(g, E(5, 8.5, 2, 1), 'lgg'); fill(g, E(10, 7.5, 2, 1), 'lgg');
		fill(g, E(7.5, 3.5, 3.4, 2.6), 'Ppp'); px(g, [[7, 3], [8, 3], [7, 4], [8, 4]], 'y');
		px(g, [[1, 3], [14, 2], [13, 5], [2, 7]], '+');
		return out(g);
	},
	nature_p_cap1: toNature(FLASK),
	nature_p_cap2: toNature(FLASK2),
	nature_p_regen: () => { // seedling in a pot
		const g = mk();
		fill(g, E(5, 4.5, 2.8, 1.7), 'lgG'); fill(g, E(10, 3.5, 2.8, 1.7), 'lgG');
		px(g, [[7, 5], [7, 6], [7, 7], [8, 4], [8, 5], [8, 6]], 'G');
		fill(g, R(3, 8, 12, 9), 'Hhh');
		fill(g, R(4, 10, 11, 11), 'Hhh'); fill(g, R(5, 12, 10, 13), 'Hhh');
		px(g, [[1, 3], [14, 8], [2, 11]], '+');
		return out(g);
	},
	nature_p_heal: toNature(HEART),
	nature_p_seeds: () => { // a sprouting seed throws two more
		const g = mk();
		fill(g, E(7.5, 12, 3.2, 2.4), 'kKK');
		px(g, [[7, 8], [7, 9], [7, 10]], 'G'); px(g, [[6, 7], [5, 6]], 'l'); px(g, [[8, 7], [9, 6]], 'g'); px(g, [[7, 7]], 'l');
		fill(g, E(2.5, 3.5, 1.5, 2), 'kKK'); fill(g, E(13, 3.5, 1.5, 2), 'kKK');
		px(g, [[3, 6], [4, 7], [11, 6], [10, 7]], '+');
		return out(g);
	},
	nature_p_roots: () => { // roots spreading under the soil
		const g = mk();
		px(g, [[7, 3], [7, 4]], 'G'); px(g, [[5, 2], [6, 2], [6, 3]], 'l'); px(g, [[8, 2], [9, 2], [8, 3]], 'g'); px(g, [[7, 2]], 'l');
		fill(g, R(0, 5, 15, 5), 'ggg');
		fill(g, R(0, 6, 15, 14), 'kkK');
		line(g, 7, 6, 7, 13, 'h', 'H');
		line(g, 7, 6, 3, 9, 'h'); line(g, 3, 9, 2, 13, 'h');
		line(g, 8, 6, 12, 9, 'h'); line(g, 12, 9, 13, 13, 'h');
		line(g, 7, 10, 5, 12, 'h'); line(g, 8, 9, 10, 12, 'h');
		return out(g);
	},
	nature_p_power: () => { // druid staff with a glowing gem
		const g = mk();
		fill(g, R(7, 8, 8, 14), 'Hhh');
		fill(g, E(7.5, 4.5, 4.4, 4.4), 'Hhh');
		fill(g, E(7.5, 4.5, 2.4, 2.4), 'EeT');
		fill(g, E(4, 10, 1.9, 1), 'lgG'); fill(g, E(11, 11, 1.9, 1), 'lgG');
		px(g, [[1, 3], [14, 3], [13, 8]], '+');
		return out(g);
	},
};

const problems = [], written = [];
for (const [id, def] of Object.entries(ICONS)) {
	let rows = typeof def === 'function' ? def() : def;
	rows = rows.map(r => (typeof r === 'string' ? r : r.join('')));
	const pal = PAL[id.startsWith('light') ? 'light' : 'nature'];
	if (rows.length !== 16) { problems.push(`${id}: ${rows.length} rows`); continue; }
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 16;
	const ctx = canvas.getContext('2d');
	rows.forEach((row, y) => {
		if (row.length !== 16) problems.push(`${id} row ${y}: ${row.length} px`);
		[...row].forEach((ch, x) => {
			if (ch === '.') return;
			if (!pal[ch]) { problems.push(`${id} row ${y}: unknown colour ${ch}`); return; }
			ctx.fillStyle = pal[ch];
			ctx.fillRect(x, y, 1, 1);
		});
	});
	Blockbench.writeFile(DIR + id + '.png', { content: canvas.toDataURL('image/png'), savetype: 'image' });
	written.push(id);
}
return { written: written.length, problems };
