package de.lengenfeld.wetter;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.json.JSONArray;

/** Geprüfte Fotoliste in der App: Städte (über die Wikidata-Nummer) und besondere Orte (Umkreis in km). Verglichen wird nur auf dem Handy. */
final class Platz {
  private static JSONArray liste;

  private static synchronized JSONArray liste(Context x) {
    if (liste == null) try (InputStream i = x.getAssets().open("orte.json")) {
      ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] p = new byte[16384];
      for (int n; (n = i.read(p)) > 0; ) b.write(p, 0, n);
      liste = Netz.liste(b.toString("UTF-8"));
    } catch (Exception e) { liste = new JSONArray(); }
    return liste;
  }

  /** Setzt Name und festes Foto: Im Landkreis zählen nur Seen, das Wetter bleibt von Lengenfeld. */
  static Ort setze(Context x, Ort o, double lat, double lon, boolean besondere) {
    if (o.basis.isEmpty()) o.basis = o.name;
    o.name = o.basis; o.fest = "";
    JSONArray l = liste(x), treffer = null; double kleinster = 1e9;
    for (int i = 0; besondere && i < l.length(); i++) {
      JSONArray e = l.optJSONArray(i); double r = e == null ? 0 : e.optDouble(3, 0);
      if (r <= 0 || r >= kleinster || (o.daheim && !"s".equals(e.optString(4)))) continue;
      if (Math.hypot((lat - e.optDouble(1)) * 111.2, (lon - e.optDouble(2)) * 111.2 * Math.cos(Math.toRadians(lat))) < r) { treffer = e; kleinster = r; }
    }
    for (int k = 0; treffer == null && !o.daheim && k < o.ids.size(); k++) for (int i = 0; i < l.length(); i++) {
      JSONArray e = l.optJSONArray(i); if (e != null && e.optDouble(3, 0) == 0 && e.optString(5).equals(o.ids.get(k))) { treffer = e; break; }
    }
    if (treffer != null) { o.fest = treffer.optString(6); if ("s".equals(treffer.optString(4)) || "b".equals(treffer.optString(4))) o.name = Ort.kurz(Netz.text(treffer.optString(0), 28)); }
    o.am = System.currentTimeMillis();
    return o;
  }

  /** Adresse und Urheber zum festen Foto, oder null, wenn der Eintrag nicht (mehr) in der Liste steht. */
  static Foto foto(Context x, String fest) {
    JSONArray l = liste(x);
    for (int i = 0; !fest.isEmpty() && i < l.length(); i++) {
      JSONArray e = l.optJSONArray(i); if (e == null || !fest.equals(e.optString(6))) continue;
      Foto f = new Foto(); f.url = Foto.adresse((fest.startsWith("thumb/") ? "https://thumb" : "https://upload") + ".wikimedia.org/wikipedia/commons/" + fest); f.von = "Foto: " + Netz.text(e.optString(7), 80); return f.url == null ? null : f;
    }
    return null;
  }
}
