import './BedIpdPricingPage.css';

import { useState } from 'react';
import { MenuItem, TextField } from '@mui/material';

import { PricingWorkspace } from '../../components/pricing/PricingWorkspace';

export function BedIpdPricingPage() {
  const [category, setCategory] = useState('bed');
  return <>
    <TextField select label="Service category" value={category} onChange={(event) => setCategory(event.target.value)} sx={{ m: 3, minWidth: 240 }}>
      <MenuItem value="ward">Wards</MenuItem>
      <MenuItem value="room">Rooms</MenuItem>
      <MenuItem value="bed">Beds</MenuItem>
    </TextField>
    <PricingWorkspace key={category} module={category} />
  </>;
}
