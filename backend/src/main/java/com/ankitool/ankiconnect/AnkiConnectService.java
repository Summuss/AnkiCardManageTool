package com.ankitool.ankiconnect;

import com.ankitool.model.Card;
import com.ankitool.model.GeneralCard;
import com.ankitool.model.SyncState;
import com.ankitool.model.VocabularyCard;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnkiConnectService {

    private final AnkiConnectClient client;
    private final AnkiConnectSettingsService settingsService;
    private final AnkiAccountSyncTracker accountSyncTracker;

    @Autowired
    public AnkiConnectService(AnkiConnectClient client,
                              AnkiConnectSettingsService settingsService,
                              AnkiAccountSyncTracker accountSyncTracker) {
        this.client = client;
        this.settingsService = settingsService;
        this.accountSyncTracker = accountSyncTracker;
    }

    AnkiConnectService(AnkiConnectClient client, AnkiConnectSettingsService settingsService) {
        this(client, settingsService, null);
    }

    public Card syncUpsert(Card card) {
        AnkiConnectSettings settings = settingsService.current();
        Card synced = syncUpsert(card, settings);
        if (synced.getSyncState() == SyncState.SYNCED) {
            requestAccountSync(settings);
        }
        return synced;
    }

    public Card syncUpsert(Card card, AnkiConnectSettings settings) {
        try {
            Map<String, String> fields = fieldsFor(card);
            if (card.getAnkiNoteId() == null) {
                card.setAnkiNoteId(client.addNote(settings, fields, tagsFor(card)));
            } else {
                client.updateNoteFields(settings, card.getAnkiNoteId(), fields);
            }
            card.setSyncState(SyncState.SYNCED);
        } catch (AnkiConnectException ex) {
            card.setSyncState(ex.isUnreachable() ? SyncState.PENDING : SyncState.FAILED);
        }
        return card;
    }

    public void deleteNote(Long ankiNoteId) {
        AnkiConnectSettings settings = settingsService.current();
        deleteNote(ankiNoteId, settings);
        requestAccountSync(settings);
    }

    public void deleteNote(Long ankiNoteId, AnkiConnectSettings settings) {
        client.deleteNotes(settings, List.of(ankiNoteId));
    }

    private void requestAccountSync(AnkiConnectSettings settings) {
        if (accountSyncTracker != null) {
            accountSyncTracker.requestSync(settings);
        }
    }

    private Map<String, String> fieldsFor(Card card) {
        Map<String, String> fields = new LinkedHashMap<>();
        if (card instanceof VocabularyCard vc) {
            fields.put("Spelling", text(vc.getSpelling()));
            fields.put("Reading", text(vc.getReading()));
            fields.put("PitchAccent", text(vc.getPitchAccent()));
            fields.put("Definition", text(vc.getDefinition()));
            fields.put("Examples", String.join("\n", vc.getExamples()));
            fields.put("WordClass", text(vc.getWordClass()));
        } else if (card instanceof GeneralCard gc) {
            fields.put("Spelling", "");
            fields.put("Reading", "");
            fields.put("PitchAccent", "");
            fields.put("Definition", text(gc.getContent()));
            fields.put("Examples", "");
            fields.put("WordClass", "");
        }
        fields.put("CardId", text(card.getId()));
        return fields;
    }

    private List<String> tagsFor(Card card) {
        return card.getTags() == null
                ? List.of()
                : card.getTags().stream()
                        .filter(tag -> tag != null && !tag.isBlank())
                        .sorted(Comparator.naturalOrder())
                        .collect(ArrayList::new, ArrayList::add, ArrayList::addAll);
    }

    private String text(String value) {
        return value == null ? "" : value;
    }
}
