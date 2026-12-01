#version 330 core

layout (location = 0) in vec4 pos;
layout (location = 1) in vec4 color;

layout (std140) uniform MeshData {
    mat4 u_Proj;
    mat4 u_ModelView;
};

out vec4 v_Color;
out float v_Dist;

void main() {
    vec4 viewPos = u_ModelView * pos;
    gl_Position = u_Proj * viewPos;

    v_Color = color;
    // Depth along the view direction. Taken from clip space so it is right however the camera transform is split
    // between the projection and model-view matrices.
    v_Dist = gl_Position.w;
}
