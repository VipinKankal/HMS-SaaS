import { CONFIG } from '../config-global';
import { OverviewAnalyticsView as DashboardView } from '../sections/overview/view';

function Page() {
  return (
    <>
      <title>{`Dashboard - ${CONFIG.appName}`}</title>
      <meta
        name="description"
        content="Hospital management workspace for managing healthcare operations, staff, patients, billing, and reporting."
      />
      <meta name="keywords" content="hospital,management,healthcare,patients,billing,admin" />

      <DashboardView />
    </>
  );
}
export { Page as default };
