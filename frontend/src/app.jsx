import './global.css';

import { useEffect } from 'react';

import { usePathname } from './routes/hooks';
import { ThemeProvider } from './theme/theme-provider';

function App({ children }) {
  const pathname = usePathname();
  useScrollToTop(pathname);
  useEffect(() => {
    document.documentElement.removeAttribute('data-hms-auth-suspended');
  }, [pathname]);
  return <ThemeProvider>{children}</ThemeProvider>;
}
function useScrollToTop(pathname) {
  useEffect(() => {
    window.scrollTo(0, 0);
  }, [pathname]);
  return null;
}
export { App as default };
