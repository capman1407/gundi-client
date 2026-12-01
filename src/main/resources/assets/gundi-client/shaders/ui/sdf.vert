#version 330 core

// GUI v2 shapes. Each shape is one quad; the fragment shader computes its exact edge from a signed distance field.

layout (location = 0) in vec4 pos;
layout (location = 1) in vec4 color;
layout (location = 2) in vec4 local;  // xy: pixel position relative to the shape center, zw: half size in pixels
layout (location = 3) in vec4 radii;  // corner radii (tl, tr, br, bl) or arc start / sweep
layout (location = 4) in vec4 params; // type, thickness, softness, extra

layout (std140) uniform MeshData {
    mat4 u_Proj;
    mat4 u_ModelView;
};

out vec4 v_Color;
out vec4 v_Local;
flat out vec4 v_Radii;
flat out vec4 v_Params;

void main() {
    gl_Position = u_Proj * u_ModelView * pos;

    v_Color = color;
    v_Local = local;
    v_Radii = radii;
    v_Params = params;
}
