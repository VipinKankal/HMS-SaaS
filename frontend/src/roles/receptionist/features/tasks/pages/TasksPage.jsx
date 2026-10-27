import { useMemo, useState } from 'react'
import { zodResolver } from '@hookform/resolvers/zod'
import { useForm } from 'react-hook-form'
import { Check, ClipboardList, Plus, Search, CircleAlert } from 'lucide-react'
import toast from 'react-hot-toast'
import { useTasks, useTaskActions } from '../hooks/useTasks.js'
import { taskSchema } from '../schemas/taskSchema.js'
import { formatDateTime } from '../../../utils/formatters.js'
import { PageHeader } from '../../../components/common/PageHeader.jsx'
import { LoadingState } from '../../../components/common/LoadingState.jsx'
import { ErrorState } from '../../../components/common/ErrorState.jsx'
import { EmptyState } from '../../../components/common/EmptyState.jsx'
import { StatusBadge } from '../../../components/common/StatusBadge.jsx'
import { FormField } from '../../../components/ui/FormField.jsx'
import { Button } from '../../../components/ui/Button.jsx'
import { Card, CardContent, CardHeader, CardTitle } from '../../../components/ui/Card.jsx'
import { InfoBanner } from '../../../components/ui/InfoBanner.jsx'

const defaultValues = { title: '', department: 'Front desk', priority: 'Normal', dueAt: '', notes: '' }

export default function TasksPage() {
  const tasksQuery = useTasks()
  const actions = useTaskActions()
  const [showForm, setShowForm] = useState(false)
  const [filter, setFilter] = useState('Open')
  const [search, setSearch] = useState('')
  const form = useForm({ defaultValues, resolver: zodResolver(taskSchema), mode: 'onTouched' })
  const tasks = tasksQuery.data ?? []
  const visibleTasks = useMemo(() => tasks.filter((task) => {
    const statusMatch = filter === 'All' || (filter === 'Open' ? task.status !== 'Completed' : task.status === 'Completed')
    const searchMatch = `${task.title} ${task.department} ${task.notes}`.toLowerCase().includes(search.toLowerCase())
    return statusMatch && searchMatch
  }), [filter, search, tasks])

  const submitTask = form.handleSubmit(async (values) => {
    try {
      await actions.create.mutateAsync(values)
      form.reset(defaultValues)
      setShowForm(false)
      toast.success('Task added to the handover list.')
    } catch (error) {
      toast.error(error.message || 'The task could not be saved.')
    }
  })

  const completeTask = async (taskId) => {
    try {
      await actions.complete.mutateAsync(taskId)
      toast.success('Task marked complete.')
    } catch (error) {
      toast.error(error.message || 'The task could not be updated.')
    }
  }

  if (tasksQuery.isPending) return <LoadingState label="Loading handover tasks" />
  if (tasksQuery.isError) return <ErrorState message={tasksQuery.error.message} onRetry={tasksQuery.refetch} />

  return (
    <div className="flex flex-col gap-6">
      <PageHeader
        title="Tasks & handover"
        description="Coordinate front-desk work without adding patient identifiers to staff notes."
        actions={<Button onClick={() => setShowForm((value) => !value)}><Plus aria-hidden="true" size={16} /> {showForm ? 'Close form' : 'Add task'}</Button>}
      />

      <InfoBanner variant="warning" title="Keep handover notes non-identifying">
        Do not enter patient names, MRNs, ABHA values, phone numbers, or clinical details in task titles or notes. Use an approved clinical workflow instead.
      </InfoBanner>

      {showForm ? (
        <Card>
          <CardHeader><CardTitle>Create a handover task</CardTitle>          <p className="mt-1 text-sm text-muted">Tasks are persisted by the configured backend task service.</p></CardHeader>
          <CardContent>
            <form className="grid grid-cols-1 gap-4 md:grid-cols-2" onSubmit={submitTask}>
              <FormField id="task-title" label="Task title" error={form.formState.errors.title?.message}>
                <input aria-invalid={Boolean(form.formState.errors.title)} className="form-control" maxLength={120} placeholder="e.g. Confirm morning provider arrival times" {...form.register('title')} />
              </FormField>
              <FormField id="task-team" label="Team" error={form.formState.errors.department?.message}>
                <select aria-invalid={Boolean(form.formState.errors.department)} className="form-control" {...form.register('department')}>
                  <option>Front desk</option><option>Registration</option><option>Scheduling</option><option>Facilities</option>
                </select>
              </FormField>
              <FormField id="task-priority" label="Priority" error={form.formState.errors.priority?.message}>
                <select aria-invalid={Boolean(form.formState.errors.priority)} className="form-control" {...form.register('priority')}>
                  <option>High</option><option>Normal</option><option>Low</option>
                </select>
              </FormField>
              <FormField id="task-due" label="Due date and time" error={form.formState.errors.dueAt?.message}>
                <input aria-invalid={Boolean(form.formState.errors.dueAt)} className="form-control" type="datetime-local" {...form.register('dueAt')} />
              </FormField>
              <div className="md:col-span-2">
                <FormField id="task-notes" label="Handover note" hint="Keep notes operational and non-identifying." error={form.formState.errors.notes?.message}>
                  <textarea aria-invalid={Boolean(form.formState.errors.notes)} className="form-control min-h-24 resize-y" maxLength={300} placeholder="What does the next shift need to know?" {...form.register('notes')} />
                </FormField>
              </div>
              <div className="flex flex-wrap justify-end gap-2 md:col-span-2">
                <Button onClick={() => { setShowForm(false); form.reset(defaultValues) }} type="button" variant="ghost">Cancel</Button>
                <Button disabled={actions.create.isPending} type="submit">{actions.create.isPending ? 'Saving…' : 'Save task'}</Button>
              </div>
            </form>
          </CardContent>
        </Card>
      ) : null}

      <Card>
        <CardHeader className="flex-row flex-wrap items-center justify-between gap-3">
          <div><CardTitle>Handover list</CardTitle><p className="mt-1 text-sm text-muted">Tasks are scoped to the current environment and branch.</p></div>
          <div className="flex flex-wrap gap-2">
            <label className="relative">
              <Search aria-hidden="true" className="absolute left-3 top-1/2 -translate-y-1/2 text-muted" size={16} />
              <span className="sr-only">Search tasks</span>
              <input aria-label="Search tasks" className="h-10 w-48 rounded-lg border border-border bg-white pl-9 pr-3 text-sm outline-none focus:border-primary" onChange={(event) => setSearch(event.target.value)} placeholder="Search tasks…" type="search" value={search} />
            </label>
            <label className="rounded-lg border border-border bg-white px-3 py-2 text-sm text-slate-700">
              <span className="sr-only">Filter tasks</span>
              <select aria-label="Filter tasks" className="border-0 bg-transparent text-sm outline-none" onChange={(event) => setFilter(event.target.value)} value={filter}>
                <option>Open</option><option>Completed</option><option>All</option>
              </select>
            </label>
          </div>
        </CardHeader>
        <CardContent className="flex flex-col gap-3">
          {visibleTasks.length ? visibleTasks.map((task) => (
            <article key={task.id} className="flex flex-col gap-3 rounded-xl border border-border p-4 sm:flex-row sm:items-start sm:justify-between">
              <div className="flex min-w-0 gap-3">
                <span className={`mt-0.5 inline-flex size-9 shrink-0 items-center justify-center rounded-lg ${task.status === 'Completed' ? 'bg-emerald-50 text-emerald-700' : 'bg-blue-50 text-primary'}`}>
                  {task.status === 'Completed' ? <Check aria-hidden="true" size={17} /> : <ClipboardList aria-hidden="true" size={17} />}
                </span>
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2"><h3 className="font-semibold text-ink">{task.title}</h3><StatusBadge status={task.priority} /><StatusBadge status={task.status} /></div>
                  <p className="mt-1 text-sm text-slate-600">{task.department} · Due {formatDateTime(task.dueAt)}</p>
                  {task.notes ? <p className="mt-2 text-sm leading-6 text-muted">{task.notes}</p> : null}
                </div>
              </div>
              {task.status !== 'Completed' ? <Button disabled={actions.complete.isPending} onClick={() => completeTask(task.id)} size="sm" variant="secondary"><Check aria-hidden="true" size={15} /> Mark complete</Button> : <span className="text-xs font-semibold text-emerald-700">Complete</span>}
            </article>
          )) : <EmptyState icon={CircleAlert} title="No tasks match" description="Change the search or filter, or add a handover task." action={<Button onClick={() => setShowForm(true)}><Plus aria-hidden="true" size={15} /> Add task</Button>} />}
        </CardContent>
      </Card>
    </div>
  )
}
