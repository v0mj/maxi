// Wind air material, core only (fragment): the jade core of wind/air once more into Veil's bloom buffer.
//  Same inputs as wind/air (Sampler0 painted texture for the disperse order, Sampler1 the _glow mask, vertex colour
//  r core strength, a life). Only pixels with alpha >= 0.9 bloom, so the strength goes into rgb and alpha is 1.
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
    vec4 glow = texture(Sampler1, texCoord0);
    // only the real cores bloom (mask >= 0.6): the faint core lines painted along every air ribbon stay in the main pass,
    // or a whole tornado glows like neon
    if (glow.a < 0.6) discard;
    float t = GameTime * 1200.0;

    float vis = 1.0;
    float life = vertexColor.a;
    if (life < 0.999) {
        float baseA = texture(Sampler0, texCoord0).a;
        float band = 0.5 + 0.5 * sin(TAU * texCoord0.x * 20.0 + 2.0 * sin(TAU * texCoord0.y * 7.0));
        float d = 0.6 * band + 0.4 * (1.0 - baseA);
        vis = smoothstep(0.0, 0.15, life * 1.2 - d);
    }
    float pulse = 0.88 + 0.12 * sin(t * TAU / 2.2);
    float core = (glow.a - 0.6) / 0.4 * vertexColor.r * pulse * vis * 0.7;
    if (core < 0.03) discard;

    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    vec3 col = mix(glow.rgb, PALE, 0.2 * pulse) * core * fog;
    fragColor = vec4(min(col, vec3(1.0)) * ColorModulator.rgb, 1.0);
}
