package de.lengenfeld.wetter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/** Foto zum Ort: bevorzugt Luftbild, Panorama oder Stadtansicht mit Wahrzeichen, aus Wikimedia Commons. */
final class Foto {
  String titel, url, von;
  double punkte;

  private static final int U = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
  private static final Pattern NIE = Pattern.compile("wappen|\\bcoats?\\b|\\bcoa\\b|karte|\\bmaps?\\b|\\blogo|\\bflag|fahne|\\bplan\\b|stadtplan|\\blage\\b|montage|collage|gemälde|painting|zeichnung|drawing|\\bfenster|\\bstich\\b|kupferstich|engraving|merian|urkunde|siegel|portr[aä]t|\\bgrab\\b|friedhof|cemetery|innenraum|innenansicht|interior|inside|\\bhall\\b|altar|orgel|\\btafel\\b|bautafel|modell|\\bmodel\\b|orthofoto|satellit|satellite|radar|nasa|landsat|sentinel|\\biss\\d*\\b|earth\\b|gefängnis|prison|\\bjva\\b|justiz|airfield|flugplatz|segelflug|retirement|altenheim|güterverkehr|\\bgvz\\b|\\bzob\\b|gründerzentrum|gymnasium|schule|school|universit|parkplatz|parking|empty lot|kreisverkehr|sitzungssaal|fabrik|factory|screenshot|poly haven|sonnenuntergang|sunset|evening|abends|dusk|by night|night|regnerisch|calçada|and trees|hotel|stadium|estadio|treffen|parteitag|konzert|festival|zerstör|dawn|renovation|sanierung|\\bmesse\\b|top-down|beim anflug|\\bkita|panoramaweg|bildungszentrum|antiquarium|mahnmal|gedenk|airport|flughafen|airline|boeing|airbus|bahnhof|station|u-bahn|\\btrain|baustelle|construction|schild|\\bsign\\b|museum|ausstellung|autobahn|industriegebiet|gewerbegebiet|klinik|hospital|stadion|arena|kraftwerk|\\bzoo\\b|deponie|ruine nach|zerst|destroyed|\\b1[5-9]\\d\\d\\b|postcard|postkarte|ansichtskarte|schwarzwei|black and white|stereo|briefmarke|nacht|night|nebel|fog|360|equirect|little planet|fisheye", U);
  private static final Pattern LUFT = Pattern.compile("luftbild|luftaufnahme|aerial|from above|von oben|drohne|drone|aus der luft|vogelperspektive", U);
  private static final Pattern WEIT = Pattern.compile("panoram|skyline|stadtansicht|ortsansicht|cityscape|stadtbild|blick (auf|über|vom|von)|view (of|over|from)|gesamtansicht|dächer|rooftops", U);
  private static final Pattern WAHR = Pattern.compile("altstadt|old town|dom\\b|cathedral|münster|frauenkirche|burg\\b|castle|schloss|residenz|kloster|abbey|festung|fortress|marktplatz|rathaus|town hall|skyline|innenstadt|zentrum|city cent", U);

  /** Von Hand gesichtete Lieblingsbilder für Städte in der Umgebung und bekannte Ziele (Wikidata-Nummer, Dateiname auf Commons). */
  private static final String[][] AUSWAHL = {
    {"Q1726", "Stadtbild München.jpg"}, {"Q2090", "Nuremberg, view from Sinwell Tower 2012.06.16 - panoramio.jpg"}, {"Q3004", "Panorama von Ingolstadt.jpg"}, {"Q2749", "Plaza del Ayuntamiento, Augsburgo, Alemania, 2021-06-04, DD 32-34 HDR.jpg"},
    {"Q2978", "Regensburger Altstadt von oben .jpg"}, {"Q14859", "Ansbach, Martin-Luther-Platz-001.jpg"}, {"Q252772", "Eichstätt Blick vom Frauenberg 03.jpg"}, {"Q489902", "Nördlingen 009.jpg"}, {"Q14889", "Schwabach Altstadt Mai 2021 4.jpg"},
    {"Q2999", "Residenz Würzburg von oben.jpg"}, {"Q3936", "Bamberg Neue Residenz Luftbild-20230406-RM-162028.jpg"}, {"Q64", "Cityscape Berlin.jpg"}, {"Q1055", "Hamburg view St. Nikolai.jpg"}, {"Q365", "Stadtbild Köln (50MP).jpg"}, {"Q1794", "Blick vom Kaiserdom über Frankfurt zur Skyline.jpg"},
    {"Q1731", "Dresden-Elbpanorama-Staendehaus-Residenz-Hofkirche-Zwinger-gje.jpg"}, {"Q127043", "Garmisch P.jpg"}, {"Q34713", "Salzburg Altstadt Panorama 20170409 01.jpg"}, {"Q194136", "Riva del Garda, Province of Trento, Italy - panoramio (4).jpg"},
    {"Q90", "La Tour Eiffel vue de la Tour Saint-Jacques, Paris août 2014 (2).jpg"}, {"Q597", "Aerial photograph of Lisbon 3.jpg"}, {"Q312335", "Spalt Stadtansicht.jpg"}, {"Q1735", "Innsbruck aerial view of the old city.jpg"}, {"Q1085", "20190817 View of Prague Castle from Petřín 1345 5542.jpg"}, {"Q491743", "Dinkelsbuehl Kirchturm West.jpg"}};

  /** Sucht Kandidaten, bewertet sie und gibt die besten zurück (das erste ist das beste). */
  static List<Foto> suche(Ort o) {
    List<Foto> alle = new ArrayList<>();
    Set<String> gesehen = new HashSet<>();
    String name = o.stadt.isEmpty() ? o.name : o.stadt;
    // 1. Bilder, die Wikidata dem Ort zuordnet: P8592 Luftbild, P18 Ortsbild; P373 nennt die Kategorie auf Commons
    String kategorie = "";
    for (String id : o.ids) for (String[] a : AUSWAHL) if (a[0].equals(id)) try { alle.addAll(titel(Collections.singletonList(a[1]), 200, name, gesehen)); } catch (Exception e) { /* dann die Suche */ }
    for (String id : o.ids) {
      try { if (kategorie.isEmpty()) { kategorie = eigenschaft(id, "P373").replaceAll("[\"|]", ""); if (!kategorie.isEmpty()) name += "|" + kategorie; } } catch (Exception e) { /* ohne */ }
      try {
        String w = eigenschaft(id, "P8592") + "\n" + eigenschaft(id, "P18");
        List<String> namen = new ArrayList<>();
        Matcher m = Pattern.compile("[^\\n]+?\\.(?:jpe?g|png)(?=, |\\n|$)", U).matcher(w);
        while (m.find()) namen.add(m.group().replaceFirst("^, ", ""));
        for (String n : namen) if (gut(n)) {
          // Bilder aus Wikidata sind von Hand ausgewählt: Vorsprung
          for (Foto f : titel(Collections.singletonList(n), 34, name, gesehen)) alle.add(f);
        }
      } catch (Exception e) { /* nächster Weg */ }
    }
    // 2. Kategorien wie "Aerial photographs of Munich", "Panoramics in Munich"
    if (!kategorie.isEmpty()) {
      String k = kategorie;
      such(alle, "incategory:\"Aerial photographs of " + k + "|Aerial photographs of old town " + k + "|Skylines of " + k + "|Skyline of " + k + "\"", 14, name, gesehen);
      such(alle, "incategory:\"Panoramics of " + k + "|Panoramics in " + k + "|Panoramas of " + k + "|Views of " + k + "|Cityscapes of " + k + "|" + k + "\"", 8, name, gesehen);
    }
    // 3. Bilder, die laut Beschriftung den Ort zeigen, und Treffer im Dateinamen
    if (!o.ids.isEmpty()) such(alle, "haswbstatement:P180=" + o.ids.get(0), 6, name, gesehen);
    if (!name.isEmpty() && !name.startsWith("Unterwegs")) {
      String n = name.split("\\|")[0].replace("\"", "");
      such(alle, "intitle:\"" + n + "\" (Luftbild OR Panorama OR Skyline OR aerial OR Altstadt OR Stadtansicht OR Ortsansicht)", 4, name, gesehen);
    }
    // 4. sonst eine Sehenswürdigkeit in der Nähe
    if (beste(alle) < 30) {
      try {
        JSONObject g = Netz.json(String.format(Locale.ROOT, "https://de.wikipedia.org/w/api.php?action=query&format=json&generator=geosearch&ggscoord=%.3f%%7C%.3f&ggsradius=10000&ggslimit=50&prop=pageimages&piprop=name&pilimit=50", o.lat, o.lon));
        JSONObject p = g.getJSONObject("query").getJSONObject("pages");
        List<String> namen = new ArrayList<>();
        for (Iterator<String> i = p.keys(); i.hasNext(); ) {
          JSONObject s = p.getJSONObject(i.next());
          String n = s.optString("pageimage").replace('_', ' ');
          if (gut(n) && (WAHR.matcher(s.optString("title") + " " + n).find() || namen.size() < 8)) namen.add(n);
        }
        if (namen.size() > 25) namen = namen.subList(0, 25);
        alle.addAll(titel(namen, 0, name, gesehen));
      } catch (Exception e) { /* dann ohne */ }
    }
    alle.sort((a, b) -> Double.compare(b.punkte, a.punkte));
    return new ArrayList<>(alle.subList(0, Math.min(8, alle.size())));
  }

  private static double beste(List<Foto> l) { double b = -99; for (Foto f : l) b = Math.max(b, f.punkte); return b; }

  private static String eigenschaft(String id, String p) throws Exception {
    String w = Netz.json("https://de.wikipedia.org/w/api.php?action=expandtemplates&format=json&prop=wikitext&text=" + Netz.enc("{{#property:" + p + "|from=" + id + "}}")).getJSONObject("expandtemplates").optString("wikitext");
    Matcher m = Pattern.compile("&#(\\d{1,5});").matcher(w);
    StringBuffer b = new StringBuffer();
    while (m.find()) m.appendReplacement(b, Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1)))));
    m.appendTail(b);
    return b.toString().replace("&amp;", "&");
  }

  private static boolean gut(String n) { return n.length() < 220 && !n.matches(".*[|#<>\\[\\]{}].*") && n.toLowerCase(Locale.ROOT).matches(".*\\.(jpe?g|png)") && !NIE.matcher(n).find(); }

  private static final String INFO = "&prop=imageinfo&iiprop=url%7Csize%7Cmime%7Cextmetadata&iiextmetadatafilter=Artist%7CLicenseShortName%7CAssessments%7CDateTimeOriginal&iiurlwidth=1280";

  private static List<Foto> titel(List<String> namen, double vorsprung, String ort, Set<String> gesehen) throws Exception {
    List<Foto> l = new ArrayList<>();
    if (namen.isEmpty()) return l;
    StringBuilder b = new StringBuilder();
    for (String n : namen) b.append(b.length() > 0 ? "|" : "").append("File:").append(n);
    werte(Netz.json("https://commons.wikimedia.org/w/api.php?action=query&format=json&titles=" + Netz.enc(b.toString()) + INFO), l, vorsprung, ort, gesehen);
    return l;
  }

  private static void such(List<Foto> l, String frage, double vorsprung, String ort, Set<String> gesehen) {
    try {
      werte(Netz.json("https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=50&gsrsearch=" + Netz.enc("filetype:bitmap " + frage) + INFO), l, vorsprung, ort, gesehen);
    } catch (Exception e) { /* nächster Weg */ }
  }

  private static void werte(JSONObject a, List<Foto> l, double vorsprung, String ort, Set<String> gesehen) {
    JSONObject q = a.optJSONObject("query"), s = q == null ? null : q.optJSONObject("pages");
    if (s == null) return;
    for (Iterator<String> i = s.keys(); i.hasNext(); ) {
      JSONObject p = s.optJSONObject(i.next());
      JSONArray ii = p == null ? null : p.optJSONArray("imageinfo");
      JSONObject x = ii == null ? null : ii.optJSONObject(0);
      if (x == null) continue;
      String t = p.optString("title").replaceFirst("^[^:]+:", "");
      double br = x.optDouble("width", 0), ho = x.optDouble("height", 1), v = br / ho;
      String url = adresse(x.optString("thumburl"));
      if (!gut(t) || url == null || br < 1000 || v < 1.2 || v > 4.2 || !gesehen.add(t)) continue;
      JSONObject e = x.optJSONObject("extmetadata");
      String guete = wert(e, "Assessments"), jahr = wert(e, "DateTimeOriginal");
      Matcher j = Pattern.compile("\\b(1[89]\\d\\d|20\\d\\d)\\b").matcher(jahr);
      if (j.find() && Integer.parseInt(j.group()) < 2004) continue;
      double z = vorsprung;
      boolean luft = LUFT.matcher(t).find(), weit = WEIT.matcher(t).find();
      if (luft) z += 26;
      if (weit) z += 18;
      if (WAHR.matcher(t).find()) z += 14;
      // Luftbilder einzelner Bauten am Stadtrand tragen den Stadtnamen meist nicht im Titel
      boolean genannt = false;
      for (String n : ort.split("\\|")) if (n.length() > 2 && schlicht(t).contains(schlicht(n))) genannt = true;
      z += genannt ? 8 : luft ? -22 : -6;
      if (Pattern.compile("stra(ß|ss)e|street|\\bweg\\b|\\bpark\\b|garten|siedlung|bezirk|bei ", U).matcher(t).find()) z -= 9;
      if (guete.contains("featured")) z += 16;
      else if (guete.contains("quality")) z += 10;
      else if (guete.contains("valued")) z += 6;
      z += v >= 1.4 && v <= 2.3 ? 8 : v > 3 ? -10 : v < 1.35 ? -2 : 2;   // passt gut in das Querformat
      z += Math.min(6, Math.log(br / 1000) * 4);
      Foto f = new Foto();
      f.titel = t; f.url = url; f.punkte = z;
      String wer = Netz.text(wert(e, "Artist").replaceAll("<[^>]*>", ""), 40), liz = Netz.text(wert(e, "LicenseShortName"), 20);
      f.von = "Foto: " + (wer.isEmpty() ? "Wikimedia Commons" : wer) + (liz.isEmpty() ? "" : ", " + liz);
      l.add(f);
    }
  }

  private static String schlicht(String s) { return java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss"), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").replaceAll("(ae|oe|ue)", "$1"); }
  private static String wert(JSONObject e, String k) { JSONObject x = e == null ? null : e.optJSONObject(k); return x == null ? "" : x.optString("value", ""); }

  static String adresse(String u) {
    String s = u == null ? "" : u.split("\\?")[0];
    return s.length() < 900 && s.matches("(?i)https://(upload|thumb)\\.wikimedia\\.org/wikipedia/commons/[A-Za-z0-9%._~!$&'()*+,;=:@/\\-]+\\.(jpe?g|png)") ? s : null;
  }
}
