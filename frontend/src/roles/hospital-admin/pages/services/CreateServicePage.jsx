import { Link } from 'react-router-dom';
import { Box, Button, Card, Stack, Typography } from '@mui/material';

import { AdminPage } from '../../components/AdminPage';

const categories = [
  ['Laboratory', '/hospital-admin/laboratory-tests/add', 'Tests, samples, containers and report configuration'],
  ['Radiology', '/hospital-admin/radiology-services/add', 'Imaging modality, body parts and reporting'],
  ['IPD Packages', '/hospital-admin/ipd-packages/add', 'Package duration, included services and terms'],
  ['Ward / Room / Bed', '/hospital-admin/ward-room-bed/wards/add', 'Create the ward hierarchy; rooms and beds follow it'],
];

export default function CreateServicePage() {
  return (
    <AdminPage title="Create Service" description="Choose one of the four approved service categories.">
      <Box sx={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit,minmax(240px,1fr))', gap: 2 }}>
        {categories.map(([title, path, description]) => (
          <Card key={title} sx={{ p: 3 }}>
            <Typography variant="h6">{title}</Typography>
            <Typography color="text.secondary" sx={{ minHeight: 52, mt: 1 }}>{description}</Typography>
            <Stack direction="row" justifyContent="flex-end" sx={{ mt: 2 }}>
              <Button component={Link} variant="contained" to={path}>Continue</Button>
            </Stack>
          </Card>
        ))}
      </Box>
    </AdminPage>
  );
}
