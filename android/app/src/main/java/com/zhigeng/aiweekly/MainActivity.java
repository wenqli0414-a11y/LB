package com.zhigeng.aiweekly;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import android.view.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final String HOST="appassets.androidplatform.net";
    private WebView web;
    private final ExecutorService commands=Executors.newSingleThreadExecutor();
    private final ExecutorService network=Executors.newSingleThreadExecutor();
    private String permissionId, fileId, fileBody;
    private boolean ready=false;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b); getWindow().setStatusBarColor(Color.WHITE);getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|(Build.VERSION.SDK_INT>=26?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
        web=new WebView(this); setContentView(web);
        // Target 35 enforces edge-to-edge: keep app content out of system bars.
        if(Build.VERSION.SDK_INT>=30) web.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(i.left,i.top,i.right,i.bottom);return insets;});
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportMultipleWindows(false);s.setJavaScriptCanOpenWindowsAutomatically(false);
        if(Build.VERSION.SDK_INT>=26)s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptCookie(false);web.addJavascriptInterface(new Bridge(),"NativeBridge");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView view,WebResourceRequest request){
                Uri u=request.getUrl();
                if(!"https".equals(u.getScheme())||!HOST.equals(u.getHost()))return denied();
                String path=u.getPath(); if(path==null||path.equals("/"))path="/index.html";
                if(!path.matches("/[A-Za-z0-9_-]+\\.(html|js|css|json|png|svg)"))return denied();
                String mime=path.endsWith(".js")?"application/javascript":path.endsWith(".css")?"text/css":path.endsWith(".json")?"application/json":path.endsWith(".svg")?"image/svg+xml":path.endsWith(".png")?"image/png":"text/html";
                try { WebResourceResponse r=new WebResourceResponse(mime,"UTF-8",getAssets().open(path.substring(1)));Map<String,String> headers=new HashMap<>();headers.put("Content-Security-Policy","default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'none'; frame-src 'none'; base-uri 'none'; form-action 'none'");headers.put("X-Content-Type-Options","nosniff");r.setResponseHeaders(headers);return r; }catch(IOException e){return denied();}
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest request){Uri u=request.getUrl();if(HOST.equals(u.getHost())&&"https".equals(u.getScheme()))return false;openExternal(u.toString());return true;}
            @Override public void onPageFinished(WebView view,String url){ready=true;}
        });
        Notifications.create(this);WeeklyScheduler.configure(this);web.loadUrl(entry(getIntent()));
    }
    private WebResourceResponse denied(){return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
    private String entry(Intent i){String tab="reports".equals(i.getStringExtra("tab"))?"reports":"news";String report=i.getStringExtra("report");return "https://"+HOST+"/index.html?tab="+tab+(report!=null&&report.matches("\\d{4}-\\d{2}-\\d{2}")?"&report="+report:"");}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(web!=null)web.loadUrl(entry(intent));}
    @Override protected void onResume(){super.onResume();if(ready&&web!=null)web.evaluateJavascript("window.dispatchEvent(new Event('native-resume'))",null);WeeklyScheduler.configure(this);}
    @Override public void onBackPressed(){web.evaluateJavascript("(()=>{const d=document.querySelector('dialog[open]');if(d){d.querySelector('[aria-label=\"关闭详情\"]')?.click();return true;}if(new URLSearchParams(location.search).get('tab')!=='news'){window.dispatchEvent(new CustomEvent('native-home'));return true;}return false;})()",r->{if(!"true".equals(r))super.onBackPressed();});}
    @Override protected void onDestroy(){ready=false;commands.shutdownNow();network.shutdownNow();if(web!=null){web.removeJavascriptInterface("NativeBridge");web.destroy();web=null;}super.onDestroy();}
    private void reply(String id,Object data,String error){runOnUiThread(()->{if(web==null||isFinishing())return;try{JSONObject response=new JSONObject().put("id",id).put("data",data==null?JSONObject.NULL:data);if(error!=null)response.put("error",error);web.evaluateJavascript("window.__nativeReply("+response.toString()+")",null);}catch(Exception ignored){}});}
    private void openExternal(String url){if(FeedEngine.canonicalUrl(url).isEmpty())return;try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE));}catch(ActivityNotFoundException e){new AlertDialog.Builder(this).setMessage("没有找到浏览器，请安装浏览器后打开课程或资讯原文。").setPositiveButton("知道了",null).show();}}
    private void export(String id,String filename,String body){
        if(fileId!=null){reply(id,null,"请先完成上一次文件操作");return;}
        fileId=id;fileBody=body;
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(filename.endsWith(".json")?"application/json":"text/markdown").putExtra(Intent.EXTRA_TITLE,filename.replaceAll("[/\\\\]","-"));
        try{startActivityForResult(intent,50);}catch(ActivityNotFoundException e){fileId=null;fileBody=null;reply(id,null,"手机缺少文件保存应用");}
    }
    public final class Bridge {
        @JavascriptInterface public void post(String id,String action,String raw){
            if(id==null||!id.matches("[a-zA-Z0-9_-]{1,60}")||raw==null||raw.length()>600000)return;
            ExecutorService executor="refresh".equals(action)?network:commands;
            executor.execute(()->{try{
                Repository repo=new Repository(MainActivity.this);JSONObject p=new JSONObject(raw);Object result=new JSONObject().put("ok",true);
                switch(action){
                    case "feed":result=repo.feed();break;
                    case "refresh":result=Collector.run(MainActivity.this,true);break;
                    case "learning":if(p.has("value"))repo.saveLearning(p.getJSONObject("value"));result=repo.learning();break;
                    case "bookmark":repo.bookmark(p.getString("articleId"),p.getBoolean("saved"));break;
                    case "schedule":repo.setEnabled(p.getBoolean("enabled"));result=repo.feed();break;
                    case "notify-test":result=new JSONObject().put("sent",Notifications.test(MainActivity.this));break;
                    case "notify-enable":runOnUiThread(()->{
                        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){if(permissionId!=null){reply(id,null,"请先完成系统权限选择");return;}permissionId=id;requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},60);}
                        else if(!Notifications.allowed(MainActivity.this)){Intent intent=Build.VERSION.SDK_INT>=26?new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()):new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()));startActivity(intent);reply(id,new JSONObject(),null);}
                        else reply(id,new JSONObject(),null);
                    });return;
                    case "export":String name=p.optString("filename","知更AI.md"),body=p.getString("text");runOnUiThread(()->export(id,name,body));return;
                    case "backup":String backup=repo.backup().toString(2);runOnUiThread(()->export(id,"知更AI-备份-"+FeedEngine.date(System.currentTimeMillis())+".json",backup));return;
                    case "restore":runOnUiThread(()->{if(fileId!=null){reply(id,null,"请先完成上一次文件操作");return;}new AlertDialog.Builder(MainActivity.this).setTitle("从备份恢复").setMessage("恢复会替换本机学习进度和笔记。建议先导出当前备份，再选择要恢复的 JSON 文件。").setNegativeButton("取消",(d,w)->reply(id,new JSONObject(),null)).setPositiveButton("选择备份",(d,w)->{fileId=id;try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json"),51);}catch(ActivityNotFoundException e){fileId=null;reply(id,null,"手机缺少文件选择应用");}}).show();});return;
                    case "share":String text=p.getString("text");runOnUiThread(()->{try{startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text),"分享周报"));reply(id,new JSONObject(),null);}catch(Exception e){reply(id,null,"分享未完成，请使用导出");}});return;
                    case "open":String url=p.getString("url");runOnUiThread(()->openExternal(url));break;
                    default:throw new IllegalArgumentException("不支持的操作");
                }
                reply(id,result,null);
            }catch(Exception e){reply(id,null,e.getMessage()==null?"操作未完成，请重试":e.getMessage());}});
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] grants){super.onRequestPermissionsResult(request,names,grants);if(request==60&&permissionId!=null){String id=permissionId;permissionId=null;reply(id,new JSONObject(),null);}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if((request!=50&&request!=51)||fileId==null)return;String id=fileId,body=fileBody;fileId=null;fileBody=null;if(result!=RESULT_OK||data==null||data.getData()==null){reply(id,new JSONObject(),null);return;}Uri uri=data.getData();commands.execute(()->{try{
        if(request==50){try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("无法打开保存位置");out.write(body.getBytes(StandardCharsets.UTF_8));}reply(id,new JSONObject().put("saved",true),null);}
        else{try(InputStream in=getContentResolver().openInputStream(uri)){new Repository(this).restore(new JSONObject(Repository.readAll(in)));}runOnUiThread(()->web.evaluateJavascript("localStorage.clear();location.reload()",null));reply(id,new JSONObject().put("restored",true),null);}
    }catch(Exception e){reply(id,null,"文件操作未完成："+e.getMessage());}});}
}
