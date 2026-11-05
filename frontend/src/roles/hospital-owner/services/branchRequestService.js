import { demoUuid } from '../../../utils/demo-uuid.js';
import { registerOwnerBranchRequest } from '../../super-admin/demo/branch-workflow/branchDemoService.js';
import {
  defaultValues,
  validateDraft,
  validStoredValues,
  branchRequestSchema,
} from '../schemas/branchRequestSchema.js';

// This fixed demo principal is not authentication. Replace at the real auth integration boundary.
export const demoOwnerContext = Object.freeze({
  role: 'HOSPITAL_OWNER',
  organizationId: 'demo-aarogya-001',
  organizationName: 'Aarogya Hospital Organization',
});
export function storageKey(context) {
  if (context?.role !== 'HOSPITAL_OWNER' || !context.organizationId)
    throw new Error('Hospital Owner access is required.');
  return `hms-owner-branch-requests:v1:${encodeURIComponent(context.organizationId)}`;
}
const identifier = () => `DEMO-BR-${demoUuid()}`;
export function newDraft() {
  return {
    id: identifier(),
    status: 'Draft',
    step: 0,
    values: { ...defaultValues },
    updatedAt: null,
  };
}
function validDraft(draft) {
  return (
    draft &&
    typeof draft.id === 'string' &&
    ['Draft', 'Submitted'].includes(draft.status) &&
    Number.isInteger(draft.step) &&
    draft.step >= 0 &&
    draft.step <= 2 &&
    validStoredValues(draft.values) &&
    (draft.updatedAt === null ||
      (typeof draft.updatedAt === 'string' && Number.isFinite(Date.parse(draft.updatedAt))))
  );
}
export function readBranchRequests(context = demoOwnerContext, storage = localStorage) {
  const key = storageKey(context);
  const raw = storage.getItem(key);
  if (!raw)
    return { version: 1, organizationId: context.organizationId, draft: newDraft(), requests: [] };
  let data;
  try {
    data = JSON.parse(raw);
  } catch {
    throw new Error(
      'Saved branch request data is malformed. It has been preserved; no records were overwritten.'
    );
  }
  if (
    data?.version !== 1 ||
    data.organizationId !== context.organizationId ||
    !validDraft(data.draft) ||
    !Array.isArray(data.requests) ||
    data.requests.some(
      (item) =>
        !validDraft(item) ||
        item.status !== 'Submitted' ||
        item.organizationId !== context.organizationId ||
        !branchRequestSchema.safeParse(item.values).success
    ) ||
    (data.draft.status === 'Submitted' && !data.requests.some((item) => item.id === data.draft.id))
  )
    throw new Error(
      'Saved branch request data is invalid or belongs to another organization. It has been preserved.'
    );
  return data;
}
function persist(context, data, storage) {
  storage.setItem(storageKey(context), JSON.stringify(data));
  return data;
}
export function saveBranchDraft(context, draft, storage = localStorage) {
  const parsed = validateDraft(draft.values);
  if (!parsed.success) throw new Error('Correct invalid values before saving the draft.');
  const current = readBranchRequests(context, storage);
  if (storage.getItem(storageKey(context)) && current.draft.id !== draft.id)
    throw new Error('The active draft changed in another tab. Reload before continuing.');
  if (draft.status !== 'Draft' || current.requests.some((item) => item.id === draft.id))
    throw new Error('This request has already been submitted.');
  const next = {
    ...draft,
    values: { ...defaultValues, ...draft.values, ...parsed.data },
    updatedAt: new Date().toISOString(),
  };
  if (!validDraft(next)) throw new Error('Draft could not be saved.');
  return persist(context, { ...current, draft: next }, storage);
}
export function submitBranchRequest(context, draft, storage = localStorage) {
  const values = branchRequestSchema.parse(draft.values);
  const current = readBranchRequests(context, storage);
  const existing = current.requests.find((item) => item.id === draft.id);
  if (existing) {
    if (typeof window !== 'undefined' && storage === window.localStorage)
      registerOwnerBranchRequest(existing, context);
    return { ...current, draft: existing };
  }
  if (storage.getItem(storageKey(context)) && current.draft.id !== draft.id)
    throw new Error('The active draft changed in another tab. Reload before continuing.');
  if (draft.status !== 'Draft') throw new Error('This request is not an editable draft.');
  const request = {
    ...draft,
    values,
    step: 2,
    status: 'Submitted',
    organizationId: context.organizationId,
    updatedAt: new Date().toISOString(),
  };
  const next = persist(
    context,
    { ...current, draft: request, requests: [...current.requests, request] },
    storage
  );
  if (typeof window !== 'undefined' && storage === window.localStorage)
    registerOwnerBranchRequest(request, context);
  return next;
}
export function resetBranchDraft(context, storage = localStorage) {
  const current = readBranchRequests(context, storage);
  return persist(context, { ...current, draft: newDraft() }, storage);
}
