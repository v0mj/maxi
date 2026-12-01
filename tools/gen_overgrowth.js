// Skeletal overgrowth (bone_armor): the bone that grows out of the victim's body, built in Blockbench. Run through the
// Blockbench MCP eval_code (Blockbench.read this file) with OVG_MODE set:
//   'build'  makes the tab "bone_overgrowth" (bedrock): the player rig's bones (body, torso, head, arms, forearms, legs,
//            shins: same names and pivots as gen_player_rig.js, no rig cubes) with the growth in them. The texture is laid
//            out with generate_texture_template and hand-painted with the paint tools afterwards.
//   'save'   writes blockbench/bone_overgrowth.bbmodel, geo/bone_overgrowth.geo.json, textures/entity/bone_overgrowth.png.
//   'anim'   makes the tab "bone_overgrowth_anim" (free format): the player rig (in its skin, from player_rig.bbmodel) with
//            the same growth hung into its bones, textured from the saved png with the painted UVs, for keying the clips
//            (tools/gen_overgrowth_poses.js) and the previews.
//
// Growth groups are named g_*; each sits where the bone breaks out of the body (its pivot), so the clips grow it out of
// there (scale from 0, pushed out of the flesh). Their rest pose is the fully grown monster. The client draws the
// growth on the rig's bones as the rig is drawn (client render/OvergrowthRenderer), so it follows every pose.
// Axes as the rig: y up, the figure faces -z, its right side is +x. Deliberately lopsided: the right shoulder and claw
// are huge, the left side carries a club fist and a horn.

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const read = p => { let s; Blockbench.read([p], { readtype: 'text' }, f => { s = f[0].content; }); return s; };
const D = Math.PI / 180;

function grp(name, parent, origin) {
	const g = new Group({ name, origin, rotation: [0, 0, 0] });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}

function growth(parentOf) {
	let n = 0;
	const names = {};
	const uniq = base => { names[base] = (names[base] || 0) + 1; return base + '_' + names[base]; };
	/** A block of bone from its centre and size (px); rot turns it round its centre. */
	const box = (g, c, s, rot = [0, 0, 0], name = 'plate') => {
		const cube = new Cube({ name: uniq(name), from: [c[0] - s[0] / 2, c[1] - s[1] / 2, c[2] - s[2] / 2],
			to: [c[0] + s[0] / 2, c[1] + s[1] / 2, c[2] + s[2] / 2], origin: c.slice(), rotation: rot, box_uv: false });
		cube.addTo(g); cube.init(); n++;
		return cube;
	};
	/** A tapering spike from base along dir (any direction), len px long, t px thick at the root: a root and a tip. */
	const spike = (g, base, dir, len, t, name = 'spike') => {
		const l = Math.hypot(dir[0], dir[1], dir[2]), d = dir.map(v => v / l);
		const a = Math.asin(d[2]) / D, c = Math.atan2(-d[0], d[1]) / D; // +y onto d: X first (+y towards +z), then Z
		const rot = [a, 0, c];
		for (const [y0, y1, w] of [[-0.6, len * 0.6, t], [len * 0.5, len, t * 0.5]]) {
			const cube = new Cube({ name: uniq(name), from: [base[0] - w / 2, base[1] + y0, base[2] - w / 2], to: [base[0] + w / 2, base[1] + y1, base[2] + w / 2],
				origin: base.slice(), rotation: rot, box_uv: false });
			cube.addTo(g); cube.init(); n++;
		}
	};
	const P = parentOf;

	// ---- torso: the spine swells first, the ribs break out, then the spikes rise one by one along the back
	const spine = grp('g_spine', P('torso'), [0, 18, 2]);
	for (let k = 0; k < 6; k++) box(spine, [k % 2 ? 0.3 : -0.3, 13.6 + k * 2, 2.7], [2.6 - (k % 2) * 0.4, 1.6, 1.8], [0, 0, k % 2 ? 4 : -4], 'vertebra');
	box(spine, [2.3, 20.8, 2.6], [3.8, 4.8, 1.2], [0, -10, -8], 'blade');
	box(spine, [-2.1, 20.2, 2.5], [3.2, 4.0, 1.1], [0, 12, 10], 'blade');
	const ribs = grp('g_ribs', P('torso'), [0, 19, -1]);
	box(ribs, [0.2, 19.6, -2.7], [4.6, 7.2, 1.6], [0, 0, 3], 'sternum');
	for (let k = 0; k < 3; k++) {
		const y = 22.2 - k * 2.6;
		box(ribs, [3.4, y, -1.3], [2.6, 1.4, 3.8], [0, 14, -12 + k * 3], 'rib');
		box(ribs, [-3.3, y - 0.4, -1.2], [2.4, 1.3, 3.6], [0, -12, 10 - k * 4], 'rib');
		box(ribs, [4.9, y - 0.5, -2.2], [1.5, 1.1, 1.8], [0, 30, -22], 'rib_tip');
		if (k < 2) box(ribs, [-4.8, y - 1.1, -2.0], [1.3, 1.0, 1.6], [0, -26, 18], 'rib_tip');
	}
	box(ribs, [0.6, 16.4, -2.5], [6.2, 2.0, 1.5], [0, 0, -4], 'belly');
	box(ribs, [-0.4, 14.3, -2.4], [6.8, 2.2, 1.4], [0, 0, 3], 'belly');
	const backSpikes = [[23.4, [0.15, 1, 0.3], 13, 2.6], [21.4, [-0.35, 1, 0.6], 10, 2.3], [19.4, [0.4, 0.9, 0.8], 11, 2.3], [17.4, [-0.25, 0.7, 1], 7.5, 1.9], [15.4, [0.4, 0.5, 1], 6, 1.6]];
	backSpikes.forEach(([y, dir, len, t], k) => {
		const s = grp('g_back' + (k + 1), P('torso'), [k % 2 ? 0.3 : -0.3, y, 3.4]);
		spike(s, [k % 2 ? 0.3 : -0.3, y, 3.4], dir, len, t, 'back_spike');
	});
	const blade = grp('g_back_side', P('torso'), [3.2, 21.5, 3]);
	spike(blade, [3.2, 21.5, 3], [1, 0.8, 0.9], 7, 1.8, 'blade_spike');

	// ---- right shoulder: a huge mass of bone with three spikes, the biggest towering up and out
	const pr = grp('g_shoulder_r', P('torso'), [6, 23.5, 0]); // on the torso, not the arm: the arm swings under it
	box(pr, [7.0, 24.8, 0.2], [7.4, 4.8, 7.6], [0, 0, -10], 'pauldron');
	box(pr, [7.8, 22.0, 0], [6.0, 2.8, 7.0], [0, 0, -18], 'pauldron');
	box(pr, [4.2, 25.6, 0.4], [3.0, 2.0, 5.6], [0, 0, 8], 'pauldron');
	const prs = grp('g_shoulder_r_spikes', pr, [6.5, 26.5, 0]);
	spike(prs, [7.0, 26.8, 0.6], [0.45, 1, 0.2], 13, 2.8, 'shoulder_spike');
	spike(prs, [8.8, 25.2, -1.6], [1, 0.7, -0.35], 6.5, 2.0, 'shoulder_spike');
	spike(prs, [5.4, 26.2, 2.8], [0.3, 0.8, 1], 7, 1.9, 'shoulder_spike');
	spike(prs, [9.4, 23, 1.6], [1, 0.1, 0.5], 4, 1.4, 'shoulder_spike');
	// ---- left shoulder: smaller, a hooked horn
	const pl = grp('g_shoulder_l', P('torso'), [-6, 23.5, 0]);
	box(pl, [-6.3, 24.2, 0.4], [4.8, 3.2, 5.6], [0, 8, 12], 'pauldron');
	box(pl, [-7.0, 22.4, 0.2], [3.6, 2.0, 5.0], [0, 0, 20], 'pauldron');
	const pls = grp('g_shoulder_l_spikes', pl, [-7, 25.5, 0]);
	spike(pls, [-7.2, 25.4, 0.2], [-1, 0.9, 0.2], 6, 2.2, 'horn');
	spike(pls, [-11.0, 28.6, 0.9], [-0.2, 1, 0.4], 4, 1.2, 'horn');
	spike(pls, [-5.2, 25.6, 2.4], [-0.2, 0.6, 1], 3.5, 1.2, 'shoulder_spike');

	// ---- arms: bracers; the right forearm a cast of bone ending in claws, the left a club of a fist
	const br = grp('g_bracer_r', P('right_arm'), [6, 20, 0]);
	box(br, [6.1, 20.0, 0.1], [5.0, 3.4, 5.0], [0, 6, 0], 'bracer');
	const bl = grp('g_bracer_l', P('left_arm'), [-6, 20, 0]);
	box(bl, [-6.0, 19.8, 0.3], [4.8, 2.6, 4.8], [0, -10, 0], 'bracer');
	const gr = grp('g_gauntlet_r', P('right_forearm'), [6, 16, 0]);
	box(gr, [6.2, 14.6, 0], [5.6, 5.6, 5.6], [0, 8, 0], 'gauntlet');
	box(gr, [6.6, 12.6, -0.3], [6.2, 2.0, 6.0], [0, 8, -4], 'knuckle');
	spike(gr, [6.2, 17.2, 2.4], [0.2, 0.25, 1], 7, 2.0, 'elbow_spike');
	spike(gr, [8.8, 15.2, 0.4], [1, -0.2, 0.3], 3.5, 1.3, 'forearm_spike');
	const cl = grp('g_claws_r', P('right_forearm'), [6, 12, -1]);
	spike(cl, [7.9, 12, -2.0], [0.25, -1, -0.45], 6, 1.4, 'claw');
	spike(cl, [6.3, 11.8, -2.4], [0, -1, -0.55], 7.5, 1.5, 'claw');
	spike(cl, [4.7, 12, -2.0], [-0.25, -1, -0.4], 5.5, 1.4, 'claw');
	spike(cl, [4.4, 12.6, 0.6], [-0.7, -1, 0.1], 4, 1.2, 'claw');
	const fl = grp('g_fist_l', P('left_forearm'), [-6, 14, 0]);
	box(fl, [-6.0, 15.4, 0.2], [5.2, 4.2, 5.2], [0, -6, 0], 'gauntlet');
	box(fl, [-6.1, 11.2, -0.3], [6.8, 4.6, 6.8], [4, -4, 3], 'fist');
	for (const x of [-8.3, -6.1, -3.9]) spike(fl, [x, 10.6, -3.2], [x < -7 ? -0.25 : x > -5 ? 0.25 : 0, -0.25, -1], 3, 1.4, 'knuckle_spike');
	spike(fl, [-6.4, 17.2, 2.3], [-0.25, 0.35, 1], 5, 1.8, 'elbow_spike');

	// ---- legs: thigh plates, greaves with a knee spike, cloven feet of bone
	const tr = grp('g_thigh_r', P('right_leg'), [2, 11, 0]);
	box(tr, [2.1, 9.4, -0.4], [5.0, 4.6, 5.0], [0, 8, -4], 'thigh');
	spike(tr, [4.4, 11, 0.2], [1, 0.45, 0.25], 4.5, 1.6, 'hip_spike');
	const sr = grp('g_shin_r', P('right_shin'), [2, 6, 0]);
	box(sr, [2.0, 3.8, -0.3], [5.0, 5.0, 5.2], [0, 6, 0], 'greave');
	spike(sr, [2.0, 6.0, -2.6], [0.1, 0.7, -1], 5, 1.8, 'knee_spike');
	box(sr, [2.1, 0.8, -2.6], [5.0, 1.6, 3.4], [0, 0, 0], 'hoof');
	spike(sr, [3.3, 0.6, -4.2], [0.2, -0.15, -1], 2.4, 1.2, 'toe');
	spike(sr, [0.9, 0.6, -4.2], [-0.2, -0.15, -1], 2.0, 1.2, 'toe');
	const tl = grp('g_thigh_l', P('left_leg'), [-2, 11, 0]);
	box(tl, [-2.0, 9.8, 0.1], [4.6, 3.6, 4.8], [0, -6, 4], 'thigh');
	spike(tl, [-2.5, 9.2, 2.4], [-0.3, 0.25, 1], 5, 1.7, 'thigh_spike');
	const sl = grp('g_shin_l', P('left_shin'), [-2, 6, 0]);
	box(sl, [-2.0, 3.4, 0.0], [4.8, 5.0, 4.8], [0, -6, 0], 'greave');
	spike(sl, [-2.2, 4.4, -2.4], [-0.2, 0.25, -1], 3.6, 1.5, 'shin_spike');
	spike(sl, [-2.0, 1.4, 2.4], [0, -0.1, 1], 3, 1.4, 'heel_spike');
	box(sl, [-2.0, 0.8, -2.4], [4.8, 1.6, 3.2], [0, 0, 0], 'hoof');

	// ---- head: half encased: a cap and a back plate, the right cheek and jaw sealed, the left eye still free; a horn
	const hc = grp('g_skull', P('head'), [0, 30, 0]);
	box(hc, [0.4, 32.5, 0.8], [8.8, 1.8, 7.6], [0, 0, -3], 'cap');
	box(hc, [0, 28.6, 4.5], [8.6, 7.4, 1.2], [0, 0, 0], 'nape');
	box(hc, [4.6, 27.6, -0.4], [1.4, 5.6, 7.4], [0, 0, -4], 'cheek');
	box(hc, [-4.5, 29.6, 1.8], [1.2, 3.4, 4.2], [0, 0, 6], 'cheek');
	box(hc, [2.1, 24.9, -4.5], [4.4, 1.6, 1.3], [0, 0, 0], 'jaw');
	box(hc, [1.4, 30.6, -4.5], [5.6, 1.4, 1.4], [0, 0, -7], 'brow');
	for (const x of [0.6, 1.8, 3.0]) box(hc, [x, 25.9, -4.7], [0.6, 1.0, 0.6], [0, 0, 0], 'tooth');
	const hh = grp('g_horns', hc, [0, 33, 0]);
	spike(hh, [-2.8, 33, -0.4], [-0.55, 1, 0.25], 7.5, 2.0, 'head_horn');
	spike(hh, [3.0, 33, 0.6], [0.35, 1, 0.5], 4, 1.5, 'head_horn');
	spike(hh, [0.2, 33.2, 2.4], [0, 0.8, 1], 3.2, 1.3, 'crest');
	spike(hh, [-1.6, 32.6, 4.0], [-0.2, 0.5, 1], 2.6, 1.1, 'crest');
	return n;
}

const RIG = { body: [null, [0, 12, 0]], torso: ['body', [0, 24, 0]], head: ['body', [0, 24, 0]],
	right_arm: ['body', [5, 22, 0]], right_forearm: ['right_arm', [6, 18, 0]], left_arm: ['body', [-5, 22, 0]], left_forearm: ['left_arm', [-6, 18, 0]],
	right_leg: ['body', [1.9, 12, 0]], right_shin: ['right_leg', [1.9, 6, 0]], left_leg: ['body', [-1.9, 12, 0]], left_shin: ['left_leg', [-1.9, 6, 0]] };

if (OVG_MODE === 'build') {
	const old = ModelProject.all.find(p => p.name === 'bone_overgrowth');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = Project.model_identifier = Project.geometry_name = 'bone_overgrowth';
	Project.box_uv = false;
	const bones = {};
	for (const [name, [parent, origin]] of Object.entries(RIG)) bones[name] = grp(name, parent ? bones[parent] : null, origin);
	const n = growth(name => bones[name]);
	Canvas.updateAll();
	return n;
} else if (OVG_MODE === 'save') {
	const p = ModelProject.all.find(p => p.name === 'bone_overgrowth');
	p.select();
	Project.visible_box = [3, 3.2, 1.6];
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\bone_overgrowth.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
	Blockbench.writeFile(ASSETS + 'textures\\entity\\bone_overgrowth.png', { content: Texture.all[0].getDataURL(), savetype: 'image' });
	const path = ROOT + 'blockbench\\bone_overgrowth.bbmodel';
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.save_path = path;
	Project.saved = true;
	return 'saved';
} else if (OVG_MODE === 'anim') {
	// the painted UVs of the growth, by cube name
	const src = ModelProject.all.find(p => p.name === 'bone_overgrowth');
	src.select();
	const uvs = {}, tw = Texture.all[0].width, th = Texture.all[0].height;
	for (const c of Cube.all) { uvs[c.name] = {}; for (const f in c.faces) uvs[c.name][f] = c.faces[f].uv.slice(); }
	const old = ModelProject.all.find(p => p.name === 'bone_overgrowth_anim');
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	// the rig in a preview skin: the caster's body of skeleton_rip.bbmodel (free format already); its victim, the skeleton,
	// their texture and the clips go
	const rigPath = ROOT + 'blockbench\\skeleton_rip.bbmodel';
	loadModelFile({ content: read(rigPath), path: rigPath });
	Project.name = 'bone_overgrowth_anim';
	Project.save_path = '';
	Animation.all.slice().forEach(a => a.remove(false));
	for (const g of Group.all.slice().filter(g => /^(v_|victim|skeleton)/.test(g.name) && g.parent === 'root')) g.remove(false);
	for (const t of Texture.all.slice().filter(t => t.name !== 'event_horizon_preview')) t.remove(false);
	const skin = Texture.all[0];
	const t2 = Group.all.find(g => g.name === 'torso2'); // skeleton_rip names the caster's torso so; the rig's name is torso
	if (t2) t2.name = 'torso';
	const bone = new Texture({ name: 'bone_overgrowth' }).fromPath(ASSETS + 'textures\\entity\\bone_overgrowth.png').add(false);
	bone.uv_width = tw; bone.uv_height = th;
	const before = new Set(Cube.all.map(c => c.uuid));
	growth(name => Group.all.find(g => g.name === name));
	for (const c of Cube.all) {
		if (before.has(c.uuid)) { for (const f in c.faces) c.faces[f].texture = skin.uuid; continue; }
		const u = uvs[c.name];
		for (const f in c.faces) { c.faces[f].texture = bone.uuid; if (u && u[f]) c.faces[f].uv = u[f].slice(); }
	}
	Canvas.updateAll();
	const path = ROOT + 'blockbench\\bone_overgrowth_anim.bbmodel';
	Project.save_path = path;
	Blockbench.writeFile(path, { content: Codecs.project.compile() });
	Project.saved = true;
	return { cubes: Cube.all.length, textures: Texture.all.map(t => t.name + ' ' + t.uv_width + 'x' + t.uv_height) };
}
