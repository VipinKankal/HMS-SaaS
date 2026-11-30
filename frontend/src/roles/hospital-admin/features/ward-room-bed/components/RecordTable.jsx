import { Search, BedDouble, Building2, ChevronRight, ClipboardList } from 'lucide-react';

export function RecordTable({ kind, rows, wards, rooms, beds, onOpen }) {
  if (!rows.length)
<<<<<<< HEAD
    return (
      <div className="empty-state">
        <div className="empty-icon">
          <Search size={20} />
        </div>
        <strong>
          {'No '}
          {kind}
          {' records found'}
        </strong>
        <span>Try a different search or clear your filters.</span>
      </div>
    );
  return (
    <div className="table-scroll">
      <table className="record-table">
        <thead>
          <tr>
            {kind === 'ward' ? (
              <>
                <th>Ward</th>
                <th>Ward type</th>
                <th>Rooms</th>
                <th>Beds</th>
                <th>Status</th>
                <th>
                  <span className="sr-only">Actions</span>
                </th>
              </>
            ) : kind === 'room' ? (
              <>
                <th>Room</th>
                <th>Ward</th>
                <th>Room type</th>
                <th>Capacity</th>
                <th>Bed mix</th>
                <th>Status</th>
                <th>
                  <span className="sr-only">Actions</span>
                </th>
              </>
            ) : (
              <>
                <th>Bed</th>
                <th>Ward / room</th>
                <th>Bed type</th>
                <th>Occupancy</th>
                <th>Status</th>
                <th>
                  <span className="sr-only">Actions</span>
                </th>
              </>
            )}
          </tr>
        </thead>
        <tbody>
          {rows.map((record) => {
            if (kind === 'ward') {
              const ward = record;
              const counts = wards.find((item) => item.id === ward.id);
              return (
                <tr key={ward.id}>
                  <td>
                    <div className="record-primary">
                      <span className="row-icon ward-row-icon">
                        <Building2 size={16} />
                      </span>
                      <span>
                        <strong>{ward.name}</strong>
                        <small>{ward.code}</small>
                      </span>
                    </div>
                  </td>
                  <td>
                    <TypeLabel value={ward.type === 'Other' ? ward.customType : ward.type} />
                  </td>
                  <td>{counts?.roomCount ?? 0}</td>
                  <td>
                    <strong className="numeric-strong">{counts?.bedCount ?? 0}</strong>
                  </td>
                  <td>
                    <StatusPill status={ward.status} />
                  </td>
                  <td>
                    <button className="view-action" onClick={() => onOpen(ward)}>
                      <span>View details</span>
                      <ChevronRight size={14} />
                    </button>
                  </td>
                </tr>
              );
            }
            if (kind === 'room') {
              const room = record;
              const ward = wards.find((item) => item.id === room.wardId);
              const roomBeds = beds.filter((bed) => bed.roomId === room.id);
              const stats = roomBeds.reduce(
                (acc, bed) => {
                  acc[bed.occupancy] += 1;
                  return acc;
                },
                { Available: 0, Occupied: 0, Reserved: 0, Maintenance: 0, Cleaning: 0 }
              );
              return (
                <tr key={room.id}>
                  <td>
                    <div className="record-primary">
                      <span className="row-icon room-row-icon">
                        <ClipboardList size={16} />
                      </span>
                      <span>
                        <strong>{room.name}</strong>
                        <small>{room.code}</small>
                      </span>
                    </div>
                  </td>
                  <td>
                    <span className="muted-cell">{ward?.name ?? '—'}</span>
                  </td>
                  <td>
                    <TypeLabel value={room.type === 'Other' ? room.customType : room.type} />
                  </td>
                  <td>
                    <strong className="numeric-strong">
                      {room.capacity}
                      {' beds'}
                    </strong>
                  </td>
                  <td>
                    <div className="mini-bed-mix">
                      <span className="mix-available">
                        {stats.Available}
                        {' avl'}
                      </span>
                      <span className="mix-occupied">
                        {stats.Occupied}
                        {' occ'}
                      </span>
                      {stats.Reserved > 0 && (
                        <span className="mix-reserved">
                          {stats.Reserved}
                          {' res'}
                        </span>
                      )}
                      {stats.Maintenance > 0 && (
                        <span className="mix-maintenance">
                          {stats.Maintenance}
                          {' mnt'}
                        </span>
                      )}
                      {stats.Cleaning > 0 && (
                        <span className="mix-cleaning">
                          {stats.Cleaning}
                          {' clean'}
                        </span>
                      )}
                    </div>
                  </td>
                  <td>
                    <StatusPill status={room.status} />
                  </td>
                  <td>
                    <button className="view-action" onClick={() => onOpen(room)}>
                      <span>View details</span>
                      <ChevronRight size={14} />
                    </button>
                  </td>
                </tr>
              );
            }
            const bed = record;
            const ward = wards.find((item) => item.id === bed.wardId);
            const room = rooms.find((item) => item.id === bed.roomId);
            return (
              <tr key={bed.id}>
                <td>
                  <div className="record-primary">
                    <span className="row-icon bed-row-icon">
                      <BedDouble size={16} />
                    </span>
                    <span>
                      <strong>{bed.name}</strong>
                      <small>{bed.code}</small>
                    </span>
                  </div>
                </td>
                <td>
                  <div className="hierarchy-cell">
                    <strong>{ward?.name ?? '—'}</strong>
                    <small>{room?.name ?? '—'}</small>
                  </div>
                </td>
                <td>
                  <TypeLabel
                    value={bed.type === 'Other' ? bed.customType : (bed.typeLabel ?? bed.type)}
                  />
                </td>
                <td>
                  <StatusPill status={bed.occupancy} />
                </td>
                <td>
                  <StatusPill status={bed.status} />
                </td>
                <td>
                  <button className="view-action" onClick={() => onOpen(bed)}>
                    <span>View details</span>
                    <ChevronRight size={14} />
                  </button>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}
function TypeLabel({ value }) {
  return <span className="type-label">{value}</span>;
}
function StatusPill({ status }) {
  return (
    <span className={`status-pill status-${status.toLowerCase()}`}>
      <span className="status-dot" />
      {status}
    </span>
  );
=======
    return <div className="empty-state"><div className="empty-icon"><Search size={20} /></div><strong>{"No "}{kind}{" records found"}</strong><span>Try a different search or clear your filters.</span></div>;
  return (<div className="table-scroll"><table className="record-table"><thead><tr>{kind === 'ward' ? <><th>Ward</th><th>Ward type</th><th>Rooms</th><th>Beds</th><th>Status</th><th><span className="sr-only">Actions</span></th></> : kind === 'room' ? <><th>Room</th><th>Ward</th><th>Room type</th><th>Capacity</th><th>Bed mix</th><th>Status</th><th><span className="sr-only">Actions</span></th></> : <><th>Bed</th><th>Ward / room</th><th>Bed type</th><th>Occupancy</th><th>Status</th><th><span className="sr-only">Actions</span></th></>}</tr></thead><tbody>{rows.map((record) => {
    if (kind === 'ward') {
      const ward = record;
      const counts = wards.find((item) => item.id === ward.id);
      return <tr key={ward.id}><td><div className="record-primary"><span className="row-icon ward-row-icon"><Building2 size={16} /></span><span><strong>{ward.name}</strong><small>{ward.code}</small></span></div></td><td><TypeLabel value={ward.type === 'Other' ? ward.customType : ward.type} /></td><td>{counts?.roomCount ?? 0}</td><td><strong className="numeric-strong">{counts?.bedCount ?? 0}</strong></td><td><StatusPill status={ward.status} /></td><td><button className="view-action" onClick={() => onOpen(ward)}><span>View details</span><ChevronRight size={14} /></button></td></tr>;
    }
    if (kind === 'room') {
      const room = record;
      const ward = wards.find((item) => item.id === room.wardId);
      const roomBeds = beds.filter((bed) => bed.roomId === room.id);
      const stats = roomBeds.reduce((acc, bed) => { acc[bed.occupancy] += 1; return acc; }, { Available: 0, Occupied: 0, Reserved: 0, Maintenance: 0 });
      return <tr key={room.id}><td><div className="record-primary"><span className="row-icon room-row-icon"><ClipboardList size={16} /></span><span><strong>{room.name}</strong><small>{room.code}</small></span></div></td><td><span className="muted-cell">{ward?.name ?? '—'}</span></td><td><TypeLabel value={room.type === 'Other' ? room.customType : room.type} /></td><td><strong className="numeric-strong">{room.capacity}{" beds"}</strong></td><td><div className="mini-bed-mix"><span className="mix-available">{stats.Available}{" avl"}</span><span className="mix-occupied">{stats.Occupied}{" occ"}</span>{stats.Reserved > 0 && <span className="mix-reserved">{stats.Reserved}{" res"}</span>}{stats.Maintenance > 0 && <span className="mix-maintenance">{stats.Maintenance}{" mnt"}</span>}</div></td><td><StatusPill status={room.status} /></td><td><button className="view-action" onClick={() => onOpen(room)}><span>View details</span><ChevronRight size={14} /></button></td></tr>;
    }
    const bed = record;
    const ward = wards.find((item) => item.id === bed.wardId);
    const room = rooms.find((item) => item.id === bed.roomId);
    return <tr key={bed.id}><td><div className="record-primary"><span className="row-icon bed-row-icon"><BedDouble size={16} /></span><span><strong>{bed.name}</strong><small>{bed.code}</small></span></div></td><td><div className="hierarchy-cell"><strong>{ward?.name ?? '—'}</strong><small>{room?.name ?? '—'}</small></div></td><td><TypeLabel value={bed.type === 'Other' ? bed.customType : bed.type} /></td><td><StatusPill status={bed.occupancy} /></td><td><StatusPill status={bed.status} /></td><td><button className="view-action" onClick={() => onOpen(bed)}><span>View details</span><ChevronRight size={14} /></button></td></tr>;
  })}</tbody></table></div>);
}
function TypeLabel({ value }) { return <span className="type-label">{value}</span>; }
function StatusPill({ status }) {
  return <span className={`status-pill status-${status.toLowerCase()}`}><span className="status-dot" />{status}</span>;
>>>>>>> dfea62df4fa3d3e08cc08be8b57db84846522548
}
