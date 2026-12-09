import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { FileText, LogOut, Eye } from 'lucide-react';
import { applicationRequestAPI } from '../services/api';

const AdminDashboard = () => {
  const navigate = useNavigate();
  const [user, setUser] = useState(null);
  const [requests, setRequests] = useState([]);
  const [filter, setFilter] = useState('ALL');
  const [selectedRequest, setSelectedRequest] = useState(null);
  const [showDetailModal, setShowDetailModal] = useState(false);
  const [adminNotes, setAdminNotes] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  useEffect(() => {
    const userData = JSON.parse(localStorage.getItem('user'));
    if (!userData || userData.role !== 'ADMIN') {
      navigate('/login');
      return;
    }
    setUser(userData);
    fetchRequests();
  }, [navigate]);

  const fetchRequests = async () => {
    try {
      const response = await applicationRequestAPI.getAll();
      setRequests(response.data);
    } catch (error) {
      setError(error.response?.data?.message || 'Could not load student requests.');
    }
  };

  const handleStatusChange = async (requestId, newStatus) => {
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

  const handleLogout = () => {
    localStorage.removeItem('user');
    navigate('/login');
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

  if (!user) return null;

  return (
    <div className="min-h-screen bg-dark-bg">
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
                      onClick={() => {
                        setSelectedRequest(request);
                        setAdminNotes(request.adminNotes || '');
                        setError('');
                        setNotice('');
                        setShowDetailModal(true);
                      }}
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

              {/* Course Choices */}
              {(selectedRequest.courseChoice1 || selectedRequest.courseChoice2 || selectedRequest.courseChoice3) && <div>
                <h3 className="font-semibold mb-3">Course Choices</h3>
                <div className="bg-dark-accent p-4 rounded-lg space-y-2">
                  {selectedRequest.courseChoice1 && <p>1. {selectedRequest.courseChoice1}</p>}
                  {selectedRequest.courseChoice2 && <p>2. {selectedRequest.courseChoice2}</p>}
                  {selectedRequest.courseChoice3 && <p>3. {selectedRequest.courseChoice3}</p>}
                </div>
              </div>}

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
                <h3 className="font-semibold mb-3">Admin Notes</h3>
                <textarea
                  value={adminNotes}
                  onChange={(e) => setAdminNotes(e.target.value)}
                  className="input-field"
                  rows="3"
                  placeholder="Add notes for the student..."
                />
              </div>

              {/* Update Status */}
              <div>
                <h3 className="font-semibold mb-3">Update Status</h3>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    onClick={() => handleStatusChange(selectedRequest.id, 'DOCUMENTS_REQUIRED')}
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
  );
};

const DetailField = ({ label, value }) => (
  <div>
    <dt className="text-xs text-gray-400">{label}</dt>
    <dd className="mt-0.5 break-words text-sm text-gray-100">{value || 'Not provided'}</dd>
  </div>
);

export default AdminDashboard;
