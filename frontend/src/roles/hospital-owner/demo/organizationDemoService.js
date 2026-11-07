import { requireOwner, unwrapOwnerResponse } from '../../services/ownerPortalClient.js';
import { ownerBackendApi } from '../../services/ownerBackendApi.js';

export const profileLabels = {
  hospitalName: 'Hospital Name',
  hospitalCode: 'Organization Code',
  hospitalType: 'Hospital Type',
  establishedYear: 'Established Year',
  gstin: 'GSTIN',
  licenseNumber: 'Registration / License Number',
  officialEmail: 'Official Email',
  contactNumber: 'Contact Number',
  website: 'Website',
  address: 'Full Address',
  city: 'City',
  state: 'State',
  pinCode: 'PIN Code',
  country: 'Country',
  ownerName: 'Owner Full Name',
  ownerEmail: 'Owner Email',
  ownerMobile: 'Owner Mobile Number',
  notes: 'Additional Notes',
};
export const editableFields = Object.keys(profileLabels).filter((key) => key !== 'hospitalCode');
const pickProfile = (value) =>
  Object.fromEntries(
    Object.keys(profileLabels)
      .filter((key) => typeof value?.[key] === 'string')
      .map((key) => [key, value[key]])
  );
export async function loadOrganization(api, context) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required.');
  const response = unwrapOwnerResponse(await ownerBackendApi.organization(api));
  return {
    profile: pickProfile(response),
    status: response.status || 'Active',
    branches: (response.branches || []).map((b) => ({
      id: b.id,
      name: b.name,
      city: b.city,
      parentId: b.parentId || null,
      status: b.status || 'Active',
    })),
    activity: (response.activity || []).map((a) => ({
      id: a.id,
      at: a.at,
      message: a.message,
    })),
  };
}
