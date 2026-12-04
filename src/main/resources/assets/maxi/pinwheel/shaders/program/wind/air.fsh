// Wind air material (fragment): moving air you can see, never glass or stone.
// docs/superpowers/plans/2026-12-03-wind-path.md, "The air material". Smooth ramps only: no noise, no dither.
//  Sampler0 = the model's painted texture: air white streaks running into pale jade, alpha = the streak's shape.
//  Sampler1 = the model's _glow mask: the jade core (rgb colour, alpha strength). Emissive, pulses slightly.
//  Sampler2 = lightmap (bound for the vertex shader: the air takes a little world light, the core none).
//  Vertex colour:
//    r = core strength (0 no core .. 1 full),
//    g = flow speed (0 still .. 1 fast): the texture is sampled twice more, scrolled along U by time and by time x 1.7,
//        and the two are blended, so the streaks stream along the shape (the silhouette stays the unscrolled one),
//    b = Fresnel strength (1 = clear head-on ~0.15, dense at grazing angles ~0.9; 0 = dense ~0.95, the storm cloud),
//    a = life (1 whole .. 0 gone): below 1 the air disperses along smooth bands that run across the streaks, thin ends
//        first, with a soft white edge where it goes. Rising life (forming) fills back the same way.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform vec4 ColorModulator;
uniform float GameTime;
uniform float FogStart;
uniform float FogEnd;

in vec4 vertexColor;
in vec2 texCoord0;
in vec3 viewPos;
in vec3 viewNormal;
in float lightLevel;

out vec4 fragColor;

const vec3 AIR = vec3(0.949, 1.0, 0.980);    // #F2FFFA
const vec3 PALE = vec3(0.659, 0.941, 0.847); // #A8F0D8
const float TAU = 6.2831853;

void main() {
    vec4 base = texture(Sampler0, texCoord0);
    vec4 glow = texture(Sampler1, texCoord0);
    float t = GameTime * 1200.0; // seconds (wraps once a game day)

    // disperse: smooth bands across the streaks (along U, gently bent along V), thin (low alpha) ends go first
    float life = vertexColor.a;
    float vis = 1.0, edge = 0.0;
    if (life < 0.999) {
        float band = 0.5 + 0.5 * sin(TAU * texCoord0.x * 20.0 + 2.0 * sin(TAU * texCoord0.y * 7.0));
        float d = 0.6 * band + 0.4 * (1.0 - base.a);
        float k = life * 1.2 - d;
        vis = smoothstep(0.0, 0.15, k);
        edge = vis * (1.0 - smoothstep(0.15, 0.32, k));
    }
    if (base.a * vis < 0.004 && glow.a * vis < 0.004) discard;

    // flow: two scrolled samples of the painted streaks, blended
    float speed = vertexColor.g;
    float s = t * speed * 0.12;
    float f1 = texture(Sampler0, texCoord0 - vec2(s, 0.0)).a;
    float f2 = texture(Sampler0, texCoord0 - vec2(s * 1.7, 0.0)).a;
    float streak = 0.5 * (f1 + f2);

    // Fresnel: head-on nearly clear, grazing dense -> a twisted ribbon or a funnel reads as a volume of air
    float facing = abs(dot(normalize(viewNormal), normalize(-viewPos)));
    float fres = pow(max(1.0 - facing, 0.0), 1.5);
    float headOn = mix(0.95, 0.15, vertexColor.b); // b = 0 (the storm cloud): a dense, nearly solid body
    float alpha = base.a * mix(headOn, 0.9, fres) * mix(0.45, 1.0, streak) * vis;

    float lit = mix(0.55, 1.0, lightLevel);
    // dense (grazing) air leans pale jade, thin head-on air stays white: the wind reads jade, not ice blue
    vec3 air = mix(base.rgb, AIR, 0.25 * streak);
    air = mix(air, PALE * 0.92, 0.45 * fres * vertexColor.b) * lit;
    alpha *= mix(1.0, 0.8, vertexColor.b);
    air = mix(air, AIR, edge * 0.8);
    alpha = max(alpha, edge * 0.5 * base.a);

    // jade core, emissive (no world light), pulsing slightly
    float pulse = 0.88 + 0.12 * sin(t * TAU / 2.2);
    float core = glow.a * vertexColor.r * pulse * vis;
    vec3 coreCol = mix(glow.rgb, PALE, 0.2 * pulse);

    float a = clamp(alpha + core * 0.8, 0.0, 1.0);
    if (a < 0.004) discard;
    vec3 rgb = min((air * alpha + coreCol * core) / a, vec3(1.0));

    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    fragColor = vec4(rgb * ColorModulator.rgb, a * fog * ColorModulator.a);
}
