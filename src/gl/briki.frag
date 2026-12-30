// Greek coffee: a copper briki on a small flame, then a cup with its kaimaki. Needs room.glsl in front of it.
uniform float close, rise, fire, serve, stir; // close: foam covering the coffee. rise: foam climbing. serve: 1 shows the cup

const float BASE = -0.46, LIP = 0.62;

float potRadius(float y) {
  float t = clamp((y - BASE) / (LIP - BASE), 0.0, 1.0);
  return mix(0.64, 0.41, smoothstep(0.0, 0.74, t)) + 0.15 * smoothstep(0.70, 1.0, t);
}
float potLevel() { return mix(0.30, 0.54, rise); }
float potTop(vec2 p) {
  float r = length(p) / 0.45;
  float puff = noise(p * 9.0 + time * 0.25) + 0.5 * noise(p * 21.0 - time * 0.3);
  return potLevel() + rise * (0.13 * (1.0 - r * r) + 0.035 * puff) + 0.008 * close * puff - stir * 0.05 * (1.0 - r * r);
}
// x: copper, y: coffee, z: handle
vec3 pot(vec3 p) {
  float r = length(p.xz);
  // A small pouring lip on the left
  float beak = smoothstep(LIP - 0.18, LIP, p.y) * 0.10 * exp(-pow(atan(p.z, -p.x) * 3.2, 2.0));
  float d = (r - potRadius(p.y) - beak) * 0.72;
  float body = smax(d, BASE - p.y, 0.09);
  float shell = max(max(body, -(body + 0.030)), p.y - LIP) - 0.006;
  float coffee = max(body + 0.026, (p.y - potTop(p.xz)) * 0.7);
  vec3 a = p - vec3(0.50, 0.50, 0.0), b = vec3(1.75, 0.42, -0.55);
  float t = clamp(dot(a, b) / dot(b, b), 0.0, 1.0);
  float grip = (length((a - b * t) * vec3(1, 1, 0.8)) - mix(0.040, 0.075, smoothstep(0.1, 0.9, t))) * 0.85;
  return vec3(shell, coffee, grip);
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
float burner(vec3 p) {
  float r = length(p.xz);
  float ring = length(vec2(r - 0.40, p.y + 0.77)) - 0.05;
  // Three iron feet carry the pot.
  float a = atan(p.x, p.z), k = 6.2831853 / 3.0;
  a = mod(a + 0.5, k) - k * 0.5;
  vec3 q = vec3(sin(a) * r, p.y, cos(a) * r);
  float foot = length(max(abs(q - vec3(0, -0.66, 0.58)) - vec3(0.004, 0.17, 0.06), 0.0)) - 0.018;
  return min(ring, foot);
}
vec3 potPlace(vec3 p) { return p + vec3(serve * 5.0, 0, 0); }
vec3 cupPlace(vec3 p) { return p - vec3((1.0 - serve) * 5.0, 0, 0); }
float scene(vec3 p) {
  float d = 9.0;
  if (serve < 0.999) { vec3 k = pot(potPlace(p)); d = min(min(k.x, k.y), min(k.z, burner(potPlace(p)))); }
  if (serve > 0.001) { vec2 k = demitasse(cupPlace(p)); d = min(d, min(k.x, k.y)); }
  return d;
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
  foam += some * (0.10 * smoothstep(0.30 * size, 0.18 * size, b) - 0.14 * smoothstep(0.07, 0.0, abs(b - 0.36 * size)));
  // Before it closes: dark coffee with a dusting of grounds
  vec3 dark = mix(vec3(0.075, 0.032, 0.014), vec3(0.23, 0.115, 0.055), smoothstep(0.45, 0.75, fbm(q * 15.0)));
  float open = (1.0 - covered) * 1.25 + 0.16 * (noise(q * 11.0) - 0.5);
  return mix(dark, foam, smoothstep(open - 0.16, open + 0.05, r / R) * step(0.001, covered));
}

vec3 shade(vec3 p, vec3 d, vec3 n) {
  vec3 m = reflect(d, n), key = normalize(vec3(-0.55, 0.75, -0.45));
  float light = max(dot(n, key), 0.0), facing = max(dot(-d, n), 0.0), fresnel = pow(1.0 - facing, 5.0);
  vec3 a = potPlace(p), b = cupPlace(p);
  vec3 k = pot(a);
  vec2 cup = demitasse(b);
  float iron = burner(a);
  float potNear = min(min(k.x, k.y), min(k.z, iron));
  if (min(cup.x, cup.y) < potNear) {
    if (cup.y < cup.x) {
      vec3 c = kaimaki(b.xz, 0.50, 1.0) * (0.55 + 0.55 * light);
      c *= 0.55 + 0.45 * smoothstep(0.0, 0.12, cupRadius(-0.055) - length(b.xz));
      return c + room(m) * (0.02 + 0.2 * fresnel);
    }
    // White porcelain with one thin line in the accent colour
    vec3 c = mix(vec3(0.70, 0.76, 0.77), vec3(0.99, 0.99, 0.98), day);
    float lift = 0.5 + 0.5 * n.y;
    c *= mix(0.30 + 0.72 * light + 0.12 * lift, 0.66 + 0.36 * light, day);
    c = mix(c, accent, 0.9 * smoothstep(0.012, 0.007, abs(b.y - CUP_TOP + 0.075)) * step(length(b.xz), 0.60));
    if (b.y < -0.66) c *= 0.55 + 0.45 * smoothstep(0.28, 0.62, length(b.xz));
    return c + room(m) * (0.03 + 0.45 * fresnel);
  }
  if (k.y < min(k.x, min(k.z, iron))) {
    vec3 c = kaimaki(a.xz, 0.42, close) * (0.50 + 0.60 * light);
    c *= 0.50 + 0.50 * smoothstep(0.0, 0.10, potRadius(a.y) - length(a.xz));
    return c + room(m) * mix(0.10, 0.02, close) * (0.4 + fresnel);
  }
  if (iron < min(k.x, k.z)) return mix(vec3(0.030), vec3(0.09), day) * (0.5 + light) + chrome(m) * 0.05 + vec3(0.06, 0.12, 0.30) * 0.25 * fire;
  if (k.z < k.x) {
    float t = length(a.xz - vec2(0.5, 0.0));
    if (t > 0.34) {
      float grain = fbm(vec2(a.x * 3.0, a.y * 26.0 + a.z * 14.0));
      return mix(vec3(0.085, 0.036, 0.016), vec3(0.34, 0.165, 0.075), smoothstep(0.25, 0.75, grain)) * (0.40 + 0.75 * light + 0.18 * day) + chrome(m) * (0.03 + 0.3 * fresnel);
    }
    return chrome(m) * vec3(0.98, 0.78, 0.48);
  }
  // Hammered copper outside, tin inside
  bool inside = length(a.xz) < potRadius(a.y) - 0.015 && n.y < 0.9 && dot(n.xz, a.xz) < 0.0;
  if (inside) return chrome(m) * vec3(0.72, 0.70, 0.68) * 0.8;
  // Softer reflections by day, or the white room burns holes into the copper.
  vec3 seen = mix(chrome(m), vec3(0.62) + 0.45 * light, 0.38 * day);
  vec3 c = seen * mix(vec3(1.02, 0.56, 0.36), vec3(0.66, 0.35, 0.22), day) + vec3(0.20, 0.075, 0.035) * (0.35 + 0.7 * light);
  c += vec3(0.08, 0.20, 0.50) * fire * smoothstep(-0.2, -0.46, a.y) * 0.8;
  return c;
}

// Gas flames: small blue tongues licking the bottom of the pot
vec3 flames(vec3 o, vec3 d, float limit) {
  if (fire < 0.01 || serve > 0.5) return vec3(0);
  o = potPlace(o);
  vec3 sum = vec3(0);
  float a = (-0.76 - o.y) / d.y, b = (BASE + 0.02 - o.y) / d.y, from = min(a, b), to = min(max(a, b), limit);
  for (int i = 0; i < 26; i++) {
    float t = mix(from, max(a, b), (float(i) + hash(gl_FragCoord.xy + float(i))) / 26.0);
    if (t > to) break;
    vec3 p = o + d * t;
    float h = (p.y + 0.76) / 0.32, turn = atan(p.x, p.z) * 14.0 / 6.2831853;
    float jet = abs(fract(turn) - 0.5) * 2.0, flick = noise(vec2(floor(turn) * 7.0, time * 7.0));
    float tall = 0.65 + 0.35 * flick;
    float w = length(vec2((length(p.xz) - 0.40 - 0.10 * h) * 9.0, jet * 1.5));
    float f = smoothstep(1.0, 0.2, w + h / tall * 0.9);
    sum += f * mix(vec3(0.05, 0.25, 1.0), vec3(0.55, 0.60, 1.0), h) + smoothstep(0.55, 0.0, w + abs(h - 0.55 * tall) * 3.0) * vec3(1.0, 0.45, 0.12) * 0.5;
  }
  return sum * 0.30 * fire * mix(1.0, 0.75, day);
}

vec3 table(vec3 p) {
  float r = length(p.xz);
  vec3 c = mix(deep * 0.30 + glow * 0.20 * exp(-r * r * 0.7), deep * 0.92, day);
  c *= mix(0.9 + 0.2 * noise(p.xz * vec2(3.0, 60.0)), 1.0, day);
  float shade = max(smoothstep(1.0, 0.45, length(potPlace(p).xz)), smoothstep(1.15, 0.80, length(cupPlace(p).xz)));
  c *= 1.0 - mix(0.75, 0.35, day) * shade;
  float R = length(potPlace(p).xz);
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
  float t = 2.9, near = 9.0, tn = t;
  for (int i = 0; i < 110; i++) {
    float k = scene(o + d * t);
    if (k < near) { near = k; tn = t; }
    if (k < 0.0008 || t > 7.5) break;
    t += k * 0.9;
  }
  float px = 0.004, hit = FAR * 2.0;
  if (near < px && tn < floorAt) {
    vec3 p = o + d * tn;
    vec2 e = vec2(0.002, -0.002);
    vec3 n = normalize(e.xyy * scene(p + e.xyy) + e.yyx * scene(p + e.yyx) + e.yxy * scene(p + e.yxy) + e.xxx * scene(p + e.xxx));
    vec3 a = potPlace(p);
    // Soft hammer marks on the copper
    if (serve < 0.5 && a.y < 0.45 && length(a.xz) > potRadius(a.y) - 0.012) {
      vec2 g = vec2(atan(a.x, a.z) * 5.0, a.y * 9.0);
      g.x += 0.5 * mod(floor(g.y), 2.0);
      vec2 f = fract(g) - 0.5;
      vec3 along = normalize(vec3(a.z, 0, -a.x));
      n = normalize(n + 0.06 * (along * f.x + vec3(0, 1, 0) * f.y) * smoothstep(0.5, 0.2, length(f)));
    }
    c = mix(c, shade(p, d, n), smoothstep(px, 0.0, near));
    hit = tn;
  }
  c += flames(o, d, min(hit, floorAt));
  color = finish(c + steam(s + vec2(0, 0.1)) * (0.25 + 0.75 * max(close * fire, serve)));
}
