package de.lengenfeld.wetter;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.location.LocationManager;
import android.os.CancellationSignal;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONArray;
import org.json.JSONObject;

/** Speicher, Standort und Aktualisierung. Alles bleibt auf dem Handy, außer den Anfragen in Netz. */
final class Daten {
  static final Object SPERRE = new Object();
  final Context x;
  final SharedPreferences p;
  Daten(Context x) { this.x = x.getApplicationContext(); p = this.x.getSharedPreferences("w", Context.MODE_PRIVATE); }

  Optik optik() { return new Optik(p); }
  boolean folgen() { return p.getBoolean("folgen", true); }

  boolean darf(String r) { return x.checkSelfPermission(r) == PackageManager.PERMISSION_GRANTED; }
  boolean darfOrt() { return darf(Manifest.permission.ACCESS_COARSE_LOCATION); }
  boolean darfImmer() { return darfOrt() && darf(Manifest.permission.ACCESS_BACKGROUND_LOCATION); }

  Ort ort() { return Ort.laden(p.getString("ort", "")); }

  Wetter wetter() {
    try {
      String poll = p.getString("pollen", null), dwd = p.getString("dwd", null);
      return new Wetter(ort(), new JSONObject(p.getString("wetter", "")), poll == null ? null : new JSONObject(poll), dwd == null ? null : new JSONObject(dwd), p.getLong("geladen", 0)).um(System.currentTimeMillis());
    } catch (Exception e) { return null; }
  }

  private Location position() {
    LocationManager m = x.getSystemService(LocationManager.class);
    if (m == null || !m.isLocationEnabled()) { p.edit().putString("lage", "aus").apply(); return null; }
    Location beste = null;
    try {
      for (String a : new String[] {LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
        if (!m.hasProvider(a) || !m.isProviderEnabled(a)) continue;
        if (a.equals(LocationManager.GPS_PROVIDER) && !darf(Manifest.permission.ACCESS_FINE_LOCATION)) continue;
        CountDownLatch fertig = new CountDownLatch(1);
        AtomicReference<Location> r = new AtomicReference<>();
        CancellationSignal ende = new CancellationSignal();
        m.getCurrentLocation(a, ende, Runnable::run, l -> { r.set(l); fertig.countDown(); });
        if (!fertig.await(a.equals(LocationManager.GPS_PROVIDER) ? 25 : 12, TimeUnit.SECONDS)) ende.cancel();
        android.util.Log.i("Wetter", a + ": " + (r.get() == null ? "kein neuer Wert" : "Wert, " + Math.round(r.get().getAccuracy()) + " m, " + (System.currentTimeMillis() - r.get().getTime()) / 1000 + " s alt"));
        if (brauchbar(r.get(), 10)) return r.get();
        Location l = m.getLastKnownLocation(a);
        if (brauchbar(l, 120) && (beste == null || l.getTime() > beste.getTime())) beste = l;
      }
    } catch (SecurityException | InterruptedException e) { /* dann ohne */ }
    return beste;
  }
  private static boolean brauchbar(Location l, int minuten) { return l != null && System.currentTimeMillis() - l.getTime() < minuten * Wetter.MIN && (!l.hasAccuracy() || l.getAccuracy() < 5000); }

  private Ort bestimme(Ort alt) {
    if (!folgen()) return Ort.heim();
    if (!darfOrt()) { p.edit().putString("lage", "verboten").apply(); return Ort.heim(); }
    Location l = position();
    if (l == null) { if (!"aus".equals(p.getString("lage", ""))) p.edit().putString("lage", "leer").apply(); return alt.daheim || System.currentTimeMillis() - alt.am > 24 * Wetter.HR ? Ort.heim() : alt; }
    p.edit().putString("lage", "ok").apply();
    if (Ort.imKreis(l.getLatitude(), l.getLongitude())) return Ort.heim();
    if (!alt.daheim && !alt.offen && alt.km(l.getLatitude(), l.getLongitude()) < 1.5) { alt.am = System.currentTimeMillis(); return alt; }
    return Ort.suche(l.getLatitude(), l.getLongitude());
  }

  /** Standort, Wetter und Foto auffrischen und alle Widgets neu malen. Läuft nie im Hauptfaden. */
  boolean auffrischen(boolean jetzt) {
    synchronized (SPERRE) {
      boolean gut = true;
      long start = System.currentTimeMillis();
      try {
        Ort alt = ort(), o = bestimme(alt);
        boolean neu = !o.key().equals(alt.key()) || !p.contains("wetter");
        if (jetzt || neu || System.currentTimeMillis() - p.getLong("geladen", 0) > Math.max(15, Math.min(180, p.getInt("neualle", 25))) * Wetter.MIN) {
          JSONObject w;
          try { w = Netz.json(Wetter.adresseWetter(o)); } catch (java.io.IOException e) { Thread.sleep(1500); w = Netz.json(Wetter.adresseWetter(o)); }   // ein kurzer Aussetzer kostet nicht gleich den ganzen Durchgang
          JSONObject poll = still(Wetter.adressePollen(o)), dwd = still(Wetter.adresseDwd(o));
          long t = System.currentTimeMillis();
          new Wetter(o, w, poll, dwd, t);   // prüft das Format und setzt die Zeitzone des Orts; erst dann wird gewechselt
          SharedPreferences.Editor e = p.edit().putString("ort", o.speichern().toString()).putString("wetter", w.toString()).putLong("geladen", t);
          if (poll != null) e.putString("pollen", poll.toString()); else if (neu) e.remove("pollen");
          if (dwd != null) e.putString("dwd", dwd.toString()); else if (neu) e.remove("dwd");
          e.commit();
        } else if (!o.daheim) p.edit().putString("ort", o.speichern().toString()).commit();
      } catch (Exception e) { gut = false; android.util.Log.w("Wetter", "Laden: " + e.getClass().getSimpleName()); /* ohne Meldungstext, der könnte Ortsdaten enthalten */ }
      Widget.alle(x);
      Meldung.pruefe(this);
      Ort o = ort();
      android.util.Log.i("Wetter", "Stand " + (o.daheim ? "daheim" : "unterwegs") + ", Standort " + p.getString("lage", "") + ", gut " + gut + ", " + (System.currentTimeMillis() - start) + " ms");
      if (!o.daheim && !o.offen && !fotoKey(o).equals(p.getString("fotokey", ""))) {
        try {
          List<Foto> l = Foto.suche(o);
          JSONArray a = new JSONArray();
          for (Foto f : l) a.put(new JSONObject().put("url", f.url).put("von", f.von));
          p.edit().putString("fotos", a.toString()).putInt("fotonr", 0).commit();
          if (l.isEmpty()) { fotoDatei().delete(); p.edit().putString("fotokey", fotoKey(o)).putString("fotovon", "").commit(); }
          else for (int i = 0; i < l.size() && !nimmFoto(o, i); i++) { /* nächstes probieren */ }
        } catch (Exception e) { gut = false; }
        Widget.alle(x);
      }
      return gut;
    }
  }
  private static JSONObject still(String u) { try { return Netz.json(u); } catch (Exception e) { return null; } }
  /** Innerhalb derselben Gemeinde bleibt das Foto. */
  static String fotoKey(Ort o) { return o.daheim ? "heim" : o.name + (o.ids.isEmpty() ? o.key() : o.ids.get(0)); }

  int fotoAnzahl() { try { return new JSONArray(p.getString("fotos", "[]")).length(); } catch (Exception e) { return 0; } }
  boolean nimmFoto(Ort o, int i) {
    try {
      JSONObject f = new JSONArray(p.getString("fotos", "[]")).getJSONObject(i);
      String u = Foto.adresse(f.getString("url"));
      if (u == null) return false;
      byte[] b = Netz.hole(u, 8_000_000);
      BitmapFactory.Options m = new BitmapFactory.Options(); m.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(b, 0, b.length, m);
      if (m.outWidth < 600 || m.outWidth > 8000 || m.outHeight > 8000 || m.outHeight < 200) return false;
      File neu = new File(x.getFilesDir(), "ort.tmp");
      try (FileOutputStream a = new FileOutputStream(neu)) { a.write(b); }
      if (!neu.renameTo(fotoDatei())) return false;
      return p.edit().putString("fotokey", fotoKey(o)).putInt("fotonr", i).putString("fotovon", Netz.text(f.optString("von"), 90)).commit();
    } catch (Exception e) { return false; }
  }
  File fotoDatei() { return new File(x.getFilesDir(), "ort.jpg"); }

  Bitmap foto(Wetter w) {
    try {
      BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.ARGB_8888;
      if (w.ort.daheim) try (InputStream i = x.getAssets().open((optik().foto > 0 ? Optik.FOTOS[optik().foto] : w.dorffoto()) + ".jpg")) { return BitmapFactory.decodeStream(i, null, o); }
      return fotoKey(w.ort).equals(p.getString("fotokey", "")) && fotoDatei().exists() ? klein(fotoDatei().getPath(), o) : null;
    } catch (Exception e) { return null; }
  }

  /** Große Bilder werden schon beim Öffnen verkleinert, damit ein Riesenfoto nicht den Speicher füllt. */
  private static Bitmap klein(String pfad, BitmapFactory.Options o) {
    o.inJustDecodeBounds = true; BitmapFactory.decodeFile(pfad, o); o.inSampleSize = 1;
    while ((long) o.outWidth * o.outHeight / ((long) o.inSampleSize * o.inSampleSize) > 5_000_000L) o.inSampleSize *= 2;
    o.inJustDecodeBounds = false; return BitmapFactory.decodeFile(pfad, o);
  }

  String status() {
    StringBuilder b = new StringBuilder();
    Wetter w = wetter(); Ort o = ort();
    b.append(o.daheim ? "Lengenfeld (im Landkreis)" : o.name).append(w == null ? " · noch keine Daten" : " · Stand " + w.hm(w.geladen));
    String l = p.getString("lage", "");
    if (folgen()) b.append("\n").append(!darfOrt() ? "Standort ist noch nicht erlaubt" : !darfImmer() ? "Standort nur bei geöffneter App erlaubt, fürs Widget bitte „Immer zulassen“" : l.equals("aus") ? "Der Standort ist am Handy ausgeschaltet" : l.equals("leer") ? "Gerade kein genauer Standort" : "Standort läuft automatisch");
    if (!o.daheim && !p.getString("fotovon", "").isEmpty()) b.append("\n").append(p.getString("fotovon", ""));
    long t = p.getLong("tipp", 0);
    if (w != null && System.currentTimeMillis() - t < 10 * Wetter.MIN) b.append("\nLetzter Tipp auf die untere Leiste: ").append(w.hm(t));
    return b.toString();
  }
}
