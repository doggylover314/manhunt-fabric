package net.reysen.manhunt.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import net.reysen.manhunt.Manhunt;
import net.reysen.manhunt.logic.Settings;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Reads and writes {@code config/manhunt.json}. */
public final class SettingsStore {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();

	private final Path file;

	public SettingsStore(Path file) {
		this.file = file;
	}

	public static SettingsStore defaultStore() {
		return new SettingsStore(FabricLoader.getInstance().getConfigDir().resolve("manhunt.json"));
	}

	public Settings load() {
		if (!Files.exists(file)) {
			Settings fresh = new Settings();
			save(fresh);
			return fresh;
		}
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			Settings loaded = GSON.fromJson(reader, Settings.class);
			return loaded == null ? new Settings() : loaded.sanitize();
		} catch (IOException | JsonParseException e) {
			Manhunt.LOGGER.warn("Could not read {}, using defaults: {}", file, e.getMessage());
			return new Settings();
		}
	}

	public void save(Settings settings) {
		try {
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(settings, writer);
			}
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			Manhunt.LOGGER.warn("Could not save {}: {}", file, e.getMessage());
		}
	}
}
