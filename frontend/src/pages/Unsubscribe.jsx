import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { unsubscribeAPI } from '../services/api';
import usePageMeta from '../utils/usePageMeta';

const Unsubscribe = () => {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [status, setStatus] = useState('loading');
  const [institutionName, setInstitutionName] = useState('');
  const [message, setMessage] = useState('');
  usePageMeta('Unsubscribe | FuturePath Applications', 'Manage your institution application notifications.', { noindex: true });

  useEffect(() => {
    let active = true;
    if (!token) {
      setStatus('error');
      setMessage('This unsubscribe link is missing its token.');
      return undefined;
    }
    unsubscribeAPI.preview(token)
      .then((response) => {
        if (!active) return;
        setInstitutionName(response.data.institutionName || 'this institution');
        setStatus(response.data.status === 'unsubscribed' ? 'done' : 'ready');
      })
      .catch((error) => {
        if (!active) return;
        setStatus('error');
        setMessage(error.response?.data?.message || 'This unsubscribe link is not valid or has expired.');
      });
    return () => { active = false; };
  }, [token]);

  const confirmUnsubscribe = async () => {
    setStatus('loading');
    try {
      await unsubscribeAPI.confirm(token);
      setStatus('done');
      setMessage(`You will no longer receive application notifications for ${institutionName}.`);
    } catch (error) {
      setStatus('error');
      setMessage(error.response?.data?.message || 'We could not complete the unsubscribe. Try again later.');
    }
  };

  return (
    <main id="main-content" className="mx-auto min-h-[70vh] max-w-2xl px-4 py-16 sm:px-6">
      <div className="card">
        <h1 className="text-2xl font-bold text-white">Unsubscribe from application notifications</h1>
        {status === 'loading' && <p role="status" className="mt-4 text-sm text-gray-300">Checking your link…</p>}

        {status === 'ready' && (
          <div className="mt-4">
            <p className="text-sm text-gray-300">
              You currently follow <span className="font-semibold text-white">{institutionName}</span> on FuturePath.
              Unsubscribing stops all application date emails for this institution.
            </p>
            <button type="button" onClick={confirmUnsubscribe} className="btn-primary mt-5">
              Confirm unsubscribe
            </button>
          </div>
        )}

        {status === 'done' && (
          <p role="status" className="mt-4 text-sm text-emerald-200">
            {message || `You will no longer receive application notifications for ${institutionName}.`}
          </p>
        )}

        {status === 'error' && (
          <p role="alert" className="mt-4 text-sm text-red-200">{message}</p>
        )}

        <p className="mt-6 text-xs text-gray-500">
          You can follow institutions again or change your notification preferences in your{' '}
          <Link to="/student/dashboard" className="text-violet-300 hover:text-violet-200">student dashboard</Link>.
        </p>
      </div>
    </main>
  );
};

export default Unsubscribe;
