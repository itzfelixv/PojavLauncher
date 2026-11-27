package net.kdt.pojavlaunch.vulkan.driver;

import android.util.Log;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.vulkan.DriverManager;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * AdrenoTools package driver metadata model.
 */
public class AdrenoDriver implements Driver {
    public String name;
    public String description;
    public String author;
    public String driverVersion;
    public String libraryName;
    public int schemaVersion;
    public int minApi;

    protected AdrenoDriver() {}

    public AdrenoDriver(String name, String description, String author, String driverVersion, String libraryName, int schemaVersion, int minApi) {
        this.name = name;
        this.description = description;
        this.author = author;
        this.driverVersion = driverVersion;
        this.libraryName = libraryName;
        this.schemaVersion = schemaVersion;
        this.minApi = minApi;
    }

    private static boolean isValid(AdrenoDriver driver) {
        return driver != null && Tools.isValidString(driver.name) && Tools.isValidString(driver.libraryName);
    }

    public static AdrenoDriver fromJson(File metadata) {
        try (FileReader reader = new FileReader(metadata)) {
            AdrenoDriver adrenoDriver = Tools.GLOBAL_GSON.fromJson(reader, AdrenoDriver.class);
            return isValid(adrenoDriver) ? adrenoDriver : null;
        } catch (Exception e) {
            Log.i(DriverManager.TAG, "Failed to read metadata from " + metadata.getAbsolutePath() + "!", e);
            return null;
        }
    }

    public static AdrenoDriver fromJson(InputStream is) throws IOException {
        InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8);
        AdrenoDriver adrenoDriver = Tools.GLOBAL_GSON.fromJson(reader, AdrenoDriver.class);
        return isValid(adrenoDriver) ? adrenoDriver : null;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getMainLibrary() {
        return libraryName;
    }

    @Override
    public String getHash() {
        String to = name + "::" + (author != null ? author : "");
        return UUID.nameUUIDFromBytes(to.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
