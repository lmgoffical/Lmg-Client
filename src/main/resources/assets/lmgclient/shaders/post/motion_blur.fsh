#version 330
#extension GL_ARB_separate_shader_objects : require

// Lmg Client motion blur: mixes this frame with the ones before it (less where it changed a lot).

uniform sampler2D InSampler;
uniform sampler2D PrevSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform BlurAmount {
    float Strength;   // 0 = none, closer to 1 = longer trails
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 now = texture(InSampler, texCoord).rgb;
    vec3 before = texture(PrevSampler, texCoord).rgb;
    // Where the picture changed a lot since last frame (zooming, a fast turn, coming back after a pause)
    // blend much less, so there's no ghostly smear - normal movement keeps its soft trail.
    float change = length(now - before);
    float keep = Strength * (1.0 - smoothstep(0.18, 0.55, change));
    fragColor = vec4(mix(now, before, keep), 1.0);
}
