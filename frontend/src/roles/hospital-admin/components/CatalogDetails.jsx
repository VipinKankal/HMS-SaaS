import { Link, useParams } from 'react-router-dom';

import { Box, Button } from '@mui/material';

import { read } from '../services/adminService';
import { catalogs } from '../schemas/catalogSchema';
import { useAdminQuery } from '../hooks/useAdminQuery';
import { catalogReadiness } from '../services/readiness';
import { catalogPath } from '../constants/catalogRoutes';
import { catalogList } from '../services/catalogService';
import { AdminPage, QueryState, DetailsSection } from './AdminPage';
import { catalogRecord } from '../services/catalogService';

export function CatalogDetails({ kind }) {
  const { id } = useParams();
  const context = { catalogs: { wards: [], rooms: [] } };
  const relatedQuery = useAdminQuery(
    ['catalog-related-refs', kind],
    async (ctx) => {
      if (kind === 'rooms') {
        const wards = await catalogList(ctx.api, ctx.session, ctx.branch, 'wards');
        return { catalogs: { wards, rooms: [] } };
      }
      if (kind === 'beds') {
        const rooms = await catalogList(ctx.api, ctx.session, ctx.branch, 'rooms');
        return { catalogs: { wards: [], rooms } };
      }
      return context;
    },
    undefined,
    Boolean(id && ['rooms', 'beds'].includes(kind))
  );
  const refData = relatedQuery.data || context;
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
        {query.data && (
          <DetailsSection
            title="Catalog Readiness"
            value={catalogReadiness(refData, kind, query.data)}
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
