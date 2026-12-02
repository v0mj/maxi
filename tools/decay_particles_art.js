// Hand-drawn 8x8 particle sprites for the Decay path (docs/decay-style.md): rot chunks (flesh, fungus, bark, bone; world-lit,
// tumble and settle), toxic motes (white, tinted green by the particle colour, additive) and spores (pale fuzzy specks that
// drift). Run inside Blockbench through the MCP eval_code (Blockbench.read this file): paints each grid into
// assets/maxi/textures/particle/<name>.png and returns an enlarged preview sheet as a data URL.
const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\particle\\';
const PAL = { f: '#6E7A62', F: '#55604C', r: '#7A2E28', b: '#5A4129', B: '#3E2B1C', m: '#6B6B3A', c: '#C8C0A2', C: '#A39C80',
	y: '#C9B458', Y: '#A08F3C', W: '#FFFFFF', w: '#D8E8D0', g: '#8A9A88', s: '#D8D0A8', S: '#B8B088' };
const SPRITES = {
	rot_chunk_0: ['........', '..fff...', '.fFFrf..', '.FFrrF..', '.fFFFf..', '..FFF...', '........', '........'],
	rot_chunk_1: ['........', '...mm...', '..bmbb..', '.bbBbB..', '.bBBBb..', '..BBB...', '........', '........'],
	rot_chunk_2: ['........', '..yyy...', '.yYyYy..', '..cCc...', '...C....', '...C....', '........', '........'],
	rot_chunk_3: ['........', '.c......', '..cC....', '...cC...', '....cC..', '.....C..', '........', '........'],
	toxic_0: ['........', '...ww...', '..wWWw..', '..wWWw..', '...ww...', '........', '........', '........'],
	toxic_1: ['........', '........', '...ww...', '..wWWw..', '...ww...', '........', '........', '........'],
	toxic_2: ['........', '........', '...g....', '..gWg...', '...g....', '........', '........', '........'],
	toxic_3: ['........', '........', '........', '...w....', '........', '........', '........', '........'],
	spore_0: ['........', '...s....', '..sSs...', '...s....', '........', '........', '........', '........'],
	spore_1: ['........', '........', '..s.s...', '...S....', '..s.s...', '........', '........', '........'],
	spore_2: ['........', '........', '...s....', '..s.....', '........', '........', '........', '........'],
	spore_3: ['........', '........', '........', '...S....', '........', '........', '........', '........'],
};
const names = Object.keys(SPRITES);
const sheet = document.createElement('canvas'); sheet.width = 96 * names.length; sheet.height = 96;
const sc = sheet.getContext('2d'); sc.fillStyle = '#20242a'; sc.fillRect(0, 0, sheet.width, 96);
names.forEach((name, k) => {
	const cv = document.createElement('canvas'); cv.width = 8; cv.height = 8;
	const ctx = cv.getContext('2d');
	SPRITES[name].forEach((row, y) => [...row].forEach((ch, x) => {
		if (ch === '.') return;
		ctx.fillStyle = PAL[ch]; ctx.fillRect(x, y, 1, 1);
		sc.fillStyle = PAL[ch]; sc.fillRect(k * 96 + x * 12, y * 12, 12, 12);
	}));
	Blockbench.writeFile(OUT + name + '.png', { content: cv.toDataURL(), savetype: 'image' });
});
return sheet.toDataURL();
