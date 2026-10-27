import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import * as taskService from '../services/taskService.js'

export const taskKeys = { all: ['receptionist-tasks'] }

export function useTasks() {
  return useQuery({
    queryKey: taskKeys.all,
    queryFn: ({ signal }) => taskService.getTasks({ signal }),
  })
}

export function useTaskActions() {
  const queryClient = useQueryClient()
  const refresh = () => queryClient.invalidateQueries({ queryKey: taskKeys.all })

  const create = useMutation({ mutationFn: taskService.createTask, onSuccess: refresh })
  const complete = useMutation({ mutationFn: taskService.completeTask, onSuccess: refresh })
  const cancel = useMutation({ mutationFn: taskService.cancelTask, onSuccess: refresh })

  return { create, complete, cancel }
}
