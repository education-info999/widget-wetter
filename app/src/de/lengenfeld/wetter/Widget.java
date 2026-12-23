package de.lengenfeld.wetter;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.view.Display;
import android.view.View;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Widget extends AppWidgetProvider {
  static final String NEU = "de.lengenfeld.wetter.NEU", WEITER = "de.lengenfeld.wetter.WEITER", WISCH = "de.lengenfeld.wetter.WISCH";

  @Override public void onEnabled(Context x) { Auftrag.plane(x); Auftrag.sofort(x); }
  @Override public void onDisabled(Context x) { Auftrag.ende(x); }
  @Override public void onUpdate(Context x, AppWidgetManager m, int[] ids) { Auftrag.plane(x); Auftrag.sofort(x); imFaden(x); }
  @Override public void onAppWidgetOptionsChanged(Context x, AppWidgetManager m, int id, Bundle o) { imFaden(x); }
  @Override public void onReceive(Context x, Intent i) {
    if (NEU.equals(i.getAction())) { Auftrag.plane(x); Auftrag.sofort(x); }
    else if (WEITER.equals(i.getAction())) {
      // Der Tipp verrät, welche Seite gerade zu sehen war; die nächste wird als erste neu eingesetzt
      merke(x, i);
      // Muss das Bild erst neu gerechnet werden, blättert die Leiste schon einmal vor; der volle Stand folgt gleich darauf
      if (FERTIG.isEmpty()) try { RemoteViews v = new RemoteViews(x.getPackageName(), R.layout.widget); v.showNext(R.id.seiten); AppWidgetManager.getInstance(x).partiallyUpdateAppWidget(i.getIntExtra("id", 0), v); } catch (RuntimeException e) { /* dann nur der volle Stand */ }
      imFaden(x);
    } else if (WISCH.equals(i.getAction())) {
      new Daten(x).wische(i.getIntExtra("id", 0), i.getFloatExtra("x", 0.5f), i.getFloatExtra("y", 0.5f)); Auftrag.beschlagen(x);
      imFaden(x);
    } else super.onReceive(x, i);
  }
  private void imFaden(Context x) { PendingResult r = goAsync(); new Thread(() -> { try { alle(x); } finally { r.finish(); } }).start(); }

  static synchronized void alle(Context x) {
    AppWidgetManager m = AppWidgetManager.getInstance(x);
    int[] ids = m.getAppWidgetIds(new ComponentName(x, Widget.class));
    if (ids.length == 0) return;
    Daten d = new Daten(x); Wetter w = d.wetter(); Bitmap foto = w == null ? null : d.foto(w);
    for (int id : ids) try {
      Bundle o = m.getAppWidgetOptions(id);
      boolean quer = x.getResources().getConfiguration().orientation == 2;
      int b = o.getInt(quer ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), h = o.getInt(quer ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
      float bb = b < 80 ? 374 : b, hh = h < 60 ? 204 : h;
      try { m.updateAppWidget(id, baue(x, d, w, foto, bb, hh, id, true)); }
      catch (IllegalArgumentException zuViel) { m.updateAppWidget(id, baue(x, d, w, foto, bb, hh, id, false)); }   // mehr Bilder, als dieser Startbildschirm erlaubt: ohne Bewegtbilder
    } catch (Exception e) { android.util.Log.e("Wetter", "malen", e); }
  }

  /** Fertig gerechnete Bilder; die letzten zwei Stände bleiben im Speicher (Widget und Vorschau in der App). */
  private static final class Fertig { Zeichner z; Lage k; Szene s; Bitmap vorn, schleier; List<Bitmap> seiten; }
  private static final Map<String, Fertig> FERTIG = new LinkedHashMap<>(4, 0.75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, Fertig> e) { return size() > 2; } };

  static boolean sparsam(Context x) { PowerManager p = x.getSystemService(PowerManager.class); return p != null && p.isPowerSaveMode(); }
  /** Android erlaubt je Widget das Anderthalbfache des Bildschirms an Bildern; etwas Luft bleibt frei. */
  private static long grenze(Context x) { Point p = new Point(); Display d = x.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY); if (d == null) return 8_000_000; d.getRealSize(p); return (long) (6.0 * p.x * p.y * 0.88); }

  static synchronized RemoteViews baue(Context x, Daten d, Wetter w, Bitmap foto, float b, float h, int id, boolean alles) {
    RemoteViews v = new RemoteViews(x.getPackageName(), R.layout.widget);
    v.setOnClickPendingIntent(R.id.tipp_app, PendingIntent.getActivity(x, 1, new Intent(x, App.class), PendingIntent.FLAG_IMMUTABLE));
    v.setOnClickPendingIntent(R.id.tipp_neu, PendingIntent.getBroadcast(x, 2, new Intent(x, Widget.class).setAction(NEU).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE));
    if (w == null) { v.setTextViewText(R.id.ort, "Wetter wird geladen …"); v.setViewPadding(R.id.ortzeile, 48, 48, 0, 0); v.setViewVisibility(R.id.uhr, View.GONE); v.setInt(android.R.id.background, "setBackgroundColor", 0xFF16202B); return v; }
    Optik o = d.optik(); float px = x.getResources().getDisplayMetrics().density, dichte = Math.min(3f, px); boolean bewegt = alles && o.bewegung && !sparsam(x);
    float radius = o.ecken >= 0 ? o.ecken : x.getResources().getDimension(android.R.dimen.system_app_widget_background_radius) / px;
    v.setViewOutlinePreferredRadius(android.R.id.background, radius, android.util.TypedValue.COMPLEX_UNIT_DIP);
    String wisch = d.wischen(id), key = w.geladen + "|" + w.now / 300000 + "|" + w.ort.key() + w.ort.name + "|" + b + "x" + h + "|" + o.key() + "|" + (w.vor == null ? "" : w.vor.name) + "|" + bewegt + alles + "|" + wisch + "|" + (foto == null ? "" : foto.getWidth() + d.p.getString("fotovon", "") + d.p.getInt("fotonr", 0));
    Fertig f = FERTIG.get(key);
    if (f == null) {
      f = new Fertig(); f.z = new Zeichner(w, b, h, dichte, o); f.z.radius = radius; f.k = new Lage(w, o); f.vorn = f.z.vorn(f.k); f.seiten = f.z.unten() > 0 ? f.z.seiten() : new ArrayList<>(); long weg = f.vorn.getByteCount(); for (Bitmap q : f.seiten) weg += q.getByteCount();
      f.s = Szene.baue(x, w, f.k, o, b, h, dichte, foto, bewegt, grenze(x) - weg, wisch); f.schleier = f.s.schleier(1); FERTIG.put(key, f);
    }
    Zeichner z = f.z; Lage k = f.k; Szene s = f.s;
    v.setImageViewBitmap(R.id.bild, s.bild); v.setImageViewBitmap(R.id.schleier, f.schleier); v.setImageViewBitmap(R.id.vorn, f.vorn); v.setFloat(R.id.tief, "setAlpha", o.deck);
    v.setContentDescription(R.id.bild, w.ort.name + ", " + Wetter.grad(w.t) + ", " + Wetter.wort(w.c) + ". " + w.berichtKurz());
    bewegung(x, v, k, s, bewegt, px, b * px, h * px);
    // Beschlagene Scheibe: Ein Tipp wischt die Stelle für rund fünf Minuten frei
    v.removeAllViews(R.id.wischen);
    if (s.grafik && k.beschlag > 0.15 && h - z.oben() - z.unten() > 40) {
      RemoteViews r = new RemoteViews(x.getPackageName(), R.layout.wischen); v.setViewPadding(R.id.wischen, 0, Math.round(z.oben() * px), 0, Math.round(z.unten() * px));
      for (int i = 0; i < FELDER.length; i++) { float[] m = feld(i, z, h); r.setOnClickPendingIntent(FELDER[i], PendingIntent.getBroadcast(x, 500_000 + id * 20 + i, new Intent(x, Widget.class).setAction(WISCH).putExtra("id", id).putExtra("x", m[0]).putExtra("y", m[1]).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)); }
      v.addView(R.id.wischen, r);
    }
    // Ortszeile: Ort und laufende Uhr in der Zeit des Orts; bei Daten älter als 1 Stunde deren Stand
    v.setViewVisibility(R.id.ortzeile, z.ortSichtbar ? View.VISIBLE : View.GONE);
    boolean alt = System.currentTimeMillis() - w.geladen > Wetter.HR;
    v.setTextViewText(R.id.ort, w.vor != null ? "Vorschau: " + w.vor.name : w.ort.name + (alt ? " · Stand " + (w.tagVon(w.geladen) == w.heute ? "" : Wetter.wtag(w.tagVon(w.geladen)) + " ") + w.hm(w.geladen) : ""));
    v.setViewVisibility(R.id.uhr, alt || w.vor != null || z.schmal || !o.uhr ? View.GONE : View.VISIBLE);
    v.setString(R.id.uhr, "setTimeZone", w.ort.tz);
    for (int t : new int[] {R.id.ort, R.id.uhr}) { v.setTextColor(t, z.SOFT); v.setTextViewTextSize(t, android.util.TypedValue.COMPLEX_UNIT_DIP, 12 * o.schrift); }
    v.setViewPadding(R.id.ortzeile, Math.round(z.ortX * px), Math.round(z.ortY * px), Math.round((z.schmal ? 8 : 46) * px), 0);
    // untere Leiste
    List<Bitmap> seiten = f.seiten;
    int n = seiten.size(), erste = n == 0 ? 0 : Math.floorMod(d.p.getInt("seite" + id, 0), n);
    // Der Wechsler wird jedes Mal neu eingesetzt: So beginnt seine Uhr von vorn und springt nicht direkt nach einem Tipp weiter
    v.removeAllViews(R.id.unten);
    if (n > 0) {
      RemoteViews g = new RemoteViews(x.getPackageName(), o.blende ? R.layout.wechsler_blende : R.layout.wechsler);
      boolean frisch = System.currentTimeMillis() - d.p.getLong("tipp", 0) < 20_000;
      g.setInt(R.id.seiten, "setFlipInterval", o.wechsel == 0 || n == 1 ? 86_400_000 : 1000 * Math.max(o.wechsel, frisch ? 20 : 0));
      for (int i = 0; i < n; i++) {
        int nr = (erste + i) % n;
        RemoteViews q = new RemoteViews(x.getPackageName(), R.layout.seite);
        q.setImageViewBitmap(R.id.seitenbild, seiten.get(nr));
        q.setOnClickPendingIntent(R.id.seitenbild, weiter(x, d, id, nr));
        g.addView(R.id.seiten, q);
      }
      v.addView(R.id.unten, g);
    }
    v.setOnClickPendingIntent(R.id.tipp_temp, PendingIntent.getActivity(x, 3, new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.wetteronline.de/regenradar" + (w.ort.bayern ? "/bayern" : ""))), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    return v;
  }

  static final int[] FELDER = {R.id.w0, R.id.w1, R.id.w2, R.id.w3, R.id.w4, R.id.w5, R.id.w6, R.id.w7, R.id.w8, R.id.w9, R.id.w10, R.id.w11, R.id.w12, R.id.w13, R.id.w14, R.id.w15, R.id.w16, R.id.w17};
  /** Mitte eines der 6 x 3 Tippfelder, Lage 0 bis 1 im ganzen Widget. */
  static float[] feld(int i, Zeichner z, float h) { return new float[] {(i % 6 + 0.5f) / 6, (z.oben() + (i / 6 + 0.5f) / 3 * (h - z.oben() - z.unten())) / h}; }

  // ---------- alles, was sich bewegt ----------
  private static final int[] BILDER = {R.id.b0, R.id.b1, R.id.b2, R.id.b3, R.id.b4, R.id.b5, R.id.b6}, WOLKEN = {R.layout.wolken_0, R.layout.wolken_1, R.layout.wolken_2, R.layout.wolken_3, R.layout.wolken_4, R.layout.wolken_5}, BLITZE = {R.layout.blitz0, R.layout.blitz1, R.layout.blitz2}, LICHT = {R.layout.licht0, R.layout.licht1};

  /** Jede Ebene behält ihre feste Nummer: Beim Auffrischen läuft sie dadurch weiter, statt von vorn zu beginnen. */
  private static void bewegung(Context x, RemoteViews v, Lage k, Szene s, boolean an, float px, float bw, float bh) {
    for (int i : new int[] {R.id.leben, R.id.ziehen, R.id.blitz, R.id.luft}) v.removeAllViews(i);
    double hell = 0.3 + 0.7 * k.tag;
    if (s.glas != null) v.addStableView(R.id.leben, bilder(x, R.layout.glas, s.glas), 11);
    if (s.flirren != null) v.addStableView(R.id.leben, bilder(x, R.layout.flirren, s.flirren), 12);
    if (s.leben != null) { RemoteViews r = bilder(x, R.layout.leben, s.leben); ort(r, s.lebenOrt, px); v.addStableView(R.id.leben, r, 13); }
    if (s.licht != null && an) for (int i = 0; i < 2; i++) { RemoteViews r = new RemoteViews(x.getPackageName(), LICHT[i]); r.setImageViewBitmap(R.id.fx, s.licht[i]); ort(r, s.lichtOrt, px); v.addStableView(R.id.leben, r, 14 + i); }
    if (k.wolken > 0.02) {   // Wolkenschatten ziehen mit dem echten Wind über das Land
      double t = k.kmh; int nr = t < 8 ? 0 : t < 16 ? 1 : t < 26 ? 2 : t < 40 ? 3 : t < 55 ? 4 : 5; RemoteViews r = new RemoteViews(x.getPackageName(), an ? WOLKEN[nr] : R.layout.wolken_still);
      for (int i : an ? new int[] {R.id.fern_a, R.id.fern_b, R.id.nah_a, R.id.nah_b} : new int[] {R.id.fern_a, R.id.nah_a}) r.setInt(i, "setImageAlpha", stufe(0.95 * k.wolken)); v.addStableView(R.id.ziehen, r, 20 + (an ? nr : 9));
    }
    if (an && k.nebel > 0.12) {
      boolean wild = k.schnee > 0.6 && k.wind > 0.6; RemoteViews r = new RemoteViews(x.getPackageName(), wild ? R.layout.gestoeber : R.layout.nebel); double g = Math.max(0, Math.min(1, k.tag)); int f = 0xFF000000 | (int) (34 + 182 * g) << 16 | (int) (42 + 182 * g) << 8 | (int) (56 + 174 * g);
      for (int i : new int[] {R.id.na_a, R.id.na_b, R.id.nb_a, R.id.nb_b}) { r.setInt(i, "setImageAlpha", stufe((wild ? 0.62 : 0.72) * k.nebel)); r.setInt(i, "setColorFilter", f); } v.addStableView(R.id.ziehen, r, wild ? 31 : 30);
    }
    if (an && k.rauch > 0.05) { boolean wind = k.wind > 0.3; RemoteViews r = new RemoteViews(x.getPackageName(), wind ? R.layout.fx_rauch_wind : R.layout.fx_rauch); float[] a = s.schirm(860, 150), b = s.schirm(1672, 500); int px0 = android.util.TypedValue.COMPLEX_UNIT_PX; r.setViewLayoutMargin(R.id.fx, RemoteViews.MARGIN_LEFT, a[0] * px, px0); r.setViewLayoutMargin(R.id.fx, RemoteViews.MARGIN_TOP, a[1] * px, px0); r.setFloat(R.id.fx, "setScaleX", (b[0] - a[0]) * px / 520); r.setFloat(R.id.fx, "setScaleY", (b[1] - a[1]) * px / 224); r.setInt(R.id.fx, "setImageAlpha", stufe((0.55 + 0.45 * k.rauch) * Math.min(1, k.rauch * 3) * hell)); v.addStableView(R.id.ziehen, r, wind ? 33 : 32); }
    if (s.blitze != null) for (int i = 0; i < s.blitze.length; i++) { RemoteViews r = new RemoteViews(x.getPackageName(), BLITZE[i]); r.setImageViewBitmap(R.id.fx, s.blitze[i]); r.setInt(R.id.fx, "setImageAlpha", stufe(0.6 + 0.4 * k.gewitter)); v.addStableView(R.id.blitz, r, 40 + i); }
    // Bewegtbilder: höchstens vier zugleich, das Wichtigste zuerst
    int[] n = {0}; float voll = Math.max(bw / 748, bh / 420) * 1.01f, breit = bw / 748 * 1.01f;
    if (k.regen > 0.01) { boolean fein = k.niesel > 0.5, stark = k.regen >= 0.95; luft(x, v, n, voll, fein ? R.layout.fx_niesel : stark ? R.layout.fx_wolkenbruch : k.wind > 0.3 ? R.layout.fx_regen_wind : R.layout.fx_regen, fein ? R.layout.st_niesel : stark ? R.layout.st_wolkenbruch : k.wind > 0.3 ? R.layout.st_regen_wind : R.layout.st_regen, an, (fein ? k.regen / 0.3 : 0.55 + 0.6 * k.regen) * Math.min(1, k.regen * 5) * (0.35 + 0.65 * k.tag), 50 + (fein ? 0 : stark ? 1 : k.wind > 0.3 ? 2 : 3)); if (k.regen > 1.6) luft(x, v, n, voll, R.layout.fx_regen, 0, an, 0.8 * hell, 54); }
    if (k.schnee > 0.01) { boolean sturm = k.schnee >= 0.8 && k.wind > 0.7, viel = k.schnee >= 0.6; luft(x, v, n, voll, sturm ? R.layout.fx_schneesturm : viel ? R.layout.fx_schnee : R.layout.fx_schnee_leicht, sturm ? R.layout.st_schneesturm : viel ? R.layout.st_schnee : R.layout.st_schnee_leicht, an, Math.min(1, 0.55 + k.schnee) * Math.min(1, k.schnee * 4) * (0.4 + 0.6 * hell), 55 + (sturm ? 0 : viel ? 1 : 2)); if (k.schnee > 1.2) luft(x, v, n, voll, sturm ? R.layout.fx_schnee : R.layout.fx_schnee_leicht, 0, an, 0.9 * (0.4 + 0.6 * hell), 58); }
    if (k.hagel > 0.01) luft(x, v, n, voll, R.layout.fx_hagel, R.layout.st_hagel, an, (0.45 + 0.55 * k.hagel) * Math.min(1, k.hagel * 5) * (0.4 + 0.6 * hell), 60);
    if (k.sterne > 0.01) luft(x, v, n, breit, R.layout.fx_sterne, R.layout.st_sterne, an, k.sterne * (1 - 0.7 * k.blau) * (1 - k.tag), 61);
    if (k.gluehen > 0.01) luft(x, v, n, voll, R.layout.fx_wuermchen, 0, an, k.gluehen, 62);
    if (k.laub > 0.01) { boolean sturm = k.laub > 0.95; luft(x, v, n, voll, sturm ? R.layout.fx_laub_sturm : R.layout.fx_laub, sturm ? R.layout.st_laub_sturm : R.layout.st_laub, an, Math.min(1, k.laub * 2.5) * (0.35 + 0.65 * hell), sturm ? 63 : 64); }
    if (k.blueten > 0.01) luft(x, v, n, voll, R.layout.fx_blueten, R.layout.st_blueten, an, k.blueten, 65);
    if (k.pollen > 0.01) luft(x, v, n, voll, R.layout.fx_pollen, 0, an, k.pollen, 66);
    if (k.wind > 0.3) { boolean sturm = k.wind > 0.8; luft(x, v, n, voll, sturm ? R.layout.fx_sturm : R.layout.fx_wind, 0, an, Math.min(1, 0.35 + k.wind * 0.8) * hell, sturm ? 67 : 68); }
    if (k.tropfen > 0.25 && k.regen > 0.01) luft(x, v, n, voll, R.layout.fx_tropfen, 0, an, Math.min(1, k.tropfen) * (0.45 + 0.55 * hell), 69);
    if (k.voegel > 0.1) luft(x, v, n, breit, R.layout.fx_voegel, 0, an, Math.min(1, k.voegel) * hell, 70);
  }
  private static int stufe(double a) { return (int) Math.round(255 * Math.max(0, Math.min(1, a))); }
  private static void luft(Context x, RemoteViews v, int[] n, float gr, int lauf, int still, boolean an, double a, int nr) { if (n[0] >= 4 || (!an && still == 0) || a < 0.02) return; n[0]++; RemoteViews r = new RemoteViews(x.getPackageName(), an ? lauf : still); r.setInt(R.id.fx, "setImageAlpha", stufe(a)); r.setFloat(R.id.fx, "setScaleX", gr); r.setFloat(R.id.fx, "setScaleY", gr); v.addStableView(R.id.luft, r, an ? nr : nr + 100); }
  private static RemoteViews bilder(Context x, int layout, Bitmap[] b) { RemoteViews r = new RemoteViews(x.getPackageName(), layout); for (int i = 0; i < b.length; i++) r.setImageViewBitmap(BILDER[i], b[i]); return r; }
  private static void ort(RemoteViews r, float[] o, float px) { int e = android.util.TypedValue.COMPLEX_UNIT_PX; r.setViewLayoutWidth(R.id.fx, o[2] * px, e); r.setViewLayoutHeight(R.id.fx, o[3] * px, e); r.setViewLayoutMargin(R.id.fx, RemoteViews.MARGIN_LEFT, o[0] * px, e); r.setViewLayoutMargin(R.id.fx, RemoteViews.MARGIN_TOP, o[1] * px, e); }

  /** Tipp auf eine Seite. Zweiter Weg über ein unsichtbares Fenster, falls ein Startbildschirm den ersten nicht durchlässt. */
  private static PendingIntent weiter(Context x, Daten d, int id, int nr) {
    boolean zwei = d.p.getBoolean("tippweg", false);
    Intent i = new Intent(x, zwei ? Tipp.class : Widget.class).setAction(WEITER).putExtra("id", id).putExtra("seite", nr);
    int code = 1000 + id * 10 + nr, f = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    return zwei ? PendingIntent.getActivity(x, code, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS), f) : PendingIntent.getBroadcast(x, code, i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND), f);
  }
  static void merke(Context x, Intent i) { x.getSharedPreferences("w", Context.MODE_PRIVATE).edit().putInt("seite" + i.getIntExtra("id", 0), i.getIntExtra("seite", 0) + 1).putLong("tipp", System.currentTimeMillis()).commit(); }
}
