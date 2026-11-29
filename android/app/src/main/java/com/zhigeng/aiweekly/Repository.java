package com.zhigeng.aiweekly;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class Repository {
    static final Object LOCK = new Object();
    final Context context;
    final SharedPreferences preferences;
    public Repository(Context context) { this.context = context.getApplicationContext(); preferences = this.context.getSharedPreferences("settings-v2", Context.MODE_PRIVATE); }
    public JSONArray sources() throws Exception { try (InputStream in = context.getAssets().open("sources.json")) { return new JSONArray(readAll(in)); } }
    static String readAll(InputStream in) throws IOException { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[8192]; int n; while ((n = in.read(buf)) != -1) { if (b.size() + n > 15_000_000) throw new IOException("文件过大"); b.write(buf,0,n); } return b.toString("UTF-8"); }
    JSONObject read(String name) throws Exception {
        AtomicFile f = new AtomicFile(new File(context.getFilesDir(), name));
        try (InputStream in = f.openRead()) { return new JSONObject(readAll(in)); } catch (FileNotFoundException e) { return new JSONObject(); }
    }
    void write(String name, JSONObject value) throws Exception {
        AtomicFile f = new AtomicFile(new File(context.getFilesDir(), name)); FileOutputStream out = null;
        try { out = f.startWrite(); out.write(value.toString().getBytes(StandardCharsets.UTF_8)); f.finishWrite(out); }
        catch (Exception e) { if (out != null) f.failWrite(out); throw e; }
    }
    public JSONObject feed() throws Exception {
        synchronized (LOCK) {
            JSONObject f = read("feed-v2.json");
            if (!f.has("articles")) { f.put("articles", new JSONArray()); f.put("reports", new JSONArray()); f.put("updatedAt", JSONObject.NULL); }
            f.put("bookmarks", new JSONArray(preferences.getString("bookmarks", "[]"))); f.put("userId", "device");
            f.put("schedule", new JSONObject().put("enabled", enabled()).put("label", "每周一 09:00 后 · 北京时间"));
            f.put("sources", sources()); f.put("notificationsEnabled", Notifications.allowed(context));
            f.put("backgroundScheduled", WeeklyScheduler.scheduled(context));
            f.put("lastAttemptAt", preferences.getString("lastAttemptAt", ""));
            return f;
        }
    }
    public boolean enabled() { return preferences.getBoolean("weeklyEnabled", true); }
    public void setEnabled(boolean enabled) { preferences.edit().putBoolean("weeklyEnabled", enabled).apply(); WeeklyScheduler.configure(context); }
    public JSONObject learning() throws Exception {
        synchronized (LOCK) { JSONObject p = read("learning-v2.json"); if (!p.has("completed")) { p.put("completed", new JSONArray()); p.put("quizzes", new JSONObject()); p.put("notes", new JSONObject()); p.put("project", ""); } return p; }
    }
    public void saveLearning(JSONObject p) throws Exception {
        if (p.toString().length() > 500000 || !(p.opt("completed") instanceof JSONArray) || !(p.opt("quizzes") instanceof JSONObject) || !(p.opt("notes") instanceof JSONObject) || !(p.opt("project") instanceof String)) throw new IllegalArgumentException("学习记录格式不正确");
        JSONArray done = p.getJSONArray("completed"); Set<String> unique = new HashSet<>();
        for (int i=0;i<done.length();i++) { String id=done.getString(i); if (!id.matches("w([1-9]|1[0-2])[ab]") || !unique.add(id)) throw new IllegalArgumentException("课程完成记录不正确"); }
        JSONObject quizzes = p.getJSONObject("quizzes"), notes = p.getJSONObject("notes");
        for (Iterator<String> it=quizzes.keys();it.hasNext();) { String k=it.next(); if (!k.matches("([1-9]|1[0-2])") || !(quizzes.get(k) instanceof Number) || quizzes.getInt(k)<0 || quizzes.getInt(k)>2) throw new IllegalArgumentException("自测记录不正确"); }
        for (Iterator<String> it=notes.keys();it.hasNext();) { String k=it.next(); if (!k.matches("w([1-9]|1[0-2])[ab]") || !(notes.get(k) instanceof String) || notes.getString(k).length()>10000) throw new IllegalArgumentException("笔记格式不正确"); }
        if (p.getString("project").length()>40000) throw new IllegalArgumentException("作品集内容过长");
        synchronized (LOCK) { write("learning-v2.json", p); }
    }
    public void bookmark(String id, boolean saved) throws Exception {
        synchronized (LOCK) { if(!id.matches("[a-f0-9]{24}"))throw new IllegalArgumentException("资讯编号无效");JSONArray raw = new JSONArray(preferences.getString("bookmarks", "[]")); Set<String> ids = new LinkedHashSet<>(); for(int i=0;i<raw.length();i++) ids.add(raw.getString(i)); if (saved) ids.add(id); else ids.remove(id);if(ids.size()>1000)throw new IllegalArgumentException("收藏已达 1000 条，请先整理部分收藏"); if (!preferences.edit().putString("bookmarks", new JSONArray(ids).toString()).commit()) throw new IOException("收藏未保存，请检查手机空间"); }
    }
    public JSONObject backup() throws Exception { synchronized (LOCK) { return new JSONObject().put("app", "zhigeng-ai").put("version",2).put("exportedAt",FeedEngine.iso(System.currentTimeMillis())).put("learning",learning()).put("feed",read("feed-v2.json")).put("bookmarks",new JSONArray(preferences.getString("bookmarks","[]"))); } }
    public void restore(JSONObject backup) throws Exception {
        if (!"zhigeng-ai".equals(backup.optString("app")) || backup.optInt("version")!=2) throw new IllegalArgumentException("请选择知更 AI 2.0 导出的备份");
        JSONObject p=backup.getJSONObject("learning");
        synchronized (LOCK) {
            JSONObject before=backup(), current=read("feed-v2.json"), imported=backup.optJSONObject("feed");
            if(imported!=null && imported.optJSONArray("articles")!=null){
                List<FeedEngine.Article> merged=FeedEngine.merge(articles(current),articles(imported),System.currentTimeMillis());
                current.put("articles",toJson(merged));current.put("reports",Collector.reports(merged,System.currentTimeMillis(),-1,sources().length(),null));
            }
            Set<String> ids=new LinkedHashSet<>();JSONArray existing=before.getJSONArray("bookmarks"),incoming=backup.optJSONArray("bookmarks");
            for(int i=0;i<existing.length();i++)ids.add(existing.getString(i));
            if(incoming!=null)for(int i=0;i<incoming.length()&&ids.size()<1000;i++)if(incoming.getString(i).matches("[a-f0-9]{24}"))ids.add(incoming.getString(i));
            write("before-import-v2.json",before);
            try {saveLearning(p);write("feed-v2.json",current);if(!preferences.edit().putString("bookmarks",new JSONArray(ids).toString()).commit())throw new IOException("备份恢复未完成");}
            catch(Exception e){write("learning-v2.json",before.getJSONObject("learning"));write("feed-v2.json",before.getJSONObject("feed"));preferences.edit().putString("bookmarks",before.getJSONArray("bookmarks").toString()).commit();throw e;}
        }
    }
    static List<FeedEngine.Article> articles(JSONObject f) throws Exception {
        List<FeedEngine.Article> list=new ArrayList<>(); JSONArray a=f.optJSONArray("articles"); if(a==null)return list;
        for(int i=0;i<Math.min(a.length(),3000);i++) { JSONObject v=a.getJSONObject(i); long t=v.optLong("timestamp",FeedEngine.parseDate(v.optString("publishedAt"))); FeedEngine.Article item=new FeedEngine.Article(v.optString("title"),v.optString("summary"),v.optString("url"),t,v.optString("source"),v.optString("category")); if(t>=0 && !item.url.isEmpty())list.add(item); } return list;
    }
    static JSONArray toJson(List<FeedEngine.Article> articles) throws Exception {
        JSONArray out=new JSONArray(); for(FeedEngine.Article a:articles) out.put(new JSONObject().put("id",a.id).put("title",a.title).put("summary",a.summary).put("url",a.url).put("source",a.source).put("category",a.category).put("timestamp",a.timestamp).put("publishedAt",a.publishedAt).put("whyItMatters","来源简介按原文展示，分类由关键词规则匹配；请阅读原文核对细节。")); return out;
    }
}
