package de.lengenfeld.wetter;

import android.app.Activity;
import android.graphics.*;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;
import java.io.*;
import org.json.*;

/** Nur im Testbau: malt erfundene Wetterlagen in verschiedenen Größen als Bilder. */
public final class Probe extends Activity {
  @Override protected void onStop() { super.onStop(); if (getIntent().hasExtra("pin")) finish(); }
  private void bild(FrameLayout f, Daten d, Wetter w, Bitmap foto, float bw, float h, String n) throws Exception {
    float px = getResources().getDisplayMetrics().density; View v = Widget.baue(this, d, w, foto, bw, h, 0, true).apply(this, f); v.measure(View.MeasureSpec.makeMeasureSpec(Math.round(bw * px), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Math.round(h * px), View.MeasureSpec.EXACTLY)); v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
    Bitmap aus = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(aus)); try (OutputStream s = new FileOutputStream(new File(getExternalFilesDir(null), n + ".png"))) { aus.compress(Bitmap.CompressFormat.PNG, 100, s); }
  }
  /** Setzt ein Beispielwetter in das echte Widget auf dem Startbildschirm. */
  private void aufs(int nr) {
    new Thread(() -> { try {
      Daten d = new Daten(this); long now = java.time.Instant.parse("2026-12-22T12:00:00Z").toEpochMilli(); Wetter w = new Wetter(new Ort(), wetter(now, 2, 4, 0.2, 3, 12), null, null, now).um(now).beispiel(nr);
      android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(this);
      for (int id : m.getAppWidgetIds(new android.content.ComponentName(this, Widget.class))) { Bundle o = m.getAppWidgetOptions(id); long t = System.currentTimeMillis(); m.updateAppWidget(id, Widget.baue(this, d, w, d.foto(w), o.getInt("appWidgetMinWidth"), o.getInt("appWidgetMaxHeight"), id, true)); Log.i("Probe", "AUF " + nr + " " + o.getInt("appWidgetMinWidth") + "x" + o.getInt("appWidgetMaxHeight") + " " + (System.currentTimeMillis() - t) + " ms"); }
      } catch (Throwable e) { Log.e("Probe", "FEHLER " + nr, e); } runOnUiThread(this::finish); }).start();
  }
  static JSONObject wetter(long now, int code, double temp, double prec, int tagcode, double wind) throws Exception {
    long s = now / 1000, H = 3600, D = 86400; java.time.ZoneId z = java.time.ZoneId.of("Europe/Berlin");
    long d0 = java.time.Instant.ofEpochSecond(s).atZone(z).toLocalDate().atStartOfDay(z).toEpochSecond();
    JSONObject cur = new JSONObject().put("temperature_2m", temp).put("apparent_temperature", temp - 3).put("weather_code", code).put("is_day", 1).put("wind_speed_10m", wind).put("wind_direction_10m", 240).put("wind_gusts_10m", wind * 2).put("precipitation", prec);
    JSONObject h = new JSONObject(), d = new JSONObject(), m = new JSONObject();
    for (int i = -48; i < 30; i++) { long t = s / H * H + i * H; h.accumulate("time", t).accumulate("temperature_2m", temp + 2 * Math.sin(i / 4.0)).accumulate("precipitation_probability", prec > 0 ? 80 : 5).accumulate("weather_code", code).accumulate("precipitation", prec).accumulate("snow_depth", temp < 0 ? 0.05 : 0).accumulate("wind_gusts_10m", wind * 2); }
    int[] c = {3, 2, 61, 1, 2, 3, 80, tagcode, 2, 61, 0, 71, 95, 45};
    java.time.LocalDate basis = java.time.Instant.ofEpochSecond(s).atZone(z).toLocalDate(); int doy = basis.getDayOfYear(); double dl = (12 + 4.1 * Math.sin(2 * Math.PI * (doy - 80) / 365)) * 3600;
    for (int i = -7; i < 7; i++) { long t = basis.plusDays(i).atStartOfDay(z).toEpochSecond(); long mitte = java.time.LocalDate.ofEpochDay(basis.toEpochDay() + i).toEpochDay() * D + 11 * H + 1000; d.accumulate("time", t).accumulate("weather_code", c[i + 7]).accumulate("temperature_2m_max", temp + 3 + i % 3).accumulate("temperature_2m_min", temp - 5 + i % 2).accumulate("precipitation_probability_max", 40).accumulate("precipitation_sum", prec).accumulate("snowfall_sum", 0).accumulate("wind_gusts_10m_max", 30).accumulate("sunrise", (long) (mitte - dl / 2)).accumulate("sunset", (long) (mitte + dl / 2)).accumulate("daylight_duration", dl + i * 90).accumulate("uv_index_max", 3); }
    for (int i = 0; i < 9; i++) m.accumulate("time", s / 900 * 900 + i * 900).accumulate("precipitation", prec / 4);
    return new JSONObject().put("timezone", "Europe/Berlin").put("current", cur).put("hourly", h).put("daily", d).put("minutely_15", m);
  }
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b); FrameLayout f = new FrameLayout(this); setContentView(f);
    if (getIntent().hasExtra("pin")) { android.appwidget.AppWidgetManager.getInstance(this).requestPinAppWidget(new android.content.ComponentName(this, Widget.class), null, null); return; }
    if (getIntent().hasExtra("nr")) { aufs(getIntent().getIntExtra("nr", 0)); return; }
    Object[][] l = {
      {"01_daheim_heute", "2026-12-22T14:00:00Z", 2, 4.0, 0.0, 374f, 204f, true}, {"02_schnee", "2027-01-15T11:00:00Z", 73, -4.0, 0.8, 374f, 204f, true}, {"03_regen", "2027-10-10T11:00:00Z", 63, 11.0, 2.0, 374f, 204f, true},
      {"04_nacht", "2027-07-16T21:30:00Z", 0, 17.0, 0.0, 374f, 204f, true}, {"05_ort", "2027-07-16T10:00:00Z", 1, 27.0, 0.0, 374f, 204f, false}, {"06_gewitter", "2027-07-16T15:00:00Z", 95, 31.0, 4.0, 374f, 204f, false},
      {"07_gross", "2027-05-04T17:40:00Z", 2, 14.0, 0.0, 374f, 419f, true}, {"08_klein", "2027-05-04T09:00:00Z", 45, 9.0, 0.0, 179f, 204f, true}, {"09_flach", "2026-12-22T14:00:00Z", 3, 1.0, 0.0, 374f, 100f, false}, {"10_schmal", "2027-04-04T14:00:00Z", 61, 0.5, 1.0, 270f, 180f, true},
      {"11_drei_grad", "2026-12-22T14:00:00Z", 3, 3.0, 0.0, 374f, 204f, true}, {"12_heute_abend", "2026-12-22T18:00:00Z", 3, 3.0, 0.0, 374f, 204f, true}, {"13_daemmerung", "2026-12-22T15:35:00Z", 2, 3.0, 0.0, 374f, 204f, true}, {"14_minus8", "2027-01-15T19:00:00Z", 0, -8.0, 0.0, 374f, 204f, true}, {"15_mittag", "2027-07-10T11:00:00Z", 1, 32.0, 0.0, 374f, 204f, true}, {"17_minus12_tag", "2027-01-15T11:00:00Z", 1, -12.0, 0.0, 374f, 204f, true}, {"16_ort_nacht", "2027-07-10T21:30:00Z", 2, 18.0, 0.0, 374f, 204f, false}};
    Daten d = new Daten(this); d.p.edit().clear().commit();
    try {
      for (Object[] x : l) {
        long now = java.time.Instant.parse((String) x[1]).toEpochMilli(); Ort o = new Ort(); boolean heim = (Boolean) x[7];
        if (!heim) { o.daheim = false; o.name = x[0].equals("09_flach") ? "Rothenburg o.d. Tauber" : "München"; o.lat = 48.13; o.lon = 11.57; }
        JSONObject dwd = x[0].equals("06_gewitter") ? new JSONObject("{\"alerts\":[{\"status\":\"actual\",\"event_de\":\"SCHWERES GEWITTER mit HEFTIGEM STARKREGEN\",\"severity\":\"severe\",\"onset\":\"2027-07-16T13:00:00+00:00\",\"expires\":\"2027-07-16T19:00:00+00:00\"}]}") : null;
        Wetter w = new Wetter(o, wetter(now, (Integer) x[2], (Double) x[3], (Double) x[4], (Integer) x[2], 18), null, dwd, now).um(now);
        Bitmap foto = heim ? BitmapFactory.decodeStream(getAssets().open(w.dorffoto() + ".jpg")) : x[0].equals("09_flach") ? null : BitmapFactory.decodeStream(getAssets().open("muenchen.jpg"));
        float px = getResources().getDisplayMetrics().density, bw = (Float) x[5], h = (Float) x[6];
        View v = Widget.baue(this, d, w, foto, bw, h, 0, true).apply(this, f);
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.round(bw * px), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Math.round(h * px), View.MeasureSpec.EXACTLY)); v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        Bitmap aus = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(aus));
        v.setClipToOutline(true); try (OutputStream s = new FileOutputStream(new File(getExternalFilesDir(null), x[0] + ".png"))) { aus.compress(Bitmap.CompressFormat.PNG, 100, s); }
        int k = 0; for (Bitmap s : new Zeichner(w, bw, h, px, d.optik()).seiten()) try (OutputStream a = new FileOutputStream(new File(getExternalFilesDir(null), x[0] + "_seite" + k++ + ".png"))) { Bitmap g = Bitmap.createBitmap(s.getWidth(), s.getHeight(), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(g); c.drawColor(0xFF16202B); c.drawBitmap(s, 0, 0, null); g.compress(Bitmap.CompressFormat.PNG, 100, a); }
      }
      // ohne Grafikkarte: ruhigeres, aber vollständiges Bild
      Szene.ohneGrafik = true; for (int nr : new int[] {4, 7, 10, 13, 16, 18}) { long now = java.time.Instant.parse("2026-12-22T12:00:00Z").toEpochMilli(); Wetter w = new Wetter(new Ort(), wetter(now, 2, 4, 0.2, 3, 12), null, null, now).um(now).beispiel(nr); bild(f, d, w, d.foto(w), 374, 204, "ohne" + nr); } Szene.ohneGrafik = false;
      // Einstellungen an den Anschlägen: darf nie abstürzen, Text darf nicht überlaufen
      long now = java.time.Instant.parse("2027-01-15T11:00:00Z").toEpochMilli(); int nr = 0;
      for (int k = 0; k < 9; k++) {
        android.content.SharedPreferences.Editor e = d.p.edit().clear(); boolean hoch = k % 2 == 0;
        if (k < 2) for (String s : "hell deck farbe nacht ausschnitt leiste tiefe ecken schrift temp rand breite adern frostab hitzeab effekte nebel e_regen e_tropfen e_beschlag e_schnee e_hagel e_gewitter e_wind e_sonne e_bogen e_eis e_hitze e_natur e_leben e_rauch".split(" ")) e.putFloat(s, hoch ? 1000 : -1000);
        if (k == 0) e.putInt("art", 3).putInt("staerke", 2).putInt("textfarbe", 3).putInt("akzent", 4).putInt("foto", 99);
        if (k == 1) for (String s : "fenster licht sterne bogen uhr countdown dwdan frostan pollenan uvan hinweise tage bericht sonne stunden tipps bewegung".split(" ")) e.putBoolean(s, false);
        if (k >= 2 && k < 5) App.vorlage(e, k - 1);
        if (k >= 5) e.putInt("art", k - 4).putFloat("schrift", 1.25f).putFloat("tiefe", 1.6f).putInt("akzent", k - 3);
        e.commit(); Wetter w = new Wetter(new Ort(), wetter(now, 3, -12, 0.0, 3, 18), null, null, now).um(now); w.beispiel(new int[] {5, 14, 17, 7, 11, 8, 15, 18, 9}[k]);
        float px = getResources().getDisplayMetrics().density; View v = Widget.baue(this, d, w, d.foto(w), 374, 204, 0, true).apply(this, f);
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.round(374 * px), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(Math.round(204 * px), View.MeasureSpec.EXACTLY)); v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        Bitmap aus = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888); v.draw(new Canvas(aus)); try (OutputStream s = new FileOutputStream(new File(getExternalFilesDir(null), "e" + k + ".png"))) { aus.compress(Bitmap.CompressFormat.PNG, 100, s); }
        nr = 0; for (Bitmap s : new Zeichner(w, 374, 204, px, d.optik()).seiten()) try (OutputStream a = new FileOutputStream(new File(getExternalFilesDir(null), "e" + k + "_seite" + nr++ + ".png"))) { Bitmap g = Bitmap.createBitmap(s.getWidth(), s.getHeight(), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(g); c.drawColor(0xFF16202B); c.drawBitmap(s, 0, 0, null); g.compress(Bitmap.CompressFormat.PNG, 100, a); }
      }
      d.p.edit().clear().commit();
      // Prüfungen zur Sicherheit: kaputte und präparierte Eingaben
      StringBuilder tief = new StringBuilder(); for (int i = 0; i < 200000; i++) tief.append("[");
      for (String s : new String[] {"", "{}", "null", "x;y;z|1;1", "NaN;NaN;" + System.currentTimeMillis(), "0.5;0.5;99999999999999999", tief.toString()}) try { d.p.edit().putString("wisch0", s).commit(); if (!d.wischen(0).isEmpty()) Log.e("Probe", "FEHLER Wischstelle angenommen: " + s.length()); d.p.edit().putString("wetter", s).putString("ort", s).putString("fotos", s).commit(); d.wetter(); d.ort(); d.fotoAnzahl(); d.status(); } catch (Throwable t) { Log.e("Probe", "FEHLER Eingabe " + s.length() + " " + t.getClass()); }
      try { Netz.objekt(tief.toString()); } catch (Throwable t) { Log.i("Probe", "Netzantwort: " + t.getMessage()); }
      d.p.edit().clear().commit();
      for (String u : new String[] {"http://api.open-meteo.com/", "https://api.open-meteo.com.evil.example/", "https://evil.example/", "https://x@api.open-meteo.com/", "https://api.open-meteo.com:444/", "file:///data/data/de.lengenfeld.wetter/shared_prefs/w.xml"}) try { Netz.hole(u, 10); Log.e("Probe", "FEHLER Adresse durchgelassen: " + u); } catch (IOException t) { Log.i("Probe", "gesperrt: " + t.getMessage()); }
      Log.i("Probe", "FERTIG");
    } catch (Throwable e) { Log.e("Probe", "FEHLER", e); }
  }
}
