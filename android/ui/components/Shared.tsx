import { Bell, Bookmark, BookOpen, GraduationCap, House, Settings, X, Check } from 'lucide-react';
import { useEffect, useRef } from 'react';
export type Tab = 'news' | 'reports' | 'learn' | 'saved' | 'settings';
export const navItems = [{ id: 'news', label: '本周', icon: House }, { id: 'reports', label: '周报', icon: BookOpen }, { id: 'learn', label: '成长', icon: GraduationCap }, { id: 'saved', label: '收藏', icon: Bookmark }, { id: 'settings', label: '设置', icon: Settings }] as const;
export function Mark({ className = '' }: { className?: string }) { return <svg viewBox="0 0 40 40" className={`brand-mark ${className}`} aria-hidden="true"><path d="M20 1C17 14 14 17 1 20c13 3 16 6 19 19 3-13 6-16 19-19C26 17 23 14 20 1Z" fill="currentColor" /></svg>; }
export function Header({ navigate }: { navigate: (tab: Tab) => void }) { return <header className="topbar"><button className="brand" onClick={() => navigate('news')} aria-label="知更 AI 首页"><Mark /><span>知更 AI</span></button><span className="desktop-tagline">在变化中，持续成长。</span><button className="icon-button" aria-label="通知设置" onClick={() => navigate('settings')}><Bell size={24} /></button></header>; }
export function Navigation({ active, navigate }: { active: Tab; navigate: (tab: Tab) => void }) { return <nav className="bottom-nav" aria-label="主导航">{navItems.map(({ id, label, icon: Icon }) => <button key={id} className={active === id ? 'nav-item active' : 'nav-item'} onClick={() => navigate(id)} aria-current={active === id ? 'page' : undefined}><Icon size={23} strokeWidth={1.7} /><span>{label}</span></button>)}</nav>; }
export function Empty({ title, detail }: { title: string; detail: string }) { return <div className="empty"><Mark /><h3>{title}</h3><p>{detail}</p></div>; }
export function Sheet({ title, close, children }: { title: string; close: () => void; children: React.ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => { const dialog = ref.current; dialog?.showModal(); return () => dialog?.close(); }, []);
  return <dialog ref={ref} className="sheet" onCancel={close} onClick={e => { if (e.target === ref.current) close(); }}><div className="sheet-top"><span>{title}</span><button onClick={close} className="icon-button" aria-label="关闭详情"><X /></button></div><div className="sheet-body">{children}</div></dialog>;
}
export function Completion({ done }: { done: boolean }) { return <span className={`completion ${done ? 'done' : ''}`} aria-label={done ? '已完成' : '未完成'}>{done ? <Check size={15} /> : null}</span>; }
