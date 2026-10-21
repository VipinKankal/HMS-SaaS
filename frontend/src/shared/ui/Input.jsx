import { classNames as cn } from '../utils/utils';

export const Input = ({
  type = 'text',
  label,
  labelClassName,
  inputClassName,
  error,
  ...props
}) => {
  const labelClasses = 'block text-sm font-medium text-slate-900 mb-1';
  const inputInputClasses = 'block w-full rounded-md border border-slate-300 px-3 py-2 placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-brand-500 focus:border-transparent';
  const errorClasses = 'mt-2 text-sm text-red-600';

  return (
    <div className="space-y-1.5">
      {label && (
        <label className={cn(labelClasses, labelClassName)}>{label}</label>
      )}
      <input
        type={type}
        className={cn(inputInputClasses, inputClassName, error && 'border-red-500')}
        {...props}
      />
      {error && <p className={cn(errorClasses)}>{error}</p>}
    </div>
  );
};

Input.displayName = 'Input';