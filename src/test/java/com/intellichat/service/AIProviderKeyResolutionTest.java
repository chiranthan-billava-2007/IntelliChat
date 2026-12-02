package com.intellichat.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AIProviderKeyResolutionTest {

    @TempDir
    Path tempDir;

    private AIProviderSettingsStore savedGemini() throws IOException {
        AIProviderSettingsStore store = new AIProviderSettingsStore(tempDir.resolve("settings.properties"));
        store.save(AIProviderConfig.gemini(""));
        return store;
    }

    private static ApiKeyVault vaultHolding(String key) throws IOException {
        ApiKeyVaultTest.FakeSecretTool tool = new ApiKeyVaultTest.FakeSecretTool();
        ApiKeyVault vault = ApiKeyVault.secretService(tool);
        if (key != null) vault.save(AIProviderConfig.ProviderType.GEMINI, key);
        return vault;
    }

    private static java.util.function.UnaryOperator<String> env(Map<String, String> values) {
        return values::get;
    }

    @Test
    void environmentVariableTakesPrecedenceOverSavedKey() throws IOException {
        AIProviderConfig config = AIProviderConfig.resolveStartup(savedGemini(), vaultHolding("saved-test-value"),
                env(Map.of("GEMINI_API_KEY", "env-test-value")));
        assertEquals("env-test-value", config.getApiKey());
        assertEquals(AIProviderConfig.ProviderType.GEMINI, config.getProviderType());
    }

    @Test
    void savedKeyIsUsedWhenNoEnvironmentVariableIsSet() throws IOException {
        AIProviderConfig config = AIProviderConfig.resolveStartup(savedGemini(), vaultHolding("saved-test-value"),
                env(Map.of()));
        assertEquals("saved-test-value", config.getApiKey());
    }

    @Test
    void savedProviderWithoutAnyKeyIsReturnedWithoutSilentFallback() throws IOException {
        AIProviderConfig config = AIProviderConfig.resolveStartup(savedGemini(), vaultHolding(null), env(Map.of()));
        assertEquals(AIProviderConfig.ProviderType.GEMINI, config.getProviderType());
        assertFalse(config.hasApiKey());
    }

    @Test
    void localProvidersNeverTouchTheCredentialStore() throws IOException {
        AIProviderSettingsStore store = new AIProviderSettingsStore(tempDir.resolve("local.properties"));
        store.save(AIProviderConfig.ollama());
        ApiKeyVault explodingVault = ApiKeyVault.secretService((command, envMap, stdin) -> {
            throw new AssertionError("local providers must not read the credential store");
        });
        AIProviderConfig config = AIProviderConfig.resolveStartup(store, explodingVault, env(Map.of()));
        assertEquals(AIProviderConfig.ProviderType.OLLAMA, config.getProviderType());
        assertFalse(config.hasApiKey());
    }

    @Test
    void openRouterKeyComesFromItsOwnEnvironmentVariable() {
        assertEquals("or-test-value", AIProviderConfig.environmentApiKeyFor(AIProviderConfig.ProviderType.OPENROUTER,
                env(Map.of("OPENROUTER_API_KEY", "or-test-value"))));
        assertNull(AIProviderConfig.environmentApiKeyFor(AIProviderConfig.ProviderType.OPENROUTER,
                env(Map.of("GEMINI_API_KEY", "gemini-test-value"))));
    }

    @Test
    void environmentKeyLookupCoversProviderSpecificThenGeneralVariables() {
        assertEquals("general", AIProviderConfig.environmentApiKeyFor(AIProviderConfig.ProviderType.GEMINI,
                env(Map.of("INTELLICHAT_API_KEY", "general"))));
        assertEquals("specific", AIProviderConfig.environmentApiKeyFor(AIProviderConfig.ProviderType.GEMINI,
                env(Map.of("GEMINI_API_KEY", "specific", "INTELLICHAT_API_KEY", "general"))));
        assertNull(AIProviderConfig.environmentApiKeyFor(AIProviderConfig.ProviderType.GEMINI, env(Map.of())));
    }
}
