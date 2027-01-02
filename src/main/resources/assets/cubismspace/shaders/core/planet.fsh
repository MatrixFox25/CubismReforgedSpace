#version 150

in vec3 place;
in vec3 color;
in vec3 side;

uniform float Half;
uniform vec3 Sun;
// Less than 1 on the way up, where this fades in over the planet of Cubism.
uniform float Opacity;

out vec4 fragColor;

// Near an edge the time of day changes from one face to the next over this many blocks, as on the ground in Cubism.
const float EDGE = 32.0;

float daylight(vec3 up) {
    return smoothstep(-0.15, 0.35, dot(up, Sun));
}

void main() {
    float inner = max(Half - EDGE, 0.0);
    vec3 up = normalize(place - clamp(place, -inner, inner) + 1.0e-4 * place / Half);
    // Night falls by the up of the ground. By day, the sides of the hills away from the sun are a bit darker. More of that made
    // forests grainy, as the side of a tree is about a pixel there.
    float day = daylight(up) * (0.68 + 0.32 * daylight(normalize(side)));
    fragColor = vec4(color * mix(vec3(0.07, 0.09, 0.16), vec3(1.0), day), Opacity);
}
