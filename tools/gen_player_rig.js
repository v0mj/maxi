// The player rig for every Maxi player animation (replaces Player Animation Library): built in Blockbench and run through
// the Blockbench MCP eval_code (reads this file with Blockbench.read). The vanilla player model has no knees or elbows, so
// this rig splits every arm and leg in two (upper arm + forearm, thigh + shin, 6 px each, joints at the elbow and knee),
// with the player skin's own layout (64 x 64 box UV: base layer and the hat/jacket/sleeve/trouser overlay).
//
// Bone names and pivots are those of the old rigs (light_blade_swing.bbmodel and the others), so the pose generators key
// the same bones: body (hips, the whole figure turns about it), torso, head, right_arm/left_arm (shoulders), right_leg/
// left_leg (hips), right_item (the hand, now under the forearm), plus the new right_forearm/left_forearm (elbows) and
// right_shin/left_shin (knees). Axes: y up, the player faces -z, his right side is +x.
//
// Steps: builds the rig "player_rig" (classic 4 px arms), runs gen_blade_anim.js, gen_scythe_anim.js, gen_poses.js and
// gen_time_poses.js in it (RIG_EXPORT: they key the rig and skip their old PAL files), adds the empty "rest" clip, writes
// geo/player_rig.geo.json + animations/player_rig.animation.json + blockbench/player_rig.bbmodel, then builds the slim
// variant (3 px arms) and writes geo/player_rig_slim.geo.json (same bones, same animations).

const ROOT = 'C:\\Users\\v0mj\\Pictures\\Magic mod\\';
const ASSETS = ROOT + 'src\\main\\resources\\assets\\maxi\\';
const read = p => { let s; Blockbench.read([p], { readtype: 'text' }, f => { s = f[0].content; }); return s; };
const AF = Object.getPrototypeOf(async function () {}).constructor;

function grp(name, parent, origin) {
	const g = new Group({ name, origin, rotation: [0, 0, 0] });
	if (parent) g.addTo(parent); else g.addTo();
	g.init();
	return g;
}
function cube(g, from, size, uv, inflate) {
	const c = new Cube({ name: g.name + '_c', from, to: [from[0] + size[0], from[1] + size[1], from[2] + size[2]], origin: g.origin.slice(), box_uv: true, uv_offset: uv, inflate: inflate || 0 });
	c.addTo(g);
	c.init();
	return c;
}

async function build(name, slim) {
	const old = ModelProject.all.find(p => p.name === name);
	if (old) { old.select(); Project.saved = true; await old.close(true); }
	newProject(Formats.bedrock);
	Project.name = name;
	Project.model_identifier = name;
	Project.geometry_name = name;
	Project.box_uv = true;
	Project.texture_width = 64;
	Project.texture_height = 64;
	const w = slim ? 3 : 4;
	const body = grp('body', null, [0, 12, 0]);
	const torso = grp('torso', body, [0, 24, 0]);
	cube(torso, [-4, 12, -2], [8, 12, 4], [16, 16]);
	cube(torso, [-4, 12, -2], [8, 12, 4], [16, 32], 0.25);
	const head = grp('head', body, [0, 24, 0]);
	cube(head, [-4, 24, -4], [8, 8, 8], [0, 0]);
	cube(head, [-4, 24, -4], [8, 8, 8], [32, 0], 0.5);
	// arms: [side, name, skin uv, sleeve uv]
	for (const [s, side, skin, sleeve] of [[1, 'right', [40, 16], [40, 32]], [-1, 'left', [32, 48], [48, 48]]]) {
		const x0 = s > 0 ? 4 : -4 - w, cx = s * (4 + w / 2);
		const arm = grp(side + '_arm', body, [s * 5, 22, 0]);
		cube(arm, [x0, 18, -2], [w, 6, 4], skin);
		cube(arm, [x0, 18, -2], [w, 6, 4], sleeve, 0.25);
		const fore = grp(side + '_forearm', arm, [cx, 18, 0]);
		cube(fore, [x0, 12, -2], [w, 6, 4], [skin[0], skin[1] + 6]);
		cube(fore, [x0, 12, -2], [w, 6, 4], [sleeve[0], sleeve[1] + 6], 0.25);
		if (s > 0) grp('right_item', fore, [6, 12, -2]);
		// the pointing index finger (Fate's clips): 1 px wide, out of the hand's front edge; skin pixels from the hand's underside.
		// PlayerRigRenderer hides it in every other clip
		if (s > 0) {
			const f = cube(grp('right_finger', fore, [4.5, 12, -1.5]), [4.2, 9, -2], [1, 3, 1], [48, 16]);
			// every face from inside the hand's underside (it starts at 44 + arm width): box UV would run past it on slim arms
			const u = 45 + w;
			f.box_uv = false;
			for (const k in f.faces) f.faces[k].uv = k === 'up' || k === 'down' ? [u, 17, u + 1, 18] : [u, 16, u + 1, 19];
		}
	}
	// legs: [side, name, skin uv, trouser uv]
	for (const [s, side, skin, pants] of [[1, 'right', [0, 16], [0, 32]], [-1, 'left', [16, 48], [0, 48]]]) {
		const x0 = s > 0 ? -0.1 : -3.9;
		const leg = grp(side + '_leg', body, [s * 1.9, 12, 0]);
		cube(leg, [x0, 6, -2], [4, 6, 4], skin);
		cube(leg, [x0, 6, -2], [4, 6, 4], pants, 0.25);
		const shin = grp(side + '_shin', leg, [s * 1.9, 6, 0]);
		cube(shin, [x0, 0, -2], [4, 6, 4], [skin[0], skin[1] + 6]);
		cube(shin, [x0, 0, -2], [4, 6, 4], [pants[0], pants[1] + 6], 0.25);
	}
	// Joint caps. Box UV on a half limb takes its top and bottom faces from the rows just above its sides: for a forearm or
	// shin (uv shifted down 6) those are sleeve / upper-trouser rows, so the hand's underside and the bent elbow showed the
	// shirt colour. The caps get the limb's real ends from the skin instead: hand and elbow the arm's underside (skin), sole
	// the leg's underside, knee (shin top and thigh bottom) the leg's top (trousers).
	Canvas.updateAll();
	for (const c of Cube.all) {
		const g = c.parent && c.parent.name;
		const lower = /_(forearm|shin)$/.test(g), thigh = /_leg$/.test(g);
		if (!lower && !thigh) continue;
		const uv = Object.fromEntries(Object.entries(c.faces).map(([k, f]) => [k, f.uv.slice()]));
		const up6 = r => [r[0], r[1] - 6, r[2], r[3] - 6];
		c.box_uv = false;
		for (const k in uv) c.faces[k].uv = uv[k];
		if (/_forearm$/.test(g)) { c.faces.up.uv = up6(uv.down); c.faces.down.uv = up6(uv.down); }
		else if (/_shin$/.test(g)) { c.faces.up.uv = up6(uv.up); c.faces.down.uv = up6(uv.down); }
		else c.faces.down.uv = uv.up.slice();
	}
	Canvas.updateAll();
}

function writeGeo(name) {
	const geo = Codecs.bedrock.compile();
	Blockbench.writeFile(ASSETS + 'geo\\' + name + '.geo.json', { content: typeof geo === 'string' ? geo : JSON.stringify(geo, null, '\t') });
}

// GEO_ONLY: rewrite just the two geo files (a new bone), keeping the clips as they are
if (typeof GEO_ONLY !== 'undefined' && GEO_ONLY) {
	await build('player_rig', false); writeGeo('player_rig'); Project.saved = true; await Project.close(true);
	await build('player_rig_slim', true); writeGeo('player_rig_slim'); Project.saved = true; await Project.close(true);
	return 'geo only';
}

// ---- the classic rig, with every clip
await build('player_rig', false);
const GEN = ['gen_blade_anim.js', 'gen_scythe_anim.js', 'gen_poses.js', 'gen_time_poses.js'];
const made = {};
for (const g of GEN) made[g] = await new AF('const RIG_EXPORT = true;\n' + read(ROOT + 'tools\\' + g))();
// "rest": every bone at rest, to fade back into before the vanilla model takes over again
Animation.all.filter(a => a.name === 'rest').forEach(a => a.remove(false));
const rest = new Animation({ name: 'rest', length: 0.1, loop: 'hold', snapping: 40 }).add(false);
for (const g of Group.all) if (!g.name.startsWith('right_item'))
	rest.getBoneAnimator(g).addKeyframe({ channel: 'rotation', time: 0, interpolation: 'linear', data_points: [{ x: 0, y: 0, z: 0 }] });
rest.getBoneAnimator(Group.all.find(g => g.name === 'body')).addKeyframe({ channel: 'position', time: 0, interpolation: 'linear', data_points: [{ x: 0, y: 0, z: 0 }] });
writeGeo('player_rig');
Blockbench.writeFile(ASSETS + 'animations\\player_rig.animation.json', { content: JSON.stringify(Animator.buildFile(), null, '\t') });
const path = ROOT + 'blockbench\\player_rig.bbmodel';
Blockbench.writeFile(path, { content: Codecs.project.compile() });
Project.save_path = path;
Project.saved = true;
const clips = Animation.all.length;

// ---- the slim rig: same bones, 3 px arms, its geometry only
await build('player_rig_slim', true);
writeGeo('player_rig_slim');
Project.saved = true;
await Project.close(true);
ModelProject.all.find(p => p.name === 'player_rig').select();
return { clips, made: Object.fromEntries(Object.entries(made).map(([k, v]) => [k, Array.isArray(v) ? v.length : Object.keys(v.clips || v).length])) };
