uniform vec2 res;
uniform float time, fine;

void main() {
  vec2 p = uv * vec2(res.x / res.y, 1.0);
  float size = mix(4.0, 22.0, fine);
  vec3 g = grains((p - vec2(0.5 * res.x / res.y, 0.5)) * size + 40.0);
  float tone = hash2(g.yz).x;
  float gap = mix(0.15, 0.05, fine);
  float grain = smoothstep(gap, gap + 0.05, g.x);
  float light = smoothstep(0.0, 0.5, g.x);
  vec3 coffee = mix(vec3(0.24, 0.12, 0.06), vec3(0.50, 0.29, 0.15), tone) * (0.7 + 0.7 * light);
  float speed = mix(3.0, 0.35, fine);
  float run = 0.5 + 0.5 * sin(p.y * 16.0 + time * speed * 2.2 + 2.0 * sin(p.x * 9.0));
  vec3 water = mix(vec3(0.42, 0.62, 0.72), vec3(0.80, 0.92, 0.96), run * run);
  color = vec4(mix(water, coffee, grain), 1.0);
}
