package com.intellichat.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Stores provider API keys in the operating system's credential store, never in plaintext files.
 * <ul>
 *   <li>Linux: Secret Service (GNOME Keyring, KWallet via Secret Service) through the {@code secret-tool} CLI.</li>
 *   <li>Windows: Windows Credential Manager through PowerShell and advapi32 (CredWrite/CredRead/CredDelete).</li>
 * </ul>
 * Secrets are passed to helper processes on stdin only, never as command-line arguments, and are never logged.
 * When no supported store is available the vault reports itself unsupported and callers must use environment variables.
 */
public class ApiKeyVault {

    static final String SERVICE_NAME = "intellichat";
    private static final long PROCESS_TIMEOUT_SECONDS = 20;

    /** Runs an external command. Abstracted so tests can exercise the protocol without touching a real keyring. */
    @FunctionalInterface
    interface CommandRunner {
        Result run(List<String> command, Map<String, String> env, byte[] stdin) throws IOException;
    }

    record Result(int exitCode, byte[] stdout, String stderr) {}

    private final String backendName;
    private final CommandRunner runner;
    private final List<String> lookupPrefix;
    private final List<String> storePrefix;
    private final List<String> clearPrefix;

    private ApiKeyVault(String backendName, CommandRunner runner,
                        List<String> lookupPrefix, List<String> storePrefix, List<String> clearPrefix) {
        this.backendName = backendName;
        this.runner = runner;
        this.lookupPrefix = lookupPrefix;
        this.storePrefix = storePrefix;
        this.clearPrefix = clearPrefix;
    }

    /** Linux Secret Service backend using {@code secret-tool}. */
    static ApiKeyVault secretService(CommandRunner runner) {
        return new ApiKeyVault("Linux Secret Service (secret-tool)", runner,
                List.of("secret-tool", "lookup", "service", SERVICE_NAME, "account"),
                List.of("secret-tool", "store", "--label=IntelliChat API key", "service", SERVICE_NAME, "account"),
                List.of("secret-tool", "clear", "service", SERVICE_NAME, "account"));
    }

    /** Windows Credential Manager backend. Account names become generic credential target names. */
    static ApiKeyVault windowsCredentialManager(CommandRunner runner) {
        return new ApiKeyVault("Windows Credential Manager", runner,
                List.of("__windows_read__"), List.of("__windows_write__"), List.of("__windows_delete__"));
    }

    /** Returns the vault for the current operating system, or an unsupported vault if none exists. */
    public static ApiKeyVault forCurrentPlatform() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("linux")) {
            return secretService(ProcessRunner.INSTANCE);
        }
        if (os.contains("windows")) {
            return windowsCredentialManager(ProcessRunner.INSTANCE);
        }
        return unsupported();
    }

    static ApiKeyVault unsupported() {
        return new ApiKeyVault("None", (cmd, env, in) -> { throw new IOException("No supported credential store on this platform."); },
                List.of(), List.of(), List.of());
    }

    public String getBackendName() {
        return backendName;
    }

    /**
     * True when this platform has a credential store and its helper program can be started.
     */
    public boolean isSupported() {
        if (lookupPrefix.isEmpty()) {
            return false;
        }
        try {
            // Any completed run means the helper exists; a missing helper fails with IOException.
            if (lookupPrefix.get(0).startsWith("__windows")) {
                WindowsScripts.read(runner, "probe");
            } else {
                runner.run(with(lookupPrefix, "probe"), Map.of(), new byte[0]);
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Explains why saving to the credential store is unavailable, for display to the user. */
    public String limitationMessage() {
        if (isSupported()) {
            return null;
        }
        return "The system credential store is not available here. On Linux, install 'libsecret-tools' and run a "
                + "Secret Service provider (e.g. GNOME Keyring). Otherwise, set the API key as an environment variable.";
    }

    /** Looks up the saved key for a provider. Returns empty if none is saved or the store is unavailable. */
    public Optional<String> read(AIProviderConfig.ProviderType type) {
        if (lookupPrefix.isEmpty()) return Optional.empty();
        String account = accountFor(type);
        try {
            if (lookupPrefix.get(0).startsWith("__windows")) {
                return WindowsScripts.read(runner, account);
            }
            Result result = runner.run(with(lookupPrefix, account), Map.of(), new byte[0]);
            if (result.exitCode() != 0) {
                return Optional.empty();
            }
            String key = new String(result.stdout(), StandardCharsets.UTF_8).trim();
            return key.isEmpty() ? Optional.empty() : Optional.of(key);
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /** Saves (or replaces) the key for a provider. The key is sent on stdin and is never logged. */
    public void save(AIProviderConfig.ProviderType type, String apiKey) throws IOException {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IOException("API key is empty.");
        }
        if (lookupPrefix.isEmpty()) {
            throw new IOException(limitationMessage());
        }
        String account = accountFor(type);
        byte[] secret = apiKey.trim().getBytes(StandardCharsets.UTF_8);
        if (lookupPrefix.get(0).startsWith("__windows")) {
            WindowsScripts.write(runner, account, secret);
            return;
        }
        Result result = runner.run(with(storePrefix, account), Map.of(), secret);
        if (result.exitCode() != 0) {
            throw new IOException("Could not save the key to " + backendName + ": " + safeDetail(result.stderr()));
        }
    }

    /** Removes the saved key for a provider. Removing a key that is not saved is not an error. */
    public void delete(AIProviderConfig.ProviderType type) throws IOException {
        if (lookupPrefix.isEmpty()) return;
        String account = accountFor(type);
        if (lookupPrefix.get(0).startsWith("__windows")) {
            WindowsScripts.delete(runner, account);
            return;
        }
        Result result = runner.run(with(clearPrefix, account), Map.of(), new byte[0]);
        if (result.exitCode() != 0 && !safeDetail(result.stderr()).isEmpty()) {
            throw new IOException("Could not remove the saved key from " + backendName + ": " + safeDetail(result.stderr()));
        }
    }

    /** Account name used for a provider, e.g. "provider-gemini". Contains no secret material. */
    static String accountFor(AIProviderConfig.ProviderType type) {
        return "provider-" + type.name().toLowerCase(Locale.ROOT);
    }

    private static List<String> with(List<String> prefix, String account) {
        List<String> cmd = new java.util.ArrayList<>(prefix);
        cmd.add(account);
        return cmd;
    }

    /** Keeps error text short and single-line; helper stderr never contains the secret because it is sent on stdin. */
    private static String safeDetail(String stderr) {
        if (stderr == null) return "";
        String first = stderr.strip().lines().findFirst().orElse("");
        return first.length() > 200 ? first.substring(0, 200) + "..." : first;
    }

    /** Starts real helper processes. */
    private enum ProcessRunner implements CommandRunner {
        INSTANCE;

        @Override
        public Result run(List<String> command, Map<String, String> env, byte[] stdin) throws IOException {
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.environment().putAll(env);
            Process process = builder.start();
            try (OutputStream out = process.getOutputStream()) {
                out.write(stdin);
            }
            ByteArrayOutputStream stdout = new ByteArrayOutputStream();
            ByteArrayOutputStream stderr = new ByteArrayOutputStream();
            Thread errReader = new Thread(() -> copyQuietly(process.getErrorStream(), stderr));
            errReader.setDaemon(true);
            errReader.start();
            copyQuietly(process.getInputStream(), stdout);
            try {
                if (!process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    throw new IOException("Credential store did not respond in time.");
                }
                errReader.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while using the credential store.", e);
            }
            return new Result(process.exitValue(), stdout.toByteArray(),
                    stderr.toString(StandardCharsets.UTF_8));
        }

        private static void copyQuietly(InputStream in, ByteArrayOutputStream out) {
            try (in) {
                in.transferTo(out);
            } catch (IOException ignored) {
                // Output is best effort; the exit code decides success.
            }
        }
    }

    /**
     * PowerShell scripts for Windows Credential Manager. The script is passed with -EncodedCommand, and the
     * secret is written to stdin and read inside PowerShell, so it never appears on the command line.
     */
    static final class WindowsScripts {

        private static final String TYPES = """
                using System;
                using System.Runtime.InteropServices;
                public static class IntelliChatCred {
                    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
                    public struct CREDENTIAL {
                        public int Flags; public int Type; public string TargetName; public string Comment;
                        public long LastWritten; public int CredentialBlobSize; public IntPtr CredentialBlob;
                        public int Persist; public int AttributeCount; public IntPtr Attributes;
                        public string TargetAlias; public string UserName;
                    }
                    [DllImport("advapi32.dll", EntryPoint = "CredWriteW", CharSet = CharSet.Unicode, SetLastError = true)]
                    public static extern bool CredWrite(ref CREDENTIAL credential, int flags);
                    [DllImport("advapi32.dll", EntryPoint = "CredReadW", CharSet = CharSet.Unicode, SetLastError = true)]
                    public static extern bool CredRead(string target, int type, int flags, out IntPtr credential);
                    [DllImport("advapi32.dll", EntryPoint = "CredDeleteW", CharSet = CharSet.Unicode, SetLastError = true)]
                    public static extern bool CredDelete(string target, int type, int flags);
                    [DllImport("advapi32.dll")]
                    public static extern void CredFree(IntPtr credential);
                }
                """;

        private static final String PREAMBLE = "$ErrorActionPreference = 'Stop'\n"
                + "Add-Type -TypeDefinition @'\n" + TYPES + "'@\n"
                + "$target = 'IntelliChat/' + $env:INTELLICHAT_ACCOUNT\n";

        private static final String READ_BODY = """
                $ptr = [IntPtr]::Zero
                if ([IntelliChatCred]::CredRead($target, 1, 0, [ref]$ptr)) {
                    $cred = [System.Runtime.InteropServices.Marshal]::PtrToStructure($ptr, [type][IntelliChatCred+CREDENTIAL])
                    $bytes = New-Object byte[] $cred.CredentialBlobSize
                    [System.Runtime.InteropServices.Marshal]::Copy($cred.CredentialBlob, $bytes, 0, $bytes.Length)
                    [IntelliChatCred]::CredFree($ptr)
                    $text = [System.Text.Encoding]::UTF8.GetString($bytes)
                    [Console]::Out.Write($text)
                    exit 0
                }
                exit 1
                """;

        private static final String WRITE_BODY = """
                $secret = [Console]::In.ReadToEnd().Trim()
                $bytes = [System.Text.Encoding]::UTF8.GetBytes($secret)
                $blob = [System.Runtime.InteropServices.Marshal]::AllocHGlobal($bytes.Length)
                [System.Runtime.InteropServices.Marshal]::Copy($bytes, 0, $blob, $bytes.Length)
                $cred = New-Object IntelliChatCred+CREDENTIAL
                $cred.Type = 1
                $cred.Persist = 2
                $cred.TargetName = $target
                $cred.UserName = 'IntelliChat'
                $cred.CredentialBlobSize = $bytes.Length
                $cred.CredentialBlob = $blob
                $ok = [IntelliChatCred]::CredWrite([ref]$cred, 0)
                [System.Runtime.InteropServices.Marshal]::FreeHGlobal($blob)
                if ($ok) { exit 0 }
                exit 2
                """;

        private static final String DELETE_BODY = """
                [IntelliChatCred]::CredDelete($target, 1, 0) | Out-Null
                exit 0
                """;

        static Optional<String> read(CommandRunner runner, String account) throws IOException {
            Result result = runPowerShell(runner, PREAMBLE + READ_BODY, account, new byte[0]);
            if (result.exitCode() != 0) return Optional.empty();
            String key = new String(result.stdout(), StandardCharsets.UTF_8).trim();
            return key.isEmpty() ? Optional.empty() : Optional.of(key);
        }

        static void write(CommandRunner runner, String account, byte[] secret) throws IOException {
            Result result = runPowerShell(runner, PREAMBLE + WRITE_BODY, account, secret);
            if (result.exitCode() != 0) {
                throw new IOException("Could not save the key to Windows Credential Manager (exit " + result.exitCode() + ").");
            }
        }

        static void delete(CommandRunner runner, String account) throws IOException {
            runPowerShell(runner, PREAMBLE + DELETE_BODY, account, new byte[0]);
        }

        private static Result runPowerShell(CommandRunner runner, String script, String account, byte[] stdin) throws IOException {
            String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            // The account travels in the environment, so the command line stays constant.
            List<String> command = List.of("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded);
            return runner.run(command, Map.of("INTELLICHAT_ACCOUNT", account), stdin);
        }
    }
}
