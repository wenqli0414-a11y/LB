package com.zhigeng.aiweekly;

import android.app.job.*;
import android.content.*;

public final class WeeklyScheduler {
    static final int WEEKLY=2401, COLLECT=2402;
    static boolean scheduled(Context c) { JobScheduler s=c.getSystemService(JobScheduler.class);return s.getPendingJob(WEEKLY)!=null && s.getPendingJob(COLLECT)!=null; }
    static void configure(Context c) {
        Repository repo=new Repository(c); JobScheduler s=c.getSystemService(JobScheduler.class);
        if(!repo.enabled()){s.cancel(WEEKLY);s.cancel(COLLECT);return;}
        if(s.getPendingJob(COLLECT)==null) s.schedule(base(c,COLLECT).setPeriodic(24*3600000L,4*3600000L).build());
        if(s.getPendingJob(WEEKLY)==null) next(c);
    }
    static JobInfo.Builder base(Context c,int id){return new JobInfo.Builder(id,new ComponentName(c,WeeklyJobService.class)).setPersisted(true).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setBackoffCriteria(30*60000L,JobInfo.BACKOFF_POLICY_EXPONENTIAL);}
    static void next(Context c) {
        Repository r=new Repository(c); if(!r.enabled())return; long now=System.currentTimeMillis();
        // Catch up a missed report, including after a reboot, without resending a delivered edition.
        boolean due=FeedEngine.weeklyDue(now,r.preferences.getString("notifiedWeek","")) && !FeedEngine.date(FeedEngine.weekStart(now)-7*FeedEngine.DAY).equals(r.preferences.getString("collectedWeek",""));
        long delay=due?60000:Math.max(60000,FeedEngine.nextMonday(now)-now);
        c.getSystemService(JobScheduler.class).schedule(base(c,WEEKLY).setMinimumLatency(delay).build());
    }
    private WeeklyScheduler(){}
}
