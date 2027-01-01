import { useEffect, useState } from 'react';
import { adminAdmissionsAPI } from '../services/api';
import {
  parseAdmissionsCalendarDate,
  publicTvetAdmissions2027,
  universityAdmissions2027,
} from '../data/admissionsCalendar2027.js';

const INTAKES = ['MAIN', 'MIDYEAR', 'LATE', 'POSTGRADUATE'];
const CLASSIFICATIONS = ['EXPECTED', 'VERIFIED', 'HISTORICAL', 'UNVERIFIED'];
const STATUS_LABELS = {
  OPEN: 'Open',
  CLOSING_SOON: 'Closing soon',
  OPENING_SOON: 'Opening soon',
  UPCOMING: 'Opening later',
  EXPECTED: 'Expected',
  UNVERIFIED: 'Unverified',
  CLOSED: 'Closed',
};

const emptyCycleForm = {
  academicYear: new Date().getFullYear(),
  intake: 'MAIN',
  programmeName: '',
  faculty: '',
  campus: '',
  openingDate: '',
  closingDate: '',
  closingTime: '',
  applicationUrl: '',
  sourceUrl: '',
  dateClassification: 'EXPECTED',
  reason: '',
};

const calendar2027Entries = [...universityAdmissions2027, ...publicTvetAdmissions2027]
  .map((institution) => ({
    institutionName: institution.name,
    openingDate: parseAdmissionsCalendarDate(institution.opens),
    closingDate: parseAdmissionsCalendarDate(institution.closes),
    sourceUrl: institution.website,
  }));

/**
 * Admin admissions panel: institutions, application cycles, verification and
 * audit history. It is embedded in the existing AdminDashboard.
 */
const AdminAdmissionsPanel = () => {
  const [institutions, setInstitutions] = useState([]);
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState('');
  const [cycles, setCycles] = useState([]);
  const [cycleForm, setCycleForm] = useState(emptyCycleForm);
  const [editingCycle, setEditingCycle] = useState(null);
  const [history, setHistory] = useState([]);
  const [log, setLog] = useState([]);
  const [summary, setSummary] = useState(null);
  const [targetAcademicYear, setTargetAcademicYear] = useState(new Date().getFullYear());
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busy, setBusy] = useState(false);

  const loadInstitutions = async () => {
    try {
      const response = await adminAdmissionsAPI.adminInstitutions();
      setInstitutions(response.data || []);
    } catch (loadError) {
      setError(loadError.response?.data?.message || 'Could not load institutions.');
    }
  };

  const loadLog = async () => {
    try {
      const response = await adminAdmissionsAPI.getVerificationLog();
      setLog(response.data || []);
    } catch {
      // The verification log is optional for the panel to work.
    }
  };

  useEffect(() => {
    loadInstitutions();
    loadLog();
  }, []);

  const selectedInstitution = institutions.find((item) => String(item.id) === String(selectedId));

  const loadCycles = async (institutionId) => {
    if (!institutionId) {
      setCycles([]);
      return;
    }
    try {
      const response = await adminAdmissionsAPI.getCycles(institutionId);
      setCycles(response.data || []);
    } catch (loadError) {
      setError(loadError.response?.data?.message || 'Could not load application cycles.');
    }
  };

  const selectInstitution = (institutionId) => {
    setSelectedId(institutionId);
    setEditingCycle(null);
    setHistory([]);
    setCycleForm(emptyCycleForm);
    loadCycles(institutionId);
  };

  const runAction = async (action, successMessage) => {
    setBusy(true);
    setError('');
    setNotice('');
    try {
      await action();
      if (successMessage) setNotice(successMessage);
      if (selectedId) await loadCycles(selectedId);
      await loadInstitutions();
      await loadLog();
    } catch (actionError) {
      setError(actionError.response?.data?.message || 'The action could not be completed.');
    } finally {
      setBusy(false);
    }
  };

  const normalisePayload = (form) => ({
    academicYear: Number(form.academicYear),
    intake: form.intake,
    programmeName: form.programmeName || null,
    faculty: form.faculty || null,
    campus: form.campus || null,
    openingDate: form.openingDate || null,
    closingDate: form.closingDate || null,
    closingTime: form.closingTime ? `${form.closingTime}:00` : null,
    applicationUrl: form.applicationUrl || null,
    sourceUrl: form.sourceUrl || null,
    dateClassification: form.dateClassification,
    verificationStatus: form.dateClassification === 'VERIFIED' ? 'VERIFIED' : 'UNVERIFIED',
    reason: form.reason || undefined,
  });

  const submitCycle = async (event) => {
    event.preventDefault();
    if (!selectedId) return;
    if (editingCycle) {
      await runAction(
        () => adminAdmissionsAPI.updateCycle(editingCycle.id, normalisePayload(cycleForm)),
        'Application cycle updated. Previous values are kept in the history.',
      );
      setEditingCycle(null);
    } else {
      await runAction(
        () => adminAdmissionsAPI.createCycle(Number(selectedId), normalisePayload(cycleForm)),
        'Application cycle created.',
      );
    }
    setCycleForm(emptyCycleForm);
  };

  const startEdit = (cycle) => {
    setEditingCycle(cycle);
    setHistory([]);
    setCycleForm({
      academicYear: cycle.academicYear || '',
      intake: cycle.intake || 'MAIN',
      programmeName: cycle.programmeName || '',
      faculty: cycle.faculty || '',
      campus: cycle.campus || '',
      openingDate: cycle.openingDate || '',
      closingDate: cycle.closingDate || '',
      closingTime: cycle.closingTime ? String(cycle.closingTime).slice(0, 5) : '',
      applicationUrl: cycle.applicationUrl || '',
      sourceUrl: cycle.sourceUrl || '',
      dateClassification: cycle.dateClassification || 'EXPECTED',
      reason: '',
    });
  };

  const verifyCycle = (cycle) => runAction(
    () => adminAdmissionsAPI.verifyCycle(cycle.id, {
      openingDate: cycle.openingDate,
      closingDate: cycle.closingDate,
      closingTime: cycle.closingTime,
      sourceUrl: cycle.sourceUrl,
      applicationUrl: cycle.applicationUrl,
      reason: 'Verified by an administrator against the official source.',
    }),
    'Cycle marked as officially verified.',
  );

  const correctCycle = async (cycle) => {
    const closingDate = window.prompt('New closing date (YYYY-MM-DD). Leave empty to keep current:', cycle.closingDate || '');
    if (closingDate === null) return;
    const openingDate = window.prompt('New opening date (YYYY-MM-DD). Leave empty to keep current:', cycle.openingDate || '');
    if (openingDate === null) return;
    const reason = window.prompt('Reason for this correction (required):');
    if (!reason || !reason.trim()) {
      setError('A reason is required to correct a cycle.');
      return;
    }
    await runAction(
      () => adminAdmissionsAPI.correctCycle(cycle.id, {
        academicYear: cycle.academicYear,
        intake: cycle.intake,
        programmeName: cycle.programmeName,
        faculty: cycle.faculty,
        campus: cycle.campus,
        openingDate: openingDate || cycle.openingDate,
        closingDate: closingDate || cycle.closingDate,
        closingTime: cycle.closingTime,
        applicationUrl: cycle.applicationUrl,
        sourceUrl: cycle.sourceUrl,
        dateClassification: cycle.dateClassification,
        verificationStatus: cycle.verificationStatus,
        reason: reason.trim(),
      }),
      'Cycle corrected. The old values are kept in the history.',
    );
  };

  const unverifyCycle = async (cycle) => {
    const reason = window.prompt('Reason for marking this cycle as unverified (required):');
    if (!reason || !reason.trim()) {
      setError('A reason is required to mark a cycle as unverified.');
      return;
    }
    await runAction(
      () => adminAdmissionsAPI.unverifyCycle(cycle.id, reason.trim()),
      'Cycle marked as unverified. It will not trigger notifications.',
    );
  };

  const showHistory = async (cycle) => {
    try {
      const response = await adminAdmissionsAPI.getCycleHistory(cycle.id);
      setHistory(response.data || []);
      setEditingCycle(null);
    } catch (historyError) {
      setError(historyError.response?.data?.message || 'Could not load the cycle history.');
    }
  };

  const runVerification = () => runAction(
    async () => {
      const response = await adminAdmissionsAPI.sync(targetAcademicYear);
      setNotice(`Academic year ${targetAcademicYear} verification finished: ${response.data.checked} checked, ${response.data.updated} updated, ${response.data.unverified} unverified, ${response.data.failed} failed.`);
    },
    '',
  );

  const importRegistry = () => runAction(
    async () => {
      const response = await adminAdmissionsAPI.importRegistry();
      const calendarResponse = await adminAdmissionsAPI.import2027Calendar(calendar2027Entries);
      setSummary({ ...response.data, calendar: calendarResponse.data });
      setNotice('Institution registry and 2027 baseline imported. Baseline dates remain unverified until an official-source check succeeds.');
    },
    '',
  );

  const visibleInstitutions = institutions.filter((institution) =>
    `${institution.name} ${institution.code} ${institution.province || ''}`.toLowerCase()
      .includes(search.trim().toLowerCase()));

  return (
    <section className="card mb-8">
      <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold">Institutions and application dates</h2>
          <p className="mt-1 text-sm text-gray-400">
            Import the 2027 baseline as unverified, then verify the selected academic year against official institution pages.
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <label className="text-xs text-gray-400">
            Academic year
            <input
              type="number"
              min="2020"
              max="2100"
              value={targetAcademicYear}
              onChange={(event) => setTargetAcademicYear(Number(event.target.value) || new Date().getFullYear())}
              className="input-field mt-1 w-28"
            />
          </label>
          <div className="flex items-end gap-2">
            <button type="button" disabled={busy} onClick={runVerification} className="btn-secondary text-sm disabled:opacity-50">
              Verify {targetAcademicYear} from official sites
            </button>
            <button type="button" disabled={busy} onClick={importRegistry} className="btn-secondary text-sm disabled:opacity-50">
              Import institutions + 2027 baseline
            </button>
          </div>
        </div>
      </div>

      {error && <div role="alert" className="mb-4 rounded-lg border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">{error}</div>}
      {notice && <div role="status" className="mb-4 rounded-lg border border-emerald-500/40 bg-emerald-950/40 px-4 py-3 text-sm text-emerald-200">{notice}</div>}

      {summary && (
        <div className="mb-5 rounded-xl border border-white/10 bg-black/20 p-4 text-sm text-gray-300">
          <p className="font-semibold text-white">Import summary</p>
          <p className="mt-1">
            Created {summary.created} · updated {summary.updated} · duplicates skipped {summary.skippedDuplicates}
            {' · '}invalid links {summary.invalidLinks} · missing official link {summary.missingOfficialLink}
            {' · '}pending registration review {summary.pendingRegistrationReview}
          </p>
          <ul className="mt-2 space-y-1 text-xs text-gray-400">
            {(summary.phases || []).map((phase) => (
              <li key={phase.phase}>
                {phase.phase}: {phase.total} entries, {phase.created} created, {phase.updated} updated,
                {' '}{phase.skippedDuplicates} duplicate(s) skipped, {phase.invalidLinks} invalid link(s),
                {' '}{phase.missingOfficialLink} without official link.
              </li>
            ))}
          </ul>
          {summary.calendar && (
            <p className="mt-3">
              2027 cycle baseline: {summary.calendar.created} created · {summary.calendar.updated} updated ·
              {' '}{summary.calendar.skippedVerified} verified cycles preserved ·
              {' '}{summary.calendar.missingInstitutionCount} institution(s) not matched.
            </p>
          )}
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.4fr)]">
        <div>
          <label htmlFor="admissionsInstitutionSearch" className="mb-1 block text-xs font-medium text-gray-400">
            Find an institution
          </label>
          <input
            id="admissionsInstitutionSearch"
            type="search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Search by name, code or province"
            className="input-field mb-3"
          />
          <div className="max-h-[420px] overflow-y-auto rounded-xl border border-white/10">
            {visibleInstitutions.length === 0 ? (
              <p className="p-4 text-sm text-gray-400">No institutions match this search.</p>
            ) : (
              <ul className="divide-y divide-white/5">
                {visibleInstitutions.map((institution) => (
                  <li key={institution.id}>
                    <button
                      type="button"
                      onClick={() => selectInstitution(institution.id)}
                      className={`flex w-full items-center justify-between gap-2 px-3 py-2 text-left text-sm hover:bg-white/5 ${String(selectedId) === String(institution.id) ? 'bg-white/10' : ''}`}
                    >
                      <span>
                        <span className="block font-medium text-white">{institution.name}</span>
                        <span className="block text-xs text-gray-400">
                          {institution.type?.replaceAll('_', ' ').toLowerCase()}
                          {institution.province ? ` · ${institution.province}` : ''}
                        </span>
                      </span>
                      <span className="shrink-0 text-xs text-gray-400">{institution.cycleCount} cycle(s)</span>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>

        <div>
          {!selectedInstitution ? (
            <p className="rounded-xl border border-dashed border-white/10 p-6 text-sm text-gray-400">
              Select an institution to view and manage its application cycles.
            </p>
          ) : (
            <>
              <div className="mb-3">
                <h3 className="text-lg font-semibold text-white">{selectedInstitution.name}</h3>
                <p className="text-xs text-gray-400">
                  {selectedInstitution.type?.replaceAll('_', ' ').toLowerCase()}
                  {selectedInstitution.province ? ` · ${selectedInstitution.province}` : ''}
                  {selectedInstitution.websiteUrl ? ` · ${selectedInstitution.websiteUrl}` : ''}
                </p>
              </div>

              <div className="space-y-2">
                {cycles.length === 0 ? (
                  <p className="rounded-xl border border-dashed border-white/10 p-4 text-sm text-gray-400">
                    No application cycles yet. Add the next cycle below. Leave dates empty if they are not announced.
                  </p>
                ) : cycles.map((cycle) => (
                  <div key={cycle.id} className="rounded-xl border border-white/10 bg-black/20 p-3 text-sm">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-medium text-white">
                        {cycle.academicYear} · {cycle.intake}
                        {cycle.programmeName ? ` · ${cycle.programmeName}` : ''}
                        {cycle.faculty ? ` · ${cycle.faculty}` : ''}
                        {cycle.campus ? ` · ${cycle.campus}` : ''}
                      </span>
                      <span className="rounded-full border border-white/10 px-2.5 py-0.5 text-xs text-gray-200">
                        {STATUS_LABELS[cycle.status] || cycle.status} · {cycle.dateClassification}
                      </span>
                    </div>
                    <p className="mt-1 text-xs text-gray-400">
                      Opens {cycle.openingDate || 'not set'} · Closes {cycle.closingDate || 'not set'}
                      {cycle.closingTime ? ` at ${String(cycle.closingTime).slice(0, 5)}` : ''}
                      {' · '}Checked {cycle.lastCheckedAt ? new Date(cycle.lastCheckedAt).toLocaleString() : 'never'}
                    </p>
                    <div className="mt-2 flex flex-wrap gap-2">
                      <button type="button" disabled={busy} onClick={() => startEdit(cycle)} className="rounded-lg border border-white/10 px-2.5 py-1 text-xs text-gray-200 hover:bg-white/10">Edit</button>
                      <button type="button" disabled={busy} onClick={() => verifyCycle(cycle)} className="rounded-lg border border-emerald-400/30 px-2.5 py-1 text-xs text-emerald-200 hover:bg-emerald-400/10">Verify official</button>
                      <button type="button" disabled={busy} onClick={() => correctCycle(cycle)} className="rounded-lg border border-amber-400/30 px-2.5 py-1 text-xs text-amber-200 hover:bg-amber-400/10">Correct dates</button>
                      <button type="button" disabled={busy} onClick={() => unverifyCycle(cycle)} className="rounded-lg border border-white/10 px-2.5 py-1 text-xs text-gray-200 hover:bg-white/10">Mark unverified</button>
                      <button type="button" disabled={busy} onClick={() => showHistory(cycle)} className="rounded-lg border border-white/10 px-2.5 py-1 text-xs text-gray-200 hover:bg-white/10">History</button>
                    </div>
                  </div>
                ))}
              </div>

              {history.length > 0 && (
                <div className="mt-4 rounded-xl border border-white/10 p-3">
                  <h4 className="text-sm font-semibold text-white">Date-change history</h4>
                  <ul className="mt-2 space-y-2 text-xs text-gray-400">
                    {history.map((item) => (
                      <li key={item.id} className="border-b border-white/5 pb-2">
                        <p className="text-gray-200">
                          {item.previousClosingDate || 'not set'} → {item.newClosingDate || 'not set'}
                          {item.newClosingTime ? ` at ${String(item.newClosingTime).slice(0, 5)}` : ''}
                          {' · '}{item.previousClassification || 'none'} → {item.newClassification || 'none'}
                        </p>
                        <p className="mt-0.5">{item.reason || 'No reason given'} · {new Date(item.changedAt).toLocaleString()}</p>
                      </li>
                    ))}
                  </ul>
                </div>
              )}

              <form onSubmit={submitCycle} className="mt-5 rounded-xl border border-white/10 bg-black/20 p-4">
                <h4 className="text-sm font-semibold text-white">
                  {editingCycle ? `Edit cycle ${editingCycle.id}` : 'Add an application cycle'}
                </h4>
                <div className="mt-3 grid gap-3 sm:grid-cols-2">
                  <div>
                    <label htmlFor="cycleYear" className="mb-1 block text-xs text-gray-400">Academic year</label>
                    <input id="cycleYear" type="number" min="2020" max="2100" value={cycleForm.academicYear} onChange={(e) => setCycleForm((f) => ({ ...f, academicYear: e.target.value }))} className="input-field" required />
                  </div>
                  <div>
                    <label htmlFor="cycleIntake" className="mb-1 block text-xs text-gray-400">Intake</label>
                    <select id="cycleIntake" value={cycleForm.intake} onChange={(e) => setCycleForm((f) => ({ ...f, intake: e.target.value }))} className="input-field">
                      {INTAKES.map((intake) => <option key={intake} value={intake}>{intake}</option>)}
                    </select>
                  </div>
                  <div>
                    <label htmlFor="cycleProgramme" className="mb-1 block text-xs text-gray-400">Programme (optional)</label>
                    <input id="cycleProgramme" type="text" value={cycleForm.programmeName} onChange={(e) => setCycleForm((f) => ({ ...f, programmeName: e.target.value }))} className="input-field" />
                  </div>
                  <div>
                    <label htmlFor="cycleFaculty" className="mb-1 block text-xs text-gray-400">Faculty (optional)</label>
                    <input id="cycleFaculty" type="text" value={cycleForm.faculty} onChange={(e) => setCycleForm((f) => ({ ...f, faculty: e.target.value }))} className="input-field" />
                  </div>
                  <div>
                    <label htmlFor="cycleCampus" className="mb-1 block text-xs text-gray-400">Campus (optional)</label>
                    <input id="cycleCampus" type="text" value={cycleForm.campus} onChange={(e) => setCycleForm((f) => ({ ...f, campus: e.target.value }))} className="input-field" />
                  </div>
                  <div>
                    <label htmlFor="cycleClassification" className="mb-1 block text-xs text-gray-400">Date classification</label>
                    <select id="cycleClassification" value={cycleForm.dateClassification} onChange={(e) => setCycleForm((f) => ({ ...f, dateClassification: e.target.value }))} className="input-field">
                      {CLASSIFICATIONS.map((value) => <option key={value} value={value}>{value}</option>)}
                    </select>
                  </div>
                  <div>
                    <label htmlFor="cycleOpening" className="mb-1 block text-xs text-gray-400">Opening date</label>
                    <input id="cycleOpening" type="date" value={cycleForm.openingDate} onChange={(e) => setCycleForm((f) => ({ ...f, openingDate: e.target.value }))} className="input-field" />
                  </div>
                  <div>
                    <label htmlFor="cycleClosing" className="mb-1 block text-xs text-gray-400">Closing date</label>
                    <input id="cycleClosing" type="date" value={cycleForm.closingDate} onChange={(e) => setCycleForm((f) => ({ ...f, closingDate: e.target.value }))} className="input-field" />
                  </div>
                  <div>
                    <label htmlFor="cycleTime" className="mb-1 block text-xs text-gray-400">Closing time (SAST)</label>
                    <input id="cycleTime" type="time" value={cycleForm.closingTime} onChange={(e) => setCycleForm((f) => ({ ...f, closingTime: e.target.value }))} className="input-field" />
                  </div>
                  <div>
                    <label htmlFor="cycleApplicationUrl" className="mb-1 block text-xs text-gray-400">Official application URL</label>
                    <input id="cycleApplicationUrl" type="url" value={cycleForm.applicationUrl} onChange={(e) => setCycleForm((f) => ({ ...f, applicationUrl: e.target.value }))} className="input-field" />
                  </div>
                  <div className="sm:col-span-2">
                    <label htmlFor="cycleSourceUrl" className="mb-1 block text-xs text-gray-400">Official source URL (evidence)</label>
                    <input id="cycleSourceUrl" type="url" value={cycleForm.sourceUrl} onChange={(e) => setCycleForm((f) => ({ ...f, sourceUrl: e.target.value }))} className="input-field" />
                  </div>
                  <div className="sm:col-span-2">
                    <label htmlFor="cycleReason" className="mb-1 block text-xs text-gray-400">Reason or note (required for corrections)</label>
                    <input id="cycleReason" type="text" value={cycleForm.reason} onChange={(e) => setCycleForm((f) => ({ ...f, reason: e.target.value }))} className="input-field" />
                  </div>
                </div>
                <p className="mt-2 text-xs text-gray-500">
                  Expected dates are never shown as open and never trigger reminders. Only verify dates that an official institution source confirms.
                </p>
                <div className="mt-3 flex flex-wrap gap-2">
                  <button type="submit" disabled={busy} className="btn-primary text-sm disabled:opacity-50">
                    {editingCycle ? 'Save changes' : 'Add cycle'}
                  </button>
                  {editingCycle && (
                    <button type="button" onClick={() => { setEditingCycle(null); setCycleForm(emptyCycleForm); }} className="btn-secondary text-sm">Cancel edit</button>
                  )}
                </div>
              </form>
            </>
          )}
        </div>
      </div>

      <div className="mt-6">
        <h3 className="text-sm font-semibold uppercase tracking-wide text-gray-300">Automated verification log (latest 100)</h3>
        {log.length === 0 ? (
          <p className="mt-2 text-sm text-gray-400">No verification runs recorded yet.</p>
        ) : (
          <div className="mt-2 max-h-72 overflow-auto rounded-xl border border-white/10">
            <table className="w-full min-w-[640px] text-left text-xs">
              <thead className="sticky top-0 bg-dark-card text-gray-500">
                <tr>
                  <th className="px-3 py-2">Institution</th>
                  <th className="px-3 py-2">Outcome</th>
                  <th className="px-3 py-2">Message</th>
                  <th className="px-3 py-2">Time</th>
                </tr>
              </thead>
              <tbody>
                {log.map((row) => (
                  <tr key={row.id} className="border-t border-white/5">
                    <td className="px-3 py-2 text-gray-200">{row.institutionName || '—'}</td>
                    <td className="px-3 py-2 text-gray-300">{row.outcome}</td>
                    <td className="px-3 py-2 text-gray-400">{row.message}</td>
                    <td className="px-3 py-2 text-gray-500">{row.startedAt ? new Date(row.startedAt).toLocaleString() : ''}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  );
};

export default AdminAdmissionsPanel;
