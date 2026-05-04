package com.ankitool.controller;

import com.ankitool.ankiconnect.AnkiConnectReconciler;
import com.ankitool.ankiconnect.AnkiConnectSettings;
import com.ankitool.ankiconnect.AnkiConnectSettingsRequest;
import com.ankitool.ankiconnect.AnkiConnectSettingsService;
import com.ankitool.ankiconnect.AnkiConnectStatus;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/anki-connect")
public class AnkiConnectController {

    private final AnkiConnectSettingsService settingsService;
    private final AnkiConnectReconciler reconciler;

    public AnkiConnectController(AnkiConnectSettingsService settingsService, AnkiConnectReconciler reconciler) {
        this.settingsService = settingsService;
        this.reconciler = reconciler;
    }

    @GetMapping("/settings")
    public AnkiConnectSettings settings() {
        return settingsService.current();
    }

    @PostMapping("/settings")
    public AnkiConnectSettings saveSettings(@Valid @RequestBody AnkiConnectSettingsRequest request) {
        return settingsService.save(request);
    }

    @GetMapping("/status")
    public AnkiConnectStatus status() {
        return reconciler.currentStatus();
    }

    @PostMapping("/sync-now")
    public ResponseEntity<AnkiConnectStatus> syncNow() {
        AnkiConnectStatus status = reconciler.syncNow();
        return ResponseEntity
                .status(status.reachable() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .body(status);
    }
}
