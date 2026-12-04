// Wind air material (vertex, shared by wind/air, wind/air_core and wind/air_body). NEW_ENTITY layout: view-space
// position and normal for the Fresnel, and the lightmap brightness (the air takes a little world light, the core none).
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec4 vertexColor;
out vec2 texCoord0;
out vec3 viewPos;
out vec3 viewNormal;
out float lightLevel;

void main() {
    vec4 pos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * pos;
    viewPos = pos.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    vertexColor = Color;
    texCoord0 = UV0;
    vec4 lm = texture(Sampler2, clamp(vec2(UV2) / 256.0, vec2(0.03125), vec2(0.96875)));
    lightLevel = dot(lm.rgb, vec3(0.3333333));
}
