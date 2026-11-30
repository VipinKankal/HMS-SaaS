import PopupFilterMenu from '../../../../../components/common/PopupFilterMenu';

const FILTERS = ['All', 'Priced', 'Unpriced', 'Inactive'];

export default function PricingFilters({ value, onChange, counts }) {
  return (
    <PopupFilterMenu
      ariaLabel="Filter pricing records"
      className="owner-staff-filter-button"
      label="Price status"
      menuClassName="owner-staff-filter-menu"
      onChange={onChange}
      options={FILTERS.map((item) => ({
        value: item,
        label: item,
        count: counts[item],
      }))}
      value={value}
    />
  );
}
