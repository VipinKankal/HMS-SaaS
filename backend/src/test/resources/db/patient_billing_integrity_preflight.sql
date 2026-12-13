-- Read-only preflight report. Run in a read-only PostgreSQL session before V165.
WITH anomalies AS (
    SELECT 'ORPHAN_PAYMENT_BILL' AS anomaly, p.id AS record_id,
           jsonb_build_object('patient_bill_id', p.patient_bill_id) AS details
    FROM patient_payments p
    LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
    WHERE p.patient_bill_id IS NOT NULL AND b.id IS NULL

    UNION ALL
    SELECT 'PAYMENT_PATIENT_MISMATCH', p.id,
           jsonb_build_object('patient_id', p.patient_id, 'bill_patient_id', b.patient_id)
    FROM patient_payments p
    JOIN patient_bills b ON b.id = p.patient_bill_id
    WHERE p.patient_id IS NOT NULL AND p.patient_id IS DISTINCT FROM b.patient_id

    UNION ALL
    SELECT 'ORPHAN_PAYMENT_TRANSACTION', t.id,
           jsonb_build_object('patient_payment_id', t.patient_payment_id)
    FROM patient_payment_transactions t
    LEFT JOIN patient_payments p ON p.id = t.patient_payment_id
    WHERE t.patient_payment_id IS NOT NULL AND p.id IS NULL

    UNION ALL
    SELECT 'ORPHAN_REFUND_PAYMENT', r.id,
           jsonb_build_object('patient_payment_id', r.patient_payment_id)
    FROM patient_refunds r
    LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
    WHERE r.patient_payment_id IS NOT NULL AND p.id IS NULL

    UNION ALL
    SELECT 'ORPHAN_RECEIPT_PAYMENT', r.id,
           jsonb_build_object('patient_payment_id', r.patient_payment_id)
    FROM patient_receipts r
    LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
    WHERE r.patient_payment_id IS NOT NULL AND p.id IS NULL

    UNION ALL
    SELECT 'UNSCOPABLE_ORIGINAL_RECEIPT', r.id,
           jsonb_build_object('patient_payment_id', r.patient_payment_id)
    FROM patient_receipts r
    LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
    LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
    WHERE p.id IS NULL OR b.id IS NULL
       OR b.organization_id IS NULL OR b.branch_id IS NULL

    UNION ALL
    SELECT 'ORIGINAL_RECEIPT_NUMBER_COLLISION', min(r.id::text)::uuid,
           jsonb_build_object('organization_id', b.organization_id,
                              'branch_id', b.branch_id,
                              'receipt_number', r.receipt_number,
                              'count', count(*))
    FROM patient_receipts r
    JOIN patient_payments p ON p.id = r.patient_payment_id
    JOIN patient_bills b ON b.id = p.patient_bill_id
    WHERE r.receipt_number IS NOT NULL
    GROUP BY b.organization_id, b.branch_id, r.receipt_number
    HAVING count(*) > 1

    UNION ALL
    SELECT 'DUPLICATE_APPOINTMENT_BILL', min(b.id::text)::uuid,
           jsonb_build_object('appointment_id', b.appointment_id, 'count', count(*))
    FROM patient_bills b
    WHERE b.appointment_id IS NOT NULL
    GROUP BY b.appointment_id
    HAVING count(*) > 1

    UNION ALL
    SELECT 'BILL_APPOINTMENT_SCOPE_MISMATCH', b.id,
           jsonb_build_object('appointment_id', b.appointment_id)
    FROM patient_bills b
    LEFT JOIN appointments a ON a.id = b.appointment_id
    WHERE b.appointment_id IS NOT NULL
      AND (a.id IS NULL
        OR b.organization_id IS NULL
        OR b.branch_id IS NULL
        OR b.patient_id IS NULL
        OR b.organization_id IS DISTINCT FROM a.organization_id
        OR b.branch_id IS DISTINCT FROM a.branch_id
        OR b.patient_id IS DISTINCT FROM a.patient_id)

    UNION ALL
    SELECT 'BILL_SCOPE_PARENT_MISSING', b.id,
           jsonb_build_object('organization_id', b.organization_id,
                              'branch_id', b.branch_id, 'patient_id', b.patient_id)
    FROM patient_bills b
    WHERE (b.organization_id IS NOT NULL AND NOT EXISTS (
               SELECT 1 FROM organizations o WHERE o.id = b.organization_id))
       OR (b.branch_id IS NOT NULL AND NOT EXISTS (
               SELECT 1 FROM branches br WHERE br.id = b.branch_id))
       OR (b.patient_id IS NOT NULL AND NOT EXISTS (
               SELECT 1 FROM patients p WHERE p.id = b.patient_id))
       OR (b.organization_id IS NOT NULL AND b.branch_id IS NOT NULL AND NOT EXISTS (
               SELECT 1 FROM branches br
               WHERE br.id = b.branch_id AND br.organization_id = b.organization_id))
       OR (b.organization_id IS NOT NULL AND b.patient_id IS NOT NULL AND NOT EXISTS (
               SELECT 1 FROM patients p
               WHERE p.id = b.patient_id AND p.organization_id = b.organization_id))

    UNION ALL
    SELECT 'ORPHAN_REFUND_RECEIPT_OR_SCOPE_MISMATCH', rr.id,
           jsonb_build_object('patient_refund_id', rr.patient_refund_id,
                              'organization_id', rr.organization_id,
                              'branch_id', rr.branch_id,
                              'bill_organization_id', b.organization_id,
                              'bill_branch_id', b.branch_id)
    FROM patient_refund_receipts rr
    LEFT JOIN patient_refunds r ON r.id = rr.patient_refund_id
    LEFT JOIN patient_payments p ON p.id = r.patient_payment_id
    LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
    WHERE r.id IS NULL OR p.id IS NULL OR b.id IS NULL
       OR rr.organization_id IS DISTINCT FROM b.organization_id
       OR rr.branch_id IS DISTINCT FROM b.branch_id

    UNION ALL
    SELECT 'MIXED_COLLECTION_SPANS_BILL_OR_CURRENCY', min(p.id::text)::uuid,
           jsonb_build_object('mixed_collection_id', p.mixed_collection_id,
                              'bill_count', count(DISTINCT p.patient_bill_id),
                              'currency_count', count(DISTINCT p.currency_code),
                              'organization_count', count(DISTINCT b.organization_id),
                              'branch_count', count(DISTINCT b.branch_id))
    FROM patient_payments p
    LEFT JOIN patient_bills b ON b.id = p.patient_bill_id
    WHERE p.mixed_collection_id IS NOT NULL
    GROUP BY p.mixed_collection_id
    HAVING count(DISTINCT p.patient_bill_id) > 1
        OR count(DISTINCT p.currency_code) > 1
        OR count(DISTINCT b.organization_id) > 1
        OR count(DISTINCT b.branch_id) > 1
        OR count(*) FILTER (WHERE p.patient_bill_id IS NULL) > 0

    UNION ALL
    SELECT 'REFUND_EXCEEDS_SUCCESSFUL_PAYMENT', p.id,
           jsonb_build_object('payment_amount', p.amount,
                              'committed_refund_amount', sum(r.amount))
    FROM patient_payments p
    JOIN patient_refunds r ON r.patient_payment_id = p.id
        AND r.status IN ('APPROVED', 'PROCESSED')
    GROUP BY p.id, p.amount, p.status
    HAVING p.status IS NULL OR p.status NOT IN ('SUCCESS', 'COMPLETED')
        OR p.amount IS NULL
        OR count(*) FILTER (WHERE r.amount IS NULL OR r.amount <= 0) > 0
        OR sum(r.amount) > p.amount
)
SELECT anomaly, record_id, details
FROM anomalies
ORDER BY anomaly, record_id;
