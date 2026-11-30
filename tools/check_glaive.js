// Collision check for the spine glaive blows: run through the Blockbench MCP eval_code (reads this file with
// Blockbench.read). Opens the rig blockbench/light_blade_swing.bbmodel, swaps its light blade for the glaive
// (blockbench/bone_glaive.bbmodel), runs tools/gen_glaive_anim.js (writes glaive.json) and then steps through every
// clip: points along the glaive's axis (butt to tip) must never be inside the torso, head or legs.
// Returns the offending frames per clip (empty = clean). The rig tab is left open for previews; close it unsaved.

const B = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const read = p => { let s; Blockbench.read([p], { readtype: 'text' }, f => { s = f[0].content; }); return s; };
const old = ModelProject.all.find(p => p.name === 'light_blade_swing');
if (old) { old.select(); Project.saved = true; await old.close(true); }
await new Promise(res => Blockbench.read([B + 'blockbench\\light_blade_swing.bbmodel'], {}, files => { loadModelFile(files[0]); res(); }));
await new Promise(r => setTimeout(r, 400));

const m = JSON.parse(read(B + 'blockbench\\bone_glaive.bbmodel'));
for (const g of ['grip', 'guard', 'blade']) Group.all.find(x => x.name === g).children.slice().forEach(c => c.remove());
const blade = Group.all.find(x => x.name === 'blade'), off = [6, 16, -2];
for (const e of m.elements) {
	const c = new Cube({ name: e.name, from: e.from.map((v, i) => v + off[i]), to: e.to.map((v, i) => v + off[i]), origin: e.origin.map((v, i) => v + off[i]), rotation: e.rotation || [0, 0, 0], box_uv: true });
	c.addTo(blade); c.init();
}
const AF = Object.getPrototypeOf(async function () {}).constructor;
const gen = await new AF(read(B + 'tools\\gen_glaive_anim.js'))();

// the glaive's axis in its model space (butt -6, tip 34), as rig points
const AXIS = [];
for (let y = -6; y <= 34; y += 2) AXIS.push([off[0], off[1] + y, off[2]]);
const BODY = ['torso', 'head', 'right_leg', 'left_leg'].flatMap(n => Group.all.find(g => g.name === n).children.filter(c => c instanceof Cube));
const PAD = 0.3;

function inside(world) {
	for (const c of BODY) {
		const l = c.mesh.worldToLocal(world.clone());
		const lo = c.from.map((v, i) => v - c.origin[i] + PAD), hi = c.to.map((v, i) => v - c.origin[i] - PAD);
		if (l.x > lo[0] && l.x < hi[0] && l.y > lo[1] && l.y < hi[1] && l.z > lo[2] && l.z < hi[2]) return c.parent.name;
	}
	return null;
}

const out = {};
for (const name of gen.clips) {
	const anim = Animation.all.find(a => a.name === name);
	anim.select();
	const bad = [];
	for (let t = 0; t <= anim.length + 1e-6; t += 0.025) {
		Timeline.setTime(t);
		Animator.preview();
		Canvas.scene.updateMatrixWorld(true);
		const hits = new Set();
		for (const p of AXIS) {
			const w = blade.mesh.localToWorld(new THREE.Vector3(p[0] - blade.origin[0], p[1] - blade.origin[1], p[2] - blade.origin[2]));
			const h = inside(w);
			if (h) hits.add(h + '@' + (p[1] - off[1]));
		}
		if (hits.size) bad.push(t.toFixed(3) + ' ' + [...hits].join(','));
	}
	out[name] = bad;
}
return out;
