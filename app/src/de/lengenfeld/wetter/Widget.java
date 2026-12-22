package de.lengenfeld.wetter;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

public final class Widget extends AppWidgetProvider {
  static final String NEU = "de.lengenfeld.wetter.NEU", WEITER = "de.lengenfeld.wetter.WEITER";

  @Override public void onEnabled(Context x) { Auftrag.plane(x); Auftrag.sofort(x); }
  @Override public void onDisabled(Context x) { Auftrag.ende(x); }
  @Override public void onUpdate(Context x, AppWidgetManager m, int[] ids) { Auftrag.plane(x); Auftrag.sofort(x); imFaden(x); }
  @Override public void onAppWidgetOptionsChanged(Context x, AppWidgetManager m, int id, Bundle o) { imFaden(x); }
  @Override public void onReceive(Context x, Intent i) {
    if (NEU.equals(i.getAction())) { Auftrag.plane(x); Auftrag.sofort(x); }
    else if (WEITER.equals(i.getAction())) {
      // Der Tipp verrät, welche Seite gerade zu sehen war; die nächste wird als erste neu eingesetzt
      merke(x, i);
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
      m.updateAppWidget(id, baue(x, d, w, foto, b < 80 ? 374 : b, h < 60 ? 204 : h, id));
    } catch (Exception e) { android.util.Log.e("Wetter", "malen", e); }
  }

  private static String letzterKey; private static Bitmap letztesBild; private static Zeichner letzter;
  static synchronized RemoteViews baue(Context x, Daten d, Wetter w, Bitmap foto, float b, float h, int id) {
    RemoteViews v = new RemoteViews(x.getPackageName(), R.layout.widget);
    v.setOnClickPendingIntent(R.id.tipp_app, PendingIntent.getActivity(x, 1, new Intent(x, App.class), PendingIntent.FLAG_IMMUTABLE));
    v.setOnClickPendingIntent(R.id.tipp_neu, PendingIntent.getBroadcast(x, 2, new Intent(x, Widget.class).setAction(NEU).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE));
    if (w == null) { v.setTextViewText(R.id.ort, "Wetter wird geladen …"); v.setViewPadding(R.id.ortzeile, 48, 48, 0, 0); v.setViewVisibility(R.id.uhr, View.GONE); v.setInt(android.R.id.background, "setBackgroundColor", 0xFF16202B); return v; }
    Optik o = d.optik();
    float dichte = Math.min(3f, x.getResources().getDisplayMetrics().density);
    Zeichner z = new Zeichner(w, b, h, dichte, o);
    z.radius = x.getResources().getDimension(android.R.dimen.system_app_widget_background_radius) / x.getResources().getDisplayMetrics().density;
    if (o.ecken >= 0) z.radius = o.ecken;
    v.setViewOutlinePreferredRadius(android.R.id.background, z.radius, android.util.TypedValue.COMPLEX_UNIT_DIP);
    String key = w.geladen + "|" + w.now / 60000 + "|" + w.ort.key() + w.ort.name + "|" + b + "x" + h + "|" + o.key() + "|" + w.t + "," + w.c + "," + w.lichtFest + "|" + (foto == null ? "" : foto.getWidth() + d.p.getString("fotovon", "") + d.p.getInt("fotonr", 0));
    Zeichner alt0 = letzter;
    if (key.equals(letzterKey) && letztesBild != null && alt0 != null) { z.ortX = alt0.ortX; z.ortY = alt0.ortY; z.ortSichtbar = alt0.ortSichtbar; } else { letztesBild = z.hintergrund(foto); letzterKey = key; letzter = z; }
    v.setImageViewBitmap(R.id.bild, letztesBild);
    v.setContentDescription(R.id.bild, w.ort.name + ", " + Wetter.grad(w.t) + ", " + Wetter.wort(w.c) + ". " + w.berichtKurz());
    float px = x.getResources().getDisplayMetrics().density;
    // Ortszeile: Ort und laufende Uhr in der Zeit des Orts; bei Daten älter als 1 Stunde deren Stand
    v.setViewVisibility(R.id.ortzeile, z.ortSichtbar ? View.VISIBLE : View.GONE);
    boolean alt = System.currentTimeMillis() - w.geladen > Wetter.HR;
    v.setTextViewText(R.id.ort, w.ort.name + (alt ? " · Stand " + (w.tagVon(w.geladen) == w.heute ? "" : Wetter.wtag(w.tagVon(w.geladen)) + " ") + w.hm(w.geladen) : ""));
    v.setViewVisibility(R.id.uhr, alt || z.schmal || !o.uhr ? View.GONE : View.VISIBLE);
    v.setString(R.id.uhr, "setTimeZone", w.ort.tz);
    for (int t : new int[] {R.id.ort, R.id.uhr}) { v.setTextColor(t, z.SOFT); v.setTextViewTextSize(t, android.util.TypedValue.COMPLEX_UNIT_DIP, 12 * o.schrift); }
    v.setViewPadding(R.id.ortzeile, Math.round(z.ortX * px), Math.round(z.ortY * px), Math.round((z.schmal ? 8 : 46) * px), 0);
    // untere Leiste
    List<Bitmap> seiten = z.unten() > 0 ? z.seiten() : new java.util.ArrayList<>();
    int n = seiten.size(), erste = n == 0 ? 0 : Math.floorMod(d.p.getInt("seite" + id, 0), n);
    // Der Wechsler wird jedes Mal neu eingesetzt: So beginnt seine Uhr von vorn und springt nicht direkt nach einem Tipp weiter
    v.removeAllViews(R.id.unten);
    if (n > 0) {
      RemoteViews f = new RemoteViews(x.getPackageName(), o.blende ? R.layout.wechsler_blende : R.layout.wechsler);
      boolean frisch = System.currentTimeMillis() - d.p.getLong("tipp", 0) < 20_000;
      f.setInt(R.id.seiten, "setFlipInterval", o.wechsel == 0 || n == 1 ? 86_400_000 : 1000 * Math.max(o.wechsel, frisch ? 20 : 0));
      for (int k = 0; k < n; k++) {
        int nr = (erste + k) % n;
        RemoteViews s = new RemoteViews(x.getPackageName(), R.layout.seite);
        s.setImageViewBitmap(R.id.seitenbild, seiten.get(nr));
        s.setOnClickPendingIntent(R.id.seitenbild, weiter(x, d, id, nr));
        f.addView(R.id.seiten, s);
      }
      v.addView(R.id.unten, f);
    }
    v.setOnClickPendingIntent(R.id.tipp_temp, PendingIntent.getActivity(x, 3, new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.wetteronline.de/regenradar" + (w.ort.bayern ? "/bayern" : ""))), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    // Regen und Schnee: zwei Ebenen in Endlosschleife
    v.setViewPadding(R.id.zone, 0, Math.round((z.oben() - 4) * px), 0, Math.round(Math.max(0, z.unten() - 4) * px));
    boolean platz = h - z.oben() - z.unten() > 20, regen = platz && o.effekte > 0 && Wetter.nass(w.c), schnee = platz && o.effekte > 0 && Wetter.schnee(w.c);
    ebene(v, regen, R.id.regen_fern, R.id.regen_fern_a, R.id.regen_fern_b, regen ? z.regenEbene(false) : null);
    ebene(v, regen && o.bewegung, R.id.regen_nah, R.id.regen_nah_a, R.id.regen_nah_b, regen ? z.regenEbene(true) : null);
    ebene(v, schnee, R.id.schnee_fern, R.id.schnee_fern_a, R.id.schnee_fern_b, schnee ? z.schneeEbene(false) : null);
    ebene(v, schnee && o.bewegung, R.id.schnee_nah, R.id.schnee_nah_a, R.id.schnee_nah_b, schnee ? z.schneeEbene(true) : null);
    ebene(v, platz && w.hitze(o.hitzeAb) > 0 && o.rand > 0 && o.bewegung, R.id.hitze, R.id.hitze_a, R.id.hitze_b, platz && w.hitze(o.hitzeAb) > 0 && o.rand > 0 ? z.hitzeEbene() : null);
    for (int f : new int[] {R.id.regen_fern, R.id.schnee_fern}) v.setInt(f, "setFlipInterval", !o.bewegung ? 86400000 : f == R.id.regen_fern ? 1100 : 14000);
    return v;
  }
  /** Tipp auf eine Seite. Zweiter Weg über ein unsichtbares Fenster, falls ein Startbildschirm den ersten nicht durchlässt. */
  private static PendingIntent weiter(Context x, Daten d, int id, int nr) {
    boolean zwei = d.p.getBoolean("tippweg", false);
    Intent i = new Intent(x, zwei ? Tipp.class : Widget.class).setAction(WEITER).putExtra("id", id).putExtra("seite", nr);
    int code = 1000 + id * 10 + nr, f = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    return zwei ? PendingIntent.getActivity(x, code, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS), f) : PendingIntent.getBroadcast(x, code, i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND), f);
  }
  static void merke(Context x, Intent i) { x.getSharedPreferences("w", Context.MODE_PRIVATE).edit().putInt("seite" + i.getIntExtra("id", 0), i.getIntExtra("seite", 0) + 1).putLong("tipp", System.currentTimeMillis()).commit(); }

  private static void ebene(RemoteViews v, boolean an, int f, int a, int b, Bitmap bild) {
    v.setViewVisibility(f, an ? View.VISIBLE : View.GONE);
    if (an) { v.setImageViewBitmap(a, bild); v.setImageViewBitmap(b, bild); }
  }
}
