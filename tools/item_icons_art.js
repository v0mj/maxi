// Hand-drawn 16x16 item textures that were still vanilla placeholders: the Light, Life, Bone and Alchemist scrolls (in the style of
// the existing scrolls: a rolled scroll with a ribbon and a seal in the path's colour) and the two elixirs of wisdom.
// Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read); writes assets/maxi/textures/item/<id>.png.

const DIR = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\item\\';

// the scroll of the existing set (scroll_time_accelerate.png), letters: a outline, b/c roll shade, d/i/j/k paper, h wood ends,
// e/f/g ribbon light/mid/dark, l/m/n/o/p seal light/mid/dark/glint/shade
const SCROLL = ['................', '..aaaaaaaaaaa...', '.abcdddefgddda..', 'habciiiefgiijah.', 'habciiiefgijjah.', 'habcjjjefgjjkah.', '.abcjkjefgkkja..',
	'.abckkaaakkkka..', '..aaaallmaaaa...', '....alnnnma.....', '....alnonpa.....', '....alnnnpa.....', '.....ammpa......', '.....faaaf......', '.....g...g......', '................'];
/** The second scroll of a path: the seal shows a cross instead of a ring. */
const SCROLL2 = SCROLL.map((r, y) => y === 9 ? '....alnonma.....' : y === 10 ? '....aoooopa.....' : y === 11 ? '....alnonpa.....' : r);
const BASE = { a: '#5a4626', b: '#7a6a42', c: '#a8945c', d: '#fffdf0', h: '#9a6a34', i: '#f4ecd0', j: '#e0d2a4', k: '#c0ac76' };
const PATH = {
	light: { e: '#fffbe6', f: '#ffe27a', g: '#b8861a', l: '#fff6c8', m: '#f0b92a', n: '#8a5a10', o: '#ffffff', p: '#a8741a' },
	nature: { e: '#e0ffc8', f: '#6bd43a', g: '#2f7d32', l: '#c8f0a0', m: '#4caf50', n: '#1d4d1f', o: '#f0ffe0', p: '#2f6d32' },
	bone: { e: '#ffffff', f: '#e8dcc4', g: '#9c947a', l: '#f4efe0', m: '#cfc7ab', n: '#4a4234', o: '#ffffff', p: '#8a836c' },
	alchemy: { e: '#ffd6ee', f: '#e060b0', g: '#8a2a6a', l: '#f0d090', m: '#e0b05a', n: '#6a4618', o: '#ffffff', p: '#a87a2e' },
	wind: { e: '#e6fff6', f: '#3fcfa0', g: '#1f7a63', l: '#bfefdf', m: '#6fe0bc', n: '#124a3c', o: '#ffffff', p: '#2aa882' },
	fate: { e: '#fff0c8', f: '#ff8a3a', g: '#c83a12', l: '#ffd0a0', m: '#ff6a22', n: '#5a1a08', o: '#ffffff', p: '#a83a12' },
};

// the Pulverherz (bomb path secret): a red heart of powder with a brass cap and a burning fuse
const POWDER_HEART = ['..........re....', '.........c......', '........c.......', '...aaa.gG.aaa...', '..aPPPagGaPPpa..', '.aPWPPPaaPPPppa.', '.aPWPPPPPPPPppa.',
	'.aPPPPPPPPPPppa.', '.aPPPPPPPPPpppa.', '..aPPPPPPPpppa..', '...aPPPPPpppa...', '....aPPPpppa....', '.....aPPppa.....', '......appa......', '.......aa.......', '................'];
const HEART = { a: '#3a0d14', P: '#E8505E', p: '#A42838', W: '#ffffff', g: '#F4D68A', G: '#A57F36', c: '#7C5433', r: '#FF6A22', e: '#FFF0C8' };

// an elixir: a round flask with a cork, a glowing liquid and a sparkle; the great one is taller with a gold collar
const ELIXIR = ['................', '......aaaa......', '......ahha......', '.......aa.......', '......awwa......', '.....awllla.....', '....awlllmma....',
	'...awllllmmma...', '...alllmmmmna...', '...almmmmmnna...', '...ammmmmnnna...', '....anmmnnna....', '.....annnna.....', '......aaaa......', '................', '................'];
const GREAT = ['......aaaa......', '......ahha......', '.....agggga.....', '......awwa......', '.....awwlla.....', '....awllllma....', '...awlllllmma...',
	'..awlllllmmmma..', '..alllllmmmmna..', '..allmmmmmmnna..', '..ammmmmmmnnna..', '..anmmmmmnnnna..', '...annmmnnnna...', '....annnnnna....', '.....aaaaaa.....', '................'];
const ELIX = { a: '#2a1f3a', h: '#9a6a34', w: '#ffffff', l: '#d8c0ff', m: '#9b6bff', n: '#5a35b0', g: '#f0b92a', '+': '#fff6c8' };

const ITEMS = {
	scroll_light_angelfall: [SCROLL, PATH.light], scroll_light_aegis: [SCROLL2, PATH.light],
	scroll_nature_rebirth: [SCROLL, PATH.nature], scroll_nature_spring: [SCROLL2, PATH.nature],
	scroll_bone_wings: [SCROLL, PATH.bone], scroll_bone_sentinel: [SCROLL2, PATH.bone],
	scroll_alchemy_homunculus: [SCROLL, PATH.alchemy], scroll_alchemy_acidrain: [SCROLL2, PATH.alchemy],
	scroll_wind_spirit: [SCROLL, PATH.wind], scroll_wind_vacuum: [SCROLL2, PATH.wind],
	scroll_fate_rain: [SCROLL, PATH.fate], scroll_fate_twin: [SCROLL2, PATH.fate],
	powder_heart: [POWDER_HEART, {}, HEART],
	wisdom_elixir: [ELIXIR.map((r, y) => y === 2 ? '.+....ahha......' : r), {}, ELIX],
	great_wisdom_elixir: [GREAT.map((r, y) => y === 3 ? '.+....awwa....+.' : r), {}, ELIX],
};

const problems = [], written = [];
for (const [id, [rows, path, own]] of Object.entries(ITEMS)) {
	const pal = Object.assign({}, own || BASE, path);
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 16;
	const ctx = canvas.getContext('2d');
	if (rows.length !== 16) problems.push(`${id}: ${rows.length} rows`);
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
return { written, problems };
