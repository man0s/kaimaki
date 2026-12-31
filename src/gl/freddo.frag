// A freddo in its glass: ice, cold coffee and a thick foam, and the freddo cup it is frothed in. Needs room.glsl and portafilter.glsl in front of it.
uniform vec2 tilt;
uniform float fill, foam, milk, ice, cubesIn, shake; // foam: thickness. milk: 1 for white milk foam. ice: 1 when the cubes have landed. cubesIn: how many
uniform float straw; // 1 when there is one in the glass
uniform float whisk, flow; // the frother coming down, and coffee running into the glass
uniform float stand, tip; // stand: the freddo cup on the table instead of the glass. tip: pouring from it

const float TOP = 0.98, LOW = -0.84, BASE = -0.69; // BASE: where the coffee starts, above the thick glass foot

// The classic cafe glass: it widens towards the top
float up(float y) { return clamp((y - LOW) / (TOP - LOW), 0.0, 1.0); }
float outerR(float y) { return 0.345 + 0.195 * pow(up(y), 0.85); }
float innerR(float y) { return outerR(y) - 0.036; }
float level() { return mix(BASE, TOP, fill); }

float outer(vec3 p) {
  return max(smax((length(p.xz) - outerR(p.y)) * 0.90, LOW - p.y, 0.07), p.y - TOP);
}
float inner(vec3 p) {
  return max(smax((length(p.xz) - innerR(p.y)) * 0.90, BASE - p.y, 0.06), p.y - TOP);
}
// Where a ray goes in and comes out again. x > y means it misses.
vec2 crossOuter(vec3 o, vec3 d) {
  vec2 near = can(o, d, 0.55, LOW - 0.01, TOP + 0.01);
  if (near.x > near.y) return vec2(1, 0);
  float a = near.x, b = near.y; bool hit = false;
  for (int i = 0; i < 40; i++) { float s = outer(o + d * a); if (s < 0.0008) { hit = true; break; } a += s; if (a > b) break; }
  if (!hit) return vec2(1, 0);
  for (int i = 0; i < 40; i++) { float s = outer(o + d * b); if (s < 0.0008) break; b -= s; if (b < a) break; }
  return vec2(a, b);
}
vec2 crossInner(vec3 o, vec3 d, vec2 within) {
  float a = within.x, b = within.y; bool hit = false;
  for (int i = 0; i < 56; i++) { float s = inner(o + d * a); if (s < 0.0008) { hit = true; break; } a += s; if (a > b) break; }
  if (!hit) return vec2(1, 0);
  for (int i = 0; i < 56; i++) { float s = inner(o + d * b); if (s < 0.0008) break; b -= s; if (b < a) break; }
  return vec2(a, b);
}
vec3 outNormal(vec3 p) { vec2 e = vec2(0.002, -0.002); return normalize(e.xyy * outer(p + e.xyy) + e.yyx * outer(p + e.yyx) + e.yxy * outer(p + e.yxy) + e.xxx * outer(p + e.xxx)); }
vec3 inNormal(vec3 p) { vec2 e = vec2(0.002, -0.002); return normalize(e.xyy * inner(p + e.xyy) + e.yyx * inner(p + e.yyx) + e.yxy * inner(p + e.yxy) + e.xxx * inner(p + e.xxx)); }

float cubes(vec3 p) {
  float d = ice < 1.0 ? 9.0 : 0.16; // never step past a cube that was left out
  // Once they have landed, only the cubes around this height matter.
  float first = ice < 1.0 ? 0.0 : clamp(floor((p.y - BASE - 0.17) / 0.158) - 1.0, 0.0, 4.0), last = ice < 1.0 ? 9.0 : first + 5.0;
  for (float k = first; k < last; k++) {
    if (k >= cubesIn) break;
    float y = BASE + 0.17 + k * 0.158, a = k * 2.4 + 0.7;
    vec3 c = vec3(cos(a), 0, sin(a)) * clamp(innerR(y) - 0.235, 0.02, 0.22) + vec3(0, y, 0);
    c.y = mix(c.y, min(c.y, level() - 0.11), smoothstep(0.5, 0.75, fill) * ice); // it floats, with only a corner out
    c.y += (1.0 - ice) * (2.6 + k * 0.5);
    // The frother throws them around.
    c.xz += shake * 0.05 * vec2(sin(time * 17.0 + k * 2.0), cos(time * 15.0 + k * 3.0));
    c.y += 0.012 * sin(time * 0.9 + k * 2.0) * step(0.99, ice);
    vec3 q = p - c;
    float s = sin(k * 1.7 + 0.3), t = cos(k * 1.7 + 0.3);
    q.xz = mat2(t, s, -s, t) * q.xz;
    q.xy = mat2(0.94, 0.34, -0.34, 0.94) * q.xy;
    q = abs(q) - 0.112;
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
  // Follow the light through the cube: the far faces and edges are what makes it look like ice.
  vec3 r = refract(d, n, 0.76);
  float t = 0.03;
  for (int i = 0; i < 6; i++) t += max(-cubes(p + r * t), 0.004);
  vec3 m = cubeNormal(p + r * t);
  float turned = 1.0 - abs(dot(r, m)), edge = smoothstep(0.45, 1.0, turned);
  vec3 through = behind * mix(vec3(0.95, 0.985, 1.0), vec3(0.62, 0.70, 0.74), edge);
  vec3 c = mix(through, min(room(refract(r, -m, 1.31) + r * 0.001), vec3(1.2)) * 0.6 + glow * 0.10 + 0.40 * day, 0.24 + 0.16 * edge);
  // Trapped air: cloudy in the middle, clear at the outside
  float core = smoothstep(0.05, 0.22, t) * smoothstep(0.38, 0.75, frost);
  c = mix(c, vec3(0.80, 0.86, 0.88) * mix(0.55, 1.0, day), 0.30 * core);
  c += pow(max(dot(reflect(d, n), normalize(vec3(-0.55, 0.62, -0.56))), 0.0), 40.0) * 0.25;
  return c + min(room(reflect(d, n)), vec3(1.6)) * f * 0.65;
}

float surface(vec3 p) {
  float slop = shake * 0.07 * (noise(p.xz * 5.0 + time * 9.0) - 0.5);
  return p.y - level() - dot(p.xz, tilt) - slop;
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

// The freddo cup: clear glass in a steel collar, with a perforated plate over the pouring side that keeps the ice in.
const float HIGH = 1.0, WIDE = 0.46, TILT = 1.10;
const vec2 LIP = vec2(-0.02, 1.16); // where it pours from
float size() { return mix(1.22, 0.86, tip); }
vec3 turn(vec3 p, float a) { float s = sin(a), c = cos(a); return vec3(c * p.x + s * p.y, c * p.y - s * p.x, p.z); }
vec3 inCup(vec3 p) {
  vec2 lip = vec2(-WIDE - 0.05, HIGH) * size();
  float a = TILT * tip;
  vec2 at = LIP - vec2(cos(a) * lip.x - sin(a) * lip.y, sin(a) * lip.x + cos(a) * lip.y);
  return turn(p - mix(vec3(0, LOW, 0), vec3(at, 0), tip), a) / size();
}
float steelR(float y) { return WIDE - 0.02 * smoothstep(0.12, 0.0, y) + 0.05 * smoothstep(HIGH - 0.09, HIGH, y); }
float inPot() { return 0.06 + 0.66 * clamp(fill / 0.40, 0.0, 1.0); }
float cupBody(vec3 p) { return max(smax((length(p.xz) - steelR(p.y)) * 0.9, -p.y, 0.08), p.y - HIGH); }
// Fresh espresso from above: hazel crema with dark threads, pushed outwards from where the stream lands
vec3 fresh(vec2 p) {
  float r = length(p), a = r * 2.2 + time * 0.03;
  vec2 q = mat2(cos(a), sin(a), -sin(a), cos(a)) * p, way = p / max(r, 0.02);
  float still = fbm(q * 6.0 + 1.8 * fbm(q * 4.0 + 3.0));
  float out_ = log(r + 0.04) * 3.0 - time * 0.9;
  float moving = fbm(vec2(dot(way, vec2(1.3, 0.9)) + 7.0 + 0.5 * still, out_)) * 0.8 + 0.25 * still;
  float n = mix(still, moving, 0.70 * pour * smoothstep(0.36, 0.05, r));
  vec3 c = mix(vec3(0.78, 0.50, 0.24), vec3(0.36, 0.155, 0.05), smoothstep(0.34, 0.70, n));
  c = mix(c, flowColor(blond), 0.60 * pour * smoothstep(0.13, 0.02, r + 0.05 * (still - 0.5))); // the stream breaks through
  vec2 g = q * 40.0, id = floor(g);
  float size = hash(id), b = length(fract(g) - 0.5 - 0.3 * (vec2(hash(id + 3.0), hash(id + 7.0)) - 0.5));
  return c * (1.0 - step(0.72, size) * 0.22 * smoothstep(0.09, 0.0, abs(b - 0.32 * size)));
}
// x: steel, y: coffee, z: ice
vec3 freddoCup(vec3 w) {
  vec3 p = inCup(w);
  float r = length(p.xz), body = cupBody(p);
  // Steel collar and rolled lip
  float shell = max(abs(r - steelR(p.y) + 0.004) - 0.011, abs(p.y - HIGH + 0.075) - 0.075) * 0.85;
  shell = min(shell, length(vec2(r - steelR(HIGH), p.y - HIGH)) - 0.015);
  // The plate, dished a little, with rows of round holes
  float y = p.y - HIGH + 0.075 - 0.10 * (p.x + 0.17);
  vec2 g = vec2(1.0, 1.7320508), q = p.xz * 13.0, a = mod(q, g) - g * 0.5, b = mod(q - g * 0.5, g) - g * 0.5;
  float holes = (0.31 - sqrt(min(dot(a, a), dot(b, b)))) / 13.0;
  float inset = max(r - 0.40, p.x + 0.205);
  float plate = max(max(abs(y) - 0.008, max(r - steelR(p.y) + 0.01, p.x + 0.16)), min(holes, -inset));
  shell = min(shell, plate * 0.7);
  float slop = 0.05 * shake * (noise(p.xz * 6.0 + time * 9.0) - 0.5);
  float top = tip < 0.02 ? p.y - inPot() - slop + shake * 0.06 * exp(-r * r * 40.0) - pour * (0.0035 * sin(r * 60.0 - time * 13.0) * exp(-r * 8.0) - 0.012 * exp(-r * r * 500.0)) : (w.y - LIP.y + 0.03 + 0.55 * (1.0 - flow)) / size();
  float coffee = max(max(max(body + 0.034, 0.085 - p.y), top * 0.8), p.y - HIGH + 0.09);
  float cold = 9.0;
  if (ice > 0.01 && tip < 0.02) for (int i = 0; i < 3; i++) {
    float k = float(i), t = k * 2.1 + 0.6 + shake * time * 5.0;
    vec3 c = p - vec3(cos(t) * 0.24, inPot() + 0.015 + 0.012 * sin(time * 1.3 + k) + (1.0 - ice) * 2.5, sin(t) * 0.24);
    c.xz = mat2(cos(t), sin(t), -sin(t), cos(t)) * c.xz;
    c.xy = mat2(0.94, 0.34, -0.34, 0.94) * c.xy;
    cold = min(cold, length(max(abs(c) - 0.075, 0.0)) - 0.028);
  }
  return vec3(shell, coffee, cold) * size();
}
vec3 aside(vec3 p) { return p - vec3((1.0 - max(stand, tip)) * 6.0, 0, 0); }
float strawAt(vec3 p) {
  vec3 a = vec3(-0.10, BASE + 0.08, 0.06), k = vec3(0.42, 1.72, -0.10), q = p - a - vec3(0, (1.0 - straw) * 3.0, 0);
  return length(q - k * clamp(dot(q, k) / dot(k, k), 0.0, 1.0)) - 0.034;
}
float tools(vec3 p) {
  float d = straw > 0.02 ? strawAt(p) : 9.0;
  if (stand + tip > 0.02) { vec3 k = freddoCup(aside(p)); d = min(k.x, min(k.y, k.z)); }
  if (whisk > 0.02) {
    vec3 q = p - vec3(0.02 * sin(time * 30.0) * shake, LOW + 0.30 + (1.0 - whisk) * 2.6, 0);
    d = min(d, max(length(q.xz) - 0.017, -q.y));
    float a = atan(q.z, q.x) + time * 40.0 * shake;
    // A little coil whisk
    d = min(d, (length(vec2(length(q.xz) - 0.085, q.y - 0.012 * sin(a * 9.0))) - 0.017) * 0.8);
    d = min(d, max(length(q.xz) - 0.10, abs(q.y - 2.05) - 0.42)); // its motor
  }
  return d;
}
// Standing still, everything is close to the middle.
bool elsewhere(vec3 o, vec3 d) {
  if (tip > 0.0 || (stand > 0.02 && stand < 0.999)) return false;
  vec2 k = can(o, d, 0.78, -1.0, 9.0);
  return k.x > k.y;
}
// Opaque tools. behind: only what is on the far side of this distance is hidden by it.
vec4 tool(vec3 o, vec3 d, float t) {
  if (whisk < 0.02 && stand < 0.02 && tip < 0.02 && straw < 0.02 || elsewhere(o, d)) return vec4(0, 0, 0, -1);
  for (int i = 0; i < 100; i++) {
    float s = tools(o + d * t);
    if (s < 0.0012) {
      vec3 p = o + d * t;
      vec2 e = vec2(0.002, -0.002);
      vec3 n = normalize(e.xyy * tools(p + e.xyy) + e.yyx * tools(p + e.yyx) + e.yxy * tools(p + e.yxy) + e.xxx * tools(p + e.xxx));
      vec3 k = chrome(reflect(d, n)) * 0.92;
      if (whisk > 0.02 && length(p.xz) > 0.06 && p.y > LOW + 1.3) k = mix(vec3(0.05), vec3(0.12), day) + chrome(reflect(d, n)) * 0.10;
      if (stand + tip > 0.02) {
        vec3 q = aside(p), a = inCup(q), f = freddoCup(q);
        float light = max(dot(n, normalize(vec3(-0.5, 0.75, -0.45))), 0.0);
        if (f.z < 0.003) k = mix(vec3(0.42, 0.34, 0.27), vec3(0.93, 0.90, 0.86), 0.25 + 0.5 * light + 0.25 * day) * 0.8 + room(reflect(d, n)) * 0.25;
        else if (f.y < 0.003 && f.y < f.x) {
          // Depth below the surface, which stays level when the cup tips
          float deepIn = tip < 0.02 ? inPot() - a.y : (LIP.y - q.y) / size(), thick = foam * 1.3;
          vec3 head = foamColor(vec2(atan(a.x, -a.z) * 0.9, a.y * 1.7), deepIn / max(thick, 0.02));
          if (n.y > 0.6) head = mix(fresh(a.xz), foamColor(a.xz * 1.6, 0.0), smoothstep(0.03, 0.16, foam)) * (0.55 + 0.45 * smoothstep(0.0, 0.12, steelR(a.y) - length(a.xz)));
          float lit = 0.50 + 0.65 * smoothstep(-0.5, 0.5, -n.x);
          vec3 dark = vec3(0.10, 0.038, 0.014) * lit + vec3(0.42, 0.13, 0.03) * 0.5 * smoothstep(0.30, 0.06, a.y) * smoothstep(-0.2, 0.9, n.x);
          float seam_ = thick * (0.85 + 0.3 * noise(vec2(atan(a.x, -a.z) * 3.0, shake * time * 5.0)));
          k = n.y > 0.6 ? head * (0.5 + 0.6 * light) : mix(head * lit, dark, smoothstep(seam_ - 0.05, seam_ + 0.09, deepIn));
          if (n.y > 0.6) {
            // Wet and shiny while it is fresh, with the stream mirrored in it
            vec3 m = reflect(d, n);
            float still = smoothstep(0.16, 0.03, foam), f0 = 0.03 + 0.6 * pow(1.0 - max(dot(-d, n), 0.0), 4.0);
            k += min(room(m), vec3(1.2)) * f0 * still;
            float t2 = -dot(q.xz, m.xz) / dot(m.xz, m.xz);
            k = mix(k, flowColor(blond), 0.18 * still * pour * step(0.0, t2) * smoothstep(0.06, 0.0, length(q.xz + m.xz * t2)) * smoothstep(0.40, 0.05, length(q.xz)));
          }
        } else if (f.x < 0.003) k = k * (0.92 + 0.10 * noise(vec2(a.y * 90.0, atan(a.x, a.z) * 2.0))) + 0.06 * (1.0 - day) * (0.6 + light);
      }
      if (straw > 0.02 && strawAt(p) < 0.003) {
        float stripe = smoothstep(0.42, 0.5, abs(fract(p.y * 3.2 + atan(p.z, p.x) * 0.16) - 0.5) * 2.0);
        k = mix(accent, vec3(0.94), stripe) * (0.45 + 0.65 * max(dot(n, normalize(vec3(-0.5, 0.6, -0.6))), 0.0) + 0.15 * day) + room(reflect(d, n)) * 0.06;
      }
      return vec4(k, t);
    }
    t += s * 0.9;
    if (t > FAR) break;
  }
  return vec4(0, 0, 0, -1);
}
// The clear wall of the freddo cup, in front of and behind what is in it. at: where the ray met something solid, or -1
float wallOf(vec3 p) { return cupBody(inCup(aside(p))) * size(); }
vec3 wallNormal(vec3 p) { vec2 e = vec2(0.002, -0.002); return normalize(e.xyy * wallOf(p + e.xyy) + e.yyx * wallOf(p + e.yyx) + e.yxy * wallOf(p + e.yxy) + e.xxx * wallOf(p + e.xxx)); }
vec3 vessel(vec3 c, vec3 o, vec3 d, float at) {
  if (stand + tip < 0.02 || elsewhere(o, d)) return c;
  float a = 2.2, b = FAR;
  bool hit = false;
  for (int i = 0; i < 64; i++) { float s = wallOf(o + d * a); if (s < 0.001) { hit = true; break; } a += s; if (a > FAR) break; }
  if (!hit || (at > 0.0 && at < a)) return c;
  for (int i = 0; i < 64; i++) { float s = wallOf(o + d * b); if (s < 0.001) break; b -= s; if (b < a) break; }
  vec3 near = o + d * a, far = o + d * b;
  float open = HIGH - 0.01;
  if (at < 0.0 && inCup(aside(far)).y < open) c = wall(c, d, wallNormal(far), 0.5);
  float h = inCup(aside(near)).y;
  if (h > open) return c;
  // Thick glass at the bottom
  c = mix(c, glow * 0.25 + 0.30 * day + 0.45 * room(refract(d, wallNormal(near), 0.66)), 0.45 * smoothstep(0.10, 0.03, h));
  return wall(c, d, wallNormal(near), 1.0);
}
// Coffee falling into the glass
vec3 falling(vec3 c, vec3 o, vec3 d, bool below) {
  if (flow < 0.02) return c;
  float t = -dot(o.xz, d.xz) / dot(d.xz, d.xz);
  vec3 p = o + d * t;
  if (p.y < level() || p.y > LIP.y - 0.01 || below != (p.y < TOP)) return c;
  // It leaves the lip as a sheet, moving sideways, and pulls itself together on the way down.
  float fall = LIP.y - p.y, along = sqrt(fall + 0.02);
  float ripple = noise(vec2(along * 9.0 - time * 6.5, 2.0)) - 0.5;
  float w = (0.036 / sqrt(1.0 + 0.7 * fall) + 0.055 * exp(-fall * 8.0)) * (0.35 + 0.65 * flow) * (1.0 + 0.40 * smoothstep(0.05, 0.9, fall) * ripple);
  w += 0.030 * exp((level() - p.y) * 45.0);
  float x = (p.x - 0.04 + 0.10 * along - 0.03 * fall * (noise(vec2(time * 0.9 - along, 8.0)) - 0.5)) / w;
  if (abs(x) > 1.0) return c;
  // Frothed coffee is cloudy, with paler streaks of foam in it.
  float streak = noise(vec2(x * 2.0, along * 5.0 - time * 5.0));
  vec3 k = liquid(mix(vec3(0.40, 0.215, 0.095), vec3(0.74, 0.50, 0.27), smoothstep(0.25, 0.8, streak)), vec3(0.72, 0.46, 0.23), x, ripple * 0.5, d);
  return mix(c, k, smoothstep(1.0, 1.0 - min(0.6, 0.0045 / w), abs(x)));
}

// Espresso falling into the cup from above the picture. at: where the ray met something solid, or -1
vec3 pulled(vec3 c, vec3 o, vec3 d, float at) {
  if (pour < 0.01) return c;
  vec2 from = 0.006 * vec2(sin(time * 1.7), cos(time * 1.3)), q = o.xz - from;
  float t = -dot(q, d.xz) / dot(d.xz, d.xz), ground = LOW + inPot() * size();
  vec3 p = o + d * t;
  if (p.y < ground || (at > 0.0 && t > at + 0.03)) return c;
  return thread(c, d, p, from, 2.2 - p.y, ground, 0.0);
}

// solid: a straw or frother standing in the glass, with its distance, or -1
vec4 cup(vec3 o, vec3 d, vec3 back, vec4 solid) {
  vec2 a = crossOuter(o, d);
  if (a.x > a.y) return vec4(back, 0);
  vec3 in1 = o + d * a.x, out1 = o + d * a.y;
  vec3 c = back;
  bool sideOut = out1.y < TOP - 0.004, sideIn = in1.y < TOP - 0.004;
  if (sideOut) c = wall(c, d, outNormal(out1), 0.5);
  // Heavy glass below the drink
  float foot = smoothstep(BASE + 0.02, BASE - 0.05, in1.y);
  c = mix(c, glow * 0.25 + 0.30 * day + 0.45 * room(refract(d, outNormal(in1), 0.66)), 0.6 * foot);

  vec2 b = crossInner(o, d, a);
  if (b.x < b.y) {
    vec3 p0 = o + d * b.x, p1 = o + d * b.y;
    if (p1.y < TOP - 0.004) c = wall(c, d, inNormal(p1), 0.4);
    float s0 = surface(p0), s1 = surface(p1);
    float t0 = b.x, t1 = b.y;
    bool fromTop = s0 > 0.0;
    bool wet = fill > 0.006 && (s0 < 0.0 || s1 < 0.0);
    if (wet && s0 * s1 < 0.0) {
      float lo = b.x, hi = b.y;
      for (int i = 0; i < 12; i++) { float m = 0.5 * (lo + hi); if (surface(o + d * m) * s0 > 0.0) lo = m; else hi = m; }
      if (fromTop) t0 = lo; else t1 = lo;
    }
    if (wet) {
      vec3 p = o + d * t0;
      float r = length(p.xz), R = innerR(p.y);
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
    if (solid.w > 0.0 && solid.w > b.x && solid.w < (wet ? t0 + 0.01 : t1)) c = solid.rgb;
    // Ice above the drink
    float dry = findCube(o, d, b.x, fromTop && wet ? t0 : (wet ? b.x : t1));
    if (dry > 0.0 && milk < 0.3) c = iceColor(o + d * dry, d, c);
    c = falling(c, o, d, true);
    if (p0.y < TOP - 0.004) c = wall(c, d, inNormal(p0), 0.35);
  }
  if (sideIn) {
    c = wall(c, d, outNormal(in1), 1.0);
    // Cold glass fogs up a little where the drink is.
    float mist = smoothstep(0.35, 0.75, fbm(vec2(atan(in1.x, -in1.z) * 7.0, in1.y * 7.0))) * smoothstep(level() + 0.1, level() - 0.2, in1.y) * smoothstep(0.9, 1.0, ice);
    c = mix(c, glow * 0.4 + 0.25 + 0.5 * day, 0.07 * mist);
  }
  return vec4(c, 1);
}
vec3 rim(vec3 c, vec3 o, vec3 d) {
  vec2 around = can(o, d, 0.56, TOP - 0.04, TOP + 0.04);
  if (around.x > around.y) return c;
  float t = around.x, s, near = 9.0, tn = t, R = 0.5 * (outerR(TOP) + innerR(TOP)), thick = 0.5 * (outerR(TOP) - innerR(TOP)) + 0.002;
  for (int i = 0; i < 32; i++) {
    vec3 p = o + d * t - vec3(0, TOP, 0);
    s = length(vec2(length(p.xz) - R, p.y)) - thick;
    if (s < near) { near = s; tn = t; }
    if (s < 0.0006 || t > around.y) break;
    t += s;
  }
  float px = 0.0045;
  if (near > px) return c;
  vec3 p = o + d * tn - vec3(0, TOP, 0);
  vec3 n = normalize(p - vec3(normalize(p.xz) * R, 0).xzy);
  float f = 0.10 + 0.9 * pow(1.0 - abs(dot(n, d)), 3.0);
  return mix(c, mix(c * 0.8, room(refract(d, n, 0.66)), 0.35) + room(reflect(d, n)) * f + glow * 0.10, smoothstep(px, 0.001, near));
}
vec3 table(vec3 p) {
  float r = length(p.xz);
  vec3 c = mix(deep * 0.30 + glow * 0.20 * exp(-r * r * 0.7), deep * 0.92, day);
  c *= mix(0.9 + 0.2 * noise(p.xz * vec2(3.0, 60.0)), 1.0, day);
  c *= 1.0 - mix(0.80, 0.42, day) * smoothstep(0.80, 0.33, r);
  // The window stands on the left: a long soft shadow to the right, with light that came through the coffee in it
  vec2 q = p.xz - vec2(0.42, 0.10);
  float shadow = exp(-dot(q * vec2(1.5, 3.6), q * vec2(1.5, 3.6)));
  c *= 1.0 - mix(0.45, 0.20, day) * shadow;
  float drink = smoothstep(0.1, 0.5, fill) * (1.0 - max(stand, tip));
  q = p.xz - vec2(0.60, 0.12);
  return amber(c, drink * exp(-dot(q * vec2(2.0, 5.5), q * vec2(2.0, 5.5))) * smoothstep(0.30, 0.42, r));
}

void main() {
  vec2 s;
  vec3 o, d;
  camera(3.9, s, o, d);
  vec3 c = backdrop(o, d);
  vec3 away = vec3(stand * 6.0, 0, 0); // the glass waits outside while the cup is on the table
  float t = (FLOOR - o.y) / d.y;
  if (d.y < 0.0) {
    vec3 p = o + d * t, k = table(p);
    vec3 m = mirror(d, 0.035), from = p + vec3(0, 0.002, 0);
    vec4 image = stand > 0.5 ? vec4(k, 0) : cup(from + away, m, k, vec4(-1));
    if (stand > 0.5) { vec4 pot = tool(from, m, 0.02); if (pot.w > 0.0) image = vec4(pot.rgb, 1); }
    k = mix(k, image.rgb, image.a * 0.30 * exp(-1.1 * max(0.0, length(p.xz) - 0.4)));
    c = mix(k, c, smoothstep(0.6, 5.0, p.z));
  }
  vec4 solid = tool(o, d, 2.2);
  bool inGlass = stand + tip < 0.02 && solid.w > 0.0, above = inGlass && (o + d * solid.w).y > TOP;
  c = rim(cup(o + away, d, c, inGlass && !above ? solid : vec4(-1)).rgb, o + away, d);
  if (solid.w > 0.0 && (!inGlass || above)) c = solid.rgb;
  c = pulled(c, o, d, solid.w);
  c = vessel(c, o, d, solid.w);
  c = falling(c, o, d, false);
  c += steam(s + vec2(0, 0.30)) * 0.8 * machine * smoothstep(0.0, 0.08, fill);
  color = finish(c);
}
