vec2 hash2(vec2 p) { return fract(sin(vec2(dot(p, vec2(127.1, 311.7)), dot(p, vec2(269.5, 183.3)))) * 43758.5453); }
// x: distance to the nearest gap between grains, yz: which grain
vec3 grains(vec2 p) {
  vec2 cell = floor(p), f = fract(p), best = vec2(0), id = vec2(0);
  float d = 9.0;
  for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
    vec2 g = vec2(x, y), r = g + 0.15 + 0.7 * hash2(cell + g) - f;
    float l = dot(r, r);
    if (l < d) { d = l; best = r; id = cell + g; }
  }
  float edge = 9.0;
  for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) {
    vec2 g = vec2(x, y), r = g + 0.15 + 0.7 * hash2(cell + g) - f;
    if (dot(r - best, r - best) > 0.0001) edge = min(edge, dot(0.5 * (best + r), normalize(r - best)));
  }
  return vec3(edge, id);
}
