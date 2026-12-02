// Decay corruption material (fragment). docs/decay-style.md.
//  Sampler0 = the model's _glow mask: black = nothing. Mask alpha picks the look:
//    alpha 255 -> veins / cracks / eyes / cores: a heartbeat that travels along the veins (texture v) plus a slow creep;
//    alpha ~128 -> smoke / spore volume: dense, bright centre and a soft rim (inverse fresnel), slowly churning.
//  Vertex colour rgb tints, vertex alpha is the life (1 = whole, 0 = gone): creep noise eats it from the thin parts first,
//  with a sickly-yellow edge where it burns away. Drawn additively (veins) or translucent (decay/smoke): the alpha output
//  is the smoke's opacity and is ignored by the additive type. Output never exceeds mask colour x tint.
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
    vec2 px = floor(texCoord0 * 64.0);
    float creep = noise(px * 0.22 + vec2(t * 0.15, -t * 0.35));
    float grain = noise(px * 0.8 + vec2(-t * 0.2, t * 0.1));

    // heartbeat: a sharp double pulse (lub-dub) every ~1.3 s, travelling along the veins
    float phase = fract(t * 0.75 - texCoord0.y * 3.0 - texCoord0.x * 1.3);
    float beat = exp(-pow((phase - 0.08) * 26.0, 2.0)) + 0.6 * exp(-pow((phase - 0.22) * 26.0, 2.0));
    float vein = 0.55 + 0.25 * creep + 0.45 * beat;

    float fres = 1.0 - abs(dot(normalize(viewNormal), normalize(-viewPos)));
    float smoke = clamp((1.0 - mask.a) * 2.0, 0.0, 1.0);
    float volume = (0.85 - 0.55 * fres) * (0.75 + 0.35 * creep);
    float body = mix(vein, volume, smoke);

    float life = vertexColor.a;
    float d = creep * 0.7 + grain * 0.3;
    if (life < 0.999 && d > life + 0.001) discard;
    float edge = life < 0.999 ? 1.0 - smoothstep(0.0, 0.1, life - d) : 0.0;

    vec3 col = mask.rgb * vertexColor.rgb * body + vec3(0.79, 0.71, 0.35) * edge * 0.7;
    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    col = min(col * fog, vec3(1.0)) * ColorModulator.rgb;
    // smoke opacity follows the painted density (bright centre of each puff face, fading to its edges)
    float dens = clamp(max(mask.r, max(mask.g, mask.b)) / 0.36, 0.0, 1.0);
    float alpha = mix(1.0, clamp(volume * dens * 0.9 * fog, 0.0, 0.85), smoke);
    fragColor = vec4(col, alpha);
}
