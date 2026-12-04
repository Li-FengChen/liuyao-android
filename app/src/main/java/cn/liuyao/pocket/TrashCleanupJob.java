package cn.liuyao.pocket;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.util.Log;

public final class TrashCleanupJob extends JobService {
    private static final int JOB_ID = 0x4c5907;
    private static final String EXPIRES_AT = "expiresAt";
    private final Handler main = new Handler(Looper.getMainLooper());
    private JobParameters running;

    static void schedule(Context context, long expiresAt) {
        schedule(context, expiresAt, false);
    }

    private static void schedule(Context context, long expiresAt, boolean replace) {
        if (expiresAt == 0) return;
        JobScheduler scheduler = context.getSystemService(JobScheduler.class);
        if (scheduler == null) return;
        try {
            long now = System.currentTimeMillis();
            JobInfo pending = scheduler.getPendingJob(JOB_ID);
            if (!replace && pending != null) {
                long earlier = pending.getExtras().getLong(EXPIRES_AT);
                if (earlier > now && earlier <= expiresAt) return;
            }
            PersistableBundle extras = new PersistableBundle();
            extras.putLong(EXPIRES_AT, expiresAt);
            long delay = Math.max(0, expiresAt - now);
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(context, TrashCleanupJob.class))
                    .setMinimumLatency(delay).setOverrideDeadline(delay).setPersisted(true).setExtras(extras).build();
            if (scheduler.schedule(job) != JobScheduler.RESULT_SUCCESS) Log.w("Liuyao", "Unable to schedule trash cleanup");
        } catch (RuntimeException failure) {
            Log.w("Liuyao", "Unable to schedule trash cleanup", failure);
        }
    }

    @Override public boolean onStartJob(JobParameters params) {
        running = params;
        new Thread(() -> {
            try {
                long next = new AppStorage(getApplicationContext()).purgeExpired();
                main.post(() -> finish(params, next, false));
            } catch (Exception failure) {
                Log.w("Liuyao", "Unable to clean expired readings", failure);
                main.post(() -> finish(params, 0, true));
            }
        }, "liuyao-trash").start();
        return true;
    }

    private void finish(JobParameters job, long next, boolean retry) {
        if (running != job) return;
        running = null;
        jobFinished(job, retry);
        if (!retry) schedule(this, next, true);
    }

    @Override public boolean onStopJob(JobParameters params) {
        if (running == params) running = null;
        return true;
    }
}
