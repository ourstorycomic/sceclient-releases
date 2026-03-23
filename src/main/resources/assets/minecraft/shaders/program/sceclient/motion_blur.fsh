#version 120

uniform sampler2D DiffuseSampler;
uniform sampler2D PrevSampler;

varying vec2 texCoord;

uniform float Phosphor;

void main() {
    vec4 currColor = texture2D(DiffuseSampler, texCoord);
    vec4 prevColor = texture2D(PrevSampler, texCoord);

    // Smooth blending using mix. 
    // Phosphor represents how much of the PREVIOUS frame remains.
    // Higher phosphor = more blur.
    // Weighted mix for better visibility at high FPS
    gl_FragColor = vec4(mix(currColor.rgb, prevColor.rgb, Phosphor), 1.0);
}
