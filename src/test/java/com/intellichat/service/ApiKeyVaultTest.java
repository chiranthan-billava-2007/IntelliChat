package com.intellichat.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ApiKeyVaultTest {

    private static final String KEY = "test-key-7f3a9c";

    /** Simulates secret-tool: stores secrets in memory and honours the same argument layout. */
    static class FakeSecretTool implements ApiKeyVault.CommandRunner {
        final Map<String, String> secrets = new HashMap<>();
        final List<List<String>> commands = new java.util.ArrayList<>();
        int storeExitCode = 0;

        @Override
        public ApiKeyVault.Result run(List<String> command, Map<String, String> env, byte[] stdin) {
            commands.add(command);
            String sub = command.get(1);
            String account = command.get(command.size() - 1);
            switch (sub) {
                case "lookup" -> {
                    String value = secrets.get(account);
                    return value == null
                            ? new ApiKeyVault.Result(1, new byte[0], "")
                            : new ApiKeyVault.Result(0, value.getBytes(StandardCharsets.UTF_8), "");
                }
                case "store" -> {
                    if (storeExitCode != 0) return new ApiKeyVault.Result(storeExitCode, new byte[0], "Cannot reach keyring");
                    secrets.put(account, new String(stdin, StandardCharsets.UTF_8));
                    return new ApiKeyVault.Result(0, new byte[0], "");
                }
                case "clear" -> {
                    secrets.remove(account);
                    return new ApiKeyVault.Result(0, new byte[0], "");
                }
                default -> throw new IllegalStateException("unexpected " + sub);
            }
        }
    }

    @Test
    void savedKeyIsRetrievedAndNeverAppearsOnTheCommandLine() throws IOException {
        FakeSecretTool tool = new FakeSecretTool();
        ApiKeyVault vault = ApiKeyVault.secretService(tool);

        vault.save(AIProviderConfig.ProviderType.GEMINI, KEY);

        assertEquals(Optional.of(KEY), vault.read(AIProviderConfig.ProviderType.GEMINI));
        for (List<String> command : tool.commands) {
            assertFalse(String.join(" ", command).contains(KEY), "key must not be an argument: " + command);
        }
    }

    @Test
    void keysAreStoredPerProvider() throws IOException {
        ApiKeyVault vault = ApiKeyVault.secretService(new FakeSecretTool());
        vault.save(AIProviderConfig.ProviderType.GEMINI, "gemini-test-value");
        vault.save(AIProviderConfig.ProviderType.GROQ, "groq-test-value");
        assertEquals("gemini-test-value", vault.read(AIProviderConfig.ProviderType.GEMINI).orElseThrow());
        assertEquals("groq-test-value", vault.read(AIProviderConfig.ProviderType.GROQ).orElseThrow());
        assertTrue(vault.read(AIProviderConfig.ProviderType.OPENAI).isEmpty());
    }

    @Test
    void replacingAKeyReturnsTheNewValue() throws IOException {
        ApiKeyVault vault = ApiKeyVault.secretService(new FakeSecretTool());
        vault.save(AIProviderConfig.ProviderType.GEMINI, "old-test-value");
        vault.save(AIProviderConfig.ProviderType.GEMINI, "new-test-value");
        assertEquals("new-test-value", vault.read(AIProviderConfig.ProviderType.GEMINI).orElseThrow());
    }

    @Test
    void removingAKeyDeletesItAndRemovingMissingKeyIsHarmless() throws IOException {
        ApiKeyVault vault = ApiKeyVault.secretService(new FakeSecretTool());
        vault.save(AIProviderConfig.ProviderType.GEMINI, KEY);
        vault.delete(AIProviderConfig.ProviderType.GEMINI);
        assertTrue(vault.read(AIProviderConfig.ProviderType.GEMINI).isEmpty());
        assertDoesNotThrow(() -> vault.delete(AIProviderConfig.ProviderType.GEMINI));
    }

    @Test
    void failedSaveReportsAnErrorWithoutTheKey() {
        FakeSecretTool tool = new FakeSecretTool();
        tool.storeExitCode = 1;
        ApiKeyVault vault = ApiKeyVault.secretService(tool);
        IOException ex = assertThrows(IOException.class, () -> vault.save(AIProviderConfig.ProviderType.GEMINI, KEY));
        assertTrue(ex.getMessage().contains("Cannot reach keyring"));
        assertFalse(ex.getMessage().contains(KEY));
    }

    @Test
    void emptyKeysAreRejected() {
        ApiKeyVault vault = ApiKeyVault.secretService(new FakeSecretTool());
        assertThrows(IOException.class, () -> vault.save(AIProviderConfig.ProviderType.GEMINI, "   "));
    }

    @Test
    void missingHelperProgramMeansUnsupported() {
        ApiKeyVault vault = ApiKeyVault.secretService((command, env, stdin) -> {
            throw new IOException("Cannot run program \"secret-tool\"");
        });
        assertFalse(vault.isSupported());
        assertNotNull(vault.limitationMessage());
        assertTrue(vault.read(AIProviderConfig.ProviderType.GEMINI).isEmpty());
        assertThrows(IOException.class, () -> vault.save(AIProviderConfig.ProviderType.GEMINI, KEY));
    }

    @Test
    void unsupportedPlatformVaultNeverStoresAnything() {
        ApiKeyVault vault = ApiKeyVault.unsupported();
        assertFalse(vault.isSupported());
        assertTrue(vault.read(AIProviderConfig.ProviderType.GEMINI).isEmpty());
        assertThrows(IOException.class, () -> vault.save(AIProviderConfig.ProviderType.GEMINI, KEY));
    }

    @Test
    void windowsScriptPassesTheKeyOnStdinAndTheAccountInTheEnvironment() throws IOException {
        List<String> seenCommand = new java.util.ArrayList<>();
        Map<String, String>[] seenEnv = new Map[1];
        byte[][] seenStdin = new byte[1][];
        ApiKeyVault vault = ApiKeyVault.windowsCredentialManager((command, env, stdin) -> {
            seenCommand.addAll(command);
            seenEnv[0] = env;
            seenStdin[0] = stdin;
            return new ApiKeyVault.Result(0, new byte[0], "");
        });

        vault.save(AIProviderConfig.ProviderType.GEMINI, KEY);

        assertEquals("provider-gemini", seenEnv[0].get("INTELLICHAT_ACCOUNT"));
        assertEquals(KEY, new String(seenStdin[0], StandardCharsets.UTF_8));
        assertFalse(String.join(" ", seenCommand).contains(KEY), "key must not appear in the command line");
    }
}
