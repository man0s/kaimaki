// The filter basket in 3D. The camera must match toPlane() in src/ui/tips/Basket.svelte.
uniform vec2 res, view, tool;
uniform float time, fine, needle, press;
uniform vec3 clumps[12]; // x, z, size

float smin(float a, float b, float k) { float h = max(k - abs(a - b), 0.0) / k; return min(a, b) - h * h * k * 0.25; }
float ground(vec2 p) {
  float h = -0.02 + 0.03 * sin(p.x * 5.0 + 1.0) * sin(p.y * 4.0);
  for (int i = 0; i < 12; i++) {
    vec2 d = p - clumps[i].xy;
    float s = clumps[i].z;
    h += s * exp(-dot(d, d) / (0.004 + 0.07 * s));
  }
  return mix(h, -0.16, press);
}
float metal(vec3 p) {
  float r = length(p.xz);
  vec2 w = abs(vec2(r - 1.03, p.y + 0.22)) - vec2(0.012, 0.34);
  float d = length(max(w, 0.0)) + min(max(w.x, w.y), 0.0) - 0.022;
  if (needle > 0.01) {
    vec3 q = p - vec3(tool.x, 1.3 - 1.25 * needle, tool.y);
    float a = floor(atan(q.z, q.x) / 2.0944 + 0.5) * 2.0944;
    vec2 pin = q.xz - 0.09 * vec2(cos(a), sin(a));
    d = min(d, max(length(pin) - 0.011, max(-q.y - 0.12, q.y - 0.75)) * 0.8);
    d = min(d, max(length(q.xz) - 0.15, abs(q.y - 0.95) - 0.2));
  }
  if (press > 0.001 && press < 0.999) {
    float y = p.y - mix(1.8, -0.16, min(1.0, press * 1.6)) - 1.8 * smoothstep(0.75, 1.0, press);
    d = min(d, max(r - 0.97, abs(y - 0.09) - 0.08));
    d = min(d, max(r - 0.2, abs(y - 0.55) - 0.4));
  }
  return d;
}
float coffee(vec3 p) { return max(length(p.xz) - 1.01, p.y - ground(p.xz)) * 0.55; }
float scene(vec3 p) { return min(metal(p), max(coffee(p), -p.y - 0.5)); }

vec3 sky(vec3 d) {
  float band = smoothstep(0.15, 0.5, sin(d.x * 5.0 + 1.2) * 0.5 + 0.35);
  return mix(vec3(0.36, 0.37, 0.39), vec3(1.0, 0.99, 0.97), clamp(smoothstep(0.0, 0.9, d.y) + 0.75 * band, 0.0, 1.0));
}

void main() {
  vec2 s = (uv * 2.0 - 1.0) * vec2(res.x / res.y, 1.0);
  vec3 o = 4.2 * vec3(sin(view.x) * cos(view.y), sin(view.y), -cos(view.x) * cos(view.y));
  vec3 f = normalize(-o), r = normalize(cross(vec3(0, 1, 0), f)), u = cross(f, r);
  vec3 dir = normalize(s.x * r + s.y * u + 2.9 * f);
  float t = 2.0, d = 1.0, near = 9.0, tn = 2.0;
  for (int i = 0; i < 110 && t < 6.5; i++) {
    d = scene(o + dir * t);
    if (d < near) { near = d; tn = t; }
    if (d < 0.0012) break;
    t += d * 0.9;
  }
  float pixel = tn / (2.9 * res.y) * 2.0;
  if (near > pixel) { color = vec4(0); return; }
  float alpha = d < 0.0012 ? 1.0 : 1.0 - smoothstep(0.0, pixel, near);
  vec3 p = o + dir * tn;
  vec2 e = vec2(0.003, -0.003);
  vec3 n = normalize(e.xyy * scene(p + e.xyy) + e.yyx * scene(p + e.yyx) + e.yxy * scene(p + e.yxy) + e.xxx * scene(p + e.xxx));
  vec3 l = normalize(vec3(-0.7, 0.85, -0.45)), c;
  if (metal(p) < coffee(p)) {
    c = sky(reflect(dir, n)) * vec3(0.86, 0.88, 0.90);
    c += pow(max(dot(reflect(dir, n), l), 0.0), 40.0);
  } else {
    float scale = mix(9.0, 34.0, fine);
    vec3 g = grains(p.xz * scale + 40.0);
    float tone = hash2(g.yz).x;
    vec2 tilt = (hash2(g.yz + 7.0) - 0.5) * mix(1.5, 0.7, fine) * (1.0 - 0.85 * press);
    n = normalize(n + vec3(tilt.x, 0.0, tilt.y));
    c = mix(vec3(0.20, 0.10, 0.05), vec3(0.46, 0.26, 0.13), tone);
    c *= mix(mix(0.25, 0.6, fine), 1.0, smoothstep(0.0, 0.12, g.x) * (1.0 - press) + press);
    // A soft shadow makes the clumps stand up.
    float shade = 1.0, k = 0.04;
    for (int i = 0; i < 14; i++) { float h = (p.y + l.y * k) - ground(p.xz + l.xz * k); shade = min(shade, 0.5 + 5.0 * h / k * 0.25); k += 0.045; }
    c *= 0.5 + 1.1 * max(dot(n, l), 0.0) * clamp(shade, 0.35, 1.0);
    c *= 1.0 + 3.2 * max(p.y - 0.03, 0.0) * (1.0 - press);
    c += press * 0.12 * pow(max(dot(reflect(dir, n), l), 0.0), 12.0);
    c *= 1.0 - 0.45 * smoothstep(0.82, 1.01, length(p.xz));
  }
  color = vec4(c * alpha, alpha);
}
