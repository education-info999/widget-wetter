package de.lengenfeld.wetter;

/** Welche Erscheinung ist wie stark? 0 heißt nicht da, 1 kräftig; die Regler vervielfachen. Dieselben Regeln wie im Desktop-Widget. */
final class Lage {
  double regen, niesel, tropfen, beschlag, schnee, hagel, gewitter, nebel, wind, wolken, sonne, sterne, bogen, reif, adern, boden, eis, zapfen, nass, hitze, blueten, laub, pollen, gluehen, voegel, rauch, fenster, schneekante, gold, blau, trueb, tag, nacht, leben, hoehe = 18, kmh;

  private static double klemm(double x, double a, double b) { return Math.max(a, Math.min(b, x)); }
  static double weich(double x) { x = klemm(x, 0, 1); return x * x * (3 - 2 * x); }

  Lage(Wetter w, Optik o) {
    int c = w.c, m = w.monat(), std = w.uhrStunde(); double t = w.t; Wetter.Beispiel v = w.vor; boolean dorf = w.ort.daheim && w.ort.fest.isEmpty();
    tag = w.tageslicht(); nacht = (1 - tag) * o.nacht; gold = o.licht ? w.gold() : 0; blau = o.licht ? w.blau() : 0; kmh = w.wind;
    if (o.fenster && dorf) fenster = weich((0.75 - tag) / 0.6);
    sterne = o.sterne && tag < 0.35 ? c == 0 ? 1 : c == 1 ? 0.9 : c == 2 ? 0.45 : 0 : 0;
    if (o.effekte <= 0) return;
    boolean nassC = Wetter.nass(c), schneeC = Wetter.schnee(c), fein = c >= 51 && c <= 57, gefr = Wetter.gefrierend(c), liegt = w.schneeLiegt(), trocken = !nassC && !schneeC, hell = tag > 0.5, flora = w.ort.daheim || (w.ort.lat > 42 && w.ort.lat < 58);
    double r6 = v != null ? v.feucht : w.regen(6), r1 = v != null ? v.feucht : w.regen(1.2), prec = w.prec;
    if (nassC && !Wetter.hagel(c)) { regen = fein ? 0.3 : klemm(0.42 + prec * 0.17 + (c == 63 || c == 81 ? 0.12 : c == 65 || c == 67 || c == 82 || c == 95 ? 0.3 : 0), 0.4, 1.35); niesel = fein ? 1 : 0; }
    trueb = c >= 95 ? 1 : c == 65 || c == 82 ? 0.85 : c == 63 || c == 81 || c == 67 ? 0.55 : nassC && c != 80 ? 0.35 : c == 75 || c == 86 ? 0.4 : c == 3 ? 0.18 : 0;
    tropfen = nassC ? 0.35 + 0.65 * Math.min(1, regen > 0 ? regen : 0.8) : c >= 45 && c <= 48 ? 0.3 : 0;
    schnee = c == 71 ? 0.45 : c == 73 ? 0.85 : c == 75 ? 1.6 : c == 77 ? 0.35 : c == 85 ? 0.6 : c == 86 ? 1.25 : 0;
    hagel = c == 96 ? 0.7 : c == 99 ? 1.2 : 0; gewitter = c >= 95 ? 1 : 0;
    nebel = c == 48 ? 1 : c == 45 ? 0.85 : schnee > 1.2 ? 0.55 : regen > 0.7 || schnee > 0.7 ? 0.3 : regen > 0 || schnee > 0 ? 0.16 : 0;
    wind = klemm((Math.max(kmh, w.boe * 0.6) - 10) / 45, 0, 1.4);
    wolken = hell ? c == 1 ? 0.45 : c == 2 ? 1 : c == 3 ? 0.35 : c == 80 || c == 81 ? 0.5 : 0 : 0; sonne = hell ? c == 0 ? 1 : c == 1 ? 0.85 : c == 2 ? 0.45 : 0 : 0;
    // Regenbogen: Schauer und Sonne zugleich oder kurz nacheinander, die Sonne steht unter 42 Grad
    hoehe = v != null ? 18 : sonnenhoehe(w.now, w.ort.lat, w.ort.lon);
    if (hell && t > 1 && hoehe > 2 && hoehe < 41 && (v != null ? v.bogen : ((c == 80 || c == 81) && prec < 3) || (c <= 2 && r1 >= 0.2))) bogen = weich((41 - hoehe) / 6);
    reif = w.eis(o.frostAb); adern = w.adern();
    if (t <= 0.5 && !liegt && !schneeC) boden = klemm((0.5 - t) / 5, 0.25, 1) * (c <= 2 || c == 48 ? 1 : 0.6);
    if (gefr || (t <= 1 && !schneeC && (nassC || r6 >= 0.2))) eis = gefr ? 1 : 0.8;
    if (t < 0.8 && (liegt || schneeC || gefr || (eis > 0 && t < 0))) zapfen = klemm((1.5 - t) / 5, 0.35, 1);
    if ((nassC || r1 >= 0.3) && t > 1) nass = nassC ? 1 : 0.7;
    // Die Scheibe beschlägt, wenn es draußen kalt und feucht ist: bei Nebel, kaltem Regen, Schneefall und an kalten Morgen
    beschlag = c == 45 || c == 48 ? 0.75 : (nassC || schneeC) && t < 10 ? klemm((11 - t) / 12, 0.2, 0.75) : t < 5 && std >= 5 && std < 10 ? 0.4 : 0; if (v != null && v.beschlag > 0) beschlag = v.beschlag;
    if (t >= o.hitzeAb) hitze = Math.min(1, (t - o.hitzeAb + 2) / 11) * tag;
    if (trocken && hell && flora && (m == 4 || m == 5)) blueten = 1;
    if (trocken && flora && (m == 10 || m == 11)) laub = 0.35 + wind; if (wind > 0.9 && flora && m >= 5 && trocken) laub = Math.max(laub, 0.7);
    if (trocken && hell && w.pollenHeute >= 10) pollen = klemm(w.pollenHeute / 60, 0.3, 1);
    if (trocken && tag < 0.3 && flora && (m == 6 || m == 7) && t > 13 && (std >= 21 || std < 1)) gluehen = 1;
    if (hell && trocken && kmh < 45 && t > -6 && c <= 3) voegel = 1;
    if (dorf && t < 11) rauch = klemm((12 - t) / 14, 0.25, 1);
    if (liegt && t < 2) schneekante = 0.45; if (schneeC) schneekante = 1;
    if (dorf) leben = o.eLeben * Math.min(1, o.effekte);
    double e = o.effekte;
    regen *= e * o.eRegen; tropfen *= e * o.eTropfen; beschlag *= e * o.eBeschlag; schnee *= e * o.eSchnee; schneekante *= e * o.eSchnee; hagel *= e * o.eHagel; gewitter *= e * o.eGewitter; nebel *= Math.min(1.5, e) * o.nebel; wind *= e * o.eWind;
    wolken *= e * o.eSonne; sonne *= e * o.eSonne; bogen *= e * o.eBogen; eis *= e * o.eEis; zapfen *= e * o.eEis; boden *= e * o.eEis; hitze *= e * o.eHitze; blueten *= e * o.eNatur; laub *= e * o.eNatur; pollen *= e * o.eNatur; gluehen *= e * o.eNatur; voegel *= e * o.eNatur; rauch *= e * o.eRauch;
  }

  /** Sonnenhöhe in Grad, auf etwa ein Grad genau. */
  static double sonnenhoehe(long ms, double lat, double lon) {
    double d = ms / 86400000.0 - 10957.5, g = Math.toRadians(357.53 + 0.9856 * d), l = Math.toRadians(280.46 + 0.98565 * d) + Math.toRadians(1.915 * Math.sin(g) + 0.02 * Math.sin(2 * g)), e = 0.40909;
    double de = Math.asin(Math.sin(e) * Math.sin(l)), al = Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l)), st = Math.toRadians((18.697375 + 24.065709825 * d) % 24 * 15 + lon) - al, b = Math.toRadians(lat);
    return Math.toDegrees(Math.asin(Math.sin(b) * Math.sin(de) + Math.cos(b) * Math.cos(de) * Math.cos(st)));
  }
}
