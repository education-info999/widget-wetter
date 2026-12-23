package de.lengenfeld.wetter;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Alles, was hinter der Schrift liegt: Das Foto rechnet die Grafikkarte (Licht, Nebel, Nässe, Tropfen, Regenbogen), dazu kommen Bilder für die Bewegung. Maße in dp. */
final class Szene {
  Bitmap bild; Bitmap[] glas, leben, flirren, blitze, licht;
  float[] lebenOrt, lichtOrt;   // links, oben, Breite, Höhe
  boolean grafik; long bytes;
  private final Wetter w; private final Lage k; private final Optik o; private final float W, H; private final boolean dorf; private float[] aus;

  private Szene(Wetter w, Lage k, Optik o, float W, float H) { this.w = w; this.k = k; this.o = o; this.W = W; this.H = H; dorf = w.ort.daheim && w.ort.fest.isEmpty(); }

  static boolean ohneGrafik;   // nur für den Testbau: erzwingt das einfache Bild

  /** platz: so viele Bytes dürfen die Bilder zusammen belegen, Android begrenzt das je Widget. */
  static Szene baue(Context x, Wetter w, Lage k, Optik o, float W, float H, float dichte, Bitmap foto, boolean bewegt, long platz, String wisch) {
    Szene s = new Szene(w, k, o, W, H); int bw = Math.max(1, Math.round(W * dichte)), bh = Math.max(1, Math.round(H * dichte)); Bitmap f = foto != null ? foto : s.himmel(); s.aus = s.ausschnitt(f.getWidth() / (float) f.getHeight());
    try (Grafik g = new Grafik(bw, bh, ohneGrafik ? "" : text(x, "shader.glsl"))) { s.grafik = true; s.rechne(x, g, f, bw, bh, bewegt, platz, wisch); }
    catch (Exception | OutOfMemoryError e) { android.util.Log.w("Wetter", "Grafik: " + e.getClass().getSimpleName()); s.grafik = false; s.glas = s.leben = s.flirren = s.blitze = null; s.bytes = 0; s.einfach(f, bw, bh); }   // ohne Grafikkarte bleibt ein ruhigeres, aber vollständiges Bild
    return s;
  }

  private void rechne(Context x, Grafik g, Bitmap f, int bw, int bh, boolean bewegt, long platz, String wisch) throws Exception {
    g.bild(0, f); if (dorf) try (InputStream i = x.getAssets().open("maske.png")) { g.bild(2, BitmapFactory.decodeStream(i)); }
    Glas t = new Glas(W, H, k, w.geladen); t.laufe(900); if (!t.leer()) g.bild(3, t.relief()); if (k.beschlag > 0.01) g.bild(4, t.frei(wisch, System.currentTimeMillis()));
    float zeit = w.now / 1000 % 3000; werte(g, zeit);
    boolean eng = platz < bw * 9L * bh; g.wert("uKorn", eng ? 1 / 30f : 1 / 255f); bild = g.male(0, 0, bw, bh); if (eng) bild = klein(bild, bw / W, 0); else nach(new Canvas(bild), bw / W, false); bytes = bild.getByteCount(); if (!bewegt) return;   // sehr große Widgets: Foto mit halbem Speicherbedarf
    long halb = bw * 2L * bh;
    if (k.tropfen > 0.1 && bytes + 2 * halb < platz) {
      // Zwei weitere Augenblicke der Scheibe; weich überblendet scheinen die Tropfen zu wandern
      g.wert("uKorn", 1 / 30f); glas = new Bitmap[2];
      for (int i = 0; i < 2; i++) { t.laufe(280); g.bild(3, t.relief()); if (k.beschlag > 0.01) g.bild(4, t.frei(wisch, System.currentTimeMillis())); g.wert("uT", zeit + 7 * (i + 1)); glas[i] = klein(g.male(0, 0, bw, bh), bw / W, 0); }
      g.wert("uT", zeit); bytes += 2 * halb;
    }
    if (k.gewitter > 0.05) {
      // Vom Blitz erhelltes Foto mit eigenem Strahl; die Bewegung blendet es nur für einen Augenblick ein
      int n = k.gewitter < 0.7 ? 2 : 3, lw = Math.round(bw * 0.75f), lh = Math.round(bh * 0.75f); while (n > 0 && bytes + n * 2L * lw * lh >= platz) n--;
      if (n > 0) { g.wert("uKorn", 1 / 30f); g.wert("uBlitz", 1); g.groesse(lw, lh); Bitmap hell = g.male(0, 0, lw, lh); blitze = new Bitmap[n]; for (int i = 0; i < n; i++) blitze[i] = klein(hell.copy(Bitmap.Config.ARGB_8888, true), lw / W, 1 + i); g.groesse(bw, bh); g.wert("uBlitz", 0); bytes += n * 2L * lw * lh; }
    }
    if (k.hitze > 0.12) {
      int lw = bw / 2, lh = bh / 2; long je = lw * 4L * lh;
      if (bytes + 7 * je < platz) { g.groesse(lw, lh); g.wert("uModus", 2); g.wert("uRahmen", -1, -1, 2, 2); flirren = new Bitmap[7]; for (int i = 0; i < 7; i++) { g.wert("uT", zeit + 0.13f * (i + 1)); flirren[i] = g.male(0, 0, lw, lh); nach(new Canvas(flirren[i]), lw / W, true); } bytes += 7 * je; g.groesse(bw, bh); }
    } else if (k.leben > 0.05 && k.tag > 0.12 && glas == null && blitze == null) {
      // Fluss und Bäume am linken Bildrand
      float[] a = schirm(0, 205), b = schirm(560, 940); int x0 = Math.max(0, Math.round(a[0] / W * bw)), y0 = Math.max(0, Math.round(a[1] / H * bh)), x1 = Math.min(bw, Math.round(b[0] / W * bw)), y1 = Math.min(bh, Math.round(b[1] / H * bh)), lw = x1 - x0, lh = y1 - y0; long je = lw * 4L * lh;
      if (lw > 40 && lh > 40 && bytes + 7 * je < platz) {
        g.wert("uModus", 1); g.wert("uRahmen", x0 == 0 ? -1 : x0 / (float) bw, y0 == 0 ? -1 : y0 / (float) bh, x1 == bw ? 2 : x1 / (float) bw, y1 == bh ? 2 : y1 / (float) bh); leben = new Bitmap[7]; lebenOrt = new float[] {x0 * W / bw, y0 * H / bh, lw * W / bw, lh * H / bh};
        for (int i = 0; i < 7; i++) { g.wert("uT", zeit + 0.36f * (i + 1)); leben[i] = g.male(x0, y0, lw, lh); Canvas c = new Canvas(leben[i]); c.translate(-x0, -y0); nach(c, bw / W, true); } bytes += 7 * je;
      }
    }
    if (k.fenster > 0.05) lichter(bw / W, platz);
  }

  private void werte(Grafik g, float zeit) {
    g.wert("uH", H / W); g.wert("uW", W); g.wert("uHor", horizont()); g.wert("uCA", aus); g.wert("uCB", aus); g.wert("uT", zeit); g.wert("uMisch", 0); g.wert("uMaus", 0, 0); g.wert("uHeim", dorf ? 1 : 0); g.wert("uModus", 0); g.wert("uBlitz", 0); g.wert("uZug", zeit * 0.01f);
    float s = W / 374; g.wert("uBogen", 196 * s, horizont() * H + (float) (131 + k.hoehe * 1.3) * s, 178 * s); double wx = Math.min(1.6, k.wind);
    Object[] l = {"uHell", (double) o.hell, "uFarbe", (double) o.farbe, "uNacht", k.nacht, "uTag", k.tag, "uGold", k.gold, "uBlau", k.blau, "uNebel", k.nebel, "uWind", wx, "uWolken", 0.0, "uHitze", k.hitze, "uBreit", (double) o.breite, "uBoden", Math.min(1.5, k.boden), "uEis", k.eis, "uNass", Math.min(1, k.nass), "uBeschlag", Math.min(1.15, k.beschlag), "uBogenAn", k.bogen, "uTiefe", 0.0, "uLeben", k.leben, "uSonne", k.sonne, "uTrueb", k.trueb};
    for (int i = 0; i < l.length; i += 2) g.wert((String) l[i], ((Double) l[i + 1]).floatValue());
  }

  // ---------- Lage des Fotos im Widget ----------
  private float[] ausschnitt(float s) { float z = W / H; if (s > z) { float t = z / s; return new float[] {(1 - t) / 2, 0, t, 1}; } float t = s / z; return new float[] {0, (1 - t) * o.ausschnitt, 1, t}; }
  private float horizont() { return Math.max(-0.6f, Math.min(0.6f, (0.145f - aus[1]) / aus[3])); }
  /** Stelle auf den Dorffotos (1672 x 940) in dp auf dem Widget. */
  float[] schirm(float px, float py) { float u = (px / 1672 - aus[0]) / aus[2], v = (py / 940 - aus[1]) / aus[3], z = grafik ? 0.955f : 1; return new float[] {((u - 0.5f) / z + 0.5f) * W, ((v - 0.5f) / z + 0.5f) * H}; }

  // ---------- was die Grafikkarte nicht malt: Sonnenlicht, Mond, Fensterlicht, Schatten am Rand ----------
  private static int a(int f, double a) { return (f & 0xFFFFFF) | (int) Math.round(255 * Math.max(0, Math.min(1, a))) << 24; }
  private static Paint farbe(int f) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(f); return p; }
  private void nach(Canvas c, float dpx, boolean nurDrauf) {
    c.scale(dpx, dpx); RectF alles = new RectF(0, 0, W, H); BlendMode m = nurDrauf ? BlendMode.SRC_ATOP : BlendMode.SRC_OVER;   // Teilbilder behalten ihre Ränder
    if (k.sonne > 0.01) {
      float x = W * 0.08f, y = H * 0.04f; Paint p = new Paint(); p.setBlendMode(m); p.setShader(new RadialGradient(x, y, W * 0.44f, a(255 << 16 | (int) (218 - k.gold * 40) << 8 | (int) (150 - k.gold * 60), (0.13 + k.gold * 0.1) * k.sonne), 0x00FFD68C, Shader.TileMode.CLAMP)); c.drawRect(alles, p);
      c.save(); c.translate(x, y); c.rotate(20);
      for (int i = 0; i < 8; i++) { float b = 0.04f + i % 3 * 0.022f; if (i > 0) c.rotate(9.7f); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setBlendMode(m); q.setShader(new LinearGradient(0, 0, W * 0.95f, 0, a(0xFFE8BA, (0.036 + 0.018 * Math.sin(i * 1.7) + k.gold * 0.03) * k.sonne), 0x00FFE6B4, Shader.TileMode.CLAMP)); Path d = new Path(); d.moveTo(0, 0); d.lineTo(W * 0.95f, -W * b); d.lineTo(W * 0.95f, W * b); d.close(); c.drawPath(d, q); }
      c.restore();
    }
    if (!nurDrauf && k.sterne > 0.01) mond(c);
    if (!nurDrauf && k.fenster > 0.01) for (int i = 0; i < FENSTER.length / 2; i++) if (brennt(i) == 0) fenster(c, i, k.fenster, 0, 0);
    double v = Math.min(1, o.tiefe); if (v > 0) { Object[][] l = {{0f, 0f, 0f, H * 0.22f, 0.2}, {0f, H, 0f, H * 0.74f, 0.34}, {0f, 0f, W * 0.14f, 0f, 0.2}, {W, 0f, W * 0.83f, 0f, 0.3}}; for (Object[] q : l) { Paint p = new Paint(); p.setBlendMode(m); p.setShader(new LinearGradient((Float) q[0], (Float) q[1], (Float) q[2], (Float) q[3], a(0, (Double) q[4] * v), 0, Shader.TileMode.CLAMP)); c.drawRect(alles, p); } }
  }
  /** Schmale, leicht geneigte Sichel, zu- oder abnehmend wie der echte Mond; die dunkle Seite schimmert ganz schwach. */
  private void mond(Canvas c) {
    double al = k.sterne * (1 - 0.7 * k.blau) * (1 - k.tag), ma = Math.min(1, al * 1.1); if (ma < 0.02) return; float R = 5.2f; c.save(); c.translate(W * 0.72f, Math.max(9, H * 0.085f * (H > 260 ? 0.6f : 1)));
    Paint p = new Paint(); p.setShader(new RadialGradient(0, 0, R * 4, new int[] {a(0xE2E6EC, 0.13 * ma), a(0xD6DEEC, 0.045 * ma), 0x00D6DEEC}, new float[] {0.15f, 0.49f, 1}, Shader.TileMode.CLAMP)); c.drawCircle(0, 0, R * 4, p);
    c.scale(w.mond() > 0 ? 1 : -1, 1); c.rotate(24); c.drawCircle(0, 0, R * 0.98f, farbe(a(0x96A6C4, 0.1 * ma)));
    for (float[] s : new float[][] {{0.3f, 0.3f}, {0.36f, 0.35f}, {0.42f, 0.62f}}) { Path d = new Path(); d.arcTo(new RectF(-R, -R, R, R), -90, 180, true); float e = R * s[0] * 1.35f; d.arcTo(new RectF(-e, -R, e, R), 90, -180); d.close(); c.drawPath(d, farbe(a(0xE8E5D8, s[1] * ma))); }
    c.restore();
  }

  /** Fenster der Häuser auf den Dorffotos (alle fünf Fotos haben denselben Blickwinkel, 1672 x 940). */
  private static final int[] FENSTER = {928, 378, 950, 385, 980, 395, 1005, 402, 1040, 395, 1063, 390, 935, 396, 995, 415, 1045, 415, 1092, 348, 1110, 353, 1130, 357, 1180, 367, 1215, 350, 1252, 388, 1270, 393, 1292, 399, 1255, 405, 1295, 415, 958, 515, 977, 521, 1015, 530, 1040, 535, 1070, 530, 967, 484, 1010, 498, 1035, 507, 1320, 522, 1350, 513, 1390, 492, 1415, 485, 1465, 468, 1598, 458, 1620, 465, 1648, 468, 715, 462, 750, 455};
  /** 0 brennt gerade, 1 und 2 gehen von selbst an und aus, 3 dunkel; tief in der Nacht brennt nur noch in wenigen Häusern Licht. */
  private int brennt(int i) { int std = w.uhrStunde(), z = (i * 37 + 11 + (int) (w.now / Wetter.HR) * 13) % 100; double teil = std >= 23 || std < 5 ? 0.08 : std >= 22 ? 0.3 : 0.6; return z < teil * 100 ? 0 : z < teil * 100 + 9 ? 1 : z < teil * 100 + 18 ? 2 : 3; }
  private void fenster(Canvas c, int i, double st, float dx, float dy) {
    float[] p = schirm(FENSTER[i * 2], FENSTER[i * 2 + 1]); float x = p[0] - dx, y = p[1] - dy, g = 0.6f * Math.max(1, W / 374 / aus[2]), h = g * 7; if (p[0] < 0 || p[0] > W || p[1] < 0 || p[1] > H) return;
    Paint s = new Paint(Paint.ANTI_ALIAS_FLAG); s.setBlendMode(BlendMode.PLUS); s.setShader(new RadialGradient(x, y, h, new int[] {a(0xFFB048, 0.47 * st), a(0xFFB048, 0.19 * st), 0x00FFB048}, new float[] {0, 0.25f, 1}, Shader.TileMode.CLAMP)); c.drawCircle(x, y, h, s);
    c.drawRect(x - g, y - g * 1.2f, x + g, y + g * 1.2f, farbe(a(i % 3 == 0 ? 0xFFE9B0 : 0xFFD27A, 0.95 * st)));
  }
  private void lichter(float dpx, long platz) {
    float[] p = schirm(690, 325), q = schirm(1672, 560); float x0 = Math.max(0, p[0]), y0 = Math.max(0, p[1]), b = Math.min(W, q[0]) - x0, h = Math.min(H, q[1]) - y0; if (b < 20 || h < 10) return; int bw = Math.round(b * dpx), bh = Math.round(h * dpx); if (bytes + 8L * bw * bh >= platz) return;
    lichtOrt = new float[] {x0, y0, b, h}; licht = new Bitmap[2]; for (int n = 0; n < 2; n++) { licht[n] = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(licht[n]); c.scale(dpx, dpx); for (int i = 0; i < FENSTER.length / 2; i++) if (brennt(i) == n + 1) fenster(c, i, k.fenster, x0, y0); } bytes += 8L * bw * bh;
  }

  /** Vollbild mit halbem Speicherbedarf; blitz über 0 malt den Strahl dieser Nummer dazu. */
  private Bitmap klein(Bitmap b, float dpx, int blitz) {
    Canvas c = new Canvas(b); nach(c, dpx, false);
    if (blitz > 0) { c.drawBitmap(schleier(0.55), null, new RectF(0, 0, W, H), new Paint(Paint.FILTER_BITMAP_FLAG)); strahl(c, new Random(w.geladen / 1000 + blitz * 7919L), blitz == 1 || blitz == 3); }
    Bitmap z = b.copy(Bitmap.Config.RGB_565, false); b.recycle(); return z;
  }

  // ---------- Blitz: Zickzack durch immer feineres Versetzen der Mitte, mit Ästen ----------
  private static float zf(Random q, double a, double b) { return (float) (a + q.nextFloat() * (b - a)); }
  private static List<float[]> zick(Random q, float x0, float y0, float x1, float y1, float st) {
    List<float[]> p = new ArrayList<>(); p.add(new float[] {x0, y0}); p.add(new float[] {x1, y1});
    for (int k = 0; k < 6; k++) { List<float[]> n = new ArrayList<>(); n.add(p.get(0)); for (int i = 1; i < p.size(); i++) { float[] a = p.get(i - 1), b = p.get(i); n.add(new float[] {(a[0] + b[0]) / 2 + zf(q, -st, st), (a[1] + b[1]) / 2 + zf(q, -st, st) * 0.35f}); n.add(b); } p = n; st *= 0.54f; } return p;
  }
  private static void ast(Random q, List<Object[]> l, List<float[]> von, float br, int n, float H) {
    for (int i = 0; i < n; i++) { float[] a = von.get((int) (zf(q, 0.12, 0.8) * von.size())); int re = q.nextBoolean() ? -1 : 1; float la = zf(q, 0.12, 0.34) * H * (br > 0.4f ? 1 : 0.5f); List<float[]> p = zick(q, a[0], a[1], a[0] + re * la * zf(q, 0.5, 1.1), a[1] + la, la * 0.16f); l.add(new Object[] {p, br}); if (br > 0.4f && q.nextFloat() < 0.6f) ast(q, l, p, br * 0.5f, 1, H); }
  }
  /** durch: der Strahl geht quer durch das ganze Widget, sonst schlägt er weiter hinten im Land ein. */
  @SuppressWarnings("unchecked") private void strahl(Canvas c, Random q, boolean durch) {
    float h = Math.min(H, W * 0.8f), x = zf(q, 0.12, 0.88) * W, x2 = Math.max(W * 0.05f, Math.min(W * 0.95f, x + zf(q, -0.28, 0.28) * W)), y2 = durch ? H * 1.04f : H * zf(q, 0.42, 0.68); List<Object[]> l = new ArrayList<>(); List<float[]> haupt = zick(q, x, -4, x2, y2, 0.12f * h); l.add(new Object[] {haupt, 1f}); ast(q, l, haupt, 0.5f, durch ? 5 : 3, h); float gr = durch ? 1.25f : 0.8f;
    for (Object[] s : new Object[][] {{13f, 0x78A0EB, 0.09}, {5.5f, 0xA5C3FA, 0.2}, {2.6f, 0xD2E2FF, 0.6}, {1.05f, 0xFFFFFF, 1.0}}) for (Object[] z : l) {
      float br = (Float) z[1]; Paint p = farbe(a((Integer) s[1], (Double) s[2] * (br < 1 ? 0.35 + 0.7 * br : 1))); p.setBlendMode(BlendMode.PLUS); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth((Float) s[0] * gr * (0.35f + 0.65f * br));
      Path d = new Path(); boolean erster = true; for (float[] t : (List<float[]>) z[0]) { if (erster) d.moveTo(t[0], t[1]); else d.lineTo(t[0], t[1]); erster = false; } c.drawPath(d, p);
    }
  }

  /** Abdunkelung oben und unten als weicher Verlauf, damit die Schrift lesbar ist, ohne dass eine Leiste zu sehen ist. */
  Bitmap schleier(double st) {
    int n = 256; int[] f = new int[n * 2]; float oben = W < 200 ? 104 : 68, unten = W < 200 || H < 130 ? 0 : H >= 260 ? 98 : 60; double l = Math.min(0.95, o.leiste) * st;
    for (int i = 0; i < n; i++) { float y = (i + 0.5f) / n * H; double a = l * verlauf(y / (oben * 1.45f)), b = unten == 0 ? 0 : l * verlauf((H - y) / (unten * 1.55f)); f[i * 2] = f[i * 2 + 1] = a(0x070B11, 1 - (1 - a) * (1 - b)); }
    return Bitmap.createBitmap(f, 2, n, Bitmap.Config.ARGB_8888);
  }
  private static double verlauf(double u) { double[] x = {0, 0.27, 0.48, 0.69, 0.87, 1}, y = {1, 0.94, 0.7, 0.3, 0.08, 0}; if (u <= 0) return 1; if (u >= 1) return 0; int i = 0; while (u > x[i + 1]) i++; double t = (u - x[i]) / (x[i + 1] - x[i]); return y[i] + (y[i + 1] - y[i]) * t; }

  // ---------- Ersatz ohne Foto oder ohne Grafikkarte ----------
  private Bitmap himmel() {
    int[] f = w.c <= 1 ? new int[] {0xFF3F86C9, 0xFFA9D2EE, 0xFF5D7F8E} : w.c == 2 ? new int[] {0xFF5789B5, 0xFFB7CFE0, 0xFF5F7885} : new int[] {0xFF5D6B79, 0xFF9DABB7, 0xFF4D5A64}; Bitmap b = Bitmap.createBitmap(640, 360, Bitmap.Config.ARGB_8888); Paint p = new Paint(); p.setShader(new LinearGradient(0, 0, 0, 360, f, new float[] {0, 0.65f, 1}, Shader.TileMode.CLAMP)); new Canvas(b).drawRect(0, 0, 640, 360, p); return b;
  }
  private void einfach(Bitmap f, int bw, int bh) {
    bild = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); bytes = bild.getByteCount(); Canvas c = new Canvas(bild); Rect q = new Rect(Math.round(aus[0] * f.getWidth()), Math.round(aus[1] * f.getHeight()), Math.round((aus[0] + aus[2]) * f.getWidth()), Math.round((aus[1] + aus[3]) * f.getHeight()));
    float n = (float) Math.min(1.1, k.nacht), tr = (float) k.trueb, he = o.hell * (1 - 0.42f * tr); ColorMatrix m = new ColorMatrix(), s = new ColorMatrix(); m.setSaturation(o.farbe * (1 - 0.5f * Math.min(1, n)) * (1 - 0.4f * tr)); s.setScale((1 - 0.8f * n) * he, (1 - 0.75f * n) * he, (1 - 0.59f * n) * he, 1); m.postConcat(s);
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); p.setColorFilter(new ColorMatrixColorFilter(m)); c.drawBitmap(f, q, new RectF(0, 0, bw, bh), p);
    if (k.gold > 0.02) c.drawColor(a(0xFFA94D, 0.16 * k.gold)); if (k.blau > 0.02) c.drawColor(a(0x2E4C9A, 0.2 * k.blau));
    if (k.nebel > 0.02) { Paint v = new Paint(); int ne = k.tag > 0.5 ? 0xCCD6E0 : 0x1A202B; v.setShader(new LinearGradient(0, 0, 0, bh, new int[] {a(ne, 0.5 * k.nebel), a(ne, 0.62 * k.nebel), a(ne, 0.3 * k.nebel)}, null, Shader.TileMode.CLAMP)); c.drawRect(0, 0, bw, bh, v); }
    nach(c, bw / W, false);
  }

  private static String shader;
  private static synchronized String text(Context x, String n) throws Exception { if (shader != null) return shader; try (InputStream i = x.getAssets().open(n)) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] p = new byte[8192]; for (int l; (l = i.read(p)) > 0; ) b.write(p, 0, l); return shader = b.toString("UTF-8"); } }
}
