package com.tsuo1951.rustcore;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import org.slf4j.Logger;

@Mod(RustCore.MOD_ID)
public final class RustCore {
    public static final String MOD_ID = "rustcore";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean NATIVE_AVAILABLE = NativeLoader.load();

    public RustCore() {
        MinecraftForge.EVENT_BUS.addListener(NoiseBenchmark::register);
        if (NATIVE_AVAILABLE) {
            LOGGER.info("RustCore: biblioteca nativa carregada");
        } else {
            LOGGER.warn("RustCore: biblioteca nativa indisponível, usando somente Java");
        }
    }

    public static boolean isNativeAvailable() {
        return NATIVE_AVAILABLE;
    }
}
