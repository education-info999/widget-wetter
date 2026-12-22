package de.lengenfeld.wetter;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Tropfen auf der Scheibe: sie wachsen, laufen zusammen, rutschen ab und wischen dabei den Beschlag frei. Ergebnis ist ein Höhenrelief, aus dem die Grafikkarte das Licht bricht. */
final class Glas {
  static final int GW = 187, GH = 106;
  private static final class Tropfen { float x, y, r, vy, z; boolean weg; }
  private final float W, H; private final Random q; private final Lage k; private List<Tropfen> l = new ArrayList<>(); private final float[] spur = new float[GW * GH]; private int zeit;

  Glas(float W, float H, Lage k, long saat) { this.W = W; this.H = H; this.k = k; q = new Random(saat); }
  private float zf(double a, double b) { return (float) (a + q.nextFloat() * (b - a)); }

  /** Lässt die Tropfen eine Weile laufen; ein Schritt sind 25 Tausendstelsekunden. */
  void laufe(int schritte) {
    double ks = k.tropfen; if (ks < 0.03) return; double dichte = W * H / (374.0 * 210); int max = (int) Math.min(300, 170 * dichte * Math.min(1.6, ks)); boolean nass = k.regen > 0.02;
    for (int n = 0; n < schritte; n++) {
      if (++zeit % 16 == 0) for (int i = 0; i < spur.length; i++) spur[i] *= 0.972f;
      if (l.size() < max && q.nextFloat() < (nass ? 0.9 : 0.25) * ks) for (int i = 0; i < 1 + 2 * ks; i++) { Tropfen p = new Tropfen(); boolean gross = q.nextFloat() < 0.2; p.x = zf(0, W); p.y = zf(0, H); p.r = (gross ? zf(2.6, 4.6) : zf(0.7, 2.1)) * (k.niesel > 0.5 ? 0.7f : 1); p.z = zf(0.8, 1.15); l.add(p); }
      List<Tropfen> neu = null; float s = 3.6f;
      for (Tropfen p : l) {
        if (p.weg) continue;
        if (p.r > s && q.nextFloat() < 0.016f) p.vy = Math.max(p.vy, 0.35f);
        if (p.vy > 0) {
          p.vy = Math.max(0, Math.min(2.6f, p.vy + (q.nextFloat() - 0.42f) * 0.16f)) * (p.r > s * 0.8f ? 1 : 0.95f); p.y += p.vy; p.x += (q.nextFloat() - 0.5f + (float) k.wind * 0.35f) * 0.35f * p.vy; p.r -= 0.006f * p.vy;
          if (q.nextFloat() < 0.09f && l.size() < max + 40) { Tropfen r = new Tropfen(); r.x = p.x + zf(-0.4, 0.4); r.y = p.y - p.r * 1.5f; r.r = p.r * zf(0.18, 0.34); r.z = 1.1f; if (neu == null) neu = new ArrayList<>(); neu.add(r); }
          fleck(p.x * GW / W, p.y * GH / H, p.r * GW / W * 0.95f, p.r * GH / H * 1.3f, 0.55f);
          for (Tropfen r : l) if (r != p && !r.weg && Math.abs(r.x - p.x) < p.r + r.r * 0.5f && Math.abs(r.y - p.y) < p.r + r.r) { p.r = Math.min(6, (float) Math.cbrt(p.r * p.r * p.r + r.r * r.r * r.r)); r.weg = true; }
        } else p.r += nass ? 0.0007f : -0.0012f;
      }
      if (neu != null) l.addAll(neu);
      if (n % 8 == 7) l.removeIf(p -> p.weg || p.r <= 0.3f || p.y > H + 8);
    }
    l.removeIf(p -> p.weg || p.r <= 0.3f || p.y > H + 8);
  }
  private void fleck(float x, float y, float rx, float ry, float a) {
    for (int j = Math.max(0, (int) (y - ry)); j <= Math.min(GH - 1, y + ry); j++) for (int i = Math.max(0, (int) (x - rx)); i <= Math.min(GW - 1, x + rx); i++) { float u = (i + 0.5f - x) / Math.max(0.6f, rx), v = (j + 0.5f - y) / Math.max(0.6f, ry), d = u * u + v * v; if (d < 1.3f) spur[j * GW + i] = Math.min(1, spur[j * GW + i] + a * Math.min(1, 1.6f - d)); }
  }
  boolean leer() { return l.isEmpty(); }

  /** Rot und Grün sind die Neigung der Oberfläche, die Deckung ist die Höhe am Rand. */
  Bitmap relief() {
    Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(W * 1.5f)), Math.max(1, Math.round(H * 1.5f)), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / H); Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); Bitmap v = vorlage(); RectF r = new RectF();
    for (Tropfen d : l) { float g = 1 + Math.min(0.7f, d.vy * 0.35f), h = d.r * g * 1.05f; r.set(d.x - d.r, d.y - h, d.x - d.r + 2 * d.r * d.z, d.y + h); c.drawBitmap(v, null, r, p); }
    return b;
  }
  private static Bitmap muster;
  private static synchronized Bitmap vorlage() {
    if (muster != null) return muster; int n = 64; int[] d = new int[n * n];
    for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) { double a = (i + 0.5) / n * 2 - 1, b = (j + 0.5) / n * 2 - 1, q = Math.hypot(a, b), s = Math.pow(Math.min(1, q), 1.6) / Math.max(q, 0.01); int al = q > 1 ? 0 : (int) (255 * Math.min(1, (1 - q) * 5)); d[j * n + i] = al << 24 | (int) (128 + 127 * a * s) << 16 | (int) (128 + 127 * b * s) << 8; }
    return muster = Bitmap.createBitmap(d, n, n, Bitmap.Config.ARGB_8888);
  }

  /** Freie Stellen im Beschlag: die Laufspuren und alles, was mit dem Finger freigewischt wurde ("x;y;zeit|…", Lage 0 bis 1). */
  Bitmap frei(String wisch, long jetzt) {
    float[] f = spur.clone();
    for (float[] p : punkte(wisch, jetzt)) {
      // ein Wisch mit dem Finger: mehrere weiche Kreise auf einem leichten Bogen
      Random z = new Random((long) (p[0] * 991 + p[1] * 7919)); float neigung = (z.nextFloat() - 0.5f) * 0.5f;
      for (int i = -5; i <= 5; i++) { float x = p[0] * W + i * 5.6f, y = p[1] * H + i * 5.6f * neigung + i * i * 0.28f, r = 15 - Math.abs(i) * 0.55f; kreis(f, x * GW / W, y * GH / H, r * GW / W, r * GH / H); }
    }
    int[] d = new int[f.length]; for (int i = 0; i < d.length; i++) d[i] = 0xFF000000 | Math.round(255 * Math.min(1, f[i])) << 16; return Bitmap.createBitmap(d, GW, GH, Bitmap.Config.ARGB_8888);
  }
  private static void kreis(float[] f, float x, float y, float rx, float ry) { for (int j = Math.max(0, (int) (y - ry)); j <= Math.min(GH - 1, y + ry); j++) for (int i = Math.max(0, (int) (x - rx)); i <= Math.min(GW - 1, x + rx); i++) { float a = (float) Lage.weich((1 - Math.hypot((i + 0.5 - x) / rx, (j + 0.5 - y) / ry)) * 2.2); f[j * GW + i] = Math.max(f[j * GW + i], a); } }

  static final long WISCH_MS = 5 * Wetter.MIN;
  /** Liest die gemerkten Wischstellen; alles Unlesbare oder Abgelaufene fällt weg. */
  static List<float[]> punkte(String s, long jetzt) {
    List<float[]> l = new ArrayList<>(); if (s == null || s.length() > 4000) return l;
    for (String t : s.split("\\|")) try { String[] p = t.split(";"); long z = Long.parseLong(p[2]); float x = Float.parseFloat(p[0]), y = Float.parseFloat(p[1]); if (z <= jetzt && jetzt - z < WISCH_MS && x >= 0 && x <= 1 && y >= 0 && y <= 1 && l.size() < 40) l.add(new float[] {x, y}); } catch (RuntimeException e) { /* ungültig */ }
    return l;
  }
}
