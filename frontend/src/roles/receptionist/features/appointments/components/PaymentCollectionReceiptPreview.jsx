import './PaymentReceiptPreview.css';

import { useRef } from 'react';

export default function PaymentCollectionReceiptPreview({ receipt, pdfUrl, onDownload, onClose }) {
  const frame = useRef(null);

  return (
    <section className="payment-receipt-preview" aria-label="Mixed payment collection receipt preview">
      <header className="payment-receipt-preview__toolbar">
        <div>
          <h3>{receipt.hospitalName || 'Mixed payment collection receipt'}</h3>
          <span>Collection ID: {receipt.collectionId}</span>
        </div>
        <div className="payment-receipt-preview__actions">
          <button type="button" onClick={onDownload}>Download Collection Receipt</button>
          <button type="button" onClick={() => frame.current?.contentWindow?.print()}>
            Print Collection Receipt
          </button>
          <button type="button" onClick={onClose}>Close receipt</button>
        </div>
      </header>
      <iframe
        ref={frame}
        className="payment-receipt-preview__document"
        src={pdfUrl}
        title={`Mixed payment collection receipt ${receipt.collectionId}`}
      />
    </section>
  );
}
