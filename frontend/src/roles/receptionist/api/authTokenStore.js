let accessToken = null

export const authTokenStore = {
  get() {
    return accessToken
  },
  set(token) {
    accessToken = typeof token === "string" && token.trim() ? token : null
  },
  clear() {
    accessToken = null
  },
}
