// Greek coffee: a copper briki on a small flame, then a cup with its kaimaki. Needs room.glsl in front of it.
uniform float close, rise, fire, serve, stir, tip; // close: foam covering the coffee. rise: foam climbing. tip: the pot pouring into the cup. serve: 1 shows the cup alone
uniform float sand, heat; // sand: 1 for a tray of hot sand instead of the gas hob. heat: the sand is hot

const float BASE = -0.46, LIP = 0.62;

// A wide flat bottom, straight shoulders, a tight neck that holds the foam back, and a rolled lip
float potRadius(float y) {
  float t = clamp((y - BASE) / (LIP - BASE), 0.0, 1.0), k = min(t / 0.74, 1.0);
  return 0.665 - 0.265 * k * (0.60 + 0.40 * k) + 0.14 * smoothstep(0.72, 1.0, t);
}
float potTop(vec2 p) {
  float r = length(p) / 0.45;
  float puff = noise(p * 9.0 + time * 0.25) + 0.5 * noise(p * 21.0 - time * 0.3);
  return mix(0.30, 0.54, rise) + rise * (0.13 * (1.0 - r * r) + 0.035 * puff) + 0.008 * close * puff - stir * 0.06 * (1.0 - r * r);
}
vec3 turn(vec3 p, float a) { float s = sin(a), c = cos(a); return vec3(c * p.x + s * p.y, c * p.y - s * p.x, p.z); }
const float LEAN = 0.95; // how far it tips over
// The pot in its own space: moved aside when the cup is served, lifted and tipped when pouring
vec3 potPlace(vec3 p) {
  p.x += serve * 6.0;
  p -= vec3(0.38, 0.75, 0.0) * tip;
  return turn(p, LEAN * tip);
}
vec3 cupPlace(vec3 p) { return p - vec3((1.0 - max(serve, tip)) * -5.0 - 0.52 * tip * (1.0 - serve), 0, 0); }
float stick(vec3 p, vec3 a, vec3 b, float r0, float r1) {
  vec3 q = p - a, k = b - a;
  float t = clamp(dot(q, k) / dot(k, k), 0.0, 1.0);
  return length(q - k * t) - mix(r0, r1, t);
}
const vec3 ARM = vec3(0.46, 0.44, 0.0), GRIP = vec3(0.98, 0.60, -0.16), END = vec3(2.05, 0.86, -0.50);
// x: copper, y: coffee, z: brass and rivets, w: wood
vec4 pot(vec3 p, float worldY) {
  float r = length(p.xz);
  float beak = smoothstep(LIP - 0.20, LIP, p.y) * 0.11 * exp(-pow(atan(p.z, -p.x) * 3.4, 2.0));
  float R = potRadius(p.y) + beak;
  float d = (r - R) * 0.72;
  float body = smax(d, BASE - p.y, 0.10);
  float shell = max(max(body, -(body + 0.020)), p.y - LIP) - 0.004;
  // The rolled edge
  shell = min(shell, length(vec2(r - potRadius(LIP) - beak, p.y - LIP)) * 0.85 - 0.017);
  // When it tips, the coffee stays level with the lip it runs over.
  float surface = tip < 0.02 ? (p.y - potTop(p.xz)) * 0.7 : max(worldY, p.y - LIP);
  float coffee = max(body + 0.024, surface);
  // A brass strap riveted to the neck carries the handle.
  vec3 q = p - vec3(potRadius(0.40) + 0.012, 0.40, 0);
  float brass = length(max(abs(q) - vec3(0.010, 0.120, 0.075), 0.0)) - 0.010;
  brass = min(brass, length(vec3(q.x - 0.018, abs(q.y) - 0.078, q.z)) - 0.022);
  brass = min(brass, stick(p, ARM, GRIP, 0.030, 0.034));
  brass = min(brass, stick(p, GRIP - vec3(0.03, 0.009, -0.009), GRIP + vec3(0.05, 0.015, -0.016), 0.062, 0.066));
  vec3 k = END - GRIP;
  float along = clamp(dot(p - GRIP, k) / dot(k, k), 0.0, 1.0);
  float wood = length((p - GRIP - k * along)) - (0.052 + 0.030 * sin(along * 2.6 + 0.25) - 0.012 * smoothstep(0.9, 1.0, along));
  brass = min(brass, length(vec2(length((p - END - normalize(k) * 0.10).xy) - 0.055, p.z - END.z + 0.03)) - 0.012);
  return vec4(shell, coffee, brass * 0.9, wood * 0.9);
}
// The spoon goes round only while you stir.
float spoon(vec3 p) {
  if (stir < 0.02) return 9.0;
  float a = time * 3.2;
  vec3 foot = vec3(0.20 * cos(a), 0.16, 0.20 * sin(a)), top = vec3(0.10 * cos(a) + 0.22, 1.75, 0.10 * sin(a) - 0.25);
  return stick(p - vec3(0, (1.0 - stir) * 2.0, 0), foot, top, 0.020, 0.028);
}
const float CUP_LOW = -0.70, CUP_TOP = 0.05;
float cupRadius(float y) {
  float t = clamp((y - CUP_LOW) / (CUP_TOP - CUP_LOW), 0.0, 1.0);
  return 0.27 + 0.27 * pow(t, 0.55);
}
// x: porcelain, y: coffee
vec2 demitasse(vec3 p) {
  float r = length(p.xz);
  float body = smax((r - cupRadius(p.y)) * 0.75, CUP_LOW - p.y, 0.10);
  float shell = max(max(body, -(body + 0.040)), p.y - CUP_TOP) - 0.010;
  vec3 q = p - vec3(0.50, -0.27, -0.06);
  float ear = length(vec2(length(q.xy * vec2(0.95, 0.85)) - 0.155, q.z)) - 0.034;
  ear = max(ear, -(body + 0.02));
  float plate = max(abs(p.y + 0.775 - 0.10 * smoothstep(0.30, 0.92, r)) * 0.8 - 0.018, r - 0.92);
  float coffee = max(body + 0.036, p.y + 0.055);
  return vec2(min(min(shell, ear), plate * 0.9), coffee);
}
// A cast-iron hob: burner cap, and a grate with four arms
vec2 hob(vec3 p) {
  float r = length(p.xz);
  float cap = max(r - 0.30, abs(p.y + 0.745) - 0.022) - 0.012;
  cap = min(cap, max(r - 0.36, abs(p.y + 0.80) - 0.028) - 0.010);
  vec3 q = p;
  q.xz = mat2(0.90, 0.436, -0.436, 0.90) * q.xz;
  q = abs(q.x) > abs(q.z) ? q : q.zyx;
  q.x = abs(q.x);
  float arm = length(max(abs(q - vec3(0.62, -0.505, 0)) - vec3(0.30, 0.018, 0.010), 0.0)) - 0.016;
  arm = min(arm, length(max(abs(q - vec3(0.91, -0.67, 0)) - vec3(0.012, 0.16, 0.012), 0.0)) - 0.016);
  arm = min(arm, length(vec2(r - 0.92, p.y + 0.815)) - 0.024);
  return vec2(cap, arm);
}
// The stream leaves the lip sideways, speeds up, thins out and ripples.
float jetX(float y) { return -0.49 - 0.062 * sqrt(clamp((0.575 - y) / 0.65, 0.0, 1.0)); }
float jetWide(float y) {
  float fall = max(0.0, 0.575 - y), along = sqrt(fall + 0.02);
  float w = (0.034 / sqrt(1.0 + 1.6 * fall) + 0.016 * exp(-fall * 14.0)) * (1.0 + 0.40 * smoothstep(0.05, 0.6, fall) * (noise(vec2(along * 11.0 - time * 6.5, 3.0)) - 0.5));
  return w + 0.022 * exp((-0.055 - y) * 45.0);
}
// Hot sand in a wide copper pan. The briki stands deep in it and pushes up a small rim.
float dune(vec2 p) {
  float r = length(p);
  return -0.27 + 0.055 * exp(-pow((r - 0.76) * 7.0, 2.0)) + 0.035 * (noise(p * 5.0 + 3.0) - 0.5) + 0.010 * noise(p * 19.0);
}
vec2 sandPan(vec3 p) {
  float r = length(p.xz), R = 1.10 + 0.06 * smoothstep(-0.80, -0.18, p.y);
  float body = smax((r - R) * 0.95, FLOOR + 0.01 - p.y, 0.08);
  float pan = max(max(body, -(body + 0.03)), p.y + 0.18) - 0.008;
  return vec2(pan, max((p.y - dune(p.xz)) * 0.75, body + 0.02));
}
float jet(vec3 p) { // coffee running from the lip into the cup
  if (tip < 0.9 || serve > 0.5) return 9.0;
  vec2 lip = vec2(-0.49, 0.575);
  float fall = clamp((lip.y - p.y) / 0.65, 0.0, 1.0);
  return max(length(vec2(p.x - jetX(p.y), p.z)) - jetWide(p.y), max(p.y - lip.y, -0.12 - p.y)) * 0.7;
}
const float SPOUT = 0.56;
// Distance and what it belongs to: 0 copper, 1 coffee, 2 brass, 3 wood, 4 burner, 5 grate, 6 spoon, 7 porcelain, 8 coffee in the cup, 9 stream, 10 pan, 11 sand
vec2 scene(vec3 p) {
  vec2 best = vec2(9.0, 0.0);
#define PUT(d, id) { float k_ = d; if (k_ < best.x) best = vec2(k_, id); }
  if (serve < 0.98) {
    vec3 a = potPlace(p);
    vec4 k = pot(a, p.y - SPOUT);
    PUT(k.x, 0.0) PUT(k.y, 1.0) PUT(k.z, 2.0) PUT(k.w, 3.0) PUT(spoon(a), 6.0) PUT(jet(p), 9.0)
    vec3 h = p + vec3((serve + tip) * 6.0, 0, 0);
    if (sand > 0.5) { vec2 g = sandPan(h); PUT(g.x, 10.0) PUT(g.y, 11.0) }
    else { vec2 g = hob(h); PUT(g.x, 4.0) PUT(g.y, 5.0) }
  }
  if (serve + tip > 0.02) { vec2 k = demitasse(cupPlace(p)); PUT(k.x, 7.0) PUT(k.y, 8.0) }
  return best;
}
// Corners and undersides get less light.
float shadeIn(vec3 p, vec3 n) {
  float k = 0.0, w = 1.0;
  for (int i = 1; i <= 4; i++) { float h = 0.05 * float(i) * float(i) * 0.6; k += (h - scene(p + n * h).x) * w; w *= 0.55; }
  return clamp(1.0 - 2.4 * k, 0.0, 1.0);
}

// The foam that gives the app its name: fine, brown and closing in from the edge
vec3 kaimaki(vec2 p, float R, float covered) {
  float r = length(p), a = r * 2.2 + 0.25 * sin(time * 0.15) + stir * time * 3.0;
  vec2 q = mat2(cos(a), sin(a), -sin(a), cos(a)) * p / R * 0.5;
  float n = fbm(q * 7.0 + 1.5 * fbm(q * 5.0 + 3.0));
  vec3 foam = mix(vec3(0.74, 0.50, 0.29), vec3(0.42, 0.22, 0.10), smoothstep(0.30, 0.72, n));
  vec2 g = q * 60.0, id = floor(g);
  float size = hash(id), b = length(fract(g) - 0.5 - 0.3 * (vec2(hash(id + 3.0), hash(id + 7.0)) - 0.5));
  float some = step(0.62, size);
  // Pale threads where the foam was drawn out
  foam = mix(foam, vec3(0.86, 0.64, 0.41), 0.45 * smoothstep(0.62, 0.80, fbm(vec2(atan(q.y, q.x) * 1.5 + n * 2.0, r / R * 6.0))));
  foam += some * (0.10 * smoothstep(0.30 * size, 0.18 * size, b) - 0.14 * smoothstep(0.07, 0.0, abs(b - 0.36 * size)));
  // Before it closes: dark coffee with a dusting of grounds
  vec3 dark = mix(vec3(0.075, 0.032, 0.014), vec3(0.23, 0.115, 0.055), smoothstep(0.45, 0.75, fbm(q * 15.0)));
  // Larger bubbles gather along the wall.
  vec2 e = vec2(atan(p.y, p.x) * 9.0, (R - r) * 26.0);
  float big = 0.20 + 0.25 * hash(floor(e)), at = length(fract(e) - 0.5);
  foam += step(R - r, 0.075) * step(0.35, hash(floor(e) + 5.0)) * (0.16 * smoothstep(0.06, 0.0, abs(at - big)) - 0.10 * smoothstep(big, 0.0, at));
  float open = (1.0 - covered) * 1.25 + 0.16 * (noise(q * 11.0) - 0.5);
  return mix(dark, foam, smoothstep(open - 0.16, open + 0.05, r / R) * step(0.001, covered));
}

// Dents of a hammer: shallow bowls that run into each other
vec3 hammered(vec3 a, vec3 n) {
  vec2 g = vec2(atan(a.x, a.z) * 5.7, a.y * 9.5), id = floor(g), f = g - id, to = vec2(0);
  float sum = 0.0;
  for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
    vec2 c = vec2(x, y);
    vec2 v = c + 0.5 + 0.5 * (vec2(hash(mod(id + c, vec2(36.0, 99.0)) + 1.3), hash(mod(id + c, vec2(36.0, 99.0)) + 7.1)) - 0.5) - f;
    float k = exp(-9.0 * dot(v, v));
    sum += k;
    to += k * v;
  }
  to /= sum;
  return normalize(n + 0.24 * (normalize(vec3(a.z, 0, -a.x)) * to.x + vec3(0, 1, 0) * to.y));
}
vec3 metal(vec3 d, vec3 n, vec3 tone, vec3 key, float rough) {
  vec3 m = reflect(d, n);
  float facing = max(dot(-d, n), 0.0);
  // The white room by day would wash the metal out, so it reflects a little darker there.
  vec3 seen = mix(chrome(m), vec3(0.45) + 0.4 * max(dot(n, key), 0.0), rough) * mix(1.0, 0.74, day);
  return seen * mix(tone, vec3(1.0, 0.86, 0.74), 0.6 * pow(1.0 - facing, 5.0)) + tone * vec3(1.0, 0.9, 0.8) * 1.1 * pow(max(dot(m, key), 0.0), 48.0);
}
vec3 shade(vec3 p, vec3 d, vec3 n, float id) {
  vec3 key = normalize(vec3(-0.55, 0.75, -0.45)), m = reflect(d, n);
  float light = max(dot(n, key), 0.0), fresnel = pow(1.0 - max(dot(-d, n), 0.0), 5.0), ao = shadeIn(p, n);
  vec3 a = potPlace(p), b = cupPlace(p);
  if (id > 10.5) {
    vec3 h = p + vec3((serve + tip) * 6.0, 0, 0);
    float grain = hash(floor(h.xz * 150.0)), r = length(h.xz);
    vec3 c = mix(vec3(0.46, 0.34, 0.21), vec3(0.82, 0.68, 0.49), 0.35 + 0.4 * noise(h.xz * 7.0) + 0.45 * (grain - 0.5));
    c *= (0.30 + 0.80 * light + 0.12 * day) * mix(0.35, 1.0, ao);
    return c + vec3(0.75, 0.22, 0.04) * heat * exp(-pow((r - 0.60) * 4.0, 2.0)) * (0.16 + 0.10 * noise(h.xz * 6.0 + time * 0.4));
  }
  if (id > 9.5) return metal(d, n, vec3(0.88, 0.50, 0.32), key, 0.30) * mix(0.40, 1.0, ao);
  if (id > 8.5) {
    // Greek coffee is thick with fine grounds: dark, with amber edges
    float x = clamp((p.x - jetX(p.y)) / jetWide(p.y), -1.0, 1.0), ripple = noise(vec2(p.y * 9.0 + time * 7.0, 2.0)) - 0.5;
    float streak = noise(vec2(x * 2.0, p.y * 6.0 + time * 6.0));
    return liquid(mix(vec3(0.085, 0.036, 0.016), vec3(0.26, 0.125, 0.055), smoothstep(0.35, 0.8, streak)), vec3(0.42, 0.20, 0.08), x, ripple * 0.5, d);
  }
  if (id > 7.5) {
    vec3 c = kaimaki(b.xz, 0.50, 1.0) * (0.55 + 0.55 * light);
    c *= 0.55 + 0.45 * smoothstep(0.0, 0.12, cupRadius(-0.055) - length(b.xz));
    return c + room(m) * (0.02 + 0.2 * fresnel);
  }
  if (id > 6.5) {
    // White porcelain with one thin line in the accent colour
    vec3 c = mix(vec3(0.70, 0.76, 0.77), vec3(0.99, 0.99, 0.98), day);
    c *= mix(0.30 + 0.72 * light + 0.06 + 0.06 * n.y, 0.66 + 0.36 * light, day);
    c = mix(c, accent, 0.9 * smoothstep(0.012, 0.007, abs(b.y - CUP_TOP + 0.075)) * step(length(b.xz), 0.60));
    return c * mix(0.45, 1.0, ao) + room(m) * (0.03 + 0.45 * fresnel);
  }
  if (id > 5.5) return chrome(m) * vec3(0.90, 0.91, 0.92);
  if (id > 4.5) return (mix(vec3(0.040), vec3(0.085), day) * (0.4 + 1.1 * light) + 0.05 * noise(p.xz * 60.0) * light + chrome(m) * 0.05) * mix(0.4, 1.0, ao) + vec3(0.05, 0.12, 0.34) * 0.5 * fire * smoothstep(0.9, 0.3, length(p.xz));
  if (id > 3.5) return (mix(vec3(0.05), vec3(0.13), day) * (0.4 + light) + chrome(m) * 0.12) * mix(0.4, 1.0, ao) + vec3(0.05, 0.14, 0.42) * 0.7 * fire;
  if (id > 2.5) {
    // Turned walnut, the grain running along the handle
    vec3 k = normalize(END - GRIP), q = a - GRIP;
    float l = dot(q, k);
    vec3 side = q - k * l;
    float grain = fbm(vec2(l * 3.5 + 0.6 * noise(side.yz * 30.0), atan(side.y, side.z) * 2.2 + l * 0.8));
    float ring = smoothstep(0.35, 0.5, fbm(vec2(l * 1.2, side.y * 55.0 + side.z * 38.0)));
    vec3 c = mix(vec3(0.075, 0.030, 0.013), vec3(0.36, 0.175, 0.080), smoothstep(0.28, 0.72, grain)) * (0.75 + 0.35 * ring);
    return c * (0.35 + 0.85 * light + 0.20 * day) * mix(0.5, 1.0, ao) + chrome(m) * (0.035 + 0.35 * fresnel) + 0.10 * pow(max(dot(m, key), 0.0), 30.0);
  }
  if (id > 1.5) return metal(d, n, vec3(0.93, 0.70, 0.36), key, 0.25) * mix(0.45, 1.0, ao);
  if (id > 0.5) {
    vec3 c = kaimaki(a.xz, 0.42, max(close, tip)) * (0.50 + 0.60 * light);
    if (tip < 0.02) c *= 0.45 + 0.55 * smoothstep(0.0, 0.10, potRadius(a.y) - length(a.xz));
    return c + room(m) * mix(0.10, 0.02, close) * (0.4 + fresnel);
  }
  float r = length(a.xz);
  // Tinned inside, hammered copper outside
  if (r < potRadius(a.y) - 0.004 && dot(turn(n, LEAN * tip).xz, a.xz) < 0.0 && a.y < LIP - 0.004)
    return metal(d, n, vec3(0.74, 0.72, 0.69), key, 0.45) * mix(0.30, 1.0, ao) * (0.62 + 0.38 * smoothstep(0.2, LIP, a.y));
  float worked = smoothstep(0.42, 0.34, a.y) * smoothstep(BASE + 0.03, BASE + 0.12, a.y);
  if (worked > 0.0) {
    vec3 h = hammered(a, turn(n, LEAN * tip));
    n = normalize(mix(n, turn(h, -LEAN * tip), worked));
  }
  // Years on the flame darken the bottom unevenly.
  float age_ = smoothstep(0.10, -0.42, a.y + 0.16 * (fbm(vec2(atan(a.x, a.z) * 3.0, a.y * 4.0)) - 0.5));
  vec3 tone = mix(vec3(0.96, 0.53, 0.33), vec3(0.50, 0.23, 0.17), 0.75 * age_);
  tone *= 0.92 + 0.14 * fbm(vec2(atan(a.x, a.z) * 6.0, a.y * 11.0));
  vec3 c = metal(d, n, tone, key, 0.20 + 0.15 * age_) + tone * 0.13 * light;
  c *= mix(0.45, 1.0, ao);
  return c + vec3(0.05, 0.14, 0.42) * fire * smoothstep(-0.22, -0.48, a.y) * 0.8;
}

// Gas flames: small blue tongues licking the bottom of the pot
vec3 flames(vec3 o, vec3 d, float limit) {
  if (fire < 0.01 || serve + tip > 0.02) return vec3(0);
  vec2 around = can(o, d, 0.66, -0.76, BASE + 0.03);
  if (around.x > around.y) return vec3(0);
  vec3 sum = vec3(0);
  float a = (-0.75 - o.y) / d.y, b = (BASE + 0.02 - o.y) / d.y, from = min(a, b), to = min(max(a, b), limit);
  for (int i = 0; i < 26; i++) {
    float t = mix(from, max(a, b), (float(i) + hash(gl_FragCoord.xy + float(i) + seed * 7.3)) / 26.0);
    if (t > to) break;
    vec3 p = o + d * t;
    float h = (p.y + 0.75) / 0.29, turn = atan(p.x, p.z) * 14.0 / 6.2831853;
    float jet = abs(fract(turn) - 0.5) * 2.0, flick = noise(vec2(floor(turn) * 7.0, time * 7.0));
    float tall = 0.65 + 0.35 * flick;
    float w = length(vec2((length(p.xz) - 0.35 - 0.13 * h) * 9.0, jet * 1.5));
    float f = smoothstep(1.0, 0.2, w + h / tall * 0.9);
    sum += f * mix(vec3(0.05, 0.25, 1.0), vec3(0.55, 0.60, 1.0), h) + smoothstep(0.55, 0.0, w + abs(h - 0.55 * tall) * 3.0) * vec3(1.0, 0.45, 0.12) * 0.5;
  }
  return sum * 0.30 * fire * mix(1.0, 0.75, day);
}

vec3 table(vec3 p) {
  float r = length(p.xz);
  vec3 c = mix(deep * 0.30 + glow * 0.20 * exp(-r * r * 0.7), deep * 0.92, day);
  c *= mix(0.9 + 0.2 * noise(p.xz * vec2(3.0, 60.0)), 1.0, day);
  vec3 a = p + vec3((serve + tip) * 6.0, 0, 0);
  float shade = max(smoothstep(1.15, 0.55, length(a.xz)), smoothstep(1.15, 0.80, length(cupPlace(p).xz)));
  // The shadow of the handle
  shade = max(shade, 0.6 * smoothstep(0.16, 0.02, abs(a.z + 0.32 * (a.x - 0.5))) * smoothstep(0.6, 1.0, a.x) * smoothstep(2.5, 1.9, a.x));
  if (sand > 0.5) shade = max(shade, smoothstep(1.55, 1.05, length(a.xz)));
  c *= 1.0 - mix(0.75, 0.35, day) * shade;
  float R = length(a.xz);
  return c + vec3(0.05, 0.16, 0.45) * fire * exp(-R * R * 2.2) * mix(0.55, 0.25, day);
}

void main() {
  vec2 s;
  vec3 o, d;
  camera(3.9, s, o, d);
  vec3 c = backdrop(o, d);
  float floorAt = FAR * 2.0;
  if (d.y < 0.0) {
    floorAt = (FLOOR - o.y) / d.y;
    vec3 p = o + d * floorAt;
    c = mix(table(p), c, smoothstep(0.6, 5.0, p.z));
  }
  float t = 2.4, near = 9.0, tn = t;
  // Standing still, all of it is inside a can, apart from the handle.
  bool look = tip > 0.0 || (serve > 0.0 && serve < 0.999) || ball(o, d, vec3(1.45, 0.73, -0.30), 0.85);
  if (!look) {
    vec2 around = can(o, d, 1.20, FLOOR - 0.03, stir > 0.0 ? 4.0 : 0.85);
    look = around.x < around.y;
    t = tn = max(t, around.x - 0.02);
  }
  if (look) for (int i = 0; i < 120; i++) {
    float k = scene(o + d * t).x;
    if (k < near) { near = k; tn = t; }
    if (k < 0.0008 || t > 7.5) break;
    t += k * 0.9;
  }
  float px = 0.004, hit = FAR * 2.0;
  if (near < px && tn < floorAt) {
    // Land exactly on the surface, or the steps of the search show up as rings.
    for (int i = 0; i < 3; i++) tn += scene(o + d * tn).x;
    vec3 p = o + d * tn;
    vec2 e = vec2(0.002, -0.002);
    vec3 n = normalize(e.xyy * scene(p + e.xyy).x + e.yyx * scene(p + e.yyx).x + e.yxy * scene(p + e.yxy).x + e.xxx * scene(p + e.xxx).x);
    c = mix(c, shade(p, d, n, scene(p).y), smoothstep(px, 0.001, near));
    hit = tn;
  }
  c += flames(o, d, min(hit, floorAt));
  color = finish(c + steam(s + vec2(0, 0.1)) * (0.25 + 0.75 * max(close * max(fire, heat), serve)));
}
