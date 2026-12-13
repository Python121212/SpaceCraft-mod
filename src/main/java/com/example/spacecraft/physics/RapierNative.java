package com.example.spacecraft.physics;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Small JNI surface for the bundled Rapier 3D simulation. */
public final class RapierNative {
    private static final Logger LOGGER = Logger.getLogger("SpaceCraft/Rapier");
    private static final AtomicBoolean LOADED = new AtomicBoolean(false);

    private RapierNative() {
    }

    public static synchronized void load() {
        if (LOADED.get()) {
            return;
        }

        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String resource;
        String fileName;
        if (os.contains("win") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            resource = "/natives/windows-x86_64/spacecraft_rapier.dll";
            fileName = "spacecraft_rapier.dll";
        } else if (isAndroidRuntime() && (arch.equals("aarch64") || arch.equals("arm64"))) {
            resource = "/natives/android-arm64/libspacecraft_rapier.so";
            fileName = "libspacecraft_rapier.so";
        } else {
            throw new UnsatisfiedLinkError("SpaceCraft Rapier does not have a native build for " + os + "/" + arch
                    + ". Supported targets: Windows x86_64 and Android arm64-v8a.");
        }

        try (InputStream input = RapierNative.class.getResourceAsStream(resource)) {
            if (input == null) {
                throw new UnsatisfiedLinkError("Missing bundled Rapier library: " + resource);
            }
            Path directory = Files.createTempDirectory("spacecraft-rapier-");
            directory.toFile().deleteOnExit();
            Path library = directory.resolve(fileName);
            Files.copy(input, library, StandardCopyOption.REPLACE_EXISTING);
            library.toFile().deleteOnExit();
            System.load(library.toAbsolutePath().toString());
            LOADED.set(true);
            LOGGER.info("Loaded Rapier native backend for " + os + "/" + arch);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not extract the SpaceCraft Rapier native library", exception);
        }
    }

    private static boolean isAndroidRuntime() {
        String vm = System.getProperty("java.vm.name", "").toLowerCase(Locale.ROOT);
        String runtime = System.getProperty("java.runtime.name", "").toLowerCase(Locale.ROOT);
        String vendor = System.getProperty("java.vm.vendor", "").toLowerCase(Locale.ROOT);
        return vm.contains("dalvik") || vm.contains("android") || runtime.contains("android")
                || vendor.contains("android") || System.getenv("ANDROID_ROOT") != null
                || System.getenv("ANDROID_DATA") != null;
    }

    public static boolean isLoaded() {
        return LOADED.get();
    }

    public static native long createBody(float centerX, float centerY, float centerZ, float[] localColliderBoxes, float density);

    public static native void destroyBody(long bodyId);

    public static native void step();

    public static native float[] getPose(long bodyId);

    public static native void applyImpulse(long bodyId, float x, float y, float z);

    /** Replaces the static world colliders near a body. Each box is center xyz followed by half extents xyz. */
    public static native void setEnvironment(long bodyId, float[] boxes);
}
