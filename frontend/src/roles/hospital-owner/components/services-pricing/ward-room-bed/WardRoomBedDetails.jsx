import BedDetails from './BedDetails';
import RoomDetails from './RoomDetails';

export default function WardRoomBedDetails({ record, branch, formatPrice }) {
  const categoryLabel =
    record.kind === 'IPD_WARD'
      ? 'Ward type'
      : record.kind === 'IPD_BED'
        ? 'Bed type'
        : 'Room configuration';

  return (
    <>
      <RoomDetails
        record={record}
        branch={branch}
        formatPrice={formatPrice}
        categoryLabel={categoryLabel}
      >
        <Detail label="Setup status" value={record.setupStatus || 'Unknown'} />
        {record.kind !== 'IPD_BED' && (
          <Detail label="Operational status" value={record.operationalStatus || 'Unknown'} />
        )}
        {record.kind === 'IPD_WARD' && (
          <>
            <Detail label="Rooms" value={record.roomCount ?? 0} />
            <Detail label="Beds" value={record.bedCount ?? 0} />
          </>
        )}
        {record.kind !== 'IPD_WARD' && record.wardName && (
          <Detail label="Ward" value={record.wardName} />
        )}
        {record.kind === 'IPD_ROOM' && record.roomNumber && (
          <Detail label="Room number" value={record.roomNumber} />
        )}
        {record.kind === 'IPD_BED' && record.roomNumber && (
          <>
            <Detail label="Room" value={record.roomNumber} />
            {record.roomCategory && (
              <Detail label="Room category" value={record.roomCategory} />
            )}
          </>
        )}
      </RoomDetails>
      {record.kind === 'IPD_BED' && (
        <BedDetails
          bed={{
            availability: record.operationalStatus || record.inventoryStatus,
            configuration: record.category,
          }}
        />
      )}
    </>
  );
}

function Detail({ label, value }) {
  return (
    <div className="detail-item">
      <span>{label}</span>
      <b>{value}</b>
    </div>
  );
}
