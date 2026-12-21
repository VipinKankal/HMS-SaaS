import PatientServiceBookingModal from './PatientServiceBookingModal';

export default function BookLaboratoryServiceModal(props) {
  return <PatientServiceBookingModal {...props} type="LAB" />;
}
