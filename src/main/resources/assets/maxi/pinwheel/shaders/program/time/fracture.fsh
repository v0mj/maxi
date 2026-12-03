// Time fracture material (fragment): the cracks of broken time. docs/time-style.md.
//  Sampler0 = the model's _glow mask: black = nothing, white/ultramarine = crack light.
//  Glow pulses slowly (period ~3 s). Chromatic edge: the mask is sampled one screen pixel (x2) to the left and right;
//  the left sample is added as a blue fringe, the right one as a red fringe (35 %), the "wrong time" signature.
//  Vertex colour rgb tints, vertex alpha is the life (1 = whole, 0 = gone): hash noise cuts the mask away,
//  with a white rim at the cut edge. Output alpha is 1 (additive and bloom types ignore/need it).
uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float GameTime;
uniform float FogStart;
uniform float FogEnd;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;
in vec3 viewNormal;

out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float luma(vec4 m) { return max(m.r, max(m.g, m.b)); }

void main() {
    vec4 mask = texture(Sampler0, texCoord0);
    // one screen pixel (x2) in uv space, along screen x
    vec2 off = dFdx(texCoord0) * 2.0;
    vec4 mL = texture(Sampler0, texCoord0 - off);
    vec4 mR = texture(Sampler0, texCoord0 + off);
    float here = luma(mask);
    float fringeL = max(luma(mL) - here, 0.0);
    float fringeR = max(luma(mR) - here, 0.0);
    if (here < 0.01 && fringeL < 0.01 && fringeR < 0.01) discard;

    float t = GameTime * 1200.0; // seconds
    float pulse = 0.78 + 0.22 * sin(t * 6.2831853 / 3.0);

    float life = vertexColor.a;
    float d = hash(floor(texCoord0 * 64.0));
    if (life < 0.999 && d > life + 0.001) discard;
    float rim = life < 0.999 ? 1.0 - smoothstep(0.0, 0.12, life - d) : 0.0;

    vec3 tint = vertexColor.rgb;
    vec3 col = mask.rgb * tint * pulse;
    col += vec3(0.05, 0.25, 1.0) * fringeL * 0.35 * pulse; // blue fringe, left
    col += vec3(1.0, 0.12, 0.2) * fringeR * 0.35 * pulse;  // red fringe, right
    col += vec3(0.95, 0.96, 1.0) * rim * 0.9;               // white rim where it dissolves

    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    col = min(col * fog, vec3(1.0)) * ColorModulator.rgb;
    fragColor = vec4(col, 1.0);
}
