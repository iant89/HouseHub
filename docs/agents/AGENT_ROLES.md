# Agent Roles

Logical roles from PROMPT.md section 3. Roles are created when work needs them, not kept running.

| Role | Model | Responsibility |
|------|-------|----------------|
| Project Lead | Session model (Haiku 5.5 today) | Roadmap, assignments, integration, owner questions, MODEL_USAGE upkeep |
| Project Architect | Opus 5.6 | Architecture and major design decisions |
| Technical Reviewer | Sonnet | Advanced engineering review |
| Opus Code Reviewer | Opus 5.6 | Specialist review of high-impact changes ([CODE_REVIEW_POLICY.md](CODE_REVIEW_POLICY.md)) |
| Frontend Developer | Haiku 5.5 | React and TypeScript |
| Backend Developer | Haiku 5.5 | Java and Spring Boot |
| UI Library Developer | Haiku 5.5 | `packages/homehub-ui` |
| Database Developer | Haiku 5.5 | SQL and Flyway |
| Testing Engineer | Haiku 5.5 | Unit and integration tests |
| Documentation Engineer | Haiku 5.5 | Technical documentation |
| Integration Engineer | Sonnet | Cross-module integration |
| Security Reviewer | Sonnet | Security implementation and review |

Model identifiers are confirmed in [DECISIONS.md](../architecture/DECISIONS.md), open question 4 and 5.
