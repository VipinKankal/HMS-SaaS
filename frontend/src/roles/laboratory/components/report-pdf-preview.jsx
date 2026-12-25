import '../styles/pdf-template.css';

import { Printer, ArrowLeft } from 'lucide-react';

import LabReportDocument from './LabReportDocument';

export function ReportPdfPreview() {
  const goBack = () => {
    if (window.history.length > 1) window.history.back();
    else window.location.assign('/');
  };
  return <main className="pdf-template-page">
      <div className="pdf-template-toolbar">
        <button className="button button-secondary" onClick={goBack}>
          <ArrowLeft size={15} /> Back to reports
        </button>
        <p>Print-ready report preview · Sample patient data</p>
        <button className="button button-primary" onClick={() => window.print()}>
          <Printer size={15} /> Save as PDF
        </button>
      </div>
      <LabReportDocument />
    </main>;
}