import { useMemo, useState } from 'react';
import { ArrowRight, Hospital, Plus, RefreshCw, Search, Trash2 } from 'lucide-react';
import { Badge, Btn, Empty, Modal, PageHead, Panel } from '../../components/ui';
import { useStore } from '../../context/DemoStore';
import { organizationService } from '../../../../services/organization';

export default function Hospitals({ go }) {
  const { hospitals, loading, error, refresh, setSelectedId, statusLabel, notify } = useStore();
  const [search, setSearch] = useState(''); const [status, setStatus] = useState('ALL');
  const [removing, setRemoving] = useState(null);
  const [removeError, setRemoveError] = useState(null);
  const [confirmName, setConfirmName] = useState('');
  const [deleting, setDeleting] = useState(false);
  const rows = useMemo(() => hospitals.filter((item) => (`${item.name} ${item.code} ${item.email}`).toLowerCase().includes(search.toLowerCase()) && (status === 'ALL' || item.status === status)), [hospitals, search, status]);
  const open = (hospital) => { setSelectedId(hospital.id); go(`hospital-details/${hospital.id}`); };
  const remove = async () => {
    if (!removing || confirmName !== removing.name || deleting) return;
    setRemoveError(null);
    setDeleting(true);
    try {
      await organizationService.delete(removing.id, confirmName);
      await refresh();
      notify(`${removing.name} was permanently deleted.`);
      setRemoving(null);
    } catch (err) {
      setRemoveError(err.message || 'Could not remove this hospital.');
    } finally {
      setDeleting(false);
    }
  };
  return <><PageHead title="Hospitals Directory" description="Live organizations from the HMS SaaS API." action={<div className="quick-actions"><Btn variant="outline" onClick={refresh} disabled={loading}><RefreshCw size={16}/> Refresh</Btn><Btn onClick={() => go('create-hospital')}><Plus size={17}/> Create Hospital</Btn></div>}/>{error && <Panel><p className="form-error">{error}</p></Panel>}<Panel><div className="toolbar"><div className="search-field"><Search size={18}/><input aria-label="Search hospitals" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search name, code or email..."/></div><select aria-label="Filter by status" value={status} onChange={(event) => setStatus(event.target.value)}><option value="ALL">All statuses</option>{[...new Set(hospitals.map((item) => item.status))].map((value) => <option value={value} key={value}>{statusLabel(value)}</option>)}</select></div><div className="table-scroll"><table><thead><tr><th>HOSPITAL</th><th>ORGANIZATION ID</th><th>WORKFLOW</th><th>BRANCHES</th><th>STATUS</th><th>ACTION</th></tr></thead><tbody>{rows.map((hospital) => <tr key={hospital.id}><td><div className="table-hospital"><span className="hospital-logo"><Hospital size={19}/></span><div><strong>{hospital.name}</strong><small>{hospital.code}</small></div></div></td><td><small>{hospital.id}</small></td><td><Badge tone="blue">{hospital.flow}</Badge></td><td>{hospital.branches.length}</td><td><Badge tone={hospital.status === 'ACTIVE' ? 'green' : 'amber'}>{statusLabel(hospital.status)}</Badge></td><td><div className="quick-actions"><Btn variant="outline" onClick={() => open(hospital)}>Details <ArrowRight size={15}/></Btn><Btn variant="outline" onClick={() => { setRemoveError(null); setConfirmName(''); setRemoving(hospital); }}><Trash2 size={15}/> Hard Delete</Btn></div></td></tr>)}</tbody></table></div>{!loading && !rows.length && <Empty icon={Search} title="No hospitals found" description="Try another search or status filter."/>}<div className="table-foot">Showing {rows.length} of {hospitals.length} hospitals <span>Live API directory</span></div></Panel>{removing && <Modal title="Permanently delete hospital" danger onClose={() => setRemoving(null)} footer={<><Btn variant="outline" onClick={() => setRemoving(null)} disabled={deleting}>Cancel</Btn><Btn onClick={remove} disabled={deleting || confirmName !== removing.name}>{deleting ? 'Deleting…' : 'Permanently delete'}</Btn></>}><p><strong>{removing.name}</strong></p><p>Organization ID: <code>{removing.id}</code></p><p>This is permanent. Deletion is blocked when protected hospital records remain.</p><label>Type <strong>{removing.name}</strong> to confirm<input aria-label="Confirm hospital name" value={confirmName} onChange={(event) => setConfirmName(event.target.value)} disabled={deleting}/></label>{removeError && <p className="form-error" role="alert">{removeError}</p>}</Modal>}</>;
}
