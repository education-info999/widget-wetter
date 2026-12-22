package de.lengenfeld.wetter;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Hintergrund-Aktualisierung: alle 15 Minuten (kürzer erlaubt Android nicht) oder sofort auf Tipp. */
public final class Auftrag extends JobService {
  static final int REGELMAESSIG = 1, SOFORT = 2;

  static void plane(Context x) {
    JobScheduler s = x.getSystemService(JobScheduler.class);
    if (s.getPendingJob(REGELMAESSIG) == null) s.schedule(new JobInfo.Builder(REGELMAESSIG, new ComponentName(x, Auftrag.class)).setPeriodic(15 * Wetter.MIN).setPersisted(true).build());
  }
  static void sofort(Context x) {
    x.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(SOFORT, new ComponentName(x, Auftrag.class)).setExpedited(true).build());
  }
  static void ende(Context x) { x.getSystemService(JobScheduler.class).cancelAll(); }

  @Override public boolean onStartJob(JobParameters p) {
    new Thread(() -> {
      boolean gut = false;
      try { gut = new Daten(this).auffrischen(p.getJobId() == SOFORT); } finally { jobFinished(p, !gut); }   // bei einem Fehler versucht es Android nach kurzer Pause noch einmal
    }, "auffrischen").start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return p.getJobId() == SOFORT; }
}
