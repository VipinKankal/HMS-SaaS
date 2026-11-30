import { environment } from "../config/environment.js"
import { toApiError, normalizeApiError } from "./apiErrorHandler.js"
import { applyRequestInterceptors, applyResponseInterceptors } from "./interceptors.js"

function joinUrl(path) {
  if (/^https?:\/\//i.test(path)) return path
  return `${environment.apiBaseUrl}/${String(path).replace(/^\/+/, "")}`
}

async function request(path, options = {}) {
  const controller = new AbortController()
  const timeout = Number(options.timeoutMs ?? environment.apiTimeoutMs)
  const externalSignal = options.signal
  const abortFromExternal = () => controller.abort(externalSignal?.reason)
  if (externalSignal) {
    if (externalSignal.aborted) abortFromExternal()
    else externalSignal.addEventListener("abort", abortFromExternal, { once: true })
  }
  const timeoutId = timeout > 0 ? setTimeout(() => controller.abort(), timeout) : null

  try {
    const headers = new Headers(options.headers || {})
    const body = options.body
    const isFormData = typeof FormData !== "undefined" && body instanceof FormData
    if (body !== undefined && body !== null && !isFormData && !headers.has("Content-Type")) {
      headers.set("Content-Type", "application/json")
    }
    headers.set("Accept", "application/json")

    const config = await applyRequestInterceptors({
      method: options.method || "GET",
      headers,
      body: body === undefined || body === null
        ? undefined
        : isFormData || typeof body === "string"
          ? body
          : JSON.stringify(body),
      credentials: options.credentials || (environment.useCredentials ? "include" : "same-origin"),
      signal: controller.signal,
    })

    const response = await fetch(joinUrl(path), config)
    const intercepted = await applyResponseInterceptors(response)
    if (!intercepted.ok) throw await toApiError(intercepted)
    if (intercepted.status === 204) return null

    const contentType = intercepted.headers.get("content-type") || ""
    if (contentType.includes("application/json")) return intercepted.json()
    return intercepted.text()
  } catch (error) {
    throw normalizeApiError(error)
  } finally {
    if (timeoutId) clearTimeout(timeoutId)
    externalSignal?.removeEventListener?.("abort", abortFromExternal)
  }
}

export const apiClient = {
  request,
  get: (path, options) => request(path, { ...options, method: "GET" }),
  post: (path, body, options) => request(path, { ...options, method: "POST", body }),
  put: (path, body, options) => request(path, { ...options, method: "PUT", body }),
  patch: (path, body, options) => request(path, { ...options, method: "PATCH", body }),
  delete: (path, options) => request(path, { ...options, method: "DELETE" }),
  upload: (path, formData, options) => request(path, { ...options, method: "POST", body: formData }),
}
