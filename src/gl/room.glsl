// The room every drink stands in: light, camera, glass, metal and steam. Goes in front of a scene.
uniform vec2 res;
uniform float time, spin, seed, day; // seed: another number every frame. day: 1 for a bright room
uniform float zoom, lift, shift, view; // view: camera angle above the table
uniform vec3 deep, glow, accent;

const float FLOOR = -0.84, FAR = 8.0;

float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + 1.0), f.x), f.y);
}
float fbm(vec2 p) {
  float v = 0.0, a = 0.5;
  for (int i = 0; i < 5; i++) { v += a * noise(p); p = mat2(1.6, 1.2, -1.2, 1.6) * p; a *= 0.5; }
  return v;
}
// Where a ray crosses an upright can around the middle. x > y means it misses. Nothing outside needs a closer look.
vec2 can(vec3 o, vec3 d, float r, float low, float high) {
  float a = dot(d.xz, d.xz), b = dot(o.xz, d.xz), h = b * b - a * (dot(o.xz, o.xz) - r * r);
  if (h < 0.0) return vec2(1, 0);
  h = sqrt(h);
  vec2 y = (vec2(low, high) - o.y) / d.y;
  return vec2(max(max((-b - h) / a, min(y.x, y.y)), 0.0), min((-b + h) / a, max(y.x, y.y)));
}
bool ball(vec3 o, vec3 d, vec3 at, float r) { vec3 q = at - o; float t = dot(q, d); return dot(q, q) - t * t < r * r; }
// A polished table is never a perfect mirror: the further from it, the softer the picture.
vec3 mirror(vec3 d, float rough) {
  float a = 6.2831853 * hash(gl_FragCoord.xy + seed * 5.7), r = rough * sqrt(hash(gl_FragCoord.yx + seed * 3.1 + 17.0));
  return reflect(d, normalize(vec3(r * cos(a), 1.0, r * sin(a))));
}
float smax(float a, float b, float k) { float h = max(k - abs(a - b), 0.0) / k; return max(a, b) + h * h * k * 0.25; }

// Light that came through coffee and falls on the table
vec3 amber(vec3 c, float k) { return mix(c + vec3(0.62, 0.22, 0.05) * 0.40 * k, mix(c, vec3(1.0, 0.80, 0.55), 0.62 * k), day); }

// The room: one tall window, a warm lamp and a dim ceiling.
vec3 room(vec3 d) {
  float az = atan(d.x, -d.z) + spin, el = asin(clamp(d.y, -1.0, 1.0));
  vec3 c = mix(deep * 0.35, glow * 0.4, smoothstep(-0.2, 1.2, el));
  vec2 w = vec2(az + 0.95, el - 0.42);
  float window = smoothstep(0.24, 0.215, abs(w.x)) * smoothstep(0.48, 0.45, abs(w.y));
  window *= smoothstep(0.008, 0.02, abs(w.x)) * smoothstep(0.008, 0.02, abs(w.y + 0.08));
  c += window * vec3(0.90, 0.98, 1.0) * 2.6;
  vec2 v = vec2(az - 1.35, el - 0.25);
  c += accent * 1.5 * smoothstep(0.10, 0.05, abs(v.x)) * smoothstep(0.75, 0.55, abs(v.y));
  c += vec3(0.8, 0.95, 1.0) * 0.5 * smoothstep(1.15, 1.4, el);
  return c;
}
vec3 backdrop(vec3 o, vec3 d) {
  vec2 p = d.xy / max(d.z, 0.2);
  vec2 q = p - vec2(0.05, -0.22);
  return mix(deep * 0.42 + glow * 0.50 * exp(-dot(q, q) * 16.0), deep * (0.86 + 0.30 * exp(-dot(q, q) * 10.0)), day);
}

// One thin glass wall in front of whatever is behind it
vec3 wall(vec3 behind, vec3 d, vec3 n, float strength) {
  float c = abs(dot(d, n));
  float f = 0.05 + 0.95 * pow(1.0 - c, 5.0);
  float edge = pow(1.0 - c, 3.0);
  vec3 r = room(reflect(d, faceforward(n, d, n)));
  return behind * (1.0 - mix(0.45, 0.62, day) * edge) + r * min(1.0, f * 1.7) * strength + (glow + 0.25) * pow(1.0 - c, 5.0) * 0.55 * strength * (1.0 - 0.85 * day);
}

// What polished steel sees: a sharp horizon, the lights above it and the table below.
vec3 chrome(vec3 m) {
  float y = m.y + 0.03 * sin(atan(m.x, -m.z) * 3.0);
  // Steel is nearly colourless; it only borrows a hint from the room.
  vec3 tint = mix(vec3(dot(glow, vec3(0.333))), glow, 0.22), dim = mix(vec3(dot(deep, vec3(0.333))), deep, 0.35);
  vec3 above = mix(mix(tint * 0.70 + 0.04, vec3(0.66, 0.70, 0.71), smoothstep(0.0, 0.9, y)), vec3(0.97), day * 0.85);
  vec3 under = mix(mix(dim * 0.8, tint * 0.50, smoothstep(-0.9, -0.1, y)), mix(vec3(0.72), vec3(0.26, 0.29, 0.30), smoothstep(-0.8, -0.05, y)), day);
  vec3 c = mix(under, above, smoothstep(-0.05, 0.05, y));
  float az = atan(m.x, -m.z);
  c += vec3(0.95, 0.99, 1.0) * mix(0.85, 0.35, day) * smoothstep(0.30, 0.22, abs(az + 0.85 + spin * 0.4)) * smoothstep(0.75, 0.6, abs(m.y));
  c *= 1.0 - 0.55 * smoothstep(0.20, 0.10, abs(az - 0.15)) * smoothstep(0.8, 0.5, abs(m.y));
  return c + accent * mix(0.45, 0.10, day) * smoothstep(0.16, 0.05, abs(az - 1.25)) * smoothstep(0.7, 0.5, abs(m.y));
}

// Falling liquid. x: across it, -1 to 1. It is a thin rod, so it bends the light: paler at the edges, with the window running down it.
vec3 liquid(vec3 body, vec3 edge, float x, float ripple, vec3 d) {
  vec3 ahead = normalize(vec3(d.x, 0, d.z)), side = vec3(ahead.z, 0, -ahead.x);
  float z = sqrt(max(0.0, 1.0 - x * x));
  vec3 n = normalize(side * x - ahead * z + vec3(0, ripple, 0));
  vec3 k = mix(edge, body, smoothstep(0.15, 0.85, z));
  k *= 0.50 + 0.62 * max(dot(n, normalize(vec3(-0.62, 0.35, -0.70))), 0.0) + 0.12 * day;
  return k + min(room(reflect(d, n)), vec3(1.3)) * (0.07 + 0.55 * pow(1.0 - z, 3.0));
}
void camera(float lens, out vec2 s, out vec3 o, out vec3 d) {
  s = (uv * 2.0 - 1.0) * vec2(res.x / res.y, 1.0);
  s -= vec2(shift, lift);
  s /= min(1.0, res.x / res.y * 1.25) * zoom;
  o = 4.85 * vec3(0, sin(view), -cos(view));
  vec3 f = normalize(vec3(0, -0.06, 0) - o), r = vec3(1, 0, 0), u = cross(f, r);
  d = normalize(s.x * r + s.y * u + lens * f);
}
vec3 steam(vec2 s) {
  vec2 v = vec2(s.x, s.y - 0.36);
  if (abs(v.x) > 0.85 || v.y < 0.0 || v.y > 1.15) return vec3(0);
  float bend = 0.16 * sin(v.y * 3.2 - time * 0.7);
  float wisp = fbm(vec2((v.x + bend) * 4.2, v.y * 1.6 - time * 0.42)) * fbm(vec2((v.x - bend) * 7.0 + 9.0, v.y * 2.3 - time * 0.6));
  float k = smoothstep(0.16, 0.46, wisp) * exp(-v.x * v.x * 7.0) * smoothstep(0.0, 0.35, v.y) * smoothstep(1.15, 0.4, v.y);
  return vec3(0.80, 0.90, 0.92) * k * 0.33 * (1.0 - 0.6 * day);
}
vec4 finish(vec3 c) {
  // A bright room is already in screen colours; only the highlights need taming.
  c = mix(pow(c * (1.0 + c * 0.12) / (1.0 + c * 0.42), vec3(0.80)), min(c, 1.0), day);
  return vec4(c + (hash(gl_FragCoord.xy) - 0.5) / 160.0, 1.0);
}
