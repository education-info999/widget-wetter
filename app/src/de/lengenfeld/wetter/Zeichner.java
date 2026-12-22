package de.lengenfeld.wetter;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Malt das Widget. Alle Maße in dp, die Leinwand ist passend skaliert. */
final class Zeichner {
  final Optik o;
  static final float OBEN = 68, STREIFEN = 32, UNTEN = 60;
  final int INK, SOFT;
  final Typeface LEICHT, NORMAL, FETT;

  final Wetter w;
  final float W, H, dichte;
  final double hell, deck, leiste;
  final boolean schmal, gross, flach;
  float radius = 22;           // runde Ecke des Widgets, gibt Android vor
  float ortX, ortY;            // Lage der Ortszeile
  boolean ortSichtbar = true;

  Zeichner(Wetter w, float W, float H, float dichte, Optik o) {
    this.w = w; this.W = W; this.H = H; this.dichte = dichte; this.o = o; hell = o.hell; deck = o.deck; leiste = o.leiste;
    INK = 0xFF000000 | o.textfarbe; SOFT = 0xDB000000 | o.textfarbe; LEICHT = o.schriftart(0); NORMAL = o.schriftart(1); FETT = o.schriftart(2);
    schmal = W < 200; gross = H >= 260 && !schmal; flach = H < 130;
  }

  float unten() { return schmal || flach ? 0 : gross ? UNTEN + STREIFEN + 6 : UNTEN; }
  float oben() { return schmal ? 104 : OBEN; }

  private static int mitAlpha(int f, double a) { return (f & 0xFFFFFF) | ((int) Math.round(Math.max(0, Math.min(1, a)) * 255) << 24); }
  private static int s(double a) { return mitAlpha(0, a); }
  private static int h(double a) { return mitAlpha(0xFFFFFF, a); }
  private TextPaint schrift(float gr, Typeface f, int farbe) { TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); p.setTextSize(gr * o.schrift); p.setTypeface(f); p.setColor(farbe); p.setFontFeatureSettings("tnum"); if (o.tiefe > 0) p.setShadowLayer(1 + 0.6f * o.tiefe, 0, 0.5f + 0.6f * o.tiefe, s(Math.min(0.9, 0.5 + 0.2 * o.tiefe))); return p; }
  /** Verkleinert die Schrift, falls der Text sonst breiter als der Platz wäre. */
  private static TextPaint passt(TextPaint p, String t, float b) { float m = p.measureText(t); if (m > b) p.setTextSize(p.getTextSize() * b / m); return p; }
  private int akzent() { return o.akzent == 0 ? w.akzent : o.akzent; }
  private static Paint voll(int farbe) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(farbe); return p; }
  private static Paint strich(int farbe, float b) { Paint p = voll(farbe); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(b); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); return p; }
  private void verlauf(Canvas c, float x0, float y0, float x1, float y1, RectF r, int... f) { Paint p = new Paint(); p.setShader(new LinearGradient(x0, y0, x1, y1, f, null, Shader.TileMode.CLAMP)); c.drawRect(r, p); }
  Bitmap leer(float b, float ho, float faktor) { return Bitmap.createBitmap(Math.max(1, Math.round(b * dichte * faktor)), Math.max(1, Math.round(ho * dichte * faktor)), Bitmap.Config.ARGB_8888); }

  // ---------- Hintergrund: Foto, Licht, Wetter, Leisten, Kopfzeile ----------
  Bitmap hintergrund(Bitmap foto) {
    Bitmap b = leer(W, H, 1);
    Canvas c = new Canvas(b);
    c.scale(b.getWidth() / W, b.getHeight() / H);
    RectF alles = new RectF(0, 0, W, H);
    Paint fp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    fp.setAlpha((int) Math.round(255 * deck));
    double licht = w.tageslicht();
    fp.setColorFilter(new android.graphics.ColorMatrixColorFilter(nachtFilter(licht, o)));
    if (foto != null) {
      float z = Math.max(W / foto.getWidth(), H / foto.getHeight()), bw = W / z, bh = H / z, x = (foto.getWidth() - bw) / 2, y = (foto.getHeight() - bh) * o.ausschnitt;
      c.drawBitmap(foto, new Rect(Math.round(x), Math.round(y), Math.round(x + bw), Math.round(y + bh)), alles, fp);
      if (o.fenster && w.ort.daheim && w.ort.fest.isEmpty() && licht < 0.75) fenster(c, 1 - licht / 0.75, z, x, y, foto.getWidth() / 1672f);
    } else {
      int[] f = licht < 0.3 ? new int[] {0xFF2A4478, 0xFF24365C, 0xFF0C1322} : w.c <= 1 ? new int[] {0xFF3F86C9, 0xFFA9D2EE, 0xFF5D7F8E} : w.c == 2 ? new int[] {0xFF5789B5, 0xFFB7CFE0, 0xFF5F7885} : new int[] {0xFF5D6B79, 0xFF9DABB7, 0xFF4D5A64};
      fp.setShader(new LinearGradient(0, 0, 0, H, f, new float[] {0, 0.65f, 1}, Shader.TileMode.CLAMP));
      c.drawRect(alles, fp);
    }
    if (hell < 1) c.drawColor(s(1 - hell)); else if (hell > 1) c.drawColor(h((hell - 1) * 0.45));
    double gold = o.licht ? w.gold() : 0, blau = o.licht ? w.blau() : 0; float r = Math.min(1, o.rand);
    if (w.frost > 0) c.drawColor(mitAlpha(0xAFD7FF, (0.03 + w.frost * 0.08) * licht * r)); else if (w.hitze > 0 && !w.nacht) c.drawColor(mitAlpha(0xFFA046, (0.05 + w.hitze * 0.1) * r));
    if (gold > 0.02) { verlauf(c, 0, 0, 0, H, alles, mitAlpha(0xFFA94D, 0.26 * gold), mitAlpha(0xFFA94D, 0.12 * gold), mitAlpha(0xFFA94D, 0.05 * gold)); verlauf(c, 0, 0, W * 0.6f, 0, alles, mitAlpha(0xFF8A3D, 0.16 * gold), mitAlpha(0xFF8A3D, 0)); }
    if (blau > 0.02) verlauf(c, 0, 0, 0, H, alles, mitAlpha(0x2E4C9A, 0.3 * blau), mitAlpha(0x2E4C9A, 0.16 * blau));
    // Das Foto liegt vertieft im Rahmen: Schatten ringsum, oben links am kräftigsten, weil das Licht von dort kommt
    double v = o.tiefe;
    if (v > 0) { verlauf(c, 0, 0, 26, 0, alles, s(0.42 * v), s(0.12 * v), s(0)); verlauf(c, 0, 0, 0, 26, alles, s(0.42 * v), s(0.12 * v), s(0)); verlauf(c, W, 0, W - 34, 0, alles, s(0.38 * v), s(0.1 * v), s(0)); verlauf(c, 0, H, 0, H - 30, alles, s(0.42 * v), s(0.12 * v), s(0)); }
    if (w.c > 3 && w.c <= 48 && o.nebel > 0) verlauf(c, 0, 0, 0, H, alles, nebel(0.08), nebel(0.42), nebel(0.3), nebel(0.12));
    stimmung(c);
    leiste(c, 0, oben() - 6, true);
    if (unten() > 0) leiste(c, H - unten() + 6, H, false);
    if (o.rand > 0) wetterRand(c, b);
    if (o.bogen) bogen(c);
    kopf(c);
    if (gross) { c.save(); c.translate(0, H - unten() + 10); tage(c); c.restore(); }
    // gewölbter Rand ohne Linien: innen weich auslaufendes Licht oben links, Schatten unten rechts
    if (v > 0) {
      Paint k = strich(-1, (float) (3 + 2 * v)); k.setMaskFilter(new BlurMaskFilter((float) (1.8 + 1.4 * v), BlurMaskFilter.Blur.NORMAL)); double hl = (0.22 + 0.28 * licht) * v;
      k.setShader(new LinearGradient(0, 0, W, H, new int[] {h(hl), h(0.05 * v), s(0.2 * v), s(0.6 * v)}, new float[] {0, 0.4f, 0.6f, 1}, Shader.TileMode.CLAMP));
      c.drawRoundRect(new RectF(0, 0, W, H), radius, radius, k);
    }
    return b;
  }

  /** Nachts deutlich dunkler, bläulich und blasser, damit auch im Dorf Nacht ist. */
  private static android.graphics.ColorMatrix nachtFilter(double licht, Optik o) {
    float n = (float) (1 - licht) * o.nacht;
    android.graphics.ColorMatrix m = new android.graphics.ColorMatrix(), f = new android.graphics.ColorMatrix();
    m.setSaturation(o.farbe * (1 - 0.5f * Math.min(1, n))); f.setScale(1 - 0.8f * n, 1 - 0.75f * n, 1 - 0.6f * n, 1); m.postConcat(f); return m;
  }
  private int nebel(double a) { double l = 0.35 + 0.65 * w.tageslicht(); return mitAlpha(0xDCE3EA, a * l * o.nebel); }

  /** Fenster der Häuser auf den Dorffotos (alle fünf Fotos haben denselben Blickwinkel, 1672 x 940), abends erleuchtet. */
  private static final int[] FENSTER = {928, 378, 950, 385, 980, 395, 1005, 402, 1040, 395, 1063, 390, 935, 396, 995, 415, 1045, 415, 1092, 348, 1110, 353, 1130, 357, 1180, 367, 1215, 350, 1252, 388, 1270, 393, 1292, 399, 1255, 405, 1295, 415, 958, 515, 977, 521, 1015, 530, 1040, 535, 1070, 530, 967, 484, 1010, 498, 1035, 507, 1320, 522, 1350, 513, 1390, 492, 1415, 485, 1465, 468, 1598, 458, 1620, 465, 1648, 468, 715, 462, 750, 455};
  private void fenster(Canvas c, double st, float v, float x, float y, float f) {
    long uhr = w.stunde(w.now); boolean spaet = uhr >= 23 || uhr < 5;   // tief in der Nacht brennt nur noch in wenigen Häusern Licht
    for (int i = 0; i < FENSTER.length; i += 2) {
      int z = (i * 37 + 11) % 10; if (z >= (spaet ? 2 : 7)) continue;
      float px = (FENSTER[i] * f - x) * v, py = (FENSTER[i + 1] * f - y) * v, g = Math.max(0.55f, 2.6f * f * v);
      if (px < 0 || px > W || py < 0 || py > H) continue;
      Paint s = new Paint(Paint.ANTI_ALIAS_FLAG); s.setShader(new RadialGradient(px, py, g * 7, mitAlpha(0xFFB24A, 0.42 * st), mitAlpha(0xFFB24A, 0), Shader.TileMode.CLAMP)); c.drawCircle(px, py, g * 7, s);
      c.drawRect(px - g, py - g * 1.2f, px + g, py + g * 1.2f, voll(mitAlpha(z % 3 == 0 ? 0xFFE9B0 : 0xFFD27A, 0.95 * st)));
    }
  }

  private void schatten(Canvas c, RectF r, float ecke, float weich, float tief) {
    if (o.tiefe == 0) return; weich *= 0.6f + 0.4f * o.tiefe; tief *= o.tiefe;
    c.save(); Path a = new Path(); a.addRoundRect(r, ecke, ecke, Path.Direction.CW); c.clipOutPath(a);   // nur außerhalb, das Glas selbst bleibt klar
    Paint p = voll(s(Math.min(0.9, 0.55 + 0.2 * o.tiefe))); p.setMaskFilter(new BlurMaskFilter(weich, BlurMaskFilter.Blur.NORMAL)); RectF q = new RectF(r); q.offset(tief * 0.5f, tief); c.drawRoundRect(q, ecke, ecke, p); c.restore();
  }
  /** Glasleiste über die ganze Breite, ohne Rahmen: sie wirft einen weichen Schatten auf das Foto und ist oben etwas heller. */
  private void leiste(Canvas c, float y0, float y1, boolean oben) {
    float t = 6 + 7 * o.tiefe; double v = o.tiefe, a = Math.min(1, leiste * 2);
    if (oben) verlauf(c, 0, y1, 0, y1 + t, new RectF(0, y1, W, y1 + t), s(0.5 * v * a), s(0.16 * v * a), s(0)); else verlauf(c, 0, y0, 0, y0 - t * 0.6f, new RectF(0, y0 - t * 0.6f, W, y0), s(0.3 * v * a), s(0.08 * v * a), s(0));
    c.drawRect(0, y0, W, y1, voll(mitAlpha(0x0A1018, Math.min(0.9, leiste + (1 - deck) * 0.5 + Math.max(0, hell - 1)))));
    verlauf(c, 0, y0, 0, y1, new RectF(0, y0, W, y1), h((oben ? 0.05 : 0.13) * v * a), h(0.03 * v * a), s(0.1 * v * a));
  }

  // ---------- Rand passend zum Wetter ----------
  private static float wuerfel(int x, int y) { int n = x * 374761393 + y * 668265263; n = (n ^ (n >>> 13)) * 1274126177; return ((n ^ (n >>> 16)) & 0xFFFF) / 65535f; }
  private static float rausch(float x, float y) {
    int i = (int) Math.floor(x), j = (int) Math.floor(y); float f = x - i, g = y - j; f = f * f * (3 - 2 * f); g = g * g * (3 - 2 * g);
    float a = wuerfel(i, j), b = wuerfel(i + 1, j), k = wuerfel(i, j + 1), l = wuerfel(i + 1, j + 1); return a + (b - a) * f + (k - a) * g + (a - b - k + l) * f * g;
  }
  private static float wolkig(float x, float y) { return 0.55f * rausch(x, y) + 0.28f * rausch(x * 2.1f + 7, y * 2.1f) + 0.17f * rausch(x * 4.3f, y * 4.3f + 3); }
  /** Abstand zur runden Kante in dp. */
  private float randAbstand(float x, float y) {
    float dx = Math.min(x, W - x), dy = Math.min(y, H - y);
    return dx < radius && dy < radius ? radius - (float) Math.hypot(radius - dx, radius - dy) : Math.min(dx, dy);
  }

  private void wetterRand(Canvas c, Bitmap b) {
    double eis = w.eis(o.frostAb), hz = w.hitze(o.hitzeAb), tag = w.tageslicht(), r = o.rand; float br = o.breite;
    if (hz > 0) { flirren(b, hz * r); glimmen(c, 0xFF9A3C, 0.34 * hz * r, 26 * br); }
    else if (eis == 0) {
      if (w.c >= 95) glimmen(c, 0x7A5CE0, 0.24 * r, 22 * br);
      else if (Wetter.nass(w.c)) glimmen(c, 0x4C8FC4, 0.2 * r, 20 * br);
      else if (w.c > 3 && w.c <= 48) glimmen(c, 0xE3EAF0, 0.3 * (0.4 + 0.6 * tag) * r, 30 * br);
      else if (w.c <= 1 && tag > 0.5) glimmen(c, 0xFFD68A, 0.2 * r, 20 * br);
    }
    if (Wetter.nass(w.c) && eis < 0.5) perlen(c);
    if (eis > 0) { reif(b, eis); double a = w.adern() * o.adern; if (a > 0) eisadern(c, Math.min(1.4, a)); }
  }
  private void glimmen(Canvas c, int f, double a, float breit) {
    Paint p = strich(mitAlpha(f, a), breit); p.setMaskFilter(new BlurMaskFilter(breit * 0.6f, BlurMaskFilter.Blur.NORMAL)); c.drawRoundRect(new RectF(0, 0, W, H), radius, radius, p);
  }
  private static float grat(float v) { return 1 - Math.abs(2 * v - 1); }
  /** Feiner Reif wie an einer kalten Scheibe: ein milchiger Hauch, aus dem hauchdünne Kristallfedern von der Kante nach innen wachsen. */
  private void reif(Bitmap b, double st) {
    int bw = b.getWidth(), bh = b.getHeight(); float dp = W / bw, breit = (float) (7 + 20 * st) * o.breite, y0 = oben() - 6, y1 = H - unten() + 6, dicht = (float) (0.42 + 0.5 * st) * o.rand, licht = (float) (0.42 + 0.58 * w.tageslicht()), R = Math.max(1, radius);
    int saum = Math.min(bw / 2, Math.round(breit * 2.1f / dp)); int[] z = new int[bw];
    for (int j = 0; j < bh; j++) {
      float y = j * dp, dy = Math.min(y, H - y); boolean kante = dy < breit * 2.1f; b.getPixels(z, 0, bw, 0, j, bw, 1);
      // neben der Schrift schmaler, im freien Bild darf der Reif weiter hinein
      float frei = Math.max(0, Math.min(1, Math.min(y - y0, y1 - y) / 14)), grenze = breit * (0.42f + 0.58f * frei);
      for (int i = 0; i < bw; i++) {
        if (!kante && i == saum && bw - saum > i) i = bw - saum;
        float x = i * dp, dx = Math.min(x, W - x), d, u;   // d: Abstand zur Kante, u: Strecke an der Kante entlang
        if (dx < R && dy < R) { d = Math.max(0, R - (float) Math.hypot(R - dx, R - dy)); u = (float) Math.atan2(R - dy, R - dx) * R; } else if (dx < dy) { d = dx; u = R - dy; } else { d = dy; u = R * 1.5708f + dx - R; }
        if (d >= grenze * 2) continue;
        u += (x > W / 2 ? 997 : 0) + (y > H / 2 ? 1999 : 0);
        float weit = grenze * 1.25f * (0.35f + 1.15f * wolkig(u * 0.09f, 3.3f) + 0.35f * (rausch(u * 0.8f, 1.7f) - 0.5f)); if (d >= weit) continue;
        float n = 1 - d / weit; n = n * n * (3 - 2 * n);
        float wx = wolkig(x * 0.16f, y * 0.16f) * 7, wy = wolkig(x * 0.16f + 31, y * 0.16f) * 2.1f;
        float f1 = grat(rausch(u * 1.15f + wx + d * 0.55f, d * 0.16f + wy)), f2 = grat(rausch(u * 1.3f - wx - d * 0.6f + 50, d * 0.2f + wy)); f1 *= f1; f2 *= f2;
        float feder = Math.max(f1 * f1, f2 * f2 * 0.85f), fein = 0.5f * rausch(x * 2.3f, y * 2.3f) + 0.5f * rausch(x * 4.1f, y * 4.1f);
        float a = Math.min(0.93f, dicht * (n * n * 0.55f + n * (0.42f * feder + 0.16f * fein)));
        int p = z[i], r = p >> 16 & 255, g = p >> 8 & 255, l = p & 255;
        r += (int) ((226 * licht - r) * a); g += (int) ((239 * licht - g) * a); l += (int) ((252 * Math.min(1, licht * 1.1f) - l) * a);
        z[i] = p & 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(l);
      }
      b.setPixels(z, 0, bw, 0, j, bw, 1);
    }
  }
  private static int clamp(int v) { return v < 0 ? 0 : Math.min(v, 255); }
  /** Heiße Luft: das Bild verschwimmt zum Rand hin in Wellen. */
  private void flirren(Bitmap b, double st) {
    int bw = b.getWidth(), bh = b.getHeight(); float dp = W / bw, breit = 34 * o.breite, hub = (float) (1.2 + 2.6 * st) / dp; int[] q = new int[bw], z = new int[bw];
    int j0 = Math.max(0, Math.round((oben() + 6) / dp)), j1 = Math.min(bh, Math.round((H - unten() - 2) / dp));
    for (int j = j0; j < j1; j++) {
      b.getPixels(q, 0, bw, 0, j, bw, 1); float y = j * dp, welle = (float) (Math.sin(y * 0.9) + 0.6 * Math.sin(y * 2.1 + 1.3));
      for (int i = 0; i < bw; i++) {
        float x = i * dp, d = Math.min(x, W - x), n = d >= breit ? 0 : 1 - d / breit;
        float ort = i + hub * n * (welle + 0.8f * (rausch(x * 0.25f, y * 0.8f) * 2 - 1)); int k = Math.max(0, Math.min(bw - 2, (int) ort)); float f = Math.max(0, Math.min(1, ort - k)); int u = q[k], v = q[k + 1];
        z[i] = u & 0xFF000000 | (int) ((u >> 16 & 255) * (1 - f) + (v >> 16 & 255) * f) << 16 | (int) ((u >> 8 & 255) * (1 - f) + (v >> 8 & 255) * f) << 8 | (int) ((u & 255) * (1 - f) + (v & 255) * f);
      }
      b.setPixels(z, 0, bw, 0, j, bw, 1);
    }
  }
  /** Bei Regen: feine Wasserperlen entlang der Kante. */
  private void perlen(Canvas c) {
    Random r = new Random(77);
    for (int i = 0; i < Math.round(150 * o.rand); i++) {
      float d = (float) Math.abs(r.nextGaussian()) * 5 + 1.5f, u = r.nextFloat() * 2 * (W + H), x, y;
      if (u < W) { x = u; y = d; } else if (u < W + H) { x = W - d; y = u - W; } else if (u < 2 * W + H) { x = 2 * W + H - u; y = H - d; } else { x = d; y = 2 * (W + H) - u; }
      float g = 0.35f + r.nextFloat() * 0.9f; if (randAbstand(x, y) < 1) continue;
      c.drawCircle(x + 0.2f, y + 0.4f, g, voll(s(0.35))); c.drawCircle(x, y, g, voll(mitAlpha(0xD7E8FA, 0.3))); c.drawCircle(x - g * 0.3f, y - g * 0.35f, g * 0.35f, voll(h(0.8)));
    }
  }
  /** Ganz feine Eisadern, nur bei strengem Frost und nur im freien Bild. */
  private void eisadern(Canvas c, double st) {
    Random r = new Random(4711); float y0 = oben() + 2, y1 = H - unten() - 2;
    for (float y = y0; y < y1; y += 9 + 7 * r.nextFloat()) for (int k = 0; k < 2; k++) {
      if (r.nextFloat() > 0.35 + 0.5 * st) continue;
      float l = (float) (12 + 30 * st) * (0.5f + 0.7f * r.nextFloat()); ader(c, r, k == 0 ? 0 : W, y + r.nextFloat() * 6, (k == 0 ? 0 : Math.PI) + (r.nextFloat() - 0.5) * 0.8, l, l, 0, st);
    }
  }
  /** Aufsteigende heiße Luft, nahtlos kachelbar: weiche, wellige Lichtschlieren, am Rand am stärksten. */
  Bitmap hitzeEbene() {
    float ho = H - oben() - unten() + 6; Bitmap b = leer(W, ho, 0.5f); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / ho); double st = w.hitze(o.hitzeAb) * o.rand; Random r = new Random(21);
    for (int i = 0; i < 26; i++) {
      boolean aussen = i < 18; float x = aussen ? (i % 2 == 0 ? r.nextFloat() * 46 : W - r.nextFloat() * 46) : r.nextFloat() * W, ph = r.nextFloat() * 6.28f, hub = 2 + r.nextFloat() * 3; int wellen = 1 + r.nextInt(2);
      Path p = new Path(); for (int k = -4; k <= 44; k++) { float y = ho * k / 40, px = x + hub * (float) Math.sin(2 * Math.PI * wellen * k / 40.0 + ph) + hub * 0.4f * (float) Math.sin(2 * Math.PI * 3 * k / 40.0 + ph); if (k == -4) p.moveTo(px, y); else p.lineTo(px, y); }
      Paint q = strich(mitAlpha(0xFFF3DC, (aussen ? 0.2 : 0.08) * (0.5 + 0.5 * st)), 1.5f + r.nextFloat() * 3); q.setMaskFilter(new BlurMaskFilter(2.2f, BlurMaskFilter.Blur.NORMAL)); c.drawPath(p, q);
    }
    return b;
  }

  private void linie(Canvas c, float x, float y, float x2, float y2, float b, double a) { c.drawLine(x, y, x2, y2, strich(mitAlpha(0xF2FAFF, a), b)); }
  private float[] ader(Canvas c, Random r, float x, float y, double w0, float rest, float ganz, int tiefe, double st) {
    float[] mitte = {x, y};
    while (rest > 1.5f) {
      float l = Math.min(rest, 3 + r.nextFloat() * 6); w0 += (r.nextFloat() - 0.5) * 0.7;
      float x2 = (float) (x + Math.cos(w0) * l), y2 = (float) (y + Math.sin(w0) * l), an = rest / ganz;
      linie(c, x, y, x2, y2, (tiefe == 0 ? 0.55f : 0.35f) * (0.6f + 0.4f * an), (0.22 + 0.3 * st) * (0.25 + 0.75 * an) * (0.5 + 0.5 * w.tageslicht()));
      if (tiefe < 3 && r.nextFloat() < 0.75f) ader(c, r, x2, y2, w0 + (r.nextBoolean() ? 1 : -1) * (0.5 + 0.5 * r.nextFloat()), rest * (0.3f + 0.3f * r.nextFloat()), ganz, tiefe + 1, st);
      x = x2; y = y2; rest -= l;
      if (rest > ganz * 0.4f) { mitte[0] = x; mitte[1] = y; }
    }
    return mitte;
  }

  private void bogen(Canvas c) {
    if (w.td.rise == 0 || w.td.set <= w.td.rise) return;
    float x0 = W * 0.05f, x1 = W * 0.95f, yb = 11, cy = -1;
    double q = Math.min(1, Math.max(0, (double) (w.now - w.td.rise) / (w.td.set - w.td.rise)));
    Path p = new Path(); p.moveTo(x0, yb); p.quadTo(W / 2, cy, x1, yb);
    c.drawPath(p, strich(h(w.nacht ? 0.2 : 0.3), 1));
    if (w.nacht) return; int bf = o.akzent == 0 ? 0xFFD98A : o.akzent;
    Path l = new Path(); float x = x0, y = yb;
    for (int i = 0; i <= 30; i++) { double k = q * i / 30; x = (float) ((1 - k) * (1 - k) * x0 + 2 * (1 - k) * k * W / 2 + k * k * x1); y = (float) ((1 - k) * (1 - k) * yb + 2 * (1 - k) * k * cy + k * k * yb); if (i == 0) l.moveTo(x, y); else l.lineTo(x, y); }
    Paint g = strich(mitAlpha(bf, 0.6), 4); g.setMaskFilter(new BlurMaskFilter(4, BlurMaskFilter.Blur.NORMAL)); c.drawPath(l, g);
    c.drawPath(l, strich(mitAlpha(bf, 0.9), 1.8f));
    c.drawCircle(x, y, 5, voll(mitAlpha(bf, 0.3))); c.drawCircle(x, y, 2.6f, voll(0xFFFFF4CC));
  }

  private void kopf(Canvas c) {
    float e = schmal ? 16 : 18, gr = W < 160 ? 28 : W < 300 ? 30 : 34;
    TextPaint tp = schrift(gr, LEICHT, INK); tp.setTextSize(gr * o.temp); if (o.tiefe > 0) tp.setShadowLayer(1 + 3 * o.tiefe, 0.8f * o.tiefe, 2.4f * o.tiefe, s(Math.min(0.9, 0.55 + 0.2 * o.tiefe)));
    String te = Wetter.grad(w.t);
    float tb = tp.measureText(te);
    List<Wetter.Hinweis> hs = w.hinweise(o);
    if (schmal) {
      c.drawText(te, e, 48, tp);
      c.drawText(kuerze(Wetter.wort(w.c), schrift(13, FETT, INK), W - 2 * e), e, 68, schrift(13, FETT, INK));
      ortX = e; ortY = 76;
      if (!hs.isEmpty()) { chip(c, hs.get(0), e, 73, W - 2 * e); ortSichtbar = false; }
      return;
    }
    c.drawText(te, e, 50, tp);
    float x = e + tb + 10, rechts = W - 48;
    // Aktualisieren
    float nx = W - 28, ny = 38;
    Path pf = new Path(); pf.addArc(new RectF(nx - 7, ny - 7, nx + 7, ny + 7), 10, 310); c.drawPath(pf, strich(0xE6FFFFFF, 1.8f));
    Path sp = new Path(); sp.moveTo(nx + 6.6f, ny - 9); sp.lineTo(nx + 6.6f, ny - 3.8f); sp.lineTo(nx + 1.4f, ny - 3.8f); c.drawPath(sp, strich(0xE6FFFFFF, 1.8f));
    TextPaint wp = schrift(W >= 300 ? 14 : 13, FETT, INK);
    String wo = kuerze(Wetter.wort(w.c), wp, rechts - x);
    c.drawText(wo, x, 35, wp);
    float cx = x + wp.measureText(wo) + 8; int n = 0;
    for (Wetter.Hinweis i : hs) { float cb = chipBreite(i); if (cx + cb > rechts) break; chip(c, i, cx, 22, cb); cx += cb + 6; n++; }
    ortX = x; ortY = 43;
    if (n == 0 && !hs.isEmpty()) { chip(c, hs.get(0), x, 41, rechts - x); ortSichtbar = false; }
  }
  private static String kuerze(String t, TextPaint p, float b) { return TextUtils.ellipsize(t, p, b, TextUtils.TruncateAt.END).toString(); }
  private float chipBreite(Wetter.Hinweis i) { return schrift(12, FETT, INK).measureText(i.t) + 27; }
  private void chip(Canvas c, Wetter.Hinweis i, float x, float y, float max) {
    TextPaint p = schrift(12, FETT, INK); float b = Math.min(max, chipBreite(i)); passt(p, i.t, Math.max(1, Math.max(b - 27, p.measureText(i.t) * 0.85f))); RectF r = new RectF(x, y, x + b, y + 18);
    Paint f = voll(-1); schatten(c, r, 9, 3, 1.6f); f.setShader(new LinearGradient(0, y, 0, y + 18, h(0.34), h(0.08), Shader.TileMode.CLAMP));
    c.drawRoundRect(r, 9, 9, f); r.inset(0.5f, 0.5f); c.drawRoundRect(r, 9, 9, strich(h(0.26), 1));
    c.drawCircle(x + 11, y + 9, 3, voll(i.farbe)); c.drawText(kuerze(i.t, p, b - 27), x + 19, y + 13.3f, p);
  }

  // ---------- untere Ansichten ----------
  /** Die wechselnden Seiten der unteren Leiste, jede als eigenes Bild mit Punkten. */
  List<Bitmap> seiten() {
    List<Runnable1> l = new ArrayList<>();
    if (!gross && o.tage) l.add(this::tage);
    if (o.bericht) l.add(this::bericht);
    if (o.sonne) l.add(this::sonne);
    if (o.stunden) l.add(this::stunden);
    if (o.tipps && !w.tipps().isEmpty()) l.add(this::tippsSeite);
    if (l.isEmpty() && !gross) l.add(this::tage);   // ganz leer bleibt die Leiste nie
    List<Bitmap> aus = new ArrayList<>();
    for (int i = 0; i < l.size(); i++) {
      Bitmap b = leer(W, 52, 1); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / 52f);
      c.save(); c.translate(0, 3); l.get(i).malen(c); c.restore();
      float x = W / 2 - (l.size() - 1) * 4.5f;
      if (l.size() > 1) for (int k = 0; k < l.size(); k++) c.drawCircle(x + k * 9, 42, 2, voll(h(k == i ? 0.95 : 0.35)));
      aus.add(b);
    }
    return aus;
  }
  interface Runnable1 { void malen(Canvas c); }

  private void mitte(Canvas c, String t, float x, float y, TextPaint p) { c.drawText(t, x - p.measureText(t) / 2, y, p); }

  private void tage(Canvas c) {
    int n = W >= 300 ? 7 : 5; float e = 12, b = (W - 2 * e) / n;
    for (int k = 0; k < n; k++) {
      Wetter.Tag d = w.tag(k - 1); if (d == null) continue;
      float x = e + b * k, m = x + b / 2; boolean heute = k == 1;
      if (heute) {
        RectF r = new RectF(x + 1, 0, x + b - 1, STREIFEN); Paint f = voll(-1); schatten(c, r, 8, 3.5f, 2); f.setShader(new LinearGradient(0, 0, 0, STREIFEN, mitAlpha(akzent(), 0.46), mitAlpha(akzent(), 0.14), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 8, 8, f); r.inset(0.5f, 0.5f); c.drawRoundRect(r, 8, 8, strich(mitAlpha(akzent(), 0.6), 1));
      }
      TextPaint kp = schrift(11, heute ? FETT : NORMAL, heute ? INK : SOFT); String t = Wetter.wtag(d.day); passt(kp, t, b - 24); float tb = kp.measureText(t);
      Double po = w.pollen.get(d.day); boolean pp = o.pollen && po != null && po >= 1; float br = tb + 3 + 13 + (pp ? 7 : 0), x0 = m - br / 2;
      c.drawText(t, x0, 13, kp); symbol(c, d.c, false, x0 + tb + 3, 3, 13);
      if (pp) c.drawCircle(x0 + tb + 21, 9, 2, voll(po < 10 ? 0xFF7BD88F : po < 50 ? 0xFFFFD166 : 0xFFFF6B6B));
      String hl = Wetter.grad(d.hi) + " " + Wetter.grad(d.lo); mitte(c, hl, m, 27, passt(schrift(b < 46 ? 10 : 11, FETT, k == 0 ? SOFT : INK), hl, b - 6));
    }
  }
  private void bericht(Canvas c) {
    TextPaint a = schrift(12, NORMAL, INK), b = schrift(12, FETT, INK); String l = w.berichtLang();
    c.drawText(a.measureText(l) <= W - 40 ? l : kuerze(w.berichtKurz(), a, W - 40), 20, 13, a); c.drawText(w.boden(), 20, 28, passt(b, w.boden(), W - 40));
  }
  private void sonne(Canvas c) {
    Wetter.Tag d = w.td, v = w.tag(-1); double diff = v == null ? 0 : d.dl - v.dl; String vz = diff >= 0 ? "+" : "\u2212";
    List<String[]> l = new ArrayList<>();
    if (d.rise > 0) l.add(new String[] {"Sonne", w.hm(d.rise) + "–" + w.hm(d.set)});
    if (d.dl > 0) l.add(new String[] {"Tag " + vz + (Math.abs(diff) < 60 ? Math.round(Math.abs(diff)) + " s" : Math.round(Math.abs(diff) / 60) + " min"), (int) (d.dl / 3600) + " h " + String.format("%02d", (int) (d.dl % 3600 / 60))});
    l.add(new String[] {"UV", String.valueOf(Math.round(d.uv))});
    l.add(new String[] {"Wind", Math.round(w.wind) + " km/h" + (Double.isNaN(w.richtung) ? "" : " " + Wetter.RICHT[(int) Math.round(w.richtung / 45) % 8])});
    if (W >= 330) l.add(new String[] {"Regen 48 h", Wetter.mm(w.regen(48))});
    TextPaint a = schrift(11, NORMAL, SOFT), b = schrift(12, FETT, INK); float summe = 0; float[] br = new float[l.size()];
    for (int i = 0; i < l.size(); i++) summe += br[i] = Math.max(a.measureText(l.get(i)[0]), b.measureText(l.get(i)[1]));
    float eng = Math.min(1, (W - 40 - 8 * (l.size() - 1)) / summe); if (eng < 1) { a.setTextSize(a.getTextSize() * eng); b.setTextSize(b.getTextSize() * eng); summe = 0; for (int i = 0; i < br.length; i++) summe += br[i] *= eng; }
    float luecke = (W - 40 - summe) / Math.max(1, l.size() - 1), x = 20;
    for (int i = 0; i < l.size(); i++) { c.drawText(l.get(i)[0], x, 12, a); c.drawText(l.get(i)[1], x, 27, b); x += br[i] + luecke; }
  }
  private void stunden(Canvas c) {
    int n = W >= 300 ? 7 : 5; float b = (W - 24) / n; int i = 0, k = 0;
    for (Wetter.Stunde s : w.stunden) {
      if (s.at <= w.now - Wetter.HR) continue;
      if (i++ % 2 != 0) continue;
      if (k >= n) break;
      float m = 12 + b * k + b / 2; boolean j = k == 0;
      TextPaint kp = schrift(11, j ? FETT : NORMAL, j ? INK : SOFT); String t = j ? "jetzt" : String.format("%02d", w.stunde(s.at)); passt(kp, t, b - 18); float tb = kp.measureText(t), x0 = m - (tb + 16) / 2;
      c.drawText(t, x0, 13, kp); symbol(c, j ? w.c : s.c, j ? w.nacht : w.nachtUm(s.at), x0 + tb + 3, 3, 13);
      mitte(c, Wetter.grad(j ? w.t : s.t), m, 27, schrift(11, FETT, INK));
      if (s.pp >= 10) { float l = (float) (b * 0.8 * s.pp / 100); c.drawRoundRect(new RectF(m - l / 2, 31, m + l / 2, 33), 1, 1, voll(0xD95CC8FF)); }
      k++;
    }
  }
  private void tippsSeite(Canvas c) { List<String> t = w.tipps(); TextPaint p = schrift(12, FETT, INK); if (t.size() == 1) c.drawText(kuerze(t.get(0), p, W - 40), 20, 20, p); else for (int i = 0; i < 2; i++) c.drawText(kuerze(t.get(i), p, W - 40), 20, 13 + 15 * i, p); }

  // ---------- Wettersymbole ----------
  static void wolke(Canvas c, float x, float y, float g, int f) { Paint p = voll(f); p.setShader(new LinearGradient(0, y + g * 0.2f, 0, y + g * 0.85f, 0xFFFFFFFF, 0xFFC3D0DE, Shader.TileMode.CLAMP)); p.setShadowLayer(1.6f, 0, 1.1f, 0x90000000); Path a = new Path(); a.addCircle(x + g * 0.3f, y + g * 0.62f, g * 0.2f, Path.Direction.CW); a.addCircle(x + g * 0.52f, y + g * 0.46f, g * 0.27f, Path.Direction.CW); a.addCircle(x + g * 0.74f, y + g * 0.64f, g * 0.18f, Path.Direction.CW); a.addRoundRect(new RectF(x + g * 0.12f, y + g * 0.56f, x + g * 0.92f, y + g * 0.82f), g * 0.13f, g * 0.13f, Path.Direction.CW); c.drawPath(a, p); }
  static void sonne(Canvas c, float x, float y, float r) { Paint k = voll(0xFFFFD36B); k.setShader(new RadialGradient(x - r * 0.35f, y - r * 0.4f, r * 1.5f, 0xFFFFF0B8, 0xFFFFB93E, Shader.TileMode.CLAMP)); k.setShadowLayer(1.6f, 0, 1, 0x80000000); c.drawCircle(x, y, r, k); Paint p = strich(0xFFFFD36B, r * 0.32f); for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; c.drawLine((float) (x + Math.cos(a) * r * 1.5), (float) (y + Math.sin(a) * r * 1.5), (float) (x + Math.cos(a) * r * 1.95), (float) (y + Math.sin(a) * r * 1.95), p); } }
  static void mondSichel(Canvas c, float x, float y, float r) { Path a = new Path(), b = new Path(); a.addCircle(x, y, r, Path.Direction.CW); b.addCircle(x + r * 0.55f, y - r * 0.4f, r * 0.85f, Path.Direction.CW); a.op(b, Path.Op.DIFFERENCE); c.drawPath(a, voll(0xFFFFD36B)); }
  static void symbol(Canvas c, int code, boolean nacht, float x, float y, float g) {
    if (code <= 1) { if (nacht) mondSichel(c, x + g / 2, y + g / 2, g * 0.42f); else sonne(c, x + g / 2, y + g / 2, g * 0.24f); return; }
    if (code == 2) { if (nacht) mondSichel(c, x + g * 0.72f, y + g * 0.3f, g * 0.26f); else sonne(c, x + g * 0.68f, y + g * 0.32f, g * 0.17f); wolke(c, x - g * 0.05f, y + g * 0.16f, g * 0.92f, 0xFFEEF3F8); return; }
    if (code == 3) { wolke(c, x, y, g, 0xFFEEF3F8); return; }
    wolke(c, x, y - g * 0.16f, g, 0xFFEEF3F8);
    if (code <= 48) { Paint p = strich(0xFFEEF3F8, g * 0.08f); c.drawLine(x + g * 0.2f, y + g * 0.8f, x + g * 0.7f, y + g * 0.8f, p); c.drawLine(x + g * 0.32f, y + g * 0.95f, x + g * 0.85f, y + g * 0.95f, p); return; }
    if (code >= 95) { Path b = new Path(); b.moveTo(x + g * 0.56f, y + g * 0.6f); b.lineTo(x + g * 0.38f, y + g * 0.82f); b.lineTo(x + g * 0.5f, y + g * 0.82f); b.lineTo(x + g * 0.44f, y + g); b.lineTo(x + g * 0.66f, y + g * 0.74f); b.lineTo(x + g * 0.53f, y + g * 0.74f); b.close(); c.drawPath(b, voll(0xFFFFD36B)); return; }
    boolean s = Wetter.schnee(code);
    for (int i = 0; i < 3; i++) { float px = x + g * (0.3f + 0.21f * i); if (s) c.drawCircle(px, y + g * (i == 1 ? 0.95f : 0.8f), g * 0.055f, voll(0xFFEEF3F8)); else c.drawLine(px, y + g * 0.76f, px - g * 0.05f, y + g * 0.94f, strich(0xFF7FD3FF, g * 0.08f)); }
  }

  // ---------- stehende Effekte ----------
  private void stimmung(Canvas c) {
    Random r = new Random(w.now / (15 * Wetter.MIN)); float y0 = oben(), y1 = Math.max(y0 + 10, H - unten()); int m = w.monat(); boolean trocken = !Wetter.nass(w.c) && !Wetter.schnee(w.c), klima = w.ort.daheim || (w.ort.lat > 42 && w.ort.lat < 58);
    if (o.sterne && w.tageslicht() < 0.35 && w.c <= 2) {
      double blass = 1 - 0.7 * w.blau();
      for (int i = 0; i < 34; i++) c.drawCircle(6 + r.nextFloat() * (W - 12), H * (0.012f + 0.1f * r.nextFloat()), 0.4f + r.nextFloat() * 0.6f, voll(h((0.35 + 0.5 * r.nextDouble()) * blass)));
      mond(c, W * 0.72f, Math.max(9, H * 0.075f), 6);   // oben am Himmel, nicht über den Häusern
    }
    if (!w.nacht && w.c <= 1) { Paint p = new Paint(); p.setShader(new RadialGradient(W * 0.08f, H * 0.04f, W * 0.42f, mitAlpha(0xFFD68C, 0.22 + 0.1 * w.gold()), mitAlpha(0xFFD68C, 0), Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, p); }
    if (Wetter.nass(w.c)) for (int i = 0; i < Math.round(12 * o.effekte); i++) { float x = 8 + r.nextFloat() * (W - 16), y = y0 + 5 + r.nextFloat() * (y1 - y0 - 10), g = 1.8f + r.nextFloat() * 2.4f; c.drawCircle(x, y, g, voll(0x33D7E8FA)); c.drawCircle(x, y, g, strich(h(0.5), 0.8f)); c.drawCircle(x - g * 0.35f, y - g * 0.35f, g * 0.28f, voll(h(0.75))); }
    if (w.wind >= 20) { Paint p = strich(h(0.3), 1); for (int i = 0; i < Math.min(14, (w.wind - 14) / 2) * o.effekte; i++) { float x = 8 + r.nextFloat() * (W - 88), y = y0 + 4 + r.nextFloat() * (y1 - y0 - 8), l = 30 + r.nextFloat() * 40; Path q = new Path(); q.moveTo(x, y); q.quadTo(x + l / 2, y - 3, x + l, y); c.drawPath(q, p); } }
    if (klima && trocken && !w.nacht && (m == 4 || m == 5)) for (int i = 0; i < 18 * o.effekte; i++) oval(c, r, y0, y1, i % 2 == 0 ? 0xD9FFFFFF : 0xD9FFD6E4, 4, 2.4f);
    if (klima && trocken && (m == 10 || m == 11) && w.wind >= 12) for (int i = 0; i < 12 * o.effekte; i++) oval(c, r, y0, y1, new int[] {0xD9E88C28, 0xD9C85A1E, 0xD9F0BE3C}[i % 3], 5, 3);
    if (trocken && !w.nacht && w.pollenHeute >= 10) for (int i = 0; i < (w.pollenHeute >= 50 ? 48 : 28) * o.effekte; i++) c.drawCircle(6 + r.nextFloat() * (W - 12), y0 + r.nextFloat() * (y1 - y0), 0.7f + r.nextFloat() * 0.6f, voll(0xCCFFEC8C));
  }
  private void oval(Canvas c, Random r, float y0, float y1, int f, float b, float ho) { float x = 8 + r.nextFloat() * (W - 16), y = y0 + 3 + r.nextFloat() * (y1 - y0 - 6); c.save(); c.rotate(r.nextInt(180), x, y); c.drawOval(new RectF(x, y, x + b, y + ho), voll(f)); c.restore(); }
  private void mond(Canvas c, float x, float y, float r) {
    double m = w.mond(), lit = Math.abs(m); if (lit < 0.03) return;
    c.drawCircle(x, y, r, voll(0x8C0B1222));
    Path p = new Path(); float k = (float) (r * (1 - 2 * lit)); boolean zu = m > 0; float v = zu ? 1 : -1;
    for (int i = 0; i <= 24; i++) { double a = -Math.PI / 2 + Math.PI * i / 24; float px = x + v * (float) (Math.cos(a) * r), py = y + (float) (Math.sin(a) * r); if (i == 0) p.moveTo(px, py); else p.lineTo(px, py); }
    for (int i = 24; i >= 0; i--) { double a = -Math.PI / 2 + Math.PI * i / 24; p.lineTo(x + v * (float) (Math.cos(a) * k), y + (float) (Math.sin(a) * r)); }
    p.close(); c.drawPath(p, voll(0xFFF3EFDD));
  }

  // ---------- bewegte Ebenen: nahtlos kachelbar, laufen im Widget als Schleife von oben nach unten ----------
  Bitmap regenEbene(boolean nah) {
    float ho = H - oben() - unten() + 6; Bitmap b = leer(W, ho, 0.75f); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / ho);
    boolean stark = w.prec >= 1 || (w.c >= 63 && w.c <= 67) || w.c >= 81; Random r = new Random(nah ? 5 : 3); float sl = (float) (0.08 + w.wind / 160);
    int n = Math.round((nah ? stark ? 18 : 11 : stark ? 80 : 52) * W / 374 * Math.max(1, ho / 80) * o.effekte);
    Paint weich = strich(0x24DCEBFF, 4), p = strich(nah ? 0x9EEEF6FF : 0x55DCEBFF, nah ? 1.4f : 0.7f);
    if (Wetter.hagel(w.c)) { for (int i = 0; i < n; i++) { float x = r.nextFloat() * W, y = r.nextFloat() * ho, g = nah ? 2.2f : 1.2f; for (int k = -1; k <= 1; k++) c.drawCircle(x, y + k * ho, g, voll(h(nah ? 0.9 : 0.6))); } return b; }
    for (int i = 0; i < n; i++) { float l = Math.min(ho * 0.7f, nah ? 20 + r.nextFloat() * (stark ? 18 : 10) : 7 + r.nextFloat() * 6), x = r.nextFloat() * (W + 20), y = r.nextFloat() * ho; for (int k = -1; k <= 1; k++) { float yy = y + k * ho; if (nah) c.drawLine(x, yy, x - l * sl, yy + l, weich); c.drawLine(x, yy, x - l * sl, yy + l, p); } }
    return b;
  }
  Bitmap schneeEbene(boolean nah) {
    float ho = H - oben() - unten() + 6; Bitmap b = leer(W, ho, 0.75f); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / ho); Random r = new Random(nah ? 11 : 9);
    int n = Math.round((nah ? 18 : 60) * W / 374 * Math.max(1, ho / 80) * o.effekte);
    for (int i = 0; i < n; i++) { float x = 4 + r.nextFloat() * (W - 8), y = r.nextFloat() * ho; boolean dick = nah && i % 4 == 0; float g = nah ? dick ? 3.2f + r.nextFloat() * 1.4f : 1.4f + r.nextFloat() : 0.5f + r.nextFloat() * 0.7f; for (int k = -1; k <= 1; k++) { float yy = y + k * ho; if (dick) { c.drawCircle(x, yy, g * 2, voll(h(0.12))); c.drawCircle(x, yy, g * 1.4f, voll(h(0.25))); } c.drawCircle(x, yy, g, voll(h(nah ? 0.88 : 0.55))); } }
    return b;
  }
}
