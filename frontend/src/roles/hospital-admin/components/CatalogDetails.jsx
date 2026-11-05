import { Link, useParams } from 'react-router-dom';

import { Box, Button } from '@mui/material';

import { read } from '../services/adminService';
import { catalogs } from '../schemas/catalogSchema';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { catalogReadiness } from '../services/readiness';
import { catalogPath } from '../constants/catalogRoutes';
import { demoSnapshot } from '../services/adminEnhancements';
import { AdminPage, QueryState, DetailsSection } from './AdminPage';
import { catalogList, catalogRecord } from '../services/catalogService';

export function CatalogDetails({ kind }) {
  const { id } = useParams();
  const snapshot = useAdminQuery(['catalog-detail-readiness'], (ctx) => demoSnapshot(ctx));
  const query = useAdminQuery(
    ['catalog-record', kind, id],
    (ctx) => catalogRecord(ctx.api, ctx.session, ctx.branch, kind, id),
    undefined,
    Boolean(id)
  );
  const related = useAdminQuery(
    ['catalog-related', kind, id],
    async (ctx) =>
      kind === 'wards'
        ? {
            rooms: (await catalogList(ctx.api, ctx.session, ctx.branch, 'rooms')).filter(
              (row) => row.wardId === id
            ),
          }
        : kind === 'rooms'
          ? {
              beds: (await catalogList(ctx.api, ctx.session, ctx.branch, 'beds')).filter(
                (row) => row.roomId === id
              ),
            }
          : { versions: await read(ctx.api, `${catalogs[kind].path}/${id}/versions`) },
    undefined,
    Boolean(id && ['wards', 'rooms', 'ipd-packages'].includes(kind))
  );
  return (
    <AdminPage
      title={`${catalogs[kind].title} Details`}
      action={
        <Box>
          <Button component={Link} to={`${catalogPath(kind)}`}>
            Back to List
          </Button>
          <Button component={Link} to={`${catalogPath(kind)}/${id}/edit`}>
            Edit Metadata
          </Button>
        </Box>
      }
    >
      <QueryState query={query}>
        {snapshot.data && query.data && (
          <DetailsSection
            title="Catalog Readiness"
            value={catalogReadiness(snapshot.data, kind, query.data)}
          />
        )}
        <DetailsSection title="Authorized Catalog Information" value={query.data} />
        {['wards', 'rooms', 'ipd-packages'].includes(kind) && (
          <QueryState query={related}>
            <DetailsSection
              title={kind === 'ipd-packages' ? 'Definition Version History' : 'Hierarchy'}
              value={related.data}
            />
          </QueryState>
        )}
      </QueryState>
    </AdminPage>
  );
}
