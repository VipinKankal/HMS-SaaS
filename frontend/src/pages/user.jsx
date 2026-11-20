import { CONFIG } from '../config-global';
import { UserView } from '../sections/user/view';

function Page() {
  return (
    <>
      <title>{`Users - ${CONFIG.appName}`}</title>

      <UserView />
    </>
  );
}
export { Page as default };
