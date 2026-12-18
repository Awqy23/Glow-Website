#version 330

uniform sampler2D InSampler;
layout(std140) uniform GlowEffects { vec4 MotionGrade; };

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 color = texture(InSampler, texCoord);
    vec2 motion = MotionGrade.xy;
    if (dot(motion, motion) > 0.00000005) {
        vec2 lower = vec2(0.001);
        vec2 upper = vec2(0.999);
        color *= 0.36;
        color += 0.23 * texture(InSampler, clamp(texCoord - motion * 0.32, lower, upper));
        color += 0.18 * texture(InSampler, clamp(texCoord + motion * 0.32, lower, upper));
        color += 0.14 * texture(InSampler, clamp(texCoord - motion * 0.72, lower, upper));
        color += 0.09 * texture(InSampler, clamp(texCoord + motion * 0.72, lower, upper));
    }
    int preset = int(MotionGrade.z + 0.5);
    float luma = dot(color.rgb, vec3(0.2126, 0.7152, 0.0722));
    if (preset == 1) {
        color.rgb = mix(vec3(luma), color.rgb, 1.06) * vec3(1.09, 1.02, 0.91);
    } else if (preset == 2) {
        color.rgb = color.rgb * vec3(0.92, 1.01, 1.09) + vec3(0.002, 0.004, 0.012);
    } else if (preset == 3) {
        color.rgb = mix(vec3(luma), color.rgb, 1.3);
    } else if (preset == 4) {
        color.rgb = mix(vec3(luma), color.rgb, 0.65);
    }
    fragColor = vec4(clamp(color.rgb, 0.0, 1.0), color.a);
}
