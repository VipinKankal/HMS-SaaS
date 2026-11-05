import { CONFIG } from 'src/config-global';

import { UserView } from 'src/sections/user/view';

function Page() {
  return (
    <>
      <title>{`Users - ${CONFIG.appName}`}</title>

      <UserView />
    </>
  );
}
export { Page as default };
