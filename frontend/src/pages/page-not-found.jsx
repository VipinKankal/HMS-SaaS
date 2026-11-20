import { CONFIG } from '../config-global';
import { NotFoundView } from '../sections/error';

function Page() {
  return (
    <>
      <title>{`404 page not found! | Error - ${CONFIG.appName}`}</title>

      <NotFoundView />
    </>
  );
}
export { Page as default };
