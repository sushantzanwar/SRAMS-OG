import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../../context/AuthContext.jsx';
import { useRouter } from '../../router.jsx';
import DashboardSidebar from '../../components/admin/dashboard/DashboardSidebar.jsx';
import DashboardHeader from '../../components/admin/dashboard/DashboardHeader.jsx';
import { AdminUiIcon } from '../../components/Icons.jsx';
import { getAdminComplaintDetail } from '../../services/adminCitizenService.js';
import '../../styles/adminDashboard.css';

function formatIsoDateTime(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return new Intl.DateTimeFormat('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  }).format(d);
}

function formatFileSize(bytes) {
  const num = Number(bytes || 0);
  if (!Number.isFinite(num) || num <= 0) return '—';
  if (num < 1024) return `${num} B`;
  const kb = num / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  return `${(kb / 1024).toFixed(2)} MB`;
}

export default function AdminComplaintDetail({ reportId }) {
  const { user, logout } = useAuth();
  const { navigate } = useRouter();

  const [isSidebarCollapsed, setIsSidebarCollapsed] = useState(false);
  const [isMobileSidebarOpen, setIsMobileSidebarOpen] = useState(false);
  const [isSigningOut, setIsSigningOut] = useState(false);

  const [complaint, setComplaint] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const loadDetail = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await getAdminComplaintDetail(reportId);
      setComplaint(data.complaint || null);
    } catch (err) {
      if (err?.status === 401 || err?.status === 403) {
        await logout();
        navigate('/admin/login', { replace: true });
        return;
      }
      setLoadError(err?.message || 'Unable to load complaint details right now.');
    } finally {
      setLoading(false);
    }
  }, [reportId, logout, navigate]);

  useEffect(() => {
    loadDetail();
  }, [loadDetail]);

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

  const handleAssignEngineer = () => {
    if (!complaint) return;
    const params = new URLSearchParams();
    if (complaint.road_id) params.set('road_id', complaint.road_id);
    if (complaint.road_name) params.set('road_name', complaint.road_name);
    if (complaint.latitude != null) params.set('lat', String(complaint.latitude));
    if (complaint.longitude != null) params.set('lon', String(complaint.longitude));
    navigate(`/admin/inspections/new?${params.toString()}`);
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
          <div
            className="srams-page-header-row"
            style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '12px' }}
          >
            <div>
              <button
                type="button"
                className="btn btn-outline btn-sm mb-2"
                onClick={() => navigate('/admin/complaints')}
              >
                ← Back to Complaints
              </button>
              <h1 className="srams-page-title">Complaint Detail</h1>
              <p className="srams-page-subtitle">
                Reference ID: <code>{reportId}</code>
              </p>
            </div>

            {complaint && (
              <button
                type="button"
                className="btn btn-teal"
                onClick={handleAssignEngineer}
              >
                Assign Engineer
              </button>
            )}
          </div>

          {loading ? (
            <section className="srams-workspace-card">
              <div className="srams-eng-state-box" role="status" aria-live="polite">
                <span className="inline-spinner" aria-hidden="true" />
                <span>Loading complaint details...</span>
              </div>
            </section>
          ) : loadError ? (
            <section className="srams-workspace-card">
              <div className="srams-eng-state-box srams-eng-error-state" role="alert">
                <div className="srams-map-empty-icon">
                  <AdminUiIcon name="alert" size={22} />
                </div>
                <p className="srams-map-empty-title">Unable to Load Complaint</p>
                <p className="srams-map-empty-desc">{loadError}</p>
                <button type="button" className="btn btn-outline btn-sm mt-3" onClick={loadDetail}>
                  Retry
                </button>
              </div>
            </section>
          ) : !complaint ? (
            <section className="srams-workspace-card">
              <div className="srams-eng-empty-state">
                <h3 className="srams-map-empty-title">Complaint Not Found</h3>
                <p className="srams-map-empty-desc">
                  The requested complaint record could not be found.
                </p>
              </div>
            </section>
          ) : (
            <div style={{ display: 'grid', gap: '16px' }}>
              <section className="srams-workspace-card" style={{ padding: '20px' }}>
                <div
                  style={{
                    display: 'flex',
                    justifyContent: 'space-between',
                    alignItems: 'flex-start',
                    flexWrap: 'wrap',
                    gap: '12px',
                    marginBottom: '16px'
                  }}
                >
                  <div>
                    <h2 className="srams-workspace-title">{complaint.title || 'Untitled Report'}</h2>
                    <div className="text-muted small mt-1">
                      Category: <strong>{complaint.category}</strong> • Submitted:{' '}
                      {formatIsoDateTime(complaint.submitted_at)} • Updated:{' '}
                      {formatIsoDateTime(complaint.updated_at)}
                    </div>
                  </div>
                  <span
                    className={`srams-asgn-status-pill ${
                      complaint.complaint_status === 'RESOLVED' ? 'is-completed' : 'is-pending'
                    }`}
                  >
                    {complaint.complaint_status.replace('_', ' ')}
                  </span>
                </div>

                <div
                  style={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))',
                    gap: '16px'
                  }}
                >
                  <div>
                    <div className="text-muted small">Citizen Name</div>
                    <div>{complaint.citizen_name}</div>
                  </div>
                  <div>
                    <div className="text-muted small">Citizen Email</div>
                    <div>{complaint.citizen_email || '—'}</div>
                  </div>
                  <div>
                    <div className="text-muted small">Citizen Phone</div>
                    <div>{complaint.citizen_mobile || '—'}</div>
                  </div>
                  <div>
                    <div className="text-muted small">Road Name</div>
                    <div>{complaint.road_name || 'Unmatched road segment'}</div>
                  </div>
                  <div>
                    <div className="text-muted small">Road ID</div>
                    <div>{complaint.road_id ? <code>{complaint.road_id}</code> : '—'}</div>
                  </div>
                  <div>
                    <div className="text-muted small">Road Match Status</div>
                    <div>{complaint.matching_status || '—'}</div>
                  </div>
                  <div>
                    <div className="text-muted small">Department</div>
                    <div>{complaint.department_name || '—'}</div>
                  </div>
                  <div>
                    <div className="text-muted small">District</div>
                    <div>{complaint.district_name || '—'}</div>
                  </div>
                  <div>
                    <div className="text-muted small">GPS Coordinates</div>
                    <div>
                      {complaint.latitude != null && complaint.longitude != null
                        ? `${Number(complaint.latitude).toFixed(5)}, ${Number(
                            complaint.longitude
                          ).toFixed(5)}`
                        : '—'}
                    </div>
                  </div>
                </div>

                <div className="mt-3">
                  <div className="text-muted small">Description</div>
                  <div style={{ whiteSpace: 'pre-wrap' }}>{complaint.description || '—'}</div>
                </div>
              </section>

              <section className="srams-workspace-card" style={{ padding: '20px' }}>
                <h2 className="srams-workspace-title mb-3">
                  Photographs ({complaint.attachments?.length || 0})
                </h2>
                {!complaint.attachments || complaint.attachments.length === 0 ? (
                  <p className="text-muted mb-0">No photographs attached to this complaint.</p>
                ) : (
                  <div
                    style={{
                      display: 'grid',
                      gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))',
                      gap: '16px'
                    }}
                  >
                    {complaint.attachments.map((att) => (
                      <div
                        key={att.attachment_id}
                        style={{
                          border: '1px solid #e2e8f0',
                          borderRadius: '10px',
                          overflow: 'hidden',
                          background: '#f8fafc'
                        }}
                      >
                        <a href={att.url} target="_blank" rel="noreferrer">
                          <img
                            src={att.url}
                            alt={att.original_filename || 'Complaint photograph'}
                            style={{
                              width: '100%',
                              height: '180px',
                              objectFit: 'cover',
                              display: 'block'
                            }}
                          />
                        </a>
                        <div style={{ padding: '10px 12px' }}>
                          <div className="small fw-semibold text-truncate">
                            {att.original_filename}
                          </div>
                          <div className="text-muted small">
                            {formatFileSize(att.file_size_bytes)} • {formatIsoDateTime(att.uploaded_at)}
                          </div>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </section>

              <section className="srams-workspace-card" style={{ padding: '20px' }}>
                <h2 className="srams-workspace-title mb-3">
                  Status History ({complaint.status_history?.length || 0})
                </h2>
                {!complaint.status_history || complaint.status_history.length === 0 ? (
                  <p className="text-muted mb-0">No status updates recorded yet.</p>
                ) : (
                  <div className="table-responsive srams-eng-table-wrap">
                    <table className="srams-eng-table" aria-label="Status History">
                      <thead>
                        <tr>
                          <th scope="col">New Status</th>
                          <th scope="col">Previous Status</th>
                          <th scope="col">Updated By</th>
                          <th scope="col">Timestamp</th>
                          <th scope="col">Remarks</th>
                        </tr>
                      </thead>
                      <tbody>
                        {complaint.status_history.map((h) => (
                          <tr key={h.history_id}>
                            <td>{h.new_status}</td>
                            <td>{h.previous_status || '—'}</td>
                            <td>{h.changed_by_type}</td>
                            <td>{formatIsoDateTime(h.changed_at)}</td>
                            <td>{h.remarks || '—'}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </section>

              <section className="srams-workspace-card" style={{ padding: '20px' }}>
                <h2 className="srams-workspace-title mb-3">
                  Comments ({complaint.comments?.length || 0})
                </h2>
                {!complaint.comments || complaint.comments.length === 0 ? (
                  <p className="text-muted mb-0">No comments yet.</p>
                ) : (
                  <div style={{ display: 'grid', gap: '10px' }}>
                    {complaint.comments.map((c) => (
                      <div
                        key={c.comment_id}
                        style={{
                          border: '1px solid #e2e8f0',
                          borderRadius: '8px',
                          padding: '12px'
                        }}
                      >
                        <div className="small text-muted mb-1">
                          <strong>{c.author_name || c.author_type}</strong> ({c.author_type}) •{' '}
                          {formatIsoDateTime(c.created_at)}
                        </div>
                        <div>{c.message}</div>
                      </div>
                    ))}
                  </div>
                )}
              </section>
            </div>
          )}
        </main>
      </div>
    </div>
  );
}
