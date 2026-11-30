import { authTokenStore } from "./authTokenStore.js"

/**
 * Lightweight interceptor registry for the Fetch-based API client.
 * Register callbacks with useRequestInterceptor/useResponseInterceptor.
 */
const requestInterceptors = new Set()
const responseInterceptors = new Set()

export function useRequestInterceptor(interceptor) {
  requestInterceptors.add(interceptor)
  return () => requestInterceptors.delete(interceptor)
}

export function useResponseInterceptor(interceptor) {
  responseInterceptors.add(interceptor)
  return () => responseInterceptors.delete(interceptor)
}

export async function applyRequestInterceptors(config) {
  let next = { ...config, headers: new Headers(config.headers || {}) }
  const token = authTokenStore.get()
  if (token && !next.headers.has("Authorization")) {
    next.headers.set("Authorization", `Bearer ${token}`)
  }
  for (const interceptor of requestInterceptors) {
    next = (await interceptor(next)) || next
  }
  return next
}

export async function applyResponseInterceptors(response) {
  let next = response
  for (const interceptor of responseInterceptors) {
    next = (await interceptor(next)) || next
  }
  return next
}
