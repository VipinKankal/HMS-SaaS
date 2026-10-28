import React from 'react';
import { Link, useParams, useNavigate } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { zodResolver } from '@hookform/resolvers/zod';
import { usePricing } from '../context/PricingContext';
import { money } from '../data/seed';
import { Card, Field, Status } from '../components/UI';
const schema = z.object({
  price: z.coerce.number().min(0),
  effective: z.iso.date(),
  reason: z.string().trim().min(3),
});
export function ItemDetails() {
  const { id } = useParams();
  const { items } = usePricing();
  const x = items.find((t) => t.id === Number(id));
  if (!x) return <Card title="Not found">Item does not exist</Card>;
  return (
    <>
      <div className="page-title">
        <h1>{x.name}</h1>
        <Link className="btn" to="edit">
          {x.price === null ? 'Set Price' : 'Revise Price'}
        </Link>
      </div>
      <Card title="Laboratory Tariff Details">
        <div className="details">
          <span>Code</span>
          <strong>{x.code}</strong>
          <span>Category</span>
          <strong>{x.category}</strong>
          <span>Type</span>
          <strong>{x.type}</strong>
          <span>Branch</span>
          <strong>{x.branch}</strong>
          <span>Current Price</span>
          <strong>{money(x.price)}</strong>
          <span>Effective Date</span>
          <strong>{x.effective || 'Not configured'}</strong>
          <span>Version</span>
          <strong>V{x.version}</strong>
          <span>Status</span>
          <Status active={x.price !== null} />
        </div>
        <p className="note">
          Past invoices must retain their original tariff snapshots when connected to the production
          backend.
        </p>
      </Card>
    </>
  );
}
export function EditItem() {
  const { id } = useParams();
  const navigate = useNavigate();
  const { items, revise } = usePricing();
  const x = items.find((t) => t.id === Number(id));
  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm({
    resolver: zodResolver(schema),
    defaultValues: { price: x?.price ?? '', effective: '', reason: '' },
  });
  const [error, setError] = React.useState('');
  if (!x) return <p>Item not found</p>;
  const save = (data) => {
    try {
      revise(x.id, data.price, data.effective, data.reason);
      navigate('/laboratory/item/' + id);
    } catch (e) {
      setError(e.message);
    }
  };
  return (
    <>
      <div className="page-title">
        <h1>{x.price === null ? 'Initial Price Setup' : 'Create New Price Version'}</h1>
      </div>
      <Card title={`${x.name} · ${x.branch}`}>
        <p>
          Current price: <strong>{money(x.price)}</strong>
        </p>
        <form className="form" onSubmit={handleSubmit(save)}>
          <Field label="New Price (₹)">
            <input type="number" step="0.01" min="0" {...register('price')} />
          </Field>
          <Field label="Effective Date">
            <input type="date" {...register('effective')} />
          </Field>
          <Field label="Reason for Revision">
            <textarea rows="4" {...register('reason')} />
          </Field>
          {Object.entries(errors).map(([k, v]) => (
            <p className="error" key={k}>
              {k}: {v.message}
            </p>
          ))}
          {error && <p className="error">{error}</p>}
          <p className="note">
            Future-dated versions appear in Scheduled Changes. This demo does not automatically
            activate them.
          </p>
          <div className="actions">
            <button className="btn" type="submit">
              Save Price Version
            </button>
            <button className="btn secondary" type="button" onClick={() => navigate(-1)}>
              Cancel
            </button>
          </div>
        </form>
      </Card>
    </>
  );
}
