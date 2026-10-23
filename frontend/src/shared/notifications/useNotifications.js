import { useEffect } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { getSession, subscribeToSession } from '../../auth/session';
import { useSession } from '../hooks/useSession';
import { notificationApi } from '../../api/notification.api';

export function notificationScope(session = getSession()) {
  const auth = session?.auth;
  const branch = session?.selectedBranch;
  return [auth?.user?.id || 'anonymous', auth?.organization?.id || 'platform', branch?.id || branch || 'ORG'].join(':');
}

export const notificationKeys = {
  root: (scope) => ['notifications', scope],
  list: (scope, page, unreadOnly, size = 20) => ['notifications', scope, 'list', page, unreadOnly, size],
  count: (scope) => ['notifications', scope, 'unread-count'],
};

export function useNotificationCenter() {
  const queryClient = useQueryClient();
  const { session } = useSession();
  const scope = notificationScope(session);
  const enabled = Boolean(session?.accessToken && session?.auth?.user?.id);
  const countQuery = useQuery({
    queryKey: notificationKeys.count(scope),
    queryFn: notificationApi.unreadCount,
    enabled,
    refetchInterval: 30_000,
    refetchOnWindowFocus: true,
    staleTime: 0,
  });

  useEffect(() => subscribeToSession((nextSession) => {
    const nextScope = notificationScope(nextSession);
    if (nextScope !== scope) queryClient.removeQueries({ queryKey: ['notifications'] });
  }), [queryClient, scope]);

  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') return undefined;
    const channel = new BroadcastChannel('hms-notification-inbox');
    channel.onmessage = () => queryClient.invalidateQueries({ queryKey: notificationKeys.root(scope) });
    return () => channel.close();
  }, [queryClient, scope]);

  const changed = () => {
    queryClient.invalidateQueries({ queryKey: notificationKeys.root(scope) });
    queryClient.invalidateQueries({ queryKey: notificationKeys.count(scope) });
    if (typeof BroadcastChannel !== 'undefined') {
      const channel = new BroadcastChannel('hms-notification-inbox');
      channel.postMessage({ updatedAt: Date.now() });
      channel.close();
    }
  };
  const markRead = useMutation({ mutationFn: notificationApi.markRead, onSuccess: changed });
  const markAllRead = useMutation({ mutationFn: notificationApi.markAllRead, onSuccess: changed });
  const clearOne = useMutation({
    mutationFn: notificationApi.clearOne,
    onMutate: async (id) => {
      await queryClient.cancelQueries({ queryKey: notificationKeys.root(scope) });
      const previousLists = queryClient.getQueriesData({ queryKey: notificationKeys.root(scope) });
      const previousCount = queryClient.getQueryData(notificationKeys.count(scope));
      let wasUnread = false;
      queryClient.setQueriesData({ queryKey: notificationKeys.root(scope) }, (old) => {
        if (!old?.content) return old;
        const item = old.content.find((notification) => notification.id === id);
        if (item && !item.readAt) wasUnread = true;
        const content = old.content.filter((notification) => notification.id !== id);
        return content.length === old.content.length ? old : {
          ...old, content, totalElements: Math.max(0, (old.totalElements || 0) - 1),
        };
      });
      if (wasUnread && typeof previousCount === 'number') {
        queryClient.setQueryData(notificationKeys.count(scope), Math.max(0, previousCount - 1));
      }
      return { previousLists, previousCount };
    },
    onError: (_error, _id, context) => {
      context?.previousLists?.forEach(([key, value]) => queryClient.setQueryData(key, value));
      if (context?.previousCount !== undefined) queryClient.setQueryData(notificationKeys.count(scope), context.previousCount);
    },
    onSuccess: changed,
  });
  const clearAll = useMutation({
    mutationFn: notificationApi.clearAll,
    onMutate: async () => {
      await queryClient.cancelQueries({ queryKey: notificationKeys.root(scope) });
      const previousLists = queryClient.getQueriesData({ queryKey: notificationKeys.root(scope) });
      const previousCount = queryClient.getQueryData(notificationKeys.count(scope));
      queryClient.setQueriesData({ queryKey: notificationKeys.root(scope) }, (old) => old?.content ? { ...old, content: [], totalElements: 0, totalPages: 0 } : old);
      queryClient.setQueryData(notificationKeys.count(scope), 0);
      return { previousLists, previousCount };
    },
    onError: (_error, _variables, context) => {
      context?.previousLists?.forEach(([key, value]) => queryClient.setQueryData(key, value));
      if (context?.previousCount !== undefined) queryClient.setQueryData(notificationKeys.count(scope), context.previousCount);
    },
    onSuccess: () => {
    queryClient.setQueriesData({ queryKey: notificationKeys.root(scope) }, (old) => old?.content ? { ...old, content: [], totalElements: 0, totalPages: 0 } : old);
    queryClient.setQueryData(notificationKeys.count(scope), 0);
    changed();
    },
  });
  return { scope, count: countQuery.data || 0, countQuery, markRead, markAllRead, clearOne, clearAll };
}
