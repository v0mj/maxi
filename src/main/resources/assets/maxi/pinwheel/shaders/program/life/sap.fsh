// Life sap material (fragment), drawn additively over the solid model. docs/life-style.md.
//  Sampler0 = the model's _glow mask: black = nothing.
//    alpha 255 -> sap vein / knot / heart: steady light, a slow wave of brightness climbs the veins (up in UV-y,
//                 one texel at a time, no blur) and the whole sap pulses slowly (~3 s);
//    alpha 128 -> pollen haze: a faint shimmer.
//  Vertex colour rgb tints, vertex alpha is the life (1 = full, 0 = gone). Below 1 the mask goes from the tips in:
//  the order follows the mask's own brightness (sap palette core #F2FFE8 -> edge #3FAE3A, so pale cores stay
//  longest and dark vein ends go first; the haze goes before any vein), with a little texel noise and a pale
//  green edge (#C8FF9A) where it is going. Rising alpha (growing in) fills the same way, heart first.
//  Output never exceeds the mask colour times the tint (no hidden gain).
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float GameTime;
uniform float FogStart;
uniform float FogEnd;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;

out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

void main() {
    vec4 mask = texture(Sampler0, texCoord0);
    if (mask.a < 0.1 || max(mask.r, max(mask.g, mask.b)) < 0.02) discard;
    float t = GameTime * 1200.0; // seconds
    vec2 px = floor(texCoord0 * vec2(textureSize(Sampler0, 0))); // texel-locked, keeps the pixel look
    float vein = step(0.75, mask.a);

    // sap flow: a soft band that climbs ~3 texels per second, each column a few texels out of step
    float jitter = floor(hash(vec2(px.x, 7.0)) * 4.0);
    float wave = 0.5 + 0.5 * sin(6.2831853 * (px.y + jitter + t * 3.0) / 14.0);
    float flow = wave * wave * wave;
    float pulse = 0.85 + 0.15 * sin(t * 6.2831853 / 3.0);
    float veinBody = (0.6 + 0.25 * flow) * pulse;
    float hazeBody = 0.22 * (0.8 + 0.2 * sin(t * 1.3 + hash(px) * 6.2831853));
    float body = mix(hazeBody, veinBody, vein);

    // life: the mask leaves from the tips (dark vein ends) to the heart (pale core)
    float life = vertexColor.a;
    float rank = clamp((dot(mask.rgb, vec3(0.2126, 0.7152, 0.0722)) - 0.5) * 2.0, 0.0, 1.0);
    float d = 0.8 * (1.0 - rank) + 0.2 * hash(px + 31.0);
    if (vein < 0.5) d = max(d, 0.9);
    if (life < 0.999 && d >= life) discard;
    float edge = life < 0.999 ? 1.0 - smoothstep(0.0, 0.1, life - d) : 0.0;

    vec3 base = mask.rgb * vertexColor.rgb;
    vec3 col = mix(base * body, vec3(0.784, 1.0, 0.604), edge);
    col = min(col, base);
    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    fragColor = vec4(col * fog * ColorModulator.rgb, 1.0);
}
