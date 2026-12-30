import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, GraduationCap, KeyRound, Mail } from 'lucide-react';
import { authAPI } from '../services/api';
import { getAuthErrorMessage } from '../utils/authError';
import usePageMeta from '../utils/usePageMeta';

const passwordMessage = 'Use a password you did not use before, with at least 8 characters.';

const validateNewPassword = (newPassword, confirmPassword) => {
  if (newPassword.length < 8) return 'Password must be at least 8 characters.';
  if (newPassword !== confirmPassword) return 'The two passwords do not match.';
  return '';
};

const PasswordReset = () => {
  const location = useLocation();
  const navigate = useNavigate();
  const token = new URLSearchParams(location.search).get('token') || '';
  const isReset = location.pathname === '/reset-password';
  usePageMeta(
    isReset ? 'Reset password | FuturePath Applications' : 'Forgot password | FuturePath Applications',
    'Reset your FuturePath password with an email link.',
    { noindex: true },
  );

  const [email, setEmail] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);

  const handleForgotSubmit = async (event) => {
    event.preventDefault();
    setError('');
    setMessage('');
    setLoading(true);
    try {
      const { data } = await authAPI.forgotPassword(email.trim());
      setMessage(data?.message || 'If an account exists for that email, we sent a password reset link.');
    } catch (requestError) {
      setError(getAuthErrorMessage(requestError, 'reset'));
    } finally {
      setLoading(false);
    }
  };

  const handleResetSubmit = async (event) => {
    event.preventDefault();
    setError('');
    setMessage('');
    const validationError = validateNewPassword(newPassword, confirmPassword);
    if (validationError) {
      setError(validationError);
      return;
    }
    setLoading(true);
    try {
      const { data } = await authAPI.resetPassword(token, newPassword);
      setMessage(data?.message || 'Your password has been reset. You can now sign in.');
      setNewPassword('');
      setConfirmPassword('');
      setTimeout(() => navigate('/login', { replace: true }), 1800);
    } catch (requestError) {
      setError(getAuthErrorMessage(requestError, 'reset'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <main id="main-content" className="relative flex min-h-screen items-center justify-center overflow-hidden bg-dark-bg px-4 py-10 sm:px-6">
      <div className="pointer-events-none absolute -right-36 -top-32 h-96 w-96 rounded-full bg-primary-blue/10 blur-3xl" />
      <div className="relative w-full max-w-md">
        <Link to="/login" className="mb-6 inline-flex items-center gap-2 text-sm text-gray-400 hover:text-white">
          <ArrowLeft size={16} aria-hidden="true" /> Back to sign in
        </Link>
        <div className="rounded-2xl border border-gray-800 bg-dark-card p-6 shadow-2xl sm:p-9">
          <div className="mb-7 text-center">
            {isReset ? (
              <KeyRound className="mx-auto mb-3 h-9 w-9 text-primary-blue" aria-hidden="true" />
            ) : (
              <GraduationCap className="mx-auto mb-3 h-9 w-9 text-primary-blue" aria-hidden="true" />
            )}
            <h1 className="text-2xl font-bold text-white">
              {isReset ? 'Choose a new password' : 'Forgot your password?'}
            </h1>
            <p className="mt-2 text-sm text-gray-400">
              {isReset
                ? 'Enter a new password for your FuturePath account.'
                : 'Enter your email address and we will send you a secure reset link.'}
            </p>
          </div>

          {error && (
            <div role="alert" className="mb-5 rounded-lg border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">
              {error}
            </div>
          )}
          {message && (
            <div role="status" className="mb-5 flex items-start gap-2 rounded-lg border border-emerald-500/40 bg-emerald-950/40 px-4 py-3 text-sm text-emerald-200">
              <CheckCircle2 size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
              <span>{message}</span>
            </div>
          )}

          {!isReset && (
            <form onSubmit={handleForgotSubmit} className="space-y-4">
              <div>
                <label htmlFor="resetEmail" className="mb-1.5 block text-sm font-medium text-gray-200">Email address</label>
                <input
                  id="resetEmail"
                  name="email"
                  type="email"
                  autoComplete="email"
                  value={email}
                  onChange={(event) => { setEmail(event.target.value); setError(''); }}
                  className="input-field"
                  required
                />
              </div>
              <button type="submit" disabled={loading} className="btn-primary flex w-full items-center justify-center gap-2 disabled:cursor-not-allowed disabled:opacity-60">
                <Mail size={18} aria-hidden="true" />
                {loading ? 'Sending…' : 'Send reset link'}
              </button>
            </form>
          )}

          {isReset && !token && (
            <div className="rounded-lg border border-amber-500/40 bg-amber-950/30 px-4 py-3 text-sm text-amber-200">
              This page needs a reset link. <Link to="/forgot-password" className="font-medium underline">Request a new link</Link>.
            </div>
          )}

          {isReset && token && (
            <form onSubmit={handleResetSubmit} className="space-y-4">
              <div>
                <label htmlFor="newPassword" className="mb-1.5 block text-sm font-medium text-gray-200">New password</label>
                <input
                  id="newPassword"
                  name="newPassword"
                  type="password"
                  autoComplete="new-password"
                  value={newPassword}
                  onChange={(event) => { setNewPassword(event.target.value); setError(''); }}
                  className="input-field"
                  minLength={8}
                  required
                />
                <p className="mt-1.5 text-xs text-gray-500">{passwordMessage}</p>
              </div>
              <div>
                <label htmlFor="confirmPassword" className="mb-1.5 block text-sm font-medium text-gray-200">Confirm new password</label>
                <input
                  id="confirmPassword"
                  name="confirmPassword"
                  type="password"
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(event) => { setConfirmPassword(event.target.value); setError(''); }}
                  className="input-field"
                  minLength={8}
                  required
                />
              </div>
              <button type="submit" disabled={loading} className="btn-primary flex w-full items-center justify-center gap-2 disabled:cursor-not-allowed disabled:opacity-60">
                <KeyRound size={18} aria-hidden="true" />
                {loading ? 'Saving…' : 'Reset password'}
              </button>
            </form>
          )}

          <div className="mt-6 border-t border-gray-800 pt-5 text-center text-sm text-gray-400">
            <Link to="/login" className="font-medium text-primary-blue hover:text-blue-300">Back to sign in</Link>
          </div>
        </div>
      </div>
    </main>
  );
};

export default PasswordReset;
