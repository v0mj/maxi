// Vakuum (Avatar style): the maths of the effect, shared by the Blockbench preview (tools/preview_vacuum.js) and the game
// (the Java renderer mirrors it line for line). Everything is a pure function of time, so no state has to be kept.
//
// stream(t, mouth, hand): the breath sucked out of the target's mouth. SLOTS wisps; each sends one stroke per cycle along an arc
// from the mouth to the caster's hand, every cycle on a new arc (its own bulge). A stroke leaves the mouth head first, speeds up
// toward the hand, its tail whipping, and is swallowed by the hand tail last.
// bubbleGrow / bubbleWobble: the vacuum bubble round the target: grows out of nothing with a little overshoot, then its surface
// trembles. Units: blocks.
const VR = (() => {
	const SLOTS = 20, M = 20;
	const fract = x => x - Math.floor(x);
	const hash = (i, c, k) => fract(Math.sin(i * 12.9898 + c * 78.233 + k * 37.719) * 43758.5453);
	const norm = v => { const l = Math.hypot(v[0], v[1], v[2]) || 1; return [v[0] / l, v[1] / l, v[2] / l]; };
	const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
	const add = (a, b, k = 1) => [a[0] + b[0] * k, a[1] + b[1] * k, a[2] + b[2] * k];
	/** The strokes alive at time t (seconds): [{ p: [[x,y,z]...M], w: [width...], s: [0 head .. 1 tail], alpha, tex }]. k: strength 0..1. */
	function stream(t, mouth, hand, k = 1) {
		const out = [];
		const ax = [hand[0] - mouth[0], hand[1] - mouth[1], hand[2] - mouth[2]], dist = Math.hypot(ax[0], ax[1], ax[2]);
		const fwd = norm(ax), e1 = norm(cross(fwd, Math.abs(fwd[1]) > 0.9 ? [1, 0, 0] : [0, 1, 0])), e2 = cross(fwd, e1);
		const mid = add(mouth, ax, 0.5);
		for (let i = 0; i < SLOTS; i++) {
			const T = 0.55 + 0.35 * hash(i, 0, 1), cyc = t / T + hash(i, 0, 2), c = Math.floor(cyc), a = cyc - c;
			// this cycle's arc: bulges out sideways and a little up, never the same twice
			const ang = hash(i, c, 3) * Math.PI * 2, bulge = dist * (0.08 + 0.2 * hash(i, c, 4));
			const side = add([e1[0] * Math.cos(ang), e1[1] * Math.cos(ang), e1[2] * Math.cos(ang)], e2, Math.sin(ang));
			const ctrl = add(add(mid, side, bulge), [0, 1, 0], dist * 0.08);
			const nrm = norm(cross(fwd, side));
			const L = 0.3 + 0.25 * hash(i, c, 5), W0 = (0.07 + 0.05 * hash(i, c, 6)) * (0.4 + 0.6 * k);
			const f1 = hash(i, c, 7) * 6.283, f2 = hash(i, c, 8) * 6.283;
			const Q = u => { const v = 1 - u; return [v * v * mouth[0] + 2 * u * v * ctrl[0] + u * u * hand[0], v * v * mouth[1] + 2 * u * v * ctrl[1] + u * u * hand[1], v * v * mouth[2] + 2 * u * v * ctrl[2] + u * u * hand[2]]; };
			const uh = (1 + L) * Math.pow(a, 1.4), ut = Math.max(uh - L, 0);
			const p = [], w = [], s = [];
			const len = (uh - ut) * dist;
			for (let j = 0; j < M; j++) {
				const sj = j / (M - 1), u = Math.min(uh + (ut - uh) * sj, 1);
				const q = Q(u);
				// the tail whips: a wave swims down the stroke, growing toward the tail; calm at the mouth and in the hand
				const A = 0.14 * Math.pow(sj, 1.3) * Math.sin(Math.PI * u) * Math.min(1, (uh - ut) / L);
				const o1 = A * Math.sin(8 * sj - 12 * t + f1), o2 = 0.6 * A * Math.sin(5 * sj - 9 * t + f2);
				p.push(add(add(q, nrm, o1), side, o2));
				const d0 = sj * len;
				w.push(W0 * Math.sqrt(Math.min(1, d0 / (W0 * 1.5))) * Math.pow(1 - sj, 0.9) * (0.6 + 0.4 * Math.sin(Math.PI * u)));
				s.push(sj);
			}
			const alpha = k * Math.min(1, a / 0.05) * Math.min(1, (1 + L - uh) / 0.08 + 0.2);
			out.push({ p, w, s, alpha, len: uh - ut, tex: Math.min(1, (uh - ut) / L) });
		}
		return out;
	}
	/** The bubble's radius factor a time `age` after it began to form (0 -> overshoot -> 1). */
	function bubbleGrow(age) {
		if (age <= 0) return 0;
		const x = Math.min(age / 0.35, 1), c1 = 1.9, c3 = c1 + 1;
		return 1 + c3 * Math.pow(x - 1, 3) + c1 * Math.pow(x - 1, 2); // ease out back
	}
	/** How far the bubble's surface stands out at unit direction n, time t (a factor near 1: slow trembling lobes). */
	function bubbleWobble(n, t) {
		return 1 + 0.035 * Math.sin(3 * n[0] + 2.1 * t) * Math.sin(3 * n[1] - 1.7 * t) + 0.025 * Math.sin(4 * n[2] + 2.9 * t);
	}
	return { stream, bubbleGrow, bubbleWobble, SLOTS, M };
})();
