import '../styles/laboratory-report-preview.css';
import '../styles/pdf-template.css';

import { Save, Printer, FileDown, ArrowLeft } from 'lucide-react';

import LabReportDocument from './LabReportDocument';

export function LaboratoryReportPreview({
  data,
  backLabel,
  onBack,
  onSaveDraft
}) {
  const printableData = {
    sampleInfo: {
      regNo: data.accession,
      registeredAt: data.collected,
      collectedAt: data.collected,
      receivedAt: data.collected,
      reportedAt: 'Preview only · not released',
      labTechnician: 'Demo result-entry workflow',
      labTechnicianDegree: 'Simulation only',
      pathologist: 'Not assigned',
      pathologistDegree: 'Not verified',
      sampleType: data.sample
    },
    panels: [{
      department: data.department.toUpperCase(),
      panelName: data.test.toUpperCase(),
      parameters: data.results.map(result => ({
        name: result.name,
        value: result.value || '—',
        unit: result.unit,
        refRange: result.range,
        flag: result.flag === 'High' ? 'H' : result.flag === 'Low' ? 'L' : result.flag === 'Critical' ? 'H' : '',
        method: result.method
      }))
    }],
    interpretations: [],
    notes: [data.status === 'Draft' ? 'DRAFT — NOT VERIFIED OR RELEASED' : `Status: ${data.status}`, data.comments].filter(Boolean),
    remarks: data.version ? [`Amendment version: ${data.version}`] : []
  };
  return <main className="laboratory-preview-page">
    <div className="laboratory-preview-toolbar">
      <button className="button button-secondary" onClick={onBack}><ArrowLeft size={15} />{backLabel}</button>
      <div className="laboratory-preview-title"><strong>Laboratory report preview</strong><span>{data.accession} · {data.status}</span></div>
      <div className="laboratory-preview-actions">
        {onSaveDraft && <button className="button button-secondary" onClick={onSaveDraft}><Save size={15} />Save Draft</button>}
        <button className="button button-secondary" onClick={() => window.print()}><Printer size={15} />Print</button>
        <button className="button button-primary" onClick={() => window.print()}><FileDown size={15} />PDF</button>
      </div>
    </div>
    <div className="laboratory-preview-status" role="status">Preview only · this action does not verify or release the report.{data.warnings?.map(warning => <span className="laboratory-preview-warning" key={warning}>{warning}</span>)}</div>
    <LabReportDocument hospital={{
      name: 'ClarityLab Diagnostics',
      tagline: 'Central Laboratory · 24-hour diagnostic services',
      phone: '+91 12345 67890',
      email: 'central@claritylab.demo',
      website: 'claritylab.demo',
      registrationNumber: 'DEMO-LAB-1042',
      workTimings: 'Monday to Sunday, 24-hour laboratory service',
      logo: ''
    }} doctor={{
      name: data.referredBy || 'Dr. K. Rao'
    }} patient={{
      name: data.patient,
      uhid: data.accession,
      ageGender: data.ageSex,
      visitDate: data.collected
    }} reportData={printableData} />
  </main>;
}