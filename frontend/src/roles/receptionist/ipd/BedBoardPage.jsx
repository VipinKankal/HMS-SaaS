import { useQuery } from '@tanstack/react-query';
import { receptionistService } from '../../../api/receptionist.api';
import { Badge, DataTable, ErrorState, LoadingState, PageIntro, Panel } from '../components/ReceptionistUi';

export default function BedBoardPage() {
  const query = useQuery({ queryKey: ['receptionist', 'ipd', 'beds'], queryFn: () => receptionistService.beds({ page: 0, size: 100 }) });
  const beds = query.data?.content || [];
  return <div className="space-y-6"><PageIntro title="Live bed board" description="Read-only current-branch bed status. Assignment and cleaning remain restricted to their authorized workflows."/><Panel title="Branch beds">{query.isLoading ? <LoadingState/> : query.isError ? <ErrorState message={query.error.message} onRetry={query.refetch}/> : <DataTable rows={beds} empty="No beds are configured for this branch." columns={[{ label: 'Bed', key: 'bedNumber' }, { label: 'Type', key: 'bedType' }, { label: 'Status', render: (row) => <Badge status={row.status}/> }]}/>}</Panel></div>;
}
