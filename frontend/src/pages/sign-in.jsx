import { CONFIG } from 'src/config-global';

import { SignInView } from 'src/sections/auth';

function Page() {
  return (
    <>
      <title>{`Sign in - ${CONFIG.appName}`}</title>

      <SignInView />
    </>
  );
}
export { Page as default };
