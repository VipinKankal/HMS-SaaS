import { CONFIG } from '../config-global';
import { ProductsView } from '../sections/product/view';

function Page() {
  return (
    <>
      <title>{`Products - ${CONFIG.appName}`}</title>

      <ProductsView />
    </>
  );
}
export { Page as default };
