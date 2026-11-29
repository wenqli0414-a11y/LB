package com.zhigeng.aiweekly;

import android.app.job.*;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.*;

public class WeeklyJobService extends JobService {
    private final ConcurrentHashMap<Integer,FutureTask<Void>> work=new ConcurrentHashMap<>();
    public boolean onStartJob(JobParameters p) {
        if(!new Repository(this).enabled())return false;
        FutureTask<Void> task=new FutureTask<>(() -> {
            boolean retry=false;
            try {
                Collector.run(this,true);
                if(p.getJobId()==WeeklyScheduler.WEEKLY) new Repository(this).preferences.edit().putString("collectedWeek",FeedEngine.date(FeedEngine.weekStart(System.currentTimeMillis())-7*FeedEngine.DAY)).commit();
            } catch(Exception e) { retry=true; }
            final boolean shouldRetry=retry;
            new Handler(Looper.getMainLooper()).post(() -> { if(work.remove(p.getJobId())!=null){jobFinished(p,shouldRetry);if(!shouldRetry&&p.getJobId()==WeeklyScheduler.WEEKLY)WeeklyScheduler.next(this);} });
            return null;
        });
        work.put(p.getJobId(),task);new Thread(task,"zhigeng-collection").start();return true;
    }
    public boolean onStopJob(JobParameters p){FutureTask<Void> t=work.remove(p.getJobId());if(t!=null)t.cancel(true);return new Repository(this).enabled();}
    public void onDestroy(){for(FutureTask<Void> t:work.values())t.cancel(true);work.clear();super.onDestroy();}
}
