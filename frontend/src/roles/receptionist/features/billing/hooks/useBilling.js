import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as billingService from '../services/billingService.js'

export const billingKeys = { invoices: ['billing-invoices'] }

export function useInvoices() {
  return useQuery({
    queryKey: billingKeys.invoices,
    queryFn: ({ signal }) => billingService.getInvoices({ signal }),
  })
}

export function useBillingActions() {
  const queryClient = useQueryClient()
  const refresh = () => queryClient.invalidateQueries({ queryKey: billingKeys.invoices })

  const recordPayment = useMutation({
    mutationFn: ({ billId, paymentData }) => billingService.recordPayment(billId, paymentData),
    onSuccess: refresh,
  })

  return { recordPayment }
}
