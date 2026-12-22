package de.lengenfeld.wetter;

import android.graphics.Bitmap;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES30;
import android.opengl.GLUtils;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;

/** Zeichnet das Foto mit der Grafikkarte, ohne Fenster: derselbe Shader wie im Desktop-Widget. Nur in einem Faden benutzen und danach schließen. */
final class Grafik implements AutoCloseable {
  private EGLDisplay d; private EGLContext c; private EGLSurface s; private final int w, h; private int p; private final Map<String, Integer> ort = new HashMap<>(); private final int[] tex = new int[5];

  Grafik(int w, int h, String shader) {
    this.w = w; this.h = h;
    try {
      d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); int[] v = new int[2]; ja(EGL14.eglInitialize(d, v, 0, v, 1), "Anzeige");
      EGLConfig[] k = new EGLConfig[1]; int[] n = new int[1];
      ja(EGL14.eglChooseConfig(d, new int[] {EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE}, 0, k, 0, 1, n, 0) && n[0] > 0, "Format");
      c = EGL14.eglCreateContext(d, k[0], EGL14.EGL_NO_CONTEXT, new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0); ja(c != EGL14.EGL_NO_CONTEXT, "Kontext");
      s = EGL14.eglCreatePbufferSurface(d, k[0], new int[] {EGL14.EGL_WIDTH, w, EGL14.EGL_HEIGHT, h, EGL14.EGL_NONE}, 0); ja(s != EGL14.EGL_NO_SURFACE, "Fläche");
      ja(EGL14.eglMakeCurrent(d, s, s, c), "Aktiv");
      p = GLES30.glCreateProgram(); GLES30.glAttachShader(p, teil(GLES30.GL_VERTEX_SHADER, "#version 300 es\nin vec2 p;out vec2 v;void main(){v=p;gl_Position=vec4(p*2.-1.,0.,1.);}")); GLES30.glAttachShader(p, teil(GLES30.GL_FRAGMENT_SHADER, shader)); GLES30.glLinkProgram(p);
      int[] ok = new int[1]; GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0); ja(ok[0] != 0, "Programm"); GLES30.glUseProgram(p);
      java.nio.FloatBuffer f = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer(); f.put(new float[] {0, 0, 2, 0, 0, 2}).position(0);
      int a = GLES30.glGetAttribLocation(p, "p"); GLES30.glEnableVertexAttribArray(a); GLES30.glVertexAttribPointer(a, 2, GLES30.GL_FLOAT, false, 0, f);
      GLES30.glGenTextures(5, tex, 0); GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1);
      String[] name = {"uA", "uB", "uMaske", "uGlas", "uWisch"}; for (int i = 0; i < 5; i++) { GLES30.glUniform1i(ort(name[i]), i); if (i > 1) bild(i, null); }
      GLES30.glViewport(0, 0, w, h);
    } catch (RuntimeException e) { close(); throw e; }
  }
  private static void ja(boolean b, String was) { if (!b) throw new IllegalStateException("Grafik: " + was); }
  private static int teil(int art, String q) { int x = GLES30.glCreateShader(art); GLES30.glShaderSource(x, q); GLES30.glCompileShader(x); int[] ok = new int[1]; GLES30.glGetShaderiv(x, GLES30.GL_COMPILE_STATUS, ok, 0); ja(ok[0] != 0, "Shader " + GLES30.glGetShaderInfoLog(x)); return x; }
  private int ort(String n) { return ort.computeIfAbsent(n, k -> GLES30.glGetUniformLocation(p, k)); }

  /** 0 Foto (auch als 1), 2 Maske, 3 Tropfen, 4 freigewischte Stellen; null heißt leer. */
  void bild(int nr, Bitmap b) {
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + nr); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[nr]);
    if (b == null) GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, 1, 1, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, ByteBuffer.allocateDirect(4)); else GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, b, 0);
    if (nr == 0 && b != null) GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D);
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, nr == 0 ? GLES30.GL_LINEAR_MIPMAP_LINEAR : GLES30.GL_LINEAR); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
    GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE); GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
    if (nr == 0) { GLES30.glActiveTexture(GLES30.GL_TEXTURE1); GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0]); }
  }
  void wert(String n, float... x) {
    int o = ort(n); if (o < 0) return;
    if (x.length == 1) GLES30.glUniform1f(o, x[0]); else if (x.length == 2) GLES30.glUniform2f(o, x[0], x[1]); else if (x.length == 3) GLES30.glUniform3f(o, x[0], x[1], x[2]); else GLES30.glUniform4f(o, x[0], x[1], x[2], x[3]);
  }
  /** Kleiner rechnen als die Fläche, für Bilder, die nur kurz zu sehen sind. */
  void groesse(int bw, int bh) { GLES30.glViewport(0, 0, Math.min(w, bw), Math.min(h, bh)); }
  /** Ein Bild rechnen; Ausschnitt in Bildpunkten, Ursprung oben links. */
  Bitmap male(int x, int y, int bw, int bh) {
    GLES30.glClearColor(0, 0, 0, 0); GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT); GLES30.glEnable(GLES30.GL_SCISSOR_TEST); GLES30.glScissor(x, y, bw, bh); GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3); GLES30.glDisable(GLES30.GL_SCISSOR_TEST);
    ByteBuffer b = ByteBuffer.allocateDirect(bw * bh * 4).order(ByteOrder.nativeOrder()); GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1); GLES30.glReadPixels(x, y, bw, bh, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, b); ja(GLES30.glGetError() == 0, "Zeichnen");
    Bitmap z = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); b.position(0); z.copyPixelsFromBuffer(b); return z;   // die erste Zeile im Speicher ist die oberste im Bild, weil der Shader oben bei 0 beginnt
  }
  @Override public void close() {
    if (d == null) return; EGL14.eglMakeCurrent(d, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); if (s != null) EGL14.eglDestroySurface(d, s); if (c != null) EGL14.eglDestroyContext(d, c); EGL14.eglReleaseThread(); d = null;
  }
}
