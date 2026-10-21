import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { FileText, FileUp, RefreshCw, Trash2, BadgeCheck } from 'lucide-react';
import {
  deleteStaffDocument,
  getStaffDirectory,
  listStaffDocuments,
  uploadStaffDocument,
  verifyStaffDocument,
} from '../../../api/staff.api';
import { formatDateTime } from '../../../shared/utils/utils';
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

const CATEGORIES = [
  'QUALIFICATION',
  'PROFESSIONAL_LICENSE',
  'JOINING_DOCUMENT',
  'IDENTITY_VERIFICATION',
  'OTHER',
];

function fileToBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result).split(',').slice(1).join(','));
    reader.onerror = () => reject(new Error('Unable to read the selected file.'));
    reader.readAsDataURL(file);
  });
}

function UploadDocumentModal({ staffId, onClose }) {
  const queryClient = useQueryClient();
  const fileRef = useRef(null);
  const [form, setForm] = useState({ category: 'OTHER', title: '' });
  const [file, setFile] = useState(null);
  const [error, setError] = useState('');

  const set = (key) => (event) => setForm((prev) => ({ ...prev, [key]: event.target.value }));

  const mutation = useMutation({
    mutationFn: async () => {
      const contentBase64 = await fileToBase64(file);
      return uploadStaffDocument({
        staffId,
        category: form.category,
        title: form.title.trim() || file.name,
        fileName: file.name,
        mimeType: file.type || 'application/octet-stream',
        contentBase64,
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'documents', staffId] });
      queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
      onClose();
    },
    onError: (err) => setError(err?.message || 'Unable to upload the document.'),
  });

  return (
    <Modal
      title="Upload document"
      description="The file body is sent base64-encoded; storage paths are never exposed."
      onClose={onClose}
      footer={
        <>
          <button type="button" onClick={onClose} className="rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50">
            Cancel
          </button>
          <button
            type="submit"
            form="upload-document-form"
            disabled={mutation.isPending || !file}
            className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
          >
            {mutation.isPending ? 'Uploading…' : 'Upload'}
          </button>
        </>
      }
    >
      <form id="upload-document-form" className="space-y-4" onSubmit={(event) => { event.preventDefault(); setError(''); mutation.mutate(); }}>
        {error && <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>}
        <Field label="Category" required>
          <select required value={form.category} onChange={set('category')} className={inputClass}>
            {CATEGORIES.map((category) => (
              <option key={category} value={category}>{category.replaceAll('_', ' ')}</option>
            ))}
          </select>
        </Field>
        <Field label="Title" hint="Defaults to the file name when left blank">
          <input value={form.title} onChange={set('title')} className={inputClass} />
        </Field>
        <Field label="File" required>
          <input
            ref={fileRef}
            required
            type="file"
            onChange={(event) => setFile(event.target.files?.[0] || null)}
            className="mt-1 block w-full text-sm text-slate-600 file:mr-3 file:rounded-lg file:border-0 file:bg-slate-100 file:px-3 file:py-1.5 file:text-xs file:font-semibold file:text-slate-700 hover:file:bg-slate-200"
          />
        </Field>
        {file && (
          <p className="text-xs text-slate-500">
            {file.name} · {Math.max(1, Math.round(file.size / 1024))} KB
          </p>
        )}
      </form>
    </Modal>
  );
}

export default function DocumentsPage() {
  const queryClient = useQueryClient();
  const [staffId, setStaffId] = useState('');
  const [uploadOpen, setUploadOpen] = useState(false);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [verifyTarget, setVerifyTarget] = useState(null);
  const [verifyStatus, setVerifyStatus] = useState('VERIFIED');
  const [error, setError] = useState('');

  const staff = useQuery({
    queryKey: ['hospital-admin', 'documents-staff'],
    queryFn: () => getStaffDirectory({ page: 0, size: 100 }),
  });

  const documents = useQuery({
    queryKey: ['hospital-admin', 'documents', staffId],
    queryFn: () => listStaffDocuments(staffId),
    enabled: Boolean(staffId),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'documents', staffId] });
    queryClient.invalidateQueries({ queryKey: ['hospital-admin', 'staff-dashboard'] });
  };

  const verifyMutation = useMutation({
    mutationFn: ({ metadataId, verificationStatus }) => verifyStaffDocument(metadataId, { verificationStatus }),
    onSuccess: () => { setVerifyTarget(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to record the verification.'),
  });

  const deleteMutation = useMutation({
    mutationFn: (metadataId) => deleteStaffDocument(metadataId),
    onSuccess: () => { setDeleteTarget(null); setError(''); invalidate(); },
    onError: (err) => setError(err?.message || 'Unable to delete the document.'),
  });

  const staffRows = staff.data?.content || [];
  const rows = documents.data || [];

  return (
    <div className="space-y-5">
      <PageHead
        title="Staff Documents"
        subtitle="Upload and verify qualification, license and identity documents."
        actions={
          <button
            type="button"
            onClick={() => documents.refetch()}
            disabled={!staffId}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-50"
          >
            <RefreshCw size={15} className={documents.isFetching ? 'animate-spin' : ''} />
            Refresh
          </button>
        }
      />

      <div className="flex flex-wrap items-center gap-3">
        <label className="flex items-center gap-2 text-sm text-slate-600">
          Staff member
          <select
            value={staffId}
            onChange={(event) => { setStaffId(event.target.value); setError(''); }}
            className={inputClass + ' mt-0 w-auto min-w-60'}
          >
            <option value="">Select staff member</option>
            {staffRows.map((member) => (
              <option key={member.id} value={member.id}>
                {member.firstName} {member.lastName} — {member.email}
              </option>
            ))}
          </select>
        </label>
        <button
          type="button"
          onClick={() => { setError(''); setUploadOpen(true); }}
          disabled={!staffId}
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-50"
        >
          <FileUp size={15} />
          Upload document
        </button>
      </div>

      {error && !deleteTarget && !verifyTarget && (
        <p role="alert" className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-800">{error}</p>
      )}

      <Panel description="Storage keys and file paths are never exposed by the API.">
        {!staffId && <EmptyState title="Select a staff member" hint="Choose a staff member above to see their documents." />}
        {staffId && documents.isLoading && <LoadingState label="Loading documents…" />}
        {staffId && documents.isError && (
          <ErrorState message={documents.error?.message || 'Unable to load documents.'} onRetry={() => documents.refetch()} />
        )}
        {staffId && !documents.isLoading && !documents.isError && rows.length === 0 && (
          <EmptyState
            title="No documents"
            hint="Upload the first document for this staff member."
            action={
              <button type="button" onClick={() => setUploadOpen(true)} className="rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700">
                Upload document
              </button>
            }
          />
        )}
        {rows.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                  <th className="px-4 py-2.5">Document</th>
                  <th className="px-4 py-2.5">Category</th>
                  <th className="px-4 py-2.5">Verification</th>
                  <th className="px-4 py-2.5">Expiry</th>
                  <th className="px-4 py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((doc) => (
                  <tr key={doc.metadataId} className="border-b border-slate-100 last:border-0">
                    <td className="px-4 py-3">
                      <p className="flex items-center gap-1.5 font-medium text-slate-900">
                        <FileText size={14} className="shrink-0 text-slate-400" />
                        {doc.title}
                      </p>
                      <p className="text-xs text-slate-500">
                        {doc.fileName}
                        {doc.fileSize ? ` · ${Math.max(1, Math.round(doc.fileSize / 1024))} KB` : ''}
                      </p>
                    </td>
                    <td className="px-4 py-3 text-slate-700">{(doc.category || '').replaceAll('_', ' ')}</td>
                    <td className="px-4 py-3">
                      <Badge status={doc.verificationStatus} />
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-500">
                      {doc.expiresAt ? (
                        <span className={doc.expired ? 'font-semibold text-red-600' : doc.expiringSoon ? 'font-semibold text-amber-600' : ''}>
                          {formatDateTime(doc.expiresAt)}
                          {doc.expired ? ' · expired' : doc.expiringSoon ? ' · expiring soon' : ''}
                        </span>
                      ) : (
                        'No expiry'
                      )}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex gap-1.5">
                        <button
                          type="button"
                          onClick={() => { setError(''); setVerifyStatus('VERIFIED'); setVerifyTarget(doc); }}
                          className="inline-flex items-center gap-1 rounded-lg border border-emerald-300 px-2.5 py-1 text-xs font-semibold text-emerald-700 hover:bg-emerald-50"
                        >
                          <BadgeCheck size={12} />
                          Verify
                        </button>
                        <button
                          type="button"
                          onClick={() => { setError(''); setVerifyStatus('REJECTED'); setVerifyTarget(doc); }}
                          className="rounded-lg border border-red-300 px-2.5 py-1 text-xs font-semibold text-red-700 hover:bg-red-50"
                        >
                          Reject
                        </button>
                        <button
                          type="button"
                          onClick={() => { setError(''); setDeleteTarget(doc); }}
                          aria-label={`Delete ${doc.title}`}
                          className="rounded-lg border border-slate-300 px-2 py-1 text-xs font-semibold text-slate-600 hover:bg-slate-50"
                        >
                          <Trash2 size={13} />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>

      {uploadOpen && staffId && <UploadDocumentModal staffId={staffId} onClose={() => setUploadOpen(false)} />}

      <ConfirmDialog
        open={Boolean(verifyTarget)}
        danger={verifyStatus === 'REJECTED'}
        title={verifyStatus === 'REJECTED' ? 'Reject document' : 'Verify document'}
        message={
          verifyTarget
            ? `${verifyTarget.title} will be marked ${verifyStatus.toLowerCase().replaceAll('_', ' ')}.`
            : ''
        }
        confirmLabel={verifyStatus === 'REJECTED' ? 'Reject' : 'Verify'}
        busy={verifyMutation.isPending}
        error={error}
        onConfirm={() => verifyMutation.mutate({ metadataId: verifyTarget.metadataId, verificationStatus: verifyStatus })}
        onCancel={() => { if (!verifyMutation.isPending) { setVerifyTarget(null); setError(''); } }}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        danger
        title="Delete document"
        message={deleteTarget ? `${deleteTarget.title} (${deleteTarget.fileName}) will be permanently removed.` : ''}
        confirmLabel="Delete"
        busy={deleteMutation.isPending}
        error={error}
        onConfirm={() => deleteMutation.mutate(deleteTarget.metadataId)}
        onCancel={() => { if (!deleteMutation.isPending) { setDeleteTarget(null); setError(''); } }}
      />
    </div>
  );
}
