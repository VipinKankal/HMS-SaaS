export const createLaboratoryPrice = (values = {}) => ({
  id: values.id ?? null,
  name: String(values.name ?? '').trim(),
  code: String(values.code ?? '').trim(),
  price: values.price == null || values.price === '' ? null : Number(values.price),
  status: values.status ?? 'Unpriced',
  ...values,
})
