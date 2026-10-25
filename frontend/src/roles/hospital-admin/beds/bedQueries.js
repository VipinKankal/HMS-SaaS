import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { bedService } from '../../../api/bed.api';
import { roomService } from '../../../api/room.api';
import { useRoomScope } from '../rooms/roomQueries';
export function useBedScope() {
  const { branch, key } = useRoomScope();
  return { branch, key: ['hospital-admin', 'beds', key[2], key[3]] };
}
export function useBedOptions() {
  const { branch, key } = useBedScope();
  return useQuery({
    queryKey: [...key, 'options'],
    queryFn: bedService.options,
    enabled: Boolean(branch?.id),
  });
}
export function useWardRooms(wardId) {
  const { branch, key } = useBedScope();
  return useQuery({
    queryKey: [...key, 'rooms', wardId],
    enabled: Boolean(branch?.id && wardId),
    queryFn: async () => {
      const rooms = [];
      let page = 0;
      let result;
      do {
        result = await roomService.list({ wardId, status: 'ACTIVE', page, size: 100 });
        rooms.push(...result.content);
        page++;
      } while (page < result.totalPages);
      return rooms;
    },
  });
}
export function useBedMutation(mutationFn, callbacks = {}) {
  const client = useQueryClient();
  return useMutation({
    mutationFn,
    retry: false,
    ...callbacks,
    onSuccess: async (...args) => {
      await Promise.all([
        client.invalidateQueries({ queryKey: ['hospital-admin', 'beds'] }),
        client.invalidateQueries({ queryKey: ['hospital-admin', 'rooms'] }),
        client.invalidateQueries({ queryKey: ['receptionist', 'ipd'] }),
      ]);
      await callbacks.onSuccess?.(...args);
    },
  });
}
