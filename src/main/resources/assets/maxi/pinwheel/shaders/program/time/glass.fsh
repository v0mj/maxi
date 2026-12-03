// Time glass material (fragment): the translucent panes of broken time. docs/time-style.md.
//  Sampler0 = the model's painted texture; alpha is the glass (ink at ~25 %, lighter facet edges more opaque).
//  Vertex colour rgb tints, vertex alpha is the life (1 = whole, 0 = gone): hash noise cuts the pane away with a white rim.
//  Chromatic edge: the alpha is sampled one screen pixel (x2) left and right; where it changes (pane edge, facet line)
//  a blue (left) and red (right) fringe is added at 35 %. A touch brighter and denser on grazing angles, capped.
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

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    vec2 off = dFdx(texCoord0) * 2.0;
    float aL = texture(Sampler0, texCoord0 - off).a;
    float aR = texture(Sampler0, texCoord0 + off).a;
    float fringeL = max(aL - tex.a, 0.0);
    float fringeR = max(aR - tex.a, 0.0);
    if (tex.a < 0.01 && fringeL < 0.01 && fringeR < 0.01) discard;

    float life = vertexColor.a;
    float d = hash(floor(texCoord0 * 64.0));
    if (life < 0.999 && d > life + 0.001) discard;
    float rim = life < 0.999 ? 1.0 - smoothstep(0.0, 0.12, life - d) : 0.0;

    float fres = 1.0 - abs(dot(normalize(viewNormal), normalize(-viewPos)));
    vec3 col = tex.rgb * vertexColor.rgb * (0.85 + 0.15 * fres);
    col += vec3(0.05, 0.25, 1.0) * fringeL * 0.35;
    col += vec3(1.0, 0.12, 0.2) * fringeR * 0.35;
    col += vec3(0.95, 0.96, 1.0) * rim * 0.9;

    float fog = 1.0 - smoothstep(FogStart, FogEnd, length(viewPos));
    // capped: a pane seen edge-on close to the camera must stay see-through, not turn into an opaque white slab
    float alpha = clamp(min(tex.a * (0.8 + 0.25 * fres), 0.7) + (fringeL + fringeR) * 0.35 + rim * 0.6, 0.0, 1.0) * fog;
    fragColor = vec4(min(col, vec3(1.0)) * ColorModulator.rgb, alpha);
}
