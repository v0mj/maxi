// Wind air material, body mode (fragment): a body drawn as jade wind (the Sturmgestalt mastery), over the player model.
//  Sampler0 = the player's skin: only its alpha (the outer layer's holes) and a faint shape of its light and dark.
//  The colour is air white (#F2FFFA) going pale jade (#A8F0D8) toward the grazing edges, with soft streaks that flow
//  along the skin's U (two bands at speed and speed x 1.7, blended). Strong Fresnel: the body is nearly clear head-on
//  and dense at its outline. Smooth ramps only: no noise, no dither.
//  Vertex colour: r = jade glow at the outline, g = flow speed, b = Fresnel strength, a = life (disperses along smooth
//  bands with a soft white edge, like wind/air).
uniform sampler2D Sampler0;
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
const vec3 JADE = vec3(0.247, 0.812, 0.627); // #3FCFA0
const float TAU = 6.2831853;

void main() {
    vec4 skin = texture(Sampler0, texCoord0);
    if (skin.a < 0.1) discard;
    float t = GameTime * 1200.0;

    float life = vertexColor.a;
    float vis = 1.0, edge = 0.0;
    if (life < 0.999) {
        float band = 0.5 + 0.5 * sin(TAU * texCoord0.x * 12.0 + 2.0 * sin(TAU * texCoord0.y * 5.0));
        float k = life * 1.15 - band;
        vis = smoothstep(0.0, 0.15, k);
        edge = vis * (1.0 - smoothstep(0.15, 0.32, k));
    }

    // streaks flowing along U: two soft bands, blended
    float speed = vertexColor.g;
    float s = t * speed * 0.12;
    float b1 = 0.5 + 0.5 * sin(TAU * ((texCoord0.x - s) * 9.0 + texCoord0.y * 2.0));
    float b2 = 0.5 + 0.5 * sin(TAU * ((texCoord0.x - s * 1.7) * 14.0 - texCoord0.y * 3.0));
    float streak = smoothstep(0.35, 1.0, 0.5 * (b1 + b2));

    float facing = abs(dot(normalize(viewNormal), normalize(-viewPos)));
    float fres = pow(max(1.0 - facing, 0.0), 1.2);
    float headOn = mix(0.35, 0.06, vertexColor.b);
    float alpha = mix(headOn, 0.85, fres) * mix(0.55, 1.0, streak) * vis;

    float luma = dot(skin.rgb, vec3(0.2126, 0.7152, 0.0722));
    vec3 col = mix(AIR, PALE, fres * 0.7) * (0.9 + 0.1 * luma);
    col = mix(col, AIR, 0.35 * streak);
    // a jade glow along the outline (emissive), the rest takes a little world light
    col *= mix(0.6, 1.0, lightLevel);
    col += JADE * vertexColor.r * fres * 0.6;
    col = mix(col, AIR, edge * 0.8);
    alpha = max(alpha, edge * 0.5);
    if (alpha < 0.004) discard;

    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    fragColor = vec4(min(col, vec3(1.0)) * ColorModulator.rgb, alpha * fog * ColorModulator.a);
}
