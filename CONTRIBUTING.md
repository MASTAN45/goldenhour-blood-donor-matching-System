# Contributing to GoldenHour

Development setup: Java 17, Maven 3.9+, Node 22+, MySQL 8+

Branch naming: feature/, fix/, docs/, refactor/, test/
Commit style: Conventional Commits (feat, fix, docs, etc.)

Testing before PR:
- Backend: cd backend && mvn test (331 tests)
- Frontend: cd frontend && npm run lint && npm test (193 tests) && npm run build

Code style:
- Backend: Spring Boot conventions, Lombok, Bean Validation
- Frontend: Functional components, React Query, React Hook Form, Zod

PR checklist: tests pass, no lint errors, docs updated, no secrets committed

Bug reports: clear description, reproduction steps, environment, logs
