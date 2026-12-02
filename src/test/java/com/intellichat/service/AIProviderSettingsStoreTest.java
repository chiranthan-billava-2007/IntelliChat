package com.intellichat.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AIProviderSettingsStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void missingFileYieldsNothingToLoad() {
        AIProviderSettingsStore store = new AIProviderSettingsStore(tempDir.resolve("settings.properties"));
        assertTrue(store.load().isEmpty());
    }

    @Test
    void savedModelIdentifierAndEndpointRoundTripWithoutApiKey() throws Exception {
        AIProviderSettingsStore store = new AIProviderSettingsStore(tempDir.resolve("nested/settings.properties"));
        AIProviderConfig config = new AIProviderConfig(AIProviderConfig.ProviderType.GEMINI,
                "secret-key-value", AIProviderConfig.GEMINI_ENDPOINT, "gemini-2.5-pro", 0.5);

        store.save(config);

        String onDisk = Files.readString(store.getFile());
        assertFalse(onDisk.contains("secret-key-value"), "API key must never be written to disk");

        Optional<AIProviderConfig> loaded = store.load();
        assertTrue(loaded.isPresent());
        assertEquals(AIProviderConfig.ProviderType.GEMINI, loaded.get().getProviderType());
        assertEquals("gemini-2.5-pro", loaded.get().getModel());
        assertEquals(AIProviderConfig.GEMINI_ENDPOINT, loaded.get().getEndpointUrl());
        assertEquals(0.5, loaded.get().getTemperature(), 1e-9);
        assertFalse(loaded.get().hasApiKey());
    }

    @Test
    void resavingReplacesThePreviousModelIdentifier() throws Exception {
        AIProviderSettingsStore store = new AIProviderSettingsStore(tempDir.resolve("settings.properties"));
        store.save(AIProviderConfig.gemini("k"));
        store.save(new AIProviderConfig(AIProviderConfig.ProviderType.GEMINI, "", AIProviderConfig.GEMINI_ENDPOINT, "gemini-custom", 0.7));
        assertEquals("gemini-custom", store.load().orElseThrow().getModel());
    }

    @Test
    void invalidSavedSettingsAreIgnored() throws Exception {
        Path file = tempDir.resolve("settings.properties");
        Files.writeString(file, "provider=NOT_A_PROVIDER\nendpoint=https://x\nmodel=m\n");
        assertTrue(new AIProviderSettingsStore(file).load().isEmpty());

        Files.writeString(file, "provider=GEMINI\nendpoint=\nmodel=gemini-2.5-flash\n");
        assertTrue(new AIProviderSettingsStore(file).load().isEmpty());
    }
}
