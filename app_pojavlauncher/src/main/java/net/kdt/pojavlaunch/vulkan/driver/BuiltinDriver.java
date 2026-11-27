package net.kdt.pojavlaunch.vulkan.driver;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.utils.GLInfoUtils;

import java.io.File;

public final class BuiltinDriver implements Driver {
    public static final String DRIVER_LIB = "libvulkan_freedreno.so";

    @Override
    public String getName() {
        return "Built-in";
    }

    @Override
    public String getMainLibrary() {
        return deviceHasDriver() ? DRIVER_LIB : null;
    }

    @Override
    public String getHash() {
        return null;
    }

    public static boolean deviceHasDriver() {
        return GLInfoUtils.getGlInfo().isAdreno() && new File(Tools.NATIVE_LIB_DIR, DRIVER_LIB).exists();
    }
}
