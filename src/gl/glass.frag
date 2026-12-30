// A double-walled espresso glass on a dark bar.
// Both walls are thin shells, so light passes straight through and only reflections and edges give them away.
// Needs room.glsl in front of it.
uniform vec2 tilt;
uniform float level, mark, heat, clear, pour;
uniform float slide; // how far the glass has moved to the side, away from the stream
uniform vec3 tint; // what a clear drink takes out of the light
uniform float machine, wet, blond; // machine: 1 when the portafilter is in place. wet: coffee breaking through the basket. blond: how far the shot has run out

const float RIM = 0.80;
const vec3 BOWL = vec3(0.76, 0.95, 0.76); // inner wall: an ellipsoid cut open at the rim
const float MID = 0.30;

// Shapes
float outer(vec3 p) {
  float t = clamp((p.y + 0.82) / 1.62, 0.0, 1.0);
  float r = 0.44 + 1.32 * t - 1.07 * t * t;
  return max(smax((length(p.xz) - r) * 0.72, -p.y - 0.82, 0.14), p.y - RIM);
}
float bowlRadius(float y) { return BOWL.x * sqrt(max(0.0, 1.0 - pow((y - MID) / BOWL.y, 2.0))); }
vec3 outerNormal(vec3 p) { vec2 e = vec2(0.002, -0.002); return normalize(e.xyy * outer(p + e.xyy) + e.yyx * outer(p + e.yyx) + e.yxy * outer(p + e.yxy) + e.xxx * outer(p + e.xxx)); }
vec3 innerNormal(vec3 p) { return normalize((p - vec3(0, MID, 0)) / (BOWL * BOWL)); }

// Where a ray goes in and comes out again. x > y means it misses.
vec2 crossOuter(vec3 o, vec3 d) {
  float a = 0.0, b = FAR; bool hit = false;
  for (int i = 0; i < 56; i++) { float s = outer(o + d * a); if (s < 0.0008) { hit = true; break; } a += s; if (a > FAR) break; }
  if (!hit) return vec2(1, 0);
  for (int i = 0; i < 56; i++) { float s = outer(o + d * b); if (s < 0.0008) break; b -= s; if (b < a) break; }
  return vec2(a, b);
}
vec2 crossInner(vec3 o, vec3 d) {
  vec3 p = (o - vec3(0, MID, 0)) / BOWL, q = d / BOWL;
  float a = dot(q, q), b = dot(p, q), c = dot(p, p) - 1.0, h = b * b - a * c;
  if (h < 0.0) return vec2(1, 0);
  h = sqrt(h);
  vec2 t = vec2(-b - h, -b + h) / a;
  float top = (RIM - o.y) / d.y;
  if (d.y < 0.0) t.x = max(t.x, top); else t.y = min(t.y, top);
  return t;
}

float surface(vec3 p) {
  float r = length(p.xz);
  float wave = 0.006 * sin(r * 42.0 - time * 11.0) * exp(-r * 4.0) * pour;
  return p.y - level - dot(p.xz, tilt) - wave;
}
// Crema starts as dark as the first drops and gets paler with the stream.
vec3 age() { return mix(vec3(0.40, 0.28, 0.20), vec3(1.10, 1.14, 1.20), smoothstep(0.0, 0.75, blond)); }
vec3 crema(vec2 p, float r) {
  float a = r * 1.7;
  vec2 q = mat2(cos(a), sin(a), -sin(a), cos(a)) * p;
  float n = fbm(q * 4.0 + 1.6 * fbm(q * 3.0 + 4.0));
  float stripe = fbm(vec2(atan(q.y, q.x) * 3.0, r * 9.0) + n * 2.0);
  vec3 c = mix(vec3(0.80, 0.52, 0.25), vec3(0.46, 0.22, 0.075), smoothstep(0.32, 0.72, n));
  c = mix(c, vec3(0.33, 0.14, 0.045), 0.55 * smoothstep(0.52, 0.75, stripe));
  // Fine bubbles, more of them towards the wall.
  vec2 g = q * 46.0, id = floor(g);
  float size = hash(id), b = length(fract(g) - 0.5 - 0.25 * (vec2(hash(id + 3.0), hash(id + 7.0)) - 0.5));
  float some = step(0.80 - 0.45 * smoothstep(0.3, 0.6, r), size);
  c += some * 0.13 * smoothstep(0.32 * size, 0.22 * size, b) - some * 0.10 * smoothstep(0.07, 0.0, abs(b - 0.34 * size));
  return c * age();
}

vec3 table(vec3 p, vec3 d) {
  float r = length(p.xz);
  vec3 c = mix(deep * 0.30 + glow * 0.20 * exp(-r * r * 0.7), deep * 0.92, day);
  c *= mix(0.9 + 0.2 * noise(p.xz * vec2(3.0, 60.0)), 1.0, day);
  c *= 1.0 - mix(0.80, 0.42, day) * smoothstep(0.95, 0.35, r);
  // Light that came through the coffee
  vec2 q = p.xz - vec2(0.75, 0.12);
  float fill = smoothstep(-0.5, 0.3, level) * (1.0 - clear);
  c += vec3(0.62, 0.22, 0.05) * 0.40 * fill * exp(-dot(q * vec2(1.4, 3.4), q * vec2(1.4, 3.4)) * 2.6);
  return c;
}

// A bottomless portafilter: a steel ring that leaves the underside of the basket open to see
const float BASE = 1.60, TIP = 1.36;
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
  float y = p.y - BASE;
  float l = length(p.xz);
  float d = smax((l - 0.535 - 0.05 * y) * 0.99, -y, 0.13);
  return max(d, y - 0.6);
}
float drip(vec3 p) { return max(max(BASE + 0.003 - hang(p.xz) - p.y, p.y - BASE - 0.02), length(p.xz) - FIELD - 0.012) * 0.40; }
// x: distance, y: how far along the handle
vec2 handle(vec3 p) {
  vec3 a = p - vec3(0.62, 1.93, -0.10), b = vec3(1.75, -0.05, -0.60);
  float t = clamp(dot(a, b) / dot(b, b), 0.0, 1.0);
  float r = t < 0.13 ? mix(0.052, 0.066, t / 0.13) : 0.078 + 0.050 * sin(clamp((t - 0.13) * 1.35, 0.0, 1.0) * 2.7);
  return vec2((length(a - b * t) - r) * 0.8, t);
}
float machinery(vec3 p) { return min(min(ringOf(p), basket(p)), min(handle(p).x, wet > 0.001 ? drip(p) : 9.0)); }

vec3 portafilter(vec3 c, vec3 o, vec3 d) {
  if (machine < 0.01) return c;
  o.y -= 2.0 * (1.0 - machine);
  // Skip everything below the lowest drop.
  if (max((o + d * 2.6).y, (o + d * 7.0).y) < TIP - 0.1) return c;
  float t = 2.6, s = 1.0, near = 9.0, tn = t;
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

// One stream from the middle of the basket: almost black at first, then hazel, then pale once the good part is over.
// The part above the rim is drawn after the glass, the rest inside it.
vec3 streams(vec3 c, vec3 o, vec3 d, bool above) {
  if (pour < 0.01) return c;
  bool caught = abs(slide) < 0.6;
  float g = gather();
  for (int i = 0; i < 4; i++) {
    if (i > 0 && g > 0.995) break;
    vec2 at = strand(i), q = o.xz - at;
    float t = -dot(q, d.xz) / dot(d.xz, d.xz);
    vec3 p = o + d * t;
    if (t < 0.0 || p.y > TIP + 0.16 || p.y < FLOOR || above != (!caught || p.y > RIM + 0.07) || (caught && surface(p - vec3(slide, 0, 0)) < 0.0)) continue;
    // Falling liquid gets thinner, and sways a little like a mouse's tail.
    float fall = max(0.0, TIP + 0.1 - p.y);
    float w = (mix(0.017, 0.036, g) / sqrt(1.0 + 1.6 * fall) + 0.0016 * sin(p.y * 13.0 + time * 15.0)) * mix(0.55, 1.0, pour);
    float sway = 0.012 * fall * sin(p.y * 4.0 + time * 3.1 + float(i));
    // Before the stream is steady it comes in drops.
    float drops = smoothstep(0.0, 0.25, sin(p.y * 7.0 + time * 13.0 + float(i) * 2.0) + pour * 3.4 - 1.0);
    float x = (p.x - at.x - sway) / w;
    vec3 k = flowColor(clamp(blond + 0.10 * (noise(vec2(p.y * 5.0 + time * 7.0, 3.0)) - 0.5), 0.0, 1.0));
    k = k * (0.55 + 0.65 * smoothstep(1.0, -0.6, x)) + k * 0.5 * smoothstep(0.35, 0.0, abs(x - 0.55)) + vec3(1.0, 0.95, 0.86) * 0.38 * smoothstep(0.17, 0.0, abs(x + 0.45));
    c = mix(c, k, smoothstep(w, w * 0.8, length(p.xz - at - vec2(sway, 0.0))) * drops);
  }
  return c;
}

vec4 cup(vec3 o, vec3 d, vec3 back) {
  vec2 a = crossOuter(o, d);
  if (a.x > a.y) return vec4(back, 0);
  vec2 b = crossInner(o, d);
  bool bowl = b.x < b.y;
  vec3 c = back;
  vec3 out1 = o + d * a.y, in1 = o + d * a.x;
  if (out1.y < RIM - 0.004) c = wall(c, d, outerNormal(out1), 0.45);
  // Thick base of the outer shell
  float foot = smoothstep(-0.64, -0.80, in1.y);
  c = mix(c, glow * 0.35 + 0.35 * room(refract(d, outerNormal(in1), 0.66)), 0.55 * foot);

  if (bowl) {
    vec3 p0 = o + d * b.x, p1 = o + d * b.y;
    if (p1.y < RIM - 0.004) {
      c = wall(c, d, innerNormal(p1), 0.55);
      c = mix(c, accent, 0.55 * smoothstep(0.012, 0.004, abs(p1.y - mark)));
    }
    // Liquid: the part of the ray inside the bowl that is below the surface
    float t0 = b.x, t1 = b.y, s0 = surface(p0), s1 = surface(p1);
    bool wet = s0 < 0.0 || s1 < 0.0, fromTop = s0 > 0.0;
    if (wet) {
      if (s0 * s1 < 0.0) {
        float lo = b.x, hi = b.y;
        for (int i = 0; i < 12; i++) { float m = 0.5 * (lo + hi); if (surface(o + d * m) * s0 > 0.0) lo = m; else hi = m; }
        if (fromTop) t0 = lo; else t1 = lo;
      }
      vec3 p = o + d * t0;
      float len = t1 - t0, depth = -surface(p), r = length(p.xz);
      if (clear > 0.5) {
        vec3 n = fromTop ? vec3(0, 1, 0) : innerNormal(p);
        vec3 bent = refract(d, n, 0.75);
        c = mix(c, backdrop(o, bent) * 1.5 + glow * 0.35, 0.65) * exp(-len * tint);
        c = mix(c, exp(-tint * 1.2) * mix(0.62, 1.05, day), 0.8 * (1.0 - exp(-len * tint.z))); // cloudy drinks scatter their own colour
        if (fromTop) c += room(reflect(d, normalize(vec3(tilt.x, 1, tilt.y)))) * 0.12;
      } else if (fromTop) {
        vec3 n = normalize(vec3(-tilt.x + 0.05 * (noise(p.xz * 30.0) - 0.5), 1.0, -tilt.y + 0.05 * (noise(p.zx * 30.0) - 0.5)));
        float wallR = bowlRadius(p.y);
        c = crema(p.xz, r) * (0.62 + 0.5 * smoothstep(-0.6, 0.6, -p.x - p.z * 0.3));
        c *= 0.60 + 0.40 * smoothstep(0.0, 0.10, wallR - r);
        c += vec3(0.95, 0.70, 0.42) * 0.22 * smoothstep(0.022, 0.0, abs(wallR - r - 0.012));
        c += room(reflect(d, n)) * (0.015 + 0.25 * pow(1.0 - max(dot(-d, n), 0.0), 5.0));
      } else {
        // Seen through the glass: crema on top, clearing downwards, red where the coffee is thin
        vec3 light = room(normalize(d + vec3(0, 0.25, 0))) * 0.5 + vec3(0.95, 0.80, 0.62) * (0.45 + 0.5 * smoothstep(-0.5, 0.6, -p.x));
        vec3 body = light * exp(-len * vec3(5.2, 13.0, 26.0)) * 0.9 + vec3(0.030, 0.011, 0.005);
        float around = atan(p.x, -p.z);
        float foam = depth - 0.030 * noise(vec2(around * 9.0, time * 0.15)) - 0.02 * noise(vec2(around * 34.0, 2.0));
        float lit = 0.42 + 0.75 * smoothstep(-0.65, 0.55, -p.x);
        vec3 head = mix(vec3(0.80, 0.53, 0.27), vec3(0.50, 0.25, 0.09), smoothstep(0.0, 0.10, foam)) * lit * age();
        head *= 0.90 + 0.18 * noise(vec2(around * 60.0, p.y * 110.0));
        c = mix(head, vec3(0.20, 0.075, 0.022) * lit + body, smoothstep(0.055, 0.12, foam));
        c = mix(c, body, smoothstep(0.10, 0.36, foam));
      }
    }
    c = streams(c, o + vec3(slide, 0, 0), d, false);
    if (p0.y < RIM - 0.004) {
      c = wall(c, d, innerNormal(p0), 0.75);
      c = mix(c, accent * 1.1, smoothstep(0.012, 0.004, abs(p0.y - mark)));
    }
  }
  if (in1.y < RIM - 0.004) c = wall(c, d, outerNormal(in1), 1.0);
  return vec4(c, 1);
}
// The two walls meet in a rounded rim.
vec3 rim(vec3 c, vec3 o, vec3 d) {
  float t = 0.0, s = 1.0, near = 9.0, tn = 0.0;
  for (int i = 0; i < 48; i++) {
    vec3 p = o + d * t - vec3(0, RIM, 0);
    s = length(vec2(length(p.xz) - 0.668, p.y)) - 0.0165;
    if (s < near) { near = s; tn = t; }
    if (s < 0.0006 || t > FAR) break;
    t += s;
  }
  float px = 0.0045;
  if (near > px) return c;
  vec3 p = o + d * tn - vec3(0, RIM, 0);
  vec3 n = normalize(p - vec3(normalize(p.xz) * 0.668, 0).xzy);
  float f = 0.10 + 0.9 * pow(1.0 - abs(dot(n, d)), 3.0);
  vec3 k = mix(c * 0.8, room(refract(d, n, 0.66)), 0.35) + room(reflect(d, n)) * f + glow * 0.10;
  return mix(c, k, smoothstep(px, 0.0, near));
}

void main() {
  vec2 s;
  vec3 o, d;
  camera(3.9, s, o, d);
  vec3 g = vec3(slide, 0, 0);

  vec3 c = backdrop(o, d);
  float t = (FLOOR - o.y) / d.y;
  if (d.y < 0.0) {
    vec3 p = o + d * t;
    float far = smoothstep(0.6, 5.0, p.z);
    vec3 k = table(p - g, d);
    vec3 m = reflect(d, vec3(0, 1, 0));
    vec4 image = cup(p - g + vec3(0, 0.002, 0), m, k);
    k = mix(k, image.rgb, image.a * 0.34 * exp(-1.1 * max(0.0, length(p - g - vec3(0, FLOOR, 0)) - 0.4)));
    c = mix(k, c, far);
  }
  c = cup(o - g, d, c).rgb;
  c = rim(c, o - g, d);
  c = streams(c, o, d, true);
  c = portafilter(c, o, d);

  color = finish(c + steam(s) * heat);
}
