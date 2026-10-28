import axios from 'axios';
export const api=axios.create({baseURL:import.meta.env.VITE_API_BASE_URL||'/api/v1',timeout:15000,withCredentials:true});
// Integration placeholder: map to verified backend contracts before enabling.
export const laboratoryPricingApi={list:(params)=>api.get('/owner/laboratory-pricing',{params}),details:(id)=>api.get(`/owner/laboratory-pricing/${id}`),revise:(id,payload)=>api.post(`/owner/laboratory-pricing/${id}/revisions`,payload),history:(id)=>api.get(`/owner/laboratory-pricing/${id}/history`)};
