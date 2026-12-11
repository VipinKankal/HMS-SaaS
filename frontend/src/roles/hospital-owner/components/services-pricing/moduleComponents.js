import DoctorFeeForm from './doctor-fees/DoctorFeeForm';
import DoctorFeeTable from './doctor-fees/DoctorFeeTable';
import IpdPackageForm from './ipd-pricing/IpdPackageForm';
import WardRoomTable from './ward-room-bed/WardRoomTable';
import IpdPackageTable from './ipd-pricing/IpdPackageTable';
import DoctorFeeDetails from './doctor-fees/DoctorFeeDetails';
import WardRoomBedForm from './ward-room-bed/WardRoomBedForm';
import IpdPackageDetails from './ipd-pricing/IpdPackageDetails';
import WardRoomBedDetails from './ward-room-bed/WardRoomBedDetails';
import RadiologyPriceForm from './radiology-pricing/RadiologyPriceForm';
import RadiologyPriceTable from './radiology-pricing/RadiologyPriceTable';
import LaboratoryPriceForm from './laboratory-pricing/LaboratoryPriceForm';
import LaboratoryPriceTable from './laboratory-pricing/LaboratoryPriceTable';
import RadiologyPriceDetails from './radiology-pricing/RadiologyPriceDetails';
import LaboratoryPriceDetails from './laboratory-pricing/LaboratoryPriceDetails';

export const pricingComponentsByModule = {
  'Doctor fees': {
    Details: DoctorFeeDetails,
    Form: DoctorFeeForm,
    Table: DoctorFeeTable,
    recordLabel: 'DOCTOR',
  },
  'Laboratory pricing': {
    Details: LaboratoryPriceDetails,
    Form: LaboratoryPriceForm,
    Table: LaboratoryPriceTable,
    recordLabel: 'LABORATORY TEST',
  },
  'Radiology pricing': {
    Details: RadiologyPriceDetails,
    Form: RadiologyPriceForm,
    Table: RadiologyPriceTable,
    recordLabel: 'PROCEDURE',
  },
  'IPD pricing': {
    Details: IpdPackageDetails,
    Form: IpdPackageForm,
    Table: IpdPackageTable,
    recordLabel: 'PACKAGE',
  },
  'Ward / room / bed': {
    Details: WardRoomBedDetails,
    Form: WardRoomBedForm,
    Table: WardRoomTable,
    recordLabel: 'ROOM / BED',
  },
};
