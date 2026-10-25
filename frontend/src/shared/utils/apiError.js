const SAFE_MESSAGES = {
  BED_NUMBER_ALREADY_EXISTS: 'This Bed Number already exists in the assigned branch.',
  BED_TYPE_INVALID: 'Select a configured Bed Type.',
  BED_EQUIPMENT_INVALID: 'An equipment code is no longer supported. Refresh the form.',
  BED_ELIGIBILITY_INCOMPATIBLE: 'Bed eligibility must preserve the selected Room restriction.',
  BED_IN_USE: 'An occupied or reserved Bed cannot be deactivated, relocated or reclassified.',
  BED_HISTORY_IMMUTABLE: 'Placement, number and type cannot change after a Bed has assignment history.',
  BED_STATUS_WORKFLOW_REQUIRED: 'This availability state requires its authorized IPD or cleaning workflow.',
  ROOM_CAPACITY_REQUIRED: 'Configure Room capacity before adding a Bed.',
  BED_CLEANING_TRANSITION_INVALID: 'Only an active unassigned Cleaning Bed can be marked ready.',

  ROOM_NUMBER_ALREADY_EXISTS: 'This room number already exists in the selected ward.',
  ROOM_CAPACITY_EXCEEDED: 'Capacity cannot be below the configured bed count or exceeded when adding beds.',
  ROOM_HAS_BEDS: 'A room with configured beds cannot be deactivated.',
  WARD_INACTIVE: 'This ward is inactive. Select an active ward.',
  ROOM_CONFIGURATION_REQUIRED: 'Location and positive whole-number capacity are required.',

  VALIDATION_ERROR: 'Please review the highlighted information.',
  INVALID_REQUEST: 'The request could not be processed. Please check your information.',
  INVALID_CREDENTIALS: 'Email or password is incorrect.',
  RESOURCE_NOT_FOUND: 'The requested record could not be found.',
  RESOURCE_CONFLICT: 'This action conflicts with existing data.',
  BRANCH_CODE_ALREADY_EXISTS: 'This branch code is already in use. Choose a different code.',
  USER_EMAIL_EXISTS: 'This email already has an account in this hospital. Use a new Hospital Admin email.',
  ONBOARDING_EMAIL_EXISTS: 'An active branch onboarding already uses this Hospital Admin email.',
  CONCURRENT_MODIFICATION: 'This record changed elsewhere. Refresh and try again.',
  INVALID_STATE_TRANSITION: 'This action is not available for the record’s current status.',
  FORBIDDEN: 'You do not have access to perform this action.',
  UNAUTHORIZED: 'Your session has expired. Please sign in again.',
  AUTH_INVALID_CREDENTIALS: 'Email or password is incorrect.',
  AUTH_ACCOUNT_LOCKED: 'This account is unavailable. Contact a hospital administrator or reset your password.',
  AUTH_TENANT_MISMATCH: 'This account does not belong to this hospital login URL.',
  AUTH_TENANT_HOST_INVALID: 'This hospital login URL is unavailable.',
  AUTH_MFA_REQUIRED: 'Enter your multi-factor authentication code to continue.',
  AUTH_MFA_ENROLLMENT_REQUIRED: 'Multi-factor authentication enrollment is required for this account.',
  AUTH_MFA_INVALID: 'The multi-factor authentication code is incorrect or has expired. Try a new code.',
  AUTH_MFA_REPLAY: 'That multi-factor authentication code was already used. Enter a new code.',
  AUTH_REFRESH_TOKEN_INVALID: 'Your sign-in session is no longer valid. Please sign in again.',
  BRANCH_ACCESS_DENIED: 'You do not have access to the selected branch. Choose an assigned branch or contact an administrator.',
  BRANCH_CONTEXT_REQUIRED: 'Choose a branch before continuing.',
  FEATURE_NOT_ENABLED: 'This feature is not included in the current hospital subscription.',
  SUBSCRIPTION_EXPIRED: 'This hospital subscription has expired. Contact the hospital owner.',
  APPOINTMENT_SLOT_UNAVAILABLE: 'That appointment time is no longer available. Choose another time.',
  APPOINTMENT_REFERENCE_NOT_FOUND: 'One of the selected appointment details is no longer available. Refresh and try again.',
  PATIENT_PAYMENT_EXCEEDS_OUTSTANDING: 'The payment amount cannot be more than the outstanding balance.',
  PATIENT_PAYMENT_BILL_NOT_ISSUED: 'Payment can be collected only after the bill is issued.',
  INVALID_ADMISSION_ADVICE: 'The doctor admission advice is unavailable, expired, or does not match this patient.',
  DUPLICATE_ADMISSION_REQUEST: 'An active admission request already exists for this patient.',
  RATE_LIMITED: 'Too many requests. Please wait and try again.',
};

export class ApiError extends Error {
  constructor({ status, code, message, details, requestId, retryAfter, cause }) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.details = details;
    this.requestId = requestId;
    this.retryAfter = retryAfter;
    this.cause = cause;
  }
}

function safeMessage(status, code, serverMessage) {
  if (status >= 500) return 'Something went wrong on the server. Please try again later.';
  if (SAFE_MESSAGES[code]) return SAFE_MESSAGES[code];
  if (code.endsWith('_NOT_FOUND')) return 'This record is no longer available. Refresh and try again.';
  if (code.endsWith('_ACCESS_DENIED')) return 'You do not have access to this record or branch.';
  if (code.includes('PERMISSION')) return 'You do not have permission to perform this action.';
  if (code.includes('SUBSCRIPTION')) return 'This action is unavailable for the current subscription.';
  if (status === 401) return SAFE_MESSAGES.UNAUTHORIZED;
  if (status === 403) return SAFE_MESSAGES.FORBIDDEN;
  if (status === 404) return SAFE_MESSAGES.RESOURCE_NOT_FOUND;
  if (status === 409) return SAFE_MESSAGES.RESOURCE_CONFLICT;
  if (status === 429) return SAFE_MESSAGES.RATE_LIMITED;
  if (status === 422) return serverMessage || 'The request could not be completed.';
  if (status === 400) return serverMessage || SAFE_MESSAGES.INVALID_REQUEST;
  return 'The request could not be completed. Please try again.';
}

export function normalizeApiError(error) {
  if (error instanceof ApiError) return error;

  if (!error?.response) {
    const isTimeout = error?.code === 'ECONNABORTED' || error?.code === 'ETIMEDOUT';
    return new ApiError({
      status: 0,
      code: isTimeout ? 'REQUEST_TIMEOUT' : 'NETWORK_ERROR',
      message: isTimeout
        ? 'The request timed out. Check your connection and try again.'
        : 'We could not reach the service. Check your connection and try again.',
      details: [],
      cause: error,
    });
  }

  const { status, data, headers } = error.response;
  const body = data?.error || data || {};
  const code = body.code || `HTTP_${status}`;
  return new ApiError({
    status,
    code,
    message: safeMessage(status, code, body.message),
    details: Array.isArray(body.details) ? body.details : [],
    requestId: data?.requestId || headers?.['x-request-id'],
    retryAfter: headers?.['retry-after'],
    cause: error,
  });
}

export function getFieldErrors(error) {
  if (!(error instanceof ApiError) || !Array.isArray(error.details)) return {};
  return error.details.reduce((fieldErrors, detail) => {
    const match = /^([\w.-]+):\s*(.+)$/.exec(detail);
    if (match) fieldErrors[match[1]] = match[2];
    return fieldErrors;
  }, {});
}
