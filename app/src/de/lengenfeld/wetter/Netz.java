package de.lengenfeld.wetter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONObject;

/** Netzzugriff: nur HTTPS, nur diese Dienste, keine Weiterleitungen, Größe und Zeit begrenzt. */
final class Netz {
  static final Set<String> DIENSTE = new HashSet<>(Arrays.asList("api.open-meteo.com", "air-quality-api.open-meteo.com", "api.brightsky.dev",
      "api.bigdatacloud.net", "de.wikipedia.org", "commons.wikimedia.org", "upload.wikimedia.org", "thumb.wikimedia.org"));
  static final String KENNUNG = "WetterLengenfeld/1.0 (privates Android-Widget; https://github.com/education-info999/widget-wetter)";

  static byte[] hole(String adresse, int maxBytes) throws IOException {
    URL u = new URL(adresse);
    if (!"https".equals(u.getProtocol()) || !DIENSTE.contains(u.getHost()) || u.getUserInfo() != null || u.getPort() != -1) throw new IOException("Adresse nicht erlaubt");
    HttpURLConnection c = (HttpURLConnection) u.openConnection();
    try {
      c.setInstanceFollowRedirects(false);
      c.setUseCaches(false);
      c.setConnectTimeout(12000);
      c.setReadTimeout(20000);
      c.setRequestProperty("User-Agent", KENNUNG);
      int code = c.getResponseCode();
      if (code != 200) throw new IOException("HTTP " + code + " " + u.getHost());
      try (InputStream in = c.getInputStream()) {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        byte[] puffer = new byte[16384];
        for (int n; (n = in.read(puffer)) > 0; ) {
          aus.write(puffer, 0, n);
          if (aus.size() > maxBytes) throw new IOException("Antwort zu groß");
        }
        return aus.toByteArray();
      }
    } finally {
      c.disconnect();
    }
  }

  static JSONObject json(String adresse) throws Exception {
    return objekt(new String(hole(adresse, 3_000_000), StandardCharsets.UTF_8));
  }
  /** Einziger Weg, Text einzulesen: Zu tief verschachtelte Daten ergeben einen normalen Fehler statt eines Absturzes. */
  static JSONObject objekt(String s) throws Exception {
    try { return new JSONObject(s); } catch (StackOverflowError e) { throw new IOException("zu tief verschachtelt"); }
  }
  static org.json.JSONArray liste(String s) throws Exception {
    try { return new org.json.JSONArray(s); } catch (StackOverflowError e) { throw new IOException("zu tief verschachtelt"); }
  }

  static String enc(String s) {
    try { return URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return ""; }
  }

  /** Steuer- und unsichtbare Zeichen raus, dann nur Buchstaben, Ziffern und wenige Satzzeichen. */
  static String text(String v, int max) {
    if (v == null) return "";
    String s = (v.length() > 300 ? v.substring(0, 300) : v).replaceAll("[\\p{Cc}\\p{Cf}]", " ").replaceAll("[^\\p{L}\\p{N} ()\\-.,/:]", "").replaceAll("\\s+", " ").trim();
    return s.length() > max ? s.substring(0, max).trim() : s;
  }

  static double zahl(JSONObject o, String k, double a, double b, double sonst) {
    if (o == null) return sonst;
    double v = o.optDouble(k, Double.NaN);
    return Double.isNaN(v) || v < a || v > b ? sonst : v;
  }
}
