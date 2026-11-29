package com.zhigeng.aiweekly;

import org.w3c.dom.*;
import javax.xml.parsers.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class FeedParser {
    public static List<FeedEngine.Article> parse(byte[] data, String source, String fallback) throws Exception {
        String xml = new String(data, StandardCharsets.UTF_8);
        String markup=xml.replaceAll("(?s)<!\\[CDATA\\[.*?\\]\\]>","").replaceAll("(?s)<!--.*?-->","").toLowerCase(Locale.ROOT);
        if (markup.contains("<!doctype") || markup.contains("<!entity") || xml.indexOf('\0') >= 0) throw new IllegalArgumentException("不支持含外部实体的订阅");
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance(); f.setNamespaceAware(true); f.setExpandEntityReferences(false);
        for (String feature : new String[]{"http://xml.org/sax/features/external-general-entities", "http://xml.org/sax/features/external-parameter-entities", "http://apache.org/xml/features/nonvalidating/load-external-dtd"}) { try { f.setFeature(feature, false); } catch (ParserConfigurationException ignored) {} }
        DocumentBuilder b = f.newDocumentBuilder(); b.setEntityResolver((publicId, systemId) -> { throw new org.xml.sax.SAXException("外部实体已关闭"); });
        Document doc = b.parse(new ByteArrayInputStream(data)); String root = doc.getDocumentElement().getLocalName();
        boolean atom = "feed".equals(root); if (!atom && !"rss".equals(root) && !"RDF".equals(root)) throw new IllegalArgumentException("不是 RSS / Atom 新闻订阅");
        NodeList entries = doc.getElementsByTagNameNS("*", atom ? "entry" : "item"); List<FeedEngine.Article> result = new ArrayList<>();
        for (int i = 0; i < Math.min(entries.getLength(), 500); i++) {
            Element e = (Element) entries.item(i); String title = text(e, "title"), link = text(e, "link");
            if (atom) { link = ""; for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element && "link".equals(n.getLocalName())) { Element l = (Element) n; if (l.getAttribute("rel").isEmpty() || "alternate".equals(l.getAttribute("rel"))) { link = l.getAttribute("href"); break; } } }
            if (!atom && link.isEmpty()) { String guid = text(e, "guid"); if (guid.startsWith("https://")) link = guid; }
            String published = atom ? text(e, "published") : text(e, "pubDate"); if (published.isEmpty()) published = text(e, "date");
            long time = FeedEngine.parseDate(published); if (time < 0) continue;
            String summary = atom ? text(e, "summary") : text(e, "description");
            if (summary.isEmpty()) summary = "来源未提供简介，请打开原文阅读。";
            FeedEngine.Article a = new FeedEngine.Article(title, summary, link, time, source, fallback); if (!a.url.isEmpty() && !a.title.isEmpty()) result.add(a);
        }
        return result;
    }
    private static String text(Element e, String name) {
        for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element && name.equals(n.getLocalName() == null ? n.getNodeName() : n.getLocalName())) return n.getTextContent().trim(); return "";
    }
    private FeedParser() {}
}
