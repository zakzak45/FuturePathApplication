import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  Building2,
  CalendarDays,
  ExternalLink,
  MapPin,
  Search,
} from 'lucide-react';
import { authAPI, institutionAPI } from '../services/api';
import { clearSession, getStoredUser } from '../utils/auth';
import usePageMeta from '../utils/usePageMeta';

const provinces = [
  'Eastern Cape', 'Free State', 'Gauteng', 'KwaZulu-Natal', 'Limpopo',
  'Mpumalanga', 'Northern Cape', 'North West', 'Western Cape',
];

const institutionTypes = [
  ['UNIVERSITY', 'University (type not classified)'],
  ['TRADITIONAL_UNIVERSITY', 'Traditional university'],
  ['COMPREHENSIVE_UNIVERSITY', 'Comprehensive university'],
  ['UNIVERSITY_OF_TECHNOLOGY', 'University of technology'],
  ['PUBLIC_TVET_COLLEGE', 'TVET college'],
  ['OTHER_PUBLIC_TERTIARY_INSTITUTION', 'Other public tertiary institution'],
];

const statuses = [
  ['OPEN', 'Open'],
  ['OPENING_SOON', 'Opening soon'],
  ['UPCOMING', 'Upcoming'],
  ['CLOSED', 'Closed'],
  ['DATES_NOT_ANNOUNCED', 'Dates not announced'],
];

const typeLabels = {
  UNIVERSITY: 'University',
  TRADITIONAL_UNIVERSITY: 'Traditional university',
  COMPREHENSIVE_UNIVERSITY: 'Comprehensive university',
  UNIVERSITY_OF_TECHNOLOGY: 'University of technology',
  TVET_COLLEGE: 'TVET college',
  PUBLIC_TVET_COLLEGE: 'TVET college',
  OTHER_PUBLIC_TERTIARY_INSTITUTION: 'Other public tertiary institution',
  CAO: 'Application service',
};

const statusDetails = {
  OPEN: ['Open', 'border-emerald-400/30 bg-emerald-400/10 text-emerald-200'],
  OPENING_SOON: ['Opening soon', 'border-amber-400/30 bg-amber-400/10 text-amber-100'],
  UPCOMING: ['Upcoming', 'border-sky-400/30 bg-sky-400/10 text-sky-100'],
  CLOSED: ['Closed', 'border-gray-500/30 bg-gray-500/10 text-gray-300'],
  DATES_NOT_ANNOUNCED: ['Dates not announced', 'border-gray-500/30 bg-gray-500/10 text-gray-300'],
};

const formatDate = (value) => {
  if (!value) return null;
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day).toLocaleDateString('en-ZA', {
    day: 'numeric', month: 'long', year: 'numeric',
  });
};

const statusInfo = (status = 'DATES_NOT_ANNOUNCED') => {
  const expected = status.startsWith('EXPECTED_');
  const key = expected ? status.slice('EXPECTED_'.length) : status;
  const [label, classes] = statusDetails[key] || statusDetails.DATES_NOT_ANNOUNCED;
  return { expected, label: expected ? `Expected ${label.toLowerCase()}` : label, classes };
};

const safeHttpUrl = (value) => {
  try {
    const url = new URL(value);
    return ['https:', 'http:'].includes(url.protocol) ? url.href : null;
  } catch {
    return null;
  }
};

function ExternalAction({ href, children }) {
  const url = safeHttpUrl(href);
  if (!url) return null;
  return (
    <a
      href={url}
      target="_blank"
      rel="noopener noreferrer"
      className="inline-flex min-h-10 items-center justify-center gap-2 rounded-lg border border-white/10 px-3 py-2 text-sm font-medium text-gray-200 transition hover:border-indigo-300/40 hover:bg-white/5 hover:text-white"
    >
      {children} <ExternalLink size={14} aria-hidden="true" />
    </a>
  );
}

function StatusBadge({ status }) {
  const detail = statusInfo(status);
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-semibold ${detail.classes}`}>
      {detail.label}
      {detail.expected && <span className="rounded-full bg-black/20 px-1.5 py-0.5 text-[10px] uppercase tracking-wide">Expected</span>}
    </span>
  );
}

function CycleDetails({ cycle }) {
  if (!cycle) {
    return <p className="mt-4 text-sm text-gray-400">Dates not announced.</p>;
  }
  const opening = formatDate(cycle.displayOpeningDate);
  const closing = formatDate(cycle.displayClosingDate);
  return (
    <div className="mt-4 rounded-xl border border-white/5 bg-black/15 p-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-sm font-semibold text-white">{cycle.cycleName}</p>
          <p className="mt-1 text-xs text-gray-400">
            Application year {cycle.displayApplicationYear}
            {' · '}Intake {cycle.intakeYear}
          </p>
        </div>
        <StatusBadge status={cycle.status} />
      </div>
      {opening && closing ? (
        <p className="mt-3 flex items-start gap-2 text-sm text-gray-200">
          <CalendarDays size={16} className="mt-0.5 shrink-0 text-indigo-300" aria-hidden="true" />
          <span>Opens {opening} <span className="text-gray-500">·</span> Closes {closing}</span>
        </p>
      ) : (
        <p className="mt-3 text-sm text-gray-400">Dates not announced.</p>
      )}
      {cycle.expected && (
        <p className="mt-2 text-xs leading-5 text-amber-100/80">
          Expected dates, based on 2026. Confirm dates on the official website.
        </p>
      )}
      {cycle.officialSourceUrl && (
        <a
          href={safeHttpUrl(cycle.officialSourceUrl)}
          target="_blank"
          rel="noopener noreferrer"
          className="mt-3 inline-flex items-center gap-1 text-xs text-indigo-200 underline decoration-indigo-200/40 underline-offset-4 hover:text-white"
        >
          View application information <ExternalLink size={12} aria-hidden="true" />
        </a>
      )}
    </div>
  );
}

function InstitutionCard({ institution }) {
  const cycle = institution.relevantCycle;
  return (
    <article className="flex h-full flex-col rounded-2xl border border-white/10 bg-dark-card p-5 transition duration-200 hover:-translate-y-0.5 hover:border-indigo-300/30 hover:shadow-xl hover:shadow-black/10 sm:p-6">
      <div className="flex items-start gap-3">
        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-indigo-400/10 text-indigo-200">
          <Building2 size={20} aria-hidden="true" />
        </span>
        <div className="min-w-0 flex-1">
          <h2 className="text-lg font-semibold leading-6 text-white">{institution.name}</h2>
          <p className="mt-1 text-xs font-medium text-indigo-200">{typeLabels[institution.type] || institution.type}</p>
        </div>
      </div>
      {(institution.city || institution.province) && (
        <p className="mt-3 flex items-center gap-1.5 text-sm text-gray-400">
          <MapPin size={15} aria-hidden="true" />
          {[institution.city, institution.province].filter(Boolean).join(', ')}
        </p>
      )}
      {cycle ? <CycleDetails cycle={cycle} /> : (
        <div className="mt-4 flex flex-wrap items-center justify-between gap-2">
          <p className="text-sm text-gray-400">Application dates not announced.</p>
          <StatusBadge status="DATES_NOT_ANNOUNCED" />
        </div>
      )}
      {institution.cycles?.length > 1 && (
        <details className="mt-3 text-sm">
          <summary className="cursor-pointer text-indigo-200 hover:text-white">
            View {institution.cycles.length - 1} other application {institution.cycles.length === 2 ? 'cycle' : 'cycles'}
          </summary>
          <div className="space-y-2">
            {institution.cycles.filter((item) => item.id !== cycle?.id).map((otherCycle) => (
              <CycleDetails key={otherCycle.id} cycle={otherCycle} />
            ))}
          </div>
        </details>
      )}
      <div className="mt-auto flex flex-wrap gap-2 pt-5">
        <ExternalAction href={institution.websiteUrl}>Visit official website</ExternalAction>
        <ExternalAction href={institution.applicationUrl}>
          {institution.applicationPortalName ? `Apply through ${institution.applicationPortalName}` : 'Apply on official portal'}
        </ExternalAction>
        <ExternalAction href={institution.officialAdmissionsUrl}>View application information</ExternalAction>
      </div>
    </article>
  );
}

const InstitutionsDirectory = () => {
  const user = getStoredUser();
  usePageMeta('Institutions & Colleges | FuturePath', 'Find South African public institutions and application dates.', { noindex: true });
  const [filters, setFilters] = useState({
    q: '', type: '', province: '', status: '', intakeYear: '',
  });
  const [page, setPage] = useState(0);
  const [directory, setDirectory] = useState(null);
  const [nsfas, setNsfas] = useState(null);
  const [loading, setLoading] = useState(true);
  const [nsfasLoading, setNsfasLoading] = useState(true);
  const [error, setError] = useState('');
  const [nsfasError, setNsfasError] = useState('');

  const loadDirectory = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = {
        page,
        size: 12,
        ...Object.fromEntries(Object.entries(filters).filter(([, value]) => value !== '')),
      };
      const response = await institutionAPI.getDirectory(params);
      setDirectory(response.data);
    } catch (loadError) {
      setError(loadError.response?.data?.message || 'We could not load the institution directory. Please try again.');
    } finally {
      setLoading(false);
    }
  }, [filters, page]);

  const loadNsfas = useCallback(async () => {
    setNsfasLoading(true);
    setNsfasError('');
    try {
      const response = await institutionAPI.getNsfas();
      setNsfas(response.data);
    } catch (loadError) {
      setNsfasError(loadError.response?.data?.message || 'NSFAS information could not be loaded.');
    } finally {
      setNsfasLoading(false);
    }
  }, []);

  useEffect(() => { loadDirectory(); }, [loadDirectory]);
  useEffect(() => { loadNsfas(); }, [loadNsfas]);

  const updateFilter = (name, value) => {
    setPage(0);
    setFilters((current) => ({ ...current, [name]: value }));
  };
  const nsfasCycle = useMemo(() => nsfas?.cycles?.[0] || null, [nsfas]);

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

  return (
    <main id="main-content" className="min-h-screen bg-dark-bg text-white">
      <header className="border-b border-white/5 bg-dark-bg/90">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-4 sm:px-6 lg:px-8">
          <Link to="/student/dashboard" className="inline-flex items-center gap-2 text-sm text-gray-300 transition hover:text-white">
            <ArrowLeft size={16} aria-hidden="true" /> Student portal
          </Link>
          <div className="flex items-center gap-4">
            <span className="hidden text-sm text-gray-400 sm:inline">{user?.name}</span>
            <button type="button" onClick={handleLogout} className="text-sm text-gray-300 hover:text-white">Sign out</button>
          </div>
        </div>
      </header>
      <div className="mx-auto max-w-7xl px-4 py-8 sm:px-6 sm:py-10 lg:px-8">
        <section>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-indigo-300">Explore your next step</p>
          <h1 className="mt-2 text-3xl font-bold tracking-tight text-white sm:text-4xl">Institutions &amp; Colleges</h1>
          <p className="mt-3 max-w-2xl text-sm leading-6 text-gray-400 sm:text-base">
            Find South African public universities, universities of technology, TVET colleges and their official application information.
          </p>
        </section>

        <section aria-label="Search and filter institutions" className="mt-7 rounded-2xl border border-white/10 bg-dark-card p-4 sm:p-5">
          <label htmlFor="institution-search" className="sr-only">Search by institution name</label>
          <div className="relative">
            <Search size={18} className="absolute left-4 top-1/2 -translate-y-1/2 text-gray-500" aria-hidden="true" />
            <input
              id="institution-search"
              type="search"
              value={filters.q}
              onChange={(event) => updateFilter('q', event.target.value)}
              placeholder="Search institutions by name"
              className="w-full rounded-xl border border-white/10 bg-dark-bg py-3 pl-11 pr-4 text-sm text-white placeholder:text-gray-500 focus:border-indigo-300/60 focus:outline-none focus:ring-2 focus:ring-indigo-400/20"
            />
          </div>
          <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <FilterSelect id="type-filter" label="Institution type" value={filters.type} onChange={(value) => updateFilter('type', value)} options={institutionTypes} />
            <FilterSelect id="province-filter" label="Province" value={filters.province} onChange={(value) => updateFilter('province', value)} options={provinces.map((value) => [value, value])} />
            <FilterSelect id="status-filter" label="Application status" value={filters.status} onChange={(value) => updateFilter('status', value)} options={statuses} />
            <label className="block">
              <span className="mb-1.5 block text-xs font-medium text-gray-400">Intake year</span>
              <input
                type="number"
                min="2020"
                max="2200"
                inputMode="numeric"
                value={filters.intakeYear}
                onChange={(event) => updateFilter('intakeYear', event.target.value)}
                placeholder="Any year"
                className="w-full rounded-lg border border-white/10 bg-dark-bg px-3 py-2.5 text-sm text-white placeholder:text-gray-500 focus:border-indigo-300/60 focus:outline-none"
              />
            </label>
          </div>
        </section>

        <section aria-label="Directory overview" className="mt-5 grid grid-cols-2 gap-3 sm:grid-cols-4">
          <OverviewStat label="Institutions" value={directory?.totalInstitutions ?? '—'} />
          <OverviewStat label="Open" value={directory?.openCount ?? '—'} />
          <OverviewStat label="Opening soon" value={directory?.openingSoonCount ?? '—'} />
          <OverviewStat label="Closed" value={directory?.closedCount ?? '—'} />
        </section>

        <section aria-labelledby="institution-list-heading" className="mt-8">
          <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 id="institution-list-heading" className="text-xl font-semibold text-white">Browse institutions</h2>
              {directory && <p className="mt-1 text-sm text-gray-500">{directory.totalElements} matches</p>}
            </div>
          </div>
          {error && (
            <div role="alert" className="rounded-xl border border-red-400/25 bg-red-950/30 p-4 text-sm text-red-100">
              <p>{error}</p>
              <button type="button" onClick={loadDirectory} className="mt-2 font-semibold underline underline-offset-4">Try again</button>
            </div>
          )}
          {loading ? (
            <div role="status" aria-label="Loading institutions" className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
              {[1, 2, 3, 4, 5, 6].map((item) => (
                <div key={item} className="skeleton h-64 rounded-2xl" aria-hidden="true" />
              ))}
            </div>
          ) : !error && directory?.content?.length ? (
            <>
              <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                {directory.content.map((institution) => <InstitutionCard key={institution.id} institution={institution} />)}
              </div>
              {directory.totalPages > 1 && (
                <nav aria-label="Institution pages" className="mt-6 flex items-center justify-between gap-4">
                  <p className="text-sm text-gray-400">Page {directory.page + 1} of {directory.totalPages}</p>
                  <div className="flex gap-2">
                    <button type="button" disabled={page === 0} onClick={() => setPage((value) => value - 1)} className="rounded-lg border border-white/10 px-4 py-2 text-sm text-gray-200 disabled:opacity-40">Previous</button>
                    <button type="button" disabled={page + 1 >= directory.totalPages} onClick={() => setPage((value) => value + 1)} className="rounded-lg border border-white/10 px-4 py-2 text-sm text-gray-200 disabled:opacity-40">Next</button>
                  </div>
                </nav>
              )}
            </>
          ) : !error ? (
            <div className="rounded-2xl border border-dashed border-white/10 bg-dark-card px-6 py-12 text-center">
              <Building2 className="mx-auto text-gray-500" size={32} aria-hidden="true" />
              <h3 className="mt-3 font-semibold text-white">No institutions match those filters</h3>
              <p className="mt-2 text-sm text-gray-400">Try a different name, province, status or intake year.</p>
            </div>
          ) : null}
          <p className="mt-5 text-xs leading-5 text-gray-500">
            Application dates and requirements are subject to change. Always verify the latest information through the institution&apos;s official website.
            FuturePath helps you find information; it does not replace official admission systems.
          </p>
        </section>

        <section aria-labelledby="nsfas-heading" className="mt-10 rounded-2xl border border-white/10 bg-dark-card p-5 sm:p-6">
          <div className="flex flex-wrap items-start justify-between gap-4">
            <div>
              <p className="text-xs font-semibold uppercase tracking-[0.14em] text-indigo-300">Student funding</p>
              <h2 id="nsfas-heading" className="mt-1 text-xl font-semibold">NSFAS applications</h2>
              <p className="mt-2 max-w-2xl text-sm leading-6 text-gray-400">
                {nsfas?.informationMessage || 'Official application guidance and requirements are published by NSFAS.'}
              </p>
            </div>
            <div className="flex flex-wrap gap-2">
              <ExternalAction href={nsfas?.officialWebsiteUrl}>NSFAS official website</ExternalAction>
              <ExternalAction href={nsfas?.applicationPortalUrl}>Apply on NSFAS portal</ExternalAction>
            </div>
          </div>
          {nsfasError && <p role="alert" className="mt-4 text-sm text-red-200">{nsfasError}</p>}
          {nsfasLoading ? (
            <div className="skeleton mt-4 h-28 rounded-xl" aria-label="Loading NSFAS dates" role="status" />
          ) : nsfasCycle ? (
            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              {(nsfas?.cycles || []).map((cycle) => (
                <div key={cycle.id} className="rounded-xl border border-white/5 bg-black/15 p-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h3 className="font-medium text-white">{cycle.cycleName}</h3>
                    <StatusBadge status={cycle.status} />
                  </div>
                  <p className="mt-2 text-sm text-gray-300">
                    {cycle.displayOpeningDate && cycle.displayClosingDate
                      ? `Opens ${formatDate(cycle.displayOpeningDate)} · Closes ${formatDate(cycle.displayClosingDate)}`
                      : 'Dates not announced'}
                  </p>
                  <p className="mt-1 text-xs text-gray-500">Academic year {cycle.intakeYear}</p>
                  {cycle.status === 'CLOSED' && <p className="mt-2 text-xs text-gray-500">Historical application window.</p>}
                  {cycle.expected && <p className="mt-2 text-xs text-amber-100/80">Expected dates, based on 2026; confirm with NSFAS.</p>}
                  {safeHttpUrl(cycle.officialSourceUrl) && (
                    <a
                      href={safeHttpUrl(cycle.officialSourceUrl)}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="mt-2 inline-flex items-center gap-1 text-xs text-indigo-200 underline decoration-indigo-200/40 underline-offset-4 hover:text-white"
                    >
                      View official date source <ExternalLink size={12} aria-hidden="true" />
                    </a>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <p className="mt-4 rounded-xl border border-white/5 bg-black/15 p-4 text-sm text-gray-300">
              Dates not announced. Review eligibility and required supporting documents on the official NSFAS website.
            </p>
          )}
          <p className="mt-4 text-xs leading-5 text-gray-500">
            NSFAS eligibility and supporting-document requirements can change; confirm them directly on the official NSFAS website before applying.
          </p>
        </section>
      </div>
    </main>
  );
};

function FilterSelect({ id, label, value, onChange, options }) {
  return (
    <label htmlFor={id} className="block">
      <span className="mb-1.5 block text-xs font-medium text-gray-400">{label}</span>
      <select
        id={id}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        className="w-full rounded-lg border border-white/10 bg-dark-bg px-3 py-2.5 text-sm text-white focus:border-indigo-300/60 focus:outline-none"
      >
        <option value="">All</option>
        {options.map(([optionValue, optionLabel]) => <option key={optionValue} value={optionValue}>{optionLabel}</option>)}
      </select>
    </label>
  );
}

function OverviewStat({ label, value }) {
  return (
    <div className="rounded-xl border border-white/10 bg-dark-card px-4 py-3">
      <p className="text-xs text-gray-400">{label}</p>
      <p className="mt-1 text-2xl font-semibold tabular-nums text-white">{value}</p>
    </div>
  );
}

export default InstitutionsDirectory;
