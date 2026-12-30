export const VERTEX = `#version 300 es
out vec2 uv;
void main() { uv = vec2(gl_VertexID & 1, gl_VertexID >> 1) * 2.0; gl_Position = vec4(uv * 2.0 - 1.0, 0, 1); }`;
export const HEAD = `#version 300 es
precision highp float;
in vec2 uv;
out vec4 color;
`;

export type Uniforms = Record<string, number | readonly number[]>;

export function compile(gl: WebGL2RenderingContext, body: string) {
  const program = gl.createProgram();
  for (const [type, source] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, HEAD + body]] as const) {
    const shader = gl.createShader(type)!;
    gl.shaderSource(shader, source);
    gl.compileShader(shader);
    gl.attachShader(program, shader);
  }
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) throw new Error(`Shader failed: ${gl.getProgramInfoLog(program)}`);
  const places = new Map<string, WebGLUniformLocation | null>();
  return (uniforms: Uniforms) => {
    gl.useProgram(program);
    for (const [name, value] of Object.entries(uniforms)) {
      if (!places.has(name)) places.set(name, gl.getUniformLocation(program, name));
      const at = places.get(name)!;
      if (typeof value === 'number') gl.uniform1f(at, value);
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

/** Attachment that paints a canvas with one fragment shader. Without WebGL2 the canvas stays empty. */
export function paint(body: string, uniforms: (dt: number) => Uniforms, quality = 1) {
  return (canvas: HTMLCanvasElement) => {
    const gl = canvas.getContext('webgl2', { antialias: false, powerPreference: 'low-power' });
    if (!gl) return;
    const pace = new Pace();
    const rest = new Rest();
    let time = 0;
    let stop = () => {};
    const run = () => {
      let use: ReturnType<typeof compile>;
      try {
        use = compile(gl, body);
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
        use({ res: [w, h], time, ...values });
        gl.drawArrays(gl.TRIANGLES, 0, 3);
      });
    };
    // Phones take the graphics context away from apps in the background, then give it back.
    const lost = (e: Event) => {
      e.preventDefault();
      stop();
    };
    canvas.addEventListener('webglcontextlost', lost);
    canvas.addEventListener('webglcontextrestored', run);
    run();
    return () => {
      canvas.removeEventListener('webglcontextlost', lost);
      canvas.removeEventListener('webglcontextrestored', run);
      stop();
      gl.getExtension('WEBGL_lose_context')?.loseContext();
    };
  };
}
