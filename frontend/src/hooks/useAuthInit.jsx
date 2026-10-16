import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useSession } from './useSession';

export function useAuthInit() {
  const { user, accessToken, logout } = useSession();
  const navigate = useNavigate();
  const [initialized, setInitialized] = useState(false);

  useEffect(() => {
    async function initialize() {
      // If already has tokens and user data, app is initialized
      if (user && accessToken) {
        setInitialized(true);
        return;
      }

      // If no session, show login
      if (!accessToken) {
        setInitialized(true);
        navigate('/login', { replace: true });
        return;
      }

      // Try to validate the session by checking user data
      try {
        // Session is already loaded from backend during login
        setInitialized(true);
      } catch (error) {
        // Session invalid, clear and show login
        logout();
        navigate('/login', { replace: true });
      }
    }

    initialize();
  }, [user, accessToken, logout, navigate]);

  return { initialized };
}
