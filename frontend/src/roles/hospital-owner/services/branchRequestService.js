import { requireOwner, unwrapOwnerResponse } from './ownerPortalClient.js';
import {
  defaultValues,
  validateDraft,
  branchRequestSchema,
} from '../schemas/branchRequestSchema.js';

export function storageKey(context) {
  if (context?.role !== 'HOSPITAL_OWNER' || !context.organizationId)
    throw new Error('Hospital Owner access is required.');
  return `hms-owner-branch-requests:v1:${encodeURIComponent(context.organizationId)}`;
}
export function newDraft() {
  return {
    id: `BR-${crypto.randomUUID()}`,
    status: 'DRAFT',
    step: 0,
    values: { ...defaultValues },
    updatedAt: null,
  };
}
export async function readBranchRequests(context, api) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required.');
  const response = unwrapOwnerResponse(
    await api.get('/api/v1/owner/branch-requests', { params: { organizationId: context.organizationId } })
  );
  if (!Array.isArray(response)) throw new Error('Unexpected branch requests response.');
  return {
    version: 1,
    organizationId: context.organizationId,
    draft: newDraft(),
    requests: response,
  };
}
export async function saveBranchDraft(context, api, draft) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required.');
  const parsed = validateDraft(draft.values);
  if (!parsed.success) throw new Error('Correct invalid values before saving the draft.');
  const payload = {
    ...draft.values,
    ...parsed.data,
    status: draft.status,
    step: draft.step,
    organizationId: context.organizationId,
  };
  const response = unwrapOwnerResponse(
    await api.post('/api/v1/owner/branch-requests/draft', payload)
  );
  return response;
}
export async function submitBranchRequest(context, api, draft) {
  requireOwner(context);
  if (!api) throw new Error('Authenticated API client is required.');
  const values = branchRequestSchema.parse(draft.values);
  const payload = {
    ...values,
    step: 2,
    status: 'Submitted',
    organizationId: context.organizationId,
  };
  const response = unwrapOwnerResponse(
    await api.post('/api/v1/owner/branch-requests/submit', payload)
  );
  return response;
}
export function resetBranchDraft() {
  return newDraft();
}
