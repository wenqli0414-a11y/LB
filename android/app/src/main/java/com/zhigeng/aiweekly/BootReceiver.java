package com.zhigeng.aiweekly;
import android.content.*;
public class BootReceiver extends BroadcastReceiver {
    public void onReceive(Context context,Intent intent){WeeklyScheduler.configure(context);if(Intent.ACTION_TIME_CHANGED.equals(intent.getAction())||Intent.ACTION_TIMEZONE_CHANGED.equals(intent.getAction()))WeeklyScheduler.next(context);}
}
