package com.zhigeng.aiweekly;

import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Fetches only the publisher feeds configured in the APK. */
public final class FeedFetcher {
    public static byte[] fetch(String address) throws Exception {
        String current = address;
        for (int redirects = 0; redirects < 5; redirects++) {
            URI uri = new URI(current);
            if (FeedEngine.canonicalUrl(current).isEmpty()) throw new IOException("订阅地址无效");
            for (InetAddress ip : InetAddress.getAllByName(uri.getHost())) {
                if (ip.isAnyLocalAddress() || ip.isLoopbackAddress() || ip.isLinkLocalAddress() || ip.isSiteLocalAddress() || ip.isMulticastAddress()) throw new IOException("订阅不能访问本地网络");
            }
            HttpsURLConnection c = (HttpsURLConnection) uri.toURL().openConnection();
            c.setConnectTimeout(10000); c.setReadTimeout(10000); c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", "ZhigengAI/2.0 (+RSS-reader; no-AI)");
            c.setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml");
            c.setRequestProperty("Accept-Encoding", "identity");
            try {
                int status = c.getResponseCode();
                if (status >= 300 && status <= 399) { String next = c.getHeaderField("Location"); if (next == null) throw new IOException("订阅重定向缺少地址"); current = uri.resolve(next).toString(); continue; }
                if (status != 200) throw new IOException("来源暂不可用（HTTP " + status + "）");
                if (c.getContentLengthLong() > 3_000_000) throw new IOException("订阅文件过大");
                try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192]; int n; long deadline = System.currentTimeMillis() + 20000;
                    while ((n = in.read(buffer)) != -1) {
                        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                        if (System.currentTimeMillis() > deadline) throw new IOException("订阅读取超时");
                        if (out.size() + n > 3_000_000) throw new IOException("订阅文件过大");
                        out.write(buffer, 0, n);
                    }
                    return out.toByteArray();
                }
            } finally { c.disconnect(); }
        }
        throw new IOException("订阅重定向过多");
    }
    private FeedFetcher() {}
}
