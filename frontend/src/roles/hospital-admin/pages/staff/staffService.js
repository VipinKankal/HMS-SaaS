export async function acceptInvitation(api, token, password) {
  const response = await api.post('/api/v1/staff/invitations/accept', {
    token,
    password,
  });
  if (response?.data?.success !== true) {
    throw new Error(response?.data?.message || 'Unable to activate this staff account.');
  }
  return response.data.data;
}
