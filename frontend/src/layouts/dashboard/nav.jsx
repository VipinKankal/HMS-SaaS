import Box from '@mui/material/Box';
import ListItem from '@mui/material/ListItem';
import Collapse from '@mui/material/Collapse';
import { varAlpha } from 'minimal-shared/utils';
import { useTheme } from '@mui/material/styles';
import { useRef, useState, useEffect } from 'react';
import ListItemButton from '@mui/material/ListItemButton';
import Drawer, { drawerClasses } from '@mui/material/Drawer';

import { Logo } from '../../components/logo';
import { usePathname } from '../../routes/hooks';
import { RouterLink } from '../../routes/components';
import { Scrollbar } from '../../components/scrollbar';
import { NavUpgrade } from '../components/nav-upgrade';
import { WorkspacesPopover } from '../components/workspaces-popover';

function NavDesktop({ sx, data, slots, workspaces, layoutQuery }) {
  const theme = useTheme();
  return (
    <Box
      sx={{
        pt: 2.5,
        px: 2.5,
        top: 0,
        left: 0,
        height: 1,
        display: 'none',
        position: 'fixed',
        flexDirection: 'column',
        zIndex: 'var(--layout-nav-zIndex)',
        width: 'var(--layout-nav-vertical-width)',
        borderRight: `1px solid ${varAlpha(theme.vars.palette.grey['500Channel'], 0.12)}`,
        [theme.breakpoints.up(layoutQuery)]: {
          display: 'flex',
        },
        ...sx,
      }}
    >
      <NavContent data={data} slots={slots} workspaces={workspaces} />
    </Box>
  );
}
function NavMobile({ sx, data, open, slots, onClose, workspaces }) {
  const pathname = usePathname();
  const previousPathname = useRef(pathname);
  useEffect(() => {
    if (pathname !== previousPathname.current) {
      onClose();
      previousPathname.current = pathname;
    }
  }, [onClose, pathname]);
  return (
    <Drawer
      open={open}
      onClose={onClose}
      sx={{
        [`& .${drawerClasses.paper}`]: {
          pt: 2.5,
          px: 2.5,
          overflow: 'unset',
          width: 'var(--layout-nav-mobile-width)',
          ...sx,
        },
      }}
    >
      <NavContent data={data} slots={slots} workspaces={workspaces} />
    </Drawer>
  );
}
function NavContent({ data, slots, workspaces, sx }) {
  const pathname = usePathname();
  return (
    <>
      <Box sx={{ mb: slots?.navLogoGap ?? 0 }}>
        <Logo />
      </Box>

      {slots?.topArea}

      {!slots?.hideWorkspaces && <WorkspacesPopover data={workspaces} sx={{ my: 2 }} />}

      <Scrollbar fillContent>
        <Box
          component="nav"
          sx={[
            {
              display: 'flex',
              flex: '1 1 auto',
              flexDirection: 'column',
            },
            ...(Array.isArray(sx) ? sx : [sx]),
          ]}
        >
          <Box
            component="ul"
            sx={{
              gap: 0.5,
              display: 'flex',
              flexDirection: 'column',
            }}
          >
            {data.map((item) => <NavItem item={item} pathname={pathname} key={item.title} />)}
          </Box>
        </Box>
      </Scrollbar>

      {slots?.bottomArea}

      <NavUpgrade />
    </>
  );
}

function NavItem({ item, pathname }) {
  const hasChildren = Array.isArray(item.children);
  const [open, setOpen] = useState(() => hasChildren && item.children.some((child) => child.path === pathname));
  const isActived = item.path === pathname || hasChildren && item.children.some((child) => child.path === pathname);
  const buttonSx = (theme) => ({ pl: 2, py: 1, gap: 2, pr: 1.5, borderRadius: 0.75, typography: 'body2', fontWeight: 'fontWeightMedium', color: theme.vars.palette.text.secondary, minHeight: 44, ...(isActived && { fontWeight: 'fontWeightSemiBold', color: theme.vars.palette.primary.main, bgcolor: varAlpha(theme.vars.palette.primary.mainChannel, 0.08) }) });
  return <>
    <ListItem disableGutters disablePadding>
      <ListItemButton disableGutters component={hasChildren ? 'button' : RouterLink} href={hasChildren ? undefined : item.path} onClick={hasChildren ? () => setOpen((value) => !value) : undefined} sx={buttonSx}>
        <Box component="span" sx={{ width: 24, height: 24 }}>{item.icon}</Box><Box component="span" sx={{ flexGrow: 1 }}>{item.title}</Box><Box component="span">{hasChildren ? (open ? '−' : '+') : item.info}</Box>
      </ListItemButton>
    </ListItem>
    {hasChildren && <Collapse in={open} timeout="auto"><Box component="ul" sx={{ pl: 3, m: 0 }}>{item.children.map((child) => <ListItem disableGutters disablePadding key={child.path}><ListItemButton disableGutters component={RouterLink} href={child.path} sx={(theme) => ({ pl: 2, py: .75, minHeight: 36, gap: 1, borderRadius: .75, typography: 'body2', color: child.path === pathname ? theme.vars.palette.primary.main : theme.vars.palette.text.secondary })}>{child.icon && <Box component="span" sx={{ width: 18, height: 18, display: 'inline-flex', flexShrink: 0 }}>{child.icon}</Box>}{child.title}</ListItemButton></ListItem>)}</Box></Collapse>}
  </>;
}
export { NavMobile, NavContent, NavDesktop };
