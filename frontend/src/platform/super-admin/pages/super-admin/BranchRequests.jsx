import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Check, RefreshCw, X } from 'lucide-react';
import { apiClient, unwrapApiResponse } from '../../../../lib/axios';
import { Btn, Empty, PageHead, Panel } from '../../components/ui';

const listRequests = async () => unwrapApiResponse(await apiClient.get('/owner/onboarding/review-queue'));
const approve = async (id) => unwrapApiResponse(await apiClient.post(`/owner/onboarding/${id}/approve`));
const reject = async ({ id, reason }) => unwrapApiResponse(await apiClient.post(`/owner/onboarding/${id}/reject`, { reason }));

export default function BranchRequests() {
  const client = useQueryClient();
  const requests = useQuery({ queryKey: ['super-admin', 'branch-requests'], queryFn: listRequests });
  const refresh = () => client.invalidateQueries({ queryKey: ['super-admin', 'branch-requests'] });
  const approval = useMutation({ mutationFn: approve, onSuccess: refresh });
  const rejection = useMutation({ mutationFn: reject, onSuccess: refresh });
  const rejectRequest = (item) => { const reason = window.prompt(`Reject ${item.branchName}. Reason:`); if (reason?.trim()) rejection.mutate({ id: item.id, reason: reason.trim() }); };
  return <><PageHead title="Branch Requests" description="Review Hospital Owner branch requests. Approval activates only the requested branch and unlocks its admin invitation." action={<Btn variant="outline" onClick={() => requests.refetch()} disabled={requests.isFetching}><RefreshCw size={16}/> Refresh</Btn>}/><Panel>{requests.isLoading && <p>Loading branch requests…</p>}{requests.isError && <p className="form-error">{requests.error?.message || 'Unable to load branch requests.'}</p>}{!requests.isLoading && !requests.data?.length && <Empty title="No pending branch requests" description="New Hospital Owner submissions will appear here."/>}{Boolean(requests.data?.length) && <div className="table-scroll"><table><thead><tr><th>HOSPITAL</th><th>BRANCH</th><th>CODE</th><th>PLAN</th><th>ADMIN EMAIL</th><th>REQUESTED</th><th>ACTION</th></tr></thead><tbody>{requests.data.map((item) => <tr key={item.id}><td><small>{item.organizationId}</small></td><td><strong>{item.branchName}</strong></td><td>{item.branchId}</td><td>{item.planName}</td><td>{item.adminEmail}</td><td>{item.createdAt ? new Date(item.createdAt).toLocaleString() : '—'}</td><td><div className="quick-actions"><Btn onClick={() => approval.mutate(item.id)} disabled={approval.isPending || rejection.isPending}><Check size={15}/> Approve</Btn><Btn variant="outline" onClick={() => rejectRequest(item)} disabled={approval.isPending || rejection.isPending}><X size={15}/> Reject</Btn></div></td></tr>)}</tbody></table></div>}{(approval.isError || rejection.isError) && <p className="form-error">{approval.error?.message || rejection.error?.message || 'Unable to update the request.'}</p>}</Panel></>;
}
