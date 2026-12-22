package pk.pulsetag.ar;

import static android.opengl.EGL14.*;
import static android.opengl.GLES20.*;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.opengl.*;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.TextureView;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

final class WeaponView extends TextureView implements TextureView.SurfaceTextureListener {
  private Render render;
  private final Runnable error;

  WeaponView(Context c, Runnable error) {
    super(c);
    this.error = error;
    setOpaque(false);
    setSurfaceTextureListener(this);
  }

  public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
    render = new Render(s, w, h);
    render.start();
  }

  public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {
    if (render != null) {
      render.w = w;
      render.h = h;
    }
  }

  public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
    Render last = render;
    render = null;
    if (last == null) return true;
    last.close();
    return false;
  }

  public void onSurfaceTextureUpdated(SurfaceTexture s) {}

  void pose(
      float aim,
      float lean,
      float time,
      float age,
      float reload,
      float strength,
      float x,
      float y) {
    if (render != null) render.update(aim, lean, time, age, reload, strength, x, y);
  }

  private byte[] asset(String path) throws IOException {
    try (InputStream in = getContext().getAssets().open(path);
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] b = new byte[32768];
      int n;
      while ((n = in.read(b)) != -1) out.write(b, 0, n);
      return out.toByteArray();
    }
  }

  private int shader(String file, int type) throws IOException {
    int s = glCreateShader(type);
    glShaderSource(s, new String(asset(file), StandardCharsets.UTF_8));
    glCompileShader(s);
    int[] ok = new int[1];
    glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0);
    if (ok[0] == 0) throw new IOException(glGetShaderInfoLog(s));
    return s;
  }

  final class Render implements Runnable {
    final SurfaceTexture tex;
    volatile int w, h;
    final HandlerThread thread = new HandlerThread("Carbine GLES");
    Handler queue;
    EGLDisplay display = EGL_NO_DISPLAY;
    EGLContext context = EGL_NO_CONTEXT;
    EGLSurface surface = EGL_NO_SURFACE;
    int view, action, target, count;
    boolean pending;
    volatile boolean stopped;
    final float[] params = new float[8], frame = new float[8];

    Render(SurfaceTexture tex, int w, int h) {
      this.tex = tex;
      this.w = w;
      this.h = h;
    }

    void start() {
      thread.start();
      queue = new Handler(thread.getLooper());
      queue.post(
          () -> {
            try {
              init();
            } catch (Exception ex) {
              fail(ex);
            }
          });
    }

    void fail(Exception ex) {
      android.util.Log.e("OpenFight", "3D renderer", ex);
      if (!stopped) {
        stopped = true;
        post(
            () -> {
              if (render == this) error.run();
            });
      }
    }

    synchronized void update(
        float a, float l, float t, float age, float reload, float strength, float x, float y) {
      if (stopped) return;
      params[0] = a;
      params[1] = l;
      params[2] = t;
      params[3] = age;
      params[4] = reload;
      params[5] = strength;
      params[6] = x;
      params[7] = y;
      if (!pending) {
        pending = true;
        queue.post(this);
      }
    }

    void init() throws IOException {
      display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
      if (!eglInitialize(display, null, 0, null, 0)) throw new IOException("EGL init");
      EGLConfig[] configs = new EGLConfig[1];
      int[] n = new int[1];
      int[] attrs = {
        EGL_SURFACE_TYPE,
        EGL_WINDOW_BIT,
        EGL_RENDERABLE_TYPE,
        EGL_OPENGL_ES2_BIT,
        EGL_RED_SIZE,
        8,
        EGL_GREEN_SIZE,
        8,
        EGL_BLUE_SIZE,
        8,
        EGL_ALPHA_SIZE,
        8,
        EGL_DEPTH_SIZE,
        16,
        EGL_NONE
      };
      if (!eglChooseConfig(display, attrs, 0, configs, 0, 1, n, 0) || n[0] == 0)
        throw new IOException("No RGBA depth buffer");
      context =
          eglCreateContext(
              display,
              configs[0],
              EGL_NO_CONTEXT,
              new int[] {EGL_CONTEXT_CLIENT_VERSION, 2, EGL_NONE},
              0);
      surface = eglCreateWindowSurface(display, configs[0], tex, new int[] {EGL_NONE}, 0);
      if (!eglMakeCurrent(display, surface, surface, context))
        throw new IOException("No EGL surface");
      int program = glCreateProgram();
      glAttachShader(program, shader("weapon.vert", GL_VERTEX_SHADER));
      glAttachShader(program, shader("weapon.frag", GL_FRAGMENT_SHADER));
      glLinkProgram(program);
      glGetProgramiv(program, GL_LINK_STATUS, n, 0);
      if (n[0] == 0) throw new IOException(glGetProgramInfoLog(program));
      glUseProgram(program);
      byte[] pixels = asset("materials.png");
      android.graphics.Bitmap atlas =
          android.graphics.BitmapFactory.decodeByteArray(pixels, 0, pixels.length);
      if (atlas == null) throw new IOException("Material texture");
      glGenTextures(1, n, 0);
      glActiveTexture(GL_TEXTURE0);
      glBindTexture(GL_TEXTURE_2D, n[0]);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
      GLUtils.texImage2D(GL_TEXTURE_2D, 0, atlas, 0);
      atlas.recycle();
      glUniform1i(glGetUniformLocation(program, "atlas"), 0);
      glEnable(GL_BLEND);
      glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
      byte[] mesh = asset("carbine.mesh");
      count = mesh.length / 44;
      ByteBuffer data = ByteBuffer.allocateDirect(mesh.length).order(ByteOrder.nativeOrder());
      data.put(mesh);
      data.rewind();
      glGenBuffers(1, n, 0);
      glBindBuffer(GL_ARRAY_BUFFER, n[0]);
      glBufferData(GL_ARRAY_BUFFER, mesh.length, data, GL_STATIC_DRAW);
      int offset = 0;
      for (String name : new String[] {"pos", "normal", "paint", "flags"}) {
        int i = glGetAttribLocation(program, name);
        glEnableVertexAttribArray(i);
        glVertexAttribPointer(i, offset == 36 ? 2 : 3, GL_FLOAT, false, 44, offset);
        offset += 12;
      }
      view = glGetUniformLocation(program, "view");
      action = glGetUniformLocation(program, "event");
      target = glGetUniformLocation(program, "target");
      glEnable(GL_DEPTH_TEST);
      glClearColor(0, 0, 0, 0);
      if (glGetError() != GL_NO_ERROR) throw new IOException("Mesh upload");
    }

    public void run() {
      synchronized (this) {
        pending = false;
        System.arraycopy(params, 0, frame, 0, 8);
      }
      if (stopped || w <= 0 || h <= 0) return;
      glViewport(0, 0, w, h);
      glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
      glUniform4f(view, w / (float) h, frame[0], frame[1], frame[2]);
      glUniform4f(action, frame[3], frame[4], frame[5], .041f);
      glUniform2f(target, frame[6], frame[7]);
      glDrawArrays(GL_TRIANGLES, 0, count);
      if (!eglSwapBuffers(display, surface) && !stopped) fail(new IOException("EGL swap"));
    }

    void close() {
      stopped = true;
      queue.post(
          () -> {
            if (display != EGL_NO_DISPLAY) {
              eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
              if (surface != EGL_NO_SURFACE) eglDestroySurface(display, surface);
              if (context != EGL_NO_CONTEXT) eglDestroyContext(display, context);
              eglReleaseThread();
              eglTerminate(display);
            }
            tex.release();
            thread.quitSafely();
          });
    }
  }
}
