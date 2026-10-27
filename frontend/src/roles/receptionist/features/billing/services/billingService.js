import { apiClient, unwrapApiResponse, assertApiConfiguration } from '../../../services/apiClient.js'

export async function getInvoices({ signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.get('/patient-bills', { params: { page: 0, size: 50 }, signal })
  const page = unwrapApiResponse(response)
  return (page.content || []).map((bill) => ({
    id: String(bill.id),
    patientId: String(bill.patientId),
    patientName: '',
    patientMrn: '',
    department: '',
    invoiceDate: '',
    amount: Number(bill.amount || 0),
    paidAmount: 0,
    status: 'Unpaid',
  }))
}

export async function recordPayment(billId, paymentData, { signal } = {}) {
  assertApiConfiguration()
  const response = await apiClient.post(`/patient-bills/${encodeURIComponent(billId)}/payments`, paymentData, { signal })
  return unwrapApiResponse(response)
}
