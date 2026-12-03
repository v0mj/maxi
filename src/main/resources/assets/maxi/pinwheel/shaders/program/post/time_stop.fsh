// Time Stop (post pass, runs after the world is drawn and before the GUI): inside a world-space sphere the picture loses its
// colour (90 % grey with a breath of blue), and a 0.4-block ultramarine rim marks the sphere's edge on whatever it touches.
// Outside the sphere nothing changes. TimeStopClient feeds the uniforms and does the easing.
//  InvProj / InvView = inverse projection and inverse view matrix of Veil's camera (clip -> view -> camera-relative world)
//  Sphere.xyz        = sphere centre relative to the camera (blocks), Sphere.w = radius (blocks); w <= 0: nothing to do
//  Strength          = 0..1, the ease in and out
// Sky has no surface to place in the sphere: it greys only when the camera itself is inside (you stand in stopped time).
uniform sampler2D DiffuseSampler0;
uniform sampler2D DiffuseDepthSampler;
uniform mat4 InvProj;
uniform mat4 InvView;
uniform vec4 Sphere;
uniform float Strength;

in vec2 texCoord;

out vec4 fragColor;

const float GREY = 0.9;                       // how far the colour is pulled to grey
const vec3 TINT = vec3(0.92, 0.97, 1.06);     // slight blue cast of the grey
const float EDGE_SOFT = 0.12;                 // blocks: the grey fades out over the last bit of the radius (no jagged edge)
const float RIM_W = 0.4;                      // blocks: width of the ultramarine rim, measured inward from the sphere edge
const vec3 RIM_IN = vec3(0.169, 0.231, 1.0);  // #2B3BFF, inner edge of the rim
const vec3 RIM_OUT = vec3(0.310, 0.420, 1.0); // #4F6BFF, outer edge of the rim

// pixel -> position relative to the camera, in world axes
vec3 cameraRelative(vec2 uv, float depth) {
    vec4 view = InvProj * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return (InvView * vec4(view.xyz / view.w, 1.0)).xyz;
}

void main() {
    vec4 src = texture(DiffuseSampler0, texCoord);
    float strength = clamp(Strength, 0.0, 1.0);
    float radius = Sphere.w;
    // no early 'return;': Veil's GLSL processor crashes on a bare return (NPE in GlslReturnNode)
    if (radius <= 0.0) strength = 0.0;

    float depth = texture(DiffuseDepthSampler, texCoord).r;
    float inside;
    float rim = 0.0;
    float t = 0.0;
    if (depth >= 0.99999) {
        // sky: grey only while the camera is in the sphere, blended over the last 2 blocks so crossing the edge does not pop
        inside = 1.0 - smoothstep(radius - 2.0, radius, length(Sphere.xyz));
    } else {
        float d = length(cameraRelative(texCoord, depth) - Sphere.xyz);
        inside = 1.0 - smoothstep(radius - EDGE_SOFT, radius, d);
        t = clamp((d - (radius - RIM_W)) / RIM_W, 0.0, 1.0);
        rim = t * t * (1.0 - smoothstep(radius - 0.04, radius + 0.02, d)); // builds up toward the edge, then ends
    }

    float lum = dot(src.rgb, vec3(0.2126, 0.7152, 0.0722));
    vec3 col = mix(src.rgb, vec3(lum) * TINT, GREY * inside * strength);

    vec3 rimCol = mix(RIM_IN, RIM_OUT, t) * (0.9 + 0.5 * t);
    col = mix(col, rimCol, clamp(rim * 0.9 * strength, 0.0, 1.0));
    col += rimCol * rim * 0.25 * strength; // a little glow on top

    fragColor = vec4(col, src.a);
}
