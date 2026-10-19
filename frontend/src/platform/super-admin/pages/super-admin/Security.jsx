import { useState } from 'react';
import { ClipboardList, KeyRound, Search, ShieldCheck } from 'lucide-react';
import { Badge, Empty, PageHead, Panel } from '../../components/ui';
import { useStore } from '../../context/DemoStore';

export default function Security() {
  const { audit } = useStore(); const [query, setQuery] = useState('');
  const filtered = audit.filter((a) => `${a.action} ${a.target} ${a.detail}`.toLowerCase().includes(query.toLowerCase()));
  return <><PageHead title="Security & Audit" description="Review privileged demo actions and platform security controls."/><div className="backup-summary"><Panel><span className="stat-icon tone-green"><ShieldCheck size={22}/></span><strong>Tenant Isolation</strong><p>Enforced by backend in production</p><Badge tone="amber">Not tested here</Badge></Panel><Panel><span className="stat-icon tone-blue"><KeyRound size={22}/></span><strong>MFA & Sessions</strong><p>Authentication requires backend</p><Badge tone="amber">Demo only</Badge></Panel><Panel><span className="stat-icon tone-purple"><ClipboardList size={22}/></span><strong>Audit Events</strong><p>{audit.length} local demo events</p><Badge tone="blue">Local state</Badge></Panel></div><Panel><div className="panel-heading"><div><h2>Audit Activity</h2><p>Actions performed within this demo</p></div><div className="search-field search-small"><Search size={17}/><input aria-label="Search audit events" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search events..."/></div></div><div className="table-scroll"><table><thead><tr><th>EVENT</th><th>TARGET</th><th>DETAIL</th><th>TIME</th></tr></thead><tbody>{filtered.map((a) => <tr key={a.id}><td><strong>{a.action}</strong></td><td>{a.target}</td><td>{a.detail}</td><td>{a.time}</td></tr>)}</tbody></table></div>{filtered.length === 0 && <Empty icon={Search} title="No events found" description="Try another search."/>}</Panel></>;
}
