# Google Login Walkthrough

Date: 2026-09-21
Status: Implemented; environment smoke test and database migration execution remain deployment steps.

## Delivered

- Added server-side Google ID token verification with the configured backend OAuth client ID.
- Added nullable, unique `users.google_subject` persistence and an explicit MySQL migration/runbook.
- Added `POST /api/v1/auth/google` with DTO validation, JWT issuance, Redis refresh-token rotation and the existing HttpOnly cookie behavior.
- Restricted first-time linking to existing users whose verified Google identity is Gmail or carries a Google Workspace `hd` claim.
- Rejected unknown users, untrusted bootstrap emails and subject rebinding; no user is auto-created.
- Added Google Identity Services loading/rendering, Redux thunk/state handling and the existing role/shift post-login flow.
- Kept the Google credential and provider tokens out of logs, localStorage and response bodies.

## Verification

| Check | Result |
|---|---|
| `Backend/./mvnw.cmd test` | PASS — 12 tests, 0 failures/errors |
| Targeted frontend ESLint for changed files | PASS |
| `Frontend/npm.cmd run build` | PASS — Vite build; existing large-chunk warning remains |
| `Frontend/npm.cmd run lint` | BLOCKED by pre-existing repository issues — 71 errors and 17 warnings outside this feature |
| `git diff --check` | PASS; only line-ending normalization warnings from Git |

## Required environment/deployment steps

1. Set `GOOGLE_CLIENT_ID` for the backend and `VITE_GOOGLE_CLIENT_ID` for the frontend.
2. Register each frontend origin and redirect/origin policy in the Google OAuth web client.
3. Run `2026-09-21-google-subject-migration.sql` against the target MySQL database after backup and preflight checks.
4. Manually verify linked existing Gmail/Workspace users, unknown users, non-authoritative emails, inactive stores, refresh and logout with a real Google account.

No live Google credential or production migration was used during automated verification.
