package de.lengenfeld.wetter;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Einrichten, Vorschau und Einstellungen. Die Vorschau bleibt oben stehen und zeigt jede Änderung sofort. */
public final class App extends Activity {
  private static final Typeface FETT = Typeface.create(Typeface.DEFAULT, 600, false);
  private static final String[] ZAHLEN = "hell deck farbe nacht ausschnitt leiste tiefe ecken schrift temp rand breite adern frostab hitzeab effekte nebel e_regen e_tropfen e_beschlag e_schnee e_hagel e_gewitter e_wind e_sonne e_bogen e_eis e_hitze e_natur e_leben e_rauch".split(" "), WAHL = "foto akzent art staerke textfarbe wechsel".split(" "),
      AN = "fenster licht sterne bewegung bogen uhr countdown dwdan frostan pollenan uvan hinweise tage bericht sonne stunden tipps blende".split(" ");
  private Daten d;
  private float px;
  private TextView status;
  private FrameLayout vorschau;
  private LinearLayout regler;
  private ScrollView rolle;
  private Button ortKnopf, fotoKnopf, neuKnopf, platzKnopf;
  private int beispiel, offen = -1;
  private final AtomicInteger stand = new AtomicInteger();
  private final ExecutorService maler = Executors.newSingleThreadExecutor();

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    d = new Daten(this); px = getResources().getDisplayMetrics().density; if (b != null) offen = b.getInt("offen", -1);
    LinearLayout ganz = new LinearLayout(this); ganz.setOrientation(LinearLayout.VERTICAL); ganz.setFitsSystemWindows(true); ganz.setFilterTouchesWhenObscured(true); setContentView(ganz);
    vorschau = new FrameLayout(this); LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, i(200)); vp.setMargins(i(16), i(12), i(16), i(8)); ganz.addView(vorschau, vp);
    beispiele(ganz);
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(i(16), i(4), i(16), i(32));
    rolle = new ScrollView(this); rolle.addView(l); ganz.addView(rolle, new LinearLayout.LayoutParams(-1, 0, 1));
    status = text("", 14, 0xDBFFFFFF, false); status.setPadding(0, i(6), 0, i(4)); l.addView(status);
    ortKnopf = knopf(l, "", true, v -> erlaube());
    neuKnopf = knopf(l, "Jetzt aktualisieren", false, v -> lade(true));
    fotoKnopf = knopf(l, "Anderes Ortsfoto", false, v -> naechstesFoto());
    platzKnopf = knopf(l, "Widget zum Startbildschirm hinzufügen", false, v -> AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this, Widget.class), null, null));
    regler = new LinearLayout(this); regler.setOrientation(LinearLayout.VERTICAL); l.addView(regler); einstellungen();
    TextView h = text("Im Landkreis Weißenburg-Gunzenhausen wird dein Standort nur hier auf dem Handy geprüft. Außerhalb gehen die auf rund 100 m gerundeten Koordinaten an Open-Meteo, Bright Sky, BigDataCloud und Wikipedia. Kommen Updates zu selten: App-Info > Akku > „Nicht eingeschränkt“.", 12, 0xB3FFFFFF, false); h.setPadding(0, i(16), 0, 0); l.addView(h);
  }
  @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("offen", offen); }
  @Override protected void onDestroy() { super.onDestroy(); maler.shutdown(); }

  // ---------- Einstellungen ----------
  private void einstellungen() {
    regler.removeAllViews();
    LinearLayout a = gruppe(0, "Vorlagen", "Ein Tipp stellt das ganze Aussehen um, danach kannst du alles einzeln ändern.");
    knopf(a, "Standard", false, v -> nimm(0)); knopf(a, "Dezent", false, v -> nimm(1)); knopf(a, "Plastisch", false, v -> nimm(2)); knopf(a, "Volle Wucht", false, v -> nimm(4)); knopf(a, "Schlicht, ohne Effekte", false, v -> nimm(3));
    a = gruppe(1, "Bild und Licht", null);
    prozent(a, "Helligkeit", "hell", 0.5f, 1.5f, 1); prozent(a, "Farbkraft", "farbe", 0, 1.6f, 1); prozent(a, "Deckkraft des Fotos", "deck", 0.2f, 1, 1); prozent(a, "Dunkelheit bei Nacht", "nacht", 0, 1.2f, 1);
    zahl(a, "Bildausschnitt oben/unten", "ausschnitt", 0, 1, 0.05f, 0.5f, x -> Math.round(x * 100) + " %");
    wahl(a, "Dorffoto", "foto", 0, "Automatisch", "Grau", "Frühling", "Sommer", "Herbst", "Winter");
    schalter(a, "Goldene und blaue Stunde", "licht", true); schalter(a, "Beleuchtete Fenster am Abend", "fenster", true); schalter(a, "Sterne und Mond", "sterne", true);
    a = gruppe(2, "Form und Tiefe", "Kleinere Ecken als vom Startbildschirm vorgegeben lässt nicht jeder Startbildschirm zu.");
    prozent(a, "3D-Tiefe und Schatten", "tiefe", 0, 2, 1); zahl(a, "Eckenradius", "ecken", -2, 44, 2, -2, x -> x < 0 ? "automatisch" : Math.round(x) + ""); prozent(a, "Abdunkelung hinter der Schrift", "leiste", 0, 0.95f, 0.55f); farben(a, "Akzentfarbe", "akzent", Optik.AKZENTE);
    a = gruppe(3, "Schrift", null);
    wahl(a, "Schriftart", "art", 0, "Standard", "Schmal", "Serifen", "Technisch", "Handschrift"); wahl(a, "Stärke", "staerke", 1, "Dünn", "Normal", "Kräftig"); prozent(a, "Schriftgröße", "schrift", 0.8f, 1.25f, 1); prozent(a, "Größe der Temperatur", "temp", 0.7f, 1.3f, 1); wahl(a, "Schriftfarbe", "textfarbe", 0, "Weiß", "Warmweiß", "Eisblau", "Gold");
    a = gruppe(4, "Rand passend zum Wetter", "Reif bei Kälte, Flirren bei Hitze, sonst ein leichter Schimmer. Mit den Knöpfen unter der Vorschau kannst du jedes Wetter ausprobieren.");
    prozent(a, "Stärke", "rand", 0, 2, 1); prozent(a, "Breite", "breite", 0.4f, 2.2f, 1); prozent(a, "Feine Eislinien bei strengem Frost", "adern", 0, 2, 1); zahl(a, "Reif ab", "frostab", -5, 8, 0.5f, 4.5f, App::grad); zahl(a, "Flirren ab", "hitzeab", 18, 35, 1, 25, App::grad);
    a = gruppe(5, "Wetter im Bild", "Jede Erscheinung einzeln, 0 % schaltet sie aus. Beschlägt die Scheibe, wischt ein Tipp aufs Bild die Stelle für rund 5 Minuten frei.");
    schalter(a, "Bewegung", "bewegung", true); prozent(a, "Alle Effekte zusammen", "effekte", 0, 2, 1);
    for (String[] e : new String[][] {{"Regen", "e_regen"}, {"Tropfen am Glas", "e_tropfen"}, {"Beschlag am Glas", "e_beschlag"}, {"Schnee", "e_schnee"}, {"Hagel", "e_hagel"}, {"Blitze", "e_gewitter"}, {"Nebel", "nebel"}, {"Wind und Böen", "e_wind"}, {"Sonne und Wolken", "e_sonne"}, {"Regenbogen", "e_bogen"}, {"Eis und Raureif", "e_eis"}, {"Hitzeflirren", "e_hitze"}, {"Laub, Blüten, Tiere", "e_natur"}, {"Fluss und Bäume", "e_leben"}, {"Kaminrauch", "e_rauch"}}) prozent(a, e[0], e[1], 0, 2, 1);
    a = gruppe(6, "Obere Leiste und Hinweise", null);
    schalter(a, "Sonnenbogen", "bogen", true); schalter(a, "Uhrzeit neben dem Ort", "uhr", true); schalter(a, "Amtliche Warnungen (DWD)", "dwdan", true); schalter(a, "Countdown für Regen und Schnee", "countdown", true); schalter(a, "Frost und Glätte", "frostan", true); schalter(a, "Schnee, Sturm, Gewitter, Hitze", "hinweise", true); schalter(a, "UV-Index", "uvan", true); schalter(a, "Gräserpollen", "pollenan", true);
    a = gruppe(7, "Untere Leiste", null);
    wahl(a, "Wechselt von selbst", "wechsel", 2, "Nie", "5 s", "10 s", "20 s", "30 s", "60 s"); schalter(a, "Tage", "tage", true); schalter(a, "Wetterbericht", "bericht", true); schalter(a, "Sonne, UV, Wind, Regen", "sonne", true); schalter(a, "Stunden", "stunden", true); schalter(a, "Garten-Tipps", "tipps", true); schalter(a, "Überblenden statt schieben", "blende", false); schalter(a, "Tippen reagiert nicht? Anderen Weg nutzen", "tippweg", false);
    a = gruppe(8, "Ort, Aktualisierung, Erinnerung", null);
    schalter(a, "Standort folgen (außerhalb des Landkreises)", "folgen", true); schalter(a, "Fotos von Seen, Bergen, Sehenswürdigkeiten", "platz", true); wahlWert(a, "Wetter neu laden alle", "neualle", 25, new int[] {15, 25, 55, 115}, "15 min", "30 min", "1 h", "2 h"); schalter(a, "Am Abend an Frost erinnern", "frostmeldung", false);
    knopf(regler, "Aussehen zurücksetzen", false, v -> new AlertDialog.Builder(this).setMessage("Alle Einstellungen zum Aussehen auf Standard setzen?").setPositiveButton("Zurücksetzen", (q, w) -> nimm(0)).setNegativeButton("Abbrechen", null).show());
  }
  private static String grad(float x) { return (x == Math.round(x) ? String.valueOf(Math.round(x)) : String.valueOf(x).replace('.', ',')).replace("-", "\u2212") + "°"; }

  /** 0 Standard, 1 dezent, 2 plastisch, 3 schlicht, 4 voll. */
  static void vorlage(SharedPreferences.Editor e, int nr) {
    for (String[] l : new String[][] {ZAHLEN, WAHL, AN}) for (String k : l) e.remove(k);
    if (nr == 1) e.putFloat("tiefe", 0.5f).putFloat("rand", 0.6f).putFloat("breite", 0.7f).putFloat("adern", 0.3f).putFloat("leiste", 0.45f).putFloat("e_regen", 0.6f).putFloat("e_tropfen", 0.4f).putFloat("e_beschlag", 0.4f).putFloat("e_schnee", 0.6f).putFloat("e_wind", 0.6f).putFloat("e_natur", 0.5f).putFloat("nebel", 0.7f);
    if (nr == 2) e.putFloat("tiefe", 1.8f).putFloat("rand", 1.3f).putFloat("breite", 1.3f).putFloat("farbe", 1.15f).putFloat("temp", 1.1f).putInt("staerke", 2);
    if (nr == 3) e.putFloat("tiefe", 0).putFloat("rand", 0).putFloat("effekte", 0).putBoolean("bewegung", false).putBoolean("bogen", false).putBoolean("fenster", false).putBoolean("sterne", false);
    if (nr == 4) { e.putFloat("tiefe", 1.3f).putFloat("rand", 1.4f).putFloat("breite", 1.5f); for (String k : ZAHLEN) if (k.startsWith("e_") || k.equals("nebel")) e.putFloat(k, 1.5f); }
  }
  private void nimm(int nr) { SharedPreferences.Editor e = d.p.edit(); vorlage(e, nr); e.commit(); einstellungen(); geaendert(true); }

  private void beispiele(LinearLayout l) {
    HorizontalScrollView s = new HorizontalScrollView(this); s.setHorizontalScrollBarEnabled(false); LinearLayout z = new LinearLayout(this); z.setPadding(i(16), 0, i(16), i(4)); s.addView(z); l.addView(s);
String[] t = new String[Wetter.BEISPIELE.length]; for (int k = 0; k < t.length; k++) t[k] = k == 0 ? "Jetzt" : Wetter.BEISPIELE[k].name; chips(z, t, 0, k -> { beispiel = k; male(); });
  }
  interface Nimm { void wert(int k); }
  private void chips(LinearLayout z, String[] t, int an, Nimm f) {
    TextView[] v = new TextView[t.length];
    for (int k = 0; k < t.length; k++) {
      int nr = k; v[k] = text(t[k], 13, Color.WHITE, true); v[k].setGravity(Gravity.CENTER); v[k].setPadding(i(14), 0, i(14), 0); v[k].setFocusable(true); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, i(40)); p.rightMargin = i(8); z.addView(v[k], p);
      v[k].setOnClickListener(q -> { for (int j = 0; j < v.length; j++) farbe(v[j], j == nr); f.wert(nr); });
    }
    for (int j = 0; j < v.length; j++) farbe(v[j], j == an);
  }
  private void farbe(TextView v, boolean an) { v.setBackground(flaeche(an ? 0xFF5CC8FF : 0xFF1E2A36, 20)); v.setTextColor(an ? 0xFF061018 : Color.WHITE); v.setSelected(an); }
  private RippleDrawable flaeche(int f, int ecke) { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(i(ecke)); g.setColor(f); return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, null); }

  /** Aufklappbare Gruppe; es ist immer höchstens eine offen. */
  private LinearLayout gruppe(int nr, String t, String info) {
    TextView k = text((offen == nr ? "▾  " : "▸  ") + t, 16, Color.WHITE, true); k.setGravity(Gravity.CENTER_VERTICAL); k.setPadding(i(14), 0, i(14), 0); k.setBackground(flaeche(0xFF17212C, 14)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, i(52)); p.topMargin = i(10); regler.addView(k, p);
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(i(6), i(4), i(6), i(8)); l.setVisibility(offen == nr ? View.VISIBLE : View.GONE); regler.addView(l);
    if (info != null) { TextView h = text(info, 12, 0xB3FFFFFF, false); h.setPadding(0, i(6), 0, i(2)); l.addView(h); }
    k.setOnClickListener(v -> { offen = offen == nr ? -1 : nr; int y = rolle.getScrollY(); einstellungen(); rolle.post(() -> rolle.scrollTo(0, y)); });
    return l;
  }
  interface Zeige { String text(float x); }
  private void prozent(LinearLayout l, String t, String k, float a, float e, float sonst) { zahl(l, t, k, a, e, 0.05f, sonst, x -> Math.round(x * 100) + " %"); }
  private void zahl(LinearLayout l, String t, String k, float a, float e, float schritt, float sonst, Zeige z) {
    float w = Math.max(a, Math.min(e, d.p.getFloat(k, sonst)));
    TextView v = text(t + "  " + z.text(w), 14, 0xDBFFFFFF, false); v.setPadding(0, i(10), 0, 0); l.addView(v);
    SeekBar s = new SeekBar(this); s.setMax(Math.round((e - a) / schritt)); s.setProgress(Math.round((w - a) / schritt)); s.setContentDescription(t); l.addView(s, new LinearLayout.LayoutParams(-1, i(40)));
    s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar b, int n, boolean u) { if (!u) return; float x = Math.round((a + n * schritt) * 100) / 100f; d.p.edit().putFloat(k, x).apply(); v.setText(t + "  " + z.text(x)); male(); }
      public void onStartTrackingTouch(SeekBar b) {}
      public void onStopTrackingTouch(SeekBar b) { geaendert(false); }
    });
  }
  private void wahl(LinearLayout l, String t, String k, int sonst, String... n) { int[] w = new int[n.length]; for (int j = 0; j < w.length; j++) w[j] = j; wahlWert(l, t, k, sonst, w, n); }
  private void wahlWert(LinearLayout l, String t, String k, int sonst, int[] w, String... n) {
    TextView v = text(t, 14, 0xDBFFFFFF, false); v.setPadding(0, i(10), 0, i(6)); l.addView(v);
    HorizontalScrollView s = new HorizontalScrollView(this); s.setHorizontalScrollBarEnabled(false); LinearLayout z = new LinearLayout(this); s.addView(z); l.addView(s);
    int an = 0, jetzt = d.p.getInt(k, sonst); for (int j = 0; j < w.length; j++) if (w[j] == jetzt) an = j;
    chips(z, n, an, j -> { d.p.edit().putInt(k, w[j]).apply(); geaendert(true); });
  }
  private void farben(LinearLayout l, String t, String k, int[] f) {
    TextView v = text(t, 14, 0xDBFFFFFF, false); v.setPadding(0, i(10), 0, i(6)); l.addView(v); LinearLayout z = new LinearLayout(this); l.addView(z);
    String[] name = {"Passend zum Wetter", "Blau", "Grün", "Gelb", "Orange", "Rot", "Violett", "Weiß"};
    for (int j = 0; j < f.length; j++) {
      int nr = j; TextView c = text(j == 0 ? "A" : "", 13, Color.WHITE, true); c.setGravity(Gravity.CENTER); c.setContentDescription(name[j]); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(j == 0 ? 0xFF1E2A36 : f[j]); g.setStroke(i(3), d.p.getInt(k, 0) == j ? Color.WHITE : 0x00FFFFFF); c.setBackground(g);
      LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, i(36), 1); p.rightMargin = i(6); z.addView(c, p); c.setOnClickListener(q -> { d.p.edit().putInt(k, nr).apply(); int y = rolle.getScrollY(); einstellungen(); rolle.post(() -> rolle.scrollTo(0, y)); geaendert(true); });
    }
  }
  private void schalter(LinearLayout l, String t, String k, boolean sonst) {
    Switch s = new Switch(this); s.setText(t); s.setTextSize(14); s.setTextColor(0xDBFFFFFF); s.setChecked(d.p.getBoolean(k, sonst)); l.addView(s, new LinearLayout.LayoutParams(-1, i(48)));
    s.setOnCheckedChangeListener((b, an) -> {
      d.p.edit().putBoolean(k, an).apply();
      if (k.equals("folgen") || k.equals("platz")) lade(true); else if (k.equals("frostmeldung")) { if (an && android.os.Build.VERSION.SDK_INT >= 33 && !d.darf(Manifest.permission.POST_NOTIFICATIONS)) requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 3); } else geaendert(true);
    });
  }
  private void geaendert(boolean vorschauAuch) { if (isDestroyed()) return; if (vorschauAuch) male(); maler.execute(() -> Widget.alle(this)); }

  @Override protected void onResume() {
    super.onResume();
    zeige();
    lade(d.p.getLong("geladen", 0) < System.currentTimeMillis() - 10 * Wetter.MIN);   // Standort immer prüfen, Wetter nur, wenn es älter ist oder der Ort gewechselt hat
  }

  private void erlaube() {
    if (!d.darfOrt()) {
      if (d.p.getBoolean("gefragt", false) && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
      else { d.p.edit().putBoolean("gefragt", true).apply(); requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}, 1); }
    } else requestPermissions(new String[] {Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2);
  }
  @Override public void onRequestPermissionsResult(int c, String[] r, int[] e) { zeige(); }

  private void lade(boolean jetzt) {
    neuKnopf.setEnabled(false); neuKnopf.setText("Lädt …");
    new Thread(() -> { boolean gut = d.auffrischen(jetzt); runOnUiThread(() -> { neuKnopf.setEnabled(true); neuKnopf.setText(gut ? "Jetzt aktualisieren" : "Ging nicht, noch einmal versuchen"); zeige(); }); }).start();
  }
  private void naechstesFoto() {
    fotoKnopf.setEnabled(false);
    new Thread(() -> {
      int n = d.fotoAnzahl(), a = d.p.getInt("fotonr", 0);
      synchronized (Daten.SPERRE) { for (int k = 1; k < n && !d.nimmFoto(d.ort(), (a + k) % n); k++) { /* nächstes probieren */ } }
      Widget.alle(this); runOnUiThread(this::zeige);
    }).start();
  }
  private void zeige() {
    status.setText(d.status());
    ortKnopf.setVisibility(d.darfImmer() || !d.folgen() ? View.GONE : View.VISIBLE); ortKnopf.setText(d.darfOrt() ? "Standort auf „Immer zulassen“ stellen" : "Standort erlauben");
    platzKnopf.setVisibility(AppWidgetManager.getInstance(this).getAppWidgetIds(new ComponentName(this, Widget.class)).length == 0 ? View.VISIBLE : View.GONE);
    fotoKnopf.setEnabled(true); fotoKnopf.setVisibility(!d.ort().daheim && d.fotoAnzahl() > 1 ? View.VISIBLE : View.GONE);
    male();
  }
  /** Zeichnet die Vorschau neu; beim Ziehen eines Reglers zählt nur der jeweils letzte Stand. */
  private void male() {
    if (isDestroyed()) return;
    int nr = stand.incrementAndGet();
    maler.execute(() -> {
      if (nr != stand.get()) return;
      Wetter w = d.wetter(); if (w == null) return; w.beispiel(beispiel);
      float b = getResources().getDisplayMetrics().widthPixels / px - 32;
      RemoteViews v = Widget.baue(this, d, w, d.foto(w), b, 200, 0, true); Zeichner z = new Zeichner(w, b, 200, 1, d.optik());
      runOnUiThread(() -> { if (isDestroyed()) return; vorschau.removeAllViews(); View a = v.apply(this, vorschau); vorschau.addView(a);
        android.widget.ViewFlipper f = a.findViewById(R.id.seiten); if (f != null) for (int k = 0; k < f.getChildCount(); k++) f.getChildAt(k).setOnClickListener(q -> f.showNext());
        for (int k = 0; k < Widget.FELDER.length; k++) { View t = a.findViewById(Widget.FELDER[k]); float[] m = Widget.feld(k, z, 200); if (t != null) t.setOnClickListener(q -> { d.wische(0, m[0], m[1]); male(); }); } });
    });
  }

  private int i(float dp) { return Math.round(dp * px); }
  private TextView text(String t, float g, int f, boolean fett) { TextView v = new TextView(this); v.setText(t); v.setTextSize(g); v.setTextColor(f); if (fett) v.setTypeface(FETT); return v; }
  private Button knopf(LinearLayout l, String t, boolean haupt, View.OnClickListener k) {
    Button b = new Button(this, null, 0); b.setText(t); b.setTextSize(15); b.setGravity(Gravity.CENTER); b.setTypeface(FETT); b.setTextColor(haupt ? 0xFF061018 : Color.WHITE); b.setClickable(true); b.setFocusable(true);
    b.setBackground(flaeche(haupt ? 0xFF5CC8FF : 0xFF1E2A36, 14)); b.setOnClickListener(k);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, i(48)); p.topMargin = i(10); l.addView(b, p); return b;
  }
}
