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
  /** Je Seitenzahl ein eigener Wechsler: so gibt es keine doppelten Seiten, und beim Neuzeichnen bleibt die gewählte Seite stehen. */
  static final int[] WECHSLER = {R.id.seiten3, R.id.seiten4, R.id.seiten5};
  private static final int[][] SEITEN = {{R.id.seite3_0, R.id.seite3_1, R.id.seite3_2}, {R.id.seite4_0, R.id.seite4_1, R.id.seite4_2, R.id.seite4_3}, {R.id.seite5_0, R.id.seite5_1, R.id.seite5_2, R.id.seite5_3, R.id.seite5_4}};

  @Override public void onEnabled(Context x) { Auftrag.plane(x); Auftrag.sofort(x); }
  @Override public void onDisabled(Context x) { Auftrag.ende(x); }
  @Override public void onUpdate(Context x, AppWidgetManager m, int[] ids) { Auftrag.plane(x); Auftrag.sofort(x); imFaden(x); }
  @Override public void onAppWidgetOptionsChanged(Context x, AppWidgetManager m, int id, Bundle o) { imFaden(x); }
  @Override public void onReceive(Context x, Intent i) {
    if (NEU.equals(i.getAction())) { Auftrag.plane(x); Auftrag.sofort(x); }
    else if (WEITER.equals(i.getAction())) {
      RemoteViews v = new RemoteViews(x.getPackageName(), R.layout.widget); for (int f : WECHSLER) v.showNext(f);
      AppWidgetManager.getInstance(x).partiallyUpdateAppWidget(i.getIntExtra("id", 0), v);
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

  static RemoteViews baue(Context x, Daten d, Wetter w, Bitmap foto, float b, float h, int id) {
    RemoteViews v = new RemoteViews(x.getPackageName(), R.layout.widget);
    v.setOnClickPendingIntent(R.id.tipp_app, PendingIntent.getActivity(x, 1, new Intent(x, App.class), PendingIntent.FLAG_IMMUTABLE));
    v.setOnClickPendingIntent(R.id.tipp_neu, PendingIntent.getBroadcast(x, 2, new Intent(x, Widget.class).setAction(NEU).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE));
    if (w == null) { v.setTextViewText(R.id.ort, "Wetter wird geladen …"); v.setViewPadding(R.id.ortzeile, 48, 48, 0, 0); v.setViewVisibility(R.id.uhr, View.GONE); v.setInt(android.R.id.background, "setBackgroundColor", 0xFF16202B); return v; }
    float dichte = Math.min(3f, x.getResources().getDisplayMetrics().density);
    Zeichner z = new Zeichner(w, b, h, dichte, d.hell(), d.deck(), d.leiste());
    z.radius = x.getResources().getDimension(android.R.dimen.system_app_widget_background_radius) / x.getResources().getDisplayMetrics().density;
    v.setImageViewBitmap(R.id.bild, z.hintergrund(foto));
    v.setContentDescription(R.id.bild, w.ort.name + ", " + Wetter.grad(w.t) + ", " + Wetter.wort(w.c) + ". " + w.berichtKurz());
    v.setInt(android.R.id.background, "setBackgroundResource", R.drawable.rund);
    float px = x.getResources().getDisplayMetrics().density;
    // Ortszeile: Ort und laufende Uhr in der Zeit des Orts; bei Daten älter als 1 Stunde deren Stand
    v.setViewVisibility(R.id.ortzeile, z.ortSichtbar ? View.VISIBLE : View.GONE);
    boolean alt = System.currentTimeMillis() - w.geladen > Wetter.HR;
    v.setTextViewText(R.id.ort, w.ort.name + (alt ? " · Stand " + (w.tagVon(w.geladen) == w.heute ? "" : Wetter.wtag(w.tagVon(w.geladen)) + " ") + w.hm(w.geladen) : ""));
    v.setViewVisibility(R.id.uhr, alt || z.schmal ? View.GONE : View.VISIBLE);
    v.setString(R.id.uhr, "setTimeZone", w.ort.tz);
    v.setViewPadding(R.id.ortzeile, Math.round(z.ortX * px), Math.round(z.ortY * px), Math.round((z.schmal ? 8 : 46) * px), 0);
    // untere Leiste
    List<Bitmap> seiten = z.unten() > 0 ? z.seiten() : new java.util.ArrayList<>();
    PendingIntent weiter = PendingIntent.getBroadcast(x, 100 + id, new Intent(x, Widget.class).setAction(WEITER).putExtra("id", id).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    for (int k = 0; k < 3; k++) {
      boolean an = seiten.size() == k + 3;
      v.setViewVisibility(WECHSLER[k], an ? View.VISIBLE : View.GONE);
      if (an) { for (int i = 0; i < seiten.size(); i++) v.setImageViewBitmap(SEITEN[k][i], seiten.get(i)); v.setOnClickPendingIntent(WECHSLER[k], weiter); }
    }
    v.setOnClickPendingIntent(R.id.tipp_temp, PendingIntent.getActivity(x, 3, new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.wetteronline.de/regenradar" + (w.ort.bayern ? "/bayern" : ""))), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
    // Regen und Schnee: zwei Ebenen in Endlosschleife
    v.setViewPadding(R.id.zone, 0, Math.round((z.oben() - 4) * px), 0, Math.round(Math.max(0, z.unten() - 4) * px));
    boolean platz = h - z.oben() - z.unten() > 20, regen = platz && Wetter.nass(w.c), schnee = platz && Wetter.schnee(w.c);
    ebene(v, regen, R.id.regen_fern, R.id.regen_fern_a, R.id.regen_fern_b, regen ? z.regenEbene(false) : null);
    ebene(v, regen && d.bewegung(), R.id.regen_nah, R.id.regen_nah_a, R.id.regen_nah_b, regen ? z.regenEbene(true) : null);
    ebene(v, schnee, R.id.schnee_fern, R.id.schnee_fern_a, R.id.schnee_fern_b, schnee ? z.schneeEbene(false) : null);
    ebene(v, schnee && d.bewegung(), R.id.schnee_nah, R.id.schnee_nah_a, R.id.schnee_nah_b, schnee ? z.schneeEbene(true) : null);
    for (int f : new int[] {R.id.regen_fern, R.id.schnee_fern}) v.setInt(f, "setFlipInterval", !d.bewegung() ? 86400000 : f == R.id.regen_fern ? 1100 : 14000);
    return v;
  }
  private static void ebene(RemoteViews v, boolean an, int f, int a, int b, Bitmap bild) {
    v.setViewVisibility(f, an ? View.VISIBLE : View.GONE);
    if (an) { v.setImageViewBitmap(a, bild); v.setImageViewBitmap(b, bild); }
  }
}
