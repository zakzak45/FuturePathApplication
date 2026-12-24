/**
 * Centralized Route Constants
 * Single source of truth for all frontend routes
 */

export const ROUTES = {
  // Auth Routes
  AUTH_LOGIN: '/auth/login',
  AUTH_REGISTER: '/auth/register',
  AUTH_FORGOT_PASSWORD: '/auth/forgot-password',
  AUTH_RESET_PASSWORD: '/auth/reset-password',
  
  // Student Routes
  STUDENT_DASHBOARD: '/student/dashboard',
  STUDENT_PAYMENT_SUCCESS: '/student',
  
  // Admin Routes
  ADMIN_LOGIN: '/admin/login',
  ADMIN_DASHBOARD: '/admin/dashboard',
  ADMIN_INSTITUTIONS: '/admin/institutions',
  ADMIN_COURSES: '/admin/courses',
  ADMIN_BURSARIES: '/admin/bursaries',
  ADMIN_APPLICATIONS: '/admin/applications',
  ADMIN_DOCUMENTS: '/admin/documents',
  
  // Public Routes
  HOME: '/',
  ABOUT: '/about',
  CONTACT: '/contact',
};

/**
 * Query Parameters for Payment Flow
 */
export const PAYMENT_PARAMS = {
  SUCCESS: 'payment=success',
  CANCELLED: 'payment=cancelled',
  REQUEST_ID: 'request',
};

/**
 * Helper function to build payment success URL with request ID
 * @param {string|number} requestId - The application request ID
 * @returns {string} Full payment success URL with query parameters
 */
export const buildPaymentSuccessUrl = (requestId) => {
  const params = new URLSearchParams();
  params.set(PAYMENT_PARAMS.SUCCESS.split('=')[0], PAYMENT_PARAMS.SUCCESS.split('=')[1]);
  if (requestId) {
    params.set(PAYMENT_PARAMS.REQUEST_ID, requestId);
  }
  return `${ROUTES.STUDENT_PAYMENT_SUCCESS}?${params.toString()}`;
};

/**
 * Helper function to build payment cancelled URL
 * @returns {string} Full payment cancelled URL with query parameters
 */
export const buildPaymentCancelledUrl = () => {
  const params = new URLSearchParams();
  params.set(PAYMENT_PARAMS.SUCCESS.split('=')[0], PAYMENT_PARAMS.SUCCESS.split('=')[1]);
  return `${ROUTES.STUDENT_PAYMENT_SUCCESS}?${params.toString().replace('success', 'cancelled')}`;
};
