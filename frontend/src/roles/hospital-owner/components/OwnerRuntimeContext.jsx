import { useContext, createContext } from 'react';

export const OwnerRuntimeContext = createContext({ api: null, identity: null });
export const useOwnerRuntime = () => useContext(OwnerRuntimeContext);
