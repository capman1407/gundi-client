#version 330 core

// Shared look for Gundi's world shapes (ESP boxes, tracers, hole and chunk markers).
// x, y: shapes fade from invisible at distance x to fully visible at distance y, so a box you stand in doesn't cover the screen.
// z: alpha multiplier (used to dim the part of a shape that is behind terrain).
layout (std140) uniform WorldStyle {
    vec4 u_Style;
};

in vec4 v_Color;
in float v_Dist;

out vec4 color;

void main() {
    float alpha = v_Color.a * u_Style.z;
    if (u_Style.y > u_Style.x) alpha *= smoothstep(u_Style.x, u_Style.y, v_Dist);
    if (alpha <= 0.002) discard;

    color = vec4(v_Color.rgb, alpha);
}
