// Smooths the old fx textures that have no generator (textures/entity/fx/*.png: Earth, Necro, Blood models drawn by
// client/render/FxModels.java). Run inside Blockbench through the MCP eval_code (Blockbench.read this file, run it as an
// AsyncFunction). FX_ONLY = ['earth_spike', ...] limits the run; FX_DRY = true only measures and returns previews.
//
// An edge-aware (sigma) filter: every pixel is averaged with those of its 3x3 neighbours whose brightness is close to its own,
// two passes. Speckle noise melts into soft shading, while strong edges (grooves, cracks, eyes, face borders between different
// materials) stay crisp. Pixels lit in the _glow mask are left exactly as painted, so glowing details keep their shape.
// The source images are kept once as blockbench/old/fx/<name>.orig.png (never overwritten, not in the jar); every run starts from them.

// FX_SUB = '' works on textures/entity/ itself instead of textures/entity/fx/ (then name the files: FX_ONLY = ['bone_overgrowth']).
const SUB = typeof FX_SUB !== 'undefined' ? FX_SUB : 'fx';
const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const DIR = ROOT + 'src\\main\\resources\\assets\\maxi\\textures\\entity\\' + (SUB ? SUB + '\\' : '');
const BACKUP = ROOT + 'blockbench\\old\\' + (SUB || 'entity') + '\\';
const NAMES = ['blood_chain', 'blood_crescent', 'blood_leech', 'blood_spear', 'bone_spike', 'earth_slab', 'earth_spike', 'meteor', 'soul_skull'];
const SIGMA = 46, PASSES = 2;

const readImg = path => new Promise(res => {
	try {
		Blockbench.read([path], { readtype: 'binary', errorbox: false }, files => {
			if (!files || !files[0] || !files[0].content) return res(null);
			const url = URL.createObjectURL(new Blob([files[0].content], { type: 'image/png' }));
			const img = new Image(); img.onload = () => res(img); img.onerror = () => res(null); img.src = url;
		});
		setTimeout(() => res(null), 3000);
	} catch (e) { res(null); }
});
const exists = async path => !!(await readImg(path));
function pixels(img) {
	const cv = document.createElement('canvas'); cv.width = img.width; cv.height = img.height;
	const c = cv.getContext('2d'); c.drawImage(img, 0, 0);
	return { cv, c, d: c.getImageData(0, 0, img.width, img.height) };
}
const lum = (a, i) => 0.3 * a[i] + 0.59 * a[i + 1] + 0.11 * a[i + 2];
function roughness(a, w, h) {
	let t = 0, n = 0;
	for (let y = 0; y < h; y++) for (let x = 0; x < w - 1; x++) {
		const i = (y * w + x) * 4, j = i + 4;
		if (a[i + 3] < 200 || a[j + 3] < 200) continue;
		t += Math.abs(lum(a, i) - lum(a, j)); n++;
	}
	return n ? +(t / n).toFixed(1) : 0;
}

const only = typeof FX_ONLY !== 'undefined' ? FX_ONLY : NAMES, dry = typeof FX_DRY !== 'undefined' && FX_DRY;
const out = {}, previews = [];
for (const name of only) {
	const tex = DIR + name + '.png', orig = BACKUP + name + '.orig.png';
	const src = (await exists(orig)) ? await readImg(orig) : await readImg(tex);
	if (!src) { out[name] = 'missing'; continue; }
	if (!dry && !(await exists(orig))) Blockbench.writeFile(orig, { content: pixels(src).cv.toDataURL(), savetype: 'image' });
	const glowImg = await readImg(DIR + name + '_glow.png');
	const { cv, c, d } = pixels(src), w = src.width, h = src.height;
	const g = glowImg ? pixels(glowImg).d.data : null;
	const before = roughness(d.data, w, h);
	let a = d.data;
	for (let p = 0; p < PASSES; p++) {
		const b = new Uint8ClampedArray(a);
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const i = (y * w + x) * 4;
			if (a[i + 3] < 200) continue;
			if (g && g[i + 3] > 0 && g[i] + g[i + 1] + g[i + 2] > 30) continue; // glowing detail: untouched
			const L = lum(a, i);
			let r = 0, gg = 0, bb = 0, n = 0;
			for (let dy = -1; dy <= 1; dy++) for (let dx = -1; dx <= 1; dx++) {
				const xx = x + dx, yy = y + dy;
				if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue;
				const j = (yy * w + xx) * 4;
				if (a[j + 3] < 200 || Math.abs(lum(a, j) - L) > SIGMA) continue;
				const wt = dx === 0 && dy === 0 ? 2 : 1;
				r += a[j] * wt; gg += a[j + 1] * wt; bb += a[j + 2] * wt; n += wt;
			}
			b[i] = r / n; b[i + 1] = gg / n; b[i + 2] = bb / n;
		}
		a = b;
	}
	d.data.set(a); c.putImageData(d, 0, 0);
	out[name] = before + ' -> ' + roughness(a, w, h);
	if (!dry) Blockbench.writeFile(tex, { content: cv.toDataURL(), savetype: 'image' });
	previews.push(cv.toDataURL());
}
return dry ? { out, __images: previews } : out;
