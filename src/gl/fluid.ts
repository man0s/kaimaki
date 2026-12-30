import { animate, compile, type Uniforms } from './gl';

const SIM = 144;
const INK = 640;
const PRESSURE_STEPS = 18;

const NOISE = `
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + 1.0), f.x), f.y); }
float fbm(vec2 p) { float v = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { v += a * noise(p); p = mat2(1.6, 1.2, -1.2, 1.6) * p; a *= 0.5; } return v; }
`;
const EDGE = 'float inCup(vec2 p) { return 1.0 - smoothstep(0.46, 0.495, length(p - 0.5)); }\n';

// Ink: x is milk, y is how dark the crema is.
const SHADERS = {
  fill: `${NOISE} uniform float seed;
    void main() { vec2 p = uv * 3.0 + seed; vec2 q = vec2(fbm(p), fbm(p + 4.0)); color = vec4(0, smoothstep(0.3, 0.7, fbm(p + 3.5 * q)), 0, 1); }`,
  clear: 'void main() { color = vec4(0); }',
  push: `uniform sampler2D a; uniform vec2 at, force; uniform float size;
    void main() { vec2 d = uv - at; color = texture(a, uv) + vec4(force * exp(-dot(d, d) / size), 0, 0); }`,
  // A drop moves everything around it outward without squeezing it, the way ink does in paper marbling.
  drop: `uniform sampler2D a; uniform vec2 at; uniform float size;
    void main() { vec2 d = uv - at; float l = dot(d, d), r = size * size;
      vec4 moved = texture(a, at + d * sqrt(max(0.0, 1.0 - r / max(l, 1e-6))));
      color = mix(vec4(1, 0, 0, 1), moved, smoothstep(r * 0.8, r * 1.1, l)); }`,
  move: `${EDGE} uniform sampler2D a, v; uniform float dt, keep, wall;
    void main() { vec4 c = texture(a, uv - dt * texture(v, uv).xy) * keep; color = c * mix(1.0, inCup(uv), wall); }`,
  spread: `uniform sampler2D v; uniform float px;
    void main() { color = vec4(0.5 * (texture(v, uv + vec2(px, 0)).x - texture(v, uv - vec2(px, 0)).x + texture(v, uv + vec2(0, px)).y - texture(v, uv - vec2(0, px)).y), 0, 0, 1); }`,
  press: `uniform sampler2D a, b; uniform float px;
    void main() { color = vec4((texture(a, uv + vec2(px, 0)).x + texture(a, uv - vec2(px, 0)).x + texture(a, uv + vec2(0, px)).x + texture(a, uv - vec2(0, px)).x - texture(b, uv).x) * 0.25, 0, 0, 1); }`,
  settle: `uniform sampler2D a, v; uniform float px;
    void main() { color = texture(v, uv) - 0.5 * vec4(texture(a, uv + vec2(px, 0)).x - texture(a, uv - vec2(px, 0)).x, texture(a, uv + vec2(0, px)).x - texture(a, uv - vec2(0, px)).x, 0, 0); }`,
  show: `${NOISE} uniform sampler2D a; uniform float px;
    void main() {
      vec4 c = texture(a, uv);
      float height = c.x + 0.35 * c.y;
      vec4 r = texture(a, uv + vec2(px, 0)), t = texture(a, uv + vec2(0, px));
      vec2 slope = vec2(r.x + 0.35 * r.y, t.x + 0.35 * t.y) - height;
      vec3 crema = mix(vec3(0.87, 0.62, 0.34), vec3(0.42, 0.21, 0.09), smoothstep(0.05, 0.95, c.y));
      crema *= 0.94 + 0.10 * noise(uv * 240.0);
      vec3 k = mix(crema, vec3(0.985, 0.955, 0.90), smoothstep(0.25, 0.7, c.x));
      k += dot(slope, vec2(-0.7, 0.8)) * 0.9;
      float l = length(uv - 0.5) * 2.0;
      k *= 1.0 - 0.45 * smoothstep(0.78, 1.0, l);
      k += 0.10 * exp(-dot(uv - vec2(0.33, 0.72), uv - vec2(0.33, 0.72)) * 26.0);
      float edge = 1.0 - smoothstep(0.985, 1.0, l);
      color = vec4(k * edge, edge);
    }`,
};

interface Target { texture: WebGLTexture; frame: WebGLFramebuffer; size: number }

/** A cup of crema that behaves like a liquid. Returns null where the browser cannot run it. */
export function createCup(canvas: HTMLCanvasElement) {
  const gl = canvas.getContext('webgl2', { antialias: false });
  if (!gl || !(gl.getExtension('EXT_color_buffer_float') ?? gl.getExtension('EXT_color_buffer_half_float'))) return null;

  const programs = Object.fromEntries(Object.entries(SHADERS).map(([name, body]) => [name, compile(gl, body)])) as Record<keyof typeof SHADERS, ReturnType<typeof compile>>;
  const target = (size: number): Target => {
    const texture = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, texture);
    gl.texStorage2D(gl.TEXTURE_2D, 1, gl.RGBA16F, size, size);
    for (const [key, value] of [[gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR], [gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE]] as const)
      gl.texParameteri(gl.TEXTURE_2D, key, value);
    const frame = gl.createFramebuffer();
    gl.bindFramebuffer(gl.FRAMEBUFFER, frame);
    gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, texture, 0);
    return { texture, frame, size };
  };
  const pair = (size: number) => ({ now: target(size), next: target(size) });
  const velocity = pair(SIM);
  const pressure = pair(SIM);
  const divergence = target(SIM);
  const ink = pair(INK);

  const run = (name: keyof typeof SHADERS, to: Target | null, uniforms: Uniforms = {}, a?: Target, extra?: ['v' | 'b', Target]) => {
    gl.bindFramebuffer(gl.FRAMEBUFFER, to?.frame ?? null);
    gl.viewport(0, 0, to?.size ?? canvas.width, to?.size ?? canvas.height);
    programs[name](uniforms);
    const program = gl.getParameter(gl.CURRENT_PROGRAM) as WebGLProgram;
    const bind = (sampler: string, t: Target, unit: number) => {
      gl.activeTexture(gl.TEXTURE0 + unit);
      gl.bindTexture(gl.TEXTURE_2D, t.texture);
      gl.uniform1i(gl.getUniformLocation(program, sampler), unit);
    };
    if (a) bind('a', a, 0);
    if (extra) bind(extra[0], extra[1], 1);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
  };
  const swap = (p: { now: Target; next: Target }) => ([p.now, p.next] = [p.next, p.now]);

  const push = (x: number, y: number, fx: number, fy: number) => {
    run('push', velocity.next, { at: [x, y], force: [fx, fy], size: 0.0035 }, velocity.now);
    swap(velocity);
  };
  const pour = (x: number, y: number, size: number) => {
    run('drop', ink.next, { at: [x, y], size }, ink.now);
    swap(ink);
  };
  const reset = () => {
    run('fill', ink.now, { seed: Math.random() * 50 });
    run('clear', velocity.now);
    run('clear', pressure.now);
    // Half a turn of the spoon, so the first look is already moving.
    for (let i = 0; i < 6; i++) {
      const a = (i / 6) * Math.PI * 2;
      push(0.5 + 0.24 * Math.cos(a), 0.5 + 0.24 * Math.sin(a), -0.35 * Math.sin(a), 0.35 * Math.cos(a));
    }
  };

  canvas.width = canvas.height = Math.min(900, Math.round(canvas.clientWidth * Math.min(devicePixelRatio, 2)));
  reset();

  const step = (dt: number) => {
    const px = 1 / SIM;
    run('move', velocity.next, { dt, keep: Math.exp(-0.7 * dt), wall: 1 }, velocity.now, ['v', velocity.now]);
    swap(velocity);
    run('spread', divergence, { px }, undefined, ['v', velocity.now]);
    for (let i = 0; i < PRESSURE_STEPS; i++) {
      run('press', pressure.next, { px }, pressure.now, ['b', divergence]);
      swap(pressure);
    }
    run('settle', velocity.next, { px }, pressure.now, ['v', velocity.now]);
    swap(velocity);
    run('move', ink.next, { dt, keep: 1, wall: 0 }, ink.now, ['v', velocity.now]);
    swap(ink);
  };

  let pouring: { x: number; y: number } | null = null;
  const stop = animate(canvas, (dt) => {
    if (pouring) pour(pouring.x, pouring.y, 0.026);
    step(dt);
    run('show', null, { px: 1.5 / INK }, ink.now);
  });

  return {
    push,
    reset,
    pourAt: (at: { x: number; y: number } | null) => (pouring = at),
    destroy() {
      stop();
      gl.getExtension('WEBGL_lose_context')?.loseContext();
    },
  };
}
