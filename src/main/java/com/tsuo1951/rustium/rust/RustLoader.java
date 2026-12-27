package com.tsuo1951.rustium.rust;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;

public final class RustLoader {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int ABI = 2;
    private static volatile boolean available;
    private static boolean attempted;

    private RustLoader() {}

    public static boolean isAvailable() {
        return available;
    }

    public static synchronized void initialize() {
        if (attempted) return;
        attempted = true;
        String target = "unknown";
        try {
            if (!Boolean.parseBoolean(System.getProperty("rustium.enabled", "true"))) {
                LOG.info("[Rustium] Rust disabled by configuration");
                return;
            }
            target = target();
            if (target == null) {
                LOG.info("[Rustium] Unsupported platform {}/{}. Using Java",
                        System.getProperty("os.name"), System.getProperty("os.arch"));
                return;
            }
            loadBundled(target);
            int actual = RustBridge.version();
            if (actual != ABI) {
                LOG.warn("[Rustium] JNI ABI {} expected {}, using Java", actual, ABI);
                return;
            }
            available = true;
            LOG.info("[Rustium] Loaded {} (JNI ABI {})", target, ABI);
        } catch (IOException | LinkageError | RuntimeException failure) {
            LOG.warn("[Rustium] Could not load {}. Using Java", target, failure);
        }
    }

    private static String target() {
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        boolean android = os.contains("android")
                || System.getProperty("java.runtime.name", "").toLowerCase(Locale.ROOT).contains("android")
                || System.getProperty("pojav.path.minecraft") != null
                || (System.getenv("ANDROID_ROOT") != null && System.getenv("ANDROID_DATA") != null)
                || System.getProperty("os.version", "").toLowerCase(Locale.ROOT).startsWith("android");
        if (android) {
            return switch (arch) {
                case "aarch64", "arm64", "arm64-v8a" -> "aarch64-linux-android";
                default -> null;
            };
        }
        if (os.equals("linux") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            return "x86_64-unknown-linux-gnu";
        }
        return null;
    }

    private static void loadBundled(String target) throws IOException {
        String resource = "/natives/" + target + "/librustium.so";
        try (InputStream input = RustLoader.class.getResourceAsStream(resource)) {
            if (input == null) throw new IOException("Missing JAR resource " + resource);
            Path root = Path.of(System.getProperty("java.io.tmpdir")).toRealPath();
            if (target.equals("aarch64-linux-android")
                    && !(root.startsWith("/data/user") || root.startsWith("/data/data")
                    || root.startsWith("/data/user_de"))) {
                throw new IOException("Expected Android app-private temp directory, got " + root);
            }
            Path dir = Files.createTempDirectory(root, "rustium-",
                    PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            Path file = dir.resolve("librustium.so");
            try {
                try (OutputStream out = Files.newOutputStream(file,
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                    input.transferTo(out);
                }
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("r--------"));
                System.load(file.toString());
            } finally {
                // Linux and Android keep loaded mappings alive after unlink.
                try {
                    Files.deleteIfExists(file);
                    Files.deleteIfExists(dir);
                } catch (IOException | SecurityException e) {
                    LOG.debug("[Rustium] Could not remove temporary library", e);
                }
            }
        }
    }
}
