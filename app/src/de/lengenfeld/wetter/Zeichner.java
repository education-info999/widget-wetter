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
  static final float OBEN = 68, STREIFEN = 32, UNTEN = 60;
  static final int INK = Color.WHITE, SOFT = 0xDBFFFFFF;
  static final Typeface LEICHT = Typeface.create("sans-serif-light", Typeface.NORMAL), NORMAL = Typeface.create("sans-serif", Typeface.NORMAL), FETT = Typeface.create(Typeface.create("sans-serif", Typeface.NORMAL), 600, false);

  final Wetter w;
  final float W, H, dichte;
  final double hell, deck, leiste;
  final boolean schmal, gross, flach;
  float ortX, ortY;            // Lage der Ortszeile
  boolean ortSichtbar = true;

  Zeichner(Wetter w, float W, float H, float dichte, double hell, double deck, double leiste) {
    this.w = w; this.W = W; this.H = H; this.dichte = dichte; this.hell = hell; this.deck = deck; this.leiste = leiste;
    schmal = W < 200; gross = H >= 260 && !schmal; flach = H < 130;
  }

  float unten() { return schmal || flach ? 0 : gross ? UNTEN + STREIFEN + 6 : UNTEN; }
  float oben() { return schmal ? 104 : OBEN; }

  private static int mitAlpha(int f, double a) { return (f & 0xFFFFFF) | ((int) Math.round(Math.max(0, Math.min(1, a)) * 255) << 24); }
  private static int s(double a) { return mitAlpha(0, a); }
  private static int h(double a) { return mitAlpha(0xFFFFFF, a); }
  private static TextPaint schrift(float gr, Typeface f, int farbe) { TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); p.setTextSize(gr); p.setTypeface(f); p.setColor(farbe); p.setFontFeatureSettings("tnum"); return p; }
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
    if (foto != null) {
      float v = Math.max(W / foto.getWidth(), H / foto.getHeight()), bw = W / v, bh = H / v, x = (foto.getWidth() - bw) / 2, y = (foto.getHeight() - bh) * 0.5f;
      c.drawBitmap(foto, new Rect(Math.round(x), Math.round(y), Math.round(x + bw), Math.round(y + bh)), alles, fp);
    } else {
      int[] f = w.nacht ? new int[] {0xFF0B1430, 0xFF24365C, 0xFF0C1322} : w.c <= 1 ? new int[] {0xFF3F86C9, 0xFFA9D2EE, 0xFF5D7F8E} : w.c == 2 ? new int[] {0xFF5789B5, 0xFFB7CFE0, 0xFF5F7885} : new int[] {0xFF5D6B79, 0xFF9DABB7, 0xFF4D5A64};
      fp.setShader(new LinearGradient(0, 0, 0, H, f, new float[] {0, 0.65f, 1}, Shader.TileMode.CLAMP));
      c.drawRect(alles, fp);
    }
    if (hell < 1) c.drawColor(s(1 - hell)); else if (hell > 1) c.drawColor(h((hell - 1) * 0.45));
    double gold = w.gold(), blau = w.blau();
    if (w.nacht) c.drawColor(mitAlpha(0x000814, 0.42 - 0.24 * blau)); else if (w.frost > 0) c.drawColor(mitAlpha(0xAFD7FF, 0.06 + w.frost * 0.1)); else if (w.hitze > 0) c.drawColor(mitAlpha(0xFFA046, 0.05 + w.hitze * 0.1));
    if (gold > 0.02) { verlauf(c, 0, 0, 0, H, alles, mitAlpha(0xFFA94D, 0.26 * gold), mitAlpha(0xFFA94D, 0.12 * gold), mitAlpha(0xFFA94D, 0.05 * gold)); verlauf(c, 0, 0, W * 0.6f, 0, alles, mitAlpha(0xFF8A3D, 0.16 * gold), mitAlpha(0xFF8A3D, 0)); }
    if (blau > 0.02) verlauf(c, 0, 0, 0, H, alles, mitAlpha(0x2E4C9A, 0.3 * blau), mitAlpha(0x2E4C9A, 0.16 * blau));
    verlauf(c, 0, 0, W * 0.16f, 0, alles, s(0.14), s(0));
    verlauf(c, W * 0.8f, 0, W, 0, alles, s(0), s(0.26));
    if (w.c > 3 && w.c <= 48) verlauf(c, 0, 0, 0, H, alles, mitAlpha(0xDCE3EA, 0.08), mitAlpha(0xDCE3EA, 0.42), mitAlpha(0xDCE3EA, 0.3), mitAlpha(0xDCE3EA, 0.12));
    stimmung(c);
    band(c, 0, oben(), true);
    if (unten() > 0) band(c, H - unten(), H, false);
    bogen(c);
    kopf(c);
    if (gross) { c.save(); c.translate(0, H - unten() + 10); tage(c); c.restore(); }
    // Glaskante: Licht von oben links
    float r = 0.5f;
    Paint k = strich(0, 1); k.setShader(new LinearGradient(0, 0, W, 0, h(0.5), h(0.05), Shader.TileMode.CLAMP)); c.drawLine(0, r, W, r, k);
    k = strich(0, 1); k.setShader(new LinearGradient(0, 0, 0, H, h(0.5), h(0.04), Shader.TileMode.CLAMP)); c.drawLine(r, 0, r, H, k);
    return b;
  }

  private void band(Canvas c, float y0, float y1, boolean oben) {
    int voll = mitAlpha(0x070B11, Math.min(0.9, leiste + (1 - deck) * 0.6 + Math.max(0, hell - 1))), null0 = mitAlpha(0x070B11, 0);
    if (oben) { c.drawRect(0, y0, W, y1 - 8, voll(voll)); verlauf(c, 0, y1 - 8, 0, y1, new RectF(0, y1 - 8, W, y1), voll, null0); }
    else { c.drawRect(0, y0 + 8, W, y1, voll(voll)); verlauf(c, 0, y0, 0, y0 + 8, new RectF(0, y0, W, y0 + 8), null0, voll); }
  }

  private void bogen(Canvas c) {
    if (w.td.rise == 0 || w.td.set <= w.td.rise) return;
    float x0 = W * 0.05f, x1 = W * 0.95f, yb = 11, cy = -1;
    double q = Math.min(1, Math.max(0, (double) (w.now - w.td.rise) / (w.td.set - w.td.rise)));
    Path p = new Path(); p.moveTo(x0, yb); p.quadTo(W / 2, cy, x1, yb);
    c.drawPath(p, strich(h(w.nacht ? 0.2 : 0.3), 1));
    if (w.nacht) return;
    Path l = new Path(); float x = x0, y = yb;
    for (int i = 0; i <= 30; i++) { double k = q * i / 30; x = (float) ((1 - k) * (1 - k) * x0 + 2 * (1 - k) * k * W / 2 + k * k * x1); y = (float) ((1 - k) * (1 - k) * yb + 2 * (1 - k) * k * cy + k * k * yb); if (i == 0) l.moveTo(x, y); else l.lineTo(x, y); }
    Paint g = strich(0x99FFC86E, 4); g.setMaskFilter(new BlurMaskFilter(4, BlurMaskFilter.Blur.NORMAL)); c.drawPath(l, g);
    c.drawPath(l, strich(0xE6FFD98A, 1.8f));
    c.drawCircle(x, y, 5, voll(0x4DFFD98A)); c.drawCircle(x, y, 2.6f, voll(0xFFFFF4CC));
  }

  private void kopf(Canvas c) {
    float e = schmal ? 12 : 14, gr = W < 160 ? 28 : W < 300 ? 30 : 34;
    TextPaint tp = schrift(gr, LEICHT, INK); tp.setShadowLayer(5, 0, 1.5f, s(0.5));
    String te = Wetter.grad(w.t);
    float tb = tp.measureText(te);
    List<Wetter.Hinweis> hs = w.hinweise();
    if (schmal) {
      c.drawText(te, e, 48, tp);
      c.drawText(kuerze(Wetter.wort(w.c), schrift(13, FETT, INK), W - 2 * e), e, 68, schrift(13, FETT, INK));
      ortX = e; ortY = 76;
      if (!hs.isEmpty()) { chip(c, hs.get(0), e, 73, W - 2 * e); ortSichtbar = false; }
      return;
    }
    c.drawText(te, e, 50, tp);
    float x = e + tb + 10, rechts = W - 46;
    // Aktualisieren
    float nx = W - 24, ny = 38;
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
    TextPaint p = schrift(12, FETT, INK); float b = Math.min(max, chipBreite(i)); RectF r = new RectF(x, y, x + b, y + 18);
    Paint f = voll(-1); f.setShader(new LinearGradient(0, y, 0, y + 18, h(0.24), h(0.06), Shader.TileMode.CLAMP));
    c.drawRoundRect(r, 9, 9, f); r.inset(0.5f, 0.5f); c.drawRoundRect(r, 9, 9, strich(h(0.26), 1));
    c.drawCircle(x + 11, y + 9, 3, voll(i.farbe)); c.drawText(kuerze(i.t, p, b - 27), x + 19, y + 13.3f, p);
  }

  // ---------- untere Ansichten ----------
  /** Die wechselnden Seiten der unteren Leiste, jede als eigenes Bild mit Punkten. */
  List<Bitmap> seiten() {
    List<Runnable1> l = new ArrayList<>();
    if (!gross) l.add(this::tage);
    l.add(this::bericht); l.add(this::sonne); l.add(this::stunden);
    if (!w.tipps().isEmpty()) l.add(this::tippsSeite);
    List<Bitmap> aus = new ArrayList<>();
    for (int i = 0; i < l.size(); i++) {
      Bitmap b = leer(W, 52, 1); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / 52f);
      c.save(); c.translate(0, 3); l.get(i).malen(c); c.restore();
      float x = W / 2 - (l.size() - 1) * 4.5f;
      for (int k = 0; k < l.size(); k++) c.drawCircle(x + k * 9, 42, 2, voll(h(k == i ? 0.95 : 0.35)));
      aus.add(b);
    }
    return aus;
  }
  interface Runnable1 { void malen(Canvas c); }

  private void mitte(Canvas c, String t, float x, float y, TextPaint p) { c.drawText(t, x - p.measureText(t) / 2, y, p); }

  private void tage(Canvas c) {
    int n = W >= 300 ? 7 : 5; float e = 10, b = (W - 2 * e) / n;
    for (int k = 0; k < n; k++) {
      Wetter.Tag d = w.tag(k - 1); if (d == null) continue;
      float x = e + b * k, m = x + b / 2; boolean heute = k == 1;
      if (heute) {
        RectF r = new RectF(x + 1, 0, x + b - 1, STREIFEN); Paint f = voll(-1); f.setShader(new LinearGradient(0, 0, 0, STREIFEN, mitAlpha(w.akzent, 0.32), mitAlpha(w.akzent, 0.12), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 8, 8, f); r.inset(0.5f, 0.5f); c.drawRoundRect(r, 8, 8, strich(mitAlpha(w.akzent, 0.6), 1));
      }
      TextPaint kp = schrift(11, heute ? FETT : NORMAL, heute ? INK : SOFT); String t = Wetter.wtag(d.day); float tb = kp.measureText(t);
      Double po = w.pollen.get(d.day); boolean pp = po != null && po >= 1; float br = tb + 3 + 13 + (pp ? 7 : 0), x0 = m - br / 2;
      c.drawText(t, x0, 13, kp); symbol(c, d.c, false, x0 + tb + 3, 3, 13);
      if (pp) c.drawCircle(x0 + tb + 21, 9, 2, voll(po < 10 ? 0xFF7BD88F : po < 50 ? 0xFFFFD166 : 0xFFFF6B6B));
      mitte(c, Wetter.grad(d.hi) + " " + Wetter.grad(d.lo), m, 27, schrift(b < 46 ? 10 : 11, FETT, k == 0 ? SOFT : INK));
    }
  }
  private void bericht(Canvas c) {
    TextPaint a = schrift(12, NORMAL, INK), b = schrift(12, FETT, INK); String l = w.berichtLang();
    c.drawText(a.measureText(l) <= W - 28 ? l : kuerze(w.berichtKurz(), a, W - 28), 14, 13, a); c.drawText(w.boden(), 14, 28, b);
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
    float luecke = (W - 28 - summe) / Math.max(1, l.size() - 1), x = 14;
    for (int i = 0; i < l.size(); i++) { c.drawText(l.get(i)[0], x, 12, a); c.drawText(l.get(i)[1], x, 27, b); x += br[i] + luecke; }
  }
  private void stunden(Canvas c) {
    int n = W >= 300 ? 7 : 5; float b = (W - 20) / n; int i = 0, k = 0;
    for (Wetter.Stunde s : w.stunden) {
      if (s.at <= w.now - Wetter.HR) continue;
      if (i++ % 2 != 0) continue;
      if (k >= n) break;
      float m = 10 + b * k + b / 2; boolean j = k == 0;
      TextPaint kp = schrift(11, j ? FETT : NORMAL, j ? INK : SOFT); String t = j ? "jetzt" : String.format("%02d", w.stunde(s.at)); float tb = kp.measureText(t), x0 = m - (tb + 16) / 2;
      c.drawText(t, x0, 13, kp); symbol(c, j ? w.c : s.c, j ? w.nacht : w.nachtUm(s.at), x0 + tb + 3, 3, 13);
      mitte(c, Wetter.grad(j ? w.t : s.t), m, 27, schrift(11, FETT, INK));
      if (s.pp >= 10) { float l = (float) (b * 0.8 * s.pp / 100); c.drawRoundRect(new RectF(m - l / 2, 31, m + l / 2, 33), 1, 1, voll(0xD95CC8FF)); }
      k++;
    }
  }
  private void tippsSeite(Canvas c) { List<String> t = w.tipps(); TextPaint p = schrift(12, FETT, INK); if (t.size() == 1) c.drawText(kuerze(t.get(0), p, W - 28), 14, 20, p); else for (int i = 0; i < 2; i++) c.drawText(kuerze(t.get(i), p, W - 28), 14, 13 + 15 * i, p); }

  // ---------- Wettersymbole ----------
  static void wolke(Canvas c, float x, float y, float g, int f) { Paint p = voll(f); Path a = new Path(); a.addCircle(x + g * 0.3f, y + g * 0.62f, g * 0.2f, Path.Direction.CW); a.addCircle(x + g * 0.52f, y + g * 0.46f, g * 0.27f, Path.Direction.CW); a.addCircle(x + g * 0.74f, y + g * 0.64f, g * 0.18f, Path.Direction.CW); a.addRoundRect(new RectF(x + g * 0.12f, y + g * 0.56f, x + g * 0.92f, y + g * 0.82f), g * 0.13f, g * 0.13f, Path.Direction.CW); c.drawPath(a, p); }
  static void sonne(Canvas c, float x, float y, float r) { c.drawCircle(x, y, r, voll(0xFFFFD36B)); Paint p = strich(0xFFFFD36B, r * 0.32f); for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; c.drawLine((float) (x + Math.cos(a) * r * 1.5), (float) (y + Math.sin(a) * r * 1.5), (float) (x + Math.cos(a) * r * 1.95), (float) (y + Math.sin(a) * r * 1.95), p); } }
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
    if (w.nacht && w.c <= 2) {
      double blass = 1 - 0.7 * w.blau();
      for (int i = 0; i < 34; i++) c.drawCircle(6 + r.nextFloat() * (W - 12), y0 + 2 + r.nextFloat() * (y1 - y0) * 0.5f, 0.4f + r.nextFloat() * 0.6f, voll(h((0.35 + 0.5 * r.nextDouble()) * blass)));
      mond(c, W * 0.84f, y0 + 16, 8);
    }
    if (!w.nacht && w.c <= 1) { Paint p = new Paint(); p.setShader(new RadialGradient(W * 0.08f, H * 0.04f, W * 0.42f, mitAlpha(0xFFD68C, 0.22 + 0.1 * w.gold()), mitAlpha(0xFFD68C, 0), Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, p); }
    if (Wetter.nass(w.c)) for (int i = 0; i < 12; i++) { float x = 8 + r.nextFloat() * (W - 16), y = y0 + 5 + r.nextFloat() * (y1 - y0 - 10), g = 1.8f + r.nextFloat() * 2.4f; c.drawCircle(x, y, g, voll(0x33D7E8FA)); c.drawCircle(x, y, g, strich(h(0.5), 0.8f)); c.drawCircle(x - g * 0.35f, y - g * 0.35f, g * 0.28f, voll(h(0.75))); }
    if (w.wind >= 20) { Paint p = strich(h(0.3), 1); for (int i = 0; i < Math.min(14, (w.wind - 14) / 2); i++) { float x = 8 + r.nextFloat() * (W - 88), y = y0 + 4 + r.nextFloat() * (y1 - y0 - 8), l = 30 + r.nextFloat() * 40; Path q = new Path(); q.moveTo(x, y); q.quadTo(x + l / 2, y - 3, x + l, y); c.drawPath(q, p); } }
    if (klima && trocken && !w.nacht && (m == 4 || m == 5)) for (int i = 0; i < 18; i++) oval(c, r, y0, y1, i % 2 == 0 ? 0xD9FFFFFF : 0xD9FFD6E4, 4, 2.4f);
    if (klima && trocken && (m == 10 || m == 11) && w.wind >= 12) for (int i = 0; i < 12; i++) oval(c, r, y0, y1, new int[] {0xD9E88C28, 0xD9C85A1E, 0xD9F0BE3C}[i % 3], 5, 3);
    if (trocken && !w.nacht && w.pollenHeute >= 10) for (int i = 0; i < (w.pollenHeute >= 50 ? 48 : 28); i++) c.drawCircle(6 + r.nextFloat() * (W - 12), y0 + r.nextFloat() * (y1 - y0), 0.7f + r.nextFloat() * 0.6f, voll(0xCCFFEC8C));
    if (w.frost > 0) {
      float ft = (float) (Math.min(W, H) * (0.035 + 0.06 * w.frost)); int i1 = mitAlpha(0xEBF6FF, 0.18 + 0.32 * w.frost), i0 = mitAlpha(0xEBF6FF, 0);
      verlauf(c, 0, 0, ft, 0, new RectF(0, 0, ft, H), i1, i0); verlauf(c, W, 0, W - ft, 0, new RectF(W - ft, 0, W, H), i1, i0);
      Paint p = strich(h(0.3 + 0.35 * w.frost), 0.7f); float t = Math.min(14, ft);
      for (int i = 0; i < 10 + 10 * w.frost; i++) { float l = Math.min(8, t * (0.45f + r.nextFloat() * 0.25f)), y = y0 + 4 + r.nextFloat() * (y1 - y0 - 8); if (i % 2 == 0) ast(c, r, 0, y, 0, l, 0, p); else ast(c, r, W, y, Math.PI, l, 0, p); }
    }
  }
  private void oval(Canvas c, Random r, float y0, float y1, int f, float b, float ho) { float x = 8 + r.nextFloat() * (W - 16), y = y0 + 3 + r.nextFloat() * (y1 - y0 - 6); c.save(); c.rotate(r.nextInt(180), x, y); c.drawOval(new RectF(x, y, x + b, y + ho), voll(f)); c.restore(); }
  private static void ast(Canvas c, Random r, float x, float y, double an, float l, int n, Paint p) { if (n > 3 || l < 2) return; float x2 = (float) (x + Math.cos(an) * l), y2 = (float) (y + Math.sin(an) * l); c.drawLine(x, y, x2, y2, p); ast(c, r, x2, y2, an - 0.4 - 0.4 * r.nextDouble(), l * 0.6f, n + 1, p); ast(c, r, x2, y2, an + 0.4 + 0.4 * r.nextDouble(), l * 0.6f, n + 1, p); }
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
    int n = Math.round((nah ? stark ? 18 : 11 : stark ? 80 : 52) * W / 374 * Math.max(1, ho / 80));
    Paint weich = strich(0x24DCEBFF, 4), p = strich(nah ? 0x9EEEF6FF : 0x55DCEBFF, nah ? 1.4f : 0.7f);
    if (Wetter.hagel(w.c)) { for (int i = 0; i < n; i++) { float x = r.nextFloat() * W, y = r.nextFloat() * ho, g = nah ? 2.2f : 1.2f; for (int k = -1; k <= 1; k++) c.drawCircle(x, y + k * ho, g, voll(h(nah ? 0.9 : 0.6))); } return b; }
    for (int i = 0; i < n; i++) { float l = Math.min(ho * 0.7f, nah ? 20 + r.nextFloat() * (stark ? 18 : 10) : 7 + r.nextFloat() * 6), x = r.nextFloat() * (W + 20), y = r.nextFloat() * ho; for (int k = -1; k <= 1; k++) { float yy = y + k * ho; if (nah) c.drawLine(x, yy, x - l * sl, yy + l, weich); c.drawLine(x, yy, x - l * sl, yy + l, p); } }
    return b;
  }
  Bitmap schneeEbene(boolean nah) {
    float ho = H - oben() - unten() + 6; Bitmap b = leer(W, ho, 0.75f); Canvas c = new Canvas(b); c.scale(b.getWidth() / W, b.getHeight() / ho); Random r = new Random(nah ? 11 : 9);
    int n = Math.round((nah ? 18 : 60) * W / 374 * Math.max(1, ho / 80));
    for (int i = 0; i < n; i++) { float x = 4 + r.nextFloat() * (W - 8), y = r.nextFloat() * ho; boolean dick = nah && i % 4 == 0; float g = nah ? dick ? 3.2f + r.nextFloat() * 1.4f : 1.4f + r.nextFloat() : 0.5f + r.nextFloat() * 0.7f; for (int k = -1; k <= 1; k++) { float yy = y + k * ho; if (dick) { c.drawCircle(x, yy, g * 2, voll(h(0.12))); c.drawCircle(x, yy, g * 1.4f, voll(h(0.25))); } c.drawCircle(x, yy, g, voll(h(nah ? 0.88 : 0.55))); } }
    return b;
  }
}
