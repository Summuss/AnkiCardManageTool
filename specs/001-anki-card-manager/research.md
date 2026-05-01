# Research: Anki Card Management Tool

**Phase**: 0 — Research & Decision Log
**Date**: 2026-05-01

## 1. Anki ↔ Backend Integration

**Decision**: Use JavaScript `fetch` inside an Anki card template to call `GET /render/{card_id}`,
then inject the returned HTML into the card's DOM.

**Rationale**: Anki card templates are plain HTML/CSS/JS rendered in a WebKit webview. A small
inline `<script>` block can call `fetch('http://localhost:8080/render/' + cardId)` and replace
the card body with the response. This requires no Anki plugins and works on all platforms where
localhost is accessible.

**Anki template structure (set once per card type inside Anki)**:
```html
<!-- Front template -->
<div id="card-content">Loading...</div>
<script>
  fetch('http://localhost:8080/render/{{Card ID}}')
    .then(r => r.text())
    .then(html => { document.getElementById('card-content').innerHTML = html; });
</script>
```
`{{Card ID}}` is an Anki field that the learner fills with the MongoDB document ID when adding
the card to their Anki deck.

**Alternatives considered**:
- Anki plugin (Python): More powerful but requires plugin installation and Anki restarts.
  Rejected — too much friction for a personal tool.
- iframe: Simpler but cross-origin restrictions in WebKit may block it. Rejected.

---

## 2. Polymorphic Document Model in MongoDB

**Decision**: Single `cards` collection with a `_class` discriminator field managed by Spring
Data MongoDB's `@Document` + `@TypeAlias` mechanism.

**Rationale**: Spring Data MongoDB automatically writes a `_class` field (or a custom alias)
and uses it to deserialize to the correct subclass. This avoids multiple collections while
keeping type safety in Java. Filtering by card type uses a simple `type` field index.

**Alternatives considered**:
- Separate collections (`vocabulary_cards`, `general_cards`): Cleaner separation but requires
  multiple repositories and complicates list-all queries. Rejected for simplicity.
- Embedded type field only (no Spring polymorphism, manual casting): More boilerplate.
  Rejected — Spring handles it automatically.

---

## 3. HTML Rendering Approach

**Decision**: Thymeleaf server-side templates, one per card type (`vocabulary.html`,
`general.html`). The `RenderController` selects the template based on `card.getType()`.

**Rationale**: Thymeleaf is already on the Spring Boot starter classpath (via
`spring-boot-starter-thymeleaf`). Templates are simple HTML files — no separate rendering
engine needed. The rendered HTML fragment returned to Anki is self-contained (inline CSS).

**Alternatives considered**:
- Return JSON and let Anki's JS render: Requires more complex JS in Anki templates.
  Rejected — keep Anki template as thin as possible.
- Mustache / Freemarker: Also viable but adds a dependency; Thymeleaf is already available.

---

## 4. CORS Configuration

**Decision**: Enable CORS globally in Spring Boot for `http://localhost:3000` (React dev server)
and `null` origin (Anki's webview sends `null` as its origin). Use `@CrossOrigin` on
`RenderController` and a global `WebMvcConfigurer` for the API controllers.

**Rationale**: Anki's WebKit webview sends `Origin: null` for local file requests. Spring Boot
must explicitly allow `null` in the allowed origins list, or use `allowedOriginPatterns("*")`
scoped only to the render endpoint.

---

## 5. Frontend Routing

**Decision**: React Router v6 with two routes: `/` (card list) and `/cards/new` + `/cards/:id/edit`
(create/edit form). No additional state management library.

**Rationale**: The app has two screens and no shared cross-component state beyond the current
card list. `useState` + `useEffect` in each page component is sufficient. Adding Redux or
Context would violate Constitution Principle II (no complex patterns).

---

## 6. MongoDB Docker Setup

**Decision**: `docker-compose.yml` at repo root with a single `mongodb` service, no authentication
for local development. Data persisted in a named volume.

**Rationale**: Personal tool running on localhost — auth adds no security value and complicates
the dev setup. The `application.yml` connection string is `mongodb://localhost:27017/ankitool`.
