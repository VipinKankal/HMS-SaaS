import { useState } from 'react';

import { findOrder, findPatient } from '../demo/laboratoryDemoData';
import { useLaboratoryDemo } from '../context/LaboratoryDemoContext';

export default function Samples() {
  const { state, canonicalViews = [], dispatch } = useLaboratoryDemo();
  const [q, setQ] = useState('');
  const [reject, setReject] = useState(null);
  const canonicalRows = canonicalViews.map((view) => ({
    id: view.canonicalSampleId,
    orderId: view.canonicalOrderId,
    patientId: view.canonicalPatientId,
    patientName: view.displayPatientName,
    test: view.displayOrderLabel,
    specimen: 'Synthetic specimen',
    status: view.lifecycleStatus,
    collectedAt: null,
    origin: 'CANONICAL',
  }));
  const rows = [
    ...state.samples.map((sample) => ({ ...sample, origin: 'LEGACY' })),
    ...canonicalRows,
  ].filter((s) => `${s.id} ${s.orderId} ${s.patientId} ${s.patientName || findPatient(s.patientId)?.name}`.toLowerCase().includes(q.toLowerCase()));
  const act = async (type, sample) => { await dispatch({ type, sampleId: sample.origin === 'CANONICAL' ? sample.id : sample.id }); };
  return (
    <div className="lab-page">
      <div className="lab-header">
        <div>
          <h1>Samples</h1>
          <p>Track collection, receipt and processing without barcode workflows.</p>
        </div>
      </div>
      <div className="lab-stats">
        {['Pending Collection', 'Collected', 'Received', 'Processing', 'Rejected'].map((label) => (
          <div className="lab-stat" key={label}>
            <small>{label}</small>
            <strong>{rows.filter((s) => s.status === label).length}</strong>
          </div>
        ))}
      </div>
      <div className="lab-toolbar">
        <input className="lab-input" placeholder="Search patient ID, sample ID or order ID" value={q} onChange={(e) => setQ(e.target.value)} />
      </div>
      <div className="lab-table-wrap">
        <table className="lab-table">
          <thead>
            <tr>
              <th>Sample</th>
              <th>Patient</th>
              <th>Test</th>
              <th>Specimen</th>
              <th>Collected</th>
              <th>Status</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((s) => {
              const p = findPatient(s.patientId);
              return (
                <tr key={`${s.origin}-${s.id}`}>
                  <td>
                    {s.id}
                    <br />
                    <small>{s.orderId}</small>
                  </td>
                  <td>
                    {s.patientName || p?.name}
                    <br />
                    <small>{s.patientId}</small>
                  </td>
                  <td>{s.test || findOrder(s.orderId)?.test}</td>
                  <td>{s.specimen}</td>
                  <td>{s.collectedAt || '—'}</td>
                  <td>
                    <span className={`lab-badge ${s.status.toLowerCase().split(' ')[0]}`}>{s.status}</span>
                  </td>
                  <td>
                    {s.status === 'Pending Collection' && (
                      <button className="lab-btn primary" onClick={() => act('collect', s)}>
                        Collect
                      </button>
                    )}
                    {s.origin === 'LEGACY' && s.status === 'Collected' && (
                      <button className="lab-btn" onClick={() => act('receive', s)}>
                        Receive
                      </button>
                    )}
                    {s.origin === 'LEGACY' && s.status === 'Received' && (
                      <button className="lab-btn primary" onClick={() => act('process', s)}>
                        Start processing
                      </button>
                    )}
                    {s.origin === 'LEGACY' && ['Collected', 'Received'].includes(s.status) && (
                      <button className="lab-btn danger" onClick={() => setReject(s)}>
                        Reject
                      </button>
                    )}
                    {s.origin === 'LEGACY' && s.status === 'Rejected' && (
                      <button className="lab-btn" onClick={() => act('recollect', s)}>
                        Recollect
                      </button>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
      {reject && (
        <div className="lab-drawer">
          <div className="lab-drawer-panel">
            <div className="lab-drawer-head">
              <h2>Reject sample</h2>
              <button className="lab-close" onClick={() => setReject(null)}>
                A-
              </button>
            </div>
            <p>Reason is required and the original sample remains unchanged.</p>
            <textarea className="lab-form-control" id="reject-reason" placeholder="e.g. haemolysed specimen" />
            <button className="lab-btn primary" style={{ marginTop: 14 }} onClick={() => {
              const reason = document.getElementById('reject-reason').value.trim();
              if (reason) { dispatch({ type: 'reject', sampleId: reject.id, reason }); setReject(null); }
            }}>
              Confirm rejection
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
