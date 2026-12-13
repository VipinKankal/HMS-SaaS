import { roleApiFetch } from '../../../../services/roleApiClient.js';

export async function fetchConsultationRefundReport({ page = 0, size = 100 } = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) });
  const response = await roleApiFetch(
    'HOSPITAL_OWNER',
    `/api/v1/patient-refunds/consultation-report?${params.toString()}`,
    { method: 'GET' }
  );
  const body = await response.json().catch(() => null);
  if (!response.ok || body?.success === false) {
    throw new Error(body?.message || body?.error?.message || `Refund report request failed (${response.status}).`);
  }
  return body?.data ?? body;
}
