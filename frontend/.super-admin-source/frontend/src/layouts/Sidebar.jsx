import { ChevronDown, ChevronLeft, ChevronRight, HeartPulse, LogOut, ShieldCheck } from 'lucide-react';
import { NAV } from '../config/navigation';

export default function Sidebar({ collapsed, mobileOpen, setCollapsed, setMobileOpen, current, go, unread, setLogoutOpen }) {
return <>
    {mobileOpen && <button className="sidebar-overlay" aria-label="Close navigation" onClick={() => setMobileOpen(false)}/>}
    <aside className={`sidebar ${collapsed ? 'sidebar-collapsed' : ''} ${mobileOpen ? 'sidebar-open' : ''}`}>
      <div className="sidebar-brand"><span className="brand-symbol"><HeartPulse size={24}/></span>{!collapsed && <div><strong>HMS SaaS</strong><small>COMMAND CENTER</small></div>}<button className="collapse-btn" title="Collapse sidebar" onClick={() => setCollapsed(!collapsed)}>{collapsed ? <ChevronRight size={16}/> : <ChevronLeft size={16}/>}</button></div>
      <div className="sidebar-workspace">{!collapsed && <><span className="workspace-avatar"><ShieldCheck size={18}/></span><div><strong>Platform Console</strong><small>SUPER_ADMIN</small></div><ChevronDown size={15}/></>}</div>
      <nav className="sidebar-nav" aria-label="Main navigation">{NAV.map((group) => <div className="nav-group" key={group.title}>{!collapsed && <div className="nav-label">{group.title}</div>}{group.items.map(([title, Icon, slug]) => <button key={slug} title={title} className={`nav-item ${current === slug ? 'nav-active' : ''}`} onClick={() => go(slug)}><Icon size={18}/>{!collapsed && <span>{title}</span>}{!collapsed && slug === 'alerts' && unread > 0 && <span className="nav-count">{unread}</span>}</button>)}</div>)}</nav>
      <div className="sidebar-bottom">{!collapsed && <div className="sidebar-domain"><span className="domain-dot"/> vishukankal.com <small>API-backed console</small></div>}<button className="nav-item logout-item" onClick={() => setLogoutOpen(true)}><LogOut size={18}/>{!collapsed && <span>Logout</span>}</button></div>
    </aside>
</>;
}
