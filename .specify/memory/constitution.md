<!--
## Sync Impact Report
- Version change: (unversioned template) → 1.0.0
- Principles added: I. Java Lambda & Stream First, II. React Simplicity & Full Comments
- Sections added: Tech Stack, Development Norms, Governance
- Templates reviewed:
  - ✅ plan-template.md: Constitution Check gates will reference Principles I & II at plan time; no structural change needed
  - ✅ spec-template.md: no changes required
  - ✅ tasks-template.md: no changes required
  - ✅ checklist-template.md: no changes required
- Deferred TODOs: none
-->

# AnkiTool Constitution

## Core Principles

### I. Java: Lambda & Stream First

Java code MUST use lambda expressions and the Stream API in preference to imperative loops and
anonymous inner classes. Collection transformations, filters, and aggregations MUST be expressed
as Stream pipelines (`map`, `filter`, `collect`, `reduce`, `flatMap`, etc.). Verbose imperative
equivalents require explicit justification.

**Rationale**: Functional-style Java is more concise and composable; it also aligns with
modern Java best practices (Java 8+) and makes data transformations immediately scannable.

### II. React: Simplicity & Full Comments

React code MUST avoid advanced patterns — no render props, no higher-order components, no
multi-level custom hook composition, no deeply nested Context chains. Every component file,
every exported function, and every non-trivial JSX block MUST carry a comment explaining
what it does and why, written so that someone unfamiliar with React can follow along.

**Rationale**: The developer working on the frontend is not deeply familiar with React.
Clarity and approachability MUST take priority over DRY optimization or idiomatic cleverness.

## Tech Stack

- **Backend**: Java 17+
- **Frontend**: React with functional components and hooks only — class components are prohibited.
- API contracts between backend and frontend MUST be explicitly documented in the relevant spec.

## Development Norms

- Simpler always wins. If a straightforward alternative exists, it MUST be chosen over a
  clever one, regardless of the domain.
- All PRs touching React code MUST be reviewed with Principle II explicitly in mind: are
  comments present and sufficient for a React newcomer?

## Governance

This constitution supersedes all other practices and guidelines in the repository. Amendments
require updating this file, incrementing the version, and noting changes in the Sync Impact
Report above. All code reviews MUST verify compliance with Core Principles I and II.

**Version**: 1.0.0 | **Ratified**: 2026-05-01 | **Last Amended**: 2026-05-01
