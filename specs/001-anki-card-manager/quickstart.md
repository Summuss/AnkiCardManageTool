# Quickstart: Anki Card Management Tool

**Date**: 2026-05-01

## Prerequisites

- Docker & Docker Compose (for MongoDB)
- JDK 17+ and Maven 3.9+ (for backend)
- Node.js 20+ and npm (for frontend)

---

## 1. Start MongoDB

```bash
# from repo root
docker compose up -d
```

MongoDB listens on `localhost:27017`, database `ankitool`. Data persists in a Docker volume.

To stop: `docker compose down`
To wipe data: `docker compose down -v`

---

## 2. Start the Backend

```bash
cd backend
mvn spring-boot:run
```

Backend listens on `http://localhost:8080`.

Verify: `curl http://localhost:8080/api/cards` should return `[]`.

---

## 3. Start the Frontend

```bash
cd frontend
npm install   # first time only
npm start
```

Frontend opens at `http://localhost:3000`.

---

## 4. Configure Anki (one-time setup per card type)

Anki must be configured to fetch card content from the backend. Do this once per card type
inside Anki's card template editor.

### Steps

1. Open Anki → **Tools → Manage Note Types → Add** (or choose an existing type).
2. Create a note type with a field named **`Card ID`** (this stores the MongoDB document ID).
3. Open **Cards…** to edit the template. Replace the Front Template with:

```html
<div id="card-content">読み込み中...</div>
<script>
  // Fetch the rendered HTML from the backend using the card's MongoDB ID
  fetch('http://localhost:8080/render/{{Card ID}}')
    .then(function(response) { return response.text(); })
    .then(function(html) {
      document.getElementById('card-content').innerHTML = html;
    })
    .catch(function() {
      document.getElementById('card-content').innerText = 'Error loading card.';
    });
</script>
```

4. Set the Back Template to whatever you prefer (e.g., reveal answer on flip).
5. When adding cards in Anki, paste the MongoDB document ID into the `Card ID` field.
   The ID is shown in the web app's card detail view.

### Anki network permission (AnkiDroid / AnkiMobile)
On desktop Anki this works out of the box. On mobile, the backend must be reachable from the
device (use your machine's LAN IP instead of `localhost`).

---

## 5. Using the Web App

| Action | How |
|--------|-----|
| View all cards | Open `http://localhost:3000` |
| Filter by type | Use the type selector on the card list |
| Create a card | Click **New Card**, choose type, fill fields, save |
| Edit a card | Click a card in the list, then **Edit** |
| Delete a card | Open card detail, click **Delete** |
| Get the card ID | Shown in the card detail view — copy it into Anki's `Card ID` field |

---

## 6. Verify the Render Endpoint

```bash
# Replace <id> with a real card ID from the web app
curl http://localhost:8080/render/<id>
```

Should return an HTML fragment. If it returns `<p>Card not found.</p>`, the ID is wrong.
