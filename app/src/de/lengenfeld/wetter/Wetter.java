package de.lengenfeld.wetter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/** Wetterdaten und Auswertung, dieselbe Logik wie im Claude-Widget und in der Desktop-App. */
final class Wetter {
  static final long HR = 3600000L, MIN = 60000L;
  static final String[] WT = {"So", "Mo", "Di", "Mi", "Do", "Fr", "Sa"}, RICHT = {"N", "NO", "O", "SO", "S", "SW", "W", "NW"};

  static final class Tag { long day; int c; double hi, lo, pp, ps, sn, gust, dl, uv; long rise, set; }
  static final class Stunde { long at; double t, pp, p, sd = Double.NaN, g = Double.NaN; int c; }
  static final class Hinweis { String t; int farbe; Hinweis(String t, int farbe) { this.t = t; this.farbe = farbe; } }
  static final class Warnung { String text; int stufe; long ab, bis; }

  final Ort ort;
  final ZoneId zone;
  final List<Tag> tage = new ArrayList<>();
  final List<Stunde> stunden = new ArrayList<>();
  final List<long[]> min15 = new ArrayList<>();   // Ende der Viertelstunde, Menge in 1/100 mm
  final Map<Long, Double> pollen = new HashMap<>();
  final List<Warnung> warnungen = new ArrayList<>();
  double curT, curTa, wind, richtung = Double.NaN, boe, prec;
  int curC;
  boolean curTag;
  long geladen;

  // ausgewertet für den Zeitpunkt "now"
  long now, heute;
  int ti, c;
  double t, ta, sd = Double.NaN, frost, hitze, pollenHeute;
  boolean nacht;
  double lichtFest = Double.NaN;   // nur für die Vorschau in den Einstellungen
  Tag td;
  int akzent;

  // ---------- Laden ----------
  static String adresseWetter(Ort o) {
    return "https://api.open-meteo.com/v1/forecast?" + stelle(o) + "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m,wind_direction_10m,wind_gusts_10m,precipitation"
        + "&hourly=temperature_2m,precipitation_probability,weather_code,precipitation,snow_depth,wind_gusts_10m&past_hours=48&forecast_hours=30&minutely_15=precipitation&past_minutely_15=1&forecast_minutely_15=8"
        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,precipitation_sum,snowfall_sum,wind_gusts_10m_max,sunrise,sunset,daylight_duration,uv_index_max&past_days=7&forecast_days=7";
  }
  static String adressePollen(Ort o) { return "https://air-quality-api.open-meteo.com/v1/air-quality?" + stelle(o) + "&hourly=grass_pollen&past_days=1&forecast_days=6"; }
  static String adresseDwd(Ort o) { return String.format(Locale.ROOT, "https://api.brightsky.dev/alerts?lat=%.3f&lon=%.3f", o.lat, o.lon); }
  private static String stelle(Ort o) { return String.format(Locale.ROOT, "latitude=%.3f&longitude=%.3f&timezone=%s&timeformat=unixtime", o.lat, o.lon, o.daheim ? "Europe%2FBerlin" : "auto"); }

  private static final Set<Integer> CODES = new HashSet<>(Arrays.asList(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99));
  private static int code(double v) { int c = Double.isNaN(v) ? 3 : (int) v; return CODES.contains(c) ? c : 3; }
  private static double z(JSONObject o, String k, int i, double a, double b, double sonst) {
    JSONArray l = o == null ? null : o.optJSONArray(k);
    double v = l == null ? Double.NaN : l.optDouble(i, Double.NaN);
    return Double.isNaN(v) || v < a || v > b ? sonst : v;
  }

  Wetter(Ort ort, JSONObject x, JSONObject poll, JSONObject dwd, long geladen) throws Exception {
    this.ort = ort;
    if (!ort.daheim) ort.tz = Ort.zone(x.optString("timezone"), ort.tz);
    zone = ZoneId.of(ort.tz);
    this.geladen = geladen;
    JSONObject cur = x.getJSONObject("current"), d = x.getJSONObject("daily"), h = x.optJSONObject("hourly"), m = x.optJSONObject("minutely_15");
    curT = Netz.zahl(cur, "temperature_2m", -60, 60, Double.NaN);
    if (Double.isNaN(curT)) throw new Exception("Format");
    curTa = Netz.zahl(cur, "apparent_temperature", -80, 70, curT);
    curC = code(cur.optDouble("weather_code"));
    curTag = cur.optInt("is_day", 1) != 0;
    wind = Netz.zahl(cur, "wind_speed_10m", 0, 400, 0);
    richtung = Netz.zahl(cur, "wind_direction_10m", 0, 360, Double.NaN);
    boe = Netz.zahl(cur, "wind_gusts_10m", 0, 500, 0);
    prec = Netz.zahl(cur, "precipitation", 0, 500, 0);
    int n = d.getJSONArray("time").length();
    for (int i = 0; i < Math.min(16, n); i++) {
      double at = z(d, "time", i, 1e9, 4e9, Double.NaN);
      if (Double.isNaN(at)) continue;
      Tag g = new Tag();
      g.day = tagVon((long) at * 1000);
      g.c = code(z(d, "weather_code", i, 0, 99, 3));
      g.hi = z(d, "temperature_2m_max", i, -60, 60, curT); g.lo = z(d, "temperature_2m_min", i, -60, 60, curT);
      g.pp = z(d, "precipitation_probability_max", i, 0, 100, 0); g.ps = z(d, "precipitation_sum", i, 0, 1000, 0); g.sn = z(d, "snowfall_sum", i, 0, 1000, 0);
      g.gust = z(d, "wind_gusts_10m_max", i, 0, 500, 0); g.rise = (long) z(d, "sunrise", i, 1e9, 4e9, 0) * 1000; g.set = (long) z(d, "sunset", i, 1e9, 4e9, 0) * 1000;
      g.dl = z(d, "daylight_duration", i, 0, 86400, 0); g.uv = z(d, "uv_index_max", i, 0, 20, 0);
      tage.add(g);
    }
    if (tage.size() < 3) throw new Exception("Format");
    JSONArray ht = h == null ? null : h.optJSONArray("time");
    for (int i = 0; ht != null && i < Math.min(80, ht.length()); i++) {
      double at = z(h, "time", i, 1e9, 4e9, Double.NaN), te = z(h, "temperature_2m", i, -60, 60, Double.NaN);
      if (Double.isNaN(at) || Double.isNaN(te)) continue;
      Stunde s = new Stunde();
      s.at = (long) at * 1000; s.t = te; s.pp = z(h, "precipitation_probability", i, 0, 100, 0); s.p = z(h, "precipitation", i, 0, 500, 0);
      s.sd = z(h, "snow_depth", i, 0, 10, Double.NaN); s.g = z(h, "wind_gusts_10m", i, 0, 500, Double.NaN); s.c = code(z(h, "weather_code", i, 0, 99, 3));
      stunden.add(s);
    }
    JSONArray mt = m == null ? null : m.optJSONArray("time");
    for (int i = 0; mt != null && i < Math.min(12, mt.length()); i++) min15.add(new long[] {(long) z(m, "time", i, 1e9, 4e9, 0) * 1000, Math.round(z(m, "precipitation", i, 0, 500, 0) * 100)});
    JSONObject ph = poll == null ? null : poll.optJSONObject("hourly");
    JSONArray pt = ph == null ? null : ph.optJSONArray("time");
    for (int i = 0; pt != null && i < Math.min(200, pt.length()); i++) {
      double at = z(ph, "time", i, 1e9, 4e9, Double.NaN), v = z(ph, "grass_pollen", i, 0, 10000, Double.NaN);
      if (!Double.isNaN(at) && !Double.isNaN(v)) { long k = tagVon((long) at * 1000); Double w = pollen.get(k); pollen.put(k, w == null ? v : Math.max(w, v)); }
    }
    JSONArray al = dwd == null ? null : dwd.optJSONArray("alerts");
    for (int i = 0; al != null && i < Math.min(12, al.length()); i++) {
      JSONObject a = al.optJSONObject(i);
      if (a == null || !"actual".equalsIgnoreCase(a.optString("status", "actual"))) continue;
      Warnung w = new Warnung();
      w.text = Netz.text(a.optString("event_de"), 48);
      if (w.text.isEmpty() || w.text.equals("null")) continue;
      w.stufe = Math.max(0, Arrays.asList("minor", "moderate", "severe", "extreme").indexOf(a.optString("severity")));
      w.ab = zeit(a.optString("onset"), 0); w.bis = zeit(a.optString("expires"), geladen + 12 * HR);
      warnungen.add(w);
    }
  }
  private static long zeit(String s, long sonst) { try { return java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli(); } catch (Exception e) { return sonst; } }

  // ---------- Zeit ----------
  ZonedDateTime zdt(long ms) { return Instant.ofEpochMilli(ms).atZone(zone); }
  long tagVon(long ms) { return zdt(ms).toLocalDate().toEpochDay(); }
  static LocalDate datum(long day) { return LocalDate.ofEpochDay(day); }
  static String wtag(long day) { return WT[datum(day).getDayOfWeek().getValue() % 7]; }
  String hm(long ms) { ZonedDateTime z = zdt(ms); return String.format(Locale.ROOT, "%02d:%02d", z.getHour(), z.getMinute()); }
  int stunde(long ms) { return zdt(ms).getHour(); }
  String uhr(long ms) { String s = hm(ms); return s.equals("00:00") ? "Mitternacht" : s.endsWith(":00") ? Integer.parseInt(s.substring(0, 2)) + " Uhr" : s.replaceFirst("^0", "") + " Uhr"; }
  String wann(long at, boolean bis) {
    long d = tagVon(at) - heute; String u = uhr(at);
    if (d <= 0) return u;
    if (u.equals("Mitternacht")) return d == 1 ? u : "morgen 24 Uhr";
    if (d >= 2) return "übermorgen " + u;
    return !bis || stunde(at) >= stunde(now) ? "morgen " + u : u;
  }

  // ---------- Wörter ----------
  static boolean schnee(int c) { return (c >= 71 && c <= 77) || c == 85 || c == 86; }
  static boolean hagel(int c) { return c == 96 || c == 99; }
  static boolean nass(int c) { return (c >= 51 && c <= 67) || (c >= 80 && c <= 82) || c >= 95; }
  static boolean gefrierend(int c) { return c == 56 || c == 57 || c == 66 || c == 67; }
  static String wort(int c) {
    return c == 0 ? "Klar" : c == 1 ? "Überwiegend klar" : c == 2 ? "Teils bewölkt" : c == 3 ? "Bedeckt" : c <= 48 ? "Nebel" : gefrierend(c) ? "Gefrierender Regen" : c <= 57 ? "Nieselregen" : c <= 67 ? "Regen" : c <= 77 ? "Schnee" : c <= 82 ? "Schauer" : c <= 86 ? "Schneeschauer" : hagel(c) ? "Hagelgewitter" : "Gewitter";
  }
  static String imSatz(int c) { return c <= 3 ? wort(c).toLowerCase(Locale.GERMAN) : c <= 48 ? "neblig" : gefrierend(c) ? "gefrierender Regen" : wort(c); }
  static String grad(double v) { long n = Math.round(v); return (n < 0 ? "\u2212" + -n : String.valueOf(n)) + "°"; }
  static String mm(double v) { return (v < 10 ? String.valueOf(Math.round(v * 10) / 10.0).replaceFirst("\\.0$", "").replace('.', ',') : String.valueOf(Math.round(v))) + "\u00a0mm"; }

  static final int A_FROST = 0xFFA6E8FF, A_HITZE = 0xFFFFAE6B, A_NACHT = 0xFFB3B2FF, A_SCHNEE = 0xFFD2E8FF;
  static int artFarbe(int c) { return c <= 1 ? 0xFFFFCF6B : c == 2 ? 0xFF8FD3FF : c == 3 ? 0xFFB4C6DA : c <= 48 ? 0xFFC8D1DB : schnee(c) ? A_SCHNEE : c >= 95 ? 0xFF9DBBE0 : 0xFF5CC8FF; }

  // ---------- Auswertung ----------
  private double tAt(long at) {
    Stunde a = null;
    for (Stunde s : stunden) { if (s.at <= at) a = s; else return a != null ? a.t + (s.t - a.t) * (at - a.at) / (s.at - a.at) : s.at - at < HR ? s.t : Double.NaN; }
    return a != null && at - a.at < HR ? a.t : Double.NaN;
  }
  private Stunde naechste(long at) { Stunde b = null; for (Stunde s : stunden) if (b == null || Math.abs(s.at - at) < Math.abs(b.at - at)) b = s; return b; }

  Wetter um(long jetzt) {
    now = jetzt; heute = tagVon(now);
    ti = 0;
    for (int i = 0; i < tage.size(); i++) if (tage.get(i).day <= heute) ti = i;
    long alter = Math.max(0, now - geladen);
    double tn = tAt(now), tf = tAt(geladen);
    Stunde hn = naechste(now);
    t = Double.isNaN(tn) ? curT : tn + (Double.isNaN(tf) ? 0 : (curT - tf) * Math.max(0, 1 - (double) alter / HR));
    c = alter <= 30 * MIN || hn == null || Math.abs(hn.at - now) > HR ? curC : hn.c;
    td = tage.get(ti);
    nacht = td.rise > 0 ? !(now >= td.rise && now < td.set) : !curTag;
    ta = curTa + (t - curT);
    sd = Double.NaN;
    for (Stunde s : stunden) if (s.at <= now && !Double.isNaN(s.sd) && now - s.at < 6 * HR) sd = s.sd;
    frost = Math.min(1, Math.max(0, (2 - t) / 12)); hitze = Math.min(1, Math.max(0, (t - 25) / 12));
    akzent = frost >= 0.4 ? A_FROST : hitze >= 0.4 ? A_HITZE : nacht && c <= 2 ? A_NACHT : artFarbe(c);
    Double p = pollen.get(heute); pollenHeute = p == null ? 0 : p;
    return this;
  }
  Tag tag(int k) { return ti + k >= 0 && ti + k < tage.size() ? tage.get(ti + k) : null; }
  boolean nachtUm(long at) { long d = tagVon(at); for (Tag g : tage) if (g.day == d && g.rise > 0) return !(at >= g.rise && at < g.set); return false; }
  double regen(double std) { double s = 0; for (Stunde h : stunden) if (h.at <= now && h.at > now - (long) (std * HR)) s += h.p; return s; }
  boolean schneeLiegt() { return !Double.isNaN(sd) && sd >= 0.01; }
  int monat() { return vor != null ? vor.monat : datum(heute).getMonthValue(); }

  /** Dorffoto nach Jahreszeit; Winterfoto, solange es schneit oder Schnee liegt. */
  String dorffoto() {
    int m = monat(), n = vor != null ? 15 : datum(heute).getDayOfMonth();
    boolean liegt = !Double.isNaN(sd) ? schneeLiegt() : schnee(td.c) || td.sn > 0;
    if (schnee(c) || liegt) return "winter";
    if (m == 12 || m <= 3 || (m == 11 && (n > 15 || c >= 3))) return "grau";
    return m <= 5 ? "fruehling" : m <= 9 ? "sommer" : "herbst";
  }

  private static final String[] THEMA = {"gewitter", "frost", "glaette", "schnee", "wind", "hitze", "uv"};
  private static final Pattern[] MUSTER = {p("gewitter"), p("frost"), p("glätte|glatteis"), p("schnee"), p("böe|sturm|orkan|wind"), p("hitze"), p("uv")};
  private static Pattern p(String s) { return Pattern.compile(s, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE); }
  private static final Pattern KLEIN = p("mit|und|durch|von|in|oder|bis|bei|im|auf|über|vor|nach|zu|am|extrem|(hoh|stark|schwer|extrem|heftig|ergiebig|leicht|mäßig|streng|dicht|orkanartig|markant|verbreitet|gefrierend|überfrierend|kräftig|örtlich|anhaltend)(e|er|es|em|en)");
  static String dwdName(String s) {
    StringBuilder b = new StringBuilder();
    boolean erstes = true;
    for (String w : s.toLowerCase(Locale.GERMAN).split(" ")) {
      if (b.length() > 0) b.append(' ');
      String[] teile = w.split("-");
      for (int j = 0; j < teile.length; j++) {
        String x = teile[j];
        if (j > 0) b.append('-');
        b.append(x.equals("uv") ? "UV" : x.isEmpty() || (!erstes && KLEIN.matcher(x).matches()) ? x : x.substring(0, 1).toUpperCase(Locale.GERMAN) + x.substring(1));
        erstes = false;
      }
    }
    return b.toString();
  }

  List<Hinweis> hinweise(Optik o) {
    List<Hinweis> out = new ArrayList<>(); if (vor != null) return out;   // Beispielwetter ohne echte Hinweise
    Set<String> themen = new HashSet<>(), schon = new HashSet<>();
    int[] stufen = {0xFFFFD34D, 0xFFFF9F43, 0xFFFF6B63, 0xFFE08CFF};
    List<Warnung> w = new ArrayList<>();
    if (o.dwd) for (Warnung a : warnungen) if (a.bis > now && a.ab < now + 24 * HR) w.add(a);
    w.sort((x, y) -> y.stufe != x.stufe ? y.stufe - x.stufe : Long.compare(x.ab, y.ab));
    for (Warnung a : w) {
      for (int i = 0; i < THEMA.length; i++) if (MUSTER[i].matcher(a.text).find()) themen.add(THEMA[i]);
      if (schon.add(a.text)) out.add(new Hinweis(dwdName(a.text) + (a.ab > now ? " ab " + wann(a.ab, false) : ""), stufen[a.stufe]));
    }
    List<Stunde> hs = new ArrayList<>(), h24 = new ArrayList<>();
    for (Stunde h : stunden) if (h.at > now && h.at < now + 30 * HR) { hs.add(h); if (h.at < now + 24 * HR) h24.add(h); }
    int std = stunde(now);
    List<long[]> ms = new ArrayList<>();
    for (long[] s : min15) if (s[0] >= now) ms.add(s);
    if (o.countdown && !ms.isEmpty()) {
      boolean faellt = ms.get(0)[1] > 10;
      for (long[] s : ms) if (faellt ? s[1] < 5 : s[1] > 10) {
        long beginn = s[0] - 15 * MIN, m = Math.max(5, Math.round((beginn - now) / 300000.0) * 5);
        String was = schneeUm(faellt ? now : beginn) ? "Schnee" : "Regen";
        out.add(new Hinweis(was + (faellt ? " endet in " : " in ") + m + " min", akzent));
        break;
      }
    }
    if (o.frost && !themen.contains("frost")) {
      double kalt = 9;
      for (Stunde h : hs) if (tagVon(h.at) == heute + 1 && stunde(h.at) >= 5 && stunde(h.at) <= 8) kalt = Math.min(kalt, h.t);
      if (t <= 0) {
        Stunde auf = null; for (Stunde h : hs) if (h.t > 0) { auf = h; break; }
        Tag mo = tag(1);
        boolean dauer = hs.size() >= 20 || (td.hi <= 0 && mo != null && mo.hi <= 0);
        out.add(new Hinweis(auf != null ? "Frost bis " + wann(auf.at, true) : dauer ? "Dauerfrost" : "Frost", A_FROST));
      } else if (kalt <= 0 && std >= 14) out.add(new Hinweis("Morgen früh " + grad(kalt) + ", kratzen", A_FROST));
      else for (Stunde h : hs) if (h.t <= 0) { out.add(new Hinweis("Frost ab " + wann(h.at, false), A_FROST)); break; }
    }
    if (o.frost && !themen.contains("glaette")) {
      boolean feucht = regen(6) >= 0.2 || nass(c) || schnee(c), g = t <= 1 && (nass(c) || schnee(c));
      for (Stunde h : h24) if (h.t <= 1 && (h.p > 0.1 || h.pp >= 50)) g = true;
      if (feucht) for (Stunde h : hs) if (h.at < now + 12 * HR && h.t <= 0) g = true;
      if (g) out.add(new Hinweis("Glätte möglich", A_FROST));
    }
    boolean hatSchnee = false; for (Hinweis x : out) if (x.t.startsWith("Schnee")) hatSchnee = true;
    if (o.wetterhinweise && !themen.contains("schnee") && !schnee(c) && !hatSchnee) for (Stunde h : hs) if (schnee(h.c)) { out.add(new Hinweis("Schnee ab " + wann(h.at, false), A_SCHNEE)); break; }
    if (o.wetterhinweise && !themen.contains("wind")) {
      Stunde s = null; boolean gibt = false;
      for (Stunde h : hs) if (!Double.isNaN(h.g)) { gibt = true; if (s == null && h.g >= 65) s = h; }
      if ((boe >= 65 && now - geladen < HR) || (s != null && s.at - HR <= now + 15 * MIN)) out.add(new Hinweis("Sturmböen", akzent));
      else if (s != null) out.add(new Hinweis("Sturmböen ab " + wann(s.at - HR, false), akzent));
      else if (!gibt && (td.gust >= 65 || (tag(1) != null && tag(1).gust >= 65))) out.add(new Hinweis("Sturmböen", akzent));
    }
    if (o.wetterhinweise && !themen.contains("gewitter") && c < 95) for (Stunde h : hs) if (h.c >= 95) { out.add(new Hinweis("Gewitter ab " + wann(h.at, false), akzent)); break; }
    if (o.wetterhinweise && !themen.contains("hitze")) { Tag x = std >= 17 ? tag(1) : td; if (x != null && x.hi >= 30) out.add(new Hinweis(std >= 17 ? "Morgen Hitze" : "Hitze", akzent)); }
    if (o.uv && !themen.contains("uv") && td.uv >= 6 && !nacht && std < 17) out.add(new Hinweis("UV-Index " + Math.round(td.uv), akzent));
    if (o.pollen && pollenHeute >= 10) out.add(new Hinweis(pollenHeute >= 50 ? "Gräserpollen stark" : "Gräserpollen", pollenHeute >= 50 ? 0xFFFF6B6B : 0xFFFFD166));
    return out;
  }
  private boolean schneeUm(long at) { Stunde h = naechste(at); return h != null ? schnee(h.c) || (!nass(h.c) && h.t <= 0.5) : schnee(c); }

  // ---------- Bericht und Tipps ----------
  private String satz(Tag x, String n) {
    boolean f = nass(x.c) || schnee(x.c);
    String pct = x.pp >= 20 ? ", " + Math.round(x.pp) + "\u00a0%" : "", menge = (schnee(x.c) || (x.hi <= 1 && !nass(x.c))) && x.sn >= 1 ? ", " + Math.round(x.sn) + "\u00a0cm" : x.ps >= 1 ? ", " + mm(x.ps) : "";
    return n + " " + imSatz(x.c) + (f ? pct + menge : x.pp >= 50 ? (x.hi <= 1 ? ", Schnee" : ", Regen") + pct + menge : x.pp >= 30 ? ", " + Math.round(x.pp) + "\u00a0% " + (x.hi <= 1 ? "Schneeschauer" : "Schauer") : ", trocken");
  }
  String berichtLang() { return satz(td, "Heute") + (tag(1) != null ? "; " + satz(tag(1), "morgen") : "") + "."; }
  String berichtKurz() { return satz(td, "Heute") + "."; }
  String boden() {
    double r48 = regen(48); int n = 0; boolean kalt = true;
    for (Stunde h : stunden) if (h.at <= now && h.at > now - 12 * HR) { n++; if (h.t > 0) kalt = false; }
    String b = schneeLiegt() ? "verschneit" : t <= -1 && (r48 >= 1 || (n >= 6 && kalt)) ? "gefroren" : nass(c) ? "nass" : r48 < 1 ? "trocken" : r48 < 6 ? "feucht" : "matschig";
    return "Boden " + b + " · gefühlt " + grad(ta);
  }
  static boolean ruhetag(long day) {
    LocalDate d = datum(day); int y = d.getYear(), md = d.getMonthValue() * 100 + d.getDayOfMonth();
    int a = y % 19, b = y / 100, c = y % 100, e = b % 4, g = (b - (b + 8) / 25 + 1) / 3, h = (19 * a + b - b / 4 - g + 15) % 30, l = (32 + 2 * e + 2 * (c / 4) - h - c % 4) % 7, m = (a + 11 * h + 22 * l) / 451, n = h + l - 7 * m + 114;
    long o = day - LocalDate.of(y, n / 31, n % 31 + 1).toEpochDay();
    return d.getDayOfWeek().getValue() == 7 || Arrays.asList(101, 106, 501, 815, 1003, 1101, 1225, 1226).contains(md) || o == -2 || o == 1 || o == 39 || o == 50 || o == 60;
  }
  List<String> tipps() {
    List<String> l = new ArrayList<>();
    if (!ort.daheim) return l;   // Garten-Tipps gelten nur daheim
    int mon = monat(), std = stunde(now);
    if (mon >= 3 && mon <= 10 && !schneeLiegt()) for (int k = 0; k <= 5; k++) {
      Tag d = tag(k); if (d == null) break;
      if (!ruhetag(d.day) && d.pp < 40 && d.ps < 1 && d.hi >= 10 && (k == 0 ? std < 18 && regen(24) < 1 && !nass(c) : tag(k - 1).ps < 2)) { l.add("Rasen mähen: " + (k == 0 ? "heute" : k == 1 ? "morgen" : "am " + wtag(d.day)) + " ist der Boden trocken genug"); break; }
    }
    for (int k = 0; k <= 3; k++) {
      Tag d = tag(k);
      if (d == null || d.lo > 1 || (k == 0 && std >= 9)) continue;
      String f = k == 0 ? "heute früh" : k == 1 ? "morgen früh" : "am " + wtag(d.day) + " früh";
      if (mon == 4 || mon == 5) l.add("Spätfrost " + f + ": Pflanzen abdecken");
      if (mon == 9 || mon == 10) l.add("Frost " + f + ": Kübelpflanzen schützen");
      break;
    }
    if (mon >= 4 && mon <= 9 && !nass(c) && td.hi >= 15) {
      double vor = 0, nach = 0;
      for (int k = -7; k < 0; k++) if (tag(k) != null) vor += tag(k).ps;
      for (int k = 0; k < 3; k++) if (tag(k) != null) nach += tag(k).ps;
      if (vor < 10 && nach < 5) l.add("Gießen: kaum Regen in Sicht");
    }
    return l;
  }

  // ---------- Licht ----------
  private static double rampe(double d, double dauer) { return d >= 0 && d < dauer ? 1 - d / dauer : 0; }
  double gold() { return vor != null ? vor.gold : td.rise == 0 || td.set <= td.rise ? 0 : Math.max(rampe(now - td.rise, 60 * MIN), rampe(td.set - now, 60 * MIN)) * (c <= 1 ? 1 : c == 2 ? 0.7 : c == 3 ? 0.35 : 0.2); }
  double blau() { return vor != null ? 0 : td.rise == 0 || td.set <= td.rise ? 0 : Math.max(rampe(td.rise - now, 40 * MIN), rampe(now - td.set, 40 * MIN)) * (c <= 2 ? 1 : 0.6); }
  private static double weich(double x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
  /** Tageslicht nach dem echten Sonnenauf- und -untergang am Ort: 1 Tag, 0 Nacht; die Dämmerung läuft von 40 Minuten vor Aufgang bis 20 danach und abends umgekehrt. */
  double tageslicht() {
    if (!Double.isNaN(lichtFest)) return lichtFest;
    if (td.rise == 0 || td.set <= td.rise) return curTag ? 1 : 0;
    return Math.min(weich((now - td.rise + 40 * MIN) / (60.0 * MIN)), weich((td.set + 40 * MIN - now) / (60.0 * MIN)));
  }
  /** Reif am Rand, 0 bis 1: ab der eingestellten Temperatur (sonst gut 4 Grad) ein Hauch, mit der Kälte mehr; Warnungen vor Frost oder Glätte zählen mit. */
  double eis(double ab) {
    double e = t <= ab ? 0.18 + Math.max(0, (ab - t) / (ab + 11)) * 0.82 : 0;
    if (vor == null) for (Warnung a : warnungen) if (a.bis > now && a.ab < now + 12 * HR && t < 7 && p("frost|glätte|glatteis").matcher(a.text).find()) e = Math.max(e, 0.22);
    return Math.min(1, e);
  }
  /** Feine Eisadern erst bei strengem Frost: ab minus 4 Grad angedeutet, voll ab minus 14. */
  double adern() { return Math.max(0, Math.min(1, (-4 - t) / 10)); }

  /** Beispielwetter zum Durchklicken, dieselben wie am Desktop; ändert nur die Anzeige, nie die gespeicherten Daten. */
  static final class Beispiel {
    final String name; final double t, wind, prec; final int c, monat; double tag = 1, feucht, beschlag, gold; int std = 13; boolean liegt, bogen;
    Beispiel(String name, double t, int c, double wind, double prec, int monat) { this.name = name; this.t = t; this.c = c; this.wind = wind; this.prec = prec; this.monat = monat; }
    Beispiel nacht(int s) { tag = 0; std = s; return this; } Beispiel liegt() { liegt = true; return this; } Beispiel mit(double f, double b, boolean r) { feucht = f; beschlag = b; bogen = r; return this; } Beispiel abend() { tag = 0.75; gold = 1; std = 20; return this; }
  }
  static final Beispiel[] BEISPIELE = {null, new Beispiel("Sonnig", 21, 0, 8, 0, 6), new Beispiel("Wolken", 18, 2, 18, 0, 6), new Beispiel("Nieselregen", 9, 53, 8, 0, 10), new Beispiel("Regen", 12, 63, 16, 2, 10), new Beispiel("Wolkenbruch", 17, 82, 38, 9, 7), new Beispiel("Regenbogen", 16, 80, 12, 1, 5).mit(0, 0, true), new Beispiel("Gewitter", 22, 95, 34, 5, 7), new Beispiel("Hagel", 15, 99, 30, 6, 7), new Beispiel("Sturm", 11, 3, 68, 0, 10),
      new Beispiel("Nebel", 5, 45, 3, 0, 11), new Beispiel("Beschlagen", 3, 61, 5, 0.6, 11).mit(0, 1, false), new Beispiel("Reif", 3, 1, 4, 0, 12), new Beispiel("Nachtfrost", -6, 0, 3, 0, 1).nacht(20), new Beispiel("Strenger Frost", -14, 1, 6, 0, 1).liegt(), new Beispiel("Glatteis", -1, 66, 8, 0.8, 1).mit(2, 0, false), new Beispiel("Schnee", -2, 73, 10, 0, 1).liegt(), new Beispiel("Schneesturm", -5, 75, 62, 0, 1).liegt(),
      new Beispiel("Hitze", 35, 0, 6, 0, 7), new Beispiel("Sommernacht", 19, 0, 4, 0, 6).nacht(22), new Beispiel("Abendrot", 17, 1, 7, 0, 8).abend(), new Beispiel("Blüte", 16, 1, 14, 0, 4), new Beispiel("Laub", 12, 2, 34, 0, 10)};
  Beispiel vor;
  Wetter beispiel(int nr) {
    if (nr < 1 || nr >= BEISPIELE.length) return this;
    vor = BEISPIELE[nr]; t = vor.t; ta = t - 2; c = vor.c; wind = vor.wind; boe = wind * 1.5; prec = vor.prec; lichtFest = vor.tag; nacht = vor.tag == 0; sd = vor.liegt ? 0.12 : 0; pollenHeute = 0;
    frost = Math.min(1, Math.max(0, (2 - t) / 12)); hitze = Math.min(1, Math.max(0, (t - 25) / 12)); akzent = frost >= 0.4 ? A_FROST : hitze >= 0.4 ? A_HITZE : nacht && c <= 2 ? A_NACHT : artFarbe(c); return this;
  }
  int uhrStunde() { return vor != null ? vor.std : stunde(now); }
  /** Seit wie vielen der letzten zwölf Stunden Schnee fällt. */
  int schneeStunden() { int n = 0; for (Stunde h : stunden) if (h.at <= now && h.at > now - 12 * HR && schnee(h.c)) n++; return n; }
  /** Mond: Anteil beleuchtet (0 bis 1), positiv zunehmend, negativ abnehmend; mittlere Bahn, auf rund einen halben Tag genau. */
  double mond() { double ph = ((now / 86400000.0 - 10962.76) / 29.530588861) % 1; if (ph < 0) ph++; double lit = (1 - Math.cos(ph * 2 * Math.PI)) / 2; return ph < 0.5 ? lit : -lit; }
}
