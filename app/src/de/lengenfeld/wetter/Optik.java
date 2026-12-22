package de.lengenfeld.wetter;

import android.content.SharedPreferences;
import android.graphics.Typeface;

/** Alle Einstellungen zum Aussehen, einmal gelesen und auf erlaubte Bereiche begrenzt. */
final class Optik {
  final SharedPreferences p;
  // Bild
  final float hell, deck, farbe, nacht, ausschnitt;
  final int foto; final boolean fenster, licht, sterne;
  // Leisten, Form und Tiefe
  final float leiste, tiefe, ecken; final int akzent;
  // Schrift
  final float schrift, temp; final int art, staerke, textfarbe;
  // Wetter am Rand und auf dem Foto
  final float rand, breite, adern, frostAb, hitzeAb, effekte, nebel;
  final float eRegen, eTropfen, eBeschlag, eSchnee, eHagel, eGewitter, eWind, eSonne, eBogen, eEis, eHitze, eNatur, eLeben, eRauch;   // je Erscheinung 0 bis 2
  final boolean bewegung;
  // Inhalt
  final boolean bogen, uhr, countdown, dwd, frost, pollen, uv, wetterhinweise, tage, bericht, sonne, stunden, tipps, blende;
  final int wechsel;

  static final int[] AKZENTE = {0, 0xFF5CC8FF, 0xFF4ADE80, 0xFFFFC857, 0xFFFF8A4C, 0xFFFF6B8B, 0xFFB69CFF, 0xFFE6EDF3};
  static final int[] TEXTE = {0xFFFFFF, 0xFFF1DC, 0xDDF1FF, 0xFFE08A};
  static final String[] ARTEN = {"sans-serif", "sans-serif-condensed", "serif", "monospace", "casual"};
  static final String[] FOTOS = {"", "grau", "fruehling", "sommer", "herbst", "winter"};
  static final int[] WECHSEL = {0, 5, 10, 20, 30, 60};

  Optik(SharedPreferences p) {
    this.p = p;
    hell = f("hell", 1, 0.5f, 1.5f); deck = f("deck", 1, 0.2f, 1); farbe = f("farbe", 1, 0, 1.6f); nacht = f("nacht", 1, 0, 1.2f); ausschnitt = f("ausschnitt", 0.5f, 0, 1);
    foto = n("foto", 0, FOTOS.length); fenster = b("fenster"); licht = b("licht"); sterne = b("sterne");
    leiste = f("leiste", 0.55f, 0, 0.95f); tiefe = f("tiefe", 1, 0, 2); ecken = f("ecken", -1, -1, 44); akzent = AKZENTE[n("akzent", 0, AKZENTE.length)];
    schrift = f("schrift", 1, 0.8f, 1.25f); temp = f("temp", 1, 0.7f, 1.3f); art = n("art", 0, ARTEN.length); staerke = n("staerke", 1, 3); textfarbe = TEXTE[n("textfarbe", 0, TEXTE.length)];
    rand = f("rand", 1, 0, 2); breite = f("breite", 1, 0.4f, 2.2f); adern = f("adern", 1, 0, 2); frostAb = f("frostab", 4.5f, -5, 8); hitzeAb = f("hitzeab", 25, 18, 35); effekte = f("effekte", 1, 0, 2); nebel = f("nebel", 1, 0, 2);
    eRegen = e("e_regen"); eTropfen = e("e_tropfen"); eBeschlag = e("e_beschlag"); eSchnee = e("e_schnee"); eHagel = e("e_hagel"); eGewitter = e("e_gewitter"); eWind = e("e_wind"); eSonne = e("e_sonne"); eBogen = e("e_bogen"); eEis = e("e_eis"); eHitze = e("e_hitze"); eNatur = e("e_natur"); eLeben = e("e_leben"); eRauch = e("e_rauch");
    bewegung = b("bewegung");
    bogen = b("bogen"); uhr = b("uhr"); countdown = b("countdown"); dwd = b("dwdan"); frost = b("frostan"); pollen = b("pollenan"); uv = b("uvan"); wetterhinweise = b("hinweise");
    tage = b("tage"); bericht = b("bericht"); sonne = b("sonne"); stunden = b("stunden"); tipps = b("tipps"); blende = p.getBoolean("blende", false);
    wechsel = WECHSEL[n("wechsel", 2, WECHSEL.length)];
  }
  private float f(String k, float sonst, float a, float e) { float v = p.getFloat(k, sonst); return Float.isNaN(v) ? sonst : Math.max(a, Math.min(e, v)); }
  private float e(String k) { return f(k, 1, 0, 2); }
  private int n(String k, int sonst, int anzahl) { int v = p.getInt(k, sonst); return v < 0 || v >= anzahl ? sonst : v; }
  private boolean b(String k) { return p.getBoolean(k, true); }

  /** 0 leicht (Temperatur), 1 normal, 2 fett; die gewählte Stärke verschiebt alle drei. */
  Typeface schriftart(int stufe) {
    int g = new int[][] {{100, 300, 500}, {300, 400, 600}, {400, 500, 800}}[staerke][stufe];
    return Typeface.create(Typeface.create(ARTEN[art], Typeface.NORMAL), g, false);
  }
  /** Ändert sich, sobald irgendeine Einstellung anders ist; für den Bildzwischenspeicher. */
  String key() { return "" + hell + deck + farbe + nacht + ausschnitt + foto + fenster + licht + sterne + "/" + leiste + tiefe + ecken + akzent + "/" + schrift + temp + art + staerke + textfarbe + "/" + rand + breite + adern + frostAb + hitzeAb + effekte + nebel + ";" + eRegen + eTropfen + eBeschlag + eSchnee + eHagel + eGewitter + eWind + eSonne + eBogen + eEis + eHitze + eNatur + eLeben + eRauch + "/" + bogen + uhr + countdown + dwd + frost + pollen + uv + wetterhinweise; }
}
