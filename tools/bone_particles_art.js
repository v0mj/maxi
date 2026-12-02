// Hand-drawn 8x8 particle sprites for the Bone path (docs/bone-style.md): bone shards (painted ivory splinters, world-lit)
// and spectral motes (white, tinted by the particle colour, drawn additively). Run inside Blockbench through the MCP
// eval_code (Blockbench.read this file): it paints each grid into assets/maxi/textures/particle/<name>.png and returns
// an enlarged preview sheet as a data URL.
const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\particle\\';
const PAL = { a: '#EFE6CF', b: '#D8CBA8', c: '#B8A983', d: '#8F8062', s: '#5C4734', W: '#FFFFFF', w: '#D6F2F2', g: '#6E9496' };
const SPRITES = {
	bone_shard_0: ['........', '......ab', '.....abc', '....abd.', '...bcd..', '..bcd...', '.cd.....', 'd.......'],
	bone_shard_1: ['........', '..aab...', '.abbbc..', '.bbccd..', '.bcccd..', '..cdds..', '...ds...', '........'],
	bone_shard_2: ['........', '...a....', '..abc...', '..bbc...', '.abccd..', '.bccdd..', '..dds...', '........'],
	bone_shard_3: ['........', '.ab.....', '..bc....', '...bc...', '...bcd..', '....cd..', '.....ds.', '........'],
	spectral_0: ['........', '....g...', '....w...', '..gwWwg.', '....w...', '....g...', '........', '........'],
	spectral_1: ['........', '........', '....w...', '...wWw..', '....w...', '........', '........', '........'],
	spectral_2: ['........', '........', '...g.g..', '....W...', '...g.g..', '........', '........', '........'],
	spectral_3: ['........', '........', '........', '....w...', '........', '........', '........', '........'],
};
const sheet = document.createElement('canvas');
sheet.width = 8 * 12 * Object.keys(SPRITES).length; sheet.height = 8 * 12;
const sc = sheet.getContext('2d');
sc.fillStyle = '#20242a'; sc.fillRect(0, 0, sheet.width, sheet.height);
let k = 0;
for (const [name, rows] of Object.entries(SPRITES)) {
	const cv = document.createElement('canvas'); cv.width = 8; cv.height = 8;
	const ctx = cv.getContext('2d');
	rows.forEach((row, y) => [...row].forEach((ch, x) => {
		if (ch === '.') return;
		ctx.fillStyle = PAL[ch]; ctx.fillRect(x, y, 1, 1);
		sc.fillStyle = PAL[ch]; sc.fillRect(k * 96 + x * 12, y * 12, 12, 12);
	}));
	Blockbench.writeFile(OUT + name + '.png', { content: cv.toDataURL(), savetype: 'image' });
	k++;
}
return sheet.toDataURL();
