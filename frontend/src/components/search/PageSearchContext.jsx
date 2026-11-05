import { useLocation } from 'react-router-dom';
import { useState, useEffect, useContext, createContext } from 'react';

const PageSearchContext = createContext({ query: '', setQuery: () => {} });

export function PageSearchProvider({ children }) {
  const location = useLocation();
  const scope = location.pathname + location.search;
  const [search, setSearch] = useState({ scope, query: '' });
  useEffect(() => {
    setSearch(current => current.scope === scope ? current : { scope, query: '' });
  }, [scope]);
  const query = search.scope === scope ? search.query : '';
  return <PageSearchContext.Provider value={{ query, setQuery: (value) => setSearch({ scope, query: value }) }}>{children}</PageSearchContext.Provider>;
}
export const usePageSearch = () => useContext(PageSearchContext);
