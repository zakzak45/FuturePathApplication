import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Download,
  FileCheck2,
  FileText,
  GraduationCap,
  ExternalLink,
  LogOut,
  Plus,
  Upload,
  UserRound,
} from 'lucide-react';
import {
  applicationRequestAPI,
  authAPI,
  institutionAPI,
  studentAPI,
  studentDocumentAPI,
} from '../services/api';
import { saveBlobAsFile } from '../utils/downloadFile';
import { clearSession, getStoredUser, hasValidSession } from '../utils/auth';
import usePageMeta from '../utils/usePageMeta';

const serviceOptions = [
  { value: 'UNIVERSITY_APPLICATION', label: 'University application' },
  { value: 'TVET_APPLICATION', label: 'TVET college application' },
  { value: 'NSFAS_GUIDANCE', label: 'NSFAS guidance' },
  { value: 'CAO_APPLICATION', label: 'CAO application' },
];

const emptyRequest = {
  serviceType: 'UNIVERSITY_APPLICATION',
  institutionId: '',
  targetInstitution: '',
  institutionPreferenceIds: [],
  courseChoice1: '',
  courseChoice2: '',
  courseChoice3: '',
  studentNotes: '',
};

const coursePreferenceLabels = ['Most preferred', 'Second preference', 'Third preference'];

const statusClass = {
  PENDING: 'bg-yellow-400/10 text-yellow-200 border-yellow-400/20',
  DOCUMENTS_REQUIRED: 'bg-orange-400/10 text-orange-200 border-orange-400/20',
  IN_PROGRESS: 'bg-blue-400/10 text-blue-200 border-blue-400/20',
  SUBMITTED: 'bg-purple-400/10 text-purple-200 border-purple-400/20',
  COMPLETED: 'bg-emerald-400/10 text-emerald-200 border-emerald-400/20',
  REJECTED: 'bg-red-400/10 text-red-200 border-red-400/20',
  CANCELLED: 'bg-gray-500/10 text-gray-300 border-gray-500/20',
};

const serviceLabel = (serviceType) => (
  serviceOptions.find((option) => option.value === serviceType)?.label || serviceType
);

const errorMessage = (error) => (
  error.response?.data?.message
  || error.response?.data?.error
  || 'We could not load your information. Please try again.'
);

const documentCategoryLabel = (category) => ({
  ACADEMIC_RECORD: 'Academic record',
  LATEST_MATRIC_RESULT: 'Latest school / matric results',
  SUPPORTING_DOCUMENT: 'Other supporting document',
}[category] || category);

const formatDocumentSize = (sizeBytes) => (
  sizeBytes < 1024 * 1024
    ? `${Math.max(1, Math.round(sizeBytes / 1024))} KB`
    : `${(sizeBytes / (1024 * 1024)).toFixed(1)} MB`
);

const formatCycleDate = (value) => {
  if (!value) return null;
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day).toLocaleDateString('en-ZA', {
    day: 'numeric', month: 'long', year: 'numeric',
  });
};

const nsfasStatus = (cycle) => {
  const status = (cycle.status || 'DATES_NOT_ANNOUNCED').replace(/^EXPECTED_/, '');
  const labels = {
    OPEN: 'Open',
    OPENING_SOON: 'Opening soon',
    UPCOMING: 'Upcoming',
    CLOSED: 'Closed',
    DATES_NOT_ANNOUNCED: 'Dates not announced',
  };
  return `${cycle.expected ? 'Expected ' : ''}${labels[status] || labels.DATES_NOT_ANNOUNCED}`;
};

const safeHttpUrl = (value) => {
  try {
    const url = new URL(value);
    return ['https:', 'http:'].includes(url.protocol) ? url.href : null;
  } catch {
    return null;
  }
};

const StudentDashboard = () => {
  const navigate = useNavigate();
  const user = getStoredUser();
  usePageMeta('Student portal | FuturePath Applications', 'Your FuturePath student portal.', { noindex: true });
  const [profile, setProfile] = useState(null);
  const [requests, setRequests] = useState([]);
  const [documents, setDocuments] = useState([]);
  const [institutions, setInstitutions] = useState([]);
  const [nsfasInfo, setNsfasInfo] = useState(null);
  const [nsfasLoading, setNsfasLoading] = useState(true);
  const [nsfasError, setNsfasError] = useState('');
  const [requestForm, setRequestForm] = useState(emptyRequest);
  const [showForm, setShowForm] = useState(false);
  const [requestStep, setRequestStep] = useState('details');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const savingRequest = useRef(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [documentCategory, setDocumentCategory] = useState('ACADEMIC_RECORD');
  const [selectedDocument, setSelectedDocument] = useState(null);
  const [uploadingDocument, setUploadingDocument] = useState(false);
  const [documentError, setDocumentError] = useState('');
  const [documentNotice, setDocumentNotice] = useState('');
  const [editingProfile, setEditingProfile] = useState(false);
  const [profileForm, setProfileForm] = useState({});
  const [profileSaving, setProfileSaving] = useState(false);
  const [profileError, setProfileError] = useState('');
  const [profileNotice, setProfileNotice] = useState('');
  const nsfasCycles = nsfasInfo?.cycles || [];

  const institutionTypesFor = (serviceType) => {
    if (serviceType === 'CAO_APPLICATION') return ['CAO'];
    if (serviceType === 'TVET_APPLICATION') return ['PUBLIC_TVET_COLLEGE'];
    return ['UNIVERSITY', 'UNIVERSITY_OF_TECHNOLOGY'];
  };
  const institutionChoices = institutions.filter((institution) =>
    institutionTypesFor(requestForm.serviceType).includes(institution.type));
  const requestNeedsCoursePreferences = ['UNIVERSITY_APPLICATION', 'TVET_APPLICATION']
    .includes(requestForm.serviceType);
  const courseChoiceValues = [
    requestForm.courseChoice1,
    requestForm.courseChoice2,
    requestForm.courseChoice3,
  ].map((value) => value.trim());
  const enteredCourseChoices = courseChoiceValues.filter(Boolean);
  const hasDistinctCoursePreferences = new Set(
    enteredCourseChoices.map((value) => value.toLowerCase()),
  ).size === enteredCourseChoices.length;
  const coursePreferencesComplete = !requestNeedsCoursePreferences
    || (Boolean(requestForm.institutionId)
      && enteredCourseChoices.length === 3
      && hasDistinctCoursePreferences);
  const profileReady = Boolean(
    profile?.firstName?.trim()
      && profile?.lastName?.trim()
      && profile?.idNumber?.trim()
      && profile?.phoneNumber?.trim()
      && profile?.email?.trim(),
  );
  const canReviewRequest = profileReady && coursePreferencesComplete;
  const shouldSuggestLatestResults = ['Grade 11', 'Grade 12'].includes(profile?.gradeLevel);

  useEffect(() => {
    if (!showForm) return undefined;
    const handleKey = (event) => {
      if (event.key === 'Escape' && !saving) setShowForm(false);
    };
    window.addEventListener('keydown', handleKey);
    return () => window.removeEventListener('keydown', handleKey);
  }, [showForm, saving]);

  useEffect(() => {
    if (!hasValidSession('STUDENT')) {
      navigate('/login', { replace: true });
      return undefined;
    }

    let active = true;
    const loadPortal = async () => {
      try {
        const [profileResponse, requestResponse, institutionResponse] = await Promise.all([
          studentAPI.getById(user.studentId),
          applicationRequestAPI.getByStudentId(user.studentId),
          institutionAPI.getAll(),
        ]);
        if (!active) return;
        setProfile(profileResponse.data);
        setRequests(requestResponse.data);
        setInstitutions(institutionResponse.data);
        const documentResponse = await studentDocumentAPI.getByStudentId(user.studentId);
        if (active) setDocuments(documentResponse.data);
      } catch (loadError) {
        if (active) setError(errorMessage(loadError));
      } finally {
        if (active) setLoading(false);
      }
    };

    loadPortal();
    return () => { active = false; };
  }, [navigate, user?.role, user?.studentId]);

  useEffect(() => {
    let active = true;
    institutionAPI.getNsfas()
      .then((response) => {
        if (active) setNsfasInfo(response.data);
      })
      .catch((loadError) => {
        if (active) {
          setNsfasError(
            loadError.response?.data?.message || 'NSFAS application dates could not be loaded.',
          );
        }
      })
      .finally(() => {
        if (active) setNsfasLoading(false);
      });
    return () => { active = false; };
  }, []);

  const startEditingProfile = () => {
    if (!profile) return;
    setProfileForm({
      firstName: profile.firstName || '',
      lastName: profile.lastName || '',
      idNumber: profile.idNumber || '',
      phoneNumber: profile.phoneNumber || '',
      schoolName: profile.schoolName || '',
      gradeLevel: profile.gradeLevel || '',
      province: profile.province || '',
      guardianName: profile.guardianName || '',
      guardianPhone: profile.guardianPhone || '',
      residentialAddress: profile.residentialAddress || '',
    });
    setProfileError('');
    setProfileNotice('');
    setEditingProfile(true);
  };

  const handleSaveProfile = async (event) => {
    event.preventDefault();
    setProfileSaving(true);
    setProfileError('');
    setProfileNotice('');
    try {
      const response = await studentAPI.update(user.studentId, profileForm);
      setProfile(response.data);
      setEditingProfile(false);
      setProfileNotice('Your profile has been updated.');
    } catch (saveError) {
      setProfileError(errorMessage(saveError));
    } finally {
      setProfileSaving(false);
    }
  };

  const handleRequestChange = (event) => {
    const { name, value } = event.target;
    setRequestForm((current) => ({
      ...current,
      [name]: value,
      ...(name === 'serviceType' ? {
        institutionId: '',
        targetInstitution: '',
        institutionPreferenceIds: [],
        courseChoice1: '',
        courseChoice2: '',
        courseChoice3: '',
      } : {}),
      ...(name === 'institutionId' ? {
        institutionPreferenceIds: value ? [Number(value)] : [],
        courseChoice1: '',
        courseChoice2: '',
        courseChoice3: '',
      } : {}),
    }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (requestStep === 'details') {
      if (!canReviewRequest) return;
      setError('');
      setRequestStep('review');
      return;
    }
    if (savingRequest.current) return;
    savingRequest.current = true;
    setSaving(true);
    setError('');
    setNotice('');

    try {
      const response = await applicationRequestAPI.create({
        ...requestForm,
        studentId: user.studentId,
        institutionId: requestForm.institutionId ? Number(requestForm.institutionId) : null,
        institutionPreferenceIds: requestForm.institutionPreferenceIds.map(Number),
        courseChoice1: requestForm.courseChoice1.trim(),
        courseChoice2: requestForm.courseChoice2.trim(),
        courseChoice3: requestForm.courseChoice3.trim(),
      });
      setRequests((current) => [response.data, ...current]);
      setRequestForm(emptyRequest);
      setShowForm(false);
      setRequestStep('details');
      setNotice('Your request has been sent to FuturePath for review.');
    } catch (submitError) {
      setError(errorMessage(submitError));
    } finally {
      savingRequest.current = false;
      setSaving(false);
    }
  };

  const handleLogout = async () => {
    try {
      await authAPI.logout();
    } catch {
      // The local session must still be cleared so a shared device is left signed out.
    } finally {
      clearSession();
      navigate('/', { replace: true });
    }
  };

  const handleUploadDocument = async (event) => {
    event.preventDefault();
    if (!selectedDocument) {
      setDocumentError('Choose a document to upload.');
      return;
    }

    setUploadingDocument(true);
    setDocumentError('');
    setDocumentNotice('');
    const form = event.currentTarget;
    const formData = new FormData();
    formData.append('category', documentCategory);
    formData.append('file', selectedDocument);

    try {
      const response = await studentDocumentAPI.upload(user.studentId, formData);
      setDocuments((current) => [response.data, ...current]);
      setSelectedDocument(null);
      setDocumentCategory('ACADEMIC_RECORD');
      form.reset();
      setDocumentNotice('Your document was uploaded for the FuturePath team to review.');
    } catch (uploadError) {
      setDocumentError(errorMessage(uploadError));
    } finally {
      setUploadingDocument(false);
    }
  };

  const handleDocumentDownload = async (documentRecord) => {
    try {
      const response = await studentDocumentAPI.download(documentRecord.id);
      saveBlobAsFile(response.data, documentRecord.originalFilename);
    } catch (downloadError) {
      setDocumentError(errorMessage(downloadError));
    }
  };

  const startRequest = (serviceType = 'UNIVERSITY_APPLICATION') => {
    setRequestForm({ ...emptyRequest, serviceType });
    setRequestStep('details');
    setError('');
    setNotice('');
    setShowForm(true);
  };

  const closeRequestForm = () => {
    if (!saving) setShowForm(false);
  };

  if (loading) {
    return (
      <main id="main-content" className="min-h-screen bg-dark-bg" aria-busy="true">
        <div className="mx-auto max-w-7xl space-y-6 px-4 py-8 sm:px-6 lg:px-8">
          <span className="sr-only" role="status">Loading your student portal…</span>
          <div className="skeleton h-48 w-full rounded-3xl" aria-hidden="true" />
          <div className="grid gap-6 lg:grid-cols-[minmax(0,1.7fr)_minmax(280px,1fr)]">
            <div className="space-y-4">
              <div className="skeleton h-6 w-40" aria-hidden="true" />
              <div className="skeleton h-36 w-full rounded-2xl" aria-hidden="true" />
              <div className="skeleton h-36 w-full rounded-2xl" aria-hidden="true" />
            </div>
            <div className="skeleton h-72 w-full rounded-2xl" aria-hidden="true" />
          </div>
        </div>
      </main>
    );
  }

  return (
    <main id="main-content" className="min-h-screen bg-dark-bg">
      <header className="sticky top-0 z-30 border-b border-white/5 bg-dark-bg/85 backdrop-blur-xl">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3.5 sm:px-6 lg:px-8">
          <div className="flex items-center gap-3">
            <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-indigo-500 to-violet-600 text-white shadow-lg shadow-indigo-950/40">
              <GraduationCap size={18} aria-hidden="true" />
            </span>
            <div>
              <p className="text-sm font-semibold text-white">FuturePath</p>
              <p className="text-[11px] text-gray-500">Student portal</p>
            </div>
          </div>
          <div className="flex items-center gap-2">
            <span className="hidden rounded-full border border-white/10 bg-white/5 px-3 py-1.5 text-xs text-gray-300 sm:inline">
              {profile?.email || user?.email}
            </span>
            <button type="button" onClick={handleLogout} className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm text-gray-300 transition hover:bg-white/5 hover:text-white">
              <LogOut size={16} aria-hidden="true" /> Sign out
            </button>
          </div>
        </div>
      </header>

      <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        {error && !showForm && (
          <div role="alert" className="mb-5 rounded-xl border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">{error}</div>
        )}
        {notice && (
          <div role="status" className="mb-5 rounded-xl border border-emerald-500/40 bg-emerald-950/40 px-4 py-3 text-sm text-emerald-200">{notice}</div>
        )}

        <section className="relative overflow-hidden rounded-3xl border border-white/10 bg-gradient-to-br from-indigo-600/30 via-purple-600/15 to-amber-400/10 p-6 sm:p-9">
          <div className="pointer-events-none absolute -right-16 -top-20 h-64 w-64 rounded-full bg-violet-500/20 blur-3xl" aria-hidden="true" />
          <div className="pointer-events-none absolute -bottom-24 left-1/3 h-56 w-56 rounded-full bg-amber-400/10 blur-3xl" aria-hidden="true" />
          <div className="relative flex flex-col gap-8 lg:flex-row lg:items-end lg:justify-between">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.25em] text-indigo-200">FuturePath · Student space</p>
              <h1 className="mt-3 text-3xl font-bold text-white sm:text-4xl">
                Hi, {profile?.firstName || user.name} <span aria-hidden="true">👋</span>
              </h1>
              <p className="mt-3 max-w-xl text-sm leading-6 text-gray-300">
                Keep your documents in one place and follow every request you send to the FuturePath team.
              </p>
              <div className="mt-6 flex flex-wrap gap-3">
                <button type="button" onClick={() => startRequest()} className="btn-primary inline-flex items-center gap-2">
                  <Plus size={18} aria-hidden="true" /> Start a request
                </button>
                <Link to="/student/institutions" className="inline-flex items-center rounded-lg border border-white/15 bg-white/5 px-4 py-2.5 text-sm font-medium text-white transition hover:bg-white/10">
                  Browse institutions
                </Link>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <StatCard value={requests.length} label="Requests" />
              <StatCard value={documents.length} label="Documents" />
            </div>
          </div>
        </section>

        <div className="mt-8 grid items-start gap-6 lg:grid-cols-[minmax(0,1.7fr)_minmax(280px,1fr)]">
          <section>
            <div className="mb-5 flex flex-wrap items-end justify-between gap-4">
              <div>
                <p className="text-xs font-semibold uppercase tracking-[0.2em] text-indigo-300">Step 2 · Track your applications</p>
                <h2 className="mt-1 text-xl font-semibold text-white">My requests</h2>
                <p className="mt-1 text-sm text-gray-400">Your FuturePath team will review and update each request here.</p>
              </div>
              <button type="button" onClick={() => startRequest()} className="btn-primary inline-flex items-center gap-2">
                <Plus size={18} aria-hidden="true" /> New request
              </button>
            </div>

            {requests.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-white/10 bg-dark-card/70 px-6 py-12 text-center">
                <FileText className="mx-auto mb-3 text-gray-500" size={34} aria-hidden="true" />
                <h3 className="font-semibold text-white">No requests yet</h3>
                <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-gray-400">Choose a service to ask FuturePath for application or NSFAS guidance.</p>
                <button type="button" onClick={() => startRequest()} className="btn-primary mt-5">Start a request</button>
              </div>
            ) : (
              <div className="space-y-4">
                {requests.map((request) => (
                  <article key={request.id} className="rounded-2xl border border-white/10 bg-dark-card p-5 sm:p-6">
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div>
                        <p className="text-sm font-medium text-indigo-300">{serviceLabel(request.serviceType)}</p>
                        <h3 className="mt-1 text-lg font-semibold text-white">{request.institutionName || 'NSFAS assistance'}</h3>
                        <p className="mt-1 text-xs text-gray-500">Reference {request.referenceNumber}</p>
                      </div>
                      <span className={`rounded-full border px-3 py-1 text-xs font-medium ${statusClass[request.status] || 'border-gray-500/20 bg-gray-500/10 text-gray-200'}`}>
                        {request.status?.replaceAll('_', ' ')}
                      </span>
                    </div>
                    {request.institutionPreferences?.length > 0 && (
                      <PreferenceList label="Institutions selected" values={request.institutionPreferences} />
                    )}
                    {request.coursePreferences?.length > 0 && (
                          <CoursePreferenceList values={request.coursePreferences} />
                        )}
                        {!request.coursePreferences?.length && [request.courseChoice1, request.courseChoice2, request.courseChoice3].some(Boolean) && (
                          <CoursePreferenceList
                            values={[request.courseChoice1, request.courseChoice2, request.courseChoice3].filter(Boolean)}
                          />
                    )}
                    <div className="mt-4 flex flex-wrap gap-x-5 gap-y-2 border-t border-white/10 pt-4 text-xs text-gray-400">
                      <span>
                        Documents: {request.documentsUploaded
                          ? 'Reviewed'
                          : documents.length > 0 ? 'Uploaded — awaiting review' : 'Not uploaded'}
                      </span>
                    </div>
                    {request.adminNotes && (
                      <div className="mt-4 rounded-xl bg-dark-accent/70 p-3">
                        <p className="text-xs font-medium text-gray-400">
                          {request.status === 'DOCUMENTS_REQUIRED' ? 'Documents needed from you' : 'Update from FuturePath'}
                        </p>
                        <p className="mt-1 whitespace-pre-wrap text-sm text-gray-200">{request.adminNotes}</p>
                      </div>
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>

          <aside className="space-y-5">
            <section className="rounded-2xl border border-white/10 bg-dark-card p-5">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <UserRound size={18} className="text-indigo-300" aria-hidden="true" />
                  <h2 className="font-semibold text-white">My profile</h2>
                </div>
                {profile && !editingProfile && (
                  <button type="button" onClick={startEditingProfile} className="text-xs font-medium text-primary-blue hover:text-blue-300">
                    Edit
                  </button>
                )}
              </div>
              {profileError && <p role="alert" className="mt-3 rounded-lg border border-red-500/40 bg-red-950/40 px-3 py-2 text-xs text-red-200">{profileError}</p>}
              {profileNotice && <p role="status" className="mt-3 rounded-lg border border-emerald-500/40 bg-emerald-950/40 px-3 py-2 text-xs text-emerald-200">{profileNotice}</p>}
              {profile && editingProfile && (
                <form onSubmit={handleSaveProfile} className="mt-4 space-y-3 text-sm">
                  {[
                    ['firstName', 'First name'],
                    ['lastName', 'Last name'],
                    ['idNumber', 'ID or passport number'],
                    ['phoneNumber', 'Cellphone number'],
                    ['schoolName', 'School or last institution'],
                    ['gradeLevel', 'Current study stage'],
                    ['province', 'Province'],
                    ['guardianName', 'Parent or guardian name'],
                    ['guardianPhone', 'Parent or guardian phone'],
                  ].map(([field, label]) => (
                    <div key={field}>
                      <label htmlFor={`profile-${field}`} className="mb-1 block text-xs font-medium text-gray-300">{label}</label>
                      <input
                        id={`profile-${field}`}
                        name={field}
                        value={profileForm[field] || ''}
                        onChange={(event) => setProfileForm((current) => ({ ...current, [field]: event.target.value }))}
                        className="input-field"
                      />
                    </div>
                  ))}
                  <div>
                    <label htmlFor="profile-residentialAddress" className="mb-1 block text-xs font-medium text-gray-300">Residential address</label>
                    <textarea
                      id="profile-residentialAddress"
                      name="residentialAddress"
                      rows="2"
                      value={profileForm.residentialAddress || ''}
                      onChange={(event) => setProfileForm((current) => ({ ...current, residentialAddress: event.target.value }))}
                      className="input-field"
                    />
                  </div>
                  <div className="flex gap-2">
                    <button type="submit" disabled={profileSaving} className="btn-primary flex-1 text-xs disabled:opacity-60">
                      {profileSaving ? 'Saving…' : 'Save profile'}
                    </button>
                    <button type="button" onClick={() => setEditingProfile(false)} className="rounded-lg border border-gray-700 px-3 text-xs text-gray-300">
                      Cancel
                    </button>
                  </div>
                </form>
              )}
              {profile && !editingProfile && (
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

            <section className="rounded-2xl border border-white/10 bg-dark-card p-5">
              <div className="flex items-center gap-2">
                <FileCheck2 size={18} className="text-indigo-300" aria-hidden="true" />
                <h2 className="font-semibold text-white">Application preparation</h2>
              </div>
              <p className="mt-2 text-xs leading-5 text-gray-400">
                Upload academic records and other supporting documents to your profile. The FuturePath team can review them.
              </p>
              {shouldSuggestLatestResults && (
                <p className="mt-3 rounded-xl border border-indigo-400/20 bg-indigo-500/10 p-3 text-xs leading-5 text-indigo-100">
                  As a Grade {profile.gradeLevel.slice(-2)} learner, upload your latest available school results. Grade 12 learners should include their latest matric results when available.
                </p>
              )}
              <form onSubmit={handleUploadDocument} className="mt-4 space-y-3">
                <div>
                  <label htmlFor="documentCategory" className="mb-1.5 block text-xs font-medium text-gray-300">Document type</label>
                  <select
                    id="documentCategory"
                    value={documentCategory}
                    onChange={(event) => setDocumentCategory(event.target.value)}
                    className="input-field text-sm"
                  >
                    <option value="ACADEMIC_RECORD">Academic record</option>
                    {shouldSuggestLatestResults && (
                      <option value="LATEST_MATRIC_RESULT">Latest school / matric results</option>
                    )}
                    <option value="SUPPORTING_DOCUMENT">Other supporting document</option>
                  </select>
                </div>
                <div>
                  <label htmlFor="studentDocument" className="mb-1.5 block text-xs font-medium text-gray-300">Choose a file</label>
                  <input
                    id="studentDocument"
                    type="file"
                    accept=".pdf,.png,.jpg,.jpeg,application/pdf,image/png,image/jpeg"
                    onChange={(event) => setSelectedDocument(event.target.files?.[0] || null)}
                    required
                    className="block w-full cursor-pointer rounded-lg border border-gray-700 bg-dark-bg p-2 text-xs text-gray-300 file:mr-3 file:rounded-md file:border-0 file:bg-primary-blue/20 file:px-3 file:py-2 file:text-xs file:font-semibold file:text-blue-200 hover:file:bg-primary-blue/30"
                  />
                  <p className="mt-1 text-[11px] text-gray-500">PDF, PNG or JPEG · 10 MB maximum per file. Add multiple documents one at a time.</p>
                </div>
                {documentError && <p role="alert" className="text-xs text-red-300">{documentError}</p>}
                {documentNotice && <p role="status" className="text-xs text-emerald-300">{documentNotice}</p>}
                <button type="submit" disabled={uploadingDocument || !selectedDocument} className="btn-primary inline-flex w-full items-center justify-center gap-2 disabled:cursor-not-allowed disabled:opacity-50">
                  <Upload size={15} aria-hidden="true" />
                  {uploadingDocument ? 'Uploading…' : 'Upload to profile'}
                </button>
              </form>

              <div className="mt-5 border-t border-white/10 pt-4">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-gray-400">Your uploaded documents</h3>
                {documents.length === 0 ? (
                  <p className="mt-2 text-xs text-gray-500">No documents uploaded yet.</p>
                ) : (
                  <ul className="mt-2 space-y-2">
                    {documents.map((documentRecord) => (
                      <li key={documentRecord.id} className="flex items-start justify-between gap-3 rounded-xl bg-dark-bg/60 p-3">
                        <div className="min-w-0">
                          <p className="break-all text-xs font-medium text-gray-200">{documentRecord.originalFilename}</p>
                          <p className="mt-1 text-[11px] text-gray-500">
                            {documentCategoryLabel(documentRecord.category)} · {formatDocumentSize(documentRecord.sizeBytes)}
                          </p>
                        </div>
                        <button
                          type="button"
                          onClick={() => handleDocumentDownload(documentRecord)}
                          className="shrink-0 rounded-md p-1.5 text-gray-400 hover:bg-dark-accent hover:text-white"
                          aria-label={`Download ${documentRecord.originalFilename}`}
                        >
                          <Download size={15} aria-hidden="true" />
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </section>

            <section className="rounded-2xl border border-white/10 bg-dark-card p-5">
              <div className="mb-4">
                <h2 className="font-semibold text-white">Need NSFAS guidance?</h2>
                <p className="mt-1 text-xs leading-5 text-gray-400">
                  FuturePath can help you prepare for an NSFAS application. Funding decisions are made by NSFAS.
                </p>
              </div>
              <div className="mb-4 flex flex-wrap gap-2">
                {safeHttpUrl(nsfasInfo?.officialWebsiteUrl) && (
                    <a
                      href={safeHttpUrl(nsfasInfo.officialWebsiteUrl)}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="inline-flex min-h-9 items-center gap-1.5 rounded-lg border border-white/10 px-3 py-2 text-xs font-medium text-gray-200 transition hover:border-indigo-300/40 hover:bg-white/5 hover:text-white"
                    >
                      NSFAS official website <ExternalLink size={13} aria-hidden="true" />
                    </a>
                )}
                {safeHttpUrl(nsfasInfo?.applicationPortalUrl) && (
                  <a
                    href={safeHttpUrl(nsfasInfo.applicationPortalUrl)}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-flex min-h-9 items-center gap-1.5 rounded-lg border border-white/10 px-3 py-2 text-xs font-medium text-gray-200 transition hover:border-indigo-300/40 hover:bg-white/5 hover:text-white"
                  >
                    NSFAS application portal <ExternalLink size={13} aria-hidden="true" />
                  </a>
                )}
              </div>
              {nsfasError && <p role="alert" className="mb-3 text-sm text-red-200">{nsfasError}</p>}
              {nsfasLoading ? (
                <div role="status" aria-label="Loading NSFAS dates" className="skeleton h-24 rounded-xl" />
              ) : nsfasCycles.length || nsfasInfo?.unannouncedIntakeYear ? (
                <div className="mb-4 space-y-3">
                  {nsfasCycles.map((cycle) => {
                    const expected = cycle.expected;
                    const statusLabel = nsfasStatus(cycle);
                    return (
                      <article key={cycle.id} className="rounded-xl border border-white/5 bg-black/15 p-4">
                        <div className="flex flex-wrap items-start justify-between gap-2">
                          <div>
                            <h3 className="font-medium text-white">{cycle.cycleName}</h3>
                            <p className="mt-1 text-xs text-gray-400">Academic year {cycle.intakeYear}</p>
                          </div>
                          <span className={`rounded-full border px-2.5 py-1 text-xs font-semibold ${
                            cycle.status?.endsWith('OPEN') && !cycle.status?.includes('EXPECTED')
                              ? 'border-emerald-400/30 bg-emerald-400/10 text-emerald-200'
                              : cycle.status?.includes('CLOSED')
                                ? 'border-gray-500/30 bg-gray-500/10 text-gray-300'
                                : 'border-amber-400/30 bg-amber-400/10 text-amber-100'
                          }`}>
                            {statusLabel}
                          </span>
                        </div>
                        <div className="mt-3 grid grid-cols-2 gap-3">
                          <div className="rounded-lg bg-white/[0.03] p-3">
                            <p className="text-[11px] font-medium uppercase tracking-wide text-gray-400">Opening date</p>
                            <p className="mt-1 text-sm font-semibold text-gray-100">
                              {formatCycleDate(cycle.displayOpeningDate) || 'Not yet announced'}
                            </p>
                          </div>
                          <div className="rounded-lg bg-white/[0.03] p-3">
                            <p className="text-[11px] font-medium uppercase tracking-wide text-gray-400">Closing date</p>
                            <p className="mt-1 text-sm font-semibold text-gray-100">
                              {formatCycleDate(cycle.displayClosingDate) || 'Not yet announced'}
                            </p>
                          </div>
                        </div>
                        <p className={`mt-1 text-xs ${cycle.lastVerifiedAt && !expected ? 'text-emerald-200' : 'text-amber-100'}`}>
                          {cycle.lastVerifiedAt && !expected
                            ? `Verified ${formatCycleDate(cycle.lastVerifiedAt)}`
                            : 'Unverified'}
                        </p>
                        {cycle.status === 'CLOSED' && !expected && (
                          <p className="mt-2 text-xs text-gray-500">Historical application window.</p>
                        )}
                        {safeHttpUrl(cycle.officialSourceUrl) && (
                          <a
                            href={safeHttpUrl(cycle.officialSourceUrl)}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="mt-2 inline-flex items-center gap-1 text-xs text-indigo-200 underline decoration-indigo-200/40 underline-offset-4 hover:text-white"
                          >
                            Official date source <ExternalLink size={12} aria-hidden="true" />
                          </a>
                        )}
                      </article>
                    );
                  })}
                  {nsfasInfo?.unannouncedIntakeYear && (
                    <article className="rounded-xl border border-white/5 bg-black/15 p-4">
                      <div className="flex flex-wrap items-start justify-between gap-2">
                        <div>
                          <h3 className="font-medium text-white">Academic year {nsfasInfo.unannouncedIntakeYear}</h3>
                          <p className="mt-1 text-xs text-gray-400">Application dates have not been published.</p>
                        </div>
                        <span className="rounded-full border border-gray-500/30 bg-gray-500/10 px-2.5 py-1 text-xs font-semibold text-gray-300">
                          Dates not announced
                        </span>
                      </div>
                      <div className="mt-3 grid grid-cols-2 gap-3">
                        <div className="rounded-lg bg-white/[0.03] p-3">
                          <p className="text-[11px] font-medium uppercase tracking-wide text-gray-400">Opening date</p>
                          <p className="mt-1 text-sm font-semibold text-gray-100">Not yet announced</p>
                        </div>
                        <div className="rounded-lg bg-white/[0.03] p-3">
                          <p className="text-[11px] font-medium uppercase tracking-wide text-gray-400">Closing date</p>
                          <p className="mt-1 text-sm font-semibold text-gray-100">Not yet announced</p>
                        </div>
                      </div>
                      <p className="mt-2 text-xs leading-5 text-gray-400">
                        Check NSFAS&apos;s official website for a verified announcement.
                      </p>
                    </article>
                  )}
                </div>
              ) : !nsfasError ? (
                <p className="mb-4 rounded-xl border border-white/5 bg-black/15 p-4 text-sm text-gray-300">
                  Dates not announced. Review eligibility and required supporting documents on the official NSFAS website.
                </p>
              ) : null}
              {nsfasInfo?.informationMessage && (
                <p className="mb-4 text-xs leading-5 text-gray-400">{nsfasInfo.informationMessage}</p>
              )}
              <article className="rounded-xl border border-indigo-400/25 bg-gradient-to-br from-indigo-500/15 to-transparent p-4">
                <h3 className="font-medium text-white">Personal support, one step at a time</h3>
                <p className="mt-2 text-sm text-gray-400">Ask questions, get help preparing your information, and follow your request from your portal.</p>
                <button type="button" onClick={() => startRequest('NSFAS_GUIDANCE')} className="btn-primary mt-4 w-full">
                  Request NSFAS guidance
                </button>
              </article>
            </section>
          </aside>
        </div>
      </div>

      {showForm && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4"
          role="presentation"
          onClick={(event) => { if (event.target === event.currentTarget) closeRequestForm(); }}
        >
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="request-title"
            className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl border border-gray-700 bg-dark-card p-6 shadow-2xl sm:p-8"
          >
            <h2 id="request-title" className="text-2xl font-bold text-white">
              {requestStep === 'review' ? 'Review your request' : 'Request assistance'}
            </h2>
            <p className="mt-2 text-sm text-gray-400">
              {requestStep === 'review'
                ? 'Check your details and preferences before sending this request to FuturePath.'
                : 'Your profile details and request information will be shared with the FuturePath team.'}
            </p>
            {error && (
              <p role="alert" className="mt-4 rounded-lg border border-red-500/40 bg-red-950/40 p-3 text-sm text-red-200">
                {error}
              </p>
            )}
            {!profileReady && (
              <p role="alert" className="mt-3 rounded-lg border border-amber-500/40 bg-amber-950/30 p-3 text-sm text-amber-200">
                Complete your name, ID/passport, email, and cellphone details before sending a request.
              </p>
            )}
            <form onSubmit={handleSubmit} className="mt-6 space-y-5">
              {requestStep === 'details' ? (
                <>
                  <div>
                    <label htmlFor="serviceType" className="mb-1.5 block text-sm font-medium text-gray-200">What do you need help with?</label>
                    <select id="serviceType" name="serviceType" value={requestForm.serviceType} onChange={handleRequestChange} className="input-field">
                      {serviceOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
                    </select>
                  </div>

                  {['UNIVERSITY_APPLICATION', 'TVET_APPLICATION', 'CAO_APPLICATION'].includes(requestForm.serviceType) && (
                    <div>
                      <label htmlFor="institutionId" className="mb-1.5 block text-sm font-medium text-gray-200">
                        {requestForm.serviceType === 'CAO_APPLICATION'
                          ? 'Application service'
                          : requestForm.serviceType === 'TVET_APPLICATION' ? 'Public TVET college' : 'Public university'}
                      </label>
                      <select
                        id="institutionId"
                        name="institutionId"
                        value={requestForm.institutionId}
                        onChange={handleRequestChange}
                        className="input-field"
                        required
                        aria-describedby="institution-help"
                      >
                        <option value="">Select an option</option>
                        {institutionChoices.map((institution) => (
                          <option key={institution.id} value={institution.id}>{institution.name}</option>
                        ))}
                      </select>
                      <p id="institution-help" className="mt-1.5 text-xs text-gray-400">
                        {institutionChoices.length === 0
                          ? 'No supported institutions are currently listed. Contact FuturePath for help.'
                          : requestForm.serviceType === 'CAO_APPLICATION'
                            ? 'Choose the existing CAO application service.'
                            : 'Only supported public institutions are available in this request.'}
                      </p>
                    </div>
                  )}

                  {requestNeedsCoursePreferences && (
                    <section className="space-y-4 rounded-xl border border-white/10 bg-white/[0.03] p-4 sm:p-5" aria-labelledby="course-preferences-title">
                      <div>
                        <h3 id="course-preferences-title" className="font-semibold text-white">Course preferences</h3>
                        <p className="mt-1 text-sm text-gray-400">
                          Type three different courses in preference order. The FuturePath team can confirm availability with the institution.
                        </p>
                      </div>
                      <div className="grid gap-3 md:grid-cols-3">
                        {coursePreferenceLabels.map((label, index) => {
                          const name = `courseChoice${index + 1}`;
                          return (
                            <div key={label} className="rounded-xl border border-white/10 bg-dark-bg/70 p-3.5">
                              <label htmlFor={name} className="mb-2 block text-sm font-medium text-gray-100">
                                {index + 1}. {label}
                              </label>
                              <input
                                id={name}
                                name={name}
                                type="text"
                                value={requestForm[name]}
                                onChange={handleRequestChange}
                                maxLength={255}
                                required
                                disabled={!requestForm.institutionId}
                                placeholder="Type a course name"
                                className="input-field text-sm disabled:cursor-not-allowed disabled:opacity-60"
                              />
                            </div>
                          );
                        })}
                      </div>
                      {requestForm.institutionId && enteredCourseChoices.length < 3 && (
                        <p className="text-xs text-amber-200">
                          Type all three course preferences before continuing.
                        </p>
                      )}
                      {enteredCourseChoices.length > 1 && !hasDistinctCoursePreferences && (
                        <p role="alert" className="text-sm text-red-200">
                          Enter three different course names; duplicates are not allowed.
                        </p>
                      )}
                    </section>
                  )}

                  <div>
                    <label htmlFor="studentNotes" className="mb-1.5 block text-sm font-medium text-gray-200">Additional notes <span className="font-normal text-gray-500">(optional)</span></label>
                    <p className="mb-2 text-xs text-gray-400">Share study interests, funding needs, or a question for the team.</p>
                    <textarea id="studentNotes" name="studentNotes" value={requestForm.studentNotes} onChange={handleRequestChange} className="input-field" rows="3" maxLength={2000} placeholder="Add any details that will help us support your application." />
                  </div>

                  <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
                    <button type="button" onClick={closeRequestForm} className="btn-secondary">Cancel</button>
                    <button type="submit" disabled={saving || !canReviewRequest} className="btn-primary disabled:cursor-not-allowed disabled:opacity-60">
                      {!profileReady ? 'Complete your profile first' : 'Review request'}
                    </button>
                  </div>
                </>
              ) : (
                <>
                  <dl className="grid gap-4 rounded-xl border border-white/10 bg-white/[0.03] p-4 sm:grid-cols-2 sm:p-5">
                    <ProfileField label="Service" value={serviceLabel(requestForm.serviceType)} />
                    <ProfileField
                      label={requestForm.serviceType === 'NSFAS_GUIDANCE' ? 'Request type' : 'Institution'}
                      value={requestForm.serviceType === 'NSFAS_GUIDANCE'
                        ? 'NSFAS guidance from FuturePath'
                        : institutionChoices.find((institution) => institution.id === Number(requestForm.institutionId))?.name}
                    />
                    <ProfileField label="Student" value={`${profile?.firstName || ''} ${profile?.lastName || ''}`.trim()} />
                    <ProfileField label="Email" value={profile?.email} />
                    <ProfileField label="Cellphone" value={profile?.phoneNumber} />
                    <ProfileField label="ID / passport" value={profile?.idNumber} />
                  </dl>
                  {enteredCourseChoices.length > 0 && (
                    <CoursePreferenceList
                      values={enteredCourseChoices}
                    />
                  )}
                  {requestForm.studentNotes && (
                    <div className="rounded-xl border border-white/10 bg-white/[0.03] p-4">
                      <p className="text-xs uppercase tracking-wide text-gray-400">Additional notes</p>
                      <p className="mt-2 whitespace-pre-wrap text-sm text-gray-200">{requestForm.studentNotes}</p>
                    </div>
                  )}
                  {requestForm.serviceType === 'NSFAS_GUIDANCE' && (
                    <p className="rounded-lg border border-indigo-400/20 bg-indigo-400/5 p-3 text-sm text-gray-300">
                      This request goes to FuturePath for guidance. It does not submit an application to NSFAS.
                    </p>
                  )}
                  <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
                    <button type="button" onClick={() => setRequestStep('details')} disabled={saving} className="btn-secondary">
                      Back to details
                    </button>
                    <button type="submit" disabled={saving} className="btn-primary disabled:cursor-not-allowed disabled:opacity-60">
                      {saving ? 'Sending request…' : 'Submit request'}
                    </button>
                  </div>
                </>
              )}
            </form>
          </section>
        </div>
      )}
    </main>
  );
};

const StatCard = ({ value, label }) => (
  <div className="min-w-[88px] rounded-2xl border border-white/10 bg-white/5 px-4 py-3 backdrop-blur">
    <p className="text-2xl font-bold text-white">{value}</p>
    <p className="mt-0.5 text-[11px] uppercase tracking-wide text-gray-400">{label}</p>
  </div>
);

const ProfileField = ({ label, value }) => (
  <div>
    <dt className="text-xs text-gray-500">{label}</dt>
    <dd className="mt-0.5 break-words text-gray-200">{value || 'Not provided'}</dd>
  </div>
);

const PreferenceList = ({ label, values }) => (
  <div className="mt-4">
    <p className="text-xs uppercase tracking-wide text-gray-500">{label}</p>
    <p className="mt-1 text-sm text-gray-200">{values.join(' · ')}</p>
  </div>
);

const CoursePreferenceList = ({ values }) => (
  <div className="mt-4 rounded-xl border border-white/10 bg-white/[0.03] p-4">
    <p className="text-xs uppercase tracking-wide text-gray-400">Course preferences</p>
    <ol className="mt-2 space-y-2">
      {values.map((value, index) => (
        <li key={`${index}-${value}`} className="flex gap-3 text-sm text-gray-200">
          <span className="w-32 shrink-0 font-medium text-indigo-200">{coursePreferenceLabels[index]}</span>
          <span>{value}</span>
        </li>
      ))}
    </ol>
  </div>
);

export default StudentDashboard;
