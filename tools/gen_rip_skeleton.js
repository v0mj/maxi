// The skeleton torn out by skeleton rip (bone_storm), built in Blockbench: run through the Blockbench MCP eval_code
// (Blockbench.read this file). Makes the tab "rip_skeleton" with the geometry only; the texture is laid out with
// generate_texture_template and hand-painted with the paint tools afterwards, then RIP_SAVE writes
// blockbench/rip_skeleton.bbmodel, geo/rip_skeleton.geo.json and textures/entity/rip_skeleton.png.
//
// A physical ragdoll drives it (paths/bone/Ragdoll, client SkeletonRipRenderer), so every part is its own bone straight
// under the root, standing in the rest pose (front = -Z, y up, feet on y = 0), its pivot on the joint it hangs from:
// skull and torso on the neck, upper arms on the shoulders, forearms on the elbows, thighs on the hips, shins on the
// knees. The renderer turns each part from its joints, so a part must lie along +Y (skull, torso up from / down from the
// neck) or -Y (limbs hanging) from its pivot, centred on it. Player proportions, 32 px tall.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
let n = 0;

function grp(name, parent, origin) {
	const g = new Group({ name, origin, rotation: [0, 0, 0] });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
/** A cube from its centre and size (px); rot turns it round its centre. */
function box(g, c, s, rot = [0, 0, 0], name) {
	const cube = new Cube({ name: name || 'c' + (n++), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2],
		to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2], origin: [c[0], c[1], c[2]], rotation: rot, box_uv: false });
	cube.addTo(g);
	cube.init();
	return cube;
}

if (typeof RIP_SAVE === 'undefined') {
	const old = ModelProject.all.find(p => p.name === 'rip_skeleton');
	if (old) { old.select(); await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = Project.model_identifier = Project.geometry_name = 'rip_skeleton';
	Project.box_uv = false;
	Project.texture_width = 64;
	Project.texture_height = 64;
	const root = grp('skeleton', null, [0, 0, 0]);

	// skull: cranium, brow, cheekbones, the jaw hanging a little open, a stub of neck vertebra
	const skull = grp('skull', root, [0, 24, 0]);
	box(skull, [0, 28.6, 0.2], [6.4, 5.6, 6.8], [0, 0, 0], 'cranium');
	box(skull, [0, 27.2, -3.4], [5.6, 1.2, 0.8], [0, 0, 0], 'brow');
	box(skull, [0, 25.9, -3.2], [4.4, 1.6, 1.2], [0, 0, 0], 'face');
	box(skull, [0, 24.9, -2.2], [4.0, 1.0, 3.2], [-8, 0, 0], 'jaw');
	box(skull, [0, 24.4, 0.6], [1.4, 1.2, 1.4], [0, 0, 0], 'atlas');

	// torso: spine, clavicles, sternum, four ribs a side, pelvis (the hips sit in it at y 11)
	const torso = grp('torso', root, [0, 24, 0]);
	box(torso, [0, 18, 1.2], [1.6, 12.4, 1.6], [0, 0, 0], 'spine');
	box(torso, [0, 22.6, -0.6], [9.2, 1, 1], [0, 0, 0], 'clavicle');
	box(torso, [0, 18.6, -2.6], [1.2, 6.6, 0.8], [0, 0, 0], 'sternum');
	for (let k = 0; k < 4; k++) {
		const y = 21 - k * 1.9, w = 3.7 - k * 0.25;
		for (const sx of [-1, 1]) {
			box(torso, [sx * w, y, -0.2], [0.9, 0.9, 4.4 - k * 0.3], [0, 0, 0], 'rib_side');
			box(torso, [sx * (w / 2 + 0.3), y - 0.3, -2.4 + k * 0.15], [w - 0.4, 0.8, 0.8], [0, 0, sx * 10], 'rib_front');
		}
	}
	box(torso, [0, 11.4, 0.4], [7, 2.4, 2.8], [0, 0, 0], 'pelvis');
	box(torso, [0, 12.9, 1.1], [3.2, 1.4, 1.4], [0, 0, 0], 'sacrum');

	// arms: a shoulder knob and humerus; radius and ulna side by side, the hand with its fingers
	for (const [side, sx] of [['r', -1], ['l', 1]]) {
		const ua = grp('upper_arm_' + side, root, [sx * 5, 22, 0]);
		box(ua, [sx * 5, 21.6, 0], [2, 1.6, 2], [0, 0, 0], 'shoulder');
		box(ua, [sx * 5, 19, 0], [1.2, 4.6, 1.2], [0, 0, 0], 'humerus');
		box(ua, [sx * 5, 16.8, 0], [1.6, 1.0, 1.6], [0, 0, 0], 'elbow');
		const fa = grp('forearm_' + side, root, [sx * 5, 16.5, 0]);
		box(fa, [sx * 5 - 0.45, 14.2, 0], [0.7, 4.2, 0.7], [0, 0, 0], 'radius');
		box(fa, [sx * 5 + 0.45, 14.2, 0], [0.7, 4.2, 0.7], [0, 0, 0], 'ulna');
		box(fa, [sx * 5, 11.6, 0], [1.8, 1.6, 1.0], [0, 0, 0], 'palm');
		box(fa, [sx * 5, 10.2, -0.2], [1.8, 1.4, 0.5], [12, 0, 0], 'fingers');
		box(fa, [sx * 5 - sx * 0.6, 11.4, -0.8], [0.5, 1.2, 0.5], [-20, 0, 0], 'thumb');
	}

	// legs: femur with its head and knee, tibia and fibula, the foot pointing forward
	for (const [side, sx] of [['r', -1], ['l', 1]]) {
		const th = grp('thigh_' + side, root, [sx * 2, 11, 0]);
		box(th, [sx * 2, 10.6, 0], [1.8, 1.4, 1.8], [0, 0, 0], 'femur_head');
		box(th, [sx * 2, 8.4, 0], [1.4, 4, 1.4], [0, 0, 0], 'femur');
		box(th, [sx * 2, 6.3, -0.1], [2, 1.2, 1.8], [0, 0, 0], 'knee');
		const sh = grp('shin_' + side, root, [sx * 2, 6, 0]);
		box(sh, [sx * 2 + sx * 0.3, 3.4, 0], [1.1, 4.4, 1.1], [0, 0, 0], 'tibia');
		box(sh, [sx * 2 - sx * 0.55, 3.5, 0.2], [0.6, 4, 0.6], [0, 0, 0], 'fibula');
		box(sh, [sx * 2, 0.6, -0.6], [1.8, 1.2, 3.6], [0, 0, 0], 'foot');
		box(sh, [sx * 2, 0.35, -2.7], [1.8, 0.7, 1.0], [0, 0, 0], 'toes');
	}
	return Cube.all.length;
} else {
	// RIP_SAVE: write the files from the finished (textured) project
	const p = ModelProject.all.find(p => p.name === 'rip_skeleton');
	p.select();
	Project.visible_box = [2, 2.2, 2];
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\rip_skeleton.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	const tex = Texture.all[0];
	Blockbench.writeFile(ASSETS + 'textures\\entity\\rip_skeleton.png', { content: tex.getDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\rip_skeleton.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return 'saved';
}
