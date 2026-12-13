package br.local.navega.config;

import java.nio.file.Files;
import java.nio.file.Path;

public final class AppConfig {
    public static final int PAGE_SIZE = 200;

    private AppConfig() {
    }

    public static String resolveDefaultDbPath() {
        String property = System.getProperty("navega.db");
        if (property != null && !property.isBlank()) {
            return Path.of(property).toAbsolutePath().normalize().toString();
        }
        String env = System.getenv("NAVEGA_DB");
        if (env != null && !env.isBlank()) {
            return Path.of(env).toAbsolutePath().normalize().toString();
        }

        Path cwd = Path.of(System.getProperty("user.dir"));
        Path[] candidates = {
            cwd.resolve("triagem_hd.db"),
            cwd.resolve("../triagem_hd.db"),
            cwd.resolve("../../triagem_hd.db"),
            cwd.resolve("../../../triagem_hd.db")
        };
        for (Path candidate : candidates) {
            if (Files.exists(candidate)) {
                return candidate.toAbsolutePath().normalize().toString();
            }
        }
        return cwd.resolve("triagem_hd.db").toAbsolutePath().normalize().toString();
    }
}
