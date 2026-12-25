# Code Review Policy

## When Opus review is required
The Opus Code Reviewer (Opus 5.6) reviews changes that are:
- architectural or cross-module,
- database schema or migration changes,
- synchronisation or data-integrity logic,
- authentication, authorisation, or security-sensitive,
- high-impact refactors or frontend architecture changes.

Routine changes are reviewed by the Project Lead, with Sonnet review where the change is substantial.

## What a review covers
Architectural correctness, separation of concerns, module boundaries, data integrity, security, performance, scalability, maintainability, error handling, regression risk, test coverage, and compatibility with the specifications.

## Outcomes
APPROVED, APPROVED WITH RECOMMENDATIONS, CHANGES REQUIRED, or REJECTED. Every review lists summary, critical, major, and minor findings, recommended changes, architectural concerns, and a final recommendation. The reviewer forwards ambiguities to the Project Lead for the owner and does not resolve them.

The reviewer does not rewrite implementation code. Findings go back to the implementing agent. Every Opus review is recorded in [MODEL_USAGE.md](MODEL_USAGE.md).

## Phase 1
The Phase 1 documentation was reviewed under HH-0002; see [MODEL_USAGE.md](MODEL_USAGE.md). Its findings were applied on the same pull request.
