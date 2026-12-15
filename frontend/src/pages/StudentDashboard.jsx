import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowUpRight,
  Building2,
  CalendarDays,
  ChevronDown,
  Download,
  ExternalLink,
  FileCheck2,
  FileText,
  GraduationCap,
  LogOut,
  Plus,
  Upload,
  UserRound,
} from 'lucide-react';
import {
  applicationRequestAPI,
  authAPI,
  bursaryAPI,
  institutionAPI,
  studentAPI,
  studentDocumentAPI,
} from '../services/api';
import { saveBlobAsFile } from '../utils/downloadFile';
import {
  publicTvetAdmissions2027,
  universityAdmissions2027,
} from '../data/admissionsCalendar2027';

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
  institutionPreferenceIds: [],
  coursePreferenceIds: [],
  bursaryPreferenceIds: [],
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

const StudentDashboard = () => {
  const navigate = useNavigate();
  const user = JSON.parse(localStorage.getItem('user') || 'null');
  const [profile, setProfile] = useState(null);
  const [requests, setRequests] = useState([]);
  const [documents, setDocuments] = useState([]);
  const [institutions, setInstitutions] = useState([]);
  const [bursaries, setBursaries] = useState([]);
  const [showAdmissionsDates, setShowAdmissionsDates] = useState(false);
  const [requestForm, setRequestForm] = useState(emptyRequest);
  const [showForm, setShowForm] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [documentCategory, setDocumentCategory] = useState('ACADEMIC_RECORD');
  const [selectedDocument, setSelectedDocument] = useState(null);
  const [uploadingDocument, setUploadingDocument] = useState(false);
  const [documentError, setDocumentError] = useState('');
  const [documentNotice, setDocumentNotice] = useState('');

  const institutionType = requestForm.serviceType === 'CAO_APPLICATION'
    ? 'CAO'
    : requestForm.serviceType === 'TVET_APPLICATION' ? 'TVET_COLLEGE' : 'UNIVERSITY';
  const institutionChoices = useMemo(
    () => institutions.filter((institution) => institution.type === institutionType),
    [institutions, institutionType],
  );
  const profileReady = Boolean(
    profile?.firstName?.trim()
      && profile?.lastName?.trim()
      && profile?.idNumber?.trim()
      && profile?.phoneNumber?.trim()
      && profile?.email?.trim(),
  );
  const shouldSuggestLatestResults = ['Grade 11', 'Grade 12'].includes(profile?.gradeLevel);

  useEffect(() => {
    if (!user || user.role !== 'STUDENT' || !sessionStorage.getItem('authToken')) {
      navigate('/login', { replace: true });
      return undefined;
    }

    let active = true;
    const loadPortal = async () => {
      try {
        const [profileResponse, requestResponse, institutionResponse, bursaryResponse] = await Promise.all([
          studentAPI.getById(user.studentId),
          applicationRequestAPI.getByStudentId(user.studentId),
          institutionAPI.getAll(),
          bursaryAPI.getAll(),
        ]);
        if (!active) return;
        setProfile(profileResponse.data);
        setRequests(requestResponse.data);
        setInstitutions(institutionResponse.data);
        setBursaries(bursaryResponse.data);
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

  const refreshRequests = async () => {
    const response = await applicationRequestAPI.getByStudentId(user.studentId);
    setRequests(response.data);
  };

  const handleRequestChange = (event) => {
    const { name, value } = event.target;
    setRequestForm((current) => ({
      ...current,
      [name]: value,
      ...(name === 'serviceType' ? {
        institutionId: '',
        targetInstitution: '',
        courseChoice1: '',
        courseChoice2: '',
        courseChoice3: '',
        institutionPreferenceIds: [],
        coursePreferenceIds: [],
      } : {}),
      ...(name === 'institutionId' ? {
        institutionPreferenceIds: value ? [Number(value)] : [],
        coursePreferenceIds: [],
        courseChoice1: '',
        courseChoice2: '',
        courseChoice3: '',
      } : {}),
      ...(name === 'targetInstitution' && current.serviceType === 'TVET_APPLICATION' ? {
        institutionPreferenceIds: institutions
          .filter((institution) => institution.type === 'TVET_COLLEGE' && institution.name === value)
          .map((institution) => institution.id),
        courseChoice1: '',
        courseChoice2: '',
        courseChoice3: '',
      } : {}),
      ...(name === 'courseChoice1' ? {
        coursePreferenceIds: [],
      } : {}),
    }));
  };

  const togglePreference = (field, id, checked) => {
    setRequestForm((current) => {
      const values = new Set(current[field].map(Number));
      if (checked) values.add(Number(id));
      else values.delete(Number(id));
      return { ...current, [field]: [...values] };
    });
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
        institutionPreferenceIds: requestForm.institutionPreferenceIds.map(Number),
        coursePreferenceIds: requestForm.coursePreferenceIds.map(Number),
        bursaryPreferenceIds: requestForm.bursaryPreferenceIds.map(Number),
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
    authAPI.logout().then(() => {
      sessionStorage.removeItem('authToken');
      localStorage.removeItem('user');
      navigate('/', { replace: true });
    }).catch(() => {
      setError('Could not securely sign out. Check your connection and try again.');
    });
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
        <div className="mx-auto max-w-7xl px-4 py-4 sm:px-6 lg:px-8">
          <div className="flex items-center justify-between gap-4">
            <div>
              <p className="text-sm text-primary-blue">Student portal</p>
              <h1 className="mt-1 text-2xl font-bold text-white">Welcome, {profile?.firstName || user.name}</h1>
            </div>
            <button type="button" onClick={handleLogout} className="inline-flex items-center gap-2 rounded-lg px-3 py-2 text-sm text-gray-300 hover:bg-dark-accent hover:text-white">
              <LogOut size={17} aria-hidden="true" /> Sign out
            </button>
          </div>
        </div>
      </header>

      <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        {error && <div role="alert" className="mb-5 rounded-lg border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">{error}</div>}
        {notice && <div role="status" className="mb-5 rounded-lg border border-green-500/40 bg-green-950/40 px-4 py-3 text-sm text-green-200">{notice}</div>}

        <button
          type="button"
          onClick={() => setShowAdmissionsDates((current) => !current)}
          aria-expanded={showAdmissionsDates}
          aria-controls="admissions-dates"
          className="mb-8 inline-flex items-center gap-2 rounded-xl border border-primary-blue/40 bg-gradient-to-r from-primary-blue/15 to-primary-purple/15 px-4 py-3 text-sm font-semibold text-blue-100 shadow-lg shadow-blue-950/20 transition hover:border-primary-blue/70 hover:from-primary-blue/25 hover:to-primary-purple/25"
        >
          <CalendarDays size={18} aria-hidden="true" />
          {showAdmissionsDates ? 'Hide universities and colleges' : 'Explore universities and colleges'}
          <ChevronDown
            size={16}
            aria-hidden="true"
            className={`transition-transform ${showAdmissionsDates ? 'rotate-180' : ''}`}
          />
        </button>

        <section
          id="admissions-dates"
          hidden={!showAdmissionsDates}
          className="mb-8 scroll-mt-5 overflow-hidden rounded-2xl border border-gray-800 bg-dark-card shadow-2xl shadow-black/20"
        >
          <div className="border-b border-gray-800 bg-gradient-to-r from-primary-blue/15 via-primary-purple/10 to-transparent p-5 sm:p-7">
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div className="flex items-start gap-3">
                <span className="rounded-xl bg-primary-blue/15 p-3 text-blue-300">
                  <CalendarDays size={22} aria-hidden="true" />
                </span>
                <div>
                  <p className="text-xs font-semibold uppercase tracking-[0.18em] text-blue-300">Your next chapter</p>
                  <h2 className="mt-1 text-2xl font-bold text-white">2027 application dates</h2>
                  <p className="mt-2 max-w-2xl text-sm leading-6 text-gray-300">
                    Find your institution, mark the dates, and follow its official website for programme-specific or late application updates.
                  </p>
                </div>
              </div>
              <span className="rounded-full border border-blue-400/25 bg-blue-400/10 px-3 py-1.5 text-xs font-semibold tracking-wide text-blue-200">
                2027 INTAKE
              </span>
            </div>
          </div>

          <div className="space-y-9 p-5 sm:p-7">
            <AdmissionsDateGroup
              title="Public universities"
              description="General undergraduate application windows"
              rows={universityAdmissions2027}
              icon={GraduationCap}
              accent="university"
            />
            <AdmissionsDateGroup
              title="Public TVET colleges"
              description="National main application window; check college sites for course-specific dates"
              rows={publicTvetAdmissions2027}
              icon={Building2}
              accent="college"
            />
          </div>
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
                    {request.institutionPreferences?.length > 0 && (
                      <PreferenceList label="Institutions selected" values={request.institutionPreferences} />
                    )}
                    {request.coursePreferences?.length > 0 && (
                      <PreferenceList label="Catalog courses selected" values={request.coursePreferences} />
                    )}
                    {(request.bursaryPreferences?.length > 0 || request.otherBursaries) && (
                      <PreferenceList
                        label="Other bursaries selected"
                        values={[...(request.bursaryPreferences || []), request.otherBursaries].filter(Boolean)}
                      />
                    )}
                    {request.subjectMarks?.length > 0 && (
                      <PreferenceList
                        label="Subject marks shared with FuturePath"
                        values={request.subjectMarks.map((subject) => `${subject.subjectName}: ${subject.mark}%${subject.lifeOrientation ? ' (LO)' : ''}`)}
                      />
                    )}
                    <div className="mt-4 flex flex-wrap gap-x-5 gap-y-2 border-t border-gray-800 pt-4 text-xs text-gray-400">
                      <span>Assistance fee: R{request.assistanceFee}</span>
                      <span>
                        Documents: {request.documentsUploaded
                          ? 'Reviewed'
                          : documents.length > 0 ? 'Uploaded — awaiting review' : 'Not uploaded'}
                      </span>
                      <span>Payment: {request.paymentReceived ? 'Received' : 'Pending'}</span>
                    </div>
                    {request.adminNotes && (
                      <div className="mt-4 rounded-lg bg-dark-accent/70 p-3">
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
              <p className="mt-2 text-xs leading-5 text-gray-400">
                Upload academic records and other supporting documents to your profile. The FuturePath team can review them.
              </p>
              {shouldSuggestLatestResults && (
                <p className="mt-3 rounded-lg border border-primary-blue/20 bg-primary-blue/5 p-3 text-xs leading-5 text-blue-100">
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

              <div className="mt-5 border-t border-gray-800 pt-4">
                <h3 className="text-xs font-semibold uppercase tracking-wide text-gray-400">Your uploaded documents</h3>
                {documents.length === 0 ? (
                  <p className="mt-2 text-xs text-gray-500">No documents uploaded yet.</p>
                ) : (
                  <ul className="mt-2 space-y-2">
                    {documents.map((documentRecord) => (
                      <li key={documentRecord.id} className="flex items-start justify-between gap-3 rounded-lg bg-dark-bg/60 p-3">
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
          </aside>
        </div>
      </div>

      {showForm && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4" role="presentation">
          <section role="dialog" aria-modal="true" aria-labelledby="request-title" className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-2xl border border-gray-700 bg-dark-card p-6 shadow-2xl sm:p-8">
            <h2 id="request-title" className="text-2xl font-bold text-white">Request assistance</h2>
            <p className="mt-2 text-sm text-gray-400">Your profile details and any subject marks you entered will be shared with the FuturePath team for this request.</p>
            {!profileReady && (
              <p role="alert" className="mt-3 rounded-lg border border-amber-500/40 bg-amber-950/30 p-3 text-sm text-amber-200">
                Complete your name, ID/passport, email, and cellphone details before sending a request.
              </p>
            )}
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

              {['UNIVERSITY_APPLICATION', 'TVET_APPLICATION'].includes(requestForm.serviceType) && (
                <div className="space-y-4 rounded-lg border border-gray-700 p-4">
                  <p className="text-sm text-gray-300">Choose one institution, then list up to three courses in preference order.</p>
                  {bursaries.length > 0 && (
                    <fieldset>
                      <legend className="text-sm font-medium text-gray-200">Listed bursaries to consider <span className="font-normal text-gray-500">(optional; NSFAS is separate)</span></legend>
                      <p className="mt-1 text-xs text-gray-400">Select any listed bursaries you would like us to consider.</p>
                      <div className="mt-2 grid gap-2 sm:grid-cols-2">
                        {bursaries.map((bursary) => (
                          <label key={bursary.id} className="flex items-start gap-2 text-sm text-gray-300">
                            <input
                              type="checkbox"
                              checked={requestForm.bursaryPreferenceIds.includes(bursary.id)}
                              onChange={(event) => togglePreference('bursaryPreferenceIds', bursary.id, event.target.checked)}
                              className="mt-1 accent-blue-500"
                            />
                            {bursary.name}
                          </label>
                        ))}
                      </div>
                    </fieldset>
                  )}
                </div>
              )}

              {requestForm.serviceType !== 'NSFAS_GUIDANCE' && (
                <fieldset className="space-y-3">
                  <legend className="text-sm font-medium text-gray-200">Study choices</legend>
                  <p className="text-xs text-gray-400">Add up to three courses in your preferred order. Your first choice is required.</p>
                  {[
                    { name: 'courseChoice1', label: '1st choice', required: true },
                    { name: 'courseChoice2', label: '2nd choice', required: false },
                    { name: 'courseChoice3', label: '3rd choice', required: false },
                  ].map((choice) => (
                    <div key={choice.name}>
                      <label htmlFor={choice.name} className="mb-1.5 block text-sm font-medium text-gray-300">{choice.label}</label>
                      <input
                        id={choice.name}
                        name={choice.name}
                        value={requestForm[choice.name]}
                        onChange={handleRequestChange}
                        className="input-field"
                        maxLength={255}
                        placeholder="Enter a course or programme"
                        required={choice.required}
                      />
                    </div>
                  ))}
                </fieldset>
              )}

              <div>
                <label htmlFor="studentNotes" className="mb-1.5 block text-sm font-medium text-gray-200">Additional notes or bursary preferences <span className="font-normal text-gray-500">(optional)</span></label>
                <p className="mb-2 text-xs text-gray-400">You can tell us what funding or bursary support you are looking for.</p>
                <textarea id="studentNotes" name="studentNotes" value={requestForm.studentNotes} onChange={handleRequestChange} className="input-field" rows="3" maxLength={2000} placeholder="For example, your preferred bursary or funding needs, the year you plan to study, or a question for the team." />
              </div>

              <div className="flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
                <button type="button" onClick={() => setShowForm(false)} className="btn-secondary">Cancel</button>
                <button type="submit" disabled={saving || !profileReady} className="btn-primary disabled:opacity-60">
                  {saving ? 'Sending…' : !profileReady ? 'Complete your profile first' : 'Send request'}
                </button>
              </div>
            </form>
          </section>
        </div>
      )}
    </main>
  );
};

const ProfileField = ({ label, value }) => (
  <div>
    <dt className="text-xs text-gray-500">{label}</dt>
    <dd className="mt-0.5 break-words text-gray-200">{value || 'Not provided'}</dd>
  </div>
);

const AdmissionsDateGroup = ({ title, description, rows, icon: Icon, accent }) => {
  const isCollege = accent === 'college';

  return (
    <section>
      <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
        <div className="flex items-center gap-3">
          <span className={`rounded-lg p-2 ${isCollege ? 'bg-emerald-400/10 text-emerald-300' : 'bg-violet-400/10 text-violet-300'}`}>
            <Icon size={20} aria-hidden="true" />
          </span>
          <div>
            <h3 className="font-semibold text-white">{title}</h3>
            <p className="mt-0.5 text-xs text-gray-400">{description}</p>
          </div>
        </div>
        <span className={`rounded-full px-3 py-1 text-xs font-medium ${
          isCollege ? 'bg-emerald-400/10 text-emerald-200' : 'bg-violet-400/10 text-violet-200'
        }`}>
          {rows.length} institutions
        </span>
      </div>
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
        {[...rows].sort((left, right) => left.name.localeCompare(right.name)).map((institution) => (
          <article
            key={institution.name}
            className={`group relative overflow-hidden rounded-xl border border-gray-800 bg-gradient-to-br from-dark-accent/70 to-dark-card p-4 shadow-lg shadow-black/10 transition duration-200 hover:-translate-y-0.5 hover:shadow-xl ${
              isCollege ? 'hover:border-emerald-400/40' : 'hover:border-violet-400/40'
            }`}
          >
            <div className={`absolute -right-7 -top-8 h-24 w-24 rounded-full blur-2xl ${
              isCollege ? 'bg-emerald-400/5' : 'bg-violet-400/5'
            }`} aria-hidden="true" />
            <div className="relative flex min-h-12 items-start justify-between gap-3">
              <div className="flex items-start gap-2.5">
                <span className={`mt-0.5 rounded-lg p-2 ${
                  isCollege ? 'bg-emerald-400/10 text-emerald-300' : 'bg-violet-400/10 text-violet-300'
                }`}>
                  <Icon size={17} aria-hidden="true" />
                </span>
                <h4 className="pt-1 text-sm font-semibold leading-5 text-white">{institution.name}</h4>
              </div>
              <ExternalLink size={15} className="mt-1 shrink-0 text-gray-500 transition group-hover:text-gray-300" aria-hidden="true" />
            </div>
            <div className="relative mt-4 grid grid-cols-2 gap-2">
              <div className="rounded-lg border border-gray-800/80 bg-dark-bg/50 p-3">
                <p className="flex items-center gap-1.5 text-[11px] font-medium uppercase tracking-wide text-gray-500">
                  <CalendarDays size={13} aria-hidden="true" /> Opens
                </p>
                <p className="mt-1.5 text-xs font-semibold leading-5 text-gray-200">{institution.opens}</p>
              </div>
              <div className="rounded-lg border border-gray-800/80 bg-dark-bg/50 p-3">
                <p className="flex items-center gap-1.5 text-[11px] font-medium uppercase tracking-wide text-gray-500">
                  <CalendarDays size={13} aria-hidden="true" /> Closes
                </p>
                <p className="mt-1.5 text-xs font-semibold leading-5 text-gray-200">{institution.closes}</p>
              </div>
            </div>
            <a
              href={institution.website}
              target="_blank"
              rel="noreferrer"
              className={`relative mt-3 inline-flex items-center gap-1 text-xs font-semibold ${
                isCollege ? 'text-emerald-300 hover:text-emerald-200' : 'text-blue-300 hover:text-blue-200'
              }`}
            >
              Visit official website <ArrowUpRight size={14} aria-hidden="true" />
            </a>
          </article>
        ))}
      </div>
    </section>
  );
};

const PreferenceList = ({ label, values }) => (
  <div className="mt-4">
    <p className="text-xs uppercase tracking-wide text-gray-500">{label}</p>
    <p className="mt-1 text-sm text-gray-200">{values.join(' · ')}</p>
  </div>
);

export default StudentDashboard;
