import { apiFetch } from '../../../../services/apiClient.js';

async function responseData(response) {
  const payload = await response.json().catch(() => null);
  if (!response.ok) {
    throw new Error(payload?.error?.message || payload?.message || `Invitation request failed (${response.status}).`);
  }
  if (payload?.success === false) {
    throw new Error(payload.error?.message || payload.message || 'Invitation request failed.');
  }
  return payload?.data ?? payload;
}

export const ownerInvitationApi = {
  async list(organizationId) {
    const query = new URLSearchParams({
      organizationId,
      status: 'PENDING',
      page: '0',
      size: '100',
    });
    const data = await responseData(await apiFetch(`/api/v1/invitations?${query}`));
    if (!Array.isArray(data?.content)) throw new Error('The invitation list response was invalid.');
    return data.content.filter((invitation) => invitation.roleCode === 'HOSPITAL_ADMIN');
  },

  async create({ organizationId, email, branchId }) {
    const data = await responseData(await apiFetch('/api/v1/invitations', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        organizationId,
        email,
        roleCode: 'HOSPITAL_ADMIN',
        branchId,
      }),
    }));
    return {
      id: data.id,
      email: data.email,
      roleCode: data.roleCode,
      status: data.status,
      branchId: data.branchId,
      expiresAt: data.expiresAt,
    };
  },
};
