import { Iconify } from 'src/components/iconify';
import IconButton from '@mui/material/IconButton';

function MenuButton({ sx, ...other }) {
  return (
    <IconButton sx={sx} {...other}>
      <Iconify icon="custom:menu-duotone" width={24} />
    </IconButton>
  );
}
export { MenuButton };
