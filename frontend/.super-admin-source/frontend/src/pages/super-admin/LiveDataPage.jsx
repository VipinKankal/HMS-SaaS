import { AlertTriangle, ShieldCheck, UserRound } from 'lucide-react';
import { Badge, Empty, PageHead, Panel } from '../../components/ui';
import { useStore } from '../../context/DemoStore';

const unavailable = {
  storage: ['Storage Management', 'No storage usage, quota, add-on, or verified storage payment API was found.'],
  backups: ['Backups & Recovery', 'No backup history, job, or restore request API was found.'],
  settings: ['Platform Settings', 'No platform settings API was found. Settings are not persisted in browser state.'],
};

export default function LiveDataPage({ kind }) {
  const store = useStore();
  const { selected, hospitals, users, audit, profile, loading, statusLabel } = store;
  let title = 'My Profile';
  let description = 'Authenticated user data from the backend.';
  let body;

  if (unavailable[kind]) {
    [title, description] = unavailable[kind];
    body = <Panel><Empty icon={AlertTriangle} title="Unavailable" description={description}/></Panel>;
  } else if (kind === 'hospital-details') {
    title = 'Hospital Details'; description = 'Live organization, branch and subscription data.';
    body = selected ? <><Panel className="hospital-hero"><div className="hospital-hero-info"><h2>{selected.name}</h2><p>{selected.id} / {selected.flow} / {selected.branches.length} branches</p><Badge tone={selected.status === 'ACTIVE' ? 'green' : 'amber'}>{statusLabel(selected.status)}</Badge></div></Panel><Panel><div className="detail-cards">{selected.branches.map((branch) => <div className="branch-card" key={branch.id}><strong>{branch.name}</strong><small>{branch.id}</small><p>{branch.plan}</p><Badge tone={branch.status === 'ACTIVE' ? 'green' : 'amber'}>{statusLabel(branch.status)}</Badge></div>)}</div><div className="context-banner"><AlertTriangle size={18}/><span>Unsupported owner invitation, billing, storage, backup and portal settings data is not fabricated.</span></div></Panel></> : <Panel><Empty icon={AlertTriangle} title="No hospital selected" description="Select a hospital from the directory."/></Panel>;
  } else if (kind === 'users') {
    title = 'Users & Invitations'; description = 'Live users returned by the backend.';
    body = <Panel><div className="table-scroll"><table><thead><tr><th>USER</th><th>EMAIL</th><th>ORGANIZATION</th><th>ROLES</th><th>STATUS</th></tr></thead><tbody>{users.map((user) => <tr key={user.id}><td>{`${user.firstName || ''} ${user.lastName || ''}`.trim() || '-'}</td><td>{user.email}</td><td>{hospitals.find((hospital) => hospital.id === user.organizationId)?.name || 'Platform'}</td><td>{(user.roles || []).map((role) => role.code).join(', ') || '-'}</td><td><Badge tone={user.status === 'ACTIVE' ? 'green' : 'amber'}>{statusLabel(user.status)}</Badge></td></tr>)}</tbody></table></div>{!loading && !users.length && <Empty icon={UserRound} title="No users found" description="No accessible users were returned by the backend."/>}</Panel>;
  } else if (kind === 'security') {
    title = 'Security & Audit'; description = 'Real audit events returned by the backend.';
    body = <Panel><div className="table-scroll"><table><thead><tr><th>ACTION</th><th>MODULE</th><th>RESOURCE</th><th>TIME</th></tr></thead><tbody>{audit.map((item) => <tr key={item.id}><td>{item.action}</td><td>{item.module || '-'}</td><td>{item.entityType || '-'}</td><td>{item.timestamp ? new Date(item.timestamp).toLocaleString() : '-'}</td></tr>)}</tbody></table></div>{!loading && !audit.length && <Empty icon={ShieldCheck} title="No audit events available" description="The API returned no accessible audit records."/>}</Panel>;
  } else if (kind === 'analytics') {
    title = 'Analytics & Reports'; description = 'Only metrics supported by complete backend APIs are shown.';
    body = <Panel><div className="detail-cards"><div className="detail-stat"><span>Hospitals</span><strong>{hospitals.length}</strong></div><div className="detail-stat"><span>Branches</span><strong>{hospitals.reduce((sum, hospital) => sum + hospital.branches.length, 0)}</strong></div></div><div className="context-banner"><AlertTriangle size={18}/><span>No global revenue, storage utilization, or growth-series aggregate endpoint was verified.</span></div></Panel>;
  } else {
    body = <><Panel className="profile-hero"><span className="profile-avatar">{(profile?.firstName || profile?.name || 'U').slice(0, 1)}</span><div><h2>{[profile?.firstName, profile?.lastName].filter(Boolean).join(' ') || profile?.name || 'Current user'}</h2><p>{profile?.email || '-'}</p><Badge tone="blue">{(profile?.roles || []).map((role) => role.code || role).join(', ') || 'SUPER_ADMIN'}</Badge></div></Panel><Panel><div className="context-banner"><AlertTriangle size={18}/><span>Profile update and password-change APIs were not verified. Unsupported mutations are disabled.</span></div></Panel></>;
  }
  return <div><PageHead title={title} description={description}/>{body}</div>;
}
