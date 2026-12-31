package com.wififix.watch;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Backup schedule: persisted periodic job that survives reboots. */
public final class PeriodicJobService extends JobService {

    @Override
    public boolean onStartJob(JobParameters params) {
        Fixer.apply(this);
        jobFinished(params, false);
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
