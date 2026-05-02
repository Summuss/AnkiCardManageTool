# Ankitool

A web-based Anki card manager that keeps card content on your own server and renders it on demand.

## What it does

- Manage vocabulary and general cards through a browser UI (create, list, edit, delete)
- Serve per-card HTML to Anki's webview so card content lives in your database, not inside Anki itself

## Project layout

```
backend/    Spring Boot API + Thymeleaf render endpoint
frontend/   React web app for card management
```

## Quickstart

See [specs/001-anki-card-manager/quickstart.md](specs/001-anki-card-manager/quickstart.md) for step-by-step instructions to start MongoDB, the backend, and the frontend, and to configure Anki's card template.
