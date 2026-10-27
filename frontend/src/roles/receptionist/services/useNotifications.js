import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query'
import * as notificationService from '../../services/notificationService.js'

export const notificationKeys = { all: ['notifications'], unread: ['notifications', 'unread'] }

export function useNotifications() {
  return useQuery({
    queryKey: notificationKeys.all,
    queryFn: ({ signal }) => notificationService.getNotifications({ signal }),
  })
}

export function useUnreadCount() {
  return useQuery({
    queryKey: notificationKeys.unread,
    queryFn: ({ signal }) => notificationService.getUnreadCount({ signal }),
  })
}

export function useNotificationActions() {
  const queryClient = useQueryClient()
  const refresh = () => queryClient.invalidateQueries({ queryKey: notificationKeys.all })

  const markRead = useMutation({
    mutationFn: notificationService.markNotificationRead,
    onSuccess: refresh,
  })
  const markAllRead = useMutation({
    mutationFn: notificationService.markAllNotificationsRead,
    onSuccess: refresh,
  })
  const clearOne = useMutation({
    mutationFn: notificationService.clearNotification,
    onSuccess: refresh,
  })
  const clearAll = useMutation({
    mutationFn: notificationService.clearAllNotifications,
    onSuccess: refresh,
  })

  return { markRead, markAllRead, clearOne, clearAll }
}
