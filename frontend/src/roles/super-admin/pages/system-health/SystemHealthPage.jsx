import './SystemHealthPage.css';

import { useMemo, useState, useEffect } from 'react';

import Box from '@mui/material/Box';
import Card from '@mui/material/Card';
import Chip from '@mui/material/Chip';
import Drawer from '@mui/material/Drawer';
import Button from '@mui/material/Button';
import TableRow from '@mui/material/TableRow';
import TableBody from '@mui/material/TableBody';
import TableCell from '@mui/material/TableCell';
import TableHead from '@mui/material/TableHead';
import Typography from '@mui/material/Typography';
import TableContainer from '@mui/material/TableContainer';

import { DashboardContent } from 'src/layouts/dashboard';
import { apiFetch } from 'src/services/apiClient';

import { usePageSearch } from 'src/components/search/PageSearchContext';
import { MinimalsTable } from 'src/components/common/table/MinimalsTable';

const badge = (status) => (
  <Chip
    label={status}
    size="small"
    color={status === 'Healthy' ? 'success' : status === 'Warning' ? 'warning' : 'default'}
  />
);
function SystemHealthPage() {
  const { query } = usePageSearch();
  const [selected, setSelected] = useState(null);
  const [refreshed, setRefreshed] = useState(new Date());
  const [health, setHealth] = useState('UNKNOWN');
  const [hospitals, setHospitals] = useState([]);
  useEffect(() => {
    let active = true;
    Promise.all([apiFetch('/actuator/health'), apiFetch('/api/v1/organizations?size=100')])
      .then(async ([healthResponse, hospitalsResponse]) => {
        const healthBody = await healthResponse.json().catch(() => ({}));
        const hospitalsBody = await hospitalsResponse.json().catch(() => ({}));
        if (active) {
          setHealth(healthResponse.ok ? healthBody.status || 'UP' : 'DOWN');
          setHospitals(hospitalsResponse.ok ? hospitalsBody.data?.content || [] : []);
        }
      })
      .catch(() => { if (active) setHealth('DOWN'); });
    return () => { active = false; };
  }, [refreshed]);
  const rows = useMemo(
    () =>
      hospitals
        .filter(
          (item) =>
            item.name.toLowerCase().includes(query.toLowerCase()) ||
            (item.city || '').toLowerCase().includes(query.toLowerCase())
        )
        .map((item) => ({
          ...item,
          health: health === 'UP' ? 'Healthy' : 'Warning',
          storage: 'Data unavailable', quota: 'Data unavailable', errors: 'Data unavailable',
          latency: 'Data unavailable', issues: health === 'UP' ? 0 : '—',
        })),
    [query]
  );
  return (
    <DashboardContent>
      <Box className="health-header">
        <Box>
          <Typography variant="h4">System Health</Typography>
          <Typography color="text.secondary">
            Platform, Hospital & Branch Monitoring · <b>Demo monitoring mode</b>
          </Typography>
        </Box>
        <Box className="health-controls">
          <Button variant="outlined" onClick={() => setRefreshed(new Date())}>
            Refresh snapshot
          </Button>
        </Box>
      </Box>
      <Typography variant="caption" color="text.secondary">
        Last snapshot: {refreshed.toLocaleString()} · Live backend monitoring is not configured.
      </Typography>
      <Box className="health-kpis">
        {[
          ['Platform Uptime', 'Data unavailable'],
            ['Total Hospitals', hospitals.length],
          ['Total Branches', 'Data unavailable'],
          ['Healthy Hospitals', rows.filter((item) => item.health === 'Healthy').length],
          ['Impacted Hospitals', rows.filter((item) => item.health !== 'Healthy').length],
          ['Critical Alerts', 'Not configured'],
          ['API Error Rate', 'Data unavailable'],
          ['API P95 Response Time', 'Data unavailable'],
        ].map(([label, value]) => (
          <Card key={label}>
            <Typography variant="body2" color="text.secondary">
              {label}
            </Typography>
            <Typography variant="h6">{value}</Typography>
          </Card>
        ))}
      </Box>
      <Card className="health-section">
        <Typography variant="h6">Infrastructure Resource Monitoring</Typography>
        <Typography color="text.secondary">
          CPU, JVM, database pool, disk, scheduler, notification processing and backup metrics
          require authorized backend telemetry. No values are inferred in this frontend.
        </Typography>
      </Card>
      <Card className="health-section">
        <Box className="health-table-head">
          <Typography variant="h6">Hospital & Branch Health Explorer</Typography>
        </Box>
        <TableContainer>
          <MinimalsTable sx={{ minWidth: 850 }}>
            <TableHead>
              <TableRow>
                {[
                  'Hospital',
                  'Code',
                  'Health',
                  'Storage Usage',
                  'Storage Quota',
                  'API Error Rate',
                  'API Latency',
                  'Active Issues',
                  '',
                ].map((item) => (
                  <TableCell key={item}>{item}</TableCell>
                ))}
              </TableRow>
            </TableHead>
            <TableBody>
              {rows.map((item) => (
                <TableRow hover key={item.id}>
                  <TableCell>{item.name}</TableCell>
                  <TableCell>{item.id}</TableCell>
                  <TableCell>{badge(item.health)}</TableCell>
                  <TableCell>{item.storage}</TableCell>
                  <TableCell>{item.quota}</TableCell>
                  <TableCell>{item.errors}</TableCell>
                  <TableCell>{item.latency}</TableCell>
                  <TableCell>{item.issues}</TableCell>
                  <TableCell>
                    <Button size="small" onClick={() => setSelected(item)}>
                      View Details
                    </Button>
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </MinimalsTable>
        </TableContainer>
      </Card>
      <Card className="health-section">
        <Typography variant="h6">
          Storage Intelligence · API Performance · System Problems · Core Services · Incidents
        </Typography>
        <Typography color="text.secondary">
          These read-only monitoring sections show “Data unavailable” until verified Spring Boot
          Actuator, Micrometer, storage, incident and API-performance contracts are supplied. Shared
          platform measurements are intentionally not attributed to a hospital or branch.
        </Typography>
      </Card>
      <Drawer
        anchor="right"
        open={!!selected}
        onClose={() => setSelected(null)}
        slotProps={{ paper: { sx: { width: { xs: '100%', sm: 480 }, p: 3 } } }}
      >
        {selected && (
          <>
            <Typography variant="h6">Diagnostics — {selected.name}</Typography>
            <Typography sx={{ my: 2 }}>Health: {selected.health}</Typography>
            <Typography>
              Storage: {selected.storage} / {selected.quota}
            </Typography>
            <Typography>API error rate: {selected.errors}</Typography>
            <Typography>API latency: {selected.latency}</Typography>
            <Typography sx={{ mt: 2 }} color="text.secondary">
              Branch-level telemetry and diagnostic evidence are unavailable in demo mode.
            </Typography>
            <Button sx={{ mt: 3 }} onClick={() => setSelected(null)}>
              Close
            </Button>
          </>
        )}
      </Drawer>
    </DashboardContent>
  );
}
export { SystemHealthPage };
