// Wind "Jade Gale" material (fragment): streaks of wind racing over a faint jade haze. tools/gen_wind_fx.js paints both textures.
//  Sampler0 = FLOW: comet streaks (white head, jade tail, alpha = strength), every band seamless round the full texture width,
//             scrolled along U twice (two speeds, half a period apart), so the streaks race along every card and on round a ring.
//  Sampler1 = SHAPE: alpha 0..0.5 = the envelope (soft edges, fades; 0 = not drawn), 0.5..1 = heat (a white-hot rim that
//             glows on its own); rgb = the haze colour between the streaks.
//  Sampler2 = lightmap (vertex shader): the haze takes a little world light, the streaks none (they are bright air).
//  Vertex colour: r = streak brightness (bloom), g = flow speed, b = Fresnel strength (haze denser at grazing angles), a = life.
//  Life below 1: the air tears apart in bands across the wind, faint haze first, then the streaks, with a white rim.
// Smooth ramps only: no noise, no dither.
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

const vec3 WHITE = vec3(1.0);
const float TAU = 6.2831853;

void main() {
    vec4 sh = texture(Sampler1, texCoord0);
    if (sh.a < 0.004) discard;
    float hot = max(sh.a * 2.0 - 1.0, 0.0); // shape alpha above one half: a hot rim
    sh.a = min(sh.a * 2.0, 1.0);             // below: the envelope
    float t = GameTime * 1200.0; // seconds
    float sp = vertexColor.g;

    vec4 f1 = texture(Sampler0, vec2(fract(texCoord0.x - t * sp * 0.55), texCoord0.y));
    vec4 f2 = texture(Sampler0, vec2(fract(texCoord0.x + 0.5 - t * sp * 0.33), texCoord0.y));
    float s1 = f1.a, s2 = f2.a * 0.6;
    float s = max(s1, s2);
    vec3 sc = s1 >= s2 ? f1.rgb : f2.rgb;

    // no flat haze and no flat rim: a card has hard straight edges, so anything drawn evenly over it reads as a pane of glass.
    // Only the streaks are drawn (soft comets); the hot rim shows only where a streak runs over it, so it glows with the wind.
    float facing = abs(dot(normalize(viewNormal), normalize(-viewPos)));
    float fres = pow(max(1.0 - facing, 0.0), 1.6) * vertexColor.b;
    hot *= smoothstep(0.15, 0.7, s);
    float haze = 0.06 * fres * smoothstep(0.0, 0.5, s);

    // tear apart with life: bands across the wind (U), bent along V; faint parts first
    float life = vertexColor.a, vis = 1.0, edge = 0.0;
    if (life < 0.999) {
        float band = 0.5 + 0.5 * sin(TAU * texCoord0.x * 24.0 + 2.2 * sin(TAU * texCoord0.y * 5.0));
        float k = life * 1.25 - (0.65 * band + 0.35 * (1.0 - s));
        vis = smoothstep(0.0, 0.14, k);
        edge = vis * (1.0 - smoothstep(0.14, 0.3, k));
    }

    float body = haze + s * 0.95 + hot * 0.9;
    float alpha = sh.a * clamp(body, 0.0, 1.0) * vis;
    if (alpha < 0.004) discard;
    float lit = mix(0.6, 1.0, lightLevel);
    vec3 col = mix(sh.rgb * lit, sc, clamp(s / max(body, 1e-4), 0.0, 1.0));
    col = mix(col, WHITE, max(edge * 0.85, hot * 0.8));
    alpha = max(alpha, edge * 0.55 * sh.a);

    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    fragColor = vec4(col * ColorModulator.rgb, alpha * fog * ColorModulator.a);
}
