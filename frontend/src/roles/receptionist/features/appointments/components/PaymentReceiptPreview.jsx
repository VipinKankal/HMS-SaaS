import './PaymentReceiptPreview.css';

import { useRef } from 'react';

export default function PaymentReceiptPreview({ receipt, pdfUrl, onDownload, onClose }) {
  const frame = useRef(null);

  return (
    <section className="payment-receipt-preview" aria-label="Payment receipt preview">
      <header className="payment-receipt-preview__toolbar">
        <div>
          <h3>{receipt.hospitalName || 'Payment receipt'}</h3>
          <span>{receipt.receiptNumber}</span>
        </div>
        <div className="payment-receipt-preview__actions">
          <button type="button" onClick={onDownload}>Download Payment Receipt</button>
          <button type="button" onClick={() => frame.current?.contentWindow?.print()}>
            Print Payment Receipt
          </button>
          <button type="button" onClick={onClose}>Close receipt</button>
        </div>
      </header>
      <iframe
        ref={frame}
        className="payment-receipt-preview__document"
        src={pdfUrl}
        title={`Payment receipt ${receipt.receiptNumber}`}
      />
    </section>
  );
}
