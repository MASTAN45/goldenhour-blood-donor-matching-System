# TODO — Known remaining work

> Items here are deferred, not forgotten. Each will be addressed in a future prompt.

## Deferred from Prompt 3D

| Item | Reason |
|------|--------|
| C2: Playwright smoke test (`npm run test:smoke`) | Requires Playwright install + browser binaries. Script skeleton is ready; needs `npx playwright install` and seed data. |
| C5: Full backend integration tests (hospital token → 200, donor token → 403, unknown path → JSON 404) | Requires running MySQL + Spring test context. The `GlobalExceptionHandler` and `@PreAuthorize` annotations are in place; tests should be added when backend CI runs. |
| C7: 360px / 1280px visual audit across light/dark mode | Requires a running app with seeded data. All functional bugs (P1–P8, A, B) are fixed. |
| Hospital profile inline edit form | Profile page is read-only with links to Staff and Settings edit pages. Inline profile editing deferred. |
| `@testing-library/react` in devDependencies | Provider tests import from it. Run `npm install -D @testing-library/react @testing-library/jest-dom` before running tests. |
