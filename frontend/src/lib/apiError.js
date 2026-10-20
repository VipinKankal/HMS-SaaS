const SAFE_MESSAGES = {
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
