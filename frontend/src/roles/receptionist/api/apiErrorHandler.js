export class ApiError extends Error {
  constructor(message, { status = 0, code = "API_ERROR", details = null, cause } = {}) {
    super(message, { cause })
    this.name = "ApiError"
    this.status = status
    this.code = code
    this.details = details
  }
}

export async function toApiError(response) {
  let payload = null
  try {
    payload = await response.clone().json()
  } catch {
    try {
      payload = await response.clone().text()
    } catch {
      payload = null
    }
  }

  const message =
    (payload && typeof payload === "object" && (payload.message || payload.error || payload.title)) ||
    response.statusText ||
    "The request could not be completed."

  return new ApiError(String(message), {
    status: response.status,
    code: payload && typeof payload === "object" ? payload.code || "HTTP_ERROR" : "HTTP_ERROR",
    details: payload,
  })
}

export function normalizeApiError(error) {
  if (error instanceof ApiError) return error
  if (error?.name === "AbortError") {
    return new ApiError("The request timed out or was cancelled.", { code: "REQUEST_ABORTED", cause: error })
  }
  return new ApiError(error?.message || "A network error occurred.", {
    code: "NETWORK_ERROR",
    cause: error,
  })
}
