// Blockbench preview of the Avatar-style vacuum (run via MCP eval_code: read this file, new AsyncFunction(src)()).
// Needs window.VR (tools/vacuum_ribbons.js) and window.PV_DIR (frame folder). Draws a dummy target, the caster's hand, the breath
// stream and the bubble with plain THREE objects on top of the open project, and writes PV_FRAMES png frames at 30 fps.
const S = 16; // px per block
const VR = window.VR, dir = window.PV_DIR, FR = window.PV_FRAMES || 96, BUBBLE_AT = 0.9;
const P = Preview.selected, cv = P.canvas;
for (const c of Cube.all) if (c.mesh) c.mesh.visible = false;
(window.PV_OBJ || []).forEach(o => Canvas.scene.remove(o));
const objs = window.PV_OBJ = [];
const addObj = o => { Canvas.scene.add(o); objs.push(o); o.frustumCulled = false; return o; };

// the dummy target: legs, body, head (a zombie-ish green), standing at the origin
const skin = new THREE.MeshLambertMaterial({ color: 0x5f8f55 }), cloth = new THREE.MeshLambertMaterial({ color: 0x3a6f8f });
const box = (w, h, d, x, y, z, m) => { const b = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), m); b.position.set(x, y, z); return b; };
const dummy = new THREE.Group();
dummy.add(box(3.6, 12, 3.6, -2, 6, 0, cloth), box(3.6, 12, 3.6, 2, 6, 0, cloth), box(8, 12, 4, 0, 18, 0, cloth), box(8, 8, 8, 0, 28, 0, skin));
dummy.add(box(4, 12, 4, -6, 18, -4, skin), box(4, 12, 4, 6, 18, -4, skin));
addObj(dummy);
const light = addObj(new THREE.HemisphereLight(0xffffff, 0x445566, 1.2));
// the caster's open hand, five blocks away (a pale marker)
const mouth = [0, 26 / S, 4.2 / S], hand = [0, 22 / S, 80 / S];
const handM = addObj(new THREE.Mesh(new THREE.SphereGeometry(1.6, 12, 8), new THREE.MeshLambertMaterial({ color: 0xe8c9a8 })));
handM.position.set(hand[0] * S, hand[1] * S, hand[2] * S);

// ribbon texture: band 0 of the vacuum texture
const img = new Image(); img.src = 'file:///C:/Users/v0mj/Pictures/Magic%20mod/src/main/resources/assets/maxi/textures/entity/wind/wind_vacuum.png?' + Date.now();
await new Promise(r => { img.onload = r; img.onerror = r; });
const tt = new THREE.Texture(img); tt.needsUpdate = true;
const rib = addObj(new THREE.Mesh(new THREE.BufferGeometry(), new THREE.MeshBasicMaterial({ map: tt, vertexColors: true, transparent: true, depthWrite: false, blending: THREE.AdditiveBlending, side: THREE.DoubleSide })));
const V0 = 1, V1 = 1 - 8 / img.height;

// the bubble: a smooth sphere lit only at its rim (a soap bubble of jade air), trembling
const bubbleMat = new THREE.ShaderMaterial({
	transparent: true, depthWrite: false, blending: THREE.AdditiveBlending, side: THREE.DoubleSide,
	uniforms: { k: { value: 0 } },
	vertexShader: 'varying vec3 vN; varying vec3 vV; void main(){ vec4 mv = modelViewMatrix * vec4(position,1.0); vN = normalize(normalMatrix*normal); vV = normalize(-mv.xyz); gl_Position = projectionMatrix*mv; }',
	fragmentShader: 'uniform float k; varying vec3 vN; varying vec3 vV; void main(){ float f = 1.0 - abs(dot(normalize(vN), normalize(vV))); float rim = pow(f, 3.0); vec3 c = mix(vec3(0.33,0.84,0.67), vec3(1.0), pow(f, 6.0)); gl_FragColor = vec4(c * (rim * 0.9 + 0.03) * k, 1.0); }'
});
const sph = new THREE.SphereGeometry(1, 64, 40), base = sph.attributes.position.array.slice();
const bubble = addObj(new THREE.Mesh(sph, bubbleMat));
const BC = [0, 17 / S, 0], BR = 1.45;

function ribbons(t, k) {
	const cam = P.camera.position, pos = [], uv = [], col = [], idx = [];
	for (const st of VR.stream(t, mouth, hand, k)) {
		if (st.len < 0.004 || st.alpha <= 0) continue;
		const b0 = pos.length / 3; let last = null;
		for (let j = 0; j < st.p.length; j++) {
			const p = st.p[j].map(v => v * S), q = st.p[Math.min(j + 1, st.p.length - 1)].map(v => v * S), o = st.p[Math.max(j - 1, 0)].map(v => v * S);
			const tg = new THREE.Vector3(o[0] - q[0], o[1] - q[1], o[2] - q[2]);
			const toC = new THREE.Vector3(cam.x - p[0], cam.y - p[1], cam.z - p[2]).normalize();
			let side = tg.lengthSq() > 1e-6 ? new THREE.Vector3().crossVectors(tg.normalize(), toC) : null;
			if (!side || side.lengthSq() < 1e-6) side = last || new THREE.Vector3(0, 1, 0); else side.normalize();
			last = side.clone();
			const sw = side.clone().multiplyScalar(st.w[j] * S);
			pos.push(p[0] + sw.x, p[1] + sw.y, p[2] + sw.z, p[0] - sw.x, p[1] - sw.y, p[2] - sw.z);
			const u = 0.49 * (1 - st.s[j] * st.tex);
			uv.push(u, V0, u, V1);
			col.push(st.alpha, st.alpha, st.alpha, st.alpha, st.alpha, st.alpha);
			if (j > 0) { const kk = b0 + 2 * j; idx.push(kk - 2, kk - 1, kk, kk - 1, kk + 1, kk); }
		}
	}
	const g = new THREE.BufferGeometry();
	g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
	g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
	g.setAttribute('color', new THREE.Float32BufferAttribute(col, 3));
	g.setIndex(idx);
	rib.geometry.dispose(); rib.geometry = g;
}
function bubbleAt(t) {
	const gr = VR.bubbleGrow(t - BUBBLE_AT), a = sph.attributes.position.array;
	for (let i = 0; i < a.length; i += 3) {
		const n = [base[i], base[i + 1], base[i + 2]], f = BR * gr * VR.bubbleWobble(n, t) * S;
		a[i] = BC[0] * S + n[0] * f; a[i + 1] = BC[1] * S + n[1] * f; a[i + 2] = BC[2] * S + n[2] * f;
	}
	sph.attributes.position.needsUpdate = true; sph.computeVertexNormals();
	bubbleMat.uniforms.k.value = Math.min(1, Math.max(0, (t - BUBBLE_AT) / 0.15));
}

P.camera.position.set(95, 42, 70); P.controls.target.set(0, 20, 34); P.camera.lookAt(0, 20, 34);
P.renderer.setClearColor(0x1d2430, 1);
for (let f = 0; f < FR; f++) {
	const t = f / 30;
	const k = Math.min(1, t / 0.3); // the pull comes on
	ribbons(t, k);
	bubbleAt(t);
	// the target struggles: a small shake once the bubble holds it
	const sh = t > BUBBLE_AT ? 0.4 : 0;
	dummy.position.set(Math.sin(t * 47) * sh, 0, Math.cos(t * 39) * sh);
	P.renderer.render(Canvas.scene, P.camera);
	if (dir) Blockbench.writeFile(dir + 'f' + String(f).padStart(3, '0') + '.png', { content: cv.toDataURL('image/png'), savetype: 'image' });
}
return 'frames ' + FR;
