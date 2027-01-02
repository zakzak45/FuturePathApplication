import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Archive, History, Plus, Save } from 'lucide-react';
import { adminInstitutionAPI, authAPI, institutionAPI } from '../services/api';
import { clearSession, getStoredUser, hasValidSession } from '../utils/auth';
import usePageMeta from '../utils/usePageMeta';

const institutionTypeOptions = [
  ['UNIVERSITY', 'University (unclassified)'],
  ['TRADITIONAL_UNIVERSITY', 'Traditional university'],
  ['COMPREHENSIVE_UNIVERSITY', 'Comprehensive university'],
  ['UNIVERSITY_OF_TECHNOLOGY', 'University of technology'],
  ['PUBLIC_TVET_COLLEGE', 'Public TVET college'],
  ['OTHER_PUBLIC_TERTIARY_INSTITUTION', 'Other public tertiary institution'],
  ['CAO', 'Central application service'],
];

const emptyInstitution = {
  name: '', code: '', type: 'UNIVERSITY', websiteUrl: '', applicationUrl: '',
  applicationPortalName: '', officialAdmissionsUrl: '', province: '', city: '',
};

const emptyCycle = {
  ownerType: 'INSTITUTION', institutionId: '', applicationYear: new Date().getFullYear(),
  intakeYear: new Date().getFullYear(), cycleType: 'MAIN', cycleName: 'Main intake',
  openingDate: '', closingDate: '', officialSourceUrl: '', lastVerifiedAt: '',
  reminderDaysBefore: '14,7,3',
};

const cycleTypes = [
  ['MAIN', 'Main intake'],
  ['MID_YEAR', 'Mid-year intake'],
  ['LATE', 'Late applications'],
  ['POSTGRADUATE', 'Postgraduate'],
  ['NSFAS', 'NSFAS'],
];

const errorText = (error) => error.response?.data?.message
  || error.response?.data?.error
  || 'The change could not be saved. Please try again.';

const formatDate = (value) => value
  ? new Date(`${value}T12:00:00`).toLocaleDateString('en-ZA')
  : 'Not yet announced';

const AdminInstitutions = () => {
  const [user] = useState(getStoredUser());
  const [institutions, setInstitutions] = useState([]);
  const [cycles, setCycles] = useState([]);
  const [showArchivedCycles, setShowArchivedCycles] = useState(false);
  const [institutionForm, setInstitutionForm] = useState(emptyInstitution);
  const [institutionId, setInstitutionId] = useState('');
  const [cycleForm, setCycleForm] = useState(emptyCycle);
  const [cycleId, setCycleId] = useState(null);
  const [history, setHistory] = useState(null);
  const [institutionHistory, setInstitutionHistory] = useState(null);
  const [loading, setLoading] = useState(true);
  const [savingInstitution, setSavingInstitution] = useState(false);
  const [savingCycle, setSavingCycle] = useState(false);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  usePageMeta('Institution management | FuturePath', 'Manage institution directory records and application cycles.', { noindex: true });

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const [institutionResponse, cycleResponse] = await Promise.all([
        institutionAPI.getAll(),
        adminInstitutionAPI.getCycles(showArchivedCycles),
      ]);
      setInstitutions(institutionResponse.data);
      setCycles(cycleResponse.data);
    } catch (loadError) {
      setError(errorText(loadError));
    } finally {
      setLoading(false);
    }
  }, [showArchivedCycles]);

  useEffect(() => {
    if (!hasValidSession('ADMIN')) return;
    loadData();
  }, [loadData]);

  const changeInstitution = (id) => {
    setInstitutionId(id);
    setInstitutionHistory(null);
    const institution = institutions.find((item) => item.id === Number(id));
    setInstitutionForm(institution ? {
      name: institution.name || '',
      code: institution.code || '',
      type: institution.type || 'UNIVERSITY',
      websiteUrl: institution.websiteUrl || '',
      applicationUrl: institution.applicationUrl || '',
      applicationPortalName: institution.applicationPortalName || '',
      officialAdmissionsUrl: institution.officialAdmissionsUrl || '',
      province: institution.province || '',
      city: institution.city || '',
    } : emptyInstitution);
    setNotice('');
  };

  const saveInstitution = async (event) => {
    event.preventDefault();
    setSavingInstitution(true);
    setError('');
    setNotice('');
    try {
      const response = institutionId
        ? await adminInstitutionAPI.updateInstitution(Number(institutionId), institutionForm)
        : await adminInstitutionAPI.createInstitution(institutionForm);
      setNotice(`Institution information saved for ${response.data.name}.`);
      setInstitutionId(String(response.data.id));
      await loadData();
    } catch (saveError) {
      setError(errorText(saveError));
    } finally {
      setSavingInstitution(false);
    }
  };

  const resetCycle = () => {
    setCycleId(null);
    setCycleForm(emptyCycle);
    setHistory(null);
  };

  const editCycle = (cycle) => {
    setCycleId(cycle.id);
    setCycleForm({
      ownerType: cycle.ownerType,
      institutionId: cycle.institutionId || '',
      applicationYear: cycle.applicationYear,
      intakeYear: cycle.intakeYear,
      cycleType: cycle.cycleType,
      cycleName: cycle.cycleName,
      openingDate: cycle.openingDate || '',
      closingDate: cycle.closingDate || '',
      officialSourceUrl: cycle.officialSourceUrl || '',
      lastVerifiedAt: cycle.lastVerifiedAt || '',
      reminderDaysBefore: cycle.reminderDaysBefore?.join(',') || '14,7,3',
    });
    setHistory(null);
  };

  const saveCycle = async (event) => {
    event.preventDefault();
    setSavingCycle(true);
    setError('');
    setNotice('');
    const data = {
      ...cycleForm,
      institutionId: cycleForm.ownerType === 'INSTITUTION' ? Number(cycleForm.institutionId) : null,
      applicationYear: Number(cycleForm.applicationYear),
      intakeYear: Number(cycleForm.intakeYear),
      openingDate: cycleForm.openingDate || null,
      closingDate: cycleForm.closingDate || null,
      lastVerifiedAt: cycleForm.lastVerifiedAt || null,
      cycleType: cycleForm.ownerType === 'NSFAS' ? 'NSFAS' : cycleForm.cycleType,
    };
    try {
      if (cycleId) await adminInstitutionAPI.updateCycle(cycleId, data);
      else await adminInstitutionAPI.createCycle(data);
      setNotice('Application cycle saved and change history recorded.');
      resetCycle();
      await loadData();
    } catch (saveError) {
      setError(errorText(saveError));
    } finally {
      setSavingCycle(false);
    }
  };

  const archiveCycle = async (id) => {
    if (!window.confirm('Archive this application cycle? Its history will be retained.')) return;
    setError('');
    setNotice('');
    try {
      await adminInstitutionAPI.archiveCycle(id);
      setNotice('Application cycle archived.');
      if (cycleId === id) resetCycle();
      await loadData();
    } catch (archiveError) {
      setError(errorText(archiveError));
    }
  };

  const viewHistory = async (id) => {
    setError('');
    try {
      const response = await adminInstitutionAPI.getCycleHistory(id);
      setHistory({ cycleId: id, records: response.data });
    } catch (historyError) {
      setError(errorText(historyError));
    }
  };

  const viewInstitutionHistory = async () => {
    if (!institutionId) return;
    setError('');
    try {
      const response = await adminInstitutionAPI.getInstitutionHistory(Number(institutionId));
      setInstitutionHistory(response.data);
    } catch (historyError) {
      setError(errorText(historyError));
    }
  };

  const handleLogout = async () => {
    try {
      await authAPI.logout();
    } catch {
      // Clear the local bearer session even when the network is unavailable.
    } finally {
      clearSession();
      window.location.assign('/login');
    }
  };

  if (!hasValidSession('ADMIN')) {
    return <main className="p-8 text-white">This page is available to administrators only.</main>;
  }

  return (
    <main id="main-content" className="min-h-screen bg-dark-bg text-white">
      <header className="border-b border-white/5 bg-dark-bg/90">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-4 sm:px-6 lg:px-8">
          <Link to="/admin/dashboard" className="inline-flex items-center gap-2 text-sm text-gray-300 hover:text-white">
            <ArrowLeft size={16} aria-hidden="true" /> Admin dashboard
          </Link>
          <div className="flex items-center gap-4">
            <span className="hidden text-sm text-gray-400 sm:inline">{user?.name}</span>
            <button type="button" onClick={handleLogout} className="text-sm text-gray-300 hover:text-white">Sign out</button>
          </div>
        </div>
      </header>
      <div className="mx-auto max-w-7xl space-y-8 px-4 py-8 sm:px-6 lg:px-8">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.16em] text-indigo-300">Directory operations</p>
          <h1 className="mt-2 text-3xl font-bold">Institutions &amp; application cycles</h1>
          <p className="mt-2 max-w-3xl text-sm leading-6 text-gray-400">
            Maintain official institution links and source-backed application dates. Every cycle change is retained in its history.
          </p>
        </div>
        {error && <div role="alert" className="rounded-xl border border-red-400/25 bg-red-950/30 p-4 text-sm text-red-100">{error}</div>}
        {notice && <div role="status" className="rounded-xl border border-emerald-400/25 bg-emerald-950/30 p-4 text-sm text-emerald-100">{notice}</div>}
        {loading ? (
          <div role="status" className="skeleton h-64 rounded-2xl">Loading directory management…</div>
        ) : (
          <>
            <section className="rounded-2xl border border-white/10 bg-dark-card p-5 sm:p-6">
              <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
                <div>
                  <h2 className="text-xl font-semibold">Institution records</h2>
                  <p className="mt-1 text-sm text-gray-400">Use official sources for all website and application links.</p>
                </div>
                <button type="button" onClick={() => changeInstitution('')} className="inline-flex items-center gap-2 rounded-lg border border-white/10 px-3 py-2 text-sm hover:bg-white/5">
                  <Plus size={15} aria-hidden="true" /> Add institution
                </button>
              </div>
              <label className="mb-4 block max-w-xl">
                <span className="mb-1.5 block text-xs text-gray-400">Edit institution</span>
                <select value={institutionId} onChange={(event) => changeInstitution(event.target.value)} className="w-full rounded-lg border border-white/10 bg-dark-bg px-3 py-2.5 text-sm text-white">
                  <option value="">New institution</option>
                  {institutions.map((item) => <option key={item.id} value={item.id}>{item.name} ({item.code})</option>)}
                </select>
              </label>
              <form onSubmit={saveInstitution} className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                <TextField label="Institution name" required value={institutionForm.name} onChange={(value) => setInstitutionForm({ ...institutionForm, name: value })} />
                <TextField label="Code" required value={institutionForm.code} onChange={(value) => setInstitutionForm({ ...institutionForm, code: value })} />
                <SelectField label="Type" value={institutionForm.type} onChange={(value) => setInstitutionForm({ ...institutionForm, type: value })} options={institutionTypeOptions} />
                <TextField label="Province" value={institutionForm.province} onChange={(value) => setInstitutionForm({ ...institutionForm, province: value })} />
                <TextField label="City" value={institutionForm.city} onChange={(value) => setInstitutionForm({ ...institutionForm, city: value })} />
                <TextField label="Official website URL" type="url" value={institutionForm.websiteUrl} onChange={(value) => setInstitutionForm({ ...institutionForm, websiteUrl: value })} />
                <TextField label="Application portal URL" type="url" value={institutionForm.applicationUrl} onChange={(value) => setInstitutionForm({ ...institutionForm, applicationUrl: value })} />
                <TextField label="Application portal name (e.g. CAO)" value={institutionForm.applicationPortalName} onChange={(value) => setInstitutionForm({ ...institutionForm, applicationPortalName: value })} />
                <TextField label="Application information URL" type="url" value={institutionForm.officialAdmissionsUrl} onChange={(value) => setInstitutionForm({ ...institutionForm, officialAdmissionsUrl: value })} />
                <div className="flex items-end">
                  <button type="submit" disabled={savingInstitution} className="inline-flex min-h-10 items-center gap-2 rounded-lg bg-indigo-500 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-400 disabled:opacity-50">
                    <Save size={15} aria-hidden="true" /> {savingInstitution ? 'Saving…' : 'Save institution'}
                  </button>
                  {institutionId && (
                    <button type="button" onClick={viewInstitutionHistory} className="ml-2 inline-flex min-h-10 items-center gap-2 rounded-lg border border-white/10 px-3 text-sm text-gray-200 hover:bg-white/5">
                      <History size={15} aria-hidden="true" /> History
                    </button>
                  )}
                </div>
              </form>
              {institutionHistory && (
                <section aria-label="Institution change history" className="mt-4 rounded-xl border border-indigo-300/20 bg-indigo-300/[0.03] p-4">
                  <h3 className="font-medium text-white">Institution change history</h3>
                  {institutionHistory.length === 0 ? <p className="mt-2 text-sm text-gray-400">No history records.</p> : (
                    <ol className="mt-3 space-y-3">
                      {institutionHistory.map((record) => (
                        <li key={record.id} className="border-l border-indigo-300/30 pl-3">
                          <p className="text-xs text-indigo-100">{record.changeType} · {new Date(record.changedAt).toLocaleString()} · User {record.changedByUserId}</p>
                          <details className="mt-1 text-xs text-gray-300">
                            <summary className="cursor-pointer">Values</summary>
                            {record.previousValues && <pre className="mt-2 overflow-auto rounded bg-black/20 p-2">Before: {JSON.stringify(JSON.parse(record.previousValues), null, 2)}</pre>}
                            <pre className="mt-2 overflow-auto rounded bg-black/20 p-2">After: {JSON.stringify(JSON.parse(record.newValues), null, 2)}</pre>
                          </details>
                        </li>
                      ))}
                    </ol>
                  )}
                </section>
              )}
            </section>

            <section className="rounded-2xl border border-white/10 bg-dark-card p-5 sm:p-6">
              <div className="mb-5 flex flex-wrap items-end justify-between gap-3">
                <div>
                  <h2 className="text-xl font-semibold">Application cycles</h2>
                  <p className="mt-1 text-sm text-gray-400">Use separate named cycles for programme groups with different deadlines. Leave unpublished dates blank, and add an official source and verification date. Reminder intervals are configurable; no reminders are sent.</p>
                </div>
                <button type="button" onClick={resetCycle} className="inline-flex items-center gap-2 rounded-lg border border-white/10 px-3 py-2 text-sm hover:bg-white/5">
                  <Plus size={15} aria-hidden="true" /> New cycle
                </button>
                <button type="button" onClick={() => setShowArchivedCycles((value) => !value)} className="rounded-lg border border-white/10 px-3 py-2 text-sm text-gray-200 hover:bg-white/5">
                  {showArchivedCycles ? 'Show active cycles' : 'Show archived cycles'}
                </button>
              </div>
              <form onSubmit={saveCycle} className="grid gap-4 rounded-xl border border-indigo-300/15 bg-indigo-300/[0.03] p-4 sm:grid-cols-2 lg:grid-cols-3">
                <SelectField label="Cycle owner" value={cycleForm.ownerType} onChange={(value) => setCycleForm({ ...cycleForm, ownerType: value, cycleType: value === 'NSFAS' ? 'NSFAS' : 'MAIN', institutionId: '' })} options={[['INSTITUTION', 'Institution'], ['NSFAS', 'NSFAS']]} />
                {cycleForm.ownerType === 'INSTITUTION' && (
                  <SelectField label="Institution" required value={cycleForm.institutionId} onChange={(value) => setCycleForm({ ...cycleForm, institutionId: value })} options={institutions.map((item) => [String(item.id), item.name])} />
                )}
                <TextField label="Cycle name" required value={cycleForm.cycleName} onChange={(value) => setCycleForm({ ...cycleForm, cycleName: value })} />
                <TextField label="Application year" type="number" required value={cycleForm.applicationYear} onChange={(value) => setCycleForm({ ...cycleForm, applicationYear: value })} />
                <TextField label="Intake year" type="number" required value={cycleForm.intakeYear} onChange={(value) => setCycleForm({ ...cycleForm, intakeYear: value })} />
                {cycleForm.ownerType === 'INSTITUTION' && <SelectField label="Cycle type" value={cycleForm.cycleType} onChange={(value) => setCycleForm({ ...cycleForm, cycleType: value })} options={cycleTypes.filter(([value]) => value !== 'NSFAS')} />}
                <TextField label="Opening date" type="date" value={cycleForm.openingDate} onChange={(value) => setCycleForm({ ...cycleForm, openingDate: value })} />
                <TextField label="Closing date" type="date" value={cycleForm.closingDate} onChange={(value) => setCycleForm({ ...cycleForm, closingDate: value })} />
                <TextField label="Official source URL" type="url" value={cycleForm.officialSourceUrl} onChange={(value) => setCycleForm({ ...cycleForm, officialSourceUrl: value })} />
                <TextField label="Date last verified" type="date" value={cycleForm.lastVerifiedAt} onChange={(value) => setCycleForm({ ...cycleForm, lastVerifiedAt: value })} />
                <TextField label="Reminder days before closing" value={cycleForm.reminderDaysBefore} onChange={(value) => setCycleForm({ ...cycleForm, reminderDaysBefore: value })} />
                <div className="flex items-end gap-2">
                  <button type="submit" disabled={savingCycle} className="inline-flex min-h-10 items-center gap-2 rounded-lg bg-indigo-500 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-400 disabled:opacity-50">
                    <Save size={15} aria-hidden="true" /> {savingCycle ? 'Saving…' : cycleId ? 'Save changes' : 'Add cycle'}
                  </button>
                  {cycleId && <button type="button" onClick={resetCycle} className="min-h-10 rounded-lg border border-white/10 px-3 text-sm text-gray-300 hover:bg-white/5">Cancel edit</button>}
                </div>
              </form>
              <div className="mt-5 space-y-3">
                {cycles.length === 0 ? (
                  <p className="rounded-lg border border-dashed border-white/10 p-4 text-sm text-gray-400">No active application cycles have been entered.</p>
                ) : cycles.map((cycle) => (
                  <article key={cycle.id} className="flex flex-col gap-3 rounded-xl border border-white/5 bg-black/10 p-4 sm:flex-row sm:items-center sm:justify-between">
                    <div className="min-w-0">
                      <p className="font-medium text-white">{cycle.institutionName} · {cycle.cycleName}{cycle.archived ? ' · Archived' : ''}</p>
                      <p className="mt-1 text-xs text-gray-400">
                        Application {cycle.applicationYear} · Intake {cycle.intakeYear} · {formatDate(cycle.openingDate)} to {formatDate(cycle.closingDate)}
                      </p>
                    </div>
                    <div className="flex shrink-0 flex-wrap gap-2">
                      {!cycle.archived && <button type="button" onClick={() => editCycle(cycle)} className="rounded-md border border-white/10 px-3 py-1.5 text-xs text-gray-200 hover:bg-white/5">Edit</button>}
                      <button type="button" onClick={() => viewHistory(cycle.id)} className="inline-flex items-center gap-1 rounded-md border border-white/10 px-3 py-1.5 text-xs text-gray-200 hover:bg-white/5">
                        <History size={13} aria-hidden="true" /> History
                      </button>
                      {!cycle.archived && (
                        <button type="button" onClick={() => archiveCycle(cycle.id)} className="inline-flex items-center gap-1 rounded-md border border-red-400/20 px-3 py-1.5 text-xs text-red-200 hover:bg-red-400/10">
                          <Archive size={13} aria-hidden="true" /> Archive
                        </button>
                      )}
                    </div>
                  </article>
                ))}
              </div>
              {history && (
                <section aria-label="Cycle change history" className="mt-4 rounded-xl border border-indigo-300/20 bg-indigo-300/[0.03] p-4">
                  <h3 className="font-medium text-white">Change history</h3>
                  {history.records.length === 0 ? <p className="mt-2 text-sm text-gray-400">No history records.</p> : (
                    <ol className="mt-3 space-y-3">
                      {history.records.map((record) => (
                        <li key={record.id} className="border-l border-indigo-300/30 pl-3">
                          <p className="text-xs text-indigo-100">{record.changeType} · {new Date(record.changedAt).toLocaleString()} · User {record.changedByUserId}</p>
                          <details className="mt-1 text-xs text-gray-300">
                            <summary className="cursor-pointer">Values</summary>
                            {record.previousValues && <pre className="mt-2 overflow-auto rounded bg-black/20 p-2">Before: {JSON.stringify(JSON.parse(record.previousValues), null, 2)}</pre>}
                            <pre className="mt-2 overflow-auto rounded bg-black/20 p-2">After: {JSON.stringify(JSON.parse(record.newValues), null, 2)}</pre>
                          </details>
                        </li>
                      ))}
                    </ol>
                  )}
                </section>
              )}
            </section>
          </>
        )}
      </div>
    </main>
  );
};

function TextField({ label, type = 'text', value, onChange, required = false }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-xs font-medium text-gray-400">{label}</span>
      <input
        type={type}
        required={required}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        className="w-full rounded-lg border border-white/10 bg-dark-bg px-3 py-2.5 text-sm text-white placeholder:text-gray-500 focus:border-indigo-300/60 focus:outline-none"
      />
    </label>
  );
}

function SelectField({ label, value, onChange, options, required = false }) {
  return (
    <label className="block">
      <span className="mb-1.5 block text-xs font-medium text-gray-400">{label}</span>
      <select
        required={required}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        className="w-full rounded-lg border border-white/10 bg-dark-bg px-3 py-2.5 text-sm text-white focus:border-indigo-300/60 focus:outline-none"
      >
        <option value="">Select</option>
        {options.map(([optionValue, optionLabel]) => <option key={optionValue} value={optionValue}>{optionLabel}</option>)}
      </select>
    </label>
  );
}

export default AdminInstitutions;
