export function apiData(response) {
  if (response?.data?.success !== true)
    throw new Error(response?.data?.message || 'The request was not confirmed.');
  return response.data.data;
}
export const requestError = (error) =>
  error?.response?.data?.message || error?.message || 'Unable to complete the request.';
