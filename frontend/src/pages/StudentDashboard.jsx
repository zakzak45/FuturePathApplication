import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle,
  Clock3,
  FileCheck2,
  FileText,
  LogOut,
  Plus,
  UserRound,
} from 'lucide-react';
import { applicationRequestAPI, institutionAPI, studentAPI } from '../services/api';

const serviceOptions = [
  { value: 'UNIVERSITY_APPLICATION', label: 'University application', fee: 50 },
  { value: 'TVET_APPLICATION', label: 'TVET college application', fee: 40 },
  { value: 'NSFAS_GUIDANCE', label: 'NSFAS guidance', fee: 40 },
  { value: 'CAO_APPLICATION', label: 'CAO application', fee: 60 },
];

const emptyRequest = {
  serviceType: 'UNIVERSITY_APPLICATION',
  institutionId: '',
  targetInstitution: '',
  courseChoice1: '',
  courseChoice2: '',
  courseChoice3: '',
  studentNotes: '',
};

const statusClass = {
  PENDING: 'bg-yellow-900/70 text-yellow-200',
  DOCUMENTS_REQUIRED: 'bg-orange-900/70 text-orange-200',
  PAYMENT_PENDING: 'bg-amber-900/70 text-amber-200',
  IN_PROGRESS: 'bg-blue-900/70 text-blue-200',
  SUBMITTED: 'bg-purple-900/70 text-purple-200',
  COMPLETED: 'bg-green-900/70 text-green-200',
  REJECTED: 'bg-red-900/70 text-red-200',
  CANCELLED: 'bg-gray-700 text-gray-300',
};

const serviceLabel = (serviceType) => (
  serviceOptions.find((option) => option.value === serviceType)?.label || serviceType
);

const errorMessage = (error) => (
  error.response?.data?.message
  || error.response?.data?.error
  || 'We could not load your information. Please try again.'
);

const StudentDashboard = () => {
  const navigate = useNavigate();
  const user = JSON.parse(localStorage.getItem('user') || 'null');
  const [profile, setProfile] = useState(null);
  const [requests, setRequests] = useState([]);
  const [institutions, setInstitutions] = useState([]);
  const [requestForm, setRequestForm] = useState(emptyRequest);
  const [showForm, setShowForm] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const institutionType = requestForm.serviceType === 'CAO_APPLICATION' ? 'CAO' : 'UNIVERSITY';
  const institutionChoices = useMemo(
    () => institutions.filter((institution) => institution.type === institutionType),
    [institutions, institutionType],
  );
  const completedRequests = requests.filter((request) => request.status === 'COMPLETED').length;
  const inProgressRequests = requests.filter((request) => ['IN_PROGRESS', 'SUBMITTED'].includes(request.status)).length;

  useEffect(() => {
    let active = true;
    const loadPortal = async () => {
      try {
        const [profileResponse, requestResponse, universitiesResponse, caoResponse] = await Promise.all([
          studentAPI.getById(user.studentId),
          applicationRequestAPI.getByStudentId(user.studentId),
          institutionAPI.getByType('UNIVERSITY'),
          institutionAPI.getByType('CAO'),
        ]);
        if (!active) return;
        setProfile(profileResponse.data);
        setRequests(requestResponse.data);
        setInstitutions([...universitiesResponse.data, ...caoResponse.data]);
      } catch (loadError) {
        if (active) setError(errorMessage(loadError));
      } finally {
        if (active) setLoading(false);
      }
    };

    loadPortal();
    return () => { active = false; };
  }, [user.studentId]);

  const refreshRequests = async () => {
    const response = await applicationRequestAPI.getByStudentId(user.studentId);
    setRequests(response.data);
  };

  const handleRequestChange = (event) => {
    const { name, value } = event.target;
    setRequestForm((current) => ({
      ...current,
      [name]: value,
      ...(name === 'serviceType' ? { institutionId: '', targetInstitution: '' } : {}),
    }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    setNotice('');

    try {
      await applicationRequestAPI.create({
        ...requestForm,
        studentId: user.studentId,
        institutionId: requestForm.institutionId ? Number(requestForm.institutionId) : null,
      });
      await refreshRequests();
      setRequestForm(emptyRequest);
      setShowForm(false);
      setNotice('Your request has been sent to FuturePath for review.');
    } catch (submitError) {
      setError(errorMessage(submitError));
    } finally {
      setSaving(false);
    }
  };

  const handleLogout = () => {
    localStorage.removeItem('user');
    navigate('/', { replace: true });
  };

  const startNsfasRequest = () => {
    setRequestForm({ ...emptyRequest, serviceType: 'NSFAS_GUIDANCE' });
    setError('');
    setNotice('');
    setShowForm(true);
  };

  if (loading) {
    return <main className="mx-auto max-w-7xl px-4 py-16 text-center text-gray-400">Loading your student portal…</main>;
  }

  return (
    <main className="min-h-screen bg-dark-bg">
      <header className="border-b border-gray-800 bg-dark-card">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-5 sm:px-6 lg:px-8">
          <div>
            <p className="text-sm text-primary-blue">Student portal</p>
            <h1 className="mt-1 text-2xl font-bold text-white">Welcome, {profile?.firstName || user.name}</h1>
          </div>
          <button type="button" onClick={handleLogout} className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm text-gray-300 hover:bg-dark-accent hover:text-white">
            <LogOut size={17} aria-hidden="true" /> Sign out
          </button>
        </div>
      </header>

      <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        {error && <div role="alert" className="mb-5 rounded-lg border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">{error}</div>}
        {notice && <div role="status" className="mb-5 rounded-lg border border-green-500/40 bg-green-950/40 px-4 py-3 text-sm text-green-200">{notice}</div>}

        <section className="mb-8 grid gap-4 sm:grid-cols-3">
          <StatCard label="Requests submitted" value={requests.length} icon={<FileText size={19} />} />
          <StatCard label="In progress" value={inProgressRequests} icon={<Clock3 size={19} />} />
          <StatCard label="Completed" value={completedRequests} icon={<CheckCircle size={19} />} />
        </section>

        <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1.8fr)_minmax(260px,1fr)]">
          <section>
            <div className="mb-5 flex flex-wrap items-end justify-between gap-4">
              <div>
                <h2 className="text-xl font-semibold text-white">My requests</h2>
                <p className="mt-1 text-sm text-gray-400">Your FuturePath team will review and update each request here.</p>
              </div>
              <button type="button" onClick={() => { setShowForm(true); setError(''); }} className="btn-primary inline-flex items-center gap-2">
                <Plus size={18} aria-hidden="true" /> New request
              </button>
            </div>

            {requests.length === 0 ? (
              <div className="rounded-xl border border-dashed border-gray-700 bg-dark-card/70 px-6 py-12 text-center">
                <FileText className="mx-auto mb-3 text-gray-500" size={34} aria-hidden="true" />
                <h3 className="font-semibold text-white">No requests yet</h3>
                <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-gray-400">Choose a service to ask FuturePath for application or NSFAS guidance.</p>
                <button type="button" onClick={() => setShowForm(true)} className="btn-primary mt-5">Start a request</button>
              </div>
            ) : (
              <div className="space-y-4">
                {requests.map((request) => (
                  <article key={request.id} className="rounded-xl border border-gray-800 bg-dark-card p-5 sm:p-6">
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div>
                        <p className="text-sm font-medium text-primary-blue">{serviceLabel(request.serviceType)}</p>
                        <h3 className="mt-1 text-lg font-semibold text-white">{request.institutionName || 'NSFAS assistance'}</h3>
                        <p className="mt-1 text-xs text-gray-500">Reference {request.referenceNumber}</p>
                      </div>
                      <span className={`rounded-full px-3 py-1 text-xs font-medium ${statusClass[request.status] || 'bg-gray-700 text-gray-200'}`}>
                        {request.status?.replaceAll('_', ' ')}
                      </span>
                    </div>
                    {request.courseChoice1 && (
                      <div className="mt-4">
                        <p className="text-xs uppercase tracking-wide text-gray-500">Course choices</p>
                        <p className="mt-1 text-sm text-gray-200">{[request.courseChoice1, request.courseChoice2, request.courseChoice3].filter(Boolean).join(' · ')}</p>
                      </div>
                    )}
                    <div className="mt-4 flex flex-wrap gap-x-5 gap-y-2 border-t border-gray-800 pt-4 text-xs text-gray-400">
                      <span>Assistance fee: R{request.assistanceFee}</span>
                      <span>Documents: {request.documentsUploaded ? 'Reviewed' : 'Still to be confirmed'}</span>
                      <span>Payment: {request.paymentReceived ? 'Received' : 'Pending'}</span>
                    </div>
                    {request.adminNotes && (
                      <div className="mt-4 rounded-lg bg-dark-accent/70 p-3">
                        <p className="text-xs font-medium text-gray-400">Update from FuturePath</p>
                        <p className="mt-1 whitespace-pre-wrap text-sm text-gray-200">{request.adminNotes}</p>
                      </div>
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>

          <aside className="space-y-5">
            <section className="rounded-xl border border-gray-800 bg-dark-card p-5">
              <div className="flex items-center gap-2">
                <UserRound size={18} className="text-primary-blue" aria-hidden="true" />
                <h2 className="font-semibold text-white">My profile</h2>
              </div>
              {profile && (
                <dl className="mt-4 space-y-3 text-sm">
                  <ProfileField label="Full name" value={`${profile.firstName} ${profile.lastName}`} />
                  <ProfileField label="Email" value={profile.email} />
                  <ProfileField label="Cellphone" value={profile.phoneNumber} />
                  <ProfileField label={profile.identityDocumentType === 'PASSPORT' ? 'Passport' : 'ID / birth certificate'} value={profile.idNumber} />
                  <ProfileField label="School / study stage" value={[profile.schoolName, profile.gradeLevel].filter(Boolean).join(' · ')} />
                  <ProfileField label="Province" value={profile.province} />
                  {profile.residentialAddress && <ProfileField label="Address" value={profile.residentialAddress} />}
                  {profile.guardianName && <ProfileField label="Parent / guardian" value={`${profile.guardianName}${profile.guardianPhone ? ` · ${profile.guardianPhone}` : ''}`} />}
                </dl>
              )}
            </section>

            <section className="rounded-xl border border-gray-800 bg-dark-card p-5">
              <div className="mb-4">
                <h2 className="font-semibold text-white">Need NSFAS guidance?</h2>
                <p className="mt-1 text-xs leading-5 text-gray-400">
                  FuturePath can help you prepare for an NSFAS application. Funding decisions are made by NSFAS.
                </p>
              </div>
              <article className="rounded-lg border border-primary-blue/30 bg-primary-blue/5 p-4">
                <h3 className="font-medium text-white">Personal support, one step at a time</h3>
                <p className="mt-2 text-sm text-gray-400">Ask questions, get help preparing your information, and follow your request from your portal.</p>
                <button type="button" onClick={startNsfasRequest} className="btn-primary mt-4 w-full">
                  Request NSFAS guidance
                </button>
                <p className="mt-2 text-xs text-gray-500">FuturePath assistance fee: R40 per request.</p>
              </article>
            </section>

            <section className="rounded-xl border border-gray-800 bg-dark-card p-5">
              <div className="flex items-center gap-2">
                <FileCheck2 size={18} className="text-primary-blue" aria-hidden="true" />
                <h2 className="font-semibold text-white">Application preparation</h2>
              </div>
              <p className="mt-2 text-xs leading-5 text-gray-400">Keep these ready. File upload is not part of this prototype; the team will confirm how to provide documents.</p>
              <ul className="mt-4 space-y-2 text-sm text-gray-300">
                {[
                  'Certified ID, birth certificate or passport',
                  'Latest school results or matric certificate',
                  'Proof of residence, if requested',
                  'Guardian documents, if applicable',
                  'Study permit for international applicants',
                ].map((item) => (
                  <li key={item} className="flex gap-2">
                    <AlertCircle size={15} className="mt-0.5 shrink-0 text-gray-500" aria-hidden="true" />
                    {item}
                  </li>
                ))}
              </ul>
            </section>
          </aside>
        </div>
      </div>

      {showForm && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4" role="presentation">
          <section role="dialog" aria-modal="true" aria-labelledby="request-title" className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl border border-gray-700 bg-dark-card p-6 shadow-2xl sm:p-8">
            <h2 id="request-title" className="text-2xl font-bold text-white">Request assistance</h2>
            <p className="mt-2 text-sm text-gray-400">Your profile details will be shared with the FuturePath team for this request.</p>
            <form onSubmit={handleSubmit} className="mt-6 space-y-5">
              <div>
                <label htmlFor="serviceType" className="mb-1.5 block text-sm font-medium text-gray-200">What do you need help with?</label>
                <select id="serviceType" name="serviceType" value={requestForm.serviceType} onChange={handleRequestChange} className="input-field">
                  {serviceOptions.map((option) => <option key={option.value} value={option.value}>{option.label} — R{option.fee} assistance fee</option>)}
                </select>
                <p className="mt-1.5 text-xs text-gray-500">Institution application charges, if any, are separate from this assistance fee.</p>
              </div>

              {requestForm.serviceType === 'TVET_APPLICATION' ? (
                <div>
                  <label htmlFor="targetInstitution" className="mb-1.5 block text-sm font-medium text-gray-200">TVET college</label>
                  <input id="targetInstitution" name="targetInstitution" value={requestForm.targetInstitution} onChange={handleRequestChange} className="input-field" placeholder="Enter the college name" required />
                </div>
              ) : ['UNIVERSITY_APPLICATION', 'CAO_APPLICATION'].includes(requestForm.serviceType) && (
                <div>
                  <label htmlFor="institutionId" className="mb-1.5 block text-sm font-medium text-gray-200">{requestForm.serviceType === 'CAO_APPLICATION' ? 'Application service' : 'University'}</label>
                  <select id="institutionId" name="institutionId" value={requestForm.institutionId} onChange={handleRequestChange} className="input-field" required>
                    <option value="">Select an option</option>
                    {institutionChoices.map((institution) => (
                      <option key={institution.id} value={institution.id}>{institution.name}</option>
                    ))}
                  </select>
                </div>
              )}

              {requestForm.serviceType !== 'NSFAS_GUIDANCE' && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <div className="sm:col-span-2">
                    <label htmlFor="courseChoice1" className="mb-1.5 block text-sm font-medium text-gray-200">First course / study choice</label>
                    <input id="courseChoice1" name="courseChoice1" value={requestForm.courseChoice1} onChange={handleRequestChange} className="input-field" required />
                  </div>
                  <div>
                    <label htmlFor="courseChoice2" className="mb-1.5 block text-sm font-medium text-gray-200">Second choice <span className="font-normal text-gray-500">(optional)</span></label>
                    <input id="courseChoice2" name="courseChoice2" value={requestForm.courseChoice2} onChange={handleRequestChange} className="input-field" />
                  </div>
                  <div>
                    <label htmlFor="courseChoice3" className="mb-1.5 block text-sm font-medium text-gray-200">Third choice <span className="font-normal text-gray-500">(optional)</span></label>
                    <input id="courseChoice3" name="courseChoice3" value={requestForm.courseChoice3} onChange={handleRequestChange} className="input-field" />
                  </div>
                </div>
              )}

              <div>
                <label htmlFor="studentNotes" className="mb-1.5 block text-sm font-medium text-gray-200">Anything else we should know? <span className="font-normal text-gray-500">(optional)</span></label>
                <textarea id="studentNotes" name="studentNotes" value={requestForm.studentNotes} onChange={handleRequestChange} className="input-field" rows="3" placeholder="For example, the year you plan to study or a question for the team." />
              </div>

              <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
                <button type="button" onClick={() => setShowForm(false)} className="btn-secondary">Cancel</button>
                <button type="submit" disabled={saving} className="btn-primary disabled:opacity-60">{saving ? 'Sending…' : 'Send request'}</button>
              </div>
            </form>
          </section>
        </div>
      )}
    </main>
  );
};

const StatCard = ({ label, value, icon }) => (
  <div className="flex items-center justify-between rounded-xl border border-gray-800 bg-dark-card p-5">
    <div>
      <p className="text-sm text-gray-400">{label}</p>
      <p className="mt-2 text-3xl font-bold text-white">{value}</p>
    </div>
    <span className="rounded-lg bg-primary-blue/10 p-2.5 text-primary-blue">{icon}</span>
  </div>
);

const ProfileField = ({ label, value }) => (
  <div>
    <dt className="text-xs text-gray-500">{label}</dt>
    <dd className="mt-0.5 break-words text-gray-200">{value || 'Not provided'}</dd>
  </div>
);

export default StudentDashboard;
