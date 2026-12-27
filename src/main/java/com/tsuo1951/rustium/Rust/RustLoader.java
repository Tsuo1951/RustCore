package com.tsuo1951.rustium.rust;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

public final class RustLoader {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean available;
    private static boolean initialized;

    private RustLoader() {}

    public static synchronized void initialize() {
        if (initialized) return;
        initialized = true;

        try {
            System.loadLibrary("rustium");

            if (RustBridge.version() != 1) {
                LOGGER.warn("[Rustium] Incompatible Rust ABI");
                return;
            }

            available = true;
            LOGGER.info("[Rustium] Rust backend initialized");
        } catch (UnsatisfiedLinkError | SecurityException e) {
            LOGGER.warn("[Rustium] Rust backend unavailable", e);
        }
    }

    public static boolean isAvailable() {
        return available;
    }
}
