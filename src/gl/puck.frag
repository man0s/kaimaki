// Cross-section of the puck. flow() must match flow() in src/ui/guide/Puck.svelte.
uniform vec2 res;
uniform float time, uneven;

float bump(float x, float c) { float d = (x - c) / 0.035; return exp(-d * d); }
float flow(float x) { return 1.0 - 0.62 * uneven + uneven * 3.33 * (bump(x, 0.23) + bump(x, 0.58) + bump(x, 0.81)); }

void main() {
  float aspect = res.x / res.y;
  vec2 p = vec2(uv.x * aspect, uv.y);
  float top = 0.86, bottom = 0.24;
  float x = clamp(uv.x + 0.012 * sin(uv.y * 23.0) * uneven, 0.0, 1.0);
  float f = flow(x);
  vec3 water = vec3(0.50, 0.71, 0.80);
  vec3 c;
  if (uv.y > top) {
    c = water + 0.05 * sin(p.x * 30.0 + time * 2.0) * sin(uv.y * 60.0 - time);
  } else if (uv.y > bottom) {
    vec3 g = grains(p * 15.0);
    float speckle = hash2(g.yz).x;
    vec3 sour = vec3(0.89, 0.80, 0.42), sweet = vec3(0.76, 0.46, 0.20), bitter = vec3(0.15, 0.07, 0.04);
    float e = f + (speckle - 0.5) * 0.12 + (uv.y - 0.55) * 0.25;
    c = mix(sour, sweet, smoothstep(0.42, 0.85, e));
    c = mix(c, bitter, smoothstep(1.35, 2.3, e));
    c *= 0.82 + 0.3 * speckle;
    float gap = 1.0 - smoothstep(0.02, 0.10, g.x);
    float run = 0.5 + 0.5 * sin(uv.y * 34.0 + time * (1.5 + 2.6 * f) + 6.0 * hash2(vec2(floor(p.x * 24.0), 1.0)).x);
    c = mix(c, water, gap * clamp(0.18 + 0.4 * f * run, 0.0, 0.9));
  } else {
    float lane = fract(uv.x * 26.0) - 0.5;
    float fl = flow((floor(uv.x * 26.0) + 0.5) / 26.0);
    float width = clamp(0.09 * fl, 0.04, 0.34);
    float drip = 0.72 + 0.28 * sin(uv.y * 40.0 + time * (4.0 + 5.0 * fl) + floor(uv.x * 26.0) * 2.0);
    float s = 1.0 - smoothstep(width * drip, width * drip + 0.06, abs(lane));
    vec3 stream = fl > 1.6 ? vec3(0.80, 0.62, 0.38) : vec3(0.42, 0.22, 0.10);
    if (uv.y > bottom - 0.035) { color = vec4(vec3(0.55, 0.59, 0.62) * (abs(lane) < 0.22 ? 0.35 : 1.0), 1); return; }
    color = vec4(stream * s, s);
    return;
  }
  color = vec4(c, 1.0);
}
