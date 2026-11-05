import { Box, Button, Drawer, Typography } from '@mui/material';

export function OwnerHistoryDrawer({ open, onClose, title = 'History & Audit', entries = [] }) {
  return (
    <Drawer
      anchor="right"
      open={open}
      onClose={onClose}
      slotProps={{
        paper: {
          role: 'dialog',
          'aria-modal': true,
          'aria-labelledby': 'owner-history-title',
          sx: { width: { xs: '100%', sm: 620 }, p: 3 },
        },
      }}
    >
      <Box sx={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', mb: 2 }}>
        <Typography id="owner-history-title" variant="h6">
          {title}
        </Typography>
        <Button onClick={onClose}>Close</Button>
      </Box>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 3 }}>
        Read-only history. Local demo entries are labelled and never represent backend audit
        records.
      </Typography>
      {!entries.length && (
        <Typography color="text.secondary">
          No recorded history is available for this record.
        </Typography>
      )}
      {entries.map((entry) => (
        <Box
          key={entry.id}
          sx={{
            pl: 2,
            borderLeft: '3px solid',
            borderColor: 'divider',
            mb: 3,
            overflowWrap: 'anywhere',
          }}
        >
          <Typography variant="subtitle2">{entry.action || entry.message}</Typography>
          {Object.entries({
            Module: entry.module,
            'Record ID': entry.recordId,
            Branch: entry.branch,
            'Old Value': entry.oldValue && JSON.stringify(entry.oldValue),
            'New Value': entry.newValue && JSON.stringify(entry.newValue),
            'Changed By': entry.actor,
            'Date and Time': new Date(entry.at).toLocaleString('en-IN'),
            'Change Reason': entry.reason,
            Result: entry.result,
          })
            .filter(([, value]) => value !== undefined && value !== null)
            .map(([label, value]) => (
              <Typography variant="body2" key={label} sx={{ mt: 0.5 }}>
                <strong>{label}:</strong> {value}
              </Typography>
            ))}
        </Box>
      ))}
    </Drawer>
  );
}
