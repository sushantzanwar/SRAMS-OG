/**
 * Thin SRAMS application wrapper over the independent `srams-gis` API client (`/api/v1/*`).
 */
import { GisApiError, createGisClient } from '../../srams-gis/core/gisClient.ts';
import { getActiveCsrfToken, getStoredAuthToken } from './authService.js';

export { GisApiError, createGisClient };

export const sramsGisClient = createGisClient({
  baseUrl: '/api/v1',
  getAuthToken: getStoredAuthToken,
  getCsrfToken: getActiveCsrfToken,
  credentials: 'include',
  validateContracts: false,
});

export const {
  fetchParentRoads,
  fetchParentRoadDetail,
  fetchParentRoadSegments,
  fetchRegions,
  fetchRegionDetail,
  fetchRegionChildren,
  fetchRoadSegmentsBbox,
  searchRoadSegments,
  fetchRoadSegmentsByIds,
  fetchGisCoverage,
  fetchRoadSegmentDetail,
  fetchSegmentReports,
  submitCitizenReport,
  getReportPreviewUrl,
  submitRoadInspection,
  updateRoadMaintenance,
  fetchJurisdictionReports,
  fetchGisSummary,
  fetchNationalOverview,
  buildVectorTileUrl,
} = sramsGisClient;

export async function fetchRepairPriority({ limit = 50, offset = 0 } = {}) {
  const token = getStoredAuthToken();
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  const qs = new URLSearchParams({
    limit: String(limit),
    offset: String(offset),
  });
  const res = await fetch(`/api/v1/gis/repair-priority?${qs.toString()}`, {
    credentials: 'include',
    headers,
  });
  const body = await res.json().catch(() => null);
  if (!res.ok || !body?.success) {
    throw new Error(body?.error?.message || `Unable to load repair priority (${res.status}).`);
  }
  return body.data;
}
