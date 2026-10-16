import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button } from '../components/Button';
import { Input } from '../components/Input';
import { Select } from '../components/Select';
import { useSession } from '../hooks/useSession';
import { companyService } from '../services/company';

const initialForm = {
  name: '',
  legalName: '',
  code: '',
  email: '',
  phone: '',
  country: 'India',
  timezone: 'Asia/Kolkata',
  currencyCode: 'INR',
  status: 'ACTIVE',
};

export default function CompanyManagement() {
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState(initialForm);
  const [message, setMessage] = useState('');
  const queryClient = useQueryClient();
  const { roles } = useSession();
  const canCreateCompany = roles.includes('SUPER_ADMIN');

  const companiesQuery = useQuery({
    queryKey: ['companies'],
    queryFn: () => companyService.list({ page: 0, size: 20 }),
  });

  const createCompany = useMutation({
    mutationFn: companyService.create,
    onSuccess: (company) => {
      queryClient.invalidateQueries({ queryKey: ['companies'] });
      setForm(initialForm);
      setShowForm(false);
      setMessage(`${company.name} has been created.`);
    },
  });

  const updateField = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const submit = (event) => {
    event.preventDefault();
    setMessage('');
    createCompany.mutate({
      ...form,
      code: form.code.trim().toUpperCase(),
      currencyCode: form.currencyCode.trim().toUpperCase(),
    });
  };

  const companies = companiesQuery.data?.content ?? [];
  const errorMessage = companiesQuery.error?.message || createCompany.error?.message;

  return (
    <section className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">SaaS Companies</h1>
          <p className="mt-1 text-sm text-slate-600">
            Platform companies own organizations, branches, plans, and subscriptions.
          </p>
        </div>
        {canCreateCompany && (
          <Button variant="primary" onClick={() => setShowForm((visible) => !visible)}>
            {showForm ? 'Close form' : 'Create company'}
          </Button>
        )}
      </div>

      {canCreateCompany && showForm && (
        <form
          className="grid gap-4 rounded-lg border border-slate-200 bg-white p-6 md:grid-cols-2"
          onSubmit={submit}
        >
          <Input
            label="Company name"
            name="name"
            value={form.name}
            onChange={updateField}
            required
          />
          <Input
            label="Company code"
            name="code"
            value={form.code}
            onChange={updateField}
            maxLength="50"
            required
          />
          <Input
            label="Legal name"
            name="legalName"
            value={form.legalName}
            onChange={updateField}
          />
          <Input
            label="Email"
            name="email"
            type="email"
            value={form.email}
            onChange={updateField}
            required
          />
          <Input label="Phone" name="phone" value={form.phone} onChange={updateField} />
          <Input label="Country" name="country" value={form.country} onChange={updateField} />
          <Input
            label="Timezone"
            name="timezone"
            value={form.timezone}
            onChange={updateField}
            required
          />
          <Input
            label="Currency"
            name="currencyCode"
            value={form.currencyCode}
            onChange={updateField}
            maxLength="3"
            required
          />
          <Select
            label="Status"
            options={[
              { value: 'ACTIVE', label: 'Active' },
              { value: 'INACTIVE', label: 'Inactive' },
            ]}
            value={form.status}
            onChange={(status) => setForm((current) => ({ ...current, status }))}
          />
          <div className="flex items-end justify-end gap-3">
            <Button type="button" variant="secondary" onClick={() => setShowForm(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" disabled={createCompany.isPending}>
              {createCompany.isPending ? 'Creating…' : 'Create company'}
            </Button>
          </div>
        </form>
      )}

      {message && (
        <p className="rounded-md bg-emerald-50 px-4 py-3 text-sm text-emerald-800">{message}</p>
      )}
      {errorMessage && (
        <p className="rounded-md bg-red-50 px-4 py-3 text-sm text-red-800">{errorMessage}</p>
      )}

      <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
        <table className="min-w-full divide-y divide-slate-200">
          <thead className="bg-slate-50">
            <tr>
              <th className="px-4 py-3 text-left text-xs font-medium uppercase text-slate-500">
                Company
              </th>
              <th className="px-4 py-3 text-left text-xs font-medium uppercase text-slate-500">
                Code
              </th>
              <th className="px-4 py-3 text-left text-xs font-medium uppercase text-slate-500">
                Email
              </th>
              <th className="px-4 py-3 text-left text-xs font-medium uppercase text-slate-500">
                Timezone
              </th>
              <th className="px-4 py-3 text-left text-xs font-medium uppercase text-slate-500">
                Status
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-200">
            {companiesQuery.isLoading && (
              <tr>
                <td colSpan="5" className="px-4 py-8 text-center text-sm text-slate-500">
                  Loading companies…
                </td>
              </tr>
            )}
            {!companiesQuery.isLoading && companies.length === 0 && (
              <tr>
                <td colSpan="5" className="px-4 py-8 text-center text-sm text-slate-500">
                  No companies found.
                </td>
              </tr>
            )}
            {companies.map((company) => (
              <tr key={company.id}>
                <td className="px-4 py-3 text-sm font-medium text-slate-900">{company.name}</td>
                <td className="px-4 py-3 text-sm text-slate-600">{company.code}</td>
                <td className="px-4 py-3 text-sm text-slate-600">{company.email}</td>
                <td className="px-4 py-3 text-sm text-slate-600">{company.timezone}</td>
                <td className="px-4 py-3 text-sm">
                  <span
                    className={
                      company.status === 'ACTIVE'
                        ? 'rounded-full bg-emerald-100 px-2 py-1 text-emerald-800'
                        : 'rounded-full bg-slate-100 px-2 py-1 text-slate-700'
                    }
                  >
                    {company.status}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
