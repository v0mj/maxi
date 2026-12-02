// Bone spectral material (fragment), drawn additively over the solid model.
//  Sampler0 = the model's _glow mask: black = nothing, colour = emissive. Mask alpha picks the look:
//    alpha 255 -> rune / core: steady light with a slow scrolling shimmer;
//    alpha 128 -> spectral ghost: faint body, bright fresnel rim (skull swarm, sovereign spirit).
//  Vertex colour rgb tints, vertex alpha is the life (1 = whole, 0 = dissolved): noise eats the glow, with a
//  bright edge where it is burning away. Output never exceeds the mask colour times the tint (no hidden gain).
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
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);
}

void main() {
    vec4 mask = texture(Sampler0, texCoord0);
    if (max(mask.r, max(mask.g, mask.b)) < 0.01) discard;
    float t = GameTime * 1200.0; // seconds
    vec2 px = floor(texCoord0 * 64.0); // texel-locked, keeps the pixel look
    float shimmer = noise(px * 0.35 + vec2(0.0, -t * 1.6));
    float grain = noise(px * 0.9 + vec2(t * 0.3, 0.0));

    float fres = 1.0 - abs(dot(normalize(viewNormal), normalize(-viewPos)));
    float ghost = 1.0 - mask.a;                  // 0 rune, ~0.5 ghost
    float rune = 0.78 + 0.22 * shimmer;
    float rim = pow(fres, 2.2);
    float body = mix(rune, 0.25 + 1.1 * rim, clamp(ghost * 2.0, 0.0, 1.0));

    // dissolve
    float life = vertexColor.a;
    float d = grain * 0.85 + shimmer * 0.15;
    if (d > life + 0.001 && life < 0.999) discard;
    float edge = life < 0.999 ? 1.0 - smoothstep(0.0, 0.08, life - d) : 0.0;

    vec3 col = mask.rgb * vertexColor.rgb * body + vec3(0.75, 0.95, 1.0) * edge * 0.6;
    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    col = min(col * fog, vec3(1.0)) * ColorModulator.rgb;
    fragColor = vec4(col, 1.0);
}
