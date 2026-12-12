/**
 * Administration Citizens & Complaints API Client.
 * Uses HTTP-only admin session cookie (`credentials: 'include'`).
 */

const REQUEST_TIMEOUT_MS = 45000;

export class AdminCitizenApiError extends Error {
  constructor(message, { status = 0, code = 'ADMIN_API_ERROR' } = {}) {
    super(message);
    this.name = 'AdminCitizenApiError';
    this.status = status;
    this.code = code;
  }
}

async function fetchAdminJson(url, fallbackError) {
  const controller = new AbortController();
  const timeoutId = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);

  try {
    const response = await fetch(url, {
      method: 'GET',
      credentials: 'include',
      headers: { Accept: 'application/json' },
      signal: controller.signal
    });
    const body = await response.json().catch(() => null);
    if (!response.ok || !body?.success) {
      const code = body?.error?.code || 'ADMIN_API_ERROR';
      const msg = body?.error?.message || fallbackError;
      throw new AdminCitizenApiError(msg, { status: response.status, code });
    }
    return body;
  } catch (err) {
    if (err instanceof AdminCitizenApiError) throw err;
    if (err?.name === 'AbortError') {
      throw new AdminCitizenApiError('Request timed out. Please try again.', {
        status: 0,
        code: 'TIMEOUT'
      });
    }
    throw new AdminCitizenApiError(fallbackError, { status: 0, code: 'NETWORK_ERROR' });
  } finally {
    clearTimeout(timeoutId);
  }
}

export async function listAdminCitizens({ search = '', status = '', page = 1, pageSize = 20 } = {}) {
  const params = new URLSearchParams();
  if (search.trim()) params.set('search', search.trim());
  if (status.trim()) params.set('status', status.trim());
  params.set('page', String(page));
  params.set('page_size', String(pageSize));
  return fetchAdminJson(
    `/api/admin/citizens?${params.toString()}`,
    'Unable to load registered citizens right now.'
  );
}

export async function listAdminComplaints({ search = '', status = '', page = 1, pageSize = 20 } = {}) {
  const params = new URLSearchParams();
  if (search.trim()) params.set('search', search.trim());
  if (status.trim()) params.set('status', status.trim());
  params.set('page', String(page));
  params.set('page_size', String(pageSize));
  return fetchAdminJson(
    `/api/admin/complaints?${params.toString()}`,
    'Unable to load citizen complaints right now.'
  );
}

export async function getAdminComplaintDetail(reportId) {
  return fetchAdminJson(
    `/api/admin/complaints/${encodeURIComponent(reportId)}`,
    'Unable to load complaint details right now.'
  );
}
