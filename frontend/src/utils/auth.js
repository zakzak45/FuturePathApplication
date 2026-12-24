export const getStoredUser = () => {
  try {
    return JSON.parse(localStorage.getItem('user') || 'null');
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
  sessionStorage.removeItem('authToken');
  localStorage.removeItem('user');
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
