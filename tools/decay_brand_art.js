// The Decay brand (docs/decay-style.md): an original 16x16 sigil (bold enough to read at about six screen pixels on a chest), drawn pixel by pixel in Blockbench from a grid.
// A jagged crown (the judgement) over a guard, a blade with a fuller pointing down through an open ring to a glowing tip (the sentence).
// Run inside Blockbench (MCP eval_code, Blockbench.read this file): writes textures/entity/decay_brand.png (an emissive
// mask: crimson on transparent) and returns an enlarged preview as a data URL.
const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\entity\\decay_brand.png';
const PAL = { '+': '#FFD2B8', '#': '#FF5A3C', 'o': '#C21E1E', ',': '#6E0E10' };
const G = [
	'..o...o..o...o..',
	'..#o.o#..#o.o#..',
	'..,#o#,..,#o#,..',
	'...,#o#oo#o#,...',
	'.....,#++#,.....',
	'..,o###++###o,..',
	'.o,...,#o,...,o.',
	'.#....##oo....#.',
	'.#,...##oo...,#.',
	'.o#...,#o,...#o.',
	'..o#..,#o,..#o..',
	'...,..,#o,..,...',
	'.......#o.......',
	'......,#o,......',
	'.......+o.......',
	'.......,,.......',
];
const cv = document.createElement('canvas'); cv.width = 16; cv.height = 16;
const ctx = cv.getContext('2d');
const big = document.createElement('canvas'); big.width = 16 * 20; big.height = 16 * 20;
const bc = big.getContext('2d'); bc.fillStyle = '#1A1515'; bc.fillRect(0, 0, big.width, big.height);
G.forEach((row, y) => [...row].forEach((ch, x) => {
	if (!PAL[ch]) return;
	ctx.fillStyle = PAL[ch]; ctx.fillRect(x, y, 1, 1);
	bc.fillStyle = PAL[ch]; bc.fillRect(x * 20, y * 20, 20, 20);
}));
if (typeof BRAND_WRITE !== 'undefined' && BRAND_WRITE) Blockbench.writeFile(OUT, { content: cv.toDataURL(), savetype: 'image' });
return big.toDataURL();
