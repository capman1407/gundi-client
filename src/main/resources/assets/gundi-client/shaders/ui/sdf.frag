#version 330 core

// Shape types (must match UiRenderer):
//   0 rounded rect fill
//   1 rounded rect outline   (params.y = thickness)
//   2 rounded rect shadow    (params.z = softness, params.w = 1 to keep only the outside, for glows)
//   3 ring / arc             (params.y = thickness, radii.x = start angle, radii.y = sweep, in radians)
//   4 five-point star        (params.y = inner radius ratio)

in vec4 v_Color;
in vec4 v_Local;
flat in vec4 v_Radii;
flat in vec4 v_Params;

layout (std140) uniform ClipData {
    vec4 u_ClipRect;  // x, y, width, height in framebuffer pixels (top-left origin)
    vec4 u_ClipRadii; // tl, tr, br, bl
    vec4 u_ClipInfo;  // x: enabled, y: framebuffer height
};

out vec4 color;

const float TAU = 6.28318530718;

// Signed distance to a rounded box centered at 0. Screen space: negative y is up.
float sdRoundBox(vec2 p, vec2 b, vec4 r) {
    float rad = p.x < 0.0 ? (p.y < 0.0 ? r.x : r.w) : (p.y < 0.0 ? r.y : r.z);
    vec2 q = abs(p) - b + rad;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

// Inigo Quilez's five-point star, pointing up (y up).
float sdStar5(vec2 p, float r, float rf) {
    const vec2 k1 = vec2(0.809016994375, -0.587785252292);
    const vec2 k2 = vec2(-k1.x, k1.y);
    p.x = abs(p.x);
    p -= 2.0 * max(dot(k1, p), 0.0) * k1;
    p -= 2.0 * max(dot(k2, p), 0.0) * k2;
    p.x = abs(p.x);
    p.y -= r;
    vec2 ba = rf * vec2(-k1.y, k1.x) - vec2(0.0, 1.0);
    float h = clamp(dot(p, ba) / dot(ba, ba), 0.0, r);
    return length(p - ba * h) * sign(p.y * ba.x - p.x * ba.y);
}

float sdArc(vec2 p, float outer, float thickness, float start, float sweep) {
    float mid = outer - thickness * 0.5;

    if (sweep >= TAU) return abs(length(p) - mid) - thickness * 0.5;

    float angle = mod(atan(p.y, p.x) - start, TAU);
    if (angle <= sweep) return abs(length(p) - mid) - thickness * 0.5;

    // Outside the sweep: distance to the round caps at both ends.
    vec2 e0 = mid * vec2(cos(start), sin(start));
    vec2 e1 = mid * vec2(cos(start + sweep), sin(start + sweep));
    return min(length(p - e0), length(p - e1)) - thickness * 0.5;
}

// One pixel of anti-aliasing: full coverage half a pixel inside the edge, none half a pixel outside.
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
    vec2 p = v_Local.xy;
    vec2 hs = v_Local.zw;
    int type = int(v_Params.x + 0.5);

    float a;

    if (type == 0) {
        a = coverage(sdRoundBox(p, hs, v_Radii));
    }
    else if (type == 1) {
        float d = sdRoundBox(p, hs, v_Radii);
        a = coverage(d) - coverage(d + v_Params.y);
    }
    else if (type == 2) {
        float d = sdRoundBox(p, hs, v_Radii);
        float s = max(v_Params.z, 0.001);
        a = 1.0 - smoothstep(-s, s, d);
        a *= a;
        if (v_Params.w > 0.5) a *= clamp(d + 0.5, 0.0, 1.0);
    }
    else if (type == 3) {
        a = coverage(sdArc(p, hs.x, v_Params.y, v_Radii.x, v_Radii.y));
    }
    else {
        a = coverage(sdStar5(vec2(p.x, -p.y), hs.x, v_Params.y));
    }

    a *= v_Color.a * clipAlpha();
    if (a <= 0.0) discard;

    color = vec4(v_Color.rgb, a);
}
