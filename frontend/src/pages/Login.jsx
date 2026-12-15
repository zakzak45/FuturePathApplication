import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowLeft, GraduationCap, LogIn, UserPlus } from 'lucide-react';
import { authAPI } from '../services/api';
import { getAuthErrorMessage } from '../utils/authError';

const emptyForm = {
  fullName: '',
  email: '',
  password: '',
  identityDocumentType: 'ID_OR_BIRTH_CERTIFICATE',
  idNumber: '',
  phoneNumber: '',
  schoolName: '',
  gradeLevel: 'Grade 12',
  province: '',
  residentialAddress: '',
  guardianName: '',
  guardianPhone: '',
};

const provinces = [
  'Eastern Cape', 'Free State', 'Gauteng', 'KwaZulu-Natal', 'Limpopo',
  'Mpumalanga', 'Northern Cape', 'North West', 'Western Cape',
];

const Login = () => {
  const navigate = useNavigate();
  const isLogin = useLocation().pathname !== '/register';
  const [formData, setFormData] = useState(emptyForm);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleChange = (event) => {
    setFormData((current) => ({ ...current, [event.target.name]: event.target.value }));
    setError('');
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');
    setLoading(true);

    try {
      const { data: user } = isLogin
        ? await authAPI.login({ email: formData.email, password: formData.password })
        : await authAPI.register(formData);
      if (!user.accessToken) {
        throw new Error('Secure sign-in could not be established. Please try again.');
      }
      const { accessToken, ...userProfile } = user;
      sessionStorage.setItem('authToken', accessToken);
      localStorage.setItem('user', JSON.stringify(userProfile));
      navigate(userProfile.role === 'ADMIN' ? '/admin/dashboard' : '/student/dashboard', { replace: true });
    } catch (requestError) {
      setError(getAuthErrorMessage(requestError, isLogin ? 'login' : 'register'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <main className="relative flex min-h-screen items-center justify-center overflow-hidden bg-dark-bg px-4 py-10 sm:px-6">
      <div className="pointer-events-none absolute -right-36 -top-32 h-96 w-96 rounded-full bg-primary-blue/10 blur-3xl" />
      <div className="relative w-full max-w-2xl">
        <Link to="/" className="mb-6 inline-flex items-center gap-2 text-sm text-gray-400 hover:text-white">
          <ArrowLeft size={16} aria-hidden="true" /> Back to FuturePath
        </Link>
        <div className="rounded-2xl border border-gray-800 bg-dark-card p-6 shadow-2xl sm:p-9">
          <div className="mb-7 text-center">
            <GraduationCap className="mx-auto mb-3 h-9 w-9 text-primary-blue" aria-hidden="true" />
            <h1 className="text-2xl font-bold text-white sm:text-3xl">
              {isLogin ? 'Welcome back' : 'Create your student account'}
            </h1>
            <p className="mt-2 text-sm text-gray-400">
              {isLogin
                ? 'Students and admins use this form. Your account role opens the matching portal.'
                : 'Your profile details will be available to the FuturePath team when you submit a request.'}
            </p>
          </div>

          {error && (
            <div role="alert" className="mb-5 rounded-lg border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">
              {error}
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-4">
            {!isLogin && (
              <>
                <div>
                  <label htmlFor="fullName" className="mb-1.5 block text-sm font-medium text-gray-200">Full legal name</label>
                  <input id="fullName" name="fullName" autoComplete="name" value={formData.fullName} onChange={handleChange} className="input-field" required />
                </div>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div>
                    <label htmlFor="identityDocumentType" className="mb-1.5 block text-sm font-medium text-gray-200">Identity document</label>
                    <select id="identityDocumentType" name="identityDocumentType" value={formData.identityDocumentType} onChange={handleChange} className="input-field">
                      <option value="ID_OR_BIRTH_CERTIFICATE">SA ID / birth certificate</option>
                      <option value="PASSPORT">Passport</option>
                    </select>
                  </div>
                  <div>
                    <label htmlFor="idNumber" className="mb-1.5 block text-sm font-medium text-gray-200">ID or passport number</label>
                    <input id="idNumber" name="idNumber" autoComplete="off" value={formData.idNumber} onChange={handleChange} className="input-field" required />
                  </div>
                </div>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div>
                    <label htmlFor="phoneNumber" className="mb-1.5 block text-sm font-medium text-gray-200">Cellphone number</label>
                    <input id="phoneNumber" name="phoneNumber" type="tel" autoComplete="tel" value={formData.phoneNumber} onChange={handleChange} className="input-field" required />
                  </div>
                  <div>
                    <label htmlFor="schoolName" className="mb-1.5 block text-sm font-medium text-gray-200">School or last institution</label>
                    <input id="schoolName" name="schoolName" autoComplete="organization" value={formData.schoolName} onChange={handleChange} className="input-field" />
                  </div>
                </div>
                <div className="grid gap-4 sm:grid-cols-2">
                  <div>
                    <label htmlFor="gradeLevel" className="mb-1.5 block text-sm font-medium text-gray-200">Current study stage</label>
                    <select id="gradeLevel" name="gradeLevel" value={formData.gradeLevel} onChange={handleChange} className="input-field">
                      <option>Grade 12</option>
                      <option>Grade 11</option>
                      <option>Completed matric</option>
                      <option>Other prospective student</option>
                    </select>
                  </div>
                  <div>
                    <label htmlFor="province" className="mb-1.5 block text-sm font-medium text-gray-200">Province</label>
                    <select id="province" name="province" value={formData.province} onChange={handleChange} className="input-field">
                      <option value="">Select province</option>
                      {provinces.map((province) => <option key={province}>{province}</option>)}
                    </select>
                  </div>
                </div>
                <div>
                  <label htmlFor="residentialAddress" className="mb-1.5 block text-sm font-medium text-gray-200">Residential address <span className="font-normal text-gray-500">(optional)</span></label>
                  <textarea id="residentialAddress" name="residentialAddress" autoComplete="street-address" value={formData.residentialAddress} onChange={handleChange} className="input-field" rows="2" />
                </div>
                <div className="rounded-lg border border-gray-700 p-4">
                  <h2 className="text-sm font-semibold text-gray-200">Parent or guardian <span className="font-normal text-gray-500">(optional)</span></h2>
                  <div className="mt-3 grid gap-4 sm:grid-cols-2">
                    <div>
                      <label htmlFor="guardianName" className="mb-1.5 block text-sm text-gray-300">Full name</label>
                      <input id="guardianName" name="guardianName" value={formData.guardianName} onChange={handleChange} className="input-field" />
                    </div>
                    <div>
                      <label htmlFor="guardianPhone" className="mb-1.5 block text-sm text-gray-300">Cellphone number</label>
                      <input id="guardianPhone" name="guardianPhone" type="tel" value={formData.guardianPhone} onChange={handleChange} className="input-field" />
                    </div>
                  </div>
                </div>
              </>
            )}

            <div>
              <label htmlFor="email" className="mb-1.5 block text-sm font-medium text-gray-200">Email address</label>
              <input id="email" name="email" type="email" autoComplete="email" value={formData.email} onChange={handleChange} className="input-field" required />
            </div>
            <div>
              <label htmlFor="password" className="mb-1.5 block text-sm font-medium text-gray-200">Password</label>
              <input id="password" name="password" type="password" autoComplete={isLogin ? 'current-password' : 'new-password'} value={formData.password} onChange={handleChange} className="input-field" required />
            </div>

            {!isLogin && (
              <p className="text-xs leading-5 text-amber-200/80">
                This is a development prototype. Use test information only; uploaded files are stored with your profile for FuturePath staff to review.
              </p>
            )}
            <button type="submit" disabled={loading} className="btn-primary flex w-full items-center justify-center gap-2 disabled:cursor-not-allowed disabled:opacity-60">
              {isLogin ? <LogIn size={18} aria-hidden="true" /> : <UserPlus size={18} aria-hidden="true" />}
              {loading ? 'Please wait…' : isLogin ? 'Sign in' : 'Create student account'}
            </button>
          </form>

          <div className="mt-6 border-t border-gray-800 pt-5 text-center">
            <p className="text-sm text-gray-400">
              {isLogin ? 'New to FuturePath? ' : 'Already registered? '}
              <Link to={isLogin ? '/register' : '/login'} className="font-medium text-primary-blue hover:text-blue-300">
                {isLogin ? 'Create a student account' : 'Sign in'}
              </Link>
            </p>
            {isLogin && (
              <p className="mt-2 text-xs text-gray-500">
                Admin accounts are provisioned by FuturePath staff; student accounts can be created here.
              </p>
            )}
          </div>

        </div>
      </div>
    </main>
  );
};

export default Login;
