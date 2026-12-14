# Project-entry verification

Verified locally on 29 September 2026 on `codex/project-drafts-validation`. Changes are not committed, pushed, or deployed.

## Requirements and evidence

| Requirement | Implementation and verification |
| --- | --- |
| Private persistent drafts | V4 adds owner-linked JSONB drafts with revision checks and publication receipts. HTTP tests and the real PostgreSQL draft smoke test cover ownership, anonymous access, stale revisions, and duplicate-safe retries. Exact draft contents survive backend restart. |
| Resume and complete a draft | Browser verification saved an incomplete draft, found it under My drafts, reopened its saved Unicode name and email, rejected incomplete publication, and published after required fields were completed. The published record disappeared from My drafts and appeared in the shared list. |
| Consistent validation | Shared frontend validators serve both editors. Backend validation covers draft writes and completed project writes. Tests cover email syntax, Unicode personal names, field lengths, whole numbers, dates, and required collections. Browser checks rejected an invalid name and email, and rejected an end date before its start date. |
| Funder-linked schemes | The browser showed one UKRI option and its MRC, BBSRC, EPSRC, and cross-council schemes. The required scheme field replaces the duplicate selection. Sources and historical-name handling are recorded in `FUNDING_SCHEMES.md`. The catalog lists scheme families, not every live funding call. |
| Labels and custom entries | Both editors use Project/Product name, Grant objectives, and the clarified project-description label. Browser verification confirmed Other position, funder, and scheme fields. Reloading the saved edit retained Clinical fellow, Synthetic foundation, Synthetic translation award, and the entered grant objectives. |
| Remove redundant inputs without losing history | Output confirmations and acquired-funding entry controls are removed. `ProjectHistoryTests.editingPreservesAcquiredFundingWithoutReusingHistoricalChildIds` verifies retained acquired funding with fresh child identifiers. Browser history retained the original funding selection after an edit. |
| Reporting remains deferred | No new reporting or Excel-export feature was added. Existing export behavior remains. |

## Automated results

`sh scripts/test-local.sh --ci` completed with exit code 0. The isolated run passed:

- 175 Angular tests and six frontend Node checks.
- 221 backend tests with no failures, errors, or skipped tests.
- The production Angular build.
- 18 verification-script regression tests.
- API, frontend-proxy, authorization, and draft smoke checks.
- 17 PostgreSQL baseline checks and 18 migration/recovery checks.
- Backend restart checks, including exact draft persistence without recreating records.
- Isolated container and volume cleanup.

The production build exposed an edit-template reference error. The reference was corrected to `createProjectService.fundingOverviewArr`, and the full gate was rerun successfully. Existing CommonJS optimization and stylesheet-size warnings remain.

## Browser results and cleanup

Browser verification used a fresh synthetic database at port 4202. It covered create, save draft, resume, completion, publication, edit validation, custom funding, date order, version saving, and retained history. No browser error logs were recorded. Existing application volumes were not used or migrated.

The temporary browser tab, containers, network, volume, and image aliases were removed after verification. The five original Docker volumes remain. These results establish local behavior, not a production deployment or a new security certification.
