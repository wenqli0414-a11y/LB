import { useCallback,useEffect,useRef,useState } from 'react';
import { Bookmark,ExternalLink } from 'lucide-react';
import type { Article,Feed } from '../lib/types';
import { request,native,isAndroid } from '../lib/client';
import { Header,Navigation,Empty,Sheet,type Tab } from './Shared';
import { News,ArticleRow } from './News';
import { Reports } from './Reports';
import Learning from './Learning';
import Settings from './Settings';
export type DeviceFeed=Feed & {sources:{name:string;url:string;language:string}[];sourceStatus?:{name:string;ok:boolean;count?:number;message?:string}[];notificationsEnabled:boolean;backgroundScheduled:boolean;lastAttemptAt?:string};
export default function ReaderApp(){
 const [tab,setTab]=useState<Tab>('news'),[feed,setFeed]=useState<DeviceFeed|null>(null),[filter,setFilter]=useState('全部'),[report,setReport]=useState('');
 const [article,setArticle]=useState<Article|null>(null),[refreshing,setRefreshing]=useState(false),[saving,setSaving]=useState<string|null>(null),[error,setError]=useState(''),[message,setMessage]=useState('');
 const busy=useRef(false),bookmarkBusy=useRef(false);const toast=useCallback((s:string)=>setMessage(s),[]);
 const load=useCallback(async()=>{const f=await request<DeviceFeed>('feed');setFeed(f);return f;},[]);
 const collect=useCallback(async()=>{if(busy.current)return;busy.current=true;setRefreshing(true);setError('');try{const f=await native<DeviceFeed>('refresh');setFeed(f);const failed=f.sourceStatus?.filter(s=>!s.ok).length||0;toast(failed?`已收集可连接的来源，${failed} 个来源暂未连接。`:'资讯和周报已更新');}catch(e){setError((e as Error).message);await load().catch(()=>{});}finally{busy.current=false;setRefreshing(false);}},[load,toast]);
 useEffect(()=>{function locationChanged(){const q=new URLSearchParams(location.search);const t=q.get('tab');setTab(['news','reports','learn','saved','settings'].includes(t||'')?t as Tab:'news');setReport(q.get('report')||'');}locationChanged();
   void load().then(f=>{if(isAndroid()&&!f.updatedAt)void collect();}).catch(e=>setError(e.message));
   const resume=()=>void load().catch(e=>setError(e.message));const home=()=>navigate('news');const showToast=(e:Event)=>toast((e as CustomEvent<string>).detail);
   window.addEventListener('popstate',locationChanged);window.addEventListener('native-resume',resume);window.addEventListener('native-home',home);window.addEventListener('app-toast',showToast);
   return()=>{window.removeEventListener('popstate',locationChanged);window.removeEventListener('native-resume',resume);window.removeEventListener('native-home',home);window.removeEventListener('app-toast',showToast);};
 },[load,collect,toast]);
 useEffect(()=>{if(!message)return;const id=setTimeout(()=>setMessage(''),5000);return()=>clearTimeout(id);},[message]);
 function navigate(t:Tab){setTab(t);setArticle(null);history.pushState(null,'',`/index.html?tab=${t}`);window.scrollTo(0,0);}
 async function toggle(id:string){if(!feed||bookmarkBusy.current)return;bookmarkBusy.current=true;setSaving(id);try{await request('bookmark',{articleId:id,saved:!feed.bookmarks.includes(id)});await load();}catch(e){toast((e as Error).message);}finally{bookmarkBusy.current=false;setSaving(null);}}
 return <div className="app-shell"><Header navigate={navigate}/><main id="main-content">{!isAndroid()?<p className="notice">界面预览 · 安装 APK 后可收集资讯并开启手机通知。</p>:null}{error?<div className="notice" role="alert">{error}<button className="text-button" disabled={refreshing} onClick={()=>void collect()}>重新收集</button></div>:null}{!feed?<div className="loading-state"><h1>知更 AI</h1><p>正在打开本机内容…</p></div>:<>
 {tab==='news'?<News articles={feed.articles.slice(0,160)} report={feed.reports[0]} filter={filter} setFilter={setFilter} bookmarks={feed.bookmarks} saving={saving} toggle={id=>void toggle(id)} openArticle={setArticle} openReport={()=>navigate('reports')} refresh={()=>void collect()} refreshing={refreshing}/>:null}
 {tab==='reports'?<Reports reports={feed.reports} articles={feed.articles} selected={report} select={setReport} toast={toast}/>:null}
 {tab==='learn'?<Learning userId="device" toast={toast}/>:null}
 {tab==='saved'?<><div className="page-heading"><h1>值得留下，慢慢读。</h1><p>收藏保存在这台手机，随时回来继续阅读。</p></div>{feed.articles.filter(a=>feed.bookmarks.includes(a.id)).length?feed.articles.filter(a=>feed.bookmarks.includes(a.id)).map(a=><ArticleRow key={a.id} article={a} saved saving={saving===a.id} toggle={()=>void toggle(a.id)} open={()=>setArticle(a)}/>):<Empty title="留住一个好想法" detail="点击资讯旁的收藏图标，就能在这里找到它。"/>}</>:null}
 {tab==='settings'?<Settings feed={feed} refresh={load} toast={toast}/>:null}
 </>}</main><Navigation active={tab} navigate={navigate}/>{message?<div className="toast" role="status" onClick={()=>setMessage('')}>{message}</div>:null}{article?<Sheet title="资讯详情" close={()=>setArticle(null)}><p className="eyeline">{article.category} · {article.source}</p><h2>{article.title}</h2><p className="small muted">发布于 {article.publishedAt}（北京时间）</p><p className="article-detail-summary">{article.summary}</p><p className="notice">简介来自新闻订阅；分类由关键词规则匹配。英文保留原文，不进行自动翻译或技术解读。</p><div className="button-row"><a className="primary" href={article.url} target="_blank" rel="noopener noreferrer"><ExternalLink size={17}/>阅读原文</a><button className="secondary" disabled={saving===article.id} onClick={()=>void toggle(article.id)}><Bookmark size={17}/>{feed?.bookmarks.includes(article.id)?'取消收藏':'收藏资讯'}</button></div></Sheet>:null}</div>;
}
