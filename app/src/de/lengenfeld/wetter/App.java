package de.lengenfeld.wetter;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Einrichten, Vorschau und Einstellungen. */
public final class App extends Activity {
  private Daten d;
  private float px;
  private TextView status;
  private FrameLayout vorschau;
  private Button ortKnopf, fotoKnopf, neuKnopf;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    d = new Daten(this); px = getResources().getDisplayMetrics().density;
    LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(i(16), i(16), i(16), i(32));
    ScrollView s = new ScrollView(this); s.setFitsSystemWindows(true); s.addView(l); setContentView(s);
    l.addView(text("Wetter Lengenfeld", 24, Color.WHITE, true));
    status = text("", 14, 0xDBFFFFFF, false); status.setPadding(0, i(6), 0, i(12)); l.addView(status);
    vorschau = new FrameLayout(this); l.addView(vorschau, new LinearLayout.LayoutParams(-1, i(200)));
    ortKnopf = knopf(l, "", true, v -> erlaube());
    neuKnopf = knopf(l, "Jetzt aktualisieren", false, v -> lade(true));
    fotoKnopf = knopf(l, "Anderes Ortsfoto", false, v -> naechstesFoto());
    knopf(l, "Widget zum Startbildschirm hinzufügen", false, v -> AppWidgetManager.getInstance(this).requestPinAppWidget(new ComponentName(this, Widget.class), null, null));
    TextView t = text("Aussehen", 16, Color.WHITE, true); t.setPadding(0, i(20), 0, i(4)); l.addView(t);
    regler(l, "Helligkeit", "hell", 0.6f, 1.4f, d.hell()); regler(l, "Deckkraft", "deck", 0.3f, 1f, d.deck()); regler(l, "Leisten", "leiste", 0f, 0.9f, d.leiste());
    schalter(l, "Regen und Schnee bewegt", "bewegung", d.bewegung()); schalter(l, "Standort folgen (außerhalb des Landkreises)", "folgen", d.folgen());
    TextView h = text("Im Landkreis Weißenburg-Gunzenhausen wird dein Standort nur hier auf dem Handy geprüft. Außerhalb gehen die auf rund 100 m gerundeten Koordinaten an Open-Meteo, Bright Sky, BigDataCloud und Wikipedia. Kommen Updates zu selten: App-Info > Akku > „Nicht eingeschränkt“.", 12, 0xB3FFFFFF, false); h.setPadding(0, i(16), 0, 0); l.addView(h);
  }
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
    fotoKnopf.setEnabled(true); fotoKnopf.setVisibility(!d.ort().daheim && d.fotoAnzahl() > 1 ? View.VISIBLE : View.GONE);
    new Thread(() -> {
      Wetter w = d.wetter(); if (w == null) return;
      float b = getResources().getDisplayMetrics().widthPixels / px - 32;
      RemoteViews v = Widget.baue(this, d, w, d.foto(w), b, 200, 0);
      runOnUiThread(() -> { if (isDestroyed()) return; vorschau.removeAllViews(); View a = v.apply(this, vorschau); vorschau.addView(a);
        android.widget.ViewFlipper f = a.findViewById(R.id.seiten); for (int k = 0; k < f.getChildCount(); k++) f.getChildAt(k).setOnClickListener(q -> f.showNext()); });
    }).start();
  }

  private int i(float dp) { return Math.round(dp * px); }
  private TextView text(String t, float g, int f, boolean fett) { TextView v = new TextView(this); v.setText(t); v.setTextSize(g); v.setTextColor(f); if (fett) v.setTypeface(Zeichner.FETT); return v; }
  private Button knopf(LinearLayout l, String t, boolean haupt, View.OnClickListener k) {
    Button b = new Button(this, null, 0); b.setText(t); b.setTextSize(15); b.setGravity(Gravity.CENTER); b.setTypeface(Zeichner.FETT); b.setTextColor(haupt ? 0xFF061018 : Color.WHITE); b.setClickable(true); b.setFocusable(true);
    GradientDrawable g = new GradientDrawable(); g.setCornerRadius(i(14)); g.setColor(haupt ? 0xFF5CC8FF : 0xFF1E2A36); b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), g, null)); b.setOnClickListener(k);
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, i(48)); p.topMargin = i(10); l.addView(b, p); return b;
  }
  private void regler(LinearLayout l, String t, String k, float a, float e, float w) {
    TextView v = text(t + "  " + Math.round(w * 100) + " %", 14, 0xDBFFFFFF, false); v.setPadding(0, i(10), 0, 0); l.addView(v);
    SeekBar s = new SeekBar(this); s.setMax(Math.round((e - a) * 20)); s.setProgress(Math.round((w - a) * 20)); s.setContentDescription(t); l.addView(s, new LinearLayout.LayoutParams(-1, i(40)));
    s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar b, int n, boolean u) { if (!u) return; float x = a + n / 20f; d.p.edit().putFloat(k, x).apply(); v.setText(t + "  " + Math.round(x * 100) + " %"); }
      public void onStartTrackingTouch(SeekBar b) {}
      public void onStopTrackingTouch(SeekBar b) { zeige(); new Thread(() -> Widget.alle(App.this)).start(); }
    });
  }
  private void schalter(LinearLayout l, String t, String k, boolean w) {
    Switch s = new Switch(this); s.setText(t); s.setTextSize(14); s.setTextColor(0xDBFFFFFF); s.setChecked(w); l.addView(s, new LinearLayout.LayoutParams(-1, i(48)));
    s.setOnCheckedChangeListener((b, an) -> { d.p.edit().putBoolean(k, an).apply(); if (k.equals("folgen")) lade(true); else { zeige(); new Thread(() -> Widget.alle(this)).start(); } });
  }
}
