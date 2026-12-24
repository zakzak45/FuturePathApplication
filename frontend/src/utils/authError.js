const fieldLabels = {
  email: 'Email',
  password: 'Password',
  fullName: 'Full name',
  phoneNumber: 'Cellphone number',
  idNumber: 'ID or passport number',
  newPassword: 'New password',
  token: 'Reset token',
};

const getValidationMessage = (errors) => {
  if (!errors || typeof errors !== 'object') return '';

  return Object.entries(errors)
    .map(([field, message]) => {
      if (typeof message !== 'string' || !message.trim()) return '';
      return `${fieldLabels[field] || field}: ${message}`;
    })
    .filter(Boolean)
    .join(' ');
};

export const getAuthErrorMessage = (error, action = 'login') => {
  if (error?.code === 'SESSION_EXPIRED') {
    return error.message || 'Your session has expired. Please sign in again.';
  }

  const response = error?.response;
  if (!response) {
    if (error?.code === 'ECONNABORTED' || error?.code === 'ETIMEDOUT') {
      return 'The request timed out. Check your connection and try again.';
    }
    return 'Cannot connect to the FuturePath API. Check that the backend is running, VITE_API_BASE_URL is correct, and the backend allows this site through CORS.';
  }

  const { status, data } = response;
  if (status >= 500) {
    return `The FuturePath server returned an error (HTTP ${status}). Try again later; contact an administrator if it continues.`;
  }

  const validationMessage = getValidationMessage(data?.errors);
  if (validationMessage) return validationMessage;

  if (typeof data?.message === 'string' && data.message.trim()) return data.message;
  if (typeof data?.error === 'string' && data.error.trim()) return data.error;

  if (status === 404) {
    return 'The authentication endpoint was not found (HTTP 404). Check the backend URL and deployment.';
  }
  if (status === 403) {
    return 'This account cannot perform that action. Contact a FuturePath administrator.';
  }
  if (status === 401 && action === 'login') {
    return 'Sign-in failed. Check your email and password.';
  }
  if (status === 400) return 'Some of the submitted details are invalid. Check them and try again.';
  return `The request failed (HTTP ${status}). Please try again.`;
};
