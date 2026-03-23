#version 120

attribute vec4 Position;

uniform mat4 ProjMat;
uniform vec2 InSize;
uniform vec2 OutSize;

varying vec2 texCoord;
varying vec2 oneTexel;

void main() {
    vec4 outPos = ProjMat * Position;
    gl_Position = outPos;

    oneTexel = 1.0 / InSize;
    texCoord = Position.xy / OutSize;
}
