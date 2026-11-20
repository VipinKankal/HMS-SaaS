import { _posts } from '../_mock';
import { CONFIG } from '../config-global';
import { BlogView } from '../sections/blog/view';

function Page() {
  return (
    <>
      <title>{`Blog - ${CONFIG.appName}`}</title>

      <BlogView posts={_posts} />
    </>
  );
}
export { Page as default };
