package com.tsuo1951.rustcore;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.io.IOException;
import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.nio.file.Files;
import java.nio.file.Path;

public final class MemoryReport {
    private MemoryReport() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rustcore")
                .then(Commands.literal("memory").executes(MemoryReport::run)));
    }

    private static int run(CommandContext<CommandSourceStack> context) {
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        MemoryUsage nonHeap = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
        long direct = 0;
        for (BufferPoolMXBean pool : ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class)) {
            direct += pool.getMemoryUsed();
        }
        String result = String.format(
                "Heap usado: %d MB | reservado: %d MB | máximo: %d MB%nNon-heap: %d MB | buffers diretos/mapeados: %d MB%nProcesso (RSS): %s",
                megabytes(heap.getUsed()), megabytes(heap.getCommitted()), megabytes(heap.getMax()),
                megabytes(nonHeap.getUsed()), megabytes(direct), processMemory());
        context.getSource().sendSuccess(() -> Component.literal(result), false);
        RustCore.log(result);
        return 1;
    }

    private static long megabytes(long bytes) {
        return bytes / (1024 * 1024);
    }

    private static String processMemory() {
        try {
            for (String line : Files.readAllLines(Path.of("/proc/self/status"))) {
                if (line.startsWith("VmRSS:")) {
                    return Long.parseLong(line.replaceAll("\\D", "")) / 1024 + " MB";
                }
            }
        } catch (IOException | NumberFormatException e) {
            return "indisponível";
        }
        return "indisponível";
    }
}
