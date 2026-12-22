package de.lengenfeld.wetter;

import android.app.Activity;
import android.os.Bundle;

/** Unsichtbar und sofort wieder zu: nimmt den Tipp auf die untere Leiste entgegen (zweiter Weg, abschaltbar). */
public final class Tipp extends Activity {
  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (Widget.WEITER.equals(getIntent().getAction())) { Widget.merke(this, getIntent()); android.content.Context x = getApplicationContext(); new Thread(() -> Widget.alle(x)).start(); }
    finish(); overridePendingTransition(0, 0);
  }
}
