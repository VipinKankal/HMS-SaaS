import { Box, Card, Stack, Typography } from '@mui/material';

export function OwnerKpiCards({ items }) {
  return (
    <Box
      sx={{
        display: 'grid',
        gridTemplateColumns: { xs: 'repeat(2,minmax(0,1fr))', md: 'repeat(4,minmax(0,1fr))' },
        gap: { xs: 1.5, md: 2.5 },
        mb: 3,
      }}
    >
      {items.map(({ label, value, icon: Icon, hint, color = '#168B83' }) => (
        <Card key={label} sx={{ p: { xs: 2, md: 3 }, border: '1px solid', borderColor: 'divider' }}>
          <Stack direction="row" alignItems="center" justifyContent="space-between" gap={1}>
            <Typography variant="body2" color="text.secondary">
              {label}
            </Typography>
            <Box sx={{ color, flexShrink: 0 }}>
              <Icon size={22} />
            </Box>
          </Stack>
          <Typography variant="h3" sx={{ my: 1 }}>
            {value}
          </Typography>
          <Typography variant="caption" color="text.secondary">
            {hint}
          </Typography>
        </Card>
      ))}
    </Box>
  );
}
