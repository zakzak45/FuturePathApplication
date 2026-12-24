import { useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { CheckCircle2 } from 'lucide-react';

const PaymentSuccess = () => {
  const navigate = useNavigate();
  const location = useLocation();
  
  const params = new URLSearchParams(location.search);
  const status = params.get('payment');
  const requestId = params.get('request');
  
  useEffect(() => {
    // Redirect to dashboard after 3 seconds
    const dashboardParams = new URLSearchParams();
    dashboardParams.set('payment', status === 'cancelled' ? 'cancelled' : 'success');
    if (requestId) dashboardParams.set('request', requestId);
    const timer = setTimeout(() => {
      navigate(`/student/dashboard?${dashboardParams.toString()}`, { replace: true });
    }, 3000);
    
    return () => clearTimeout(timer);
  }, [navigate]);

  if (status === 'cancelled') {
    return (
      <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-dark-bg px-4 py-10 sm:px-6">
        <div className="pointer-events-none absolute -right-36 -top-32 h-96 w-96 rounded-full bg-primary-blue/10 blur-3xl" />
        <div className="relative w-full max-w-md">
          <div className="rounded-2xl border border-gray-800 bg-dark-card p-6 shadow-2xl sm:p-9">
            <div className="mb-7 text-center">
              <div className="mb-3 flex justify-center">
                <span className="text-6xl">❌</span>
              </div>
              <h1 className="text-2xl font-bold text-white">Payment Cancelled</h1>
              <p className="mt-2 text-sm text-gray-400">
                Your payment was cancelled. You can try again or contact support.
              </p>
            </div>
            <button
              onClick={() => navigate(`/student/dashboard?payment=${status === 'cancelled' ? 'cancelled' : 'success'}${requestId ? `&request=${requestId}` : ''}`, { replace: true })}
              className="btn-primary w-full"
            >
              Return to Dashboard
            </button>
          </div>
        </div>
      </main>
    );
  }

  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-dark-bg px-4 py-10 sm:px-6">
      <div className="pointer-events-none absolute -right-36 -top-32 h-96 w-96 rounded-full bg-primary-blue/10 blur-3xl" />
      <div className="relative w-full max-w-md">
        <div className="rounded-2xl border border-gray-800 bg-dark-card p-6 shadow-2xl sm:p-9">
          <div className="mb-7 text-center">
            <CheckCircle2 className="mx-auto mb-3 h-16 w-16 text-emerald-500" aria-hidden="true" />
            <h1 className="text-2xl font-bold text-white">Payment Successful! 🎉</h1>
            <p className="mt-2 text-sm text-gray-400">
              Thank you for your payment. Your application request {requestId ? `#${requestId}` : ''} has been processed.
            </p>
          </div>
          
          <div className="mb-6 rounded-lg border border-emerald-500/40 bg-emerald-950/40 p-4 text-sm text-emerald-200">
            <p>Your payment has been received and recorded. You will be redirected to your dashboard in 3 seconds...</p>
          </div>

          <button
            onClick={() => navigate(`/student/dashboard?payment=${status === 'cancelled' ? 'cancelled' : 'success'}${requestId ? `&request=${requestId}` : ''}`, { replace: true })}
            className="btn-primary w-full"
          >
            Go to Dashboard Now
          </button>
        </div>
      </div>
    </main>
  );
};

export default PaymentSuccess;
