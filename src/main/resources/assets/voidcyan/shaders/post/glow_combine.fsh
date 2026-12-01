#version 330

// Crisp sobel edge on top of the blurred halo: a thin bright line with a soft glow around it.
uniform sampler2D InSampler;
uniform sampler2D SharpSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec4 halo = texture(InSampler, texCoord);
    vec4 sharp = texture(SharpSampler, texCoord);
    vec3 tint = halo.rgb + sharp.rgb;
    float peak = max(max(tint.r, tint.g), tint.b);
    vec3 color = peak > 0.0001 ? tint / peak : vec3(0.0);
    float glow = clamp(halo.a * 2.6, 0.0, 0.85);
    float line = clamp(sharp.a, 0.0, 1.0);
    fragColor = vec4(mix(color, vec3(1.0), line * 0.35), max(glow, line));
}
