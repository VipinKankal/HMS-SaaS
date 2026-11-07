import './LabRadiology.css';

import { useMemo, useState } from 'react';
import { X, Eye, FlaskConical, Image as ImageIcon } from 'lucide-react';

import DigitalA4Viewer from '../../components/DigitalA4Viewer';
import { useDoctorPortal, doctorInvestigationCatalog } from '../../context/DoctorPortalContext';
import {
  Panel,
  PageFrame,
  SearchField,
  StatusBadge,
  PatientDetails,
} from '../../components/DoctorPortalPrimitives';

function ReportPage({ report, pageNumber = 1 }) {
  return (
    <article className="lab-report-paper">
      <header>
        <div>
          <h1>City Care Hospital</h1>
          <p>44 MG Road, Main Branch, New Delhi · Diagnostic Services</p>
        </div>
        <div>
          <strong>
            {report.department === 'Radiology' ? 'RADIOLOGY REPORT' : 'LABORATORY REPORT'}
          </strong>
          <span>{report.id}</span>
          <span>{report.date}</span>
        </div>
      </header>
      <div className="report-meta">
        <div>
          <small>Patient</small>
          <strong>Priya Sharma</strong>
        </div>
        <div>
          <small>Patient ID</small>
          <strong>UID-2025-0012</strong>
        </div>
        <div>
          <small>Ordering doctor</small>
          <strong>Dr. Rajesh Mehta</strong>
        </div>
        <div>
          <small>Page</small>
          <strong>{pageNumber}</strong>
        </div>
      </div>
      <section>
        <h2>{report.name}</h2>
        <div className="report-result">
          <p>
            <strong>Result:</strong> {report.result}
          </p>
          <p>
            <strong>Status:</strong> {report.status} · Released for clinician review
          </p>
          {report.department === 'Radiology' && (
            <p>
              <strong>Impression:</strong> No acute abnormality identified in this demo report.
            </p>
          )}
        </div>
      </section>
      {pageNumber > 1 && (
        <section>
          <h3>Clinical notes</h3>
          <p>
            Findings have been reviewed and shared with the treating doctor. This is local
            demonstration content and is not a clinical record.
          </p>
        </section>
      )}
      <footer>
        <span>Electronically generated demo report</span>
        <span>Verified by City Care Hospital Diagnostics</span>
      </footer>
    </article>
  );
}

function DemoImageViewer({ report, close }) {
  return (
    <div
      className="demo-image-overlay"
      role="dialog"
      aria-modal="true"
      aria-label="DICOM image viewer"
    >
      <div className="demo-image-toolbar">
        <strong>{report.name} · DICOM Image Viewer</strong>
        <button type="button" onClick={close}>
          <X size={15} /> Close
        </button>
      </div>
      <div className="demo-image-canvas">
        <div className="demo-image-placeholder">
          <ImageIcon size={46} />
          <strong>Demo DICOM image workspace</strong>
          <span>QC-passed and shared images are available for this released radiology study.</span>
          <small>{report.id} · Axial series · 12 images</small>
        </div>
      </div>
    </div>
  );
}

export default function LabRadiology() {
  const { labs, createInvestigationOrder } = useDoctorPortal();
  const [query, setQuery] = useState('');
  const [tab, setTab] = useState('All');
  const [patientOpen, setPatientOpen] = useState(false);
  const [viewer, setViewer] = useState(null);
  const [images, setImages] = useState(null);
  const [orderOpen, setOrderOpen] = useState(false);
  const [order, setOrder] = useState({ category: 'LABORATORY', testName: '', indication: '', priority: 'Routine', notes: '', orderInstanceId: '' });
  const [orderError, setOrderError] = useState('');
  const openOrder = () => { setOrder({ category: 'LABORATORY', testName: '', indication: '', priority: 'Routine', notes: '', orderInstanceId: crypto.randomUUID() }); setOrderError(''); setOrderOpen(true); };
  const submitOrder = async (event) => { event.preventDefault(); try { await createInvestigationOrder(order); setOrderOpen(false); setOrder({ category: 'LABORATORY', testName: '', indication: '', priority: 'Routine', notes: '', orderInstanceId: '' }); setOrderError(''); } catch (error) { setOrderError(error.message); } };
  const visible = useMemo(
    () =>
      labs.filter(
        (item) =>
          (tab === 'All' || item.department === tab) &&
          `${item.name} ${item.result}`.toLowerCase().includes(query.toLowerCase())
      ),
    [labs, query, tab]
  );
  const openReport = (item) => {
    if (item.status !== 'Completed') return;
    setViewer({ report: item, pages: [1, ...(item.department === 'Radiology' ? [2] : [])] });
  };
  return (
    <PageFrame
      icon={FlaskConical}
      title="Lab & Radiology"
      subtitle="Review released reports and diagnostic images for assigned patients"
      action={<button className="doctor-primary-button" onClick={openOrder}>+ Order new test</button>}
    >
      <div className="doctor-lab-patient">
        <div className="doctor-avatar-large">PS</div>
        <div>
          <strong>Priya Sharma</strong>
          <span>UID-2025-0012 · 28 years · Female</span>
        </div>
        <button onClick={() => setPatientOpen(true)}>View patient history</button>
      </div>
      <div className="doctor-lab-tabs">
        {['All', 'Pathology', 'Radiology'].map((item) => (
          <button key={item} className={tab === item ? 'active' : ''} onClick={() => setTab(item)}>
            {item}
          </button>
        ))}
      </div>
      <div className="doctor-lab-layout">
        <Panel kicker="Patient records" title="Recent reports">
          <div className="doctor-lab-toolbar">
            <SearchField
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder="Search tests or results"
            />
          </div>
          <div className="doctor-table-wrap">
            <table className="doctor-table">
              <thead>
                <tr>
                  <th>Date</th>
                  <th>Test</th>
                  <th>Department</th>
                  <th>Result</th>
                  <th>Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {visible.map((item, index) => (
                  <tr key={`${item.name}-${item.date}`}>
                    <td>
                      {item.date}
                      <small>10:30 AM</small>
                    </td>
                    <td>
                      <strong>{item.name}</strong>
                    </td>
                    <td>{item.department}</td>
                    <td>{item.result}</td>
                    <td>
                      <StatusBadge>{item.status}</StatusBadge>
                    </td>
                    <td>
                      <div className="report-actions">
                        <button
                          className="doctor-row-action"
                          disabled={item.status !== 'Completed'}
                          onClick={() =>
                            openReport({ ...item, id: `RPT-${String(index + 1).padStart(4, '0')}` })
                          }
                        >
                          <Eye size={13} /> View Report
                        </button>
                        {item.department === 'Radiology' && item.status === 'Completed' && (
                          <button
                            className="doctor-row-action"
                            onClick={() =>
                              setImages({
                                ...item,
                                id: `RAD-${String(index + 1).padStart(4, '0')}`,
                              })
                            }
                          >
                            <ImageIcon size={13} /> View Images
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Panel>
        <Panel kicker="Patient summary" title="Recent reports">
          <div className="doctor-report-summary">
            {labs.slice(0, 4).map((item) => (
              <p key={`${item.name}-summary`}>
                <span>
                  {item.name}
                  <small>{item.date}</small>
                </span>
                <StatusBadge>{item.status}</StatusBadge>
              </p>
            ))}
          </div>
        </Panel>
      </div>
      {patientOpen && (
        <div className="doctor-lab-drawer">
          <PatientDetails patientId="UID-2025-0012" onClose={() => setPatientOpen(false)} />
        </div>
      )}
      {viewer && (
        <DigitalA4Viewer
          open
          document={{ title: viewer.report.name, id: viewer.report.id }}
          pages={viewer.pages.map((page) => ({
            id: `${viewer.report.id}-${page}`,
            label: `Page ${page}`,
            content: <ReportPage report={viewer.report} pageNumber={page} />,
          }))}
          onClose={() => setViewer(null)}
        />
      )}
      {images && <DemoImageViewer report={images} close={() => setImages(null)} />}
      {orderOpen && <div className="doctor-modal-backdrop"><form className="doctor-order-modal" onSubmit={submitOrder}><div className="doctor-order-modal-header"><h2>Order new investigation</h2><button type="button" onClick={() => setOrderOpen(false)}>Close</button></div><label>Category<select value={order.category} onChange={(event) => setOrder((item) => ({ ...item, category: event.target.value, testName: '' }))}><option value="LABORATORY">Laboratory</option><option value="RADIOLOGY">Radiology</option></select></label><label>Test / service<select required value={order.testName} onChange={(event) => setOrder((item) => ({ ...item, testName: event.target.value }))}><option value="">Select a service</option>{doctorInvestigationCatalog.filter((item) => item.department === (order.category === 'LABORATORY' ? 'Pathology' : 'Radiology')).map((item) => <option key={item.name} value={item.name}>{item.name}</option>)}</select></label><label>Clinical indication<textarea required value={order.indication} onChange={(event) => setOrder((item) => ({ ...item, indication: event.target.value }))} /></label><label>Priority<select value={order.priority} onChange={(event) => setOrder((item) => ({ ...item, priority: event.target.value }))}><option>Routine</option><option>Urgent</option></select></label><label>Additional notes<textarea value={order.notes} onChange={(event) => setOrder((item) => ({ ...item, notes: event.target.value }))} /></label>{orderError && <p role="alert">{orderError}</p>}<button className="doctor-primary-button" type="submit">Submit order</button></form></div>}
    </PageFrame>
  );
}
