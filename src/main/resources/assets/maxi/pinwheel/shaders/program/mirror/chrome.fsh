// Mirror chrome material (fragment): liquid chrome, never glass. docs/superpowers/plans/2026-12-03-mirror-path.md.
//  No environment texture: the reflected view direction is mapped to a made-up sky. Above the horizon the sky runs from the
//  haze colour (fog) to the biome/time sky colour and on to white overhead, with a few soft cloud banks and three hard white
//  streaks (a vertical smear in the sky); below it a dark steel ground with a faint tone. The horizon is a hard line.
//  The silver gets a cold cyan rim (#8FE3FF) as a thin accent. A world-space ripple tilts the normal (ChromeState.x scales it),
//  which makes the surface liquid: the horizon, the streaks and the rim all swim.
//
//  Sampler0 only gives the alpha cutout and a faint luminance detail (max 15 %).
//  Vertex colour: rgb tints, alpha is the life (1 = whole, 0 = gone): hash noise eats the metal away from its thin edges first
//  and a bright cyan edge marks the front.
//  ChromeState  x liquid, y form (0..1), z form base y (camera relative), w form height in blocks (<= 0: no form front).
//               Fragments above the front are cut away (the metal rises from the base / sinks into it), with a bright edge.
//  ChromeSky    rgb sky colour overhead, w day factor (1 day, 0 night).
//  ChromeHoleA  xyz hole centre (camera relative), w radius: fragments inside are discarded; a bright raised rim marks the edge.
//  ChromeHoleB  x closing (0 just opened .. 1 shut): the rim brightens as the hole closes.
//  A zero vertex normal marks a bead (the mercury_drop particle): the sphere normal comes from the quad's uv.
uniform sampler2D Sampler0;
uniform mat4 ModelViewMat;
uniform vec4 ColorModulator;
uniform vec4 FogColor;
uniform float FogStart;
uniform float FogEnd;
uniform float GameTime;
uniform vec4 ChromeState;
uniform vec4 ChromeSky;
uniform vec4 ChromeHoleA[16];
uniform vec4 ChromeHoleB[16];
uniform int ChromeHoleCount;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;
in vec3 viewNormal;
in vec3 relPos;
in vec3 wavePos;
in float lightLevel;

out vec4 fragColor;

const float K = 0.0981747704; // 2 pi / 64
const vec3 CYAN = vec3(0.5608, 0.8902, 1.0);

float sq(float x) { return x * x; }
float hash(vec3 p) { return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453); }
float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(mix(hash(i), hash(i + vec3(1.0, 0.0, 0.0)), u.x), mix(hash(i + vec3(0.0, 1.0, 0.0)), hash(i + vec3(1.0, 1.0, 0.0)), u.x), u.y),
        mix(mix(hash(i + vec3(0.0, 0.0, 1.0)), hash(i + vec3(1.0, 0.0, 1.0)), u.x), mix(hash(i + vec3(0.0, 1.0, 1.0)), hash(i + vec3(1.0, 1.0, 1.0)), u.x), u.y),
        u.z);
}

// the ripple: the gradient of a few travelling waves (integer multiples of 2 pi / 64, so it is periodic and exact)
vec3 ripple(vec3 p, float t) {
    vec3 q = p * K;
    vec3 d1 = vec3(83.0, 17.0, 41.0);
    vec3 d2 = vec3(-37.0, 29.0, 91.0);
    vec3 d3 = vec3(61.0, -23.0, -57.0);
    vec3 d4 = vec3(23.0, 11.0, -17.0);
    return cos(dot(q, d1) + t * 2.3) * d1
        + cos(dot(q, d2) + t * 1.7) * d2 * 0.8
        + cos(dot(q, d3) - t * 2.9) * d3 * 0.6
        + cos(dot(q, d4) + t * 1.1) * d4 * 2.2;
}

// a hard vertical streak in the sky: one azimuth, one width
float streak(float az, float c, float w) {
    float da = abs(mod(az - c + 3.14159265, 6.28318531) - 3.14159265);
    return 1.0 - smoothstep(w * 0.4, w, da);
}

// the made-up world the metal reflects (d: world direction, y up)
vec3 chromeEnv(vec3 d) {
    float h = d.y + 0.09; // the horizon sits low: metal seen from eye height still catches a band of sky
    float day = ChromeSky.w;
    float az = atan(d.x, d.z);

    // sky: haze at the horizon, the sky colour higher up, white overhead
    vec3 haze = mix(FogColor.rgb, vec3(1.0), 0.2) * (0.4 + 0.5 * day);
    vec3 zenith = ChromeSky.rgb * (0.55 + 0.6 * day);
    float up = clamp(h, 0.0, 1.0);
    vec3 sky = mix(haze, zenith, smoothstep(0.0, 0.65, up));
    sky += vec3(0.55) * smoothstep(0.7, 1.0, up) * (0.3 + 0.7 * day);
    // a bright bank just above the horizon and soft cloud bands
    sky += vec3(1.0, 0.98, 0.93) * exp(-sq(h / 0.018)) * 0.9 * (0.3 + 0.7 * day);
    float bank = smoothstep(0.12, 0.3, h) * (1.0 - smoothstep(0.3, 0.55, h)) * (0.55 + 0.45 * sin(az * 3.0 + 1.0));
    sky += vec3(0.9, 0.95, 1.0) * bank * 0.4 * day;
    // three hard white streaks
    float env = smoothstep(-0.2, 0.08, h) * (1.0 - smoothstep(0.75, 0.97, h));
    float st = streak(az, 0.7, 0.05) + streak(az, 2.4, 0.032) * 0.85 + streak(az, -1.9, 0.065) * 0.7;
    sky += vec3(1.0) * st * env * (0.5 + 1.1 * day);

    // ground: dark steel with a faint tone from the haze, darker the further down
    vec3 tone = FogColor.rgb * 0.2 + vec3(0.07, 0.075, 0.09);
    vec3 ground = mix(tone * (0.45 + 0.55 * day), vec3(0.02, 0.022, 0.028), smoothstep(0.0, 0.9, -h));
    ground += vec3(0.6, 0.65, 0.7) * exp(-sq(h / 0.03)) * 0.3 * day;

    // the horizon is a hard line
    return mix(ground, sky, smoothstep(-0.006, 0.006, h));
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    if (tex.a < 0.1) discard;

    float t = GameTime * 1200.0; // seconds

    // holes (mastery): fragments inside a sphere are gone, the edge is a thin bright raised rim
    float holeRim = 0.0;
    for (int i = 0; i < 16; i++) {
        if (i >= ChromeHoleCount) break;
        vec4 hole = ChromeHoleA[i];
        float dist = distance(relPos, hole.xyz);
        if (dist < hole.w) discard;
        float closing = ChromeHoleB[i].x;
        float rimW = 0.03 + 0.025 * closing;
        holeRim = max(holeRim, (1.0 - smoothstep(hole.w, hole.w + rimW, dist)) * (0.75 + 0.25 * closing));
    }

    // form front (rising from / sinking into the base) with a bright edge
    float edge = 0.0;
    if (ChromeState.w > 0.001 && ChromeState.y < 0.9999) {
        float h01 = (relPos.y - ChromeState.z) / ChromeState.w;
        float fn = noise3(wavePos * 3.0 + vec3(0.0, t * 1.2, 0.0));
        float front = mix(-0.1, 1.1, ChromeState.y) + (fn - 0.5) * 0.1 + 0.02 * sin((wavePos.x + wavePos.z) * 14.0 + t * 4.0);
        float fd = front - h01;
        if (fd < 0.0) discard;
        edge = 1.0 - smoothstep(0.0, 0.035, fd);
    }

    // dissolve by vertex alpha (life), like the other materials
    float life = vertexColor.a;
    if (life < 0.999) {
        float dn = noise3(vec3(floor(texCoord0 * 64.0) * 0.37, t * 0.3));
        if (dn > life + 0.001) discard;
        edge = max(edge, 1.0 - smoothstep(0.0, 0.1, life - dn));
    }

    // normal: a bead (zero normal) is a sphere in the quad, everything else uses the vertex normal
    bool bead = dot(viewNormal, viewNormal) < 0.00001;
    vec3 v = normalize(viewPos);
    vec3 n;
    if (bead) {
        vec2 p = texCoord0 * 2.0 - 1.0;
        float r2 = dot(p, p);
        if (r2 > 1.0) discard;
        n = vec3(p.x, p.y, sqrt(1.0 - r2));
    } else {
        n = normalize(viewNormal);
        if (dot(n, -v) < 0.0) n = -n;
    }
    // seen from inside (the far wall seen through a hole): the same metal, darker
    bool inside = ChromeHoleCount > 0 && !bead && dot(normalize(viewNormal), -v) < 0.0;

    mat3 inv = transpose(mat3(ModelViewMat));
    vec3 nw = inv * n;
    if (!bead) {
        vec3 bend = vec3(noise3(wavePos * 2.6 + vec3(0.0, t * 0.05, 0.0)), noise3(wavePos * 2.6 + vec3(5.2, 1.3, t * 0.05)), noise3(wavePos * 2.6 + vec3(9.7, t * 0.05, 3.1))) - 0.5;
        nw = normalize(nw + bend * (0.02 + 0.26 * clamp(ChromeState.x * ChromeState.x, 0.0, 1.0)) + ripple(wavePos, t) * K * 0.011 * ChromeState.x);
    }
    vec3 vw = inv * v;
    vec3 rw = reflect(vw, nw);

    vec3 col = chromeEnv(rw);
    // a tiny hot glint on a bead
    if (bead) col += vec3(1.0) * pow(max(dot(n, normalize(vec3(-0.4, 0.7, 0.6))), 0.0), 48.0) * 0.9;

    // the cold rim: a thin accent where the surface turns away
    float ndv = clamp(dot(n, -v), 0.0, 1.0);
    float rim = smoothstep(0.58, 1.0, 1.0 - ndv);
    col = mix(col, CYAN, rim * 0.5);
    col += CYAN * rim * rim * 0.3;

    // silver, a touch cold; the texture only adds up to 15 % luminance detail; tint from the vertex colour
    col *= vec3(0.95, 0.975, 1.0);
    float lum = dot(tex.rgb, vec3(0.299, 0.587, 0.114));
    col *= 1.0 + 0.15 * (lum - 0.5) * 2.0;
    col *= vertexColor.rgb;

    // darker in the dark: the metal reflects the world, and the world is dim down here
    col *= mix(0.3, 1.0, smoothstep(0.05, 0.9, lightLevel));

    if (inside) col *= 0.4;
    col = mix(col, vec3(0.92, 0.98, 1.0), holeRim);
    col += CYAN * holeRim * 0.4;
    col = mix(col, mix(CYAN, vec3(1.0), 0.45), clamp(edge, 0.0, 1.0) * 0.85);

    float fog = smoothstep(FogStart, FogEnd, length(viewPos));
    col = mix(col, FogColor.rgb, fog);
    fragColor = vec4(min(col, vec3(1.0)) * ColorModulator.rgb, 1.0);
}
