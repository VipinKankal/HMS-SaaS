export const API_ENDPOINTS = Object.freeze({
  auth: {
    login: "/auth/login",
    logout: "/auth/logout",
    me: "/auth/me",
  },
  patients: {
    list: "/patients",
    create: "/patients",
    byId: (id) => `/patients/${encodeURIComponent(id)}`,
    contacts: (id) => `/patients/${encodeURIComponent(id)}/contacts`,
    identifiers: (id) => `/patients/${encodeURIComponent(id)}/identifiers`,
    consents: (id) => `/patients/${encodeURIComponent(id)}/consents`,
  },
  appointments: {
    list: "/appointments",
    create: "/appointments",
    byId: (id) => `/appointments/${encodeURIComponent(id)}`,
  },
  ipd: {
    admissions: "/admissions",
    admissionById: (id) => `/admissions/${encodeURIComponent(id)}`,
    beds: "/beds",
    availableBeds: "/beds/available",
    discharges: "/discharges",
  },
  billing: {
    charges: "/patient-charges",
    bills: "/patient-bills",
    payments: "/patient-payments",
    paymentMethods: "/payment-methods",
  },
})
