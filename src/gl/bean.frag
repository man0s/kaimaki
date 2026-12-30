uniform vec2 res, turn;
uniform float time, roast;

mat3 rot;
float smax(float a, float b, float k) { float h = max(k - abs(a - b), 0.0) / k; return max(a, b) + h * h * k * 0.25; }
float bean(vec3 p) {
  vec3 r = vec3(1.0, 0.70, 0.62) * mix(0.93, 1.02, roast);
  float k = length(p / r);
  float d = k * (k - 1.0) / length(p / (r * r));
  d = smax(d, -p.z - 0.16, 0.22);
  float line = p.y - 0.07 * sin(p.x * 3.2);
  float groove = length(vec2(line, (p.z + 0.17) * 0.55)) - 0.065;
  return smax(d, -groove, 0.12);
}
vec3 normal(vec3 p) {
  vec2 e = vec2(0.002, -0.002);
  return normalize(e.xyy * bean(p + e.xyy) + e.yyx * bean(p + e.yyx) + e.yxy * bean(p + e.yxy) + e.xxx * bean(p + e.xxx));
}
float grain(vec3 p) { return fract(sin(dot(floor(p * 55.0), vec3(12.9, 78.2, 37.7))) * 43758.5); }
void main() {
  vec2 s = (uv * 2.0 - 1.0) * res / min(res.x, res.y) * 1.12;
  float cy = cos(turn.x), sy = sin(turn.x), cp = cos(turn.y), sp = sin(turn.y);
  rot = mat3(cy, 0, -sy, 0, 1, 0, sy, 0, cy) * mat3(1, 0, 0, 0, cp, sp, 0, -sp, cp);
  vec3 o = rot * vec3(s, -3.0), dir = rot * vec3(0, 0, 1);
  float t = 1.5, d = 1.0, near = 9.0, tn = 1.5;
  for (int i = 0; i < 70 && t < 4.6; i++) { d = bean(o + dir * t); if (d < near) { near = d; tn = t; } if (d < 0.001) break; t += d * 0.8; }
  float pixel = 4.5 / min(res.x, res.y);
  if (near > pixel) { color = vec4(0); return; }
  float alpha = d < 0.001 ? 1.0 : 1.0 - smoothstep(0.0, pixel, near);
  vec3 p = o + dir * tn, n = normal(p), l = rot * normalize(vec3(-0.5, 0.8, -0.7));
  vec3 c = mix(vec3(0.66, 0.43, 0.22), vec3(0.37, 0.19, 0.09), smoothstep(0.0, 0.5, roast));
  c = mix(c, vec3(0.115, 0.06, 0.04), smoothstep(0.45, 1.0, roast));
  float inside = 1.0 - smoothstep(0.05, 0.13, abs(p.y - 0.07 * sin(p.x * 3.2)));
  if (p.z < 0.0) c = mix(c, mix(vec3(0.80, 0.62, 0.40), vec3(0.20, 0.11, 0.07), roast), inside * 0.7);
  c *= 0.93 + 0.12 * grain(p);
  float diffuse = 0.5 + 0.5 * dot(n, l);
  float shine = pow(max(dot(n, normalize(l - dir)), 0.0), mix(14.0, 70.0, roast));
  float rim = pow(1.0 - max(dot(n, -dir), 0.0), 3.0);
  c = c * (0.25 + 1.15 * diffuse * diffuse) + shine * mix(0.08, 0.75, roast * roast) + rim * 0.09;
  color = vec4(c * alpha, alpha);
}
