import { useQuery } from '@tanstack/react-query';
import { useSession } from '../../../shared/hooks/useSession';
import { roomService } from '../../../api/room.api';
export function useRoomScope() {
  const { organization, selectedBranch, branches = [] } = useSession();
  const branch =
    typeof selectedBranch === 'object' && selectedBranch
      ? selectedBranch
      : branches.find((b) => b.id === selectedBranch) ||
        (branches.length === 1 ? branches[0] : null);
  return { branch, key: ['hospital-admin', 'rooms', organization?.id, branch?.id] };
}
export function useActiveWards() {
  const { key, branch } = useRoomScope();
  return useQuery({
    queryKey: [...key, 'wards'],
    enabled: Boolean(branch?.id),
    queryFn: async () => {
      const items = [];
      let page = 0;
      let result;
      do {
        result = await roomService.wards({ page, size: 100 });
        items.push(...result.content);
        page++;
      } while (page < result.totalPages);
      return items;
    },
  });
}
