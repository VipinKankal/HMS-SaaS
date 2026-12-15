import './IndianPhoneInput.css';

export function toIndianPhoneDigits(value) {
  const raw = String(value ?? '').trim();
  let digits = raw.replace(/\D/g, '');

  if (/^\+91/.test(raw)) digits = digits.slice(2);
  else if (/^0091/.test(raw)) digits = digits.slice(4);
  else if (digits.length === 12 && digits.startsWith('91')) digits = digits.slice(2);

  return digits.slice(0, 10);
}

export function IndianPhoneInput({ value, defaultValue, onChange, className = '', ...props }) {
  const controlled = value !== undefined;
  const handleChange = (event) => {
    event.target.value = toIndianPhoneDigits(event.target.value);
    onChange?.(event);
  };

  return (
    <span className="hms-indian-phone-input">
      <span className="hms-indian-phone-input__code" aria-hidden="true">+91</span>
      <input
        {...props}
        className={`hms-indian-phone-input__field ${className}`.trim()}
        {...(controlled
          ? { value: toIndianPhoneDigits(value) }
          : { defaultValue: toIndianPhoneDigits(defaultValue) })}
        onChange={handleChange}
      />
    </span>
  );
}
