import { doctorPortalGet } from './doctorPortalGet.js';
import { roleApiFetch } from '../../../services/roleApiClient.js';

async function getPage(path, signal, label, requestOptions = {}) {
  const response = await doctorPortalGet(path, { ...requestOptions, signal });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const error = new Error(
      body?.error?.message || body?.message || `${label} request failed (${response.status}).`,
    );
    error.status = response.status;
    throw error;
  }
  const page = body?.data ?? body;
  if (!page || !Array.isArray(page.content)) {
    throw new Error(`${label} response was invalid.`);
  }
  return page;
}

function pageQuery({ page, size, query, department, scope }) {
  const params = new URLSearchParams({ page: String(page - 1), size: String(size) });
  if (query?.trim()) params.set('q', query.trim());
  if (department && department !== 'All') {
    params.set('department', department.toUpperCase());
  }
  if (scope) params.set('scope', scope);
  return params.toString();
}

export async function fetchDoctorProfile({ signal } = {}) {
  const response = await doctorPortalGet('/api/v1/me/profile', signal ? { signal } : {});
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.error?.message || body?.message || `Doctor profile request failed (${response.status}).`,
    );
  }
  return body?.data ?? body;
}

export async function fetchDoctorPatientsPage({ page = 1, size = 7, query, signal } = {}) {
  return getPage(
    `/api/v1/doctor/portal/patients?${pageQuery({ page, size, query })}`,
    signal,
    'Assigned patients',
  );
}

export async function fetchDoctorDiagnosticsPage({
  page = 1,
  size = 7,
  query,
  department,
  scope = 'MY_PATIENTS',
  signal,
} = {}) {
  const data = await getPage(
    `/api/v1/doctor/portal/diagnostics?${pageQuery({ page, size, query, department, scope })}`,
    signal,
    'Diagnostic records',
    { cache: 'no-store' },
  );
  return {
    ...data,
    content: data.content.map((item) => ({
      id: item.id,
      patientId: item.patientId || item.id,
      name: item.latestTest || 'Diagnostic report',
      latestTest: item.latestTest || 'Diagnostic report',
      department: item.department || '—',
      result: item.latestResult || 'No result details available.',
      status: item.status || 'Pending',
      recordCount: item.recordCount ?? 0,
      reportCount: item.reportCount ?? 0,
      reportId: item.reportId || null,
      orderId: item.orderId || null,
      orderingDoctorId: item.orderingDoctorId || null,
      crossDoctor: Boolean(item.crossDoctor),
      orderingDoctorName: item.orderingDoctorName
        || (item.crossDoctor ? 'Unknown/external' : ''),
      date: item.latestReportDate
        ? new Date(item.latestReportDate).toLocaleDateString('en-IN', {
            timeZone: 'Asia/Kolkata',
            day: '2-digit',
            month: 'short',
            year: 'numeric',
          })
        : '—',
      patient: {
        id: item.patientMrn || item.patientId || '—',
        name: item.patientName || item.patientMrn || 'Unknown patient',
        age: item.patientAge ?? '—',
        gender: item.patientGender || '—',
      },
    })),
  };
}

export async function recordDoctorDiagnosticView(item) {
  const response = await roleApiFetch('DOCTOR', '/api/v1/doctor/portal/diagnostics/view', {
    method: 'POST',
    body: JSON.stringify({
      patientId: item.patientId,
      reportId: item.reportId,
      orderId: item.orderId,
      department: item.department,
    }),
  });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(
      body?.error?.message || body?.message || `Diagnostic report access request failed (${response.status}).`,
    );
  }
}
