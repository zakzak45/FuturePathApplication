// The sign-in token is kept in sessionStorage (cleared when the tab closes) and
// never in localStorage. The profile block holds only display data; the server
// still checks every role and record on each request.

export const getStoredUser = () => {
  try {
    const raw = sessionStorage.getItem('user') || localStorage.getItem('user');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
};

export const isSessionExpired = (user) => {
  if (!user?.expiresAt) return false;
  const expiry = new Date(user.expiresAt).getTime();
  return Number.isFinite(expiry) && expiry <= Date.now();
};

export const clearSession = () => {
  try {
    sessionStorage.removeItem('authToken');
    sessionStorage.removeItem('user');
    localStorage.removeItem('user');
  } catch {
    // Ignore storage access errors; the server session is still revoked on sign-out.
  }
};

export const hasValidSession = (role) => {
  const token = sessionStorage.getItem('authToken');
  const user = getStoredUser();
  if (!token || !user) return false;
  if (role && user.role !== role) return false;
  if (isSessionExpired(user)) {
    clearSession();
    return false;
  }
  return true;
};
