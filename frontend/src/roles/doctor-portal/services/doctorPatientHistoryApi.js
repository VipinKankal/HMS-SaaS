import { doctorPortalGet } from './doctorPortalGet.js';

async function getData(path, signal) {
  const response = await doctorPortalGet(path, { signal, cache: 'no-store' });
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    const error = new Error(
      body?.error?.message || body?.message || `Patient history request failed (${response.status}).`,
    );
    error.status = response.status;
    throw error;
  }
  return body?.data ?? body;
}

function listFrom(data) {
  if (Array.isArray(data)) return data;
  if (Array.isArray(data?.content)) return data.content;
  if (Array.isArray(data?.items)) return data.items;
  return [];
}

async function list(path, signal) {
  return listFrom(await getData(path, signal));
}

async function listAllPages(path, signal) {
  const [basePath, query = ''] = path.split('?');
  const params = new URLSearchParams(query);
  params.set('page', '0');
  params.set('size', '100');
  const firstPage = await getData(`${basePath}?${params.toString()}`, signal);
  if (Array.isArray(firstPage)) return firstPage;
  const firstRows = listFrom(firstPage);
  const pageCount = Number.isInteger(firstPage?.totalPages) && firstPage.totalPages > 0
    ? firstPage.totalPages
    : Math.max(1, Math.ceil(Number(firstPage?.totalElements || firstRows.length) / 100));
  const remainingPages = await Promise.all(Array.from({ length: pageCount - 1 }, (_, index) => {
    params.set('page', String(index + 1));
    return getData(`${basePath}?${params.toString()}`, signal);
  }));
  return [...firstRows, ...remainingPages.flatMap(listFrom)];
}

async function optionalReport(orderId, signal) {
  try {
    return await getData(`/api/v1/lab-reports/order/${encodeURIComponent(orderId)}`, signal);
  } catch (error) {
    if (error.status === 404) return null;
    throw error;
  }
}

export async function fetchDoctorPatientHistory(patientId, { signal } = {}) {
  if (!patientId) throw new Error('Patient ID is required to load visit history.');
  const patient = encodeURIComponent(patientId);
  const [visitRows, vitalRows] = await Promise.all([
    listAllPages(`/api/v1/opd-visits?patientId=${patient}`, signal),
    listAllPages(`/api/v1/patients/${patient}/vitals`, signal),
  ]);
  let labOrders = [];
  let labReportsError = '';
  try {
    labOrders = await listAllPages(`/api/v1/lab-orders?patientId=${patient}`, signal);
  } catch (error) {
    if (signal?.aborted) throw error;
    labReportsError = error.status === 403 ? 'permission' : 'unavailable';
  }
  const visitData = await Promise.all(visitRows.map(async (visit) => {
    const [consultations, prescriptions, appointment] = await Promise.all([
      list(`/api/v1/opd-visits/${visit.id}/consultations`, signal),
      list(`/api/v1/opd-visits/${visit.id}/prescriptions`, signal),
      visit.appointmentId
        ? getData(`/api/v1/appointments/${encodeURIComponent(visit.appointmentId)}`, signal)
        : Promise.resolve(null),
    ]);
    const reportResults = await Promise.all(labOrders
      .filter((order) => order.opdVisitId === visit.id)
      .map(async (order) => {
        try {
          const [report, results] = await Promise.all([
            optionalReport(order.id, signal),
            list(`/api/v1/lab-results/orders/${order.id}/results`, signal),
          ]);
          return { report: report || results.length > 0 ? { order, report, results } : null, error: '' };
        } catch (error) {
          if (signal?.aborted) throw error;
          return { report: null, error: error.status === 403 ? 'permission' : 'unavailable' };
        }
      }));
    const visitLabError = reportResults.find(({ error }) => error === 'permission')?.error
      || reportResults.find(({ error }) => error)?.error
      || '';
    if (visitLabError === 'permission' || (visitLabError && !labReportsError)) {
      labReportsError = visitLabError;
    }
    return {
      ...visit,
      doctorName: appointment?.doctorDisplayName || visit.doctorName,
      departmentName: appointment?.departmentName || visit.departmentName,
      appointmentType: appointment?.type || visit.appointmentType,
      appointmentTypeName: appointment?.appointmentTypeName || visit.appointmentTypeName,
      consultationType: appointment?.consultationType || visit.consultationType,
      consultation: consultations[0] || null,
      prescriptions,
      vitals: vitalRows.filter((vital) => vital.opdVisitId === visit.id),
      labOrders: labOrders.filter((order) => order.opdVisitId === visit.id),
      labReports: reportResults.map(({ report }) => report).filter(Boolean),
    };
  }));
  const visits = visitData.sort((first, second) =>
    new Date(second.completedAt || second.createdAt || 0)
      - new Date(first.completedAt || first.createdAt || 0));
  return { visits, labReportsError };
}
