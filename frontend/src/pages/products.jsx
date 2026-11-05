import { CONFIG } from 'src/config-global';

import { ProductsView } from 'src/sections/product/view';

function Page() {
  return (
    <>
      <title>{`Products - ${CONFIG.appName}`}</title>

      <ProductsView />
    </>
  );
}
export { Page as default };
