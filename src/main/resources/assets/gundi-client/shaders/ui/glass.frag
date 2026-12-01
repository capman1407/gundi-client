#version 330 core

// Frosted glass: the blurred screen, cut to a rounded rect. The panel's tinted fill is drawn on top separately.

in vec4 v_Color;
in vec4 v_Local;
flat in vec4 v_Radii;
flat in vec4 v_Params;

uniform sampler2D u_Texture;

layout (std140) uniform ClipData {
    vec4 u_ClipRect;
    vec4 u_ClipRadii;
    vec4 u_ClipInfo;
};

out vec4 color;

float sdRoundBox(vec2 p, vec2 b, vec4 r) {
    float rad = p.x < 0.0 ? (p.y < 0.0 ? r.x : r.w) : (p.y < 0.0 ? r.y : r.z);
    vec2 q = abs(p) - b + rad;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

float coverage(float d) {
    return clamp(0.5 - d, 0.0, 1.0);
}

float clipAlpha() {
    if (u_ClipInfo.x < 0.5) return 1.0;

    vec2 screen = vec2(gl_FragCoord.x, u_ClipInfo.y - gl_FragCoord.y);
    vec2 hs = u_ClipRect.zw * 0.5;
    return coverage(sdRoundBox(screen - (u_ClipRect.xy + hs), hs, u_ClipRadii));
}

void main() {
    float a = coverage(sdRoundBox(v_Local.xy, v_Local.zw, v_Radii)) * clipAlpha() * v_Color.a;
    if (a <= 0.0) discard;

    // The blur texture is the same size as the framebuffer, so the fragment position maps straight onto it.
    vec2 uv = gl_FragCoord.xy / vec2(textureSize(u_Texture, 0));
    vec3 blurred = texture(u_Texture, uv).rgb;

    color = vec4(blurred * v_Color.rgb, a);
}
