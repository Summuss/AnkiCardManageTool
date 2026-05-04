// api.js — centralises all HTTP calls to the Spring Boot backend.
// Every function uses fetch() and returns the parsed JSON response.
// Import these helpers in page components instead of writing fetch() calls inline.
// Base URL: http://localhost:8080/api/cards (backend running locally)

const API_ROOT = 'http://192.168.3.3:8080/api';
const BASE_URL = `${API_ROOT}/cards`;
const TAGS_URL = `${API_ROOT}/tags`;
const DICTIONARY_URL = `${API_ROOT}/dictionary`;
const ANKI_CONNECT_URL = `${API_ROOT}/anki-connect`;
const RENDER_ROOT = API_ROOT.replace('/api', '') + '/render';

export function renderUrl(id, face) {
    return `${RENDER_ROOT}/${id}/${face}`
}

async function parseJsonOrThrow(response) {
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(data.message || `Request failed with status ${response.status}`);
    }
    return data;
}

// Fetch all cards. Pass a type string ("VOCABULARY" or "GENERAL") to filter by type,
// or a search string to do a case-insensitive substring search, or both.
// Omit both arguments (or pass undefined) to get every card.
export async function listCards(type, search) {
    const params = new URLSearchParams();
    if (type) params.append('type', type);
    if (search && search.trim()) params.append('search', search.trim());
    const query = params.toString();
    const response = await fetch(query ? `${BASE_URL}?${query}` : BASE_URL);
    return response.json();
}

// Fetch all existing tag names (sorted alphabetically) from the backend.
// Used by TagInput.jsx to populate autocomplete suggestions on mount.
export async function listTags() {
    const response = await fetch(TAGS_URL);
    return response.json();
}

// Fetch one card by its MongoDB document ID.
export async function getCard(id) {
    const response = await fetch(`${BASE_URL}/${id}`);
    return response.json();
}

// Create a new card. payload must include a "type" field so the backend
// can deserialize it into the correct subclass (VocabularyCard or GeneralCard).
//
// v2 API contract (feature 002): VocabularyCard payloads now send
//   definition: string   (singular — one meaning per card, FR-001)
// instead of the former
//   definitions: string[]
// The shape is determined by VocabularyForm.jsx; this function passes it through as-is.
export async function createCard(payload) {
    const response = await fetch(BASE_URL, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
    });
    return response.json();
}

// Replace an existing card's data. id is the MongoDB document ID.
export async function updateCard(id, payload) {
    const response = await fetch(`${BASE_URL}/${id}`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
    });
    return response.json();
}

// Delete a card permanently. The backend returns 204 No Content so there is
// nothing to parse — this function returns undefined on success.
export async function deleteCard(id) {
    await fetch(`${BASE_URL}/${id}`, { method: 'DELETE' });
}

// Build the URL for fetching one aspect's audio bytes from the backend.
// Used by the inline play buttons in VocabularyForm — the AudioPlayButton component
// receives this URL string and feeds it directly to a HTML5 Audio element.
//
// aspect must be one of:
//   "spelling"
//   "definition"
//   "example/<index>"   (zero-based, e.g. "example/0", "example/1", ...)
//
// The backend endpoint is implemented by AudioFetchController and returns
// 200 with the raw audio bytes + correct Content-Type, 404 audio_not_found
// when the aspect has no stored clip, or 400 for malformed aspects.
export function audioUrl(cardId, aspect) {
    return `${BASE_URL}/${cardId}/audio/${aspect}`
}

// Trigger re-generation of missing audio for a vocabulary card.
// POSTs to /api/cards/{id}/regenerate-audio and returns the updated card object
// (including the refreshed audioStatus and hasMissingAudio fields).
// Use case: TTS was unreachable at last save; user clicks "Regenerate audio" to retry.
export async function regenerateAudio(id) {
    const response = await fetch(`${BASE_URL}/${id}/regenerate-audio`, {
        method: 'POST',
    });
    return response.json();
}

// Live dictionary search. The browser talks only to the Spring backend proxy,
// never directly to api.mojidict.com, so CORS and Moji's verbose response shape
// stay behind the backend contract.
export async function searchDictionary(text, options = {}) {
    const params = new URLSearchParams({ text });
    const response = await fetch(`${DICTIONARY_URL}/search?${params.toString()}`, {
        signal: options.signal,
    });
    return parseJsonOrThrow(response);
}

// Fetch the projected detail view-model for one dictionary search result.
// Returns { wordId, spelling, reading, pitchAccent, definitions[] }.
export async function getWordDetail(wordId, options = {}) {
    const response = await fetch(`${DICTIONARY_URL}/words/${encodeURIComponent(wordId)}`, {
        signal: options.signal,
    });
    return parseJsonOrThrow(response);
}

// Fetch the runtime Anki Connect settings used by the backend sync layer.
// The backend returns defaults when the singleton settings document does not exist yet.
export async function getAnkiConnectSettings() {
    const response = await fetch(`${ANKI_CONNECT_URL}/settings`);
    return parseJsonOrThrow(response);
}

// Save the singleton Anki Connect settings document.
export async function saveAnkiConnectSettings(payload) {
    const response = await fetch(`${ANKI_CONNECT_URL}/settings`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
    });
    return parseJsonOrThrow(response);
}

// Return the latest cached reachability and pending-count status.
export async function getAnkiConnectStatus() {
    const response = await fetch(`${ANKI_CONNECT_URL}/status`);
    return parseJsonOrThrow(response);
}

// Trigger a reconciliation pass. A 503 still carries a useful status body, so
// callers receive it instead of losing pending counts behind an exception.
export async function syncAnkiNow() {
    const response = await fetch(`${ANKI_CONNECT_URL}/sync-now`, { method: 'POST' });
    const data = await response.json().catch(() => ({}));
    if (!response.ok && response.status !== 503) {
        throw new Error(data.message || `Request failed with status ${response.status}`);
    }
    return data;
}
