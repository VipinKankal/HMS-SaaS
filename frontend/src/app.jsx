import './global.css';

import { useEffect } from 'react';

import { usePathname } from './routes/hooks';
import { ThemeProvider } from './theme/theme-provider';

function App({ children }) {
  useScrollToTop();
  return <ThemeProvider>{children}</ThemeProvider>;
}
function useScrollToTop() {
  const pathname = usePathname();
  useEffect(() => {
    window.scrollTo(0, 0);
  }, [pathname]);
  return null;
}
export { App as default };
