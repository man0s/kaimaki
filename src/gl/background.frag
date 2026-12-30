// Crema drifting behind the app. Colours stay close together so text on top is always readable.
uniform vec2 res;
uniform float time;
uniform vec3 base, warm;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + 1.0), f.x), f.y);
}
float fbm(vec2 p) {
  float v = 0.0, a = 0.5;
  for (int i = 0; i < 4; i++) { v += a * noise(p); p = mat2(1.6, 1.2, -1.2, 1.6) * p; a *= 0.5; }
  return v;
}
void main() {
  vec2 p = (uv * res) / res.y;
  p *= 1.7;
  float t = time * 0.035;
  vec2 q = vec2(fbm(p + t), fbm(p + 5.2 - t));
  vec2 r = vec2(fbm(p + 3.0 * q + t), fbm(p + 3.0 * q + 8.3));
  float f = fbm(p + 3.0 * r);
  float bands = smoothstep(0.25, 0.75, f + 0.18 * sin(f * 26.0));
  color = vec4(mix(base, warm, bands), 1.0);
}
