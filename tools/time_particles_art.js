// Hand-drawn 8x8 particle sprites for the Time path (docs/time-style.md, "Broken Time"): time_shard = an angular glass sliver
// (white edge, ultramarine body; drifts and tumbles), time_crackle = a tiny forked crack spark (white core, periwinkle fork;
// additive). Four frames each, shrinking. The particle colour tints them in code. Run inside Blockbench through the MCP
// eval_code (Blockbench.read this file): paints each grid into assets/maxi/textures/particle/<name>.png and returns an
// enlarged preview sheet as a data URL.
const OUT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\particle\\';
const PAL = { W: '#F2F5FF', P: '#C2CEFF', p: '#8FA8FF', U: '#4F6BFF', u: '#2B3BFF', k: '#161433' };
const SPRITES = {
	time_shard_0: ['......pW', '.....pWU', '....pWUU', '...pWUUu', '..pWUUu.', '.pWUUu..', '.WUUu...', '.Uu.....'],
	time_shard_1: ['........', '.....pW.', '....pWU.', '...pWUu.', '..pWUu..', '..WUu...', '..Uu....', '........'],
	time_shard_2: ['........', '........', '....pW..', '...pWU..', '..pWUu..', '..WUu...', '........', '........'],
	time_shard_3: ['........', '........', '........', '...pW...', '...WU...', '........', '........', '........'],
	time_crackle_0: ['.p......', '..W.....', '..pW..p.', '...pWpW.', '....Wp..', '....pW..', '.....Wp.', '......p.'],
	time_crackle_1: ['........', '..p.....', '...W..p.', '...pWpW.', '....Wp..', '....pW..', '........', '........'],
	time_crackle_2: ['........', '........', '..p.....', '...WpW..', '....W...', '........', '........', '........'],
	time_crackle_3: ['........', '........', '........', '...pW...', '........', '........', '........', '........'],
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
