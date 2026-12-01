package com.industria.monitor.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class LocalEnvironment {

	private LocalEnvironment() {}

	public static String resolve(
			String systemProperty, String environmentVariable, String defaultValue) throws IOException {
		String value = nonBlank(System.getProperty(systemProperty));
		if (value != null) {
			return value;
		}
		value = nonBlank(System.getenv(environmentVariable));
		if (value != null) {
			return value;
		}
		return load().getProperty(environmentVariable, defaultValue);
	}

	public static void applyToSystemProperties() throws IOException {
		Properties local = load();
		for (String key : local.stringPropertyNames()) {
			if (nonBlank(System.getProperty(key)) == null && nonBlank(System.getenv(key)) == null) {
				System.setProperty(key, local.getProperty(key));
			}
		}
	}

	private static Properties load() throws IOException {
		Properties properties = new Properties();
		Path envFile = Path.of(".env");
		if (Files.isRegularFile(envFile)) {
			try (Reader reader = Files.newBufferedReader(envFile, StandardCharsets.UTF_8)) {
				properties.load(reader);
			}
		}
		return properties;
	}

	private static String nonBlank(String value) {
		return value == null || value.isBlank() ? null : value;
	}
}
