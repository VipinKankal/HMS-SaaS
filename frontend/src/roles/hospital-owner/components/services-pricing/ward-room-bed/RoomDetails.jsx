import PricingRecordDetails from '../common/PricingRecordDetails';

export default function RoomDetails({ categoryLabel = 'Room configuration', ...props }) {
  return <PricingRecordDetails {...props} categoryLabel={categoryLabel} />;
}
