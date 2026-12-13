import './RefundReceiptPreview.css';

import { useRef } from 'react';

export default function RefundReceiptPreview({ receipt, pdfUrl, onDownload, onClose }) {
  const frame = useRef(null);

  return (
    <section className="refund-receipt-preview" aria-label="Refund receipt preview">
      <header className="refund-receipt-preview__toolbar">
        <div>
          <h3>{receipt.hospitalName || 'Refund receipt'}</h3>
          <span>{receipt.refundReceiptNumber}</span>
        </div>
        <div className="refund-receipt-preview__actions">
          <button type="button" onClick={onDownload}>Download Refund Receipt</button>
          <button type="button" onClick={() => frame.current?.contentWindow?.print()}>
            Print Refund Receipt
          </button>
          <button type="button" onClick={onClose}>Close receipt</button>
        </div>
      </header>
      <iframe
        ref={frame}
        className="refund-receipt-preview__document"
        src={pdfUrl}
        title={`Refund receipt ${receipt.refundReceiptNumber}`}
      />
    </section>
  );
}
