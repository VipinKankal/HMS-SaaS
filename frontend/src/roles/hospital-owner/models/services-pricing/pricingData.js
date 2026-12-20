import { Users, Package, ScanLine, BedDouble, Settings2, UsersRound, Stethoscope, FlaskConical } from 'lucide-react'

const modules = [
  { key: 'Doctor monitoring', icon: Users, group: 'DOCTOR MANAGEMENT' },
  { key: 'Staff management', icon: UsersRound, group: 'STAFF MANAGEMENT' },
  { key: 'Doctor fees', icon: Stethoscope, group: 'SERVICES & PRICING' },
  { key: 'Laboratory pricing', icon: FlaskConical, group: 'SERVICES & PRICING' },
  { key: 'Radiology pricing', icon: ScanLine, group: 'SERVICES & PRICING' },
  { key: 'IPD pricing', icon: Package, group: 'SERVICES & PRICING' },
  { key: 'Ward / room / bed', icon: BedDouble, group: 'SERVICES & PRICING' },
  { key: 'Hospital settings', icon: Settings2, group: 'ACCOUNT' },
]

const recordsByModule = {
  'Doctor fees': [
    { name: 'Dr. Aanya Mehta', code: 'DOC-1042', category: 'Cardiology', price: 1200, status: 'Priced', version: 'V3', unit: 'Consultation', details: 'Follow-up ₹600 · 14 days' },
    { name: 'Dr. Rohan Kapoor', code: 'DOC-1088', category: 'Orthopedics', price: 1000, status: 'Priced', version: 'V2', unit: 'Consultation', details: 'Follow-up ₹500 · 10 days' },
    { name: 'Dr. Mira Shah', code: 'DOC-1121', category: 'Pediatrics', price: null, status: 'Unpriced', unit: 'Consultation', details: 'No current fee configured' },
    { name: 'Dr. Arjun Nair', code: 'DOC-1157', category: 'Neurology', price: 1500, status: 'Inactive', version: 'V1', unit: 'Consultation', details: 'Inactive doctor · historical price retained' },
    { name: 'Dr. Nisha Rao', code: 'DOC-1203', category: 'Dermatology', price: 900, status: 'Priced', version: 'V1', unit: 'Consultation', details: 'Follow-up ₹400 · 7 days' },
  ],
  'IPD pricing': [
    { name: 'General Ward Admission', code: 'IPD-001', category: 'General', price: 9000, status: 'Priced', version: 'V3', unit: 'Per admission', details: '3 days · active configuration' },
    { name: 'Private Room Admission', code: 'IPD-002', category: 'Private room', price: 16000, status: 'Priced', version: 'V2', unit: 'Per admission', details: '3 days · active configuration' },
    { name: 'ICU Admission', code: 'IPD-003', category: 'Critical care', price: 25000, status: 'Priced', version: 'V1', unit: 'Per admission', details: '2 days · active configuration' },
    { name: 'Maternity – C-section', code: 'IPD-005', category: 'Maternity', price: null, status: 'Unpriced', unit: 'Per admission', details: 'Active configuration · price required' },
    { name: 'Post-operative Care', code: 'IPD-006', category: 'Special care', price: null, status: 'Inactive', unit: 'Per admission', details: 'Inactive package · unavailable for pricing' },
  ],
  'Radiology pricing': [
    { name: 'Chest X-ray, 2 views', code: 'RAD-021', category: 'X-ray', price: 850, status: 'Priced', version: 'V2', unit: 'Per scan' },
    { name: 'CT Head without contrast', code: 'RAD-034', category: 'CT', price: 4200, status: 'Priced', version: 'V1', unit: 'Per scan' },
    { name: 'MRI Lumbar Spine', code: 'RAD-047', category: 'MRI', price: null, status: 'Unpriced', unit: 'Per scan' },
    { name: 'Ultrasound Abdomen', code: 'RAD-058', category: 'Ultrasound', price: 1800, status: 'Priced', version: 'V3', unit: 'Per scan' },
    { name: 'Mammography Bilateral', code: 'RAD-062', category: 'Mammography', price: null, status: 'Inactive', unit: 'Per scan' },
  ],
  'Laboratory pricing': [
    { name: 'Complete Blood Count', code: 'LAB-001', category: 'Hematology', price: 350, status: 'Priced', version: 'V2', unit: 'Per test' },
    { name: 'Blood Glucose – Fasting', code: 'LAB-014', category: 'Biochemistry', price: 150, status: 'Priced', version: 'V1', unit: 'Per test' },
    { name: 'Lipid Profile', code: 'LAB-026', category: 'Biochemistry', price: 650, status: 'Priced', version: 'V3', unit: 'Per test' },
    { name: 'Thyroid Profile', code: 'LAB-039', category: 'Endocrinology', price: null, status: 'Unpriced', unit: 'Per test' },
    { name: 'Urine Routine', code: 'LAB-052', category: 'Pathology', price: null, status: 'Inactive', unit: 'Per test' },
  ],
  'Ward / room / bed': [
    { name: 'General Ward · Room 102', code: 'WR-102', category: 'Room inclusive', price: 2500, status: 'Priced', version: 'V2', unit: 'Per day', details: '4 beds · 2 available' },
    { name: 'Private Room · Room 205', code: 'WR-205', category: 'Room + bed separate', price: 1000, status: 'Priced', version: 'V3', unit: 'Per day', details: '2 beds · bed charge ₹500 each' },
    { name: 'ICU · Room 301', code: 'WR-301', category: 'Room + bed separate', price: 3500, status: 'Priced', version: 'V1', unit: 'Per day', details: '2 beds · bed charge ₹1200 each' },
    { name: 'Maternity · Room 112', code: 'WR-112', category: 'Room inclusive', price: null, status: 'Unpriced', unit: 'Per day', details: '3 beds · pricing required' },
    { name: 'Post-operative · Room 008', code: 'WR-008', category: 'Room inclusive', price: null, status: 'Inactive', unit: 'Per day', details: 'Inactive room · not available for billing' },
  ],
}

const titles = {
  'Doctor fees': 'Doctor Consultation Fees',
  'IPD pricing': 'IPD Package Pricing',
  'Doctor monitoring': 'Doctor Management',
  'Staff management': 'Staff Management',
  'Ward / room / bed': 'Ward / Room / Bed Pricing',
  'Radiology pricing': 'Radiology Service Pricing',
  'Laboratory pricing': 'Laboratory Service Pricing',
  'Hospital settings': 'Hospital Settings',
}
const currency = (value) => value == null ? 'Not configured' : `₹${value.toLocaleString('en-IN')}`


export { titles, modules, currency, recordsByModule }
