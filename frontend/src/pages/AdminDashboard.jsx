import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Download, FileText, LogOut, Eye } from 'lucide-react';
import { applicationRequestAPI, adminStudentAPI, adminAdmissionsAPI, authAPI, institutionAPI, studentDocumentAPI } from '../services/api';
import { saveBlobAsFile } from '../utils/downloadFile';
import { clearSession, getStoredUser, hasValidSession } from '../utils/auth';
import usePageMeta from '../utils/usePageMeta';
import ConfirmDialog from '../components/ConfirmDialog';

const AdminDashboard = () => {
  const navigate = useNavigate();
  const [user, setUser] = useState(null);
  const [requests, setRequests] = useState([]);
  const [allStudentDocuments, setAllStudentDocuments] = useState([]);
  const [studentDocuments, setStudentDocuments] = useState([]);
  const [students, setStudents] = useState([]);
  const [institutions, setInstitutions] = useState([]);
  const [institutionDrafts, setInstitutionDrafts] = useState({});
  const [savingInstitutionId, setSavingInstitutionId] = useState(null);
  const [admissions, setAdmissions] = useState([]);
  const [admissionsHistory, setAdmissionsHistory] = useState([]);
  const [syncingAdmissions, setSyncingAdmissions] = useState(false);
  const [filter, setFilter] = useState('ALL');
  const [selectedRequest, setSelectedRequest] = useState(null);
  const [showDetailModal, setShowDetailModal] = useState(false);
  const [pendingDelete, setPendingDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [adminNotes, setAdminNotes] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  usePageMeta('Admin dashboard | FuturePath Applications', 'FuturePath staff dashboard.', { noindex: true });

  useEffect(() => {
    if (!hasValidSession('ADMIN')) {
      navigate('/login');
      return;
    }
    setUser(getStoredUser());
    fetchRequests();
    fetchAllStudentDocuments();
    fetchStudents();
    fetchInstitutions();
    fetchAdmissions();
  }, [navigate]);

  const fetchRequests = async () => {
    try {
      const response = await applicationRequestAPI.getAll();
      setRequests(response.data);
    } catch (error) {
      setError(error.response?.data?.message || 'Could not load student requests.');
    }
  };

  const fetchAllStudentDocuments = async () => {
    try {
      const response = await studentDocumentAPI.getAll();
      setAllStudentDocuments(response.data);
    } catch (error) {
      setError(error.response?.data?.message || 'Could not load student documents.');
    }
  };

  const fetchStudents = async () => {
    try {
      const response = await adminStudentAPI.getAll();
      setStudents(response.data);
    } catch (error) {
      setError(error.response?.data?.message || 'Could not load students.');
    }
  };

  const fetchInstitutions = async () => {
    try {
      const response = await institutionAPI.getAll();
      const list = response.data || [];
      setInstitutions(list);
      setInstitutionDrafts(Object.fromEntries(list.map((institution) => [institution.id, {
        applicationOpeningDate: institution.applicationOpeningDate || '',
        applicationClosingDate: institution.applicationClosingDate || '',
        applicationClosingTime: institution.applicationClosingTime ? institution.applicationClosingTime.slice(0, 5) : '',
        applicationUrl: institution.applicationUrl || '',
        academicYear: institution.academicYear ? String(institution.academicYear) : '',
      }])));
    } catch (error) {
      setError(error.response?.data?.message || 'Could not load institutions.');
    }
  };

  const fetchAdmissions = async () => {
    try {
      const [opportunitiesResponse, historyResponse] = await Promise.all([
        adminAdmissionsAPI.getOpportunities(),
        adminAdmissionsAPI.getHistory(),
      ]);
      setAdmissions(opportunitiesResponse.data || []);
      setAdmissionsHistory(historyResponse.data || []);
    } catch (admissionsError) {
      setError(admissionsError.response?.data?.message || 'Could not load admissions discovery data.');
    }
  };

  const handleSyncAdmissions = async () => {
    setSyncingAdmissions(true);
    setError('');
    setNotice('');
    try {
      const { data } = await adminAdmissionsAPI.sync();
      setNotice(`Discovery check complete: ${data.checked} checked, ${data.updated} updated, ${data.failed} failed.`);
      fetchAdmissions();
    } catch (syncError) {
      setError(syncError.response?.data?.message || 'Could not run the admissions discovery check.');
    } finally {
      setSyncingAdmissions(false);
    }
  };

  const updateInstitutionDraft = (id, field, value) => {
    setInstitutionDrafts((current) => ({
      ...current,
      [id]: { ...current[id], [field]: value },
    }));
  };

  const handleSaveInstitution = async (institution) => {
    const draft = institutionDrafts[institution.id] || {};
    setSavingInstitutionId(institution.id);
    setError('');
    setNotice('');
    try {
      await institutionAPI.update(institution.id, {
        ...institution,
        applicationOpeningDate: draft.applicationOpeningDate || null,
        applicationClosingDate: draft.applicationClosingDate || null,
        applicationClosingTime: draft.applicationClosingTime || null,
        applicationUrl: draft.applicationUrl?.trim() || null,
        academicYear: draft.academicYear ? Number(draft.academicYear) : null,
      });
      setNotice(`${institution.name} application dates saved.`);
      fetchInstitutions();
    } catch (saveError) {
      setError(saveError.response?.data?.message || 'Could not save institution application dates.');
    } finally {
      setSavingInstitutionId(null);
    }
  };

  const handleDeleteStudent = async () => {
    if (!pendingDelete) return;
    setDeleting(true);
    try {
      await adminStudentAPI.delete(pendingDelete.id);
      setStudents((current) => current.filter((student) => student.id !== pendingDelete.id));
      setNotice('Student removed.');
      setPendingDelete(null);
      fetchRequests();
    } catch (error) {
      setError(error.response?.data?.message || 'Could not remove this student.');
    } finally {
      setDeleting(false);
    }
  };

  const handleStatusChange = async (requestId, newStatus) => {
    if (newStatus === 'DOCUMENTS_REQUIRED' && !adminNotes.trim()) {
      setError('List the documents needed in the student update before requesting documents.');
      return;
    }
    try {
      await applicationRequestAPI.updateStatus(requestId, newStatus, adminNotes || undefined);
      fetchRequests();
      setAdminNotes('');
      setNotice('Request status and student update saved.');
      setShowDetailModal(false);
    } catch (error) {
      setError(error.response?.data?.message || 'Could not update the request status.');
    }
  };

  const handleAssignToMe = async (requestId) => {
    try {
      await applicationRequestAPI.assignAdmin(requestId, user.name);
      fetchRequests();
      setNotice('Request assigned to you.');
    } catch (error) {
      setError(error.response?.data?.message || 'Could not assign this request.');
    }
  };

  const handlePaymentToggle = async (requestId, currentStatus) => {
    try {
      await applicationRequestAPI.updatePayment(requestId, !currentStatus);
      fetchRequests();
      setNotice('Payment status updated.');
    } catch (error) {
      setError(error.response?.data?.message || 'Could not update payment status.');
    }
  };

  const handleDocumentToggle = async (requestId, currentStatus) => {
    try {
      await applicationRequestAPI.updateDocuments(requestId, !currentStatus);
      fetchRequests();
      setNotice('Document review status updated.');
    } catch (error) {
      setError(error.response?.data?.message || 'Could not update document status.');
    }
  };

  const handleSendStudentUpdate = () => {
    if (!adminNotes.trim()) {
      setError('Enter the message or information you need from the student.');
      return;
    }
    applicationRequestAPI.sendStudentUpdate(selectedRequest.id, adminNotes)
      .then(() => {
        fetchRequests();
        setAdminNotes('');
        setNotice('Your message or request was sent to the student.');
        setShowDetailModal(false);
      })
      .catch((requestError) => {
        setError(requestError.response?.data?.message || 'Could not send this message to the student.');
      });
  };

  const handleOpenRequest = async (request) => {
    setSelectedRequest(request);
    setStudentDocuments([]);
    setAdminNotes(request.adminNotes || '');
    setError('');
    setNotice('');
    setShowDetailModal(true);
    try {
      const response = await studentDocumentAPI.getByStudentId(request.studentId);
      setStudentDocuments(response.data);
    } catch (requestError) {
      setError(requestError.response?.data?.message || 'Could not load this student’s documents.');
    }
  };

  const handleDocumentDownload = async (documentRecord) => {
    try {
      const response = await studentDocumentAPI.download(documentRecord.id);
      saveBlobAsFile(response.data, documentRecord.originalFilename);
    } catch (downloadError) {
      setError(downloadError.response?.data?.message || 'Could not download this document.');
    }
  };

  const handleLogout = async () => {
    try {
      await authAPI.logout();
    } catch {
      // The local session must still be cleared so a shared device is left signed out.
    } finally {
      clearSession();
      navigate('/login');
    }
  };

  const filteredRequests = requests.filter((req) => {
    if (filter === 'ALL') return true;
    if (filter === 'MY_REQUESTS') return req.adminAssigned === user.name;
    if (filter === 'PENDING_PAYMENT') return !req.paymentReceived;
    return req.status === filter;
  });

  const stats = {
    total: requests.length,
    pending: requests.filter(r => r.status === 'PENDING').length,
    inProgress: requests.filter(r => r.status === 'IN_PROGRESS').length,
    pendingPayment: requests.filter(r => !r.paymentReceived).length,
  };

  const getStatusColor = (status) => {
    const colors = {
      PENDING: 'badge badge-pending',
      DOCUMENTS_REQUIRED: 'badge bg-orange-900 text-orange-200',
      PAYMENT_PENDING: 'badge bg-yellow-900 text-yellow-200',
      IN_PROGRESS: 'badge bg-blue-900 text-blue-200',
      SUBMITTED: 'badge bg-purple-900 text-purple-200',
      COMPLETED: 'badge badge-completed',
      REJECTED: 'badge badge-cancelled',
      CANCELLED: 'badge badge-cancelled',
    };
    return colors[status] || 'badge';
  };

  if (!user) {
    return (
      <div id="main-content" role="status" className="flex min-h-screen items-center justify-center text-gray-400">
        Loading admin dashboard…
      </div>
    );
  }

  return (
    <div id="main-content" className="min-h-screen bg-dark-bg">
      {/* Header */}
      <div className="bg-dark-card border-b border-gray-800">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-4">
          <div className="flex justify-between items-center">
            <div>
              <h1 className="text-2xl font-bold">Admin Dashboard</h1>
              <p className="text-gray-400">Welcome, {user.name}</p>
            </div>
            <button
              onClick={handleLogout}
              className="flex items-center space-x-2 text-gray-400 hover:text-white"
            >
              <LogOut size={20} />
              <span>Logout</span>
            </button>
          </div>
        </div>
      </div>

      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {error && <div role="alert" className="mb-5 rounded-lg border border-red-500/40 bg-red-950/50 px-4 py-3 text-sm text-red-200">{error}</div>}
        {notice && <div role="status" className="mb-5 rounded-lg border border-green-500/40 bg-green-950/40 px-4 py-3 text-sm text-green-200">{notice}</div>}

        {/* Stats */}
        <div className="grid md:grid-cols-4 gap-4 mb-8">
          <div className="card">
            <p className="text-gray-400 text-sm">Total Requests</p>
            <p className="text-3xl font-bold text-primary-blue">{stats.total}</p>
          </div>
          <div className="card">
            <p className="text-gray-400 text-sm">Pending Review</p>
            <p className="text-3xl font-bold text-yellow-500">{stats.pending}</p>
          </div>
          <div className="card">
            <p className="text-gray-400 text-sm">In Progress</p>
            <p className="text-3xl font-bold text-blue-500">{stats.inProgress}</p>
          </div>
          <div className="card">
            <p className="text-gray-400 text-sm">Pending Payment</p>
            <p className="text-3xl font-bold text-orange-500">{stats.pendingPayment}</p>
          </div>
        </div>

        <section className="card mb-8">
          <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="text-xl font-semibold">Student documents</h2>
              <p className="mt-1 text-sm text-gray-400">Profile uploads available for the FuturePath team to review.</p>
            </div>
            <span className="rounded-full bg-primary-blue/10 px-3 py-1 text-xs text-blue-200">
              {allStudentDocuments.length} uploaded
            </span>
          </div>
          {allStudentDocuments.length === 0 ? (
            <p className="rounded-lg bg-dark-accent p-4 text-sm text-gray-400">No student documents have been uploaded yet.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[640px] text-left text-sm">
                <thead>
                  <tr className="border-b border-gray-700 text-xs uppercase text-gray-500">
                    <th className="px-3 py-2">Student</th>
                    <th className="px-3 py-2">Document</th>
                    <th className="px-3 py-2">Type</th>
                    <th className="px-3 py-2">Uploaded</th>
                    <th className="px-3 py-2">File</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-800">
                  {allStudentDocuments.map((documentRecord) => (
                    <tr key={documentRecord.id} className="text-gray-200">
                      <td className="px-3 py-3">
                        <p className="font-medium">{documentRecord.studentName}</p>
                        <p className="text-xs text-gray-500">{documentRecord.studentEmail}</p>
                      </td>
                      <td className="max-w-56 break-all px-3 py-3">{documentRecord.originalFilename}</td>
                      <td className="px-3 py-3 text-xs">{documentRecord.category.replaceAll('_', ' ').toLowerCase()}</td>
                      <td className="whitespace-nowrap px-3 py-3 text-xs text-gray-400">
                        {new Date(documentRecord.uploadedAt).toLocaleDateString()}
                      </td>
                      <td className="px-3 py-3">
                        <button
                          type="button"
                          onClick={() => handleDocumentDownload(documentRecord)}
                          className="inline-flex items-center gap-1 text-xs text-blue-300 hover:text-white"
                        >
                          <Download size={14} aria-hidden="true" /> Download
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <section className="card mb-8">
          <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="text-xl font-semibold">Students</h2>
              <p className="mt-1 text-sm text-gray-400">Student accounts registered in FuturePath.</p>
            </div>
            <span className="rounded-full bg-primary-blue/10 px-3 py-1 text-xs text-blue-200">
              {students.length} registered
            </span>
          </div>
          {students.length === 0 ? (
            <p className="rounded-lg bg-dark-accent p-4 text-sm text-gray-400">No students have registered yet.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[640px] text-left text-sm">
                <thead>
                  <tr className="border-b border-gray-700 text-xs uppercase text-gray-500">
                    <th className="px-3 py-2">Name</th>
                    <th className="px-3 py-2">Email</th>
                    <th className="px-3 py-2">Phone</th>
                    <th className="px-3 py-2">ID / passport</th>
                    <th className="px-3 py-2">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-800">
                  {students.map((student) => (
                    <tr key={student.id} className="text-gray-200">
                      <td className="px-3 py-3">{student.firstName} {student.lastName}</td>
                      <td className="px-3 py-3">{student.email}</td>
                      <td className="px-3 py-3">{student.phoneNumber}</td>
                      <td className="px-3 py-3">{student.idNumber}</td>
                      <td className="px-3 py-3">
                        <button
                          type="button"
                          onClick={() => setPendingDelete(student)}
                          className="text-red-300 hover:text-red-200 text-xs"
                        >
                          Remove
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>

        <section className="card mb-8">
          <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="text-xl font-semibold">Automated application discovery</h2>
              <p className="mt-1 text-sm text-gray-400">
                The backend checks official university pages on a schedule. Dates are only marked verified when an
                official source states them. Uncertain results never replace verified dates.
              </p>
            </div>
            <button
              type="button"
              onClick={handleSyncAdmissions}
              disabled={syncingAdmissions}
              className="btn-primary text-xs disabled:opacity-60"
            >
              {syncingAdmissions ? 'Checking…' : 'Run discovery check now'}
            </button>
          </div>
          <div className="mb-6 overflow-x-auto">
            <table className="w-full min-w-[900px] text-left text-sm">
              <thead>
                <tr className="border-b border-gray-700 text-xs uppercase text-gray-500">
                  <th className="px-3 py-2">University</th>
                  <th className="px-3 py-2">Status</th>
                  <th className="px-3 py-2">Opening</th>
                  <th className="px-3 py-2">Closing</th>
                  <th className="px-3 py-2">Dates verified</th>
                  <th className="px-3 py-2">Source</th>
                  <th className="px-3 py-2">Last checked</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-800">
                {admissions.map((item) => (
                  <tr key={item.id} className="align-top text-gray-200">
                    <td className="px-3 py-3 font-medium">{item.name}</td>
                    <td className="px-3 py-3">{item.status}</td>
                    <td className="px-3 py-3">{item.applicationOpeningDate || '—'}</td>
                    <td className="px-3 py-3">{item.applicationClosingDate || '—'}</td>
                    <td className="px-3 py-3">
                      {item.applicationDatesVerified && (item.applicationOpeningDate || item.applicationClosingDate) ? 'Verified' : 'Unverified'}
                      {item.sourceStatus && (
                        <span className="block text-xs text-gray-500">{item.sourceStatus}</span>
                      )}
                    </td>
                    <td className="px-3 py-3 text-xs break-all">
                      {item.applicationDatesSourceUrl ? (
                        <a href={item.applicationDatesSourceUrl} target="_blank" rel="noreferrer" className="text-blue-300 underline">
                          {item.applicationDatesSourceUrl}
                        </a>
                      ) : '—'}
                    </td>
                    <td className="px-3 py-3 text-xs">
                      {item.applicationDatesVerifiedAt ? new Date(item.applicationDatesVerifiedAt).toLocaleString() : '—'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <h3 className="mb-2 text-sm font-semibold text-gray-200">Recent discovery history and failures</h3>
          {admissionsHistory.length === 0 ? (
            <p className="rounded-lg bg-dark-accent p-4 text-sm text-gray-400">No discovery checks have run yet.</p>
          ) : (
            <ul className="space-y-2 text-xs text-gray-300">
              {admissionsHistory.slice(0, 12).map((entry) => (
                <li key={entry.id} className="rounded-lg bg-dark-accent p-3">
                  <span className="font-medium text-white">{entry.institutionName}</span>
                  {' · '}{entry.discoveryStatus}{entry.applied ? ' · applied' : ''}
                  {' · '}{new Date(entry.checkedAt).toLocaleString()}
                  <span className="block text-gray-400">{entry.message}</span>
                  <span className="block break-all text-gray-500">{entry.sourceUrl}</span>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section className="card mb-8">
          <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
            <div>
              <h2 className="text-xl font-semibold">University application dates</h2>
                            <p className="mt-1 text-sm text-gray-400">
                Dates are discovered automatically from official sources. Use this table only to correct or override a
                date. The rankings only show applications that are open in South African time with verified dates and a
                valid link. Leave dates empty if they are not confirmed; missing dates are never shown as open.
              </p>
            </div>
            <span className="rounded-full bg-primary-blue/10 px-3 py-1 text-xs text-blue-200">
              {institutions.filter((institution) => institution.type === 'UNIVERSITY').length} universities
            </span>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full min-w-[980px] text-left text-sm">
              <thead>
                <tr className="border-b border-gray-700 text-xs uppercase text-gray-500">
                  <th className="px-3 py-2">University</th>
                  <th className="px-3 py-2">Opens</th>
                  <th className="px-3 py-2">Closes</th>
                  <th className="px-3 py-2">Closing time (optional)</th>
                  <th className="px-3 py-2">Year</th>
                  <th className="px-3 py-2">Application URL</th>
                  <th className="px-3 py-2">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-800">
                {institutions.filter((institution) => institution.type === 'UNIVERSITY').map((institution) => {
                  const draft = institutionDrafts[institution.id] || {};
                  return (
                    <tr key={institution.id} className="text-gray-200 align-top">
                      <td className="px-3 py-3 font-medium">{institution.name}</td>
                      <td className="px-3 py-3">
                        <input type="date" aria-label={`${institution.name} opening date`} value={draft.applicationOpeningDate || ''} onChange={(event) => updateInstitutionDraft(institution.id, 'applicationOpeningDate', event.target.value)} className="input-field text-xs" />
                      </td>
                      <td className="px-3 py-3">
                        <input type="date" aria-label={`${institution.name} closing date`} value={draft.applicationClosingDate || ''} onChange={(event) => updateInstitutionDraft(institution.id, 'applicationClosingDate', event.target.value)} className="input-field text-xs" />
                      </td>
                      <td className="px-3 py-3">
                        <input type="time" aria-label={`${institution.name} closing time`} value={draft.applicationClosingTime || ''} onChange={(event) => updateInstitutionDraft(institution.id, 'applicationClosingTime', event.target.value)} className="input-field text-xs" />
                      </td>
                      <td className="px-3 py-3">
                        <input type="number" min="2020" max="2100" aria-label={`${institution.name} academic year`} value={draft.academicYear || ''} onChange={(event) => updateInstitutionDraft(institution.id, 'academicYear', event.target.value)} className="input-field w-24 text-xs" />
                      </td>
                      <td className="px-3 py-3">
                        <input type="url" aria-label={`${institution.name} application URL`} value={draft.applicationUrl || ''} onChange={(event) => updateInstitutionDraft(institution.id, 'applicationUrl', event.target.value)} className="input-field text-xs" placeholder="https://" />
                      </td>
                      <td className="px-3 py-3">
                        <button
                          type="button"
                          onClick={() => handleSaveInstitution(institution)}
                          disabled={savingInstitutionId === institution.id}
                          className="btn-primary text-xs disabled:opacity-60"
                        >
                          {savingInstitutionId === institution.id ? 'Saving…' : 'Save'}
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </section>

        {/* Filters */}
        <div className="flex flex-wrap gap-2 mb-6">
          <button
            onClick={() => setFilter('ALL')}
            className={`px-4 py-2 rounded-lg transition-colors ${
              filter === 'ALL'
                ? 'bg-primary-blue text-white'
                : 'bg-dark-accent text-gray-300 hover:bg-dark-accent/80'
            }`}
          >
            All Requests
          </button>
          <button
            onClick={() => setFilter('PENDING')}
            className={`px-4 py-2 rounded-lg transition-colors ${
              filter === 'PENDING'
                ? 'bg-primary-blue text-white'
                : 'bg-dark-accent text-gray-300 hover:bg-dark-accent/80'
            }`}
          >
            Pending
          </button>
          <button
            onClick={() => setFilter('IN_PROGRESS')}
            className={`px-4 py-2 rounded-lg transition-colors ${
              filter === 'IN_PROGRESS'
                ? 'bg-primary-blue text-white'
                : 'bg-dark-accent text-gray-300 hover:bg-dark-accent/80'
            }`}
          >
            In Progress
          </button>
          <button
            onClick={() => setFilter('PENDING_PAYMENT')}
            className={`px-4 py-2 rounded-lg transition-colors ${
              filter === 'PENDING_PAYMENT'
                ? 'bg-primary-blue text-white'
                : 'bg-dark-accent text-gray-300 hover:bg-dark-accent/80'
            }`}
          >
            Pending Payment
          </button>
          <button
            onClick={() => setFilter('MY_REQUESTS')}
            className={`px-4 py-2 rounded-lg transition-colors ${
              filter === 'MY_REQUESTS'
                ? 'bg-primary-blue text-white'
                : 'bg-dark-accent text-gray-300 hover:bg-dark-accent/80'
            }`}
          >
            My Requests
          </button>
        </div>

        {/* Requests Table */}
        <div className="card overflow-x-auto">
          <table className="w-full">
            <thead>
              <tr className="border-b border-gray-700">
                <th className="text-left p-4">Ref</th>
                <th className="text-left p-4">Student</th>
                <th className="text-left p-4">Service</th>
                <th className="text-left p-4">Status</th>
                <th className="text-left p-4">Payment</th>
                <th className="text-left p-4">Docs</th>
                <th className="text-left p-4">Assigned</th>
                <th className="text-left p-4">Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredRequests.map((request) => (
                <tr key={request.id} className="border-b border-gray-800 hover:bg-dark-accent">
                  <td className="p-4 text-sm">{request.referenceNumber}</td>
                  <td className="p-4">
                    <p className="font-medium">{request.studentName}</p>
                    <p className="text-xs text-gray-400">{request.studentEmail}</p>
                  </td>
                  <td className="p-4">
                    <p className="font-medium">{request.institutionName || 'NSFAS guidance'}</p>
                    <p className="text-xs text-primary-blue">{request.serviceType?.replaceAll('_', ' ')}</p>
                    <p className="text-xs text-gray-400">{request.courseChoice1}</p>
                    {request.institutionPreferences?.length > 0 && (
                      <p className="mt-1 text-xs text-gray-500">Targets: {request.institutionPreferences.join(', ')}</p>
                    )}
                  </td>
                  <td className="p-4">
                    <span className={getStatusColor(request.status)}>
                      {request.status.replace('_', ' ')}
                    </span>
                  </td>
                  <td className="p-4">
                    <button
                      onClick={() => handlePaymentToggle(request.id, request.paymentReceived)}
                      className={`text-sm px-3 py-1 rounded-full ${
                        request.paymentReceived
                          ? 'bg-green-900 text-green-200'
                          : 'bg-gray-700 text-gray-300 hover:bg-gray-600'
                      }`}
                    >
                      {request.paymentReceived ? '✓ Paid' : '⏳ Pending'}
                    </button>
                  </td>
                  <td className="p-4">
                    <button
                      onClick={() => handleDocumentToggle(request.id, request.documentsUploaded)}
                      className={`text-sm px-3 py-1 rounded-full ${
                        request.documentsUploaded
                          ? 'bg-green-900 text-green-200'
                          : 'bg-gray-700 text-gray-300 hover:bg-gray-600'
                      }`}
                    >
                      {request.documentsUploaded ? '✓ Done' : '⏳ Pending'}
                    </button>
                  </td>
                  <td className="p-4 text-sm">
                    {request.adminAssigned ? (
                      <span className="text-primary-blue">{request.adminAssigned}</span>
                    ) : (
                      <button
                        onClick={() => handleAssignToMe(request.id)}
                        className="text-gray-400 hover:text-white text-xs"
                      >
                        Assign to me
                      </button>
                    )}
                  </td>
                  <td className="p-4">
                    <button
                      onClick={() => handleOpenRequest(request)}
                      className="text-primary-blue hover:text-blue-400"
                    >
                      <Eye size={20} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>

          {filteredRequests.length === 0 && (
            <div className="text-center py-12">
              <FileText className="mx-auto text-gray-600 mb-4" size={48} />
              <p className="text-gray-400">No requests found</p>
            </div>
          )}
        </div>

      {/* Detail Modal */}
      {showDetailModal && selectedRequest && (
        <div className="fixed inset-0 bg-black bg-opacity-50 flex items-center justify-center z-50 p-4">
          <div className="bg-dark-card rounded-lg max-w-3xl w-full max-h-[90vh] overflow-y-auto p-6">
            <div className="flex justify-between items-start mb-6">
              <div>
                <h2 className="text-2xl font-bold">{selectedRequest.institutionName || 'NSFAS guidance'}</h2>
                <p className="text-gray-400">Ref: {selectedRequest.referenceNumber}</p>
                <p className="mt-1 text-sm text-primary-blue">
                  {selectedRequest.serviceType?.replaceAll('_', ' ')} · Assistance fee R{selectedRequest.assistanceFee}
                </p>
              </div>
              <button
                onClick={() => setShowDetailModal(false)}
                className="text-gray-400 hover:text-white text-2xl"
              >
                ×
              </button>
            </div>

            <div className="space-y-6">
              {/* Student Info */}
              <div>
                <h3 className="font-semibold mb-3">Student Information</h3>
                <div className="bg-dark-accent p-4 rounded-lg">
                  <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-2">
                    <DetailField label="Name" value={selectedRequest.studentName} />
                    <DetailField label="Email" value={selectedRequest.studentEmail} />
                    <DetailField label="Phone" value={selectedRequest.studentPhoneNumber} />
                    <DetailField label={selectedRequest.identityDocumentType === 'PASSPORT' ? 'Passport' : 'ID / birth certificate'} value={selectedRequest.studentIdNumber} />
                    <DetailField label="School / study stage" value={[selectedRequest.schoolName, selectedRequest.gradeLevel].filter(Boolean).join(' · ')} />
                    <DetailField label="Province" value={selectedRequest.province} />
                    <DetailField label="Residential address" value={selectedRequest.residentialAddress} />
                    <DetailField label="Parent / guardian" value={[selectedRequest.guardianName, selectedRequest.guardianPhone].filter(Boolean).join(' · ')} />
                  </dl>
                </div>
              </div>

              <div>
                <h3 className="font-semibold mb-3">Documents in student profile</h3>
                <div className="bg-dark-accent p-4 rounded-lg">
                  {studentDocuments.length === 0 ? (
                    <p className="text-sm text-gray-400">No documents uploaded yet.</p>
                  ) : (
                    <ul className="space-y-2">
                      {studentDocuments.map((documentRecord) => (
                        <li key={documentRecord.id} className="flex items-center justify-between gap-3 rounded-lg bg-dark-bg/60 p-3">
                          <div className="min-w-0">
                            <p className="break-all text-sm font-medium text-gray-100">{documentRecord.originalFilename}</p>
                            <p className="mt-1 text-xs text-gray-400">
                              {documentRecord.category.replaceAll('_', ' ')} · {Math.ceil(documentRecord.sizeBytes / 1024)} KB
                            </p>
                          </div>
                          <button
                            type="button"
                            onClick={() => handleDocumentDownload(documentRecord)}
                            className="inline-flex shrink-0 items-center gap-1 rounded-md px-2 py-1 text-xs text-blue-300 hover:bg-dark-accent hover:text-white"
                          >
                            <Download size={14} aria-hidden="true" /> Download
                          </button>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              </div>

              {/* Course Choices */}
              {(selectedRequest.courseChoice1 || selectedRequest.courseChoice2 || selectedRequest.courseChoice3) && <div>
                <h3 className="font-semibold mb-3">Course Choices</h3>
                <div className="bg-dark-accent p-4 rounded-lg space-y-2">
                  {selectedRequest.courseChoice1 && <p>1. {selectedRequest.courseChoice1}</p>}
                  {selectedRequest.courseChoice2 && <p>2. {selectedRequest.courseChoice2}</p>}
                  {selectedRequest.courseChoice3 && <p>3. {selectedRequest.courseChoice3}</p>}
                </div>
              </div>}

              {(selectedRequest.institutionPreferences?.length > 0
                || selectedRequest.coursePreferences?.length > 0
                || selectedRequest.bursaryPreferences?.length > 0
                || selectedRequest.subjectMarks?.length > 0
                || selectedRequest.otherBursaries) && (
                <div>
                  <h3 className="font-semibold mb-3">Application preferences</h3>
                  <div className="bg-dark-accent p-4 rounded-lg space-y-3 text-sm">
                    {selectedRequest.institutionPreferences?.length > 0 && (
                      <PreferenceDetail label="Universities / colleges" values={selectedRequest.institutionPreferences} />
                    )}
                    {selectedRequest.coursePreferences?.length > 0 && (
                      <PreferenceDetail label="Catalog courses" values={selectedRequest.coursePreferences} />
                    )}
                    {(selectedRequest.bursaryPreferences?.length > 0 || selectedRequest.otherBursaries) && (
                      <PreferenceDetail
                        label="Other bursaries (excluding NSFAS)"
                        values={[...(selectedRequest.bursaryPreferences || []), selectedRequest.otherBursaries].filter(Boolean)}
                      />
                    )}
                    {selectedRequest.subjectMarks?.length > 0 && (
                      <PreferenceDetail
                        label="Subject marks supplied"
                        values={selectedRequest.subjectMarks.map((subject) => `${subject.subjectName}: ${subject.mark}%${subject.lifeOrientation ? ' (LO)' : ''}`)}
                      />
                    )}
                  </div>
                </div>
              )}

              {/* Student Notes */}
              {selectedRequest.studentNotes && (
                <div>
                  <h3 className="font-semibold mb-3">Student Notes</h3>
                  <div className="bg-dark-accent p-4 rounded-lg">
                    <p>{selectedRequest.studentNotes}</p>
                  </div>
                </div>
              )}

              {/* Admin Notes */}
              <div>
                <h3 className="font-semibold mb-3">Message or request for student</h3>
                <textarea
                  value={adminNotes}
                  onChange={(e) => setAdminNotes(e.target.value)}
                  className="input-field"
                  rows="3"
                  maxLength={2000}
                  placeholder="Request a document, ask for more information, or send another update."
                />
              </div>

              <button
                type="button"
                onClick={handleSendStudentUpdate}
                disabled={!adminNotes.trim()}
                className="btn-primary w-full text-sm disabled:cursor-not-allowed disabled:opacity-50"
              >
                Send update / request
              </button>

              {/* Update Status */}
              <div>
                <h3 className="font-semibold mb-3">Update Status</h3>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    onClick={() => handleStatusChange(selectedRequest.id, 'DOCUMENTS_REQUIRED')}
                    disabled={!adminNotes.trim()}
                    className="btn-secondary text-sm"
                  >
                    Request Documents
                  </button>
                  <button
                    onClick={() => handleStatusChange(selectedRequest.id, 'PAYMENT_PENDING')}
                    className="btn-secondary text-sm"
                  >
                    Request Payment
                  </button>
                  <button
                    onClick={() => handleStatusChange(selectedRequest.id, 'IN_PROGRESS')}
                    className="btn-secondary text-sm"
                  >
                    Mark In Progress
                  </button>
                  <button
                    onClick={() => handleStatusChange(selectedRequest.id, 'SUBMITTED')}
                    className="btn-secondary text-sm"
                  >
                    Mark Submitted
                  </button>
                  <button
                    onClick={() => handleStatusChange(selectedRequest.id, 'COMPLETED')}
                    className="bg-green-600 hover:bg-green-700 text-white px-4 py-2 rounded-lg text-sm"
                  >
                    Mark Completed
                  </button>
                  <button
                    onClick={() => handleStatusChange(selectedRequest.id, 'REJECTED')}
                    className="bg-red-600 hover:bg-red-700 text-white px-4 py-2 rounded-lg text-sm"
                  >
                    Mark Rejected
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      )}
      </div>
      <ConfirmDialog
        open={Boolean(pendingDelete)}
        title="Remove this student?"
        description={pendingDelete
          ? `This permanently removes ${pendingDelete.firstName} ${pendingDelete.lastName}, their requests and their documents. This cannot be undone.`
          : ''}
        confirmLabel="Remove student"
        busy={deleting}
        onConfirm={handleDeleteStudent}
        onCancel={() => { if (!deleting) setPendingDelete(null); }}
      />
    </div>
  );
};

const DetailField = ({ label, value }) => (
  <div>
    <dt className="text-xs text-gray-400">{label}</dt>
    <dd className="mt-0.5 break-words text-sm text-gray-100">{value || 'Not provided'}</dd>
  </div>
);

const PreferenceDetail = ({ label, values }) => (
  <div>
    <p className="text-xs text-gray-400">{label}</p>
    <p className="mt-1 text-gray-100">{values.join(' · ')}</p>
  </div>
);

export default AdminDashboard;
