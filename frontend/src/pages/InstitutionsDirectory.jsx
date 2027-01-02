import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  Building2,
  ExternalLink,
  MapPin,
  Search,
  X,
} from 'lucide-react';
import { authAPI, institutionAPI } from '../services/api';
import { clearSession, getStoredUser } from '../utils/auth';
import usePageMeta from '../utils/usePageMeta';

const provinces = [
  'Eastern Cape', 'Free State', 'Gauteng', 'KwaZulu-Natal', 'Limpopo',
  'Mpumalanga', 'Northern Cape', 'North West', 'Western Cape',
];

const institutionTypes = [
  ['UNIVERSITY', 'University'],
  ['UNIVERSITY_OF_TECHNOLOGY', 'University of technology'],
  ['TVET_COLLEGE', 'TVET college'],
  ['OTHER_PUBLIC_TERTIARY_INSTITUTION', 'Other public tertiary institution'],
];

const statuses = [
  ['OPEN', 'Open'],
  ['OPENING_SOON', 'Opening soon'],
  ['UPCOMING', 'Upcoming'],
  ['CLOSED', 'Closed'],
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
    </span>
  );
}

function VerificationLabel({ cycle }) {
  const verified = Boolean(cycle.lastVerifiedAt) && !cycle.expected;
  return (
    <span className={`text-xs ${verified ? 'text-emerald-200' : 'text-amber-100'}`}>
      {verified ? `Verified ${formatDate(cycle.lastVerifiedAt)}` : 'Unverified'}
    </span>
  );
}

function CycleDetails({ cycle, intakeYear }) {
  const opening = formatDate(cycle?.displayOpeningDate);
  const closing = formatDate(cycle?.displayClosingDate);
  const sourceUrl = safeHttpUrl(cycle?.officialSourceUrl);
  return (
    <div className="mt-4 rounded-xl border border-white/5 bg-black/15 p-4">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-sm font-semibold text-white">{cycle?.cycleName || 'Application dates'}</p>
          {cycle && (
            <p className="mt-1 text-xs text-gray-400">
              Application year {cycle.displayApplicationYear}
              {' · '}Intake {cycle.intakeYear}
            </p>
          )}
          {!cycle && <p className="mt-1 text-xs text-gray-400">Intake {intakeYear}</p>}
        </div>
        <div className="flex flex-col items-end gap-1">
          <StatusBadge status={cycle?.status || 'DATES_NOT_ANNOUNCED'} />
          {cycle && <VerificationLabel cycle={cycle} />}
        </div>
      </div>
      <div className="mt-3 grid grid-cols-2 gap-3">
        <div className="rounded-lg bg-white/[0.03] p-3">
          <p className="text-[11px] font-medium uppercase tracking-wide text-gray-400">Opening date</p>
          <p className="mt-1 text-sm font-semibold text-gray-100">{opening || 'Not yet announced'}</p>
        </div>
        <div className="rounded-lg bg-white/[0.03] p-3">
          <p className="text-[11px] font-medium uppercase tracking-wide text-gray-400">Closing date</p>
          <p className="mt-1 text-sm font-semibold text-gray-100">{closing || 'Not yet announced'}</p>
        </div>
      </div>
      {cycle?.status === 'CLOSED' && !cycle.expected && (
        <p className="mt-2 text-xs text-gray-400">Historical application window.</p>
      )}
      {sourceUrl && (
        <a
          href={sourceUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="mt-3 inline-flex items-center gap-1 text-xs text-indigo-200 underline decoration-indigo-200/40 underline-offset-4 hover:text-white"
        >
          Official date source <ExternalLink size={12} aria-hidden="true" />
        </a>
      )}
    </div>
  );
}

function InstitutionCard({ institution, targetIntakeYear }) {
  const cycle = institution.relevantCycle;
  const otherCycles = (institution.cycles || []).filter((item) => item.id !== cycle?.id);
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
      <CycleDetails cycle={cycle} intakeYear={targetIntakeYear} />
      {otherCycles.length > 0 && (
        <details className="mt-3 text-sm">
          <summary className="cursor-pointer text-indigo-200 hover:text-white">
            View {otherCycles.length} other application {otherCycles.length === 1 ? 'cycle' : 'cycles'}
          </summary>
          <div className="space-y-2">
            {otherCycles.map((otherCycle) => (
              <CycleDetails key={otherCycle.id} cycle={otherCycle} intakeYear={otherCycle.intakeYear} />
            ))}
          </div>
        </details>
      )}
      <div className="mt-auto flex flex-wrap gap-2 pt-5">
        <ExternalAction href={institution.websiteUrl}>Visit official website</ExternalAction>
        {institution.applicationUrl && (
          <ExternalAction href={institution.applicationUrl}>
            {institution.applicationPortalName
              ? `Apply via ${institution.applicationPortalName}`
              : 'Apply on official portal'}
          </ExternalAction>
        )}
        {!institution.applicationUrl && institution.officialAdmissionsUrl && (
          <ExternalAction href={institution.officialAdmissionsUrl}>Admissions information</ExternalAction>
        )}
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
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [page, setPage] = useState(0);
  const [directory, setDirectory] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    const timeout = window.setTimeout(() => setDebouncedQuery(filters.q), 250);
    return () => window.clearTimeout(timeout);
  }, [filters.q]);

  const loadDirectory = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = { page, size: 12 };
      if (debouncedQuery.trim()) params.q = debouncedQuery.trim();
      for (const [name, value] of Object.entries({
        type: filters.type,
        province: filters.province,
        status: filters.status,
        intakeYear: filters.intakeYear,
      })) {
        if (value) params[name] = value;
      }
      const response = await institutionAPI.getDirectory(params);
      setDirectory(response.data);
    } catch (loadError) {
      setError(loadError.response?.data?.message || 'We could not load the institution directory. Please try again.');
    } finally {
      setLoading(false);
    }
  }, [debouncedQuery, filters.intakeYear, filters.province, filters.status, filters.type, page]);

  useEffect(() => { loadDirectory(); }, [loadDirectory]);

  const updateFilter = (name, value) => {
    setPage(0);
    setFilters((current) => ({ ...current, [name]: value }));
  };
  const clearFilters = () => {
    setPage(0);
    setFilters({ q: '', type: '', province: '', status: '', intakeYear: '' });
  };
  const hasFilters = Object.values(filters).some(Boolean);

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
          <label htmlFor="institution-search" className="sr-only">
            Search institutions by name, code, city or province
          </label>
          <div className="relative">
            <Search size={18} className="absolute left-4 top-1/2 -translate-y-1/2 text-gray-500" aria-hidden="true" />
            <input
              id="institution-search"
              type="search"
              value={filters.q}
              onChange={(event) => updateFilter('q', event.target.value)}
              placeholder="Name, abbreviation, city or province"
              autoComplete="off"
              className="w-full rounded-xl border border-white/10 bg-dark-bg py-3 pl-11 pr-12 text-sm text-white placeholder:text-gray-500 focus:border-indigo-300/60 focus:outline-none focus:ring-2 focus:ring-indigo-400/20"
            />
            {filters.q && (
              <button
                type="button"
                onClick={() => updateFilter('q', '')}
                aria-label="Clear institution search"
                className="absolute right-3 top-1/2 -translate-y-1/2 rounded-md p-1 text-gray-400 transition hover:bg-white/10 hover:text-white"
              >
                <X size={16} aria-hidden="true" />
              </button>
            )}
          </div>
          <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <FilterSelect id="type-filter" label="Institution type" value={filters.type} onChange={(value) => updateFilter('type', value)} options={institutionTypes} />
            <FilterSelect id="province-filter" label="Province" value={filters.province} onChange={(value) => updateFilter('province', value)} options={provinces.map((value) => [value, value])} />
            <FilterSelect id="status-filter" label="Application status" value={filters.status} onChange={(value) => updateFilter('status', value)} options={statuses} />
            <label htmlFor="intake-year-filter" className="block">
              <span className="mb-1.5 block text-xs font-medium text-gray-400">Intake year</span>
              <select
                id="intake-year-filter"
                value={filters.intakeYear}
                onChange={(event) => updateFilter('intakeYear', event.target.value)}
                className="w-full rounded-lg border border-white/10 bg-dark-bg px-3 py-2.5 text-sm text-white placeholder:text-gray-500 focus:border-indigo-300/60 focus:outline-none"
              >
                <option value="">Any intake year</option>
                {(directory?.availableIntakeYears || []).map((year) => (
                  <option key={year} value={year}>{year}</option>
                ))}
              </select>
            </label>
          </div>
          {hasFilters && (
            <div className="mt-3 flex justify-end">
              <button
                type="button"
                onClick={clearFilters}
                className="text-sm font-medium text-indigo-200 underline decoration-indigo-200/40 underline-offset-4 transition hover:text-white"
              >
                Clear filters
              </button>
            </div>
          )}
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
                {directory.content.map((institution) => (
                  <InstitutionCard
                    key={institution.id}
                    institution={institution}
                    targetIntakeYear={filters.intakeYear || directory.targetIntakeYear}
                  />
                ))}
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
              <p className="mt-2 text-sm text-gray-400">Try a name, abbreviation, location or another available filter.</p>
            </div>
          ) : null}
          <p className="mt-5 text-xs leading-5 text-gray-500">
            Dates and requirements can change. FuturePath can help with your application; use the institution&apos;s official information when details need confirmation.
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
