import React, { useCallback, useEffect, useState } from 'react';
import { useAuth } from '../../context/AuthContext.jsx';
import { useRouter } from '../../router.jsx';
import DashboardSidebar from '../../components/admin/dashboard/DashboardSidebar.jsx';
import DashboardHeader from '../../components/admin/dashboard/DashboardHeader.jsx';
import { AdminUiIcon } from '../../components/Icons.jsx';
import { listAdminCitizens } from '../../services/adminCitizenService.js';
import '../../styles/adminDashboard.css';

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

export default function AdminCitizens() {
  const { user, logout } = useAuth();
  const { navigate } = useRouter();

  const [isSidebarCollapsed, setIsSidebarCollapsed] = useState(false);
  const [isMobileSidebarOpen, setIsMobileSidebarOpen] = useState(false);
  const [isSigningOut, setIsSigningOut] = useState(false);

  const [citizens, setCitizens] = useState([]);
  const [totalCount, setTotalCount] = useState(0);
  const [page, setPage] = useState(1);
  const [totalPages, setTotalPages] = useState(1);
  const [searchInput, setSearchInput] = useState('');
  const [appliedSearch, setAppliedSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState('');

  const loadCitizens = useCallback(async () => {
    setLoading(true);
    setLoadError('');
    try {
      const data = await listAdminCitizens({
        search: appliedSearch,
        status: statusFilter,
        page,
        pageSize: 20
      });
      setCitizens(data.citizens || []);
      setTotalCount(data.total || 0);
      setTotalPages(data.total_pages || 1);
    } catch (err) {
      if (err?.status === 401 || err?.status === 403) {
        await logout();
        navigate('/admin/login', { replace: true });
        return;
      }
      setLoadError(err?.message || 'Unable to load registered citizens right now.');
    } finally {
      setLoading(false);
    }
  }, [appliedSearch, statusFilter, page, logout, navigate]);

  useEffect(() => {
    loadCitizens();
  }, [loadCitizens]);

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
        activeItemId="citizens"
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
              <h1 className="srams-page-title">Our Citizens</h1>
              <p className="srams-page-subtitle">
                Registered citizen accounts and their submitted road complaint counts.
              </p>
            </div>
          </div>

          <section className="srams-workspace-card srams-eng-list-card" aria-labelledby="citizens-heading">
            <div className="srams-workspace-header srams-eng-list-header">
              <div className="srams-eng-list-title-group">
                <h2 id="citizens-heading" className="srams-workspace-title">
                  Registered Citizens
                </h2>
                {!loading && !loadError && (
                  <span className="srams-eng-count-pill">
                    {totalCount} {totalCount === 1 ? 'Citizen' : 'Citizens'}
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
                  placeholder="Search name, email, or phone..."
                  value={searchInput}
                  onChange={(e) => setSearchInput(e.target.value)}
                  style={{ minWidth: '220px', width: 'auto' }}
                  aria-label="Search citizens"
                />
                <select
                  className="form-select form-select-sm"
                  value={statusFilter}
                  onChange={(e) => {
                    setPage(1);
                    setStatusFilter(e.target.value);
                  }}
                  style={{ width: 'auto' }}
                  aria-label="Filter by status"
                >
                  <option value="">All Statuses</option>
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="DISABLED">DISABLED</option>
                </select>
                <button type="submit" className="btn btn-teal btn-sm">
                  Search
                </button>
              </form>
            </div>

            {loading ? (
              <div className="srams-eng-state-box" role="status" aria-live="polite">
                <span className="inline-spinner" aria-hidden="true" />
                <span>Loading registered citizens...</span>
              </div>
            ) : loadError ? (
              <div className="srams-eng-state-box srams-eng-error-state" role="alert">
                <div className="srams-map-empty-icon">
                  <AdminUiIcon name="alert" size={22} />
                </div>
                <p className="srams-map-empty-title">Unable to Load Citizens</p>
                <p className="srams-map-empty-desc">{loadError}</p>
                <button type="button" className="btn btn-outline btn-sm mt-3" onClick={loadCitizens}>
                  Retry
                </button>
              </div>
            ) : citizens.length === 0 ? (
              <div className="srams-eng-empty-state">
                <div className="srams-map-empty-icon">
                  <AdminUiIcon name="engineers" size={22} />
                </div>
                <h3 className="srams-map-empty-title">No Citizens Found</h3>
                <p className="srams-map-empty-desc">
                  No registered citizens match the current search or status filter.
                </p>
              </div>
            ) : (
              <>
                <div className="table-responsive srams-eng-table-wrap">
                  <table className="srams-eng-table" aria-label="Registered Citizens">
                    <thead>
                      <tr>
                        <th scope="col">Name</th>
                        <th scope="col">Email</th>
                        <th scope="col">Phone</th>
                        <th scope="col">Status</th>
                        <th scope="col">Registered Date</th>
                        <th scope="col">Complaints</th>
                      </tr>
                    </thead>
                    <tbody>
                      {citizens.map((c) => (
                        <tr key={c.citizen_id}>
                          <td>{c.full_name}</td>
                          <td>{c.email}</td>
                          <td>{c.mobile_number}</td>
                          <td>
                            <span
                              className={`srams-asgn-status-pill ${
                                c.account_status === 'ACTIVE' ? 'is-completed' : 'is-pending'
                              }`}
                            >
                              {c.account_status}
                            </span>
                          </td>
                          <td>{formatIsoDate(c.created_at)}</td>
                          <td>{c.complaint_count}</td>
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
        </main>
      </div>
    </div>
  );
}
