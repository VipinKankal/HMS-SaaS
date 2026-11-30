import { Fragment, useState } from 'react';

export default function WardRoomTable({ records, renderRow }) {
  const [expandedWardIds, setExpandedWardIds] = useState(() => new Set());
  const wards = records.filter((record) => record.kind === 'IPD_WARD');
  const wardIds = new Set(wards.map((ward) => ward.serviceId));
  const rooms = records.filter((record) => record.kind === 'IPD_ROOM');
  const roomWardIds = new Map(rooms.map((room) => [room.serviceId, room.wardId]));
  const ungroupedRecords = records.filter(
    (record) =>
      record.kind !== 'IPD_WARD' &&
      (record.kind === 'IPD_ROOM'
        ? !record.wardId || !wardIds.has(record.wardId)
        : !record.wardId || !wardIds.has(record.wardId))
  );

  const toggleWard = (wardId) => {
    setExpandedWardIds((current) => {
      const next = new Set(current);
      if (next.has(wardId)) next.delete(wardId);
      else next.add(wardId);
      return next;
    });
  };

  return (
    <tbody>
      {wards.map((ward) => {
        const wardRooms = rooms.filter((room) => room.wardId === ward.serviceId);
        const wardRoomIds = new Set(wardRooms.map((room) => room.serviceId));
        const unassignedBeds = records.filter(
          (record) =>
            record.kind === 'IPD_BED' &&
            record.wardId === ward.serviceId &&
            (!record.roomId || roomWardIds.get(record.roomId) !== ward.serviceId)
        );
        const expanded = expandedWardIds.has(ward.serviceId);

        return (
          <Fragment key={ward.code}>
            {renderRow(ward, {
              isWardSummary: true,
              expanded,
              onToggle: () => toggleWard(ward.serviceId),
            })}
            {expanded &&
              wardRooms.map((room) => (
                <Fragment key={room.code}>
                  {renderRow(room, { isChild: true, depth: 1 })}
                  {records
                    .filter(
                      (record) =>
                        record.kind === 'IPD_BED' &&
                        record.wardId === ward.serviceId &&
                        record.roomId === room.serviceId
                    )
                    .map((bed) => renderRow(bed, { isChild: true, depth: 2 }))}
                </Fragment>
              ))}
            {expanded &&
              unassignedBeds.map((bed) =>
                renderRow(bed, { isChild: true, depth: 1, unassigned: true })
              )}
          </Fragment>
        );
      })}
      {ungroupedRecords.map((record) => renderRow(record))}
    </tbody>
  );
}
