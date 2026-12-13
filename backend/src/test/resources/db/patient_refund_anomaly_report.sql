WITH refund_totals AS (
    SELECT patient_payment_id,
           sum(amount) FILTER (WHERE status IN ('APPROVED', 'PROCESSED')) AS committed_amount
    FROM patient_refunds
    GROUP BY patient_payment_id
),
payment_ids AS (
    SELECT id AS patient_payment_id FROM patient_payments
    UNION
    SELECT patient_payment_id FROM patient_payment_refund_balances
    UNION
    SELECT patient_payment_id FROM refund_totals
),
refund_receipt_counts AS (
    SELECT r.id AS refund_id,
           r.patient_payment_id,
           count(rr.id) AS receipt_count
    FROM patient_refunds r
    JOIN patient_bills b ON b.id = r.patient_bill_id
    LEFT JOIN patient_refund_receipts rr ON rr.patient_refund_id = r.id
    WHERE r.status = 'PROCESSED'
      AND b.appointment_id IS NOT NULL
    GROUP BY r.id, r.patient_payment_id
),
anomalies AS (
    SELECT 'APPROVED_MISSING_APPROVED_BY' AS anomaly,
           r.id AS refund_id,
           r.patient_payment_id,
           jsonb_build_object('status', r.status, 'approved_by', r.approved_by) AS details
    FROM patient_refunds r
    WHERE r.status = 'APPROVED' AND r.approved_by IS NULL

    UNION ALL
    SELECT 'APPROVED_MISSING_APPROVED_AT',
           r.id,
           r.patient_payment_id,
           jsonb_build_object('status', r.status, 'approved_at', r.approved_at)
    FROM patient_refunds r
    WHERE r.status = 'APPROVED' AND r.approved_at IS NULL

    UNION ALL
    SELECT 'CONSULTATION_PROCESSED_MISSING_EXECUTION_METHOD',
           r.id,
           r.patient_payment_id,
           jsonb_build_object('execution_method', r.execution_method)
    FROM patient_refunds r
    JOIN patient_bills b ON b.id = r.patient_bill_id
    WHERE r.status = 'PROCESSED'
      AND b.appointment_id IS NOT NULL
      AND (r.execution_method IS NULL
           OR r.execution_method NOT IN ('CASH', 'UPI', 'CARD', 'BANK_TRANSFER'))

    UNION ALL
    SELECT 'CONSULTATION_PROCESSED_MISSING_EXECUTED_AMOUNT',
           r.id,
           r.patient_payment_id,
           jsonb_build_object('executed_amount', r.executed_amount, 'refund_amount', r.amount)
    FROM patient_refunds r
    JOIN patient_bills b ON b.id = r.patient_bill_id
    WHERE r.status = 'PROCESSED'
      AND b.appointment_id IS NOT NULL
      AND (r.executed_amount IS NULL OR r.executed_amount IS DISTINCT FROM r.amount)

    UNION ALL
    SELECT 'CONSULTATION_PROCESSED_MISSING_PROCESSED_AT',
           r.id,
           r.patient_payment_id,
           jsonb_build_object('processed_at', r.processed_at)
    FROM patient_refunds r
    JOIN patient_bills b ON b.id = r.patient_bill_id
    WHERE r.status = 'PROCESSED'
      AND b.appointment_id IS NOT NULL
      AND r.processed_at IS NULL

    UNION ALL
    SELECT 'CONSULTATION_PROCESSED_MISSING_PROCESSED_BY',
           r.id,
           r.patient_payment_id,
           jsonb_build_object('processed_by', r.processed_by)
    FROM patient_refunds r
    JOIN patient_bills b ON b.id = r.patient_bill_id
    WHERE r.status = 'PROCESSED'
      AND b.appointment_id IS NOT NULL
      AND r.processed_by IS NULL

    UNION ALL
    SELECT 'REFUND_BALANCE_MISMATCH',
           NULL::uuid,
           ids.patient_payment_id,
           jsonb_build_object(
               'balance_amount', b.committed_amount,
               'refund_amount', coalesce(totals.committed_amount, 0))
    FROM payment_ids ids
    LEFT JOIN patient_payment_refund_balances b
        ON b.patient_payment_id = ids.patient_payment_id
    LEFT JOIN refund_totals totals
        ON totals.patient_payment_id = ids.patient_payment_id
    WHERE b.committed_amount IS DISTINCT FROM coalesce(totals.committed_amount, 0)

    UNION ALL
    SELECT CASE WHEN receipt_count = 0
                THEN 'PROCESSED_CONSULTATION_REFUND_RECEIPT_MISSING'
                ELSE 'PROCESSED_CONSULTATION_REFUND_RECEIPT_DUPLICATED'
           END,
           refund_id,
           patient_payment_id,
           jsonb_build_object('receipt_count', receipt_count)
    FROM refund_receipt_counts
    WHERE receipt_count <> 1
)
SELECT 'EXISTING_ROWS_ONLY' AS scope,
       anomaly,
       refund_id,
       patient_payment_id,
       details
FROM anomalies
ORDER BY anomaly, refund_id, patient_payment_id;
