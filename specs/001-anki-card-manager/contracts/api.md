# API Contract: Anki Card Management Tool

**Base URL**: `http://localhost:8080`
**Protocol**: HTTP/1.1, JSON body (`Content-Type: application/json`) for all endpoints except `/render`
**Date**: 2026-05-01

---

## Common Response Fields

All card objects in responses share:

```json
{
  "id":         "string (MongoDB ObjectId)",
  "type":       "VOCABULARY | GENERAL",
  "createdAt":  "ISO-8601 datetime",
  "updatedAt":  "ISO-8601 datetime"
}
```

Error responses:

```json
{
  "error":   "string (machine-readable key)",
  "message": "string (human-readable explanation)"
}
```

---

## Card Endpoints

### List Cards

```
GET /api/cards
GET /api/cards?type=VOCABULARY
GET /api/cards?type=GENERAL
```

**Query parameters**:
- `type` (optional): filter to a specific card type; omit to return all types

**Response `200 OK`**:
```json
[
  {
    "id": "6634a1b2c3d4e5f6a7b8c9d0",
    "type": "VOCABULARY",
    "spelling": "食べる",
    "reading": "たべる",
    "pitchAccent": "2",
    "definitions": ["to eat"],
    "examples": ["毎日ご飯を食べる。"],
    "createdAt": "2026-05-01T10:00:00Z",
    "updatedAt": "2026-05-01T10:00:00Z"
  },
  {
    "id": "6634a1b2c3d4e5f6a7b8c9d1",
    "type": "GENERAL",
    "content": "〜ている expresses an ongoing action or resulting state.",
    "createdAt": "2026-05-01T10:00:00Z",
    "updatedAt": "2026-05-01T10:00:00Z"
  }
]
```

---

### Get Card

```
GET /api/cards/{id}
```

**Response `200 OK`**: single card object (same shape as list item above)
**Response `404 Not Found`**: `{ "error": "card_not_found", "message": "Card {id} does not exist" }`

---

### Create Card

```
POST /api/cards
```

**Request body — Vocabulary Card**:
```json
{
  "type": "VOCABULARY",
  "spelling": "食べる",
  "reading": "たべる",
  "pitchAccent": "2",
  "definitions": ["to eat"],
  "examples": ["毎日ご飯を食べる。"]
}
```

**Request body — General Card**:
```json
{
  "type": "GENERAL",
  "content": "〜ている expresses an ongoing action or resulting state."
}
```

**Response `201 Created`**: full card object with `id`, `createdAt`, `updatedAt` populated
**Response `400 Bad Request`**: validation failure, e.g.:
```json
{ "error": "validation_failed", "message": "spelling is required for VOCABULARY cards" }
```

---

### Update Card

```
PUT /api/cards/{id}
```

Replaces all mutable fields. `type`, `id`, `createdAt` are ignored if present in the body.

**Request body — Vocabulary Card**:
```json
{
  "spelling": "食べる",
  "reading": "たべる",
  "pitchAccent": "2",
  "definitions": ["to eat", "to consume"],
  "examples": ["毎日ご飯を食べる。"]
}
```

**Request body — General Card**:
```json
{
  "content": "Updated grammar note."
}
```

**Response `200 OK`**: full updated card object
**Response `404 Not Found`**: card does not exist
**Response `400 Bad Request`**: validation failure

---

### Delete Card

```
DELETE /api/cards/{id}
```

**Response `204 No Content`**: card deleted
**Response `404 Not Found`**: card does not exist

---

## Render Endpoint (Anki Integration)

```
GET /render/{id}
```

Returns a complete HTML fragment for display inside Anki's webview. The response is styled
with inline CSS so it renders correctly without external stylesheets.

**Response `200 OK`**:
- `Content-Type: text/html; charset=UTF-8`
- Body: rendered HTML fragment (no `<html>`/`<head>`/`<body>` wrappers — Anki injects this
  into its own card DOM)

**Response `404 Not Found`**:
- `Content-Type: text/html; charset=UTF-8`
- Body: `<p>Card not found.</p>`

**CORS**: This endpoint allows `Origin: null` (Anki webview) and `http://localhost:3000`.

---

## CORS Policy Summary

| Endpoint           | Allowed Origins                       |
|--------------------|---------------------------------------|
| `GET /api/**`      | `http://localhost:3000`               |
| `POST /api/**`     | `http://localhost:3000`               |
| `PUT /api/**`      | `http://localhost:3000`               |
| `DELETE /api/**`   | `http://localhost:3000`               |
| `GET /render/**`   | `http://localhost:3000`, `null`       |
