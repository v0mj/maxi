// Bone shockwave (post pass, runs after the world is drawn and before the GUI): up to four expanding pressure rings bend
// the picture outward by a few pixels, with a hairline of colour split on the ring. Strength fades in Java (ShockwaveClient).
//  WaveN.xy = ring centre (uv), WaveN.z = ring radius (uv, height units), WaveN.w = peak displacement (uv). w = 0: unused.
uniform sampler2D DiffuseSampler0;
uniform vec2 OutSize;
uniform vec4 Wave0;
uniform vec4 Wave1;
uniform vec4 Wave2;
uniform vec4 Wave3;

in vec2 texCoord;

out vec4 fragColor;

const float MAX_OFFSET = 0.0105; // uv; with the colour split the picture never moves more than ~0.012
const float SPLIT = 0.14;        // red leads, blue trails: 14 % of the offset

vec2 push(vec4 w, vec2 uv, float aspect) {
    if (w.w <= 0.0) return vec2(0.0);
    vec2 d = (uv - w.xy) * vec2(aspect, 1.0); // aspect-corrected: the ring is round on screen
    float dist = length(d);
    float width = max(0.012, 0.16 * w.z);
    float x = (dist - w.z) / width;
    float ring = exp(-x * x);
    if (ring < 0.003 || dist < 1e-5) return vec2(0.0);
    // sample from the inside: the picture bulges outward at the ring
    return -(d / dist) / vec2(aspect, 1.0) * ring * w.w;
}

void main() {
    float aspect = OutSize.x / max(OutSize.y, 1.0);
    vec2 off = push(Wave0, texCoord, aspect) + push(Wave1, texCoord, aspect) + push(Wave2, texCoord, aspect) + push(Wave3, texCoord, aspect);
    float m = length(off);
    if (m > MAX_OFFSET) off *= MAX_OFFSET / m;

    vec2 lo = vec2(0.0005), hi = vec2(0.9995);
    vec4 g = texture(DiffuseSampler0, clamp(texCoord + off, lo, hi));
    float r = texture(DiffuseSampler0, clamp(texCoord + off * (1.0 + SPLIT), lo, hi)).r;
    float b = texture(DiffuseSampler0, clamp(texCoord + off * (1.0 - SPLIT), lo, hi)).b;
    fragColor = vec4(r, g.g, b, g.a);
}
