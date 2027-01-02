#version 150

// From the center of the planet.
in vec3 Position;
in vec4 Color;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec3 place;
out vec3 color;
out vec3 side;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    place = Position;
    color = Color.rgb;
    side = Normal;
}
