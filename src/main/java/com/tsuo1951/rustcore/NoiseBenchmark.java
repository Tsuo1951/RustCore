package com.tsuo1951.rustcore;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class NoiseBenchmark {
    private static final int SIZE = 64;
    private static final double STEP = 0.137;
    private static final long SEED = 12345L;
    private static final int ROUNDS = 20;

    private NoiseBenchmark() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rustcore")
                .then(Commands.literal("noise").executes(NoiseBenchmark::run)));
    }

    private static int run(CommandContext<CommandSourceStack> context) {
        if (!RustCore.isNativeAvailable()) {
            context.getSource().sendFailure(Component.literal("Native indisponível"));
            return 0;
        }

        RandomSource random = RandomSource.create(SEED);
        double xo = random.nextDouble() * 256.0;
        double yo = random.nextDouble() * 256.0;
        double zo = random.nextDouble() * 256.0;
        byte[] permutation = new byte[256];
        for (int i = 0; i < 256; i++) {
            permutation[i] = (byte) i;
        }
        for (int i = 0; i < 256; i++) {
            int j = random.nextInt(256 - i);
            byte value = permutation[i];
            permutation[i] = permutation[i + j];
            permutation[i + j] = value;
        }

        ImprovedNoise vanilla = new ImprovedNoise(RandomSource.create(SEED));
        double[] javaValues = new double[SIZE * SIZE * SIZE];
        double[] rustValues = new double[javaValues.length];
        long javaTime = 0;
        long rustTime = 0;

        for (int round = 0; round < ROUNDS * 2; round++) {
            long start = System.nanoTime();
            fillJava(vanilla, javaValues);
            long middle = System.nanoTime();
            fill(permutation, xo, yo, zo, STEP, SIZE, rustValues);
            long end = System.nanoTime();
            if (round >= ROUNDS) {
                javaTime += middle - start;
                rustTime += end - middle;
            }
        }

        int differences = 0;
        for (int i = 0; i < javaValues.length; i++) {
            if (Double.doubleToLongBits(javaValues[i]) != Double.doubleToLongBits(rustValues[i])) {
                differences++;
            }
        }

        String result = String.format("Java: %.3f ms | Rust: %.3f ms | diferenças: %d",
                javaTime / 1e6 / ROUNDS, rustTime / 1e6 / ROUNDS, differences);
        context.getSource().sendSuccess(() -> Component.literal(result), false);
        return 1;
    }

    private static void fillJava(ImprovedNoise noise, double[] out) {
        int index = 0;
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    out[index++] = noise.noise(x * STEP, y * STEP, z * STEP);
                }
            }
        }
    }

    private static native void fill(byte[] permutation, double xo, double yo, double zo,
                                    double step, int size, double[] out);
}
