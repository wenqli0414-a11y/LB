package com.zhigeng.aiweekly;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.JSONObject;

public final class Notifications {
    static final String CHANNEL="weekly-digest-v2";
    static void create(Context c) {
        if(Build.VERSION.SDK_INT>=26) { NotificationChannel channel=new NotificationChannel(CHANNEL,"每周 AI 资讯汇总",NotificationManager.IMPORTANCE_DEFAULT); channel.setDescription("手机整理周报后发送提醒，不调用 AI 模型。"); c.getSystemService(NotificationManager.class).createNotificationChannel(channel); }
    }
    static boolean allowed(Context c) {
        create(c); NotificationManager m=c.getSystemService(NotificationManager.class);
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
        if(!m.areNotificationsEnabled())return false;
        return Build.VERSION.SDK_INT<26 || m.getNotificationChannel(CHANNEL).getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }
    static boolean weekly(Context c, JSONObject r) throws Exception { return send(c,200,"本周 AI 资讯汇总已整理",r.getString("weekStart")+" — "+r.getString("weekEnd")+" · "+r.getJSONArray("articleIds").length()+" 条更新",r.getString("id")); }
    static boolean test(Context c) { return send(c,201,"知更 AI 通知测试","通知功能已开启。正式周报由手机定时整理。",""); }
    static boolean send(Context c,int id,String title,String body,String report) {
        if(!allowed(c))return false;
        Intent open=new Intent(c,MainActivity.class).putExtra("tab","reports").putExtra("report",report).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending=PendingIntent.getActivity(c,id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
        b.setSmallIcon(com.zhigeng.aiweekly.R.drawable.ic_notification).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(pending).setAutoCancel(true);
        try { c.getSystemService(NotificationManager.class).notify(id,b.build()); return true; } catch(SecurityException e) { return false; }
    }
    private Notifications(){}
}
