package com.zhigeng.aiweekly;

import org.json.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class CoreTest {
    static int checks=0;
    static void check(boolean value,String message){checks++;if(!value)throw new AssertionError(message);}
    static void rejected(Checked block,String message)throws Exception{boolean rejected=false;try{block.run();}catch(Exception e){rejected=true;}check(rejected,message);}
    interface Checked {void run() throws Exception;}
    static byte[] xml(String s){return s.getBytes(StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception{
        long now=FeedEngine.parseDate("2026-11-30T09:00:00+08:00"),start=FeedEngine.parseDate("2026-11-23");
        check(now>0,"ISO timestamp");check(FeedEngine.parseDate("Mon, 30 Nov 2026 01:00:00 +0000")==now,"RSS timezone");
        check(FeedEngine.parseDate("2026-11-30T01:00:00Z")==now,"UTC date");
        check(FeedEngine.parseDate("2026-02-30")==-1,"reject invalid calendar date");check(FeedEngine.parseDate("2026-11-23 nonsense")==-1,"reject trailing invalid date");
        check(FeedEngine.date(FeedEngine.weekStart(now)).equals("2026-11-30"),"Monday boundary");
        check(FeedEngine.date(FeedEngine.weekStart(now-9*3600000L-1)).equals("2026-11-23"),"Sunday boundary");
        check(!FeedEngine.weeklyDue(now-1,""),"no weekly notification before Monday 09:00");
        check(FeedEngine.weeklyDue(now,""),"weekly notification at 09:00");check(!FeedEngine.weeklyDue(now,"2026-11-23"),"no duplicate notification");
        check(FeedEngine.nextMonday(now)==now+7*FeedEngine.DAY,"next Monday");check(FeedEngine.nextMonday(now-1)==now,"schedule near boundary");
        check(FeedEngine.date(FeedEngine.weekStart(FeedEngine.parseDate("2027-01-01"))).equals("2026-12-28"),"year boundary");
        check(FeedEngine.canonicalUrl("https://EXAMPLE.com/a?utm_source=x&id=3#section").equals("https://example.com/a?id=3"),"deduplicate tracking links");
        for(String url:new String[]{"javascript:alert(1)","http://example.com","https://127.0.0.1/a","https://localhost/a","https://name:secret@example.com/","file:///tmp/a","https://example.com:444/a"})check(FeedEngine.canonicalUrl(url).isEmpty(),"unsafe URL rejected");
        check(FeedEngine.classify("Codex coding update","大模型").equals("AI 编程"),"coding category");check(FeedEngine.classify("开放权重发布","大模型").equals("开源"),"open-source category");
        check(FeedEngine.classify("Benchmark paper","大模型").equals("研究"),"research category");
        String rss="<rss version='2.0'><channel><item><title>Research paper</title><link>https://example.com/paper?utm_medium=x</link><pubDate>Mon, 23 Nov 2026 02:00:00 +0000</pubDate><description><![CDATA[<p>Original summary</p><script>unsafe()</script>]]></description></item><item><title>No date</title><link>https://example.com/no</link></item><item><title>Bad date</title><link>https://example.com/bad</link><pubDate>nonsense</pubDate></item></channel></rss>";
        List<FeedEngine.Article> parsed=FeedParser.parse(xml(rss),"Test publisher","研究");check(parsed.size()==1,"skip undated items");check(parsed.get(0).summary.equals("Original summary"),"strip HTML and scripts");
        String atom="<feed xmlns='http://www.w3.org/2005/Atom'><entry><title>Atom news</title><link rel='self' href='https://example.com/api'/><link rel='alternate' href='https://example.com/story'/><published>2026-11-24T03:00:00Z</published><summary>Original text</summary></entry><entry><title>Updated only</title><link href='https://example.com/updated'/><updated>2026-11-24T03:00:00Z</updated></entry></feed>";
        List<FeedEngine.Article> atomItems=FeedParser.parse(xml(atom),"Atom publisher","大模型");check(atomItems.size()==1,"updated date must not replace publication date");check(atomItems.get(0).url.endsWith("story"),"Atom alternate link");
        check(FeedParser.parse(xml(rss.replace("Original summary","Code example: &lt;!doctype html&gt;")),"Test publisher","研究").size()==1,"escaped article code is not an XML DTD");
        check(FeedParser.parse(xml(rss.replace("Original summary","Code example: <!doctype html>")),"Test publisher","研究").size()==1,"CDATA article code is not an XML DTD");
        rejected(()->FeedParser.parse(xml("<!DOCTYPE x [<!ENTITY secret SYSTEM 'file:///etc/passwd'>]><rss><channel/></rss>"),"bad","研究"),"XXE rejected");
        rejected(()->FeedParser.parse(xml("<html><body>login required</body></html>"),"bad","研究"),"HTML challenge rejected");
        List<FeedEngine.Article> items=new ArrayList<>(parsed);items.addAll(atomItems);
        items.add(new FeedEngine.Article("Research paper","Updated description","https://example.com/paper",parsed.get(0).timestamp,"Test publisher","研究"));
        items.add(new FeedEngine.Article("Future","bad","https://example.com/future",now+FeedEngine.DAY,"Test publisher","大模型"));
        items.add(new FeedEngine.Article("Too old","bad","https://example.com/old",now-181*FeedEngine.DAY,"Test publisher","大模型"));
        items.add(new FeedEngine.Article("Next week","new","https://example.com/new-week",FeedEngine.weekStart(now),"Test publisher","大模型"));
        List<FeedEngine.Article> merged=FeedEngine.merge(Collections.emptyList(),items,now);check(merged.size()==3,"deduplication and future/old exclusion");
        JSONArray reports=Collector.reports(merged,now,4,6,null);JSONObject report=reports.getJSONObject(0);
        check(report.getString("weekStart").equals("2026-11-23")&&report.getString("weekEnd").equals("2026-11-29"),"complete prior week");
        check(report.getJSONArray("articleIds").length()==2,"new Monday news excluded from prior week");
        check(report.getString("intro").contains("4/6"),"partial-source coverage visible");
        int grouped=0;for(int i=0;i<report.getJSONArray("highlights").length();i++)grouped+=report.getJSONArray("highlights").getJSONObject(i).getJSONArray("articleIds").length();
        check(grouped==2,"category statistics reconcile");
        JSONArray again=Collector.reports(merged,now,4,6,reports);check(again.length()==reports.length(),"report refresh is idempotent");
        JSONArray empty=Collector.reports(Collections.emptyList(),now,6,6,null);check(empty.getJSONObject(0).getJSONArray("articleIds").length()==0&&empty.getJSONObject(0).getString("intro").contains("暂未收录"),"honest empty report");
        System.out.println("PASS "+checks+" deterministic collection/report checks");
        if(args.length>=2){
            Path workspace=Paths.get(args[0]);JSONArray sources=new JSONArray(Files.readString(workspace.resolve("android/app/src/main/assets/sources.json")));List<FeedEngine.Article> live=new ArrayList<>();JSONArray states=new JSONArray();
            for(int i=0;i<sources.length();i++){JSONObject s=sources.getJSONObject(i);Path path=workspace.resolve(".build-tools/feeds/"+i+".xml");List<FeedEngine.Article> a=FeedParser.parse(Files.readAllBytes(path),s.getString("name"),s.getString("category"));check(!a.isEmpty(),"live feed has dated news: "+s.getString("name"));live.addAll(a);states.put(new JSONObject().put("name",s.getString("name")).put("ok",true).put("count",a.size()));System.out.println("LIVE "+s.getString("name")+": "+a.size()+" dated items");}
            long actual=System.currentTimeMillis();List<FeedEngine.Article> sorted=FeedEngine.merge(Collections.emptyList(),live,actual);JSONObject feed=new JSONObject().put("articles",Repository.toJson(sorted)).put("reports",Collector.reports(sorted,actual,6,6,null)).put("bookmarks",new JSONArray()).put("userId","device").put("updatedAt",FeedEngine.iso(actual)).put("sources",sources).put("sourceStatus",states).put("schedule",new JSONObject().put("enabled",true).put("label","每周一 09:00 后 · 北京时间")).put("notificationsEnabled",false).put("backgroundScheduled",true);
            Files.writeString(Paths.get(args[1]),feed.toString());System.out.println("LIVE merged "+sorted.size()+" recent items; "+feed.getJSONArray("reports").length()+" reports. Fixture is QA-only, not embedded in APK.");
        }
    }
}
