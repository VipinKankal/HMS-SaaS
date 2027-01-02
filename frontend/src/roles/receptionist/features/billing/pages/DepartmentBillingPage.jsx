import '../styles/BillingPayments.css';

import { useMemo, useState, useEffect, useCallback } from 'react';
import { X, Eye, Clock3, Printer, ScanLine, CheckCircle2, FlaskConical, ClipboardList } from 'lucide-react';

import { fetchBillingRecords } from '../services/billingApi';
import { fetchPatientDirectory } from '../../patients/services/patientApi';
import PatientServiceBookingModal from '../components/PatientServiceBookingModal';
import LabWorkflowTimeline from '../../../../../components/laboratory/LabWorkflowTimeline';
import { getSessionManager, hasSessionPermission } from '../../../../../services/sessionManager';

const DEPARTMENT_BILLING_PAGE_SIZE = 10;

const money = (value) =>
  new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(Number(value) || 0);

function billPaymentStatus(record) {
  if (String(record.status || '').toUpperCase() === 'CANCELLED') return 'CANCELLED';
  const paid = Number(record.paidAmount) || 0;
  const due = Number.isFinite(Number(record.outstandingAmount))
    ? Number(record.outstandingAmount)
    : Math.max(0, (Number(record.grandTotal) || 0) - paid);
  return due <= 0 ? 'PAID' : paid > 0 ? 'PARTIAL' : 'DUE';
}

function patientName(patient) {
  return (
    [patient?.firstName, patient?.middleName, patient?.lastName].filter(Boolean).join(' ') ||
    'Name unavailable'
  );
}

export default function DepartmentBillingPage({ type, onToast }) {
  const isLab = type === 'LABORATORY';
  const canViewLabReports = hasSessionPermission('RECEPTIONIST', 'LAB_RESULT_VIEW');
  const canViewRadiologyStudies = hasSessionPermission('RECEPTIONIST', 'PACS_VIEW');
  const canViewRadiologyReports = hasSessionPermission('RECEPTIONIST', 'RADIOLOGY_REPORT_VIEW');
  const canPrintLabReports = isLab && hasSessionPermission('RECEPTIONIST', 'LAB_REPORT_PRINT');
  const canViewReports = isLab
    ? canViewLabReports
    : canViewRadiologyStudies && canViewRadiologyReports;
  const [records, setRecords] = useState([]);
  const [patientNames, setPatientNames] = useState(new Map());
  const [bookingIds, setBookingIds] = useState(new Map());
  const [bookingRecords, setBookingRecords] = useState(new Map());
  const [reportStatuses, setReportStatuses] = useState(new Map());
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [bookingOpen, setBookingOpen] = useState(false);
  const [viewError, setViewError] = useState('');

  const loadRecords = useCallback(async (signal) => {
    setLoading(true);
    setError('');
    setPage(0);
    try {
      const billingRecords = await fetchBillingRecords({ signal });
      if (signal?.aborted) return;
      setRecords(billingRecords);

      const patientIds = [
        ...new Set(
          billingRecords
            .filter((record) => String(record.department || '').toUpperCase() === type)
            .map((record) => record.patientId)
            .filter(Boolean)
        ),
      ];

      const names = new Map();
      try {
        const result = await fetchPatientDirectory({ page: 0, size: 100, signal });
        (result?.content ?? []).forEach((patient) => {
          if (patientIds.includes(patient.id)) names.set(patient.id, patientName(patient));
        });
      } catch {
        if (signal?.aborted) return;
        patientIds.forEach((patientId) => names.set(patientId, 'Name unavailable'));
      }
      if (signal?.aborted) return;
      const bookingMap = new Map();
      const bookingRecordMap = new Map();
      const endpoint = isLab ? '/api/v1/lab-orders' : '/api/v1/radiology/orders';
      const orderResponse = await getSessionManager('RECEPTIONIST').apiFetch(
        endpoint + '?page=0&size=100',
        { signal }
      );
      if (signal?.aborted) return;
      const orderBody = await orderResponse.json().catch(() => null);
      if (orderResponse.ok && orderBody?.success !== false) {
        const orderData = orderBody?.data ?? orderBody;
        const orders = Array.isArray(orderData) ? orderData : orderData?.content;
        if (Array.isArray(orders)) {
          orders.forEach((order) => {
            if (order.patientBillId) {
              bookingMap.set(
                order.patientBillId,
                isLab ? order.tokenNumber || order.orderNumber : order.accessionNumber
              );
              bookingRecordMap.set(order.patientBillId, order);
            }
          });
        }
      }
      const statuses = new Map();
      if (isLab) {
        bookingRecordMap.forEach((booking, billId) => {
          statuses.set(billId, booking.workflowStatus || booking.status || 'BOOKED');
        });
      } else if (!canViewReports) {
        bookingRecordMap.forEach((_, billId) => statuses.set(billId, 'Unavailable'));
      }
      await Promise.all(
        (!isLab && canViewReports ? [...bookingRecordMap.entries()] : []).map(async ([billId, booking]) => {
          try {
            const sessionManager = getSessionManager('RECEPTIONIST');
            const studiesResponse = await sessionManager.apiFetch(
              `/api/v1/radiology/studies?orderId=${encodeURIComponent(booking.id)}&page=0&size=100`,
              { signal }
            );
            const studiesBody = await studiesResponse.json().catch(() => null);
            const studyData = studiesBody?.data ?? studiesBody;
            const study = (Array.isArray(studyData) ? studyData : studyData?.content)?.[0];
            if (!studiesResponse.ok || !study?.id) {
              statuses.set(billId, 'Pending');
              return;
            }

            const reportResponse = await sessionManager.apiFetch(
              `/api/v1/radiology/studies/${encodeURIComponent(study.id)}/report`,
              { signal }
            );
            const reportBody = await reportResponse.json().catch(() => null);
            const report = reportBody?.data ?? reportBody;
            statuses.set(billId, reportResponse.ok && report?.status ? report.status : 'Pending');
          } catch (failure) {
            if (signal?.aborted) throw failure;
            statuses.set(billId, 'Pending');
          }
        })
      );

      if (signal?.aborted) return;
      setBookingIds(bookingMap);
      setBookingRecords(bookingRecordMap);
      setReportStatuses(statuses);
      setPatientNames(names);
    } catch (failure) {
      if (!signal?.aborted)
        setError(failure instanceof Error ? failure.message : 'Billing records could not be loaded.');
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  }, [canViewReports, isLab, type]);

  useEffect(() => {
    const controller = new AbortController();
    loadRecords(controller.signal);
    return () => controller.abort();
  }, [loadRecords]);

  const filteredRecords = useMemo(() => {
    const term = search.trim().toLowerCase();
    return records
      .filter((record) => String(record.department || '').toUpperCase() === type)
      .filter((record) => {
        if (!term) return true;
        const name = patientNames.get(record.patientId) || '';
        const bookingId = bookingIds.get(record.id) || '';
        return [bookingId, name].some((value) =>
          String(value || '')
            .toLowerCase()
            .includes(term)
        );
      });
  }, [records, patientNames, bookingIds, search, type]);
  const pageCount = Math.max(1, Math.ceil(filteredRecords.length / DEPARTMENT_BILLING_PAGE_SIZE));
  const currentPage = Math.min(page, pageCount - 1);
  const visibleRecords = filteredRecords.slice(
    currentPage * DEPARTMENT_BILLING_PAGE_SIZE,
    (currentPage + 1) * DEPARTMENT_BILLING_PAGE_SIZE
  );
  useEffect(() => {
    if (page !== currentPage) setPage(currentPage);
  }, [page, currentPage]);

  async function openReport(record) {
    setViewError('');
    const booking = bookingRecords.get(record.id);
    if (!booking?.id) {
      setViewError('This booking has no report or image yet.');
      return;
    }

    try {
      const sessionManager = getSessionManager('RECEPTIONIST');
      let report = null;

      if (isLab) {
        if (!canViewLabReports) {
          setViewError('Lab report viewing is not available for your role.');
          return;
        }
        const response = await sessionManager.apiFetch(
          `/api/v1/lab-reports/order/${encodeURIComponent(booking.id)}`
        );
        const body = await response.json().catch(() => null);
        if (!response.ok || body?.success === false) {
          throw new Error(
            body?.message || body?.error?.message || 'Lab report is not available yet.'
          );
        }
        report = body?.data ?? body;
      } else {
        if (!canViewRadiologyStudies || !canViewRadiologyReports) {
          setViewError('Radiology report viewing is not available for your role.');
          return;
        }
        const studiesResponse = await sessionManager.apiFetch(
          `/api/v1/radiology/studies?orderId=${encodeURIComponent(booking.id)}&page=0&size=100`
        );
        const studiesBody = await studiesResponse.json().catch(() => null);
        if (!studiesResponse.ok || studiesBody?.success === false) {
          throw new Error(
            studiesBody?.message ||
              studiesBody?.error?.message ||
              'Radiology study is not available yet.'
          );
        }
        const studyData = studiesBody?.data ?? studiesBody;
        const study = (Array.isArray(studyData) ? studyData : studyData?.content)?.[0];
        if (!study?.id) throw new Error('Radiology image or study is not available yet.');

        const reportResponse = await sessionManager.apiFetch(
          `/api/v1/radiology/studies/${encodeURIComponent(study.id)}/report`
        );
        const reportBody = await reportResponse.json().catch(() => null);
        if (!reportResponse.ok || reportBody?.success === false) {
          throw new Error(
            reportBody?.message ||
              reportBody?.error?.message ||
              'Radiology report is not available yet.'
          );
        }
        report = reportBody?.data ?? reportBody;
      }

      if (!report?.documentId)
        throw new Error('Report generated, but the document view is not available yet.');
      const downloadResponse = await sessionManager.apiFetch(
        `/api/v1/documents/${encodeURIComponent(report.documentId)}/download`
      );
      const downloadBody = await downloadResponse.json().catch(() => null);
      if (!downloadResponse.ok || downloadBody?.success === false) {
        throw new Error(
          downloadBody?.message ||
            downloadBody?.error?.message ||
            'Document view could not be opened.'
        );
      }
      const download = downloadBody?.data ?? downloadBody;
      if (!download?.downloadUrl) throw new Error('Document view URL is unavailable.');
      window.open(download.downloadUrl, '_blank', 'noopener,noreferrer');
    } catch (failure) {
      setViewError(
        failure instanceof Error ? failure.message : 'Report or image could not be opened.'
      );
    }
  }

  async function printLabReport(record) {
    setViewError('');
    const booking = bookingRecords.get(record.id);
    if (!booking?.id) {
      setViewError('This booking has no laboratory order linked to it.');
      return;
    }
    if (!['FINALIZED', 'AMENDED'].includes(
      String(booking.workflowStatus || '').toUpperCase()
    )) {
      setViewError('The lab report is pending finalization and cannot be printed yet.');
      return;
    }

    try {
      const sessionManager = getSessionManager('RECEPTIONIST');
      const response = await sessionManager.apiFetch(
        `/api/v1/lab-reports/order/${encodeURIComponent(booking.id)}/print`
      );
      const body = await response.json().catch(() => null);
      if (!response.ok || body?.success === false) {
        throw new Error(
          body?.message || body?.error?.message || 'The finalized lab report could not be opened.'
        );
      }
      const download = body?.data ?? body;
      if (!download?.downloadUrl) throw new Error('The finalized report document is unavailable.');
      window.open(download.downloadUrl, '_blank', 'noopener,noreferrer');
    } catch (failure) {
      setViewError(
        failure instanceof Error ? failure.message : 'The finalized lab report could not be opened.'
      );
    }
  }

  const departmentLabel = isLab ? 'Lab' : 'Radiology';
  const totalBookings = filteredRecords.length;
  const pendingReports = filteredRecords.filter((record) => {
    const status = String(reportStatuses.get(record.id) || 'Pending').toUpperCase();
    return (
      status === 'PENDING' ||
      status === 'GENERATED' ||
      status === 'IN_PROGRESS' ||
      status === 'REQUESTED' ||
      status === 'BOOKED' ||
      status === 'SAMPLE_COLLECTED' ||
      status === 'RESULT_ENTERED' ||
      status === 'VERIFIED'
    );
  }).length;
  const finalizedReports = filteredRecords.filter((record) => {
    const status = String(reportStatuses.get(record.id) || '').toUpperCase();
    return (
      status === 'FINALIZED' || status === 'FINAL' || status === 'AMENDED' || status === 'RELEASED'
    );
  }).length;
  const today = new Date().toDateString();
  const todayBookings = filteredRecords.filter((record) =>
    record.issuedAt ? new Date(record.issuedAt).toDateString() === today : false
  ).length;

  const Icon = isLab ? FlaskConical : ScanLine;

  return (
    <section className="billing-page" aria-labelledby="department-billing-title">
      <header className="billing-page-heading">
        <div>
          <div className="billing-eyebrow">
            <i aria-hidden="true" /> FINANCE OPERATIONS
          </div>
          <h1 id="department-billing-title">{isLab ? 'Lab services' : 'Radiology services'}</h1>
          <p>
            {isLab
              ? 'Manage laboratory invoices and bookings.'
              : 'Manage radiology invoices and bookings.'}
          </p>
        </div>
        <button type="button" className="billing-group-pill" onClick={() => setBookingOpen(true)}>
          <Icon aria-hidden="true" />
          Book {isLab ? 'laboratory test' : 'radiology procedure'}
        </button>
      </header>

      <section className="department-metrics" aria-label={`${departmentLabel} overview`}>
        <article className="department-metric-card">
          <div className="department-metric-top">
            <span>Total bookings</span>
            <span className="department-metric-icon department-icon-teal">
              <ClipboardList size={16} />
            </span>
          </div>
          <strong>{totalBookings}</strong>
          <p>{departmentLabel} bookings</p>
        </article>
        <article className="department-metric-card">
          <div className="department-metric-top">
            <span>Pending reports</span>
            <span className="department-metric-icon department-icon-amber">
              <Clock3 size={16} />
            </span>
          </div>
          <strong>{pendingReports}</strong>
          <p>Awaiting report progress</p>
        </article>
        <article className="department-metric-card">
          <div className="department-metric-top">
            <span>Reports ready</span>
            <span className="department-metric-icon department-icon-blue">
              <CheckCircle2 size={16} />
            </span>
          </div>
          <strong>{finalizedReports}</strong>
          <p>Finalized or released</p>
        </article>
        <article className="department-metric-card">
          <div className="department-metric-top">
            <span>Today’s bookings</span>
            <span className="department-metric-icon department-icon-rose">
              <Icon size={16} />
            </span>
          </div>
          <strong>{todayBookings}</strong>
          <p>Issued today</p>
        </article>
      </section>

      <section
        className="billing-records-card billing-directory-section"
        aria-label={`${isLab ? 'Laboratory' : 'Radiology'} invoices`}
      >
        <header className="billing-card-heading billing-records-heading">
          <div>
            <h2>{isLab ? 'Laboratory invoices' : 'Radiology invoices'}</h2>
            <p>
              {filteredRecords.length} {filteredRecords.length === 1 ? 'invoice' : 'invoices'}
            </p>
          </div>
        </header>

        <div className="billing-directory-toolbar">
          <div className="billing-table-search">
            <input
              type="search"
              value={search}
              onChange={(event) => {
                setSearch(event.target.value);
                setPage(0);
              }}
              placeholder="Search patient or booking ID"
              aria-label="Search department booking"
            />
          </div>
        </div>

        {viewError && (
          <p className="billing-error" role="alert">
            {viewError}
            <button
              type="button"
              className="billing-icon-action"
              onClick={() => setViewError('')}
              aria-label="Close view error"
              title="Close"
            >
              <X aria-hidden="true" />
            </button>
          </p>
        )}

        {loading ? (
          <p className="billing-state" role="status">
            Loading invoices…
          </p>
        ) : error ? (
          <p className="billing-error" role="alert">
            {error}
          </p>
        ) : (
          <>
            <div className="billing-table-wrap">
              <table className="billing-records-table">
                <thead>
                  <tr>
                    <th>{isLab ? 'TOKEN' : 'BOOKING ID'}</th>
                    <th>PATIENT</th>
                    <th>DEPARTMENT</th>
                    <th>DATE</th>
                    <th>AMOUNT</th>
                    <th>PAYMENT</th>
                    <th>{isLab ? 'LAB WORKFLOW' : 'REPORT STATUS'}</th>
                    {(canViewReports || canPrintLabReports) && <th><span className="billing-sr-only">Actions</span></th>}
                  </tr>
                </thead>
                <tbody>
                  {visibleRecords.map((record) => {
                    const reportStatus = reportStatuses.get(record.id) || 'Pending';
                    const paymentStatus = billPaymentStatus(record);
                    const booking = bookingRecords.get(record.id);
                    return (
                      <tr key={record.id}>
                        <td>
                          <strong className="billing-bill-id">
                            {bookingIds.get(record.id) || '—'}
                          </strong>
                        </td>
                        <td>{patientNames.get(record.patientId) || 'Name unavailable'}</td>
                        <td>{isLab ? 'Laboratory' : 'Radiology'}</td>
                        <td>{record.issuedAt ? new Date(record.issuedAt).toLocaleString() : '—'}</td>
                        <td>
                          <strong>{money(record.grandTotal)}</strong>
                        </td>
                        <td>{paymentStatus}</td>
                        <td>
                          {isLab ? (
                            <LabWorkflowTimeline status={booking?.workflowStatus || booking?.status} />
                          ) : (
                            <span className="billing-status">
                              <i aria-hidden="true" />
                              {reportStatus}
                            </span>
                          )}
                        </td>
                        {(canViewReports || canPrintLabReports) && (
                          <td>
                            {canViewReports && (
                              <button
                                type="button"
                                className="billing-icon-action"
                                onClick={() => openReport(record)}
                                aria-label={`View report or image for ${bookingIds.get(record.id) || record.billNumber || 'booking'}`}
                                title="View report or image"
                              >
                                <Eye aria-hidden="true" />
                              </button>
                            )}
                            {canPrintLabReports && (
                              <button
                                type="button"
                                className="billing-icon-action"
                                onClick={() => printLabReport(record)}
                                aria-label={`Print finalized lab report for ${bookingIds.get(record.id) || record.billNumber || 'booking'}`}
                                title="Print finalized lab report"
                              >
                                <Printer aria-hidden="true" />
                              </button>
                            )}
                          </td>
                        )}
                      </tr>
                    );
                  })}
                  {!filteredRecords.length && (
                    <tr>
                      <td colSpan={7 + (canViewReports || canPrintLabReports ? 1 : 0)} className="billing-empty-cell">
                        No {isLab ? 'laboratory' : 'radiology'} invoices found.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
            {filteredRecords.length > 0 && (
              <div className="department-pagination">
                <p>
                  Showing {currentPage * DEPARTMENT_BILLING_PAGE_SIZE + 1}–
                  {Math.min((currentPage + 1) * DEPARTMENT_BILLING_PAGE_SIZE, filteredRecords.length)} of {filteredRecords.length} invoices
                </p>
                <nav aria-label={`${departmentLabel} invoices pagination`}>
                  <button
                    type="button"
                    aria-label="Previous page"
                    disabled={currentPage === 0}
                    onClick={() => setPage(currentPage - 1)}
                  >
                    Previous
                  </button>
                  <span aria-live="polite">Page {currentPage + 1} of {pageCount}</span>
                  <button
                    type="button"
                    aria-label="Next page"
                    disabled={currentPage + 1 >= pageCount}
                    onClick={() => setPage(currentPage + 1)}
                  >
                    Next
                  </button>
                </nav>
              </div>
            )}
          </>
        )}
      </section>

      <PatientServiceBookingModal
        open={bookingOpen}
        type={isLab ? 'LAB' : 'RADIOLOGY'}
        onClose={() => setBookingOpen(false)}
        onBooked={async () => {
          await loadRecords();
          onToast?.(`${isLab ? 'Laboratory' : 'Radiology'} booking completed.`);
        }}
        onToast={onToast}
      />
    </section>
  );
}
