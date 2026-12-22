package de.lengenfeld.wetter;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;

/** Frost-Erinnerung am Abend, höchstens einmal je Tag; nur wenn sie eingeschaltet ist. */
final class Meldung {
  static void pruefe(Daten d) {
    try {
      if (!d.p.getBoolean("frostmeldung", false) || !d.darf(Manifest.permission.POST_NOTIFICATIONS)) return;
      Wetter w = d.wetter(); if (w == null || w.stunde(w.now) < 17 || w.stunde(w.now) > 22 || d.p.getLong("gemeldet", 0) == w.heute) return;
      double kalt = 99; for (Wetter.Stunde h : w.stunden) if (h.at > w.now && h.at < w.now + 16 * Wetter.HR) kalt = Math.min(kalt, h.t);
      if (kalt > 0) return;
      NotificationManager m = d.x.getSystemService(NotificationManager.class);
      m.createNotificationChannel(new NotificationChannel("frost", "Frost-Erinnerung", NotificationManager.IMPORTANCE_DEFAULT));
      m.notify(1, new Notification.Builder(d.x, "frost").setSmallIcon(R.drawable.flocke).setContentTitle("Heute Nacht Frost").setContentText((w.ort.daheim ? "Lengenfeld" : w.ort.name) + ": bis " + Wetter.grad(kalt)).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE)
          .setContentIntent(PendingIntent.getActivity(d.x, 1, new Intent(d.x, App.class), PendingIntent.FLAG_IMMUTABLE)).build());
      d.p.edit().putLong("gemeldet", w.heute).apply();
    } catch (RuntimeException e) { android.util.Log.w("Wetter", "Meldung: " + e.getClass().getSimpleName()); }
  }
}
