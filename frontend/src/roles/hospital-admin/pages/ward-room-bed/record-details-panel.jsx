'use client';

import {
  BedDouble,
  Building2,
  ChevronRight,
  ClipboardList,
  Edit3,
  FileText,
  ShieldCheck,
  Trash2,
  X,
} from 'lucide-react';
export function RecordDetailsPanel({
  kind,
  record,
  wards,
  rooms,
  beds,
  onClose,
  onEdit,
  onStatus,
  onRemove,
}) {
  const title = kind[0].toUpperCase() + kind.slice(1);
  const Icon = kind === 'ward' ? Building2 : kind === 'room' ? ClipboardList : BedDouble;
  const ward = kind === 'ward' ? record : wards.find((item) => item.id === record.wardId);
  const room =
    kind === 'room'
      ? record
      : kind === 'bed'
        ? rooms.find((item) => item.id === record.roomId)
        : undefined;
  const roomBeds = kind === 'room' ? beds.filter((bed) => bed.roomId === record.id) : [];
  const bedStats = roomBeds.reduce(
    (counts, bed) => {
      counts[bed.occupancy] += 1;
      return counts;
    },
    {
      Available: 0,
      Occupied: 0,
      Reserved: 0,
      Maintenance: 0,
    }
  );
  const displayType = record.type === 'Other' ? record.customType : record.type;
  const entries =
    kind === 'ward'
      ? [
          {
            label: 'Ward code',
            value: record.code,
          },
          {
            label: 'Ward name',
            value: record.name,
          },
          {
            label: 'Ward type',
            value: displayType,
          },
          {
            label: 'Description',
            value: record.description || 'No description provided',
          },
          {
            label: 'Total rooms',
            value: rooms.filter((item) => item.wardId === record.id).length,
          },
          {
            label: 'Total beds',
            value: beds.filter((item) => item.wardId === record.id).length,
          },
          {
            label: 'Configuration status',
            value: <StatusPill status={record.status} />,
          },
        ]
      : kind === 'room'
        ? [
            {
              label: 'Room code',
              value: record.code,
            },
            {
              label: 'Room number / name',
              value: record.name,
            },
            {
              label: 'Ward',
              value: ward?.name ?? '—',
            },
            {
              label: 'Room type',
              value: displayType,
            },
            {
              label: 'Room capacity',
              value: `${record.capacity} beds`,
            },
            {
              label: 'Description',
              value: record.description || 'No description provided',
            },
            {
              label: 'Configuration status',
              value: <StatusPill status={record.status} />,
            },
          ]
        : [
            {
              label: 'Bed code',
              value: record.code,
            },
            {
              label: 'Bed number / name',
              value: record.name,
            },
            {
              label: 'Ward',
              value: ward?.name ?? '—',
            },
            {
              label: 'Room',
              value: room?.name ?? '—',
            },
            {
              label: 'Bed type',
              value: displayType,
            },
            {
              label: 'Configuration status',
              value: <StatusPill status={record.status} />,
            },
            {
              label: 'Occupancy status',
              value: <StatusPill status={record.occupancy} />,
            },
          ];
  return (
    <div
      className="drawer-backdrop"
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      {
        <aside
          className="details-drawer"
          role="dialog"
          aria-modal="true"
          aria-labelledby="details-title"
        >
          {
            <div className="drawer-topline">
              {<span className="eyebrow">FACILITY RECORD</span>}
              {
                <button className="icon-button" onClick={onClose} aria-label="Close details">
                  {<X size={18} />}
                </button>
              }
            </div>
          }
          {
            <div className="drawer-title">
              {<div className="drawer-title-icon">{<Icon size={19} />}</div>}
              {
                <div>
                  {<h2 id="details-title">{record.name}</h2>}
                  {
                    <span>
                      {record.code}
                      {<i>·</i>}
                      {title}
                    </span>
                  }
                </div>
              }
            </div>
          }
          {
            <div className="drawer-status-row">
              {<StatusPill status={record.status} />}
              {<span className="last-updated">Preview record</span>}
            </div>
          }
          {
            <div className="drawer-section-title">
              {<span>RECORD ACTIONS</span>}
              {<span>4 available</span>}
            </div>
          }
          {
            <div className="drawer-actions">
              {
                <button
                  onClick={() =>
                    document.querySelector('.details-list')?.scrollIntoView({
                      behavior: 'smooth',
                      block: 'start',
                    })
                  }
                >
                  {
                    <span className="drawer-action-icon view-action-icon">
                      {<FileText size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>View</strong>}
                      {<small>Review record details</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
              {
                <button onClick={onEdit}>
                  {
                    <span className="drawer-action-icon edit-action-icon">
                      {<Edit3 size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>Edit</strong>}
                      {<small>Update configuration</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
              {
                <button onClick={onStatus}>
                  {
                    <span className="drawer-action-icon status-action-icon">
                      {<ShieldCheck size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>Change status</strong>}
                      {<small>Activate or deactivate</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
              {
                <button className="remove-action" onClick={onRemove}>
                  {
                    <span className="drawer-action-icon remove-action-icon">
                      {<Trash2 size={16} />}
                    </span>
                  }
                  {
                    <span>
                      {<strong>Remove</strong>}
                      {<small>Remove this {kind} record</small>}
                    </span>
                  }
                  {<ChevronRight size={15} />}
                </button>
              }
            </div>
          }
          {<div className="drawer-divider" />}
          {<div className="drawer-section-title detail-section-title">{<span>DETAILS</span>}</div>}
          {
            <div className="details-list">
              {entries.map((entry) => (
                <div className="detail-row">
                  {<span>{entry.label}</span>}
                  {<strong>{entry.value}</strong>}
                </div>
              ))}
            </div>
          }
          {kind === 'room' && (
            <div className="drawer-bed-mix">
              {<span>BED DISTRIBUTION</span>}
              {
                <div>
                  {Object.entries(bedStats).map(([name, count]) => (
                    <div>
                      {<span>{name}</span>}
                      {<strong>{count}</strong>}
                    </div>
                  ))}
                </div>
              }
            </div>
          )}
          {
            <div className="drawer-footnote">
              {<ShieldCheck size={15} />}
              {
                <span>
                  Configuration status and occupancy are managed separately. Bed occupancy remains
                  system controlled.
                </span>
              }
            </div>
          }
        </aside>
      }
    </div>
  );
}
function StatusPill({ status }) {
  return (
    <span className={`status-pill status-${status.toLowerCase()}`}>
      {<span className="status-dot" />}
      {status}
    </span>
  );
}
