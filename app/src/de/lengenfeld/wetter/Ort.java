package de.lengenfeld.wetter;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/** Ort: im Landkreis Weißenburg-Gunzenhausen immer Lengenfeld, außerhalb der Ort, an dem man ist. */
final class Ort {
  String name = "Lengenfeld", tz = "Europe/Berlin", stadt = "", basis = "", fest = "";   // basis: Ortsname ohne See oder Berg; fest: Bildpfad aus der Fotoliste
  double lat = 49.006, lon = 10.871;
  boolean daheim = true, bayern = true, offen = false;
  List<String> ids = new ArrayList<>();
  long am = 0;

  static Ort heim() { return new Ort(); }

  String key() { return daheim ? "heim" : String.format(java.util.Locale.ROOT, "%.2f,%.2f", lat, lon); }

  /** Landkreisgrenze, Länge und Breite in 1/10000 Grad, auf rund 100 m genau. */
  private static final int[] KREIS = {112068,490392,111956,490319,111844,490209,111900,490209,111955,490171,111955,490134,111899,490098,111732,490099,111676,490063,111675,489989,111619,489952,111675,489952,111675,489915,111619,489878,111563,489879,111507,489842,111562,489805,111562,489768,111506,489694,111506,489620,111450,489621,111505,489583,111338,489585,111282,489622,111059,489624,111003,489551,110947,489589,110779,489479,110778,489442,110610,489295,110610,489258,110721,489220,110777,489183,110833,489108,110777,489072,110665,489073,110553,489000,110553,488963,110497,488926,110385,488927,110329,488854,110384,488816,110161,488818,109825,488747,109825,488710,109768,488674,109712,488674,109712,488563,109656,488564,109544,488602,109376,488603,109376,488640,109321,488715,109265,488715,109153,488790,108928,488755,108816,488719,108760,488720,108760,488756,108816,488793,108760,488831,108648,488832,108648,488869,108704,488905,108648,488943,108368,488945,108256,488983,108200,489021,108200,489058,108312,489057,108368,489130,108424,489167,108368,489278,108312,489316,108256,489316,108200,489354,108200,489391,108256,489390,108256,489464,108143,489465,108144,489428,108087,489392,108031,489392,108031,489355,107919,489319,107807,489246,107863,489171,107863,489134,107751,489135,107695,489173,107695,489210,107639,489210,107639,489247,107470,489249,107470,489175,107358,488991,107190,488992,107190,489066,107134,489067,107077,489030,107077,489067,106965,489105,106853,489106,106909,489142,106797,489217,106797,489254,106909,489253,106965,489290,107021,489363,107021,489400,107133,489362,107133,489436,107021,489437,107021,489585,106965,489586,106909,489623,106909,489697,106852,489735,106852,489809,106796,489809,106796,489846,106684,489847,106628,489810,106516,489811,106460,489886,106403,489923,106403,489960,106515,489959,106515,489996,106459,490033,106515,490144,106571,490180,106627,490180,106627,490143,106739,490142,106795,490179,106851,490252,106850,490363,106906,490400,106962,490400,106962,490547,106905,490548,106905,490585,106961,490621,106961,490695,106848,490696,106848,490807,106679,490808,106679,490845,106622,490882,106566,490883,106565,490957,106621,490993,106621,491067,106733,491067,106732,491141,106619,491215,106675,491252,106674,491326,106787,491325,106786,491399,106899,491399,106898,491436,106954,491472,107067,491472,107066,491545,107122,491582,107121,491656,107234,491656,107176,491767,107289,491767,107289,491804,107345,491840,107457,491840,107456,491914,107681,492024,107682,491987,107795,491986,107794,492023,107964,492023,107908,491986,107908,491949,107964,491986,108020,491985,108021,491948,108190,491947,108360,491909,108416,491946,108472,491946,108473,491909,108529,491908,108529,491871,108642,491871,108812,491833,108812,491796,108756,491759,108700,491685,108643,491685,108644,491574,108813,491573,108813,491535,108870,491498,109095,491497,109152,491385,109152,491348,109265,491347,109321,491309,109490,491271,109490,491457,109658,491455,109771,491492,109771,491455,109884,491491,109940,491527,110053,491527,110053,491415,110109,491377,110278,491376,110334,491338,110446,491300,110446,491263,110615,491187,110671,491186,110671,491224,110615,491224,110671,491261,110728,491260,110784,491185,110896,491184,110896,491110,110840,491073,110896,491035,110896,490998,110952,490998,111008,490960,111008,490923,111176,490921,111232,490846,111456,490770,111512,490769,111567,490731,111680,490804,111736,490804,111735,490767,111791,490692,111735,490655,111846,490580,111902,490505,111957,490505,112069,490429,112068,490392};

  /** Läuft auf dem Handy: im Landkreis verlässt der Standort das Gerät nicht. */
  static boolean imKreis(double lat, double lon) {
    double x = lon * 1e4, y = lat * 1e4;
    boolean drin = false;
    for (int i = 0, j = KREIS.length - 2; i < KREIS.length; j = i, i += 2) {
      int xi = KREIS[i], yi = KREIS[i + 1], xj = KREIS[j], yj = KREIS[j + 1];
      if ((yi > y) != (yj > y) && x < (double) (xj - xi) * (y - yi) / (yj - yi) + xi) drin = !drin;
    }
    return drin;
  }

  double km(double la, double lo) { return Math.hypot((lat - la) * 111.2, (lon - lo) * 111.2 * Math.cos(Math.toRadians(lat))); }

  static String zone(String z, String sonst) {
    if (z == null || !z.matches("[A-Za-z0-9_+\\-/]{2,40}")) return sonst;
    return "GMT".equals(TimeZone.getTimeZone(z).getID()) && !z.equals("GMT") ? sonst : z;
  }

  static String kurz(String n) {
    return n.length() <= 16 ? n : n.replace(" an der ", " a.d. ").replace(" in der ", " i.d. ").replace(" ob der ", " o.d. ").replace(" vor der ", " v.d. ").replace(" am ", " a. ").replace(" bei ", " b. ");
  }

  /** Gemeinde oder Ortsteil zu den Koordinaten; in Städten zählt die Stadt, nicht der Stadtteil. */
  static Ort suche(double lat, double lon) {
    if (imKreis(lat, lon)) return heim();
    Ort o = new Ort();
    o.daheim = false; o.name = "Unterwegs"; o.lat = lat; o.lon = lon; o.bayern = false; o.offen = true; o.am = System.currentTimeMillis();
    try {
      JSONObject a = Netz.json(String.format(java.util.Locale.ROOT, "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.3f&longitude=%.3f&localityLanguage=de", lat, lon));
      JSONObject info = a.optJSONObject("localityInfo");
      JSONArray adm = info == null ? new JSONArray() : info.optJSONArray("administrative");
      if (adm == null) adm = new JSONArray();
      String city = a.optString("city", "");
      JSONObject stadt = null, teil = null;
      List<JSONObject> staedte = new ArrayList<>();
      for (int i = 0; i < adm.length(); i++) {
        JSONObject x = adm.optJSONObject(i);
        if (x == null) continue;
        if ("Landkreis Weißenburg-Gunzenhausen".equals(x.optString("name"))) return heim();
        if (x.optInt("adminLevel", -1) >= 4 && x.optString("name").equals(city)) { stadt = x; staedte.add(0, x); }
      }
      // kreisfreie Städte (Ebene 4 bis 6) immer als Ganzes, sonst darf es der Ortsteil sein
      if (stadt != null && staedte.get(staedte.size() - 1).optInt("adminLevel") > 6) for (int i = 0; i < adm.length(); i++) {
        JSONObject x = adm.optJSONObject(i);
        if (x != null && x.optInt("adminLevel", -1) > Math.max(8, stadt.optInt("adminLevel")) && !x.optString("description").toLowerCase().matches(".*(stadt(teil|bezirk|viertel)|quartier|distrikt|bezirk).*")) teil = x;
      }
      String name = Netz.text(teil != null ? teil.optString("name") : city, 200);
      if (name.isEmpty()) name = Netz.text(a.optString("locality"), 200);
      if (name.isEmpty() || kurz(name).length() > 28) name = Netz.text(a.optString("principalSubdivision"), 28);
      if (!name.isEmpty()) o.name = kurz(name);
      o.stadt = Netz.text(city, 60);
      if (teil != null) staedte.add(0, teil);
      for (JSONObject x : staedte) if (o.ids.size() < 3 && x.optString("wikidataId").matches("Q\\d{1,12}")) o.ids.add(x.optString("wikidataId"));
      o.bayern = "DE-BY".equals(a.optString("principalSubdivisionCode"));
      o.offen = false;
    } catch (Exception e) { /* ohne Ortsnamen weiter, beim nächsten Mal neu */ }
    return o;
  }

  JSONObject speichern() throws Exception {
    return new JSONObject().put("name", name).put("basis", basis).put("fest", fest).put("stadt", stadt).put("tz", tz).put("lat", lat).put("lon", lon).put("daheim", daheim).put("bayern", bayern).put("offen", offen).put("ids", new JSONArray(ids)).put("am", am);
  }

  static Ort laden(String s) {
    try {
      JSONObject j = Netz.objekt(s);
      Ort o = new Ort();
      if (j.optBoolean("daheim", true)) {
        String f = j.optString("fest"), n = Netz.text(j.optString("name"), 28);
        if (!f.isEmpty() && f.length() < 900 && !n.isEmpty()) { o.name = n; o.fest = f; o.basis = "Lengenfeld"; o.am = j.optLong("am"); }
        return o;
      }
      o.basis = Netz.text(j.optString("basis"), 28); o.fest = j.optString("fest").length() < 900 ? j.optString("fest") : "";
      o.daheim = false; o.lat = j.getDouble("lat"); o.lon = j.getDouble("lon"); o.name = Netz.text(j.optString("name"), 28); o.stadt = Netz.text(j.optString("stadt"), 60);
      o.tz = zone(j.optString("tz"), "Europe/Berlin"); o.bayern = j.optBoolean("bayern"); o.offen = j.optBoolean("offen"); o.am = j.optLong("am");
      JSONArray a = j.optJSONArray("ids");
      for (int i = 0; a != null && i < a.length(); i++) if (a.optString(i).matches("Q\\d{1,12}")) o.ids.add(a.optString(i));
      return o;
    } catch (Exception e) { return heim(); }
  }
}
