// A bottomless portafilter: a steel ring that leaves the underside of the basket open to see.
// Goes between room.glsl and a scene.
uniform float machine, wet, blond, pour; // machine: 1 when it is in place. wet: coffee breaking through the basket. blond: how far the shot has run out. pour: the stream

const float BASKET = 1.60, TIP = 1.36;
vec3 flowColor(float b) {
  vec3 c = mix(vec3(0.060, 0.020, 0.008), vec3(0.36, 0.155, 0.048), smoothstep(0.0, 0.45, b));
  return mix(c, vec3(0.88, 0.62, 0.32), smoothstep(0.40, 1.0, b));
}
// Holes sit on a hexagonal grid. xy: offset from the nearest hole, zw: which one
vec4 hole(vec2 p) {
  p *= 25.0;
  vec2 g = vec2(1.0, 1.7320508), a = mod(p, g) - g * 0.5, b = mod(p - g * 0.5, g) - g * 0.5;
  vec2 o = dot(a, a) < dot(b, b) ? a : b;
  return vec4(o, floor((p - o) * 2.0 + 0.5));
}
const float FIELD = 0.455; // the holes stop short of the edge, as on a real basket
float gather() { return smoothstep(0.55, 1.0, wet); }
// The coffee first hangs in a few places. They slide together into one tail.
vec2 strand(int i) {
  float a = float(i) * 2.4 + 0.5;
  return vec2(cos(a), sin(a)) * (0.17 + 0.05 * float(i)) * (1.0 - gather()) + 0.006 * vec2(sin(time * 1.7), cos(time * 1.3));
}
// How far the coffee hangs below the basket: beads, then a film, then tails.
float hang(vec2 p) {
  float l = length(p);
  float edge = FIELD + 0.016 * (noise(p * 7.0) - 0.5);
  if (l > edge + 0.01) return 0.0;
  vec4 h = hole(p);
  // The edge of a puck usually lets go first, and never all at once.
  float start = 0.5 * noise(h.zw * 0.17) + 0.2 * hash(h.zw) + 0.3 * smoothstep(0.45, 0.1, l);
  float bead = smoothstep(start * 0.55, start * 0.55 + 0.16, wet) * sqrt(max(0.0, 1.0 - dot(h.xy, h.xy) * 5.0)) * 0.020;
  float film = smoothstep(0.35, 0.75, wet) * smoothstep(edge, edge - 0.05, l);
  float ripples = 0.005 * noise(p * 16.0 + normalize(p + 0.001) * time * 0.5);
  float body = film * (0.014 + ripples);
  float g = gather(), tails = smoothstep(0.40, 0.75, wet);
  for (int i = 0; i < 4; i++) {
    float q = length(p - strand(i));
    float drop = (0.055 + 0.035 * g) * exp(-q * q * 26.0) + (0.10 + 0.06 * g) * exp(-q * 19.0);
    body = max(body, film * 0.014 + tails * drop);
  }
  return max(bead * (1.0 - film), body) * smoothstep(edge + 0.01, edge - 0.03, l);
}
float ringOf(vec3 p) {
  float l = length(p.xz);
  // A machined ring with a groove, a wide collar and two locking ears
  float d = smax(abs(l - 0.625) - 0.040, abs(p.y - 1.90) - 0.19, 0.035);
  d = max(d, 0.016 - length(vec2(l - 0.665, p.y - 1.78)));
  d = min(d, smax(abs(l - 0.645) - 0.075, abs(p.y - 2.10) - 0.040, 0.03));
  vec3 e = vec3(abs(p.x * 0.8 + p.z * 0.6), p.y - 2.10, p.z * 0.8 - p.x * 0.6);
  return min(d, length(max(abs(e - vec3(0.74, 0, 0)) - vec3(0.07, 0.022, 0.12), 0.0)) - 0.018);
}
float basket(vec3 p) {
  float y = p.y - BASKET;
  float l = length(p.xz);
  float d = smax((l - 0.535 - 0.05 * y) * 0.99, -y, 0.13);
  return max(d, y - 0.6);
}
float drip(vec3 p) { return max(max(BASKET + 0.003 - hang(p.xz) - p.y, p.y - BASKET - 0.02), length(p.xz) - FIELD - 0.012) * 0.40; }
// x: distance, y: how far along the handle
vec2 handle(vec3 p) {
  vec3 a = p - vec3(0.62, 1.93, -0.10), b = vec3(1.75, -0.05, -0.60);
  float t = clamp(dot(a, b) / dot(b, b), 0.0, 1.0);
  float r = t < 0.13 ? mix(0.052, 0.066, t / 0.13) : 0.078 + 0.050 * sin(clamp((t - 0.13) * 1.35, 0.0, 1.0) * 2.7);
  return vec2((length(a - b * t) - r) * 0.8, t);
}
// The group head of the machine, only needed when looking from above
bool withGroup = false;
float group(vec3 p) {
  float l = length(p.xz);
  float d = smax(l - 0.66, abs(p.y - 2.30) - 0.13, 0.05);
  return min(d, max(l - 0.50 - 0.02 * smoothstep(0.02, 0.0, abs(p.y - 2.62)), 2.30 - p.y));
}
float machinery(vec3 p) {
  float d = min(min(ringOf(p), basket(p)), min(handle(p).x, wet > 0.001 ? drip(p) : 9.0));
  return withGroup ? min(d, group(p)) : d;
}

vec3 portafilter(vec3 c, vec3 o, vec3 d, bool fromAbove) {
  if (machine < 0.01) return c;
  withGroup = fromAbove;
  o.y -= 2.0 * (1.0 - machine);
  // Skip everything below the lowest drop.
  if (max((o + d * 2.6).y, (o + d * 7.0).y) < TIP - 0.1) return c;
  float t = fromAbove ? 1.6 : 2.6, s = 1.0, near = 9.0, tn = t;
  for (int i = 0; i < 100; i++) {
    s = machinery(o + d * t);
    if (s < near) { near = s; tn = t; }
    if (s < 0.0007 || t > FAR) break;
    t += s * 0.9;
  }
  float px = 0.004;
  if (near > px) return c;
  vec3 p = o + d * tn;
  vec2 e = vec2(0.0016, -0.0016);
  vec3 n = normalize(e.xyy * machinery(p + e.xyy) + e.yyx * machinery(p + e.yyx) + e.yxy * machinery(p + e.yxy) + e.xxx * machinery(p + e.xxx));
  vec3 m = reflect(d, n), k;
  float l = length(p.xz), facing = max(dot(-d, n), 0.0), fresnel = pow(1.0 - facing, 5.0);
  vec2 grip = handle(p);
  float hanging = hang(p.xz);
  bool coffee = wet > 0.001 && hanging > 0.003 && drip(p) < 0.003;
  if (coffee) {
    // Tiger stripes: dark and pale threads pulled towards the middle
    vec2 way = p.xz / max(l, 0.02);
    float deepIn = log(l + 0.05) * 3.2 + time * 0.45;
    float thread = 0.55 * noise(vec2(dot(way, vec2(3.1, 5.3)) + 7.0, deepIn)) + 0.30 * noise(vec2(dot(way, vec2(-9.0, 6.0)) + 3.0, deepIn * 1.7)) + 0.15 * noise(p.xz * 40.0);
    float early = smoothstep(0.02, 0.35, blond);
    k = flowColor(clamp(blond + (smoothstep(0.25, 0.75, thread) - 0.5) * 0.62 * early, 0.0, 1.0));
    // Light bounces up from the table and glows through thin coffee.
    k *= 0.58 + 0.42 * max(dot(n, normalize(vec3(-0.5, -0.5, -0.7))), 0.0) + 0.25 * facing;
    k += flowColor(min(1.0, blond + 0.25)) * 0.22 * (1.0 - facing) * early;
    float gloss = pow(max(dot(n, normalize(vec3(-0.42, -0.42, -0.80))), 0.0), 90.0) + 0.35 * pow(max(dot(n, normalize(vec3(0.55, -0.35, -0.75))), 0.0), 60.0);
    k += vec3(1.0, 0.96, 0.90) * gloss * 0.75 + chrome(m) * (0.025 + 0.55 * fresnel);
  } else if (grip.x < min(ringOf(p), basket(p)) && grip.y > 0.13) {
    // Oiled walnut
    vec3 q = p * vec3(2.2, 17.0, 17.0);
    float grain = fbm(vec2(q.x + 0.8 * noise(q.yz * 0.4), q.y + q.z * 0.6));
    k = mix(vec3(0.085, 0.036, 0.016), vec3(0.34, 0.165, 0.075), smoothstep(0.25, 0.75, grain));
    k *= 0.40 + 0.75 * max(dot(n, normalize(vec3(-0.35, 0.75, -0.55))), 0.0) + 0.18 * day;
    k += chrome(m) * (0.03 + 0.30 * fresnel);
  } else {
    k = chrome(m) * vec3(0.90, 0.91, 0.92);
    float under = smoothstep(-0.55, -0.92, n.y) * step(l, 0.56);
    // The basket is brushed, so its underside shows soft light instead of sharp reflections.
    vec3 soft = mix(vec3(0.21, 0.235, 0.24), vec3(0.62), day) * (0.70 + 0.55 * smoothstep(-0.5, 0.5, -p.x - p.z * 0.7));
    k = mix(k, soft * (0.94 + 0.10 * noise(vec2(l * 190.0, 1.0))), 0.85 * under);
    vec4 h = hole(p.xz);
    float open = smoothstep(0.31, 0.19, length(h.xy)) * step(length((p.xz * 25.0 - h.xy) / 25.0), FIELD - 0.012) * under;
    k = mix(k, vec3(0.014, 0.010, 0.009), open);
    k += 0.16 * under * step(length(p.xz), FIELD) * smoothstep(0.05, 0.0, abs(length(h.xy + vec2(0.03)) - 0.33)) * soft;
    // Shade in the gap between ring and basket, and a warm bounce from the coffee
    if (p.y < 1.80 && l > 0.50) k *= mix(0.30, 1.0, smoothstep(0.0, 0.055, abs(l - 0.575)));
    k += flowColor(blond) * 0.22 * smoothstep(0.55, 1.0, wet) * under;
  }
  return mix(c, k, smoothstep(px, 0.0, near));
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
// One thread of espresso around the vertical line through `at`. p: where the ray passes that line. fall: how far it has dropped, ground: where it lands
vec3 thread(vec3 c, vec3 d, vec3 p, vec2 at, float fall, float ground, float i) {
  fall = max(fall, 0.0);
  float whole = smoothstep(0.35, 0.90, pour), g = gather();
  // Everything moves with the liquid, which speeds up as it falls.
  float along = sqrt(fall + 0.02);
  float ripple = noise(vec2(along * 11.0 - time * 7.0, i * 7.0 + 1.0)) - 0.5;
  float w = mix(0.020, 0.040, g) * mix(0.60, 1.0, pour) / sqrt(1.0 + 1.5 * fall) * (1.0 + 0.45 * smoothstep(0.05, 1.1, fall) * ripple);
  // The first drops let go one by one, each with a thin tail above it.
  float phase = fract(along * 1.7 - time * 1.9 + i * 0.37), head = (phase - 0.62) / 0.13;
  float drop = head > 0.0 ? sqrt(max(0.0, 1.0 - head * head)) : exp(head * 1.6) * step(0.05, phase);
  w = mix(0.027 * drop * step(0.01, pour), w, whole);
  w += 0.030 * whole * exp((ground - p.y) * 55.0); // it spreads where it lands
  if (w < 0.0015) return c;
  vec3 side = normalize(vec3(d.z, 0, -d.x));
  float sway = 0.045 * fall * (noise(vec2(time * 0.8 - along * 1.3, i + 5.0)) - 0.5);
  float x = dot(p - vec3(at.x, p.y, at.y), side) / w - sway / w;
  if (abs(x) > 1.0) return c;
  float streak = noise(vec2(x * 1.8 + i * 3.0, along * 5.0 - time * 5.0)) - 0.5;
  vec3 body = flowColor(clamp(blond + 0.26 * streak * smoothstep(0.02, 0.3, blond), 0.0, 1.0));
  return mix(c, liquid(body, flowColor(min(1.0, blond + 0.28)) * 1.1, x, ripple * 0.5, d), smoothstep(1.0, 1.0 - min(0.6, 0.0045 / w), abs(x)));
}
