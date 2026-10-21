import { classNames as cn } from '../utils/utils';

export const Select = ({
  label,
  options,
  value,
  onChange,
  error,
  ...props
}) => {
  const labelClasses = 'block text-sm font-medium text-slate-900 mb-1';
  const selectClasses = 'block w-full rounded-md border border-slate-300 px-3 py-2 placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-transparent';
  const errorClasses = 'mt-2 text-sm text-red-600';

  return (
    <div className="space-y-1.5">
      {label && (
        <label className={cn(labelClasses)}>{label}</label>
      )}
      <select
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className={cn(selectClasses, error && 'border-red-500')}
        {...props}
      >
        <option value="" disabled>Select...</option>
        {options.map((option) => (
          <option key={option.value || option.label} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      {error && <p className="text-sm text-red-600">{error}</p>}
    </div>
  );
};

Select.displayName = 'Select';