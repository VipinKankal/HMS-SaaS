CREATE UNIQUE INDEX uq_patient_gateway_reference ON patient_payment_transactions(transaction_reference)
    WHERE transaction_reference IS NOT NULL;
CREATE UNIQUE INDEX uq_patient_receipt_payment ON patient_receipts(patient_payment_id)
    WHERE patient_payment_id IS NOT NULL;
