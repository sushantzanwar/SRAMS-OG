import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../../context/AuthContext.jsx';
import { useRouter } from '../../router.jsx';
import DashboardSidebar from '../../components/admin/dashboard/DashboardSidebar.jsx';
import DashboardHeader from '../../components/admin/dashboard/DashboardHeader.jsx';
import { AdminUiIcon } from '../../components/Icons.jsx';
import {
  getAdminComplaintDetail,
  listAdminComplaints
} from '../../services/adminCitizenService.js';
import '../../styles/adminDashboard.css';

const COMPLAINT_STATUSES = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'ASSIGNED',
  'IN_PROGRESS',
  'RESOLVED',
  'REJECTED'
];

function formatIsoDate(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return new Intl.DateTimeFormat('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric'
  }).format(d);
}

export default function AdminComplaints() {
  const { user, logout } = useAuth();
  const { navigate } = useRouter();

  const [isSidebarCollapsed, setIsSidebarCollapsed] = useState(false);
  const [isMobileSidebarOpen, setIsMobileSidebarOpen] = useState(false);
  const [isSigningOut, setIsSigningOut] = useState(false);

  const [complaints, setComplaints] = useState([]);
  const [totalCount, setTotalCount] = useState(0);
  const [page, setPage] = useState(1);
  const [totalPages, setTotalPages] = useState(1);
  const [searchInput, setSearchInput] = useState('');
  const [appliedSearch, setAppliedSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const [selectedDetail, setSelectedDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const loadComplaints = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await listAdminComplaints({
        search: appliedSearch,
        status: statusFilter,
        page,
        pageSize: 20
      });
      setComplaints(data.complaints || []);
      setTotalCount(data.total || 0);
      setTotalPages(data.total_pages || 1);
    } catch (err) {
      if (err?.status === 401 || err?.status === 403) {
        await logout();
        navigate('/admin/login', { replace: true });
        return;
      }
      setLoadError(err?.message || 'Unable to load citizen complaints right now.');
    } finally {
      setLoading(false);
    }
  }, [appliedSearch, statusFilter, page, logout, navigate]);

  useEffect(() => {
    loadComplaints();
  }, [loadComplaints]);

  const handleOpenDetail = async (reportId) => {
    setDetailLoading(true);
    setDetailError('');
    setSelectedDetail(null);
    try {
      const data = await getAdminComplaintDetail(reportId);
      setSelectedDetail(data.complaint || null);
    } catch (err) {
      if (err?.status === 401 || err?.status === 403) {
        await logout();
        navigate('/admin/login', { replace: true });
        return;
      }
      setDetailError(err?.message || 'Unable to load complaint details right now.');
    } finally {
      setDetailLoading(false);
    }
  };

  const handleNavigateModule = (item) => {
    if (item?.path) {
      navigate(item.path);
    } else {
      navigate('/admin/dashboard');
    }
  };

  const handleLogout = async () => {
    if (isSigningOut) return;
    setIsSigningOut(true);
    try {
      await logout();
      navigate('/admin/login', { replace: true });
    } finally {
      setIsSigningOut(false);
    }
  };

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    setPage(1);
    setAppliedSearch(searchInput);
  };

  return (
    <div className={`srams-dashboard-shell ${isSidebarCollapsed ? 'is-sidebar-collapsed' : ''}`}>
      <DashboardSidebar
        user={user}
        activeItemId="complaints"
        isCollapsed={isSidebarCollapsed}
        isMobileOpen={isMobileSidebarOpen}
        onToggleCollapse={() => setIsSidebarCollapsed((p) => !p)}
        onCloseMobile={() => setIsMobileSidebarOpen(false)}
        onNavigateItem={handleNavigateModule}
        onOpenProfile={() => navigate('/admin/portal')}
        onOpenAccountSettings={() => navigate('/admin/portal#portal-account-heading')}
      />

      <div className="srams-dashboard-main">
        <DashboardHeader
          user={user}
          onToggleMobileSidebar={() => setIsMobileSidebarOpen((p) => !p)}
          onOpenProfile={() => navigate('/admin/portal')}
          onOpenAccountSettings={() => navigate('/admin/portal#portal-account-heading')}
          onLogout={handleLogout}
          isSigningOut={isSigningOut}
        />

        <main className="srams-dashboard-content" id="main-content">
          <div className="srams-page-header-row">
            <div>
              <h1 className="srams-page-title">Citizen Complaints</h1>
              <p className="srams-page-subtitle">
                Submitted road issue reports from registered citizens.
              </p>
            </div>
          </div>

          <section className="srams-workspace-card srams-eng-list-card" aria-labelledby="complaints-heading">
            <div className="srams-workspace-header srams-eng-list-header">
              <div className="srams-eng-list-title-group">
                <h2 id="complaints-heading" className="srams-workspace-title">
                  Complaint Records
                </h2>
                {!loading && !loadError && (
                  <span className="srams-eng-count-pill">
                    {totalCount} {totalCount === 1 ? 'Complaint' : 'Complaints'}
                  </span>
                )}
              </div>

              <form
                onSubmit={handleSearchSubmit}
                style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}
              >
                <input
                  type="search"
                  className="form-control form-control-sm"
                  placeholder="Search ID, title, citizen, road..."
                  value={searchInput}
                  onChange={(e) => setSearchInput(e.target.value)}
                  style={{ minWidth: '220px', width: 'auto' }}
                  aria-label="Search complaints"
                />
                <select
                  className="form-select form-select-sm"
                  value={statusFilter}
                  onChange={(e) => {
                    setPage(1);
                    setStatusFilter(e.target.value);
                  }}
                  style={{ width: 'auto' }}
                  aria-label="Filter by complaint status"
                >
                  <option value="">All Statuses</option>
                  {COMPLAINT_STATUSES.map((st) => (
                    <option key={st} value={st}>
                      {st.replace('_', ' ')}
                    </option>
                  ))}
                </select>
                <button type="submit" className="btn btn-teal btn-sm">
                  Search
                </button>
              </form>
            </div>

            {loading ? (
              <div className="srams-eng-state-box" role="status" aria-live="polite">
                <span className="inline-spinner" aria-hidden="true" />
                <span>Loading citizen complaints...</span>
              </div>
            ) : loadError ? (
              <div className="srams-eng-state-box srams-eng-error-state" role="alert">
                <div className="srams-map-empty-icon">
                  <AdminUiIcon name="alert" size={22} />
                </div>
                <p className="srams-map-empty-title">Unable to Load Complaints</p>
                <p className="srams-map-empty-desc">{loadError}</p>
                <button type="button" className="btn btn-outline btn-sm mt-3" onClick={loadComplaints}>
                  Retry
                </button>
              </div>
            ) : complaints.length === 0 ? (
              <div className="srams-eng-empty-state">
                <div className="srams-map-empty-icon">
                  <AdminUiIcon name="complaints" size={22} />
                </div>
                <h3 className="srams-map-empty-title">No Complaints Found</h3>
                <p className="srams-map-empty-desc">
                  No citizen complaints match the current search or status filter.
                </p>
              </div>
            ) : (
              <>
                <div className="table-responsive srams-eng-table-wrap">
                  <table className="srams-eng-table" aria-label="Citizen Complaints">
                    <thead>
                      <tr>
                        <th scope="col">ID</th>
                        <th scope="col">Title / Category</th>
                        <th scope="col">Citizen</th>
                        <th scope="col">Department / District</th>
                        <th scope="col">Status</th>
                        <th scope="col">Created Date</th>
                        <th scope="col">Action</th>
                      </tr>
                    </thead>
                    <tbody>
                      {complaints.map((item) => (
                        <tr
                          key={item.report_id}
                          onClick={() => navigate(`/admin/complaints/${encodeURIComponent(item.report_id)}`)}
                          style={{ cursor: 'pointer' }}
                        >
                          <td>
                            <code>{item.report_id.slice(0, 8)}</code>
                          </td>
                          <td>
                            <div>{item.title || 'Untitled Report'}</div>
                            <div className="text-muted small">{item.category}</div>
                          </td>
                          <td>{item.citizen_name}</td>
                          <td>
                            <div>{item.department_name || '—'}</div>
                            <div className="text-muted small">{item.district_name || '—'}</div>
                          </td>
                          <td>
                            <span
                              className={`srams-asgn-status-pill ${
                                item.complaint_status === 'RESOLVED' ? 'is-completed' : 'is-pending'
                              }`}
                            >
                              {item.complaint_status.replace('_', ' ')}
                            </span>
                          </td>
                          <td>{formatIsoDate(item.submitted_at)}</td>
                          <td>
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              onClick={(e) => {
                                e.stopPropagation();
                                navigate(`/admin/complaints/${encodeURIComponent(item.report_id)}`);
                              }}
                            >
                              View Detail
                            </button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>

                {totalPages > 1 && (
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      alignItems: 'center',
                      padding: '12px 16px'
                    }}
                  >
                    <span className="text-muted small">
                      Page {page} of {totalPages}
                    </span>
                    <div style={{ display: 'flex', gap: '8px' }}>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        disabled={page <= 1}
                        onClick={() => setPage((p) => Math.max(1, p - 1))}
                      >
                        Previous
                      </button>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        disabled={page >= totalPages}
                        onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                      >
                        Next
                      </button>
                    </div>
                  </div>
                )}
              </>
            )}
          </section>

          {(detailLoading || detailError || selectedDetail) && (
            <section
              className="srams-workspace-card mt-4"
              style={{ padding: '20px' }}
              aria-live="polite"
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <h2 className="srams-workspace-title">Complaint Detail</h2>
                <button
                  type="button"
                  className="btn btn-outline btn-sm"
                  onClick={() => {
                    setSelectedDetail(null);
                    setDetailError('');
                  }}
                >
                  Close
                </button>
              </div>
              {detailLoading ? (
                <p className="mt-2">Loading complaint detail...</p>
              ) : detailError ? (
                <p className="text-danger mt-2">{detailError}</p>
              ) : (
                selectedDetail && (
                  <div className="mt-3" style={{ display: 'grid', gap: '8px' }}>
                    <div>
                      <strong>ID:</strong> <code>{selectedDetail.report_id}</code>
                    </div>
                    <div>
                      <strong>Title:</strong> {selectedDetail.title} ({selectedDetail.category})
                    </div>
                    <div>
                      <strong>Road Name:</strong>{' '}
                      {selectedDetail.road_name || 'Unmatched road segment'}{' '}
                      {selectedDetail.road_id ? `(ID: ${selectedDetail.road_id})` : ''}
                    </div>
                    <div>
                      <strong>Road Match Status:</strong> {selectedDetail.matching_status || '—'} |{' '}
                      <strong>District:</strong> {selectedDetail.district_name || '—'} |{' '}
                      <strong>Department:</strong> {selectedDetail.department_name || '—'}
                    </div>
                    <div>
                      <strong>Citizen:</strong> {selectedDetail.citizen_name} (
                      {selectedDetail.citizen_email || '—'}, {selectedDetail.citizen_mobile || '—'})
                    </div>
                    <div>
                      <strong>Status:</strong> {selectedDetail.complaint_status} |{' '}
                      <strong>GPS Coordinates:</strong> {selectedDetail.latitude?.toFixed(5)},{' '}
                      {selectedDetail.longitude?.toFixed(5)}
                    </div>
                    <div>
                      <strong>Description:</strong> {selectedDetail.description}
                    </div>
                    <div>
                      <strong>Attachments:</strong> {selectedDetail.attachments?.length || 0} |{' '}
                      <strong>Comments:</strong> {selectedDetail.comments?.length || 0}
                    </div>
                    <div className="mt-2">
                      <button
                        type="button"
                        className="btn btn-teal btn-sm"
                        onClick={() => {
                          const params = new URLSearchParams();
                          if (selectedDetail.road_id) params.set('road_id', selectedDetail.road_id);
                          if (selectedDetail.road_name) params.set('road_name', selectedDetail.road_name);
                          if (selectedDetail.latitude != null) params.set('lat', String(selectedDetail.latitude));
                          if (selectedDetail.longitude != null) params.set('lon', String(selectedDetail.longitude));
                          navigate(`/admin/inspections/new?${params.toString()}`);
                        }}
                      >
                        Assign Engineer
                      </button>
                    </div>
                  </div>
                )
              )}
            </section>
          )}
        </main>
      </div>
    </div>
  );
}
