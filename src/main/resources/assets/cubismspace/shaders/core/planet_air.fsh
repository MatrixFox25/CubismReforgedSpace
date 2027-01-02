#version 150

in vec3 place;

uniform float Half;
uniform vec3 Camera;
uniform vec3 Sun;
// Less than 1 on the way up, where this fades in over the planet of Cubism.
uniform float Opacity;

out vec4 fragColor;

// The air ends this far over the surface, as in PlanetPicture, and gets thinner by e over each SCALE blocks.
const float AIR = 256.0;
const float SCALE = 55.0;
// How much of the light a ray along the ground keeps for each block.
const float THICKNESS = 0.0028;
const float EDGE = 32.0;
const int STEPS = 24;

// The distance from the cube with rounded edges that the ground follows.
float heightAt(vec3 p) {
    vec3 q = abs(p) - (Half - EDGE);
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0) - EDGE;
}

// Where the ray enters and leaves the box of this half width.
vec2 box(vec3 from, vec3 way, float size) {
    vec3 a = (-size - from) / way;
    vec3 b = (size - from) / way;
    vec3 near = min(a, b);
    vec3 far = max(a, b);
    return vec2(max(near.x, max(near.y, near.z)), min(far.x, min(far.y, far.z)));
}

void main() {
    vec3 way = normalize(place - Camera);
    way = mix(way, vec3(1.0e-6), lessThan(abs(way), vec3(1.0e-6)));
    vec2 air = box(Camera, way, Half + AIR);
    vec2 ground = box(Camera, way, Half);
    float from = max(air.x, 0.0);
    float to = ground.x < ground.y && ground.x > 0.0 ? ground.x : air.y;
    if (to <= from) {
        discard;
    }
    float part = (to - from) / float(STEPS);
    float inner = max(Half - EDGE, 0.0);
    vec3 light = vec3(0.0);
    float through = 1.0;
    for (int k = 0; k < STEPS; k++) {
        vec3 p = Camera + way * (from + part * (float(k) + 0.5));
        float height = heightAt(p);
        // No air at the end of the shell, so that no edge of it shows.
        float density = exp(-max(height, 0.0) / SCALE) * clamp(1.0 - height / AIR, 0.0, 1.0);
        float keep = exp(-density * THICKNESS * part);
        float sun = dot(normalize(p - clamp(p, -inner, inner)), Sun);
        float day = smoothstep(-0.25, 0.25, sun);
        // Red where the sun stands at the horizon, blue under a high sun.
        vec3 tint = mix(vec3(1.0, 0.52, 0.30), vec3(0.50, 0.70, 1.0), smoothstep(-0.05, 0.28, sun));
        light += through * (1.0 - keep) * tint * (day * 0.98 + 0.02);
        through *= keep;
    }
    fragColor = vec4(light, 1.0 - through) * Opacity;
}
