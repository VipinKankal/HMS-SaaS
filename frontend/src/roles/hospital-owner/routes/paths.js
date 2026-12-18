export const HOSPITAL_OWNER_BASE_PATH = '/hospital-owner';

export const HOSPITAL_OWNER_ROUTE_PATHS = Object.freeze({
  doctorManagement: 'doctor-management',
  staffManagement: 'staff-management',
  refundHistory: 'refund-history',
  doctorFees: 'services-pricing/doctor-fees',
  laboratoryPricing: 'services-pricing/laboratory-pricing',
  radiologyPricing: 'services-pricing/radiology-pricing',
  ipdPricing: 'services-pricing/ipd-pricing',
  wardRoomBedPricing: 'services-pricing/ward-room-bed',
  hospitalSettings: 'hospital-settings',
});

export const HOSPITAL_OWNER_MODULE_PATHS = Object.freeze({
  'Doctor monitoring': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.doctorManagement}`,
  'Staff management': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.staffManagement}`,
  'Doctor fees': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.doctorFees}`,
  'Laboratory pricing': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.laboratoryPricing}`,
  'Radiology pricing': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.radiologyPricing}`,
  'IPD pricing': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.ipdPricing}`,
  'Ward / room / bed': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.wardRoomBedPricing}`,
  'Hospital settings': `${HOSPITAL_OWNER_BASE_PATH}/${HOSPITAL_OWNER_ROUTE_PATHS.hospitalSettings}`,
});
