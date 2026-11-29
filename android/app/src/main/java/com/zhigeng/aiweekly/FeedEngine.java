package com.zhigeng.aiweekly;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Pattern;

/** Deterministic rules only: no model, embeddings, translation or remote inference. */
public final class FeedEngine {
    public static final TimeZone CHINA = TimeZone.getTimeZone("Asia/Shanghai");
    public static final String[] CATEGORIES = {"大模型", "AI 编程", "研究", "开源"};
    public static final long DAY = 86400000L;
    public static class Article {
        public String id, title, summary, category, source, url, publishedAt;
        public long timestamp;
        public Article(String title, String summary, String url, long timestamp, String source, String fallback) {
            this.title = excerpt(title, 180); this.summary = excerpt(summary, 360);
            this.url = canonicalUrl(url); this.timestamp = timestamp; this.source = source;
            this.publishedAt = date(timestamp); this.id = stableId(this.url);
            this.category = classify(this.title + " " + this.summary, fallback);
        }
    }
    public static String date(long time) { SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US); f.setTimeZone(CHINA); return f.format(new Date(time)); }
    public static String iso(long time) { SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US); f.setTimeZone(TimeZone.getTimeZone("UTC")); return f.format(new Date(time)); }
    public static long parseDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) return -1;
        String s = raw.trim().replaceAll("\\s+", " ");
        s = s.replaceAll("(\\.\\d{3})\\d+(?=Z|[+-]\\d\\d:?\\d\\d$)", "$1");
        if (s.matches(".*T.*")) s = s.replaceAll("Z$", "+0000").replaceAll("([+-]\\d{2}):(\\d{2})$", "$1$2");
        String[] patterns = {"EEE, dd MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm:ss z", "dd MMM yyyy HH:mm:ss Z", "yyyy-MM-dd'T'HH:mm:ss.SSSZ", "yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mmZ", "yyyy-MM-dd"};
        for (String pattern : patterns) {
            SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.US); f.setLenient(false); f.setTimeZone(CHINA);
            ParsePosition p = new ParsePosition(0); Date d = f.parse(s, p);
            if (d != null && p.getIndex() == s.length()) return d.getTime();
        }
        return -1;
    }
    public static long weekStart(long now) {
        Calendar c = Calendar.getInstance(CHINA); c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        c.add(Calendar.DAY_OF_MONTH, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7)); return c.getTimeInMillis();
    }
    public static long nextMonday(long now) { long t = weekStart(now) + 9 * 3600000L; return t > now ? t : t + 7 * DAY; }
    public static boolean weeklyDue(long now, String lastWeek) {
        long monday = weekStart(now); return now >= monday + 9 * 3600000L && !date(monday - 7 * DAY).equals(lastWeek);
    }
    public static String classify(String s, String fallback) {
        s = s.toLowerCase(Locale.ROOT);
        if (Pattern.compile("\\b(codex|copilot|coding|codegen|developer|ide)\\b|编程|代码|开发工具").matcher(s).find()) return "AI 编程";
        if (Pattern.compile("open[- ]source|open weights|hugging face|开源|开放权重").matcher(s).find()) return "开源";
        if (Pattern.compile("\\b(research|paper|benchmark|study)\\b|研究|论文|评测|基准").matcher(s).find()) return "研究";
        for (String c : CATEGORIES) if (c.equals(fallback)) return c;
        return "大模型";
    }
    public static String canonicalUrl(String raw) {
        try {
            URI u = new URI(raw.trim());
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null) return "";
            String host = u.getHost().toLowerCase(Locale.ROOT);
            if (host.equals("localhost") || host.endsWith(".local") || host.contains(":") || host.matches("[0-9.]+")) return "";
            if (u.getPort() != -1 && u.getPort() != 443) return "";
            List<String> kept = new ArrayList<>();
            if (u.getRawQuery() != null) for (String q : u.getRawQuery().split("&")) if (!q.toLowerCase(Locale.ROOT).matches("(utm_[^=]*|fbclid|gclid)=.*")) kept.add(q);
            String path = u.getRawPath(); if (path == null || path.isEmpty()) path = "/";
            return "https://" + host + path + (kept.isEmpty() ? "" : "?" + join("&", kept));
        } catch (Exception e) { return ""; }
    }
    public static String stableId(String s) {
        try { byte[] b = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)); StringBuilder out = new StringBuilder(); for (int i = 0; i < 12; i++) out.append(String.format(Locale.US, "%02x", b[i])); return out.toString(); } catch (Exception e) { throw new IllegalStateException(e); }
    }
    public static String plain(String raw) {
        if (raw == null) return "";
        String s = raw.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ").replaceAll("(?s)<[^>]*>", " ");
        s = s.replace("&nbsp;", " ").replace("&#160;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
        return s.replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
    }
    public static String excerpt(String raw, int max) {
        String s = plain(raw); String[] words = s.split(" "); if (words.length > 60) s = join(" ", Arrays.asList(Arrays.copyOf(words, 60))) + "…";
        return s.codePointCount(0, s.length()) > max ? s.substring(0, s.offsetByCodePoints(0, max)) + "…" : s;
    }
    public static List<Article> merge(List<Article> old, List<Article> fresh, long now) {
        Map<String, Article> map = new LinkedHashMap<>();
        for (Article a : old) if (!a.url.isEmpty()) map.put(a.url, a);
        for (Article a : fresh) if (!a.url.isEmpty()) map.put(a.url, a);
        List<Article> ordered = new ArrayList<>(map.values()); ordered.sort((a,b) -> Long.compare(b.timestamp,a.timestamp));
        Set<String> titles = new HashSet<>(); List<Article> out = new ArrayList<>();
        for (Article a : ordered) {
            if (a.title.isEmpty() || a.timestamp < now - 180 * DAY || a.timestamp > now) continue;
            String key = a.publishedAt + ":" + a.title.toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}\\s]+", "");
            if (titles.add(key)) out.add(a); if (out.size() >= 2000) break;
        }
        return out;
    }
    private static String join(String delimiter,Collection<String> values){StringBuilder b=new StringBuilder();for(String s:values){if(b.length()>0)b.append(delimiter);b.append(s);}return b.toString();}
    private FeedEngine() {}
}
