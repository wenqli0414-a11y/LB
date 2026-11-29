import { emptyProgress } from './curriculum';
export type NativeResult = { id: string; data: unknown; error?: string };
declare global { interface Window { NativeBridge?: { post: (id:string,action:string,body:string)=>void }; __nativeReply: (result:NativeResult)=>void } }
const pending=new Map<string,{resolve:(v:unknown)=>void;reject:(e:Error)=>void;timer:ReturnType<typeof setTimeout>}>();
window.__nativeReply=(result)=>{const call=pending.get(result.id);if(!call)return;clearTimeout(call.timer);pending.delete(result.id);if(result.error)call.reject(new Error(result.error));else call.resolve(result.data);};
export const isAndroid=()=>Boolean(window.NativeBridge);
export function native<T=Record<string,unknown>>(action:string,body:unknown={}):Promise<T>{
  if(!window.NativeBridge)return Promise.reject(new Error('请在安卓安装包中使用此功能。浏览器仅供界面预览。'));
  const id=`call_${Date.now()}_${Math.random().toString(36).slice(2)}`;
  return new Promise((resolve,reject)=>{const timer=setTimeout(()=>{pending.delete(id);reject(new Error('操作等待时间较长，请稍后查看结果。'));},action==='refresh'?180000:300000);pending.set(id,{resolve:resolve as (v:unknown)=>void,reject,timer});window.NativeBridge!.post(id,action,JSON.stringify(body));});
}
export async function request<T>(path:string,body?:unknown):Promise<T>{
  if(window.NativeBridge)return native<T>(path,path==='learning'&&body!==undefined?{value:body}:body||{});
  // A local preview never fetches a Site or silently invokes a remote service.
  if(path==='learning'){if(body!==undefined)writeLocal('preview-learning',body);return (readLocal('preview-learning')||emptyProgress) as T;}
  if(path==='bookmark')return {} as T;
  if(path==='feed')return {articles:[],reports:[],bookmarks:[],updatedAt:null,userId:'device',schedule:{enabled:false,label:'安装 APK 后可开启'},sources:[],sourceStatus:[],notificationsEnabled:false,backgroundScheduled:false} as T;
  throw new Error('请在安卓安装包中收集资讯。');
}
export function readLocal<T>(key:string):T|null{try{return JSON.parse(localStorage.getItem(key)||'null');}catch{return null;}}
export function writeLocal(key:string,value:unknown){localStorage.setItem(key,JSON.stringify(value));}
export function downloadText(filename:string,text:string){
  if(window.NativeBridge){void native<{saved?:boolean}>('export',{filename,text}).then(r=>{if(r.saved)window.dispatchEvent(new CustomEvent('app-toast',{detail:'文件已保存'}));}).catch(e=>window.dispatchEvent(new CustomEvent('app-toast',{detail:e.message})));return;}
  const url=URL.createObjectURL(new Blob([text],{type:'text/markdown;charset=utf-8'}));const a=document.createElement('a');a.href=url;a.download=filename;a.click();setTimeout(()=>URL.revokeObjectURL(url),1000);
}
