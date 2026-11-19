export function validatePassword(values) {
  const errors = {};
  if (!values.password || values.password.length < 8) {
    errors.password = 'Use at least 8 characters.';
  }
  if (values.confirmPassword !== values.password) {
    errors.confirmPassword = 'Passwords do not match.';
  }
  return errors;
}
