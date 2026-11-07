import { Search } from 'lucide-react';
import { useState, useEffect } from 'react';
import {
  Chip,
  Alert,
  Table,
  Button,
  Dialog,
  MenuItem,
  TableRow,
  TextField,
  TableBody,
  TableCell,
  TableHead,
  DialogTitle,
  Autocomplete,
  DialogActions,
  DialogContent,
  TableContainer,
  TableSortLabel,
  TablePagination,
} from '@mui/material';

import { useDemo } from '../context/DemoContext';
import { stamp, person } from '../utils/display';

export function Page({ title, subtitle, action, children, className = '' }) {
  useEffect(() => {
    const previous = document.title;
    document.title = `${title} | City Care Hospital • Receptionist`;
    return () => {
      document.title = previous;
    };
  }, [title]);
  return (
    <section className={`rx-page ${className}`}>
      <div className="rx-page-heading">
        <div>
          <div className="rx-eyebrow">CITY CARE • MAIN BRANCH</div>
          <h1>{title}</h1>
          <p>{subtitle}</p>
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}
export function Panel({ title, subtitle, children, action, className = '' }) {
  return (
    <section className={`rx-panel rx-tw-relative ${className}`}>
      <div className="rx-panel-heading">
        <div>
          <h2>{title}</h2>
          {subtitle && <p>{subtitle}</p>}
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}
export function Status({ value }) {
  const color = /Completed|Paid|Available|Confirmed|Clear|Serving|Approved|Allowed/.test(value)
    ? 'success'
    : /Cancel|Missed|Blocked|unavailable|Maintenance|Restricted/.test(value)
      ? 'error'
      : /Pending|Late|Partial|Due|Waiting/.test(value)
        ? 'warning'
        : 'info';
  return <Chip size="small" color={color} variant="outlined" label={value || 'Pending'} />;
}
export function Select({ label, value, onChange, options, ...rest }) {
  return (
    <TextField
      select
      size="small"
      label={label}
      value={value}
      onChange={(e) => onChange(e.target.value)}
      {...rest}
    >
      {options.map((o) => (
        <MenuItem key={o.value ?? o} value={o.value ?? o}>
          {o.label ?? o}
        </MenuItem>
      ))}
    </TextField>
  );
}
export function PatientPicker({
  value,
  onChange,
  patients: override,
  label = 'Search existing patient • name, ID or mobile',
}) {
  const { state } = useDemo();
  const patients = override || state.patients;
  return (
    <Autocomplete
      options={patients}
      value={patients.find((p) => p.id === value) || null}
      onChange={(_, p) => onChange(p?.id || '')}
      getOptionLabel={(p) => `${p.name} • ${p.id} • ${p.mobile}`}
      isOptionEqualToValue={(a, b) => a.id === b.id}
      renderInput={(params) => <TextField {...params} size="small" label={label} />}
    />
  );
}
export function DataTable({
  rows,
  columns,
  searchLabel = 'Search records',
  initialSearch = '',
  filters,
  empty = 'No matching records. Try changing your search or filters.',
}) {
  const [query, setQuery] = useState(initialSearch);
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(10);
  const [sort, setSort] = useState({ key: '', direction: 'asc' });
  const filtered = rows.filter((r) =>
    Object.values(r).some(
      (v) => typeof v !== 'object' && String(v).toLowerCase().includes(query.toLowerCase())
    )
  );
  const ordered = sort.key
    ? [...filtered].sort((a, b) => {
        const x = a[sort.key];
        const y = b[sort.key];
        return (
          (typeof x === 'number'
            ? x - y
            : String(x ?? '').localeCompare(String(y ?? ''), undefined, { numeric: true })) *
          (sort.direction === 'asc' ? 1 : -1)
        );
      })
    : filtered;
  const safePage = Math.min(page, Math.max(0, Math.ceil(ordered.length / size) - 1));
  return (
    <>
      <div className="rx-table-tools">
        <TextField
          size="small"
          label={searchLabel}
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setPage(0);
          }}
          slotProps={{ input: { startAdornment: <Search size={17} className="rx-search-icon" /> } }}
        />
        {filters}
        <span className="rx-muted">{filtered.length} records</span>
      </div>
      <TableContainer>
        <Table size="small">
          <TableHead>
            <TableRow>
              {columns.map((c) => (
                <TableCell key={c.key}>
                  {c.sort === false ? (
                    c.label
                  ) : (
                    <TableSortLabel
                      active={sort.key === c.key}
                      direction={sort.direction}
                      onClick={() =>
                        setSort({
                          key: c.key,
                          direction:
                            sort.key === c.key && sort.direction === 'asc' ? 'desc' : 'asc',
                        })
                      }
                    >
                      {c.label}
                    </TableSortLabel>
                  )}
                </TableCell>
              ))}
            </TableRow>
          </TableHead>
          <TableBody>
            {ordered.slice(safePage * size, safePage * size + size).map((r) => (
              <TableRow key={r.id} hover>
                {columns.map((c) => (
                  <TableCell key={c.key}>{c.render ? c.render(r) : r[c.key]}</TableCell>
                ))}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </TableContainer>
      {!ordered.length && (
        <Alert severity="info" sx={{ m: 2 }}>
          {empty}
        </Alert>
      )}
      <TablePagination
        component="div"
        count={ordered.length}
        page={safePage}
        onPageChange={(_, p) => setPage(p)}
        rowsPerPage={size}
        onRowsPerPageChange={(e) => {
          setSize(Number(e.target.value));
          setPage(0);
        }}
        rowsPerPageOptions={[10, 25, 50]}
      />
    </>
  );
}
export function Timeline({ rows = [] }) {
  return rows.length ? (
    <ol className="rx-timeline">
      {[...rows].reverse().map((r, i) => (
        <li key={r.id || i}>
          <span>{r.text}</span>
          <small>{stamp(r.at)}</small>
        </li>
      ))}
    </ol>
  ) : (
    <Alert severity="info">No activity recorded yet.</Alert>
  );
}
export function DetailDialog({ title, open, onClose, children, actions }) {
  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="md" className="rx-dialog">
      <DialogTitle>{title}</DialogTitle>
      <DialogContent dividers>{children}</DialogContent>
      <DialogActions>
        {actions}
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
export function CorrectionDialog({ record, onClose }) {
  const { act } = useDemo();
  const [reason, setReason] = useState('');
  return (
    <DetailDialog
      open={!!record}
      title="Correction / refund request"
      onClose={onClose}
      actions={
        <Button
          variant="contained"
          onClick={async () => {
            if (await act('correction', { id: record.id, patientId: record.patientId, reason }))
              onClose();
          }}
        >
          Submit for review
        </Button>
      }
    >
      <Alert severity="info" sx={{ mb: 2 }}>
        Requests are reviewed by authorized staff. Original records remain unchanged.
      </Alert>
      <TextField
        label="Reason and requested correction"
        multiline
        rows={4}
        fullWidth
        value={reason}
        onChange={(e) => setReason(e.target.value)}
      />
    </DetailDialog>
  );
}
export function PatientLabel({ id }) {
  const { state } = useDemo();
  return (
    <span>
      <strong>{person(state, id)}</strong>
      <small className="rx-subline">{id}</small>
    </span>
  );
}
