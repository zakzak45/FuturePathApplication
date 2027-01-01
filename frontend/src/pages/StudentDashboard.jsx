import { useEffect, useMemo, useState } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import {
  ArrowUpRight,
  CalendarDays,
  CheckCircle2,
  Compass,
  Download,
  FileCheck2,
  FileText,
  GraduationCap,
  LogOut,
  Plus,
  Search,
  Upload,
  UserRound,
  X,
} from 'lucide-react';
import {
  applicationRequestAPI,
  authAPI,
  bursaryAPI,
  institutionAPI,
  paymentAPI,
  studentAPI,
  studentDocumentAPI,
} from '../services/api';
import { saveBlobAsFile } from '../utils/downloadFile';
import { clearSession, getStoredUser, hasValidSession } from '../utils/auth';
import usePageMeta from '../utils/usePageMeta';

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
  PENDING: 'bg-yellow-400/10 text-yellow-200 border-yellow-400/20',
  DOCUMENTS_REQUIRED: 'bg-orange-400/10 text-orange-200 border-orange-400/20',
  PAYMENT_PENDING: 'bg-amber-400/10 text-amber-200 border-amber-400/20',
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

const initialsFor = (name) => {
  const words = name
    .replace(/\b(of|the|and|for)\b/gi, '')
    .split(/\s+/)
    .filter(Boolean);
  return words.slice(0, 2).map((word) => word[0]).join('').toUpperCase() || '?';
};

const institutionAliases = {
  'Cape Peninsula University of Technology': ['cput'],
  'Central University of Technology': ['cut'],
  'Durban University of Technology': ['dut'],
  'Mangosuthu University of Technology': ['mut'],
  'Nelson Mandela University': ['nmu', 'nmmu', 'mandela'],
  'North-West University': ['nwu', 'north west', 'potchefstroom'],
  'Rhodes University': ['ru'],
  'Sefako Makgatho Health Sciences University': ['smu', 'medunsa'],
  'Sol Plaatje University': ['spu', 'kimberley'],
  'Stellenbosch University': ['sun', 'maties'],
  'Tshwane University of Technology': ['tut'],
  'University of Cape Town': ['uct'],
  'University of Fort Hare': ['ufh'],
  'University of Johannesburg': ['uj'],
  'University of KwaZulu-Natal': ['ukzn', 'kzn'],
  'University of Limpopo': ['ul'],
  'University of Mpumalanga': ['ump'],
  'University of Pretoria': ['up', 'tuks'],
  'University of South Africa': ['unisa'],
  'University of the Free State': ['ufs', 'kovsies'],
  'University of the Western Cape': ['uwc'],
  'University of the Witwatersrand': ['wits'],
  'University of Venda': ['univen'],
  'University of Zululand': ['unizulu'],
  'Vaal University of Technology': ['vut'],
  'Walter Sisulu University': ['wsu'],
  'Central Johannesburg TVET College': ['cjc'],
  'Ekurhuleni East TVET College': ['eec'],
  'Ekurhuleni West TVET College': ['ewc'],
  'South West Gauteng TVET College': ['swgc'],
  'Tshwane North TVET College': ['tnc'],
  'Tshwane South TVET College': ['tsc'],
  'Western TVET College': ['westcol'],
  'Sedibeng TVET College': ['sedcol'],
  'College of Cape Town for TVET': ['cct'],
  'False Bay TVET College': ['false bay'],
  'Northlink TVET College': ['northlink'],
  'Boland TVET College': ['boland'],
  'West Coast TVET College': ['west coast'],
  'South Cape TVET College': ['south cape'],
  'Coastal TVET College': ['coastal kzn'],
  'Thekwini TVET College': ['durban college'],
  'Umgungundlovu TVET College': ['ufetc'],
  'Mopani South East TVET College': ['mopani'],
  'Northern Cape Rural TVET College': ['ncrfet'],
  'Northern Cape Urban TVET College': ['ncufet'],
  'Eastcape Midlands TVET College': ['emcol'],
  'Port Elizabeth TVET College': ['pecollege'],
  'King Sabata Dalindyebo TVET College': ['ksd'],
  'Gert Sibande TVET College': ['gscollege', 'gs college'],
  'Buffalo City TVET College': ['bccollege'],
};

const acronymFor = (name) => name
  .replace(/\btvet\b/gi, ' ')
  .replace(/\b(of|the|for|and|at)\b/gi, ' ')
  .split(/[\s-]+/)
  .filter(Boolean)
  .map((word) => word[0])
  .join('')
  .toLowerCase();

const withSearchText = (institution) => ({
  ...institution,
  searchText: [
    institution.name,
    institution.code,
    acronymFor(institution.name),
    ...(institutionAliases[institution.name] || []),
  ].filter(Boolean).join(' ').toLowerCase(),
});

const quickSearches = ['Wits', 'UCT', 'UP', 'UJ', 'UNISA', 'TUT', 'DUT', 'CPUT'];

const monthNames = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export const formatApplicationDate = (value, time) => {
  if (!value) return 'Not set';
  const [year, month, day] = String(value).split('-').map(Number);
  if (!year || !month || !day) return value;
  const base = `${day} ${monthNames[month - 1]} ${year}`;
  return time ? `${base}, ${String(time).slice(0, 5)}` : base;
};

export const availabilityLabel = {
  OPEN: 'Applications open',
  DUE_TODAY: 'Due today',
  UPCOMING: 'Upcoming',
  CLOSED: 'Closed',
  UNVERIFIED: 'Dates not confirmed',
};

export const availabilityStyle = {
  OPEN: 'border-emerald-400/30 bg-emerald-400/10 text-emerald-200',
  DUE_TODAY: 'border-amber-400/40 bg-amber-400/10 text-amber-200',
  UPCOMING: 'border-violet-400/30 bg-violet-400/10 text-violet-200',
  CLOSED: 'border-gray-500/30 bg-gray-500/10 text-gray-300',
  UNVERIFIED: 'border-gray-500/30 bg-gray-500/10 text-gray-300',
};

const StudentDashboard = () => {
  const navigate = useNavigate();
  const location = useLocation();
  const user = getStoredUser();
  usePageMeta('Student portal | FuturePath Applications', 'Your FuturePath student portal.', { noindex: true });
  const [profile, setProfile] = useState(null);
  const [requests, setRequests] = useState([]);
  const [documents, setDocuments] = useState([]);
  const [institutions, setInstitutions] = useState([]);
  const [availableInstitutions, setAvailableInstitutions] = useState([]);
  const [upcomingInstitutions, setUpcomingInstitutions] = useState([]);
  const [bursaries, setBursaries] = useState([]);
  const [exploreSearch, setExploreSearch] = useState('');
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
  const [paymentSuccess, setPaymentSuccess] = useState(false);
  const [editingProfile, setEditingProfile] = useState(false);
  const [profileForm, setProfileForm] = useState({});
  const [profileSaving, setProfileSaving] = useState(false);
  const [profileError, setProfileError] = useState('');
  const [profileNotice, setProfileNotice] = useState('');

  const institutionType = requestForm.serviceType === 'CAO_APPLICATION'
    ? 'CAO'
    : requestForm.serviceType === 'TVET_APPLICATION' ? 'TVET_COLLEGE' : 'UNIVERSITY';
  const institutionChoices = useMemo(
    () => institutions.filter((institution) => institution.type === institutionType),
    [institutions, institutionType],
  );
  const exploreQuery = exploreSearch.trim().toLowerCase();
  const availableRanked = useMemo(
    () => availableInstitutions.map(withSearchText),
    [availableInstitutions],
  );
  const upcomingRanked = useMemo(
    () => upcomingInstitutions.map(withSearchText),
    [upcomingInstitutions],
  );
  const filterByTerms = (rows) => {
    const terms = exploreQuery.split(/\s+/).filter(Boolean);
    if (terms.length === 0) return rows;
    return rows.filter((institution) => terms.every((term) => institution.searchText.includes(term)));
  };
  const filteredAvailable = useMemo(
    () => filterByTerms(availableRanked),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [exploreQuery, availableRanked],
  );
  const filteredUpcoming = useMemo(
    () => filterByTerms(upcomingRanked),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [exploreQuery, upcomingRanked],
  );
  const filteredExploreRows = [...filteredAvailable, ...filteredUpcoming];
  const profileReady = Boolean(
    profile?.firstName?.trim()
      && profile?.lastName?.trim()
      && profile?.idNumber?.trim()
      && profile?.phoneNumber?.trim()
      && profile?.email?.trim(),
  );
  const shouldSuggestLatestResults = ['Grade 11', 'Grade 12'].includes(profile?.gradeLevel);

  // Check for payment success query parameter on mount or location change
  useEffect(() => {
    const params = new URLSearchParams(location.search);
    if (params.get('payment') === 'success') {
      setPaymentSuccess(true);
      // Auto-dismiss the banner after 10 seconds
      const timer = setTimeout(() => setPaymentSuccess(false), 10000);
      return () => clearTimeout(timer);
    }
    return undefined;
  }, [location.search]);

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
        const [profileResponse, requestResponse, institutionResponse, bursaryResponse,
          availableResponse, upcomingResponse] = await Promise.all([
          studentAPI.getById(user.studentId),
          applicationRequestAPI.getByStudentId(user.studentId),
          institutionAPI.getAll(),
          bursaryAPI.getAll(),
          institutionAPI.getAvailable(user.studentId).catch(() => ({ data: [] })),
          institutionAPI.getUpcoming(user.studentId).catch(() => ({ data: [] })),
        ]);
        if (!active) return;
        setProfile(profileResponse.data);
        setRequests(requestResponse.data);
        setInstitutions(institutionResponse.data);
        setBursaries(bursaryResponse.data);
        setAvailableInstitutions(availableResponse.data || []);
        setUpcomingInstitutions(upcomingResponse.data || []);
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

  const handlePayOnline = async (requestId) => {
    setError('');
    try {
      const response = await paymentAPI.createCheckout(requestId);
      if (response.data?.checkoutUrl) window.location.href = response.data.checkoutUrl;
    } catch (payError) {
      setError(errorMessage(payError));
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
        {paymentSuccess && (
          <div role="alert" className="mb-5 flex items-center gap-3 rounded-xl border border-emerald-500/40 bg-emerald-950/50 px-4 py-3 text-sm text-emerald-200">
            <CheckCircle2 size={18} className="shrink-0 text-emerald-400" aria-hidden="true" />
            <span>Your payment has been successfully processed. Thank you!</span>
            <button
              type="button"
              onClick={() => setPaymentSuccess(false)}
              className="ml-auto inline-flex items-center justify-center rounded p-1 transition hover:bg-emerald-500/20"
              aria-label="Dismiss payment success message"
            >
              <X size={16} aria-hidden="true" />
            </button>
          </div>
        )}
        {error && (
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
                Find a place to study, keep your documents in one place, and follow every request you send to the FuturePath team.
              </p>
              <div className="mt-6 flex flex-wrap gap-3">
                <button type="button" onClick={() => { setShowForm(true); setError(''); }} className="btn-primary inline-flex items-center gap-2">
                  <Plus size={18} aria-hidden="true" /> Start a request
                </button>
                <a href="#explore" className="inline-flex items-center gap-2 rounded-lg border border-white/15 bg-white/5 px-5 py-3 text-sm font-medium text-white transition hover:bg-white/10">
                  <Search size={17} aria-hidden="true" /> Find an institution
                </a>
              </div>
            </div>
            <div className="grid grid-cols-3 gap-3">
              <StatCard value={requests.length} label="Requests" />
              <StatCard value={documents.length} label="Documents" />
              <StatCard value={availableInstitutions.length + upcomingInstitutions.length} label="Open / upcoming" />
            </div>
          </div>
        </section>

        <section id="explore" className="mt-8 scroll-mt-24">
          <div className="relative overflow-hidden rounded-3xl border border-white/10 bg-dark-card/70 p-5 sm:p-7">
            <div className="pointer-events-none absolute -right-24 -top-24 h-56 w-56 rounded-full bg-violet-500/10 blur-3xl" aria-hidden="true" />
            <div className="relative">
              <div className="flex flex-wrap items-end justify-between gap-4">
                <div className="flex items-start gap-3">
                  <span className="rounded-2xl bg-gradient-to-br from-violet-500/30 to-indigo-500/10 p-3 text-violet-200">
                    <Compass size={22} aria-hidden="true" />
                  </span>
                  <div>
                    <p className="text-xs font-semibold uppercase tracking-[0.2em] text-violet-300">Step 1 · Find where to study</p>
                    <h2 className="mt-1 text-2xl font-bold text-white">Institutions open for applications</h2>
                    <p className="mt-1 max-w-xl text-sm leading-6 text-gray-400">
                      Universities, universities of technology and other post-school institutions with open application windows right now, ranked by deadline. Courses you do not qualify for are hidden using your latest subject marks.
                    </p>
                  </div>
                </div>
                <div className="flex flex-wrap gap-2 text-[11px] text-gray-400">
                  <span className="rounded-full border border-emerald-400/20 bg-emerald-400/10 px-3 py-1.5 text-emerald-200">{availableInstitutions.length} open now</span>
                  <span className="rounded-full border border-white/10 bg-white/5 px-3 py-1.5">{upcomingInstitutions.length} opening soon</span>
                </div>
              </div>

              <div className="relative mt-6">
                <label htmlFor="exploreSearch" className="sr-only">Search institutions</label>
                <Search size={20} className="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-violet-300" aria-hidden="true" />
                <input
                  id="exploreSearch"
                  type="search"
                  value={exploreSearch}
                  onChange={(event) => setExploreSearch(event.target.value)}
                  placeholder="Search an institution by name…"
                  autoComplete="off"
                  className="w-full rounded-2xl border border-white/10 bg-black/30 py-4 pl-12 pr-12 text-base text-white placeholder-gray-500 shadow-inner outline-none transition focus:border-violet-400/60 focus:ring-2 focus:ring-violet-500/20"
                />
                {exploreSearch && (
                  <button
                    type="button"
                    onClick={() => setExploreSearch('')}
                    aria-label="Clear search"
                    className="absolute right-3 top-1/2 -translate-y-1/2 rounded-lg p-2 text-gray-400 hover:bg-white/10 hover:text-white"
                  >
                    <X size={16} aria-hidden="true" />
                  </button>
                )}
              </div>

              {exploreQuery === '' && (
                <div className="mt-4 flex flex-wrap items-center gap-2">
                  <span className="text-xs text-gray-500">Try:</span>
                  {quickSearches.map((term) => (
                    <button
                      key={term}
                      type="button"
                      onClick={() => setExploreSearch(term)}
                      className="rounded-full border border-white/10 bg-white/5 px-3 py-1.5 text-xs font-medium text-gray-300 transition hover:border-violet-400/40 hover:bg-violet-400/10 hover:text-white"
                    >
                      {term}
                    </button>
                  ))}
                </div>
              )}

              {exploreQuery !== '' && (
                <p className="mt-4 text-sm text-gray-300" role="status">
                  {filteredExploreRows.length === 0 ? (
                    <>No matches for “{exploreSearch.trim()}”</>
                  ) : (
                    <>
                      <span className="font-semibold text-white">{filteredExploreRows.length}</span>{' '}
                      {filteredExploreRows.length === 1 ? 'result' : 'results'} for “{exploreSearch.trim()}”
                    </>
                  )}
                </p>
              )}

              {filteredExploreRows.length === 0 ? (
                <div className="mt-4 rounded-2xl border border-dashed border-white/10 px-6 py-10 text-center">
                  <p className="text-sm text-gray-300">
                    {exploreQuery === ''
                      ? 'No universities currently have confirmed open or upcoming application dates.'
                      : 'Check the spelling or try a shorter name.'}
                  </p>
                  {exploreQuery !== '' && (
                    <button type="button" onClick={() => setExploreSearch('')} className="mt-3 text-xs font-semibold text-violet-300 hover:text-violet-200">
                      Clear search
                    </button>
                  )}
                </div>
              ) : (
                <div className="mt-4 space-y-7">
                  {filteredAvailable.length > 0 && (
                    <div>
                      <h3 className="text-sm font-semibold uppercase tracking-wide text-emerald-200">Applications open now</h3>
                      <div className="mt-3 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                        {filteredAvailable.map((institution) => (
                          <InstitutionCard key={`open-${institution.id}`} institution={institution} />
                        ))}
                      </div>
                    </div>
                  )}
                  {filteredUpcoming.length > 0 && (
                    <div>
                      <h3 className="text-sm font-semibold uppercase tracking-wide text-violet-200">Opening soon</h3>
                      <div className="mt-3 grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                        {filteredUpcoming.map((institution) => (
                          <InstitutionCard key={`upcoming-${institution.id}`} institution={institution} />
                        ))}
                      </div>
                    </div>
                  )}
                </div>
              )}

              <p className="mt-5 text-xs leading-5 text-gray-500">
                Application dates are found automatically from the official institution websites and shown in South African time. Closed or unconfirmed windows are not shown. Always check the official institution link for course-specific dates.
              </p>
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
              <button type="button" onClick={() => { setShowForm(true); setError(''); }} className="btn-primary inline-flex items-center gap-2">
                <Plus size={18} aria-hidden="true" /> New request
              </button>
            </div>

            {requests.length === 0 ? (
              <div className="rounded-2xl border border-dashed border-white/10 bg-dark-card/70 px-6 py-12 text-center">
                <FileText className="mx-auto mb-3 text-gray-500" size={34} aria-hidden="true" />
                <h3 className="font-semibold text-white">No requests yet</h3>
                <p className="mx-auto mt-2 max-w-sm text-sm leading-6 text-gray-400">Choose a service to ask FuturePath for application or NSFAS guidance.</p>
                <button type="button" onClick={() => setShowForm(true)} className="btn-primary mt-5">Start a request</button>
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
                    <div className="mt-4 flex flex-wrap gap-x-5 gap-y-2 border-t border-white/10 pt-4 text-xs text-gray-400">
                      <span>Assistance fee: R{request.assistanceFee}</span>
                      <span>
                        Documents: {request.documentsUploaded
                          ? 'Reviewed'
                          : documents.length > 0 ? 'Uploaded — awaiting review' : 'Not uploaded'}
                      </span>
                      <span>Payment: {request.paymentReceived ? 'Received' : 'Pending'}</span>
                      {!request.paymentReceived && (
                        <button type="button" onClick={() => handlePayOnline(request.id)} className="text-xs font-semibold text-indigo-300 hover:text-indigo-200">
                          Pay online
                        </button>
                      )}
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
              <article className="rounded-xl border border-indigo-400/25 bg-gradient-to-br from-indigo-500/15 to-transparent p-4">
                <h3 className="font-medium text-white">Personal support, one step at a time</h3>
                <p className="mt-2 text-sm text-gray-400">Ask questions, get help preparing your information, and follow your request from your portal.</p>
                <button type="button" onClick={startNsfasRequest} className="btn-primary mt-4 w-full">
                  Request NSFAS guidance
                </button>
                <p className="mt-2 text-xs text-gray-500">FuturePath assistance fee: R40 per request.</p>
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
                <button type="button" onClick={closeRequestForm} className="btn-secondary">Cancel</button>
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

const institutionTypeLabel = (institution) => {
  if (institution.type === 'TVET_COLLEGE') return 'TVET college';
  if (institution.type === 'CAO') return 'Application service';
  if (/university of technology/i.test(institution.name || '')) return 'University of technology';
  return 'University';
};

const InstitutionCard = ({ institution }) => {
  const status = institution.status || 'UNVERIFIED';
  const courses = (institution.courses || []).filter((course) => course.status !== 'CLOSED');
  const applyUrl = institution.applicationUrl;
  return (
    <article className="group flex flex-col rounded-2xl border border-white/10 bg-white/[0.03] p-5 transition duration-200 hover:-translate-y-1 hover:bg-white/[0.06] hover:shadow-xl hover:shadow-black/20">
      <div className="flex items-start gap-3">
        <span className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-gradient-to-br from-violet-500/30 to-indigo-500/10 text-sm font-bold text-violet-200 ring-1 ring-violet-400/20">
          {initialsFor(institution.name)}
        </span>
        <div className="min-w-0 flex-1">
          <h3 className="text-sm font-semibold leading-5 text-white">{institution.name}</h3>
          <p className="mt-0.5 text-[10px] font-semibold uppercase tracking-[0.16em] text-gray-500">
            {institutionTypeLabel(institution)}{institution.academicYear ? ` · ${institution.academicYear} intake` : ''}
          </p>
        </div>
      </div>

      <span className={`mt-3 inline-flex w-fit items-center rounded-full border px-2.5 py-1 text-[11px] font-semibold ${availabilityStyle[status] || availabilityStyle.UNVERIFIED}`}>
        {availabilityLabel[status] || status}
      </span>

      <dl className="mt-3 grid grid-cols-2 gap-2">
        <div className="rounded-xl border border-white/5 bg-black/20 p-3">
          <dt className="flex items-center gap-1.5 text-[10px] font-semibold uppercase tracking-wider text-gray-500">
            <CalendarDays size={12} aria-hidden="true" /> Opens
          </dt>
          <dd className="mt-1.5 text-xs leading-5 text-gray-200">{formatApplicationDate(institution.applicationOpeningDate)}</dd>
        </div>
        <div className="rounded-xl border border-white/5 bg-black/20 p-3">
          <dt className="flex items-center gap-1.5 text-[10px] font-semibold uppercase tracking-wider text-gray-500">
            <CalendarDays size={12} aria-hidden="true" /> Closes
          </dt>
          <dd className="mt-1.5 text-xs leading-5 text-gray-200">
            {formatApplicationDate(institution.applicationClosingDate, institution.applicationClosingTime)}
          </dd>
        </div>
      </dl>

      {courses.length > 0 && (
        <ul className="mt-3 space-y-1.5 text-xs text-gray-300">
          {courses.slice(0, 3).map((course) => (
            <li key={course.id} className="flex items-start justify-between gap-2 rounded-lg bg-black/15 px-2.5 py-2">
              <span className="leading-5">{course.name}</span>
              <span className="shrink-0 text-[11px] text-gray-400">
                {course.minimumAps != null ? `APS ${course.minimumAps}` : 'Check requirements'}
              </span>
            </li>
          ))}
          {courses.length > 3 && (
            <li className="text-[11px] text-gray-500">+{courses.length - 3} more course{courses.length - 3 === 1 ? '' : 's'}</li>
          )}
        </ul>
      )}

      {institution.applicationDatesSourceUrl && (
        <p className="mt-3 text-[11px] text-gray-500">
          Dates checked on the{' '}
          <a
            href={institution.applicationDatesSourceUrl}
            target="_blank"
            rel="noreferrer"
            className="text-gray-400 underline decoration-gray-600 underline-offset-2 hover:text-violet-200"
          >
            official source page
          </a>
          {institution.applicationDatesVerifiedAt
            ? ` on ${new Date(institution.applicationDatesVerifiedAt).toLocaleDateString()}`
            : ''}.
        </p>
      )}

      {applyUrl ? (
        <a
          href={applyUrl}
          target="_blank"
          rel="noreferrer"
          className="mt-4 inline-flex items-center justify-between rounded-xl border border-white/10 px-3 py-2.5 text-xs font-semibold text-violet-200 transition group-hover:border-violet-400/40 group-hover:bg-violet-400/10"
        >
          Apply on official page
          <ArrowUpRight size={14} aria-hidden="true" />
        </a>
      ) : (
        <p className="mt-4 text-xs text-gray-500">Official application link is not set yet.</p>
      )}
    </article>
  );
};

const PreferenceList = ({ label, values }) => (
  <div className="mt-4">
    <p className="text-xs uppercase tracking-wide text-gray-500">{label}</p>
    <p className="mt-1 text-sm text-gray-200">{values.join(' · ')}</p>
  </div>
);

export default StudentDashboard;
