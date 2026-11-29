package com.zhigeng.aiweekly;

import android.content.Context;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.IOException;

public final class Collector {
    private static final Object COLLECTION_LOCK = new Object();
    public static JSONObject run(Context context, boolean notify) throws Exception {
        synchronized (COLLECTION_LOCK) {
            Repository repo=new Repository(context); long now=System.currentTimeMillis(); JSONArray sources=repo.sources();
            repo.preferences.edit().putString("lastAttemptAt",FeedEngine.iso(now)).apply();
            ExecutorService pool=Executors.newFixedThreadPool(3); List<Future<List<FeedEngine.Article>>> futures=new ArrayList<>();
            List<FeedEngine.Article> fresh=new ArrayList<>(); JSONArray statuses=new JSONArray(); int success=0;
            try {
                for(int i=0;i<sources.length();i++) { JSONObject s=sources.getJSONObject(i); futures.add(pool.submit(() -> FeedParser.parse(FeedFetcher.fetch(s.getString("feed")),s.getString("name"),s.getString("category")))); }
                for(int i=0;i<sources.length();i++) {
                    JSONObject s=sources.getJSONObject(i), status=new JSONObject().put("name",s.getString("name")).put("checkedAt",FeedEngine.iso(now));
                    try { List<FeedEngine.Article> found=futures.get(i).get(50,TimeUnit.SECONDS); fresh.addAll(found); success++; status.put("ok",true).put("count",found.size()); }
                    catch(InterruptedException e) { Thread.currentThread().interrupt(); throw e; }
                    catch(Exception e) { futures.get(i).cancel(true); status.put("ok",false).put("message","暂未连接，保留已保存的资讯；稍后可重试。"); }
                    statuses.put(status);
                }
            } finally { pool.shutdownNow(); }
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            synchronized(Repository.LOCK) {
                JSONObject f=repo.read("feed-v2.json"); f.put("sourceStatus",statuses);
                if(success==0) { repo.write("feed-v2.json",f); throw new IOException("暂时无法读取新闻源，已保留原有资讯。请检查网络后重试。"); }
                List<FeedEngine.Article> old=Repository.articles(f),merged=FeedEngine.merge(old,fresh,now);
                Set<String> present=new HashSet<>(),saved=new HashSet<>();for(FeedEngine.Article a:merged)present.add(a.id);
                JSONArray bookmarks=new JSONArray(repo.preferences.getString("bookmarks","[]"));for(int i=0;i<bookmarks.length();i++)saved.add(bookmarks.getString(i));
                for(FeedEngine.Article a:old)if(saved.contains(a.id)&&present.add(a.id))merged.add(a);
                f.put("articles",Repository.toJson(merged));
                f.put("updatedAt",FeedEngine.iso(now)); f.put("reports",reports(merged,now,success,sources.length(),f.optJSONArray("reports")));
                repo.write("feed-v2.json",f);
            }
            if(notify && repo.enabled() && FeedEngine.weeklyDue(now,repo.preferences.getString("notifiedWeek",""))) {
                JSONObject f=repo.feed(); JSONArray reports=f.getJSONArray("reports"); String id=FeedEngine.date(FeedEngine.weekStart(now)-7*FeedEngine.DAY);
                for(int i=0;i<reports.length();i++) { JSONObject r=reports.getJSONObject(i); if(id.equals(r.getString("id")) && Notifications.weekly(context,r))repo.preferences.edit().putString("notifiedWeek",id).commit(); }
            }
            return repo.feed();
        }
    }
    static JSONArray reports(List<FeedEngine.Article> all,long now,int success,int total,JSONArray previous) throws Exception {
        Map<String,JSONObject> result=new TreeMap<>(Collections.reverseOrder());
        if(previous!=null)for(int i=0;i<previous.length();i++) { JSONObject r=previous.getJSONObject(i); result.put(r.getString("id"),r); }
        long monday=FeedEngine.weekStart(now);
        for(int n=1;n<=8;n++) {
            long start=monday-n*7*FeedEngine.DAY,end=start+7*FeedEngine.DAY; String id=FeedEngine.date(start);
            List<FeedEngine.Article> items=new ArrayList<>(); for(FeedEngine.Article a:all)if(a.timestamp>=start&&a.timestamp<end)items.add(a);
            if(n!=1&&items.isEmpty())continue;
            JSONArray ids=new JSONArray(),highlights=new JSONArray(); Set<String> publishers=new HashSet<>();
            for(FeedEngine.Article a:items){ids.put(a.id);publishers.add(a.source);}
            for(String category:FeedEngine.CATEGORIES){JSONArray group=new JSONArray(); for(FeedEngine.Article a:items)if(category.equals(a.category))group.put(a.id); if(group.length()>0)highlights.put(new JSONObject().put("title",category+" · "+group.length()+" 条").put("body","按关键词与来源归类，以下是本期收录的更新。标题与简介来自发布方，未进行自动翻译或技术解读。").put("articleIds",group));}
            String intro=items.isEmpty()?"本期暂未收录可核对发布日期的资讯。可稍后重新收集。":"本期收录 "+items.size()+" 条更新，来自 "+publishers.size()+" 个来源。";
            intro+=success<0?" 由本机备份重新整理，尚未重新读取新闻源。":" 最近一次收集成功 "+success+"/"+total+" 个新闻源。";
            intro+="订阅提供的历史条目有限，此汇总不代表全网全部更新。";
            JSONObject r=new JSONObject().put("id",id).put("weekStart",id).put("weekEnd",FeedEngine.date(end-1)).put("title","一周 AI 资讯汇总").put("intro",intro).put("articleIds",ids).put("highlights",highlights).put("generatedAt",FeedEngine.iso(now));
            r.put("takeaways",new JSONArray().put("选一条更新，读原文并记下适用场景、证据与限制。").put("结合本周课程，写出它可能影响的一个用户需求或产品假设。").put("以上为固定学习练习，请自行判断资讯内容；应用不生成个性化分析。"));
            result.put(id,r);
        }
        JSONArray out=new JSONArray(); for(JSONObject r:result.values()){out.put(r);if(out.length()>=24)break;} return out;
    }
    private Collector(){}
}
