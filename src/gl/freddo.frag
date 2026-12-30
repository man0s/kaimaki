// A tall glass of freddo: ice, cold coffee and a thick foam. Needs room.glsl in front of it.
uniform vec2 tilt;
uniform float level, foam, milk, ice, shake; // foam: thickness. milk: 1 for white milk foam. ice: 1 when the cubes are in

const float TOP = 0.92, LOW = -0.84, INSIDE = -0.72;
const float A = 0.50, B = 0.085; // radius = A + B * height
const float GLASS = 0.035;

// Where a ray crosses a cone with this radius, between two heights. x > y means it misses.
vec2 cone(vec3 o, vec3 d, float a, float lo, float hi) {
  float k = a + B * o.y;
  float qa = dot(d.xz, d.xz) - B * B * d.y * d.y, qb = dot(o.xz, d.xz) - k * B * d.y, qc = dot(o.xz, o.xz) - k * k;
  float h = qb * qb - qa * qc;
  if (h < 0.0) return vec2(1, 0);
  h = sqrt(h);
  vec2 t = vec2(-qb - h, -qb + h) / qa;
  float y0 = (lo - o.y) / d.y, y1 = (hi - o.y) / d.y;
  return vec2(max(t.x, min(y0, y1)), min(t.y, max(y0, y1)));
}
vec3 side(vec3 p) { return normalize(vec3(p.x, -B * length(p.xz), p.z)); }

float cubes(vec3 p) {
  float d = 9.0;
  for (int i = 0; i < 8; i++) {
    float k = float(i), a = k * 2.4 + 0.7;
    vec3 c = vec3(cos(a) * 0.215, -0.52 + k * 0.155, sin(a) * 0.215);
    c.y += (1.0 - ice) * (2.6 + k * 0.5);
    c.y += 0.012 * sin(time * 0.9 + k * 2.0) * step(0.99, ice);
    vec3 q = p - c;
    float s = sin(k * 1.7 + 0.3), t = cos(k * 1.7 + 0.3);
    q.xz = mat2(t, s, -s, t) * q.xz;
    q.xy = mat2(0.94, 0.34, -0.34, 0.94) * q.xy;
    q = abs(q) - 0.125;
    d = min(d, length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0) - 0.035);
  }
  return d;
}
vec3 cubeNormal(vec3 p) {
  vec2 e = vec2(0.003, -0.003);
  return normalize(e.xyy * cubes(p + e.xyy) + e.yyx * cubes(p + e.yyx) + e.yxy * cubes(p + e.yxy) + e.xxx * cubes(p + e.xxx));
}
// How far along the ray the first cube is, or -1
float findCube(vec3 o, vec3 d, float a, float b) {
  if (ice < 0.01) return -1.0;
  float t = a;
  for (int i = 0; i < 44; i++) {
    float s = cubes(o + d * t);
    if (s < 0.002) return t;
    t += s;
    if (t > b) break;
  }
  return -1.0;
}
vec3 iceColor(vec3 p, vec3 d, vec3 behind) {
  vec3 n = cubeNormal(p);
  float f = 0.06 + 0.94 * pow(1.0 - abs(dot(d, n)), 4.0);
  float frost = fbm(p.xy * 9.0 + p.z * 7.0);
  vec3 c = mix(behind * vec3(0.86, 0.94, 0.97), room(refract(d, n, 0.76)) * 0.7 + glow * 0.12 + 0.05 + 0.45 * day, 0.45);
  c += (0.10 + 0.12 * day) * smoothstep(0.45, 0.8, frost);
  return c + room(reflect(d, n)) * f * 0.7;
}

float surface(vec3 p) {
  float slop = shake * 0.07 * (noise(p.xz * 5.0 + time * 9.0) - 0.5);
  return p.y - level - dot(p.xz, tilt) - slop;
}
// Where the foam ends and the coffee starts, never a straight line
float seam(vec3 p) {
  float around = atan(p.x, -p.z);
  return foam * (0.88 + 0.24 * noise(vec2(around * 3.0, time * 0.12 + shake * time * 3.0)) + 0.05 * noise(vec2(around * 9.0, 3.0)));
}
vec3 foamColor(vec2 q, float deepIn) {
  vec3 tan_ = mix(vec3(0.83, 0.62, 0.38), vec3(0.58, 0.34, 0.16), smoothstep(0.1, 1.0, deepIn));
  vec3 white = mix(vec3(0.97, 0.94, 0.89), vec3(0.88, 0.78, 0.66), smoothstep(0.75, 1.0, deepIn));
  float n = fbm(q * 5.0);
  vec3 c = mix(tan_, white, milk) * (0.90 + 0.18 * n);
  // Tiny bubbles, fewer in milk foam because it is finer
  vec2 g = q * 34.0, id = floor(g);
  float size = hash(id), b = length(fract(g) - 0.5 - 0.3 * (vec2(hash(id + 3.0), hash(id + 7.0)) - 0.5));
  float some = step(mix(0.45, 0.86, milk), size);
  return c * (1.0 - some * 0.16 * smoothstep(0.08, 0.0, abs(b - 0.34 * size))) + some * 0.05 * smoothstep(0.3 * size, 0.0, b);
}

vec4 cup(vec3 o, vec3 d, vec3 back) {
  vec2 a = cone(o, d, A, LOW, TOP);
  if (a.x > a.y) return vec4(back, 0);
  vec3 in1 = o + d * a.x, out1 = o + d * a.y;
  vec3 c = back;
  bool sideOut = out1.y > LOW + 0.004 && out1.y < TOP - 0.004, sideIn = in1.y > LOW + 0.004 && in1.y < TOP - 0.004;
  if (sideOut) c = wall(c, d, side(out1), 0.5);
  // Heavy glass base
  float foot = smoothstep(INSIDE, INSIDE - 0.05, in1.y);
  c = mix(c, glow * 0.25 + 0.30 * day + 0.45 * room(refract(d, side(in1), 0.66)), 0.6 * foot);

  vec2 b = cone(o, d, A - GLASS, INSIDE, TOP);
  if (b.x < b.y) {
    vec3 p0 = o + d * b.x, p1 = o + d * b.y;
    if (p1.y < TOP - 0.004) c = wall(c, d, side(p1), 0.4);
    float s0 = surface(p0), s1 = surface(p1);
    float t0 = b.x, t1 = b.y;
    bool fromTop = s0 > 0.0;
    bool wet = level > INSIDE + 0.01 && (s0 < 0.0 || s1 < 0.0);
    if (wet && s0 * s1 < 0.0) {
      float lo = b.x, hi = b.y;
      for (int i = 0; i < 12; i++) { float m = 0.5 * (lo + hi); if (surface(o + d * m) * s0 > 0.0) lo = m; else hi = m; }
      if (fromTop) t0 = lo; else t1 = lo;
    }
    if (wet) {
      vec3 p = o + d * t0;
      float r = length(p.xz), R = A - GLASS + B * p.y;
      float lit = 0.55 + 0.60 * smoothstep(-0.55, 0.50, -p.x);
      if (fromTop) {
        c = foamColor(p.xz * 1.6, 0.0) * (0.70 + 0.40 * smoothstep(-0.5, 0.5, -p.x - p.z * 0.4));
        c *= 0.72 + 0.28 * smoothstep(0.0, 0.10, R - r);
        if (foam < 0.05) c = mix(vec3(0.10, 0.04, 0.015), c, 0.5);
      } else {
        float depth = -surface(p), edge = seam(p);
        // Cold coffee: nearly black, with ice showing where it touches the glass
        vec3 light = room(normalize(d + vec3(0, 0.25, 0))) * 0.4 + vec3(0.95, 0.80, 0.62) * (0.35 + 0.5 * smoothstep(-0.4, 0.5, -p.x));
        vec3 body = light * exp(-(t1 - t0) * vec3(4.0, 10.0, 20.0)) + vec3(0.034, 0.013, 0.006);
        float hit = findCube(o, d, t0, min(t1, t0 + 0.5));
        if (hit > 0.0) body = mix(body, iceColor(o + d * hit, d, vec3(0.42, 0.20, 0.08)) * vec3(0.85, 0.62, 0.42), exp(-(hit - t0) * 4.5) * 0.95);
        vec2 q = vec2(atan(p.x, -p.z) * 0.9, p.y * 1.7);
        vec3 head = foamColor(q, depth / max(edge, 0.01)) * lit;
        // Freddo foam melts into the coffee; milk foam floats on it.
        float soft = mix(0.16, 0.025, milk) * min(1.0, foam * 6.0);
        vec3 mid = mix(body, vec3(0.27, 0.12, 0.045) * lit, 0.75 * smoothstep(edge + 0.30, edge, depth) * step(0.03, foam));
        c = mix(head, mid, smoothstep(edge - soft * 0.4, edge + soft * 0.6 + 0.002, depth));
      }
    }
    // Ice above the drink
    float dry = findCube(o, d, b.x, fromTop && wet ? t0 : (wet ? b.x : t1));
    if (dry > 0.0) c = iceColor(o + d * dry, d, c);
    if (p0.y < TOP - 0.004) c = wall(c, d, side(p0), 0.35);
  }
  if (sideIn) {
    c = wall(c, d, side(in1), 1.0);
    // Cold glass fogs up a little where the drink is.
    float mist = smoothstep(0.35, 0.75, fbm(vec2(atan(in1.x, -in1.z) * 7.0, in1.y * 7.0))) * smoothstep(level + 0.1, level - 0.2, in1.y) * smoothstep(0.9, 1.0, ice);
    c = mix(c, glow * 0.4 + 0.25 + 0.5 * day, 0.07 * mist);
  }
  return vec4(c, 1);
}
vec3 rim(vec3 c, vec3 o, vec3 d) {
  float t = 0.0, s, near = 9.0, tn = 0.0, R = A + B * TOP - GLASS * 0.5;
  for (int i = 0; i < 48; i++) {
    vec3 p = o + d * t - vec3(0, TOP, 0);
    s = length(vec2(length(p.xz) - R, p.y)) - 0.0185;
    if (s < near) { near = s; tn = t; }
    if (s < 0.0006 || t > FAR) break;
    t += s;
  }
  float px = 0.0045;
  if (near > px) return c;
  vec3 p = o + d * tn - vec3(0, TOP, 0);
  vec3 n = normalize(p - vec3(normalize(p.xz) * R, 0).xzy);
  float f = 0.10 + 0.9 * pow(1.0 - abs(dot(n, d)), 3.0);
  return mix(c, mix(c * 0.8, room(refract(d, n, 0.66)), 0.35) + room(reflect(d, n)) * f + glow * 0.10, smoothstep(px, 0.0, near));
}
vec3 table(vec3 p) {
  float r = length(p.xz);
  vec3 c = mix(deep * 0.30 + glow * 0.20 * exp(-r * r * 0.7), deep * 0.92, day);
  c *= mix(0.9 + 0.2 * noise(p.xz * vec2(3.0, 60.0)), 1.0, day);
  return c * (1.0 - mix(0.80, 0.40, day) * smoothstep(0.85, 0.35, r));
}

void main() {
  vec2 s;
  vec3 o, d;
  camera(3.9, s, o, d);
  o.x += shake * 0.05 * sin(time * 38.0);
  vec3 c = backdrop(o, d);
  float t = (FLOOR - o.y) / d.y;
  if (d.y < 0.0) {
    vec3 p = o + d * t, k = table(p);
    vec4 image = cup(p + vec3(0, 0.002, 0), reflect(d, vec3(0, 1, 0)), k);
    k = mix(k, image.rgb, image.a * 0.30 * exp(-1.1 * max(0.0, length(p.xz) - 0.4)));
    c = mix(k, c, smoothstep(0.6, 5.0, p.z));
  }
  c = cup(o, d, c).rgb;
  color = finish(rim(c, o, d));
}
