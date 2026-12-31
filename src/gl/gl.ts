export const VERTEX = `#version 300 es
uniform vec2 jitter;
out vec2 uv;
void main() { uv = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0; gl_Position = vec4(uv * 2.0 - 1.0, 0, 1); uv += jitter; }`;
export const HEAD = `#version 300 es
precision highp float;
in vec2 uv;
out vec4 color;
`;

export type Uniforms = Record<string, number | readonly number[]>;

/** Starts building a program. The driver may do that in the background, so ask `ready` before using it. */
export function build(gl: WebGL2RenderingContext, body: string) {
  const program = gl.createProgram();
  for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, HEAD + body]] as const) {
    const shader = gl.createShader(type)!;
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    gl.attachShader(program, shader);
  }
  gl.linkProgram(program);
  const parallel = gl.getExtension('KHR_parallel_shader_compile');
  return { ready: () => !parallel || gl.isContextLost() || !!gl.getProgramParameter(program, parallel.COMPLETION_STATUS_KHR), finish: () => link(gl, program) };
}
export const compile = (gl: WebGL2RenderingContext, body: string) => build(gl, body).finish();

function link(gl: WebGL2RenderingContext, program: WebGLProgram) {
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) throw new Error(`Shader failed: ${gl.getProgramInfoLog(program)}`);
  const places = new Map<string, WebGLUniformLocation | null>();
  return (uniforms: Uniforms) => {
    gl.useProgram(program);
    for (const [name, value] of Object.entries(uniforms)) {
      if (!places.has(name)) places.set(name, gl.getUniformLocation(program, name));
      const at = places.get(name)!;
      if (name.startsWith('tex')) gl.uniform1i(at, value as number);
      else if (typeof value === 'number') gl.uniform1f(at, value);
      else if (value.length === 2) gl.uniform2fv(at, value);
      else gl.uniform3fv(at, value);
    }
  };
}

export const calm = matchMedia('(prefers-reduced-motion: reduce)');

/** Calls draw(dt) every frame, but only while the element is on screen and the page is visible. */
export function animate(el: Element, draw: (dt: number) => void): () => void {
  let frame = 0;
  let last = 0;
  let seen = false;
  const loop = (t: number) => {
    draw(Math.max(0, Math.min((t - last) / 1000, 0.033)));
    last = t;
    frame = requestAnimationFrame(loop);
  };
  const update = () => {
    const run = seen && !document.hidden;
    if (run && !frame) {
      last = performance.now();
      frame = requestAnimationFrame(loop);
    } else if (!run) {
      cancelAnimationFrame(frame);
      frame = 0;
    }
  };
  const observer = new IntersectionObserver(([entry]) => {
    seen = entry!.isIntersecting;
    update();
  });
  observer.observe(el);
  document.addEventListener('visibilitychange', update);
  return () => {
    seen = false;
    update();
    observer.disconnect();
    document.removeEventListener('visibilitychange', update);
  };
}

/** Lowers the resolution on slow devices, but only as long as that really makes it faster. */
class Pace {
  scale = 1;
  #sum = 0;
  #frames = -20; // skip the first frames, which include start-up
  #before = 0;
  #done = false;

  frame(dt: number) {
    if (this.#done || ++this.#frames <= 0) return;
    this.#sum += dt;
    if (this.#frames < 45) return;
    const mean = this.#sum / this.#frames;
    if (this.#before && mean > this.#before * 0.93) {
      this.scale /= 0.8;
      this.#done = true;
    } else if (mean > 0.021 && this.scale > 0.5) {
      this.#before = mean;
      this.scale *= 0.8;
    } else this.#before = 0;
    this.#sum = 0;
    this.#frames = -5;
  }
}

/** Notices when only steam and light still move. Then half the frames are enough, which saves battery. */
class Rest {
  #from: number[] = [];
  #still = 0;
  #skipped = 0;

  skip(uniforms: Uniforms, dt: number): boolean {
    const now = Object.values(uniforms).flat();
    if (now.length !== this.#from.length || now.some((v, i) => Math.abs(v - this.#from[i]!) > 0.002)) {
      this.#from = now;
      this.#still = 0;
    } else this.#still += dt;
    this.#skipped += dt;
    if (this.#still > 2 && this.#skipped < 0.03) return true;
    this.#skipped = 0;
    return false;
  }
  get resting() {
    return this.#still > 2;
  }
}

// Each frame looks at a slightly different spot inside every pixel, and the frames are averaged.
// That gives smooth edges and soft reflections for the price of one simple extra pass.
const SPOTS = Array.from({ length: 8 }, (_, i) => {
  const halton = (base: number) => { let f = 1, r = 0; for (let n = i + 1; n; n = Math.floor(n / base)) r += (f /= base) * (n % base); return r - 0.5; };
  return [halton(2), halton(3)] as const;
});
const BLEND = `
uniform sampler2D texNow, texBefore;
uniform float part;
void main() {
  ivec2 at = ivec2(gl_FragCoord.xy), end = textureSize(texNow, 0) - 1;
  vec3 now = texelFetch(texNow, at, 0).rgb, mean = vec3(0), square = vec3(0);
  for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
    vec3 c = texelFetch(texNow, clamp(at + ivec2(x, y), ivec2(0), end), 0).rgb;
    mean += c; square += c * c;
  }
  mean /= 9.0;
  // Anything the pixels around it cannot explain has moved, and must not leave a trail.
  vec3 spread = sqrt(max(square / 9.0 - mean * mean, 0.0)) * 1.25 + 0.004;
  vec3 before = clamp(texelFetch(texBefore, at, 0).rgb, mean - spread, mean + spread);
  color = vec4(mix(before, now, part), 1);
}`;
const SHOW = `
uniform sampler2D texNow;
float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
void main() {
  ivec2 at = ivec2(gl_FragCoord.xy), end = textureSize(texNow, 0) - 1;
  vec3 c = texelFetch(texNow, at, 0).rgb;
  vec3 around = texelFetch(texNow, min(at + ivec2(1, 0), end), 0).rgb + texelFetch(texNow, max(at - ivec2(1, 0), ivec2(0)), 0).rgb
    + texelFetch(texNow, min(at + ivec2(0, 1), end), 0).rgb + texelFetch(texNow, max(at - ivec2(0, 1), ivec2(0)), 0).rgb;
  // A little crisper, and a trace of grain against bands in dark areas
  color = vec4(clamp(c + (c - around * 0.25) * 0.35, 0.0, 1.0) + (hash(gl_FragCoord.xy) - 0.5) / 200.0, 1);
}`;

/** Averages the last frames. */
function smoother(gl: WebGL2RenderingContext) {
  const blend = compile(gl, BLEND), show = compile(gl, SHOW);
  let size = '', frame = 0, fresh = true;
  let layers: { texture: WebGLTexture; buffer: WebGLFramebuffer }[] = [];
  const use = (unit: number, layer: number) => {
    gl.activeTexture(gl.TEXTURE0 + unit);
    gl.bindTexture(gl.TEXTURE_2D, layers[layer]!.texture);
  };
  const into = (layer: number | null) => gl.bindFramebuffer(gl.FRAMEBUFFER, layer === null ? null : layers[layer]!.buffer);
  return (w: number, h: number, draw: (jitter: readonly [number, number], seed: number) => void) => {
    if (size !== `${w} ${h}`) {
      size = `${w} ${h}`;
      fresh = true;
      for (const { texture, buffer } of layers) {
        gl.deleteTexture(texture);
        gl.deleteFramebuffer(buffer);
      }
      layers = [0, 1, 2].map(() => {
        const texture = gl.createTexture(), buffer = gl.createFramebuffer();
        gl.bindTexture(gl.TEXTURE_2D, texture);
        gl.texStorage2D(gl.TEXTURE_2D, 1, gl.RGB10_A2, w, h);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
        gl.bindFramebuffer(gl.FRAMEBUFFER, buffer);
        gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, texture, 0);
        return { texture, buffer };
      });
    }
    const spot = SPOTS[++frame % 8]!, to = 1 + (frame % 2), from = 3 - to;
    into(0);
    draw([spot[0] / w, spot[1] / h], frame % 64);
    into(to);
    use(0, 0);
    use(1, from);
    blend({ texNow: 0, texBefore: 1, part: fresh ? 1 : 0.12 });
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    into(null);
    use(0, to);
    show({ texNow: 0 });
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    fresh = false;
  };
}

/** Attachment that paints a canvas with one fragment shader. Without WebGL2 the canvas stays empty. */
export function paint(body: string, uniforms: (dt: number) => Uniforms, quality = 1, smooth = quality > 0.5) {
  return (canvas: HTMLCanvasElement) => {
    const gl = canvas.getContext('webgl2', { antialias: false, powerPreference: 'low-power' });
    if (!gl) return;
    const pace = new Pace();
    const rest = new Rest();
    let time = 0;
    let stop = () => {};
    let waiting = 0;
    // Nothing to see until the first frame, then it fades in.
    canvas.style.opacity = '0';
    canvas.style.transition = calm.matches ? '' : 'opacity 0.35s';
    const run = () => {
      const program = build(gl, body);
      const wait = () => {
        if (program.ready()) begin(program.finish);
        else waiting = requestAnimationFrame(wait);
      };
      wait();
    };
    const begin = (finish: () => ReturnType<typeof compile>) => {
      let use: ReturnType<typeof compile>;
      let soften: ReturnType<typeof smoother> | null;
      try {
        use = finish();
        soften = smooth ? smoother(gl) : null;
      } catch (error) {
        if (!gl.isContextLost()) console.error(error);
        return;
      }
      stop = animate(canvas, (dt) => {
        if (!calm.matches) time += dt;
        const values = uniforms(dt);
        // The size is part of it, so turning the phone never shows a stretched picture.
        if (rest.skip({ ...values, size: [canvas.clientWidth, canvas.clientHeight] }, dt)) return;
        if (!rest.resting) pace.frame(dt);
        const scale = Math.min(devicePixelRatio, 2) * quality * pace.scale;
        const w = Math.max(1, Math.round(canvas.clientWidth * scale));
        const h = Math.max(1, Math.round(canvas.clientHeight * scale));
        if (canvas.width !== w || canvas.height !== h) {
          canvas.width = w;
          canvas.height = h;
        }
        gl.viewport(0, 0, w, h);
        const draw = (jitter: readonly [number, number] = [0, 0], seed = 0) => {
          use({ res: [w, h], time, seed, jitter, ...values });
          gl.drawArrays(gl.TRIANGLES, 0, 3);
        };
        if (soften) soften(w, h, draw);
        else draw();
        canvas.style.opacity = '1';
      });
    };
    // Phones take the graphics context away from apps in the background, then give it back.
    const lost = (e: Event) => {
      e.preventDefault();
      cancelAnimationFrame(waiting);
      stop();
    };
    canvas.addEventListener('webglcontextlost', lost);
    canvas.addEventListener('webglcontextrestored', run);
    run();
    return () => {
      canvas.removeEventListener('webglcontextlost', lost);
      canvas.removeEventListener('webglcontextrestored', run);
      cancelAnimationFrame(waiting);
      stop();
      gl.getExtension('WEBGL_lose_context')?.loseContext();
    };
  };
}
