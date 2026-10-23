import { ChevronLeft, ChevronRight, HeartPulse, LogOut } from 'lucide-react';
import { useQuery } from '@tanstack/react-query';
import { companyService } from '../../../api/company.api';
import { NAV } from '../config/navigation';

export default function Sidebar({ collapsed, mobileOpen, setCollapsed, setMobileOpen, current, go, unread, setLogoutOpen }) {
const company = useQuery({ queryKey: ['platform-company', 'current'], queryFn: companyService.current });
return <>
    {mobileOpen && <button className="sidebar-overlay" aria-label="Close navigation" onClick={() => setMobileOpen(false)}/>}
    <aside className={`sidebar ${collapsed ? 'sidebar-collapsed' : ''} ${mobileOpen ? 'sidebar-open' : ''}`}>
      <div className="sidebar-brand"><span className="brand-symbol"><HeartPulse size={24}/></span>{!collapsed && <div><strong>HMS SaaS</strong><small>COMMAND CENTER</small></div>}<button className="collapse-btn" title="Collapse sidebar" onClick={() => setCollapsed(!collapsed)}>{collapsed ? <ChevronRight size={16}/> : <ChevronLeft size={16}/>}</button></div>
      <nav className="sidebar-nav" aria-label="Main navigation">{NAV.map((group) => <div className="nav-group" key={group.title}>{!collapsed && <div className="nav-label">{group.title}</div>}{group.items.map(([title, Icon, slug]) => <button key={slug} title={title} className={`nav-item ${current === slug ? 'nav-active' : ''}`} onClick={() => go(slug)}><Icon size={18}/>{!collapsed && <span>{title}</span>}{!collapsed && slug === 'alerts' && unread > 0 && <span className="nav-count">{unread}</span>}</button>)}</div>)}</nav>
      <div className="sidebar-bottom">{!collapsed && <div className="sidebar-company-name" title={company.data?.name || ''}>{company.data?.name || (company.isLoading ? 'Loading company…' : 'Company unavailable')}</div>}<button className="nav-item logout-item" onClick={() => setLogoutOpen(true)}><LogOut size={18}/>{!collapsed && <span>Logout</span>}</button></div>
    </aside>
</>;
}
