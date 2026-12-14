# Project architecture review and validation

> **Role:** Act as an independent Principal Software Architect reviewing the complete technical blueprint generated for this project.
>
> **Do not implement application code.**

Review all files under the `docs` directory, including:

- Product requirements.
- High-level design.
- Low-level design.
- Database schema.
- Entity relationships.
- Integration documentation.
- Sequence diagrams.
- Implementation roadmap.
- Phase-specific prompts.
- Deployment architecture.

## Review checklist

Perform the following reviews:

1. Identify missing requirements.
2. Identify conflicting architectural decisions.
3. Validate the database relationships.
4. Validate that H2 and MySQL configurations are compatible.
5. Identify potential database migration issues.
6. Validate external integration boundaries.
7. Review YouTube OAuth and upload workflows.
8. Review AI provider abstractions.
9. Review artwork-to-drawing-stage conversion feasibility.
10. Review SVG and FFmpeg rendering architecture.
11. Review asynchronous job processing.
12. Identify race conditions and duplicate job risks.
13. Review security and credential management.
14. Review deployment resource requirements.
15. Review scalability.
16. Validate the implementation phase dependencies.
17. Check whether every phase has a sufficiently detailed implementation prompt.
18. Identify missing sequence diagrams.
19. Review testing coverage.
20. Identify unnecessary complexity.

Pay particular attention to whether the proposed architecture can reliably generate an original drawing tutorial from a single topic without relying on unrealistic AI capabilities.

## Deliverables

Update the documentation to resolve identified issues.

Create:

**`docs/architecture-review.md`**

Include:

- Review findings.
- Critical issues.
- Recommended corrections.
- Architectural decisions.
- Remaining risks.
- Final implementation readiness assessment.

**Do not begin application development until this review is complete.**

---

**Status:** This prompt was executed on **2026-12-07**. The outcome is [architecture-review.md](../architecture-review.md). Re-run only after major requirement or architecture changes (see [phase-00-architecture.md](phase-00-architecture.md)).