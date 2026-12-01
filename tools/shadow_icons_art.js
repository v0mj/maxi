// Hand-drawn 16x16 skill icons for the Shadow path, as pixel grids (one character per pixel, '.' = clear), in the style of
// skill_icons_art.js. Run inside Blockbench (MCP eval_code, reads this file with Blockbench.read): it copies each grid pixel
// for pixel into a PNG under assets/maxi/textures/gui/skill/.

const DIR = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\src\\main\\resources\\assets\\maxi\\textures\\gui\\skill\\';
const PAL = { o: '#12081f', i: '#2a1a6e', k: '#05020c', v: '#5a1fd1', p: '#9b4dff', m: '#ff5fd8', b: '#4f8cff', w: '#ffffff', '*': '#ffffff', '+': '#bfe3ff' };

const ICONS = {
	// Shadow Step: the little galaxy you become, streaking off with its nebula trail behind it
	shadow_step: [
		'............*...',
		'....+...oooo....',
		'......ooppvvoo..',
		'.....opmmppvvvo.',
		'....opmwwmpvbvo.',
		'....opmwwmppvo..',
		'....ovpmmpvvo...',
		'...oivvppvvo..+.',
		'..oivvoooo......',
		'.oibvo..........',
		'oibvo....*......',
		'ibvo............',
		'bvo......+......',
		'vo..............',
		'o..*............',
		'................',
	],
	// Event Horizon: a black hole, its tilted accretion ring burning magenta, a star being drawn in
	shadow_event_horizon: [
		'.......+........',
		'................',
		'....ooooooo.....',
		'..oovvppvvvoo...',
		'.ovpmmoooommpvo.',
		'ovpmookkkkoompvo',
		'opmokkkkkkkkomwo',
		'ommokkkkkkkkommo',
		'owmokkkkkkkkompo',
		'ovpmookkkkoompvo',
		'.ovpmmoooommpvo.',
		'..oovvvppvvoo...',
		'....ooooooo.....',
		'............*...',
		'..+.............',
		'................',
	],
};

const problems = [], written = [];
for (const [id, rows] of Object.entries(ICONS)) {
	if (rows.length !== 16) { problems.push(`${id}: ${rows.length} rows`); continue; }
	const canvas = document.createElement('canvas');
	canvas.width = canvas.height = 16;
	const ctx = canvas.getContext('2d');
	rows.forEach((row, y) => {
		if (row.length !== 16) problems.push(`${id} row ${y}: ${row.length} px`);
		[...row].forEach((ch, x) => {
			if (ch === '.') return;
			if (!PAL[ch]) { problems.push(`${id} row ${y}: unknown colour ${ch}`); return; }
			ctx.fillStyle = PAL[ch];
			ctx.fillRect(x, y, 1, 1);
		});
	});
	Blockbench.writeFile(DIR + id + '.png', { content: canvas.toDataURL('image/png'), savetype: 'image' });
	written.push(id);
}
return { written, problems };
