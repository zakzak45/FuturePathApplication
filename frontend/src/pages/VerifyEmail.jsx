import { useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, GraduationCap, Loader2, Mail, RefreshCw, XCircle } from 'lucide-react';
import { authAPI } from '../services/api';
import { getAuthErrorMessage } from '../utils/authError';
import usePageMeta from '../utils/usePageMeta';

const VerifyEmail = () => {
  const location = useLocation();
  const token = new URLSearchParams(location.search).get('token') || '';
  usePageMeta('Verify your email | FuturePath Applications', 'Verify your FuturePath email address.', { noindex: true });

  const [state, setState] = useState(token ? 'checking' : 'missing');
  const [message, setMessage] = useState('');
  const [email, setEmail] = useState('');
  const [resendLoading, setResendLoading] = useState(false);
  const [resendMessage, setResendMessage] = useState('');
  const [resendError, setResendError] = useState('');
  const attemptedTokenRef = useRef('');

  useEffect(() => {
    if (!token || attemptedTokenRef.current === token) return;
    attemptedTokenRef.current = token;
    setState('checking');
    setMessage('');
    (async () => {
      try {
        const { data } = await authAPI.verifyEmail(token);
        if (attemptedTokenRef.current !== token) return;
        setMessage(data?.message || 'Your email address is verified. You can now sign in.');
        setState('success');
      } catch (error) {
        if (attemptedTokenRef.current !== token) return;
        setMessage(getAuthErrorMessage(error, 'verify'));
        setState('error');
      }
    })();
  }, [token]);

  const handleResend = async (event) => {
    event.preventDefault();
    setResendError('');
    setResendMessage('');
    if (!email.trim()) {
      setResendError('Enter the email address you registered with.');
      return;
    }
    setResendLoading(true);
    try {
      const { data } = await authAPI.resendVerification(email.trim());
      setResendMessage(data?.message || 'If an unverified account exists for that email, we sent a new verification link.');
    } catch (error) {
      setResendError(getAuthErrorMessage(error, 'register'));
    } finally {
      setResendLoading(false);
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
          <div className="mb-6 text-center">
            <GraduationCap className="mx-auto mb-3 h-9 w-9 text-primary-blue" aria-hidden="true" />
            <h1 className="text-2xl font-bold text-white">Email verification</h1>
          </div>

          {state === 'checking' && (
            <div role="status" className="flex items-center justify-center gap-2 rounded-lg border border-gray-700 bg-dark-bg px-4 py-4 text-sm text-gray-300">
              <Loader2 size={18} className="animate-spin" aria-hidden="true" /> Verifying your email address…
            </div>
          )}

          {state === 'success' && (
            <>
              <div role="status" className="flex items-start gap-2 rounded-lg border border-emerald-500/40 bg-emerald-950/40 px-4 py-3 text-sm text-emerald-200">
                <CheckCircle2 size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
                <span>{message}</span>
              </div>
              <Link to="/login" className="btn-primary mt-5 flex w-full items-center justify-center gap-2">
                Sign in
              </Link>
            </>
          )}

          {(state === 'error' || state === 'missing') && (
            <div role="alert" className="flex items-start gap-2 rounded-lg border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">
              <XCircle size={18} className="mt-0.5 shrink-0" aria-hidden="true" />
              <span>
                {state === 'missing'
                  ? 'This page needs a verification link. Request a new verification email below, then open the link in that email.'
                  : message}
              </span>
            </div>
          )}

          {state !== 'checking' && state !== 'success' && (
            <form onSubmit={handleResend} className="mt-5 space-y-4">
              <div>
                <label htmlFor="resendEmail" className="mb-1.5 block text-sm font-medium text-gray-200">Email address</label>
                <input
                  id="resendEmail"
                  name="email"
                  type="email"
                  autoComplete="email"
                  value={email}
                  onChange={(event) => { setEmail(event.target.value); setResendError(''); }}
                  className="input-field"
                  required
                />
              </div>
              {resendError && <p role="alert" className="rounded-lg border border-red-500/40 bg-red-950/50 px-3 py-2 text-xs text-red-200">{resendError}</p>}
              {resendMessage && <p role="status" className="rounded-lg border border-emerald-500/40 bg-emerald-950/40 px-3 py-2 text-xs text-emerald-200">{resendMessage}</p>}
              <button type="submit" disabled={resendLoading} className="btn-primary flex w-full items-center justify-center gap-2 disabled:cursor-not-allowed disabled:opacity-60">
                {resendLoading ? <Loader2 size={17} className="animate-spin" aria-hidden="true" /> : <RefreshCw size={17} aria-hidden="true" />}
                {resendLoading ? 'Sending…' : 'Send a new verification email'}
              </button>
            </form>
          )}

          <div className="mt-6 border-t border-gray-800 pt-5 text-center text-sm text-gray-400">
            <Link to="/login" className="inline-flex items-center gap-1.5 font-medium text-primary-blue hover:text-blue-300">
              <Mail size={15} aria-hidden="true" /> Back to sign in
            </Link>
          </div>
        </div>
      </div>
    </main>
  );
};

export default VerifyEmail;
