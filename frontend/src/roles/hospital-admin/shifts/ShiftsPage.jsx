import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CalendarPlus, CalendarX, Plus, RefreshCw, Timer } from 'lucide-react';
import {
  assignStaffShift,
  cancelStaffShift,
  createShiftDefinition,
  deactivateShiftDefinition,
  getStaffDirectory,
  getStaffWeekSchedule,
  listShiftDefinitions,
  updateShiftDefinition,
} from '../../../api/staff.api';
import { useSession } from '../../../shared/hooks/useSession';
import { formatDateTime, formatDate } from '../../../shared/utils/utils';
import {
  Badge,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  Field,
  LoadingState,
  Modal,
  PageHead,
  Panel,
  inputClass,
} from '../../../shared/components/ui';

function toWeekStart(date) {
  const d = new Date(date);
  d.setHours(0, 0, 0, 0);
  const day = d.getDay();
  d.setDate(d.getDate() - ((day + 6) % 7));
  return d.toISOString().slice(0, 10);
}

const EMPTY_DEFINITION = { code: '', name: '', startTime: '09:00', endTime: '17:00' };

function DefinitionForm({ definition, branchId, onClose }) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState(
    definition
      ? { code: definition.code, name: definition.name, startTime: definition.startTime, endTime: definition.endTime }
      : EMPTY_DEFINITION
  );
  const [error, setError] = useState('');
  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const createMutation = useMutation({
    mutationFn: () => createShiftDefinition(branchId, form),
    onSuccess: () => { queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'shift-definitions'] }); onClose(); },
    onError: (err) => setError(err?.message || 'Unable to create the shift.'),
  });
  const updateMutation = useMutation({
    mutationFn: () => updateShiftDefinition(definition.id, form),
    onSuccess: () => { queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'shift-definitions'] }); onClose(); },
    onError: (err) => setError(err?.message || 'Unable to update the shift.'),
  });

  const mutation = definition ? updateMutation : createMutation;

  return (
    <Modal
      title={definition ? 'Edit shift' : 'New shift definition'}
      description="Shift times are local wall-clock values (HH:mm)."
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose} className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">
            Cancel
          </button>
          <button
            type="submit"
            form="shift-definition-form"
            disabled={mutation.isPending}
            className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {mutation.isPending ? 'Saving…' : definition ? 'Save changes' : 'Create shift'}
          </button>
        </>
      }
    >
      <form
        id="shift-definition-form"
        className="space-y-4"
        onSubmit={(event) => { event.preventDefault(); setError(''); mutation.mutate(); }}
      >
        {error && <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Field label="Code" required hint="Short identifier, e.g. MORNING">
            <input required value={form.code} onChange={set('code')} className={inputClass} />
          </Field>
          <Field label="Name" required>
            <input required value={form.name} onChange={set('name')} className={inputClass} />
          </Field>
          <Field label="Start time" required>
            <input required type="time" value={form.startTime} onChange={set('startTime')} className={inputClass} />
          </Field>
          <Field label="End time" required hint="Earlier than start = crosses midnight">
            <input required type="time" value={form.endTime} onChange={set('endTime')} className={inputClass} />
          </Field>
        </div>
      </form>
    </Modal>
  );
}

function AssignShiftModal({ definitions, staff, onClose }) {
  const queryClient = useQueryClient();
  const [form, setForm] = useState({ userId: '', shiftDefinitionId: '', shiftDate: '', notes: '' });
  const [error, setError] = useState('');
  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const mutation = useMutation({
    mutationFn: () =>
      assignStaffShift(undefined, {
        userId: form.userId,
        shiftDefinitionId: form.shiftDefinitionId,
        shiftDate: form.shiftDate,
        notes: form.notes || undefined,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'week-schedule'] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
      onClose();
    },
    onError: (err) => setError(err?.message || 'Unable to assign the shift.'),
  });

  const activeDefinitions = definitions.filter((definition) => definition.status !== 'INACTIVE');

  return (
    <Modal
      title="Assign duty"
      description="Schedule a staff member for a shift on a date."
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose} className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">
            Cancel
          </button>
          <button
            type="submit"
            form="assign-shift-form"
            disabled={mutation.isPending}
            className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {mutation.isPending ? 'Assigning…' : 'Assign'}
          </button>
        </>
      }
    >
      <form id="assign-shift-form" className="space-y-4" onSubmit={(event) => { event.preventDefault(); setError(''); mutation.mutate(); }}>
        {error && <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
        <Field label="Staff member" required>
          <select required value={form.userId} onChange={set('userId')} className={inputClass}>
            <option value="">Select staff</option>
            {staff.map((member) => (
              <option key={member.id} value={member.id}>{member.firstName} {member.lastName}</option>
            ))}
          </select>
        </Field>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Field label="Shift" required>
            <select required value={form.shiftDefinitionId} onChange={set('shiftDefinitionId')} className={inputClass}>
              <option value="">Select shift</option>
              {activeDefinitions.map((definition) => (
                <option key={definition.id} value={definition.id}>
                  {definition.name} ({definition.startTime}–{definition.endTime})
                </option>
              ))}
            </select>
          </Field>
          <Field label="Date" required>
            <input required type="date" value={form.shiftDate} onChange={set('shiftDate')} className={inputClass} />
          </Field>
        </div>
        <Field label="Notes">
          <textarea value={form.notes} onChange={set('notes')} rows={2} className={inputClass} />
        </Field>
      </form>
    </Modal>
  );
}

export default function ShiftsPage() {
  const queryClient = useQueryClient();
  const { selectedBranch } = useSession();
  const [weekStart, setWeekStart] = useState(() => toWeekStart(new Date()));
  const [definitionModal, setDefinitionModal] = useState(undefined); // undefined = closed
  const [assignOpen, setAssignOpen] = useState(false);
  const [deactivateTarget, setDeactivateTarget] = useState(null);
  const [cancelTarget, setCancelTarget] = useState(null);
  const [error, setError] = useState('');

  const definitions = useQuery({
    queryKey: ['hospital-admin', 'shift-definitions', selectedBranch],
    queryFn: () => listShiftDefinitions(selectedBranch || undefined),
  });
  const schedule = useQuery({
    queryKey: ['hospital-admin', 'week-schedule', selectedBranch, weekStart],
    queryFn: () => getStaffWeekSchedule({ branchId: selectedBranch || undefined, weekStart }),
  });
  const staff = useQuery({
    queryKey: ['hospital-admin', 'shift-staff'],
    queryFn: () => getStaffDirectory({ page: 0, size: 100 }),
  });

  const deactivateMutation = useMutation({
    mutationFn: (definitionId) => deactivateShiftDefinition(definitionId),
    onSuccess: () => {
      setDeactivateTarget(null);
      setError('');
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'shift-definitions'] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'week-schedule'] });
    },
    onError: (err) => setError(err?.message || 'Unable to deactivate the shift.'),
  });

  const cancelMutation = useMutation({
    mutationFn: (shiftId) => cancelStaffShift(shiftId),
    onSuccess: () => {
      setCancelTarget(null);
      setError('');
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'week-schedule'] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
    },
    onError: (err) => setError(err?.message || 'Unable to cancel the duty.'),
  });

  const shiftWeek = (offset) => {
    const date = new Date(`${weekStart}T00:00:00`);
    date.setDate(date.getDate() + offset * 7);
    setWeekStart(toWeekStart(date));
  };

  const definitionsData = definitions.data || [];
  const scheduleData = schedule.data;
  const shifts = scheduleData?.shifts || [];
  const staffRows = staff.data?.content || [];

  return (
    <div className="space-y-5">
      <PageHead
        title="Duty & Shifts"
        subtitle="Shift definitions and the weekly duty roster for your branch."
        actions={
          <>
            <button
              type="button"
              onClick={() => { setError(''); setDefinitionModal(null); }}
              className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50"
            >
              <Plus size={15} />
              New shift
            </button>
            <button
              type="button"
              onClick={() => { setError(''); setAssignOpen(true); }}
              className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
            >
              <CalendarPlus size={15} />
              Assign duty
            </button>
          </>
        }
      />

      {error && !deactivateTarget && !cancelTarget && (
        <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
      )}

      <Panel
        title="Shift definitions"
        description="Configurable shifts available for scheduling"
        actions={
          <button type="button" onClick={() => definitions.refetch()} aria-label="Refresh shifts" className="rounded-lg p-1.5 text-slate-500 hover:bg-slate-100">
            <RefreshCw size={15} className={definitions.isFetching ? 'animate-spin' : ''} />
          </button>
        }
      >
        {definitions.isLoading && <LoadingState label="Loading shifts…" />}
        {definitions.isError && <ErrorState message={definitions.error?.message || 'Unable to load shifts.'} onRetry={() => definitions.refetch()} />}
        {!definitions.isLoading && !definitions.isError && definitionsData.length === 0 && (
          <EmptyState title="No shift definitions" hint="Create your first shift to start scheduling duties." />
        )}
        {definitionsData.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Shift</th>
                  <th className="px-4 py-2.5">Code</th>
                  <th className="px-4 py-2.5">Time</th>
                  <th className="px-4 py-2.5">Status</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {definitionsData.map((definition) => (
                  <tr key={definition.id} className="border-b border-slate-100 last:border-0">
                    <td className="px-4 py-3 font-medium text-slate-900">{definition.name}</td>
                    <td className="px-4 py-3 text-slate-600">{definition.code}</td>
                    <td className="px-4 py-3 text-slate-700">
                      <Timer size={13} className="mr-1 inline text-slate-400" />
                      {definition.startTime}–{definition.endTime}
                      {definition.crossesMidnight && <span className="ml-1 text-xs text-amber-600">(overnight)</span>}
                    </td>
                    <td className="px-4 py-3"><Badge status={definition.status === 'ACTIVE' ? 'ACTIVE' : 'DISABLED'} /></td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-1.5">
                        <button
                          type="button"
                          onClick={() => { setError(''); setDefinitionModal(definition); }}
                          className="rounded-lg border border-slate-300 px-2.5 py-1 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                        >
                          Edit
                        </button>
                        {definition.status === 'ACTIVE' && (
                          <button
                            type="button"
                            onClick={() => { setError(''); setDeactivateTarget(definition); }}
                            className="rounded-lg border border-red-300 px-2.5 py-1 text-xs font-semibold text-red-700 hover:bg-red-50"
                          >
                            Deactivate
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>

      <Panel
        title="Weekly roster"
        description={scheduleData ? `${formatDate(scheduleData.weekStart)} — ${formatDate(scheduleData.weekEnd)}` : 'Duty assignments for the selected week'}
        actions={
          <div className="flex items-center gap-2">
            <button type="button" onClick={() => shiftWeek(-1)} aria-label="Previous week" className="rounded-lg border border-slate-300 px-2 py-1 text-xs font-semibold text-slate-600 hover:bg-slate-50">
              ← Prev
            </button>
            <button type="button" onClick={() => setWeekStart(toWeekStart(new Date()))} className="rounded-lg border border-slate-300 px-2 py-1 text-xs font-semibold text-slate-600 hover:bg-slate-50">
              This week
            </button>
            <button type="button" onClick={() => shiftWeek(1)} aria-label="Next week" className="rounded-lg border border-slate-300 px-2 py-1 text-xs font-semibold text-slate-600 hover:bg-slate-50">
              Next →
            </button>
          </div>
        }
      >
        {schedule.isLoading && <LoadingState label="Loading roster…" />}
        {schedule.isError && <ErrorState message={schedule.error?.message || 'Unable to load the roster.'} onRetry={() => schedule.refetch()} />}
        {!schedule.isLoading && !schedule.isError && shifts.length === 0 && (
          <EmptyState title="No duties this week" hint="Assign a duty to build the roster." />
        )}
        {shifts.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Staff</th>
                  <th className="px-4 py-2.5">Shift</th>
                  <th className="px-4 py-2.5">Date</th>
                  <th className="px-4 py-2.5">Window</th>
                  <th className="px-4 py-2.5">Status</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {shifts.map((shift) => (
                  <tr key={shift.id} className="border-b border-slate-100 last:border-0">
                    <td className="px-4 py-3 font-medium text-slate-900">{shift.staffName || '—'}</td>
                    <td className="px-4 py-3 text-slate-700">{shift.shiftName || shift.shiftCode}</td>
                    <td className="px-4 py-3 text-slate-700">{formatDate(shift.shiftDate)}</td>
                    <td className="px-4 py-3 text-xs text-slate-500">
                      {formatDateTime(shift.startAt)} → {formatDateTime(shift.endAt)}
                    </td>
                    <td className="px-4 py-3"><Badge status={shift.status} /></td>
                    <td className="px-4 py-3 text-right">
                      {['SCHEDULED', 'ACTIVE'].includes(shift.status) && (
                        <button
                          type="button"
                          onClick={() => { setError(''); setCancelTarget(shift); }}
                          className="inline-flex items-center gap-1 rounded-lg border border-red-300 px-2.5 py-1 text-xs font-semibold text-red-700 hover:bg-red-50"
                        >
                          <CalendarX size={12} />
                          Cancel
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>

      {definitionModal !== undefined && (
        <DefinitionForm
          definition={definitionModal}
          branchId={selectedBranch}
          onClose={() => setDefinitionModal(undefined)}
        />
      )}
      {assignOpen && (
        <AssignShiftModal definitions={definitionsData} staff={staffRows} onClose={() => setAssignOpen(false)} />
      )}
      <ConfirmDialog
        open={Boolean(deactivateTarget)}
        danger
        title="Deactivate shift"
        message={deactivateTarget ? `${deactivateTarget.name} will no longer be available for new assignments.` : ''}
        confirmLabel="Deactivate"
        busy={deactivateMutation.isPending}
        error={error}
        onConfirm={() => deactivateMutation.mutate(deactivateTarget.id)}
        onCancel={() => { if (!deactivateMutation.isPending) { setDeactivateTarget(null); setError(''); } }}
      />
      <ConfirmDialog
        open={Boolean(cancelTarget)}
        danger
        title="Cancel duty"
        message={cancelTarget ? `Duty for ${cancelTarget.staffName || 'this staff member'} on ${formatDate(cancelTarget.shiftDate)} will be cancelled.` : ''}
        confirmLabel="Cancel duty"
        busy={cancelMutation.isPending}
        error={error}
        onConfirm={() => cancelMutation.mutate(cancelTarget.id)}
        onCancel={() => { if (!cancelMutation.isPending) { setCancelTarget(null); setError(''); } }}
      />
    </div>
  );
}
