package com.intellichat.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Persists the provider, endpoint, model and temperature chosen in API Settings so they survive restarts.
 * The API key is deliberately NOT written to disk; it is read from environment variables at startup.
 */
public class AIProviderSettingsStore {

    private static final Logger LOGGER = Logger.getLogger(AIProviderSettingsStore.class.getName());
    private static final String FILE_NAME = "provider-settings.properties";

    private static final String KEY_PROVIDER = "provider";
    private static final String KEY_ENDPOINT = "endpoint";
    private static final String KEY_MODEL = "model";
    private static final String KEY_TEMPERATURE = "temperature";

    private final Path file;

    public AIProviderSettingsStore(Path file) {
        this.file = file;
    }

    /** Default location: ~/.intellichat/provider-settings.properties */
    public static AIProviderSettingsStore defaultStore() {
        return new AIProviderSettingsStore(
                Paths.get(System.getProperty("user.home"), ".intellichat", FILE_NAME));
    }

    public Path getFile() {
        return file;
    }

    /**
     * Returns the saved configuration (with an empty API key), or empty if nothing usable is saved.
     */
    public Optional<AIProviderConfig> load() {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            props.load(in);
            String providerName = props.getProperty(KEY_PROVIDER, "").trim();
            AIProviderConfig.ProviderType type = AIProviderConfig.ProviderType.valueOf(providerName);
            String endpoint = props.getProperty(KEY_ENDPOINT, "");
            String model = props.getProperty(KEY_MODEL, "");
            double temperature = Double.parseDouble(props.getProperty(KEY_TEMPERATURE, "0.7"));
            if (type != AIProviderConfig.ProviderType.MOCK
                    && AIProviderConfig.validationError(type, endpoint, model) != null) {
                LOGGER.warning("Ignoring saved provider settings that fail validation: " + file);
                return Optional.empty();
            }
            return Optional.of(new AIProviderConfig(type, "", endpoint, model, temperature));
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Saved provider settings are unreadable: " + file, e);
            return Optional.empty();
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not read provider settings: " + file, e);
            return Optional.empty();
        }
    }

    /** Writes the provider, endpoint, model and temperature. The API key is never written. */
    public void save(AIProviderConfig config) throws IOException {
        Properties props = new Properties();
        props.setProperty(KEY_PROVIDER, config.getProviderType().name());
        props.setProperty(KEY_ENDPOINT, config.getEndpointUrl());
        props.setProperty(KEY_MODEL, config.getModel());
        props.setProperty(KEY_TEMPERATURE, Double.toString(config.getTemperature()));

        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try (OutputStream out = Files.newOutputStream(file)) {
            props.store(out, "IntelliChat API provider settings (API keys are not stored here)");
        }
    }
}
