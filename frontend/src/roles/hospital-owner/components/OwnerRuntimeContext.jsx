import { useContext, createContext } from 'react';

import { ownerDemoContext } from '../services/ownerPortalClient';

export const OwnerRuntimeContext = createContext({ api: null, identity: ownerDemoContext });
export const useOwnerRuntime = () => useContext(OwnerRuntimeContext);
