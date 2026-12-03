// Mirror chrome material (vertex). NEW_ENTITY layout: view-space position and normal, camera-relative world position for the
// holes and the form front, a world-stable position for the ripple, and the lightmap brightness for the exposure.
//  ChromeState.x = liquid (0 = hard blade, 1 = flowing metal): scales the ripple and a small positions wobble.
//  ChromeCam = camera position mod 64 (so sin() of the wave positions stays exact and periodic far from the origin).
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;
uniform vec4 ChromeState;
uniform vec3 ChromeCam;

out vec4 vertexColor;
out vec2 texCoord0;
out vec3 viewPos;
out vec3 viewNormal;
out vec3 relPos;
out vec3 wavePos;
out float lightLevel;

const float K = 0.0981747704; // 2 pi / 64

// a wobble that depends on the position alone: shared corners of two cubes move the same way, so no cracks open
vec3 wobble(vec3 p, float t) {
    vec3 q = p * K;
    return vec3(
        sin(q.y * 71.0 + t * 2.3) + sin(q.z * 53.0 - t * 1.7),
        sin(q.z * 61.0 + t * 2.1) + sin(q.x * 47.0 + t * 1.3),
        sin(q.x * 57.0 - t * 1.9) + sin(q.y * 63.0 + t * 2.7));
}

void main() {
    float t = GameTime * 1200.0;
    vec3 wp = Position + ChromeCam;
    vec3 pos = Position + wobble(wp, t) * 0.006 * ChromeState.x;
    vec4 vp = ModelViewMat * vec4(pos, 1.0);
    gl_Position = ProjMat * vp;
    viewPos = vp.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    relPos = pos;
    wavePos = wp;
    vertexColor = Color;
    texCoord0 = UV0;
    vec4 lm = texture(Sampler2, clamp(vec2(UV2) / 256.0, vec2(0.03125), vec2(0.96875)));
    lightLevel = dot(lm.rgb, vec3(0.3333333));
}
