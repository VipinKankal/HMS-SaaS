import { merge } from 'es-toolkit';
import Box from '@mui/material/Box';
import Alert from '@mui/material/Alert';
import { useTheme } from '@mui/material/styles';
import { useBoolean } from 'minimal-shared/hooks';

import { NavMobile, NavDesktop } from './nav';
import { layoutClasses } from '../core/classes';
import { _account } from '../nav-config-account';
import { dashboardLayoutVars } from './css-vars';
import { navData } from '../nav-config-dashboard';
import { MainSection } from '../core/main-section';
import { Searchbar } from '../components/searchbar';
import { _workspaces } from '../nav-config-workspace';
import { MenuButton } from '../components/menu-button';
import { HeaderSection } from '../core/header-section';
import { LayoutSection } from '../core/layout-section';
import { ThemeToggle } from '../components/theme-toggle';
import { AccountPopover } from '../components/account-popover';
import { SessionWarning } from '../../components/SessionWarning';
import { NotificationsPopover } from '../components/notifications-popover';
import { PageSearchProvider } from '../../components/search/PageSearchContext';

function DashboardLayout({
  sx,
  cssVars,
  children,
  slotProps,
  layoutQuery = 'lg',
  navData: navigationData = navData,
  hideWorkspaces = false,
  navLogoGap = 0,
  notificationControl,
  searchControl,
  accountControl,
}) {
  const theme = useTheme();
  const { value: open, onFalse: onClose, onTrue: onOpen } = useBoolean();
  const renderHeader = () => {
    const headerSlotProps = {
      container: {
        maxWidth: false,
      },
    };
    const headerSlots = {
      topArea: (
        <Alert severity="info" sx={{ display: 'none', borderRadius: 0 }}>
          This is an info Alert.
        </Alert>
      ),
      leftArea: (
        <>
          {/** @slot Nav mobile */}
          <MenuButton
            onClick={onOpen}
            sx={{ mr: 1, ml: -1, [theme.breakpoints.up(layoutQuery)]: { display: 'none' } }}
          />
          <NavMobile
            data={navigationData}
            open={open}
            onClose={onClose}
            workspaces={_workspaces}
            slots={{ hideWorkspaces, navLogoGap }}
          />
        </>
      ),
      rightArea: (
        <Box sx={{ display: 'flex', alignItems: 'center', gap: { xs: 0, sm: 0.75 } }}>
          {/** @slot Searchbar */}
          <Searchbar />
          {searchControl}

          {/** @slot Notifications popover */}
          {notificationControl ?? <NotificationsPopover />}

          <ThemeToggle />

          {/** @slot Account drawer */}
          {accountControl ?? <AccountPopover data={_account} />}
        </Box>
      ),
    };
    return (
      <HeaderSection
        disableElevation
        layoutQuery={layoutQuery}
        {...slotProps?.header}
        slots={{ ...headerSlots, ...slotProps?.header?.slots }}
        slotProps={merge(headerSlotProps, slotProps?.header?.slotProps ?? {})}
        sx={slotProps?.header?.sx}
      />
    );
  };
  const renderFooter = () => null;
  const renderMain = () => <MainSection {...slotProps?.main}>{children}</MainSection>;
  return (
    <PageSearchProvider><LayoutSection
      headerSection={renderHeader()}
      sidebarSection={
        <NavDesktop
          data={navigationData}
          layoutQuery={layoutQuery}
          workspaces={_workspaces}
          slots={{ hideWorkspaces, navLogoGap }}
        />
      }
      footerSection={renderFooter()}
      cssVars={{ ...dashboardLayoutVars(theme), ...cssVars }}
      sx={[
        {
          [`& .${layoutClasses.sidebarContainer}`]: {
            [theme.breakpoints.up(layoutQuery)]: {
              pl: 'var(--layout-nav-vertical-width)',
              transition: theme.transitions.create(['padding-left'], {
                easing: 'var(--layout-transition-easing)',
                duration: 'var(--layout-transition-duration)',
              }),
            },
          },
        },
        ...(Array.isArray(sx) ? sx : [sx]),
      ]}
    >
      {renderMain()}
      <SessionWarning />
    </LayoutSection></PageSearchProvider>
  );
}
export { DashboardLayout };
