import { useEffect, useMemo, useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Building2, Copy, CreditCard, Hospital, Mail } from 'lucide-react';
import { invitationService } from '../../../../../src/services/invitation';
import { Badge, Btn, Empty, Field, PageHead, Panel, Tabs } from '../../components/ui';
import { useStore } from '../../context/DemoStore';

const tenantUrl = (slug) => slug ? `${import.meta.env.VITE_TENANT_PROTOCOL || 'http'}://${slug}.${import.meta.env.VITE_TENANT_BASE_DOMAIN || 'vishukankal.com'}${import.meta.env.VITE_TENANT_PORT || ':5173'}/login` : null;
const label = (value) => value ? String(value).replaceAll('_', ' ') : '—';
const date = (value) => value ? new Date(value).toLocaleString() : '—';

export default function HospitalDetails({ go }) {
  const { hospitals, selected, selectedId, setSelectedId, subscriptions, plans, statusLabel, notify } = useStore();
  const { organizationId } = useParams();
  const [tab, setTab] = useState('Overview');
  useEffect(() => { if (organizationId && hospitals.some((hospital) => hospital.id === organizationId)) setSelectedId(organizationId); }, [organizationId, hospitals, setSelectedId]);
  const invitations = useQuery({ queryKey: ['hospital-invitations', selected?.id], queryFn: () => invitationService.list({ organizationId: selected.id, page: 0, size: 100 }), enabled: Boolean(selected?.id), retry: false });
  const rows = invitations.data?.content || [];
  const related = useMemo(() => subscriptions.filter((item) => item.organizationId === selected?.id), [subscriptions, selected?.id]);
  if (organizationId && !hospitals.some((hospital) => hospital.id === organizationId) && hospitals.length) return <Empty title="Hospital not found" description="The requested organization is missing or you are not authorized to view it."/>;
  if (!selected) return <Empty title="No hospitals" description="No organization is available to this account."/>;
  const url = tenantUrl(selected.slug);
  const copy = async (value, message) => { if (value) { await navigator.clipboard?.writeText(value); notify(message); } };
  const tabs = ['Overview', 'Branches', 'Subscriptions', 'Owner Invitation', 'Billing', 'Storage & Portal'];
  return <>
    <PageHead title="Hospital Details" description="Live organization, branch, subscription and invitation data." action={<Btn variant="outline" onClick={() => go('hospitals')}><ArrowLeft size={16}/> All Hospitals</Btn>}/>
    <div className="hospital-picker"><Field label="SELECT HOSPITAL"><select value={selectedId || ''} onChange={(e) => { setSelectedId(e.target.value); setTab('Overview'); go(`hospital-details/${e.target.value}`); }}>{hospitals.map((h) => <option value={h.id} key={h.id}>{h.name}</option>)}</select></Field></div>
    <Panel className="hospital-hero"><span className="hospital-hero-logo"><Hospital size={30}/></span><div className="hospital-hero-info"><div className="hero-title"><h2>{selected.name}</h2><Badge tone={selected.status === 'ACTIVE' ? 'green' : 'amber'}>{statusLabel(selected.status)}</Badge></div><p><span>Organization UUID: {selected.id}</span><button className="icon-btn" aria-label="Copy organization UUID" onClick={() => copy(selected.id, 'Organization UUID copied.')}><Copy size={15}/></button><span>·</span><span>{selected.flow}</span><span>·</span><span>{selected.branches.length} branches</span></p>{url ? <div className="hero-domain">{url}<button aria-label="Copy hospital login URL" onClick={() => copy(url, 'Hospital login URL copied.')}><Copy size={15}/></button></div> : <p className="muted-text">A tenant login URL is unavailable because this organization has no slug.</p>}</div></Panel>
    <Panel className="detail-panel"><Tabs items={tabs} active={tab} onChange={setTab}/><div className="detail-content">
      {tab === 'Overview' && <div className="info-list"><div><span>Hospital code</span><strong>{selected.code}</strong></div><div><span>Slug</span><strong>{selected.slug || 'Not configured'}</strong></div><div><span>Company ID</span><strong>{selected.companyId}</strong></div><div><span>Primary email</span><strong>{selected.email}</strong></div><div><span>Phone</span><strong>{selected.phone || '—'}</strong></div><div><span>Address</span><strong>{[selected.addressLine1, selected.city, selected.state, selected.country, selected.postalCode].filter(Boolean).join(', ') || '—'}</strong></div><div><span>Workflow</span><Badge tone="blue">{selected.flow}</Badge></div></div>}
      {tab === 'Branches' && <div className="detail-cards">{selected.branches.map((branch) => <div className="branch-card" key={branch.id}><div className="branch-card-head"><span className="branch-icon"><Building2 size={20}/></span><div><strong>{branch.name}</strong><small>{branch.id}</small></div><Badge tone={branch.status === 'ACTIVE' ? 'green' : 'amber'}>{label(branch.status)}</Badge></div><div className="branch-card-grid"><span>Code<strong>{branch.code}</strong></span><span>Subscription scope<strong>{branch.subscription?.branchId ? 'Branch' : branch.subscription ? 'Organization' : 'None'}</strong></span><span>Selected plan<strong>{branch.plan}</strong></span></div></div>)}{!selected.branches.length && <Empty title="No branches" description="No branches are recorded for this organization."/>}</div>}
      {tab === 'Subscriptions' && <><div className="context-banner"><CreditCard size={20}/><span>{selected.flow === 'FLOW-01' ? 'FLOW-01: one organization-level subscription (branch_id = NULL) applies to the main branch.' : 'FLOW-02: each branch has its own subscription.'}</span></div><div className="table-scroll"><table><thead><tr><th>ID</th><th>SCOPE</th><th>SELECTED PLAN</th><th>STATUS</th><th>DATES</th></tr></thead><tbody>{related.map((sub) => { const plan = plans.find((p) => p.id === sub.planId); return <tr key={sub.id}><td><small>{sub.id}</small></td><td>{sub.branchId ? `Branch ${sub.branchId}` : 'Organization'}</td><td>{plan?.name || sub.planId}</td><td><Badge tone={sub.status === 'ACTIVE' ? 'green' : 'amber'}>{label(sub.status)}</Badge></td><td>{date(sub.currentPeriodEnd || sub.trialEndAt || sub.startAt)}</td></tr>; })}</tbody></table></div>{!related.length && <p className="muted-text">No subscriptions returned by the authorized subscriptions API.</p>}</>}
      {tab === 'Owner Invitation' && <><h3 className="section-subhead"><Mail size={17}/> Owner invitations</h3>{invitations.isLoading && <p className="muted-text">Loading invitations…</p>}{invitations.isError && <p className="form-error">Invitation records could not be loaded.</p>}{rows.map((item) => <div className="simple-row" key={item.id}><div><strong>{item.email}</strong><p>{item.roleCode} · created {date(item.createdAt)} · expires {date(item.expiresAt)}</p></div><div><Badge tone={item.status === 'ACCEPTED' ? 'green' : 'amber'}>{label(item.status)}</Badge><small className="muted-text">Delivery status is not exposed by the invitations API.</small></div></div>)}{!invitations.isLoading && !rows.length && <p className="muted-text">No owner invitation records returned.</p>}</>}
      {tab === 'Billing' && <p className="muted-text">Billing and payment details are not exposed by the current authorized API. Pending subscriptions do not grant paid entitlements.</p>}
      {tab === 'Storage & Portal' && <><div className="info-list"><div><span>Portal URL</span><strong>{url || 'Unavailable: organization slug missing'}</strong></div><div><span>Tenant setting</span><strong>{selected.slug ? 'Organization-level slug; branches do not receive subdomains.' : 'No tenant slug'}</strong></div></div><p className="muted-text">Storage values are not shown because no authorized API returns allocation or usage data.</p></>}
    </div></Panel>
  </>;
}
