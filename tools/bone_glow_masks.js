// Glow masks for the older painted Bone models (overgrowth armour, ripped skeleton): turquoise rune columns on a few chosen
// faces, black/transparent everywhere else, drawn by the Veil spectral shader (client BoneMaterials) instead of the old
// whole-model "eyes" glow (docs/bone-style.md: emissive under 15 % of a model). Run inside Blockbench through the MCP
// eval_code (Blockbench.read this file). GM_MODEL = 'overgrowth' | 'rip'. Writes textures/entity/<texture>_glow.png and
// returns the mask as a data URL for a look.
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const MODELS = {
	overgrowth: { bb: 'bone_overgrowth.bbmodel', tex: 'bone_overgrowth',
		faces: [['sternum_1', 'north'], ['gauntlet_1', 'north'], ['fist_1', 'north'], ['greave_1', 'north'], ['greave_2', 'north'],
			['pauldron_1', 'north'], ['bracer_1', 'north'], ['back_spike_1', 'south'], ['shoulder_spike_1', 'north']] },
	rip: { bb: 'rip_skeleton.bbmodel', tex: 'rip_skeleton',
		faces: [['spine', 'north'], ['spine', 'south'], ['sternum', 'north'], ['humerus_r', 'north'], ['humerus_l', 'north'], ['femur_r', 'north'], ['femur_l', 'north']] },
};
const SPEC = ['#F2FBFF', '#BFEFF2', '#7FD9D3'];
const GLYPHS = [[[0, 1, 0], [1, 1, 0], [0, 1, 0]], [[0, 1, 0], [0, 1, 1], [0, 1, 0]], [[1, 1, 0], [0, 1, 0], [0, 1, 1]],
	[[0, 1, 1], [0, 1, 0], [1, 1, 0]], [[0, 1, 0], [1, 0, 1], [0, 1, 0]], [[1, 1, 1], [0, 1, 0], [0, 1, 0]]];
const M = MODELS[typeof GM_MODEL !== 'undefined' ? GM_MODEL : 'overgrowth'];
const path = ROOT + 'blockbench\\' + M.bb;
const txt = await new Promise(r => Blockbench.read([path], { readtype: 'text' }, f => r(f[0].content)));
const name = M.bb.replace('.bbmodel', '');
const old = ModelProject.all.find(p => p.name === name); if (old) { old.select(); await old.close(true); }
loadModelFile({ content: txt, path });
await new Promise(r => setTimeout(r, 800));
const W = Project.texture_width, H = Project.texture_height, T = Texture.all[0];
const sx = T.width / W, sy = T.height / H;
const cv = document.createElement('canvas'); cv.width = T.width; cv.height = T.height;
const g = cv.getContext('2d');
let k = 0;
const faces = M.faces || (typeof GM_FACES !== 'undefined' ? GM_FACES : []);
const done = [];
for (const [cn, fd] of faces) {
	const c = Cube.all.find(x => x.name === cn); if (!c) continue;
	const uv = c.faces[fd].uv;
	const x0 = Math.round(Math.min(uv[0], uv[2]) * sx), x1 = Math.round(Math.max(uv[0], uv[2]) * sx);
	const y0 = Math.round(Math.min(uv[1], uv[3]) * sy), y1 = Math.round(Math.max(uv[1], uv[3]) * sy);
	const w = x1 - x0, h = y1 - y0;
	if (w >= 4 && h >= 5) {
		const ci = x0 + Math.floor((w - 3) / 2);
		for (let j = y0 + 1; j + 3 <= y1 - 1; j += 4, k++) {
			const gl = GLYPHS[k % GLYPHS.length];
			for (let a = 0; a < 3; a++) for (let b = 0; b < 3; b++) if (gl[a][b]) { g.fillStyle = a === 1 && b === 1 ? SPEC[1] : SPEC[2]; g.fillRect(ci + b, j + a, 1, 1); }
		}
	} else if (w >= 1 && h >= 3) { // too small for a glyph: a dashed seam of light down the middle
		const ci = x0 + Math.floor(w / 2);
		for (let j = y0 + 1; j < y1 - 1; j++) if ((j - y0) % 3 !== 0) { g.fillStyle = SPEC[2]; g.fillRect(ci, j, 1, 1); }
	}
	done.push(cn + '.' + fd + ' ' + w + 'x' + h);
}
const url = cv.toDataURL();
Blockbench.writeFile(ROOT + 'src\\main\\resources\\assets\\maxi\\textures\\entity\\' + M.tex + '_glow.png', { content: url, savetype: 'image' });
return done;
