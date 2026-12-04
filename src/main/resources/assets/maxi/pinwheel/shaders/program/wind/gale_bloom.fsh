// Wind "Jade Gale" material, bloom (fragment): only the bright heads of the streaks of wind/gale once more into Veil's bloom,
// so the wind shines where it is fastest and the haze stays haze. Same inputs as wind/gale; vertex red = strength.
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

const vec3 PALE = vec3(0.659, 0.941, 0.847); // #A8F0D8
const float TAU = 6.2831853;

void main() {
    vec4 sh = texture(Sampler1, texCoord0);
    if (sh.a < 0.004) discard;
    float hot = max(sh.a * 2.0 - 1.0, 0.0); // shape alpha above one half: a hot rim
    sh.a = min(sh.a * 2.0, 1.0);             // below: the envelope
    float t = GameTime * 1200.0;
    float sp = vertexColor.g;
    vec4 f1 = texture(Sampler0, vec2(fract(texCoord0.x - t * sp * 0.55), texCoord0.y));
    vec4 f2 = texture(Sampler0, vec2(fract(texCoord0.x + 0.5 - t * sp * 0.33), texCoord0.y));
    float s1 = f1.a, s2 = f2.a * 0.6;
    float s = max(s1, s2);
    vec3 sc = s1 >= s2 ? f1.rgb : f2.rgb;
    float heads = smoothstep(0.55, 1.0, s) * smoothstep(0.55, 0.95, sc.r);

    float life = vertexColor.a, vis = 1.0;
    if (life < 0.999) {
        float band = 0.5 + 0.5 * sin(TAU * texCoord0.x * 24.0 + 2.2 * sin(TAU * texCoord0.y * 5.0));
        vis = smoothstep(0.0, 0.14, life * 1.25 - (0.65 * band + 0.35 * (1.0 - s)));
    }
    float core = max(heads, hot * 0.8 * smoothstep(0.15, 0.7, s)) * sh.a * vertexColor.r * vis * 0.55; // the rim glows only under a streak
    if (core < 0.02) discard;
    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    fragColor = vec4(mix(PALE, vec3(1.0), 0.6) * core * fog * ColorModulator.rgb, 1.0);
}
