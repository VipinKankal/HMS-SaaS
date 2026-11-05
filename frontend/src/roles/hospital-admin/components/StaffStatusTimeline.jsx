import { Box, Chip, Stack, Typography } from '@mui/material';

const stages = ['DRAFT', 'PENDING_REVIEW', 'APPROVED', 'INVITED', 'ACCEPTED', 'PROVISIONING_PENDING', 'ACCESS_READY', 'ACTIVE'];
const labels = { PENDING_REVIEW: 'Review', PROVISIONING_PENDING: 'Provisioning Pending', ACCESS_READY: 'Access Ready' };

export function StaffStatusTimeline({ status = 'DRAFT' }) {
  const current = Math.max(0, stages.indexOf(status));
  return <Stack className="staff-status-timeline" direction={{ xs: 'column', md: 'row' }} spacing={1} sx={{ my: 2 }}>
    {stages.map((stage, index) => <Box key={stage} sx={{ flex: 1, minWidth: 90 }}>
      <Chip size="small" color={index < current ? 'success' : index === current ? 'primary' : 'default'} label={labels[stage] || stage.replaceAll('_', ' ')} />
      <Typography variant="caption" display="block" color="text.secondary">{index < current ? 'Completed' : index === current ? 'Current' : 'Pending'}</Typography>
    </Box>)}
  </Stack>;
}
