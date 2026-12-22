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

/** Malt Schrift, Symbole und alles, was vorn auf der Scheibe liegt. Alle Maße in dp, die Leinwand ist passend skaliert. */
final class Zeichner {
  final Optik o;
  static final float OBEN = 68, STREIFEN = 32, UNTEN = 60;
  final int INK, SOFT;
  final Typeface LEICHT, NORMAL, FETT;

  final Wetter w;
  final float W, H, dichte;
  final boolean schmal, gross, flach;
  float radius = 22;           // runde Ecke des Widgets, gibt Android vor
  float ortX, ortY;            // Lage der Ortszeile
  boolean ortSichtbar = true;

  Zeichner(Wetter w, float W, float H, float dichte, Optik o) {
    this.w = w; this.W = W; this.H = H; this.dichte = dichte; this.o = o;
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

  // ---------- vordere Ebene: Schnee am Rand, Eiszapfen, Reif, Schimmer, Kopfzeile, Glaskante ----------
  Bitmap vorn(Lage k) {
    Bitmap b = leer(W, H, 1); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / H); double hell = 0.42 + 0.58 * k.tag;
    if (k.schneekante > 0.01) schneerand(c, k.schneekante, 0.3 + 0.7 * k.tag);
    if (k.zapfen > 0.05) zapfen(c, k.zapfen, hell);
    if (k.reif > 0 && o.rand > 0) { reif(b, k.reif, hell); double a = k.adern * o.adern; if (a > 0.02) eisadern(c, Math.min(1.4, a)); }
    else if (o.rand > 0 && o.effekte > 0) {
      if (k.hitze > 0.05) glimmen(c, 0xFF9236, 0.34 * k.hitze * o.rand); else if (k.regen > 0.1 || k.gewitter > 0.3) glimmen(c, 0x4C8FC4, 0.22 * o.rand); else if (k.nebel > 0.5) glimmen(c, 0xE3EAF0, 0.24 * hell * o.rand); else if (k.sonne > 0.6) glimmen(c, 0xFFD68A, 0.17 * o.rand);
    }
    if (o.bogen) bogen(c);
    kopf(c);
    if (gross) { c.save(); c.translate(0, H - unten() + 10); tage(c); c.restore(); }
    // Glaskante ohne Linien: weiches Licht oben links, Schatten unten rechts
    double v = o.tiefe; if (v > 0) {
      Paint q = strich(-1, (float) (3 + 2 * v)); q.setMaskFilter(new BlurMaskFilter((float) (1.8 + 1.4 * v), BlurMaskFilter.Blur.NORMAL)); double hl = (0.2 + 0.26 * k.tag) * v;
      q.setShader(new LinearGradient(0, 0, W, H, new int[] {h(hl), h(0.05 * v), s(0.2 * v), s(0.55 * v)}, new float[] {0, 0.4f, 0.6f, 1}, Shader.TileMode.CLAMP)); c.drawRoundRect(new RectF(0, 0, W, H), radius, radius, q);
    }
    return b;
  }

  /** Schnee sammelt sich ganz unten am Rand des Widgets, in den Ecken verweht er etwas höher; je länger es schneit, desto mehr. */
  private void schneerand(Canvas c, double st, double hell) {
    float ho = (float) ((w.vor != null ? 8.5 : 3.5 + Math.min(5.5, w.schneeStunden() * 1.1)) * Math.min(1.6, st)); int f = (int) (112 + 132 * hell); Path p = new Path(); p.moveTo(0, H + 2); float top = 0;
    for (int i = 0; i <= 120; i++) { float x = W * i / 120, e = Math.min(x, W - x) / W, y = ho * (0.3f + 0.75f * wolkig(x * 0.03f, 4.2f) + 0.1f * rausch(x * 0.25f, 1) + 1.5f * (float) Math.exp(-e * 17)); top = Math.max(top, y); p.lineTo(x, H - y); } p.lineTo(W, H + 2); p.close();
    int oben = 0xFF000000 | f << 16 | f << 8 | Math.min(255, f + 5); Paint g = voll(mitAlpha(oben, 0.75)); g.setMaskFilter(new BlurMaskFilter(4.5f, BlurMaskFilter.Blur.NORMAL)); c.drawPath(p, g);
    Paint q = voll(-1); q.setShader(new LinearGradient(0, H - top, 0, H, oben, 0xFF000000 | (int) (f * 0.84) << 16 | (int) (f * 0.9) << 8 | (int) (f * 0.98), Shader.TileMode.CLAMP)); c.drawPath(p, q);
  }
  /** Eiszapfen hängen vom oberen Rand des Widgets. */
  private void zapfen(Canvas c, double st, double hell) {
    Random r = new Random(29); float al = (float) Math.min(1, st * 1.6 * hell);
    for (float p = 4; p < W; p += 2.4f + 5.6f * r.nextFloat()) {
      float gruppe = rausch(p * 0.045f, 9.5f); if (gruppe < 0.66 - 0.2 * st) continue; float l = (float) ((2 + 26 * (gruppe - 0.3) * Math.pow(r.nextFloat(), 1.5)) * (0.55 + 0.6 * st)), b = Math.max(0.8f, Math.min(2.1f, l * 0.16f)), y = -0.5f;
      Paint q = voll(-1); q.setShader(new LinearGradient(p - b, 0, p + b, 0, new int[] {mitAlpha(0xBED6EC, 0.55 * al), mitAlpha(0xFAFDFF, 0.85 * al), mitAlpha(0xAAC6E2, 0.4 * al), mitAlpha(0xEBF5FF, 0.6 * al)}, new float[] {0, 0.35f, 0.6f, 1}, Shader.TileMode.CLAMP));
      Path d = new Path(); d.moveTo(p - b, y); d.cubicTo(p - b * 0.7f, y + l * 0.45f, p - b * 0.25f, y + l * 0.8f, p + b * 0.05f, y + l); d.cubicTo(p + b * 0.35f, y + l * 0.75f, p + b * 0.75f, y + l * 0.4f, p + b, y); d.close(); c.drawPath(d, q);
    }
  }

  private void schatten(Canvas c, RectF r, float ecke, float weich, float tief) {
    if (o.tiefe == 0) return; weich *= 0.6f + 0.4f * o.tiefe; tief *= o.tiefe;
    c.save(); Path a = new Path(); a.addRoundRect(r, ecke, ecke, Path.Direction.CW); c.clipOutPath(a);   // nur außerhalb, das Glas selbst bleibt klar
    Paint p = voll(s(Math.min(0.9, 0.55 + 0.2 * o.tiefe))); p.setMaskFilter(new BlurMaskFilter(weich, BlurMaskFilter.Blur.NORMAL)); RectF q = new RectF(r); q.offset(tief * 0.5f, tief); c.drawRoundRect(q, ecke, ecke, p); c.restore();
  }
  // ---------- Rand passend zum Wetter ----------
  private static float wuerfel(int x, int y) { int n = x * 374761393 + y * 668265263; n = (n ^ (n >>> 13)) * 1274126177; return ((n ^ (n >>> 16)) & 0xFFFF) / 65535f; }
  private static float rausch(float x, float y) {
    int i = (int) Math.floor(x), j = (int) Math.floor(y); float f = x - i, g = y - j; f = f * f * (3 - 2 * f); g = g * g * (3 - 2 * g);
    float a = wuerfel(i, j), b = wuerfel(i + 1, j), k = wuerfel(i, j + 1), l = wuerfel(i + 1, j + 1); return a + (b - a) * f + (k - a) * g + (a - b - k + l) * f * g;
  }
  private static float wolkig(float x, float y) { return 0.55f * rausch(x, y) + 0.28f * rausch(x * 2.1f + 7, y * 2.1f) + 0.17f * rausch(x * 4.3f, y * 4.3f + 3); }
  /** Leichter Schimmer am Rand in der Farbe des Wetters. */
  private void glimmen(Canvas c, int f, double a) {
    float b = 24 * o.breite; a = Math.min(0.8, a); for (float[] l : new float[][] {{0, 0, b, 0}, {W, 0, W - b, 0}, {0, 0, 0, b}, {0, H, 0, H - b}}) { Paint p = new Paint(); p.setShader(new LinearGradient(l[0], l[1], l[2], l[3], new int[] {mitAlpha(f, a), mitAlpha(f, a * 0.35), mitAlpha(f, 0)}, new float[] {0, 0.4f, 1}, Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, p); }
  }
  private static float grat(float v) { return 1 - Math.abs(2 * v - 1); }
  /** Feiner Reif wie an einer kalten Scheibe, rundum gleich breit: ein milchiger Hauch, aus dem hauchdünne Kristallfedern von der Kante nach innen wachsen. */
  private void reif(Bitmap b, double st, double hell) {
    int bw = b.getWidth(), bh = b.getHeight(); float dp = W / bw, breit = (float) (7 + 20 * st) * o.breite, grenze = breit * 0.8f, dicht = (float) Math.min(1.5, (0.42 + 0.5 * st) * o.rand), R = Math.max(1, radius); double licht = Math.min(1, hell);
    int saum = Math.min(bw / 2, Math.round(breit * 2.1f / dp)); int[] z = new int[bw]; int fr = (int) (226 * licht), fg = (int) (239 * licht), fb = (int) (252 * Math.min(1, licht * 1.1));
    for (int j = 0; j < bh; j++) {
      float y = j * dp, dy = Math.min(y, H - y); boolean kante = dy < breit * 2.1f; b.getPixels(z, 0, bw, 0, j, bw, 1);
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
        float a = Math.min(0.93f, dicht * (n * n * 0.55f + n * (0.42f * feder + 0.16f * fein))); if (a < 0.004f) continue;
        int p = z[i]; float da = (p >>> 24) / 255f, oa = a + da * (1 - a), g = a / oa;   // über das legen, was schon da ist
        z[i] = Math.round(oa * 255) << 24 | Math.round((p >> 16 & 255) * (1 - g) + fr * g) << 16 | Math.round((p >> 8 & 255) * (1 - g) + fg * g) << 8 | Math.round((p & 255) * (1 - g) + fb * g);
      }
      b.setPixels(z, 0, bw, 0, j, bw, 1);
    }
  }
  /** Ganz feine Eisadern, nur bei strengem Frost. */
  private void eisadern(Canvas c, double st) {
    Random r = new Random(4711); float y0 = 4, y1 = H - 4;
    for (float y = y0; y < y1; y += 9 + 7 * r.nextFloat()) for (int k = 0; k < 2; k++) {
      if (r.nextFloat() > 0.35 + 0.5 * st) continue;
      float l = (float) (12 + 30 * st) * (0.5f + 0.7f * r.nextFloat()); ader(c, r, k == 0 ? 0 : W, y + r.nextFloat() * 6, (k == 0 ? 0 : Math.PI) + (r.nextFloat() - 0.5) * 0.8, l, l, 0, st);
    }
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
      if (l.size() > 1) for (int k = 0; k < l.size(); k++) { c.drawCircle(x + k * 9, 42, 2.7f, voll(s(0.34))); c.drawCircle(x + k * 9, 42, 2, voll(h(k == i ? 0.95 : 0.42))); }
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
}
