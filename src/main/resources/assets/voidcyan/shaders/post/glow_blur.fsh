#version 330

// Gaussian blur of the outline edges; spreads them into a soft halo.
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlurConfig {
    vec2 BlurDir;
    float Radius;
};

uniform sampler2D InSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec2 step = BlurDir / InSize;
    float sigma = Radius * 0.5;
    vec4 sum = vec4(0.0);
    float weight = 0.0;
    for (float i = -Radius; i <= Radius; i += 1.0) {
        float w = exp(-(i * i) / (2.0 * sigma * sigma));
        sum += texture(InSampler, texCoord + step * i) * w;
        weight += w;
    }
    fragColor = sum / weight;
}
