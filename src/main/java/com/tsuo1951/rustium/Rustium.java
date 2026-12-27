package com.tsuo1951.rustium;

import com.mojang.logging.LogUtils;
import com.tsuo1951.rustium.memory.MemoryPool;
import com.tsuo1951.rustium.rust.RustLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(Rustium.MOD_ID)
public final class Rustium {
    public static final String MOD_ID = "rustium";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Rustium() {
        RustLoader.initialize();

        if (MemoryPool.initialize()) {
            LOGGER.info("[Rustium] Rust memory pool initialized");
        } else {
            LOGGER.warn("[Rustium] Memory pool disabled");
        }

        MinecraftForge.EVENT_BUS.addListener(this::onServerStopped);
    }

    private void onServerStopped(ServerStoppedEvent event) {
        MemoryPool.trim();
    }
}
