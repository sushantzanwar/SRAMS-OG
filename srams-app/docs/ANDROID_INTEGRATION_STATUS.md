# SRAMS Android Integration Status (`srams-app`)

Branch: `srams-app-citizen-auth`  
Base URL: `BuildConfig.API_BASE_URL` (default `http://10.0.2.2:5000/` for Android Emulator)

## Session & Security Architecture
- **Citizen client (`AppContainer.citizenOkHttpClient`)**: Dedicated `InMemoryCookieJar` storing Flask session cookie (`csid`), with in-memory `csrfToken` held by `CitizenAuthRepository` and sent via `X-CSRF-Token` on mutating requests. `401` on authenticated citizen endpoints clears the citizen session and redirects to Citizen Login.
- **Engineer client (`EngineerAuthClient`)**: Separate `InMemoryCookieJar` storing Flask session cookie (`esid`), with `CsrfInterceptor` attaching `X-CSRF-Token` from `EngineerSessionStore.csrfToken` on `POST`/`PUT`/`PATCH`/`DELETE`. `401` clears `EngineerSessionStore` and redirects to Engineer Login.

## Endpoints Wired

### Citizen
- `POST /api/citizen/auth/register` — Register (`CitizenAuthApi`)
- `POST /api/citizen/auth/login` — Login (`CitizenAuthApi`)
- `GET /api/citizen/auth/me` — Session restore on `WelcomeScreen` (`CitizenAuthApi`)
- `POST /api/citizen/auth/logout` — Logout + jar/CSRF clear (`CitizenAuthApi`)
- `GET /api/citizen/profile` — Profile load (`CitizenAuthApi`)
- `PUT /api/citizen/profile` — Profile edit (`CitizenAuthApi`)
- `PUT /api/citizen/profile/password` — Password change (`CitizenAuthApi`)
- `PATCH /api/citizen/profile/status` — Account status toggle (`CitizenAuthApi`)
- `POST /api/citizen/complaints` — Submit complaint (`CitizenComplaintApi`)
- `POST /api/citizen/complaints/<report_id>/attachments` — Multipart photo upload (`CitizenComplaintApi`)
- `GET /api/citizen/complaints` — List complaints (`CitizenComplaintApi`)
- `GET /api/citizen/complaints/<report_id>` — Detail, attachments, history, comments (`CitizenComplaintApi`)
- `GET /api/citizen/complaints/<report_id>/attachments/<attachment_id>` — Authenticated image loading via Coil + `citizenOkHttpClient`
- `POST /api/citizen/complaints/<report_id>/comments` — Add comment (`CitizenComplaintApi`)
- `GET /api/citizen/notifications` — List notifications & unread count (`CitizenNotificationApi`)
- `POST /api/citizen/notifications/<notification_id>/read` — Mark notification read (`CitizenNotificationApi`)
- `POST /api/citizen/notifications/read-all` — Mark all read (`CitizenNotificationApi`)
- `GET /api/locations/*` — States, districts, body types, governing bodies (`LocationApi`)

### Engineer
- `POST /api/engineer/auth/login` — Login (`EngineerAuthApi`)
- `GET /api/engineer/auth/me` — Session restore on `EngineerLoginScreen` (`EngineerAuthApi`)
- `POST /api/engineer/auth/logout` — Logout + jar/CSRF clear (`EngineerAuthApi`)
- `GET /api/engineer/details` — Profile details (`EngineerAuthApi`)
- `GET /api/engineer/inspections` — Dashboard & My Inspections list (`EngineerDashboardApi`)
- `GET /api/engineer/notifications` — Notifications list (`EngineerDashboardApi`)
- `PATCH /api/engineer/notifications/<notification_id>/read` — Mark read (`EngineerDashboardApi`)
- `PATCH /api/engineer/notifications/read-all` — Mark all read (`EngineerDashboardApi`)
- `GET /api/engineer/inspections/assignments` — My Scheduled Inspections (`EngineerInspectionsApi`)
- `GET /api/engineer/inspections/assignments/<assignment_id>` — Assignment prefill (`EngineerInspectionFormApi`)
- `GET /api/engineer/inspections/<inspection_id>` — Inspection detail & draft load (`EngineerInspectionFormApi`)
- `POST /api/engineer/inspections/draft` — Save draft with optional actual GPS fields (`EngineerInspectionFormApi`)
- `POST /api/engineer/inspections/<inspection_id>/photos` — Upload evidence photo (`EngineerInspectionFormApi`)
- `POST /api/engineer/inspections/<inspection_id>/submit` — Submit inspection (`EngineerInspectionFormApi`)

## Known Gaps & Notes
- **Citizen department selection**: `DepartmentSelectionScreen` selects state/district/body type/governing body via `/api/locations/*`, while `POST /api/citizen/complaints` derives `road_id`/`segment_id` server-side from GPS coordinates (`department_name` is included in the complaint title/description).
- **Engineer Edit Assignment modal**: Intentionally deferred per scope.
- **Engineer `attention_requirement` field**: Not invented or added (not present in backend `inspection_service.py` schema; awaiting teammate).
- **Engineer inspection GPS validation**: Backend validates `actual_latitude`, `actual_longitude`, `actual_gps_accuracy_m` (limit 50 m), `actual_location_captured_at`, and `actual_location_source`, computing `actual_location_review_status` (`UNVERIFIED`, `LOW_ACCURACY`, `REVIEW_REQUIRED`, `WITHIN_THRESHOLD`).
- **Dead `USE_MOCK_API` flag**: Removed `BuildConfig.USE_MOCK_API` from `srams-app/app/build.gradle.kts` (was unused in Kotlin sources).
- **Unit tests**: `srams-app/app/src/test` has no unit test files yet.
