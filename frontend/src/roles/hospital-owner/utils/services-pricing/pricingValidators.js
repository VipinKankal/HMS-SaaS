export const validatePrice = value => Number.isFinite(Number(value)) && Number(value) > 0
export const validatePricingRecord = record => ({ valid: Boolean(record?.name?.trim() && record?.code?.trim()), errors: [!record?.name?.trim() && 'Name is required', !record?.code?.trim() && 'Code is required'].filter(Boolean) })
