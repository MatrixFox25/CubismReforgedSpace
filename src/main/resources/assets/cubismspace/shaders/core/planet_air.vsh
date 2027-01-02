#version 150

// The corners of a box around the air, from -1 to 1.
in vec3 Position;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float Half;

out vec3 place;

const float AIR = 256.0;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    place = Position * (Half + AIR);
}
