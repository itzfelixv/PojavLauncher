package net.kdt.pojavlaunch.vulkan;

import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.utils.FileUtils;
import net.kdt.pojavlaunch.utils.ZipUtils;
import net.kdt.pojavlaunch.vulkan.driver.AdrenoDriver;
import net.kdt.pojavlaunch.vulkan.driver.BuiltinDriver;
import net.kdt.pojavlaunch.vulkan.driver.Driver;

import org.apache.commons.io.IOUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/**
 * AdrenoTools driver package manager.
 */
public class DriverManager {
    private static final String METADATA_FILENAME = "meta.json";
    public static final String TAG = "DriverManager";
    public static final BuiltinDriver DEFAULT_DRIVER = new BuiltinDriver();
    private static Boolean supported = null;

    private DriverManager() {}

    private static File getPackagesPath() {
        // Must be in the app's executable data directory (/sdcard/... is noexec)
        return new File(Tools.DIR_DATA, "vulkan-drivers");
    }

    /**
     * Checks if custom Vulkan drivers are supported on the current device (API 28+).
     */
    public static boolean isSupportedByDevice() {
        return supported == null
                ? (supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
                : supported;
    }

    /**
     * Loads and returns the preferred driver, falling back to Built-in Turnip on failure.
     */
    public static Driver getPreferredDriver() {
        Driver driver = LauncherPreferences.PREF_VULKAN_DRIVER == null
                ? DEFAULT_DRIVER
                : loadDriver(LauncherPreferences.PREF_VULKAN_DRIVER);
        if (driver == null) {
            Log.e(TAG, "Failed to load preferred driver package " + LauncherPreferences.PREF_VULKAN_DRIVER);
            return DEFAULT_DRIVER;
        }
        return driver;
    }

    /**
     * Checks whether the given driver is currently selected.
     */
    public static boolean isPreferredDriver(Driver driver) {
        String pkg = getPreferredDriverHash();
        if (pkg == null && (driver == null || driver instanceof BuiltinDriver)) {
            return true;
        }
        if (pkg != null && driver != null) {
            return pkg.equals(driver.getHash());
        }
        return false;
    }

    public static String getPreferredDriverHash() {
        return LauncherPreferences.PREF_VULKAN_DRIVER;
    }

    public static String getPreferredDriverLibraryPath() {
        Driver driver = getPreferredDriver();
        if (driver instanceof BuiltinDriver) return driver.getMainLibrary();
        File path = new File(getPackagesPath(), driver.getHash() + "/" + driver.getMainLibrary());
        if (path.exists()) return path.getAbsolutePath();

        Log.e(TAG, "Unable to resolve Vulkan library: path " + path.getAbsolutePath() + " does not exist");
        return DEFAULT_DRIVER.getMainLibrary();
    }

    public static String getPreferredDriverRootPath() {
        File root = getDriverRoot(getPreferredDriver());
        return root != null ? root.getAbsolutePath() : null;
    }

    /**
     * Sets the preferred Vulkan driver in preferences.
     */
    public static void setPreferredDriver(Driver driver) {
        if (driver == null || driver instanceof BuiltinDriver) driver = DEFAULT_DRIVER;
        LauncherPreferences.PREF_VULKAN_DRIVER = driver.getHash();
        if (LauncherPreferences.DEFAULT_PREF != null) {
            LauncherPreferences.DEFAULT_PREF.edit()
                    .putString("customVulkanDriver", LauncherPreferences.PREF_VULKAN_DRIVER)
                    .apply();
        }
    }

    /**
     * Returns the extraction directory of a custom driver, or null for Built-in Turnip.
     */
    public static File getDriverRoot(Driver driver) {
        if (driver == null || driver instanceof BuiltinDriver) return null;
        String hash = driver.getHash();
        if (hash == null) return null;
        File root = new File(getPackagesPath(), hash);
        return (root.exists() && root.isDirectory()) ? root : null;
    }

    private static boolean ensureRootExists() {
        return FileUtils.ensureDirectorySilently(getPackagesPath());
    }

    public static List<String> getDriverPaths() {
        File packagesPath = getPackagesPath();
        if (!packagesPath.exists()) return Collections.emptyList();
        File[] dirs = packagesPath.listFiles(File::isDirectory);
        if (dirs == null) return Collections.emptyList();
        List<String> packages = new ArrayList<>();
        for (File dir : dirs) {
            if (new File(dir, METADATA_FILENAME).exists()) {
                packages.add(dir.getName());
            }
        }
        return packages;
    }

    /**
     * Lists the built-in driver followed by all installed custom drivers.
     */
    public static List<Driver> getDrivers() {
        List<Driver> drivers = new ArrayList<>();
        drivers.add(DEFAULT_DRIVER);
        File packagesPath = getPackagesPath();
        if (!packagesPath.exists()) return drivers;
        File[] dirs = packagesPath.listFiles(File::isDirectory);
        if (dirs == null) return drivers;
        for (File dir : dirs) {
            File metadata = new File(dir, METADATA_FILENAME);
            if (!metadata.exists()) continue;
            AdrenoDriver driver = AdrenoDriver.fromJson(metadata);
            if (driver != null) drivers.add(driver);
        }
        return drivers;
    }

    public static boolean driverExists(String hash) {
        if (hash == null) return false;
        File packagesPath = getPackagesPath();
        return packagesPath.exists() && new File(packagesPath, hash + "/" + METADATA_FILENAME).exists();
    }

    public static AdrenoDriver loadDriver(String hash) {
        if (hash == null) return null;
        File metadata = new File(getPackagesPath(), hash + "/" + METADATA_FILENAME);
        if (!metadata.exists()) return null;
        return AdrenoDriver.fromJson(metadata);
    }

    /**
     * Validates that the zip file contains a valid meta.json.
     */
    public static boolean validateDriver(File path) {
        try (ZipFile zf = new ZipFile(path);
             InputStream is = ZipUtils.getEntryStream(zf, METADATA_FILENAME)) {
            return AdrenoDriver.fromJson(is) != null;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Validates an input stream containing a driver zip package.
     * @return driver hash if valid, or null if invalid
     */
    public static String validateDriver(InputStream stream) {
        try (ZipInputStream zip = new ZipInputStream(stream)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (METADATA_FILENAME.equals(entry.getName())) {
                    AdrenoDriver driver = AdrenoDriver.fromJson(zip);
                    return driver != null ? driver.getHash() : null;
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean hasSafeZipEntries(ZipFile zf, File installPath) throws IOException {
        String destCanonical = installPath.getCanonicalPath() + File.separator;
        Enumeration<? extends ZipEntry> entries = zf.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory()) continue;
            File target = new File(installPath, entry.getName());
            if (!target.getCanonicalPath().startsWith(destCanonical)) {
                Log.e(TAG, "Rejected unsafe zip entry: " + entry.getName());
                return false;
            }
        }
        return true;
    }

    /**
     * Installs a custom driver zip from a local file.
     */
    public static AdrenoDriver installDriver(File path, boolean overwrite) {
        if (!ensureRootExists()) {
            Log.e(TAG, "Unable to create vulkan-drivers directory");
            return null;
        }
        try (ZipFile zf = new ZipFile(path)) {
            AdrenoDriver driver;
            try (InputStream metaStream = ZipUtils.getEntryStream(zf, METADATA_FILENAME)) {
                driver = AdrenoDriver.fromJson(metaStream);
            }
            if (driver == null) {
                Log.e(TAG, "Invalid driver metadata in " + path.getAbsolutePath());
                return null;
            }
            if (zf.getEntry(driver.getMainLibrary()) == null) {
                Log.e(TAG, "Driver library " + driver.getMainLibrary() + " missing from zip");
                return null;
            }
            String hash = driver.getHash();
            File installPath = new File(getPackagesPath(), hash);
            if (!hasSafeZipEntries(zf, installPath)) {
                return null;
            }
            if (driverExists(hash)) {
                if (!overwrite) {
                    Log.w(TAG, "Driver package already installed and overwrite is not requested");
                    return null;
                }
                removeDriver(hash);
            }
            ZipUtils.zipExtract(zf, "", installPath);
            Log.i(TAG, "Installed driver package " + driver.getName() + " into " + installPath.getAbsolutePath());
            return driver;
        } catch (Exception e) {
            Log.e(TAG, "Malformed driver package file at " + path.getAbsolutePath(), e);
            return null;
        }
    }

    /**
     * Installs a custom driver zip from a SAF content Uri.
     */
    public static AdrenoDriver installDriver(Context context, Uri uri, boolean overwrite) {
        if (context == null || uri == null) return null;
        File tempFile = null;
        try {
            FileUtils.ensureDirectory(Tools.DIR_CACHE);
            tempFile = File.createTempFile("vkdriver_", ".zip", Tools.DIR_CACHE);
            try (InputStream in = context.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(tempFile)) {
                if (in == null) return null;
                IOUtils.copy(in, out);
            }
            return installDriver(tempFile, overwrite);
        } catch (Exception e) {
            Log.e(TAG, "Failed to install driver from URI: " + uri, e);
            return null;
        } finally {
            if (tempFile != null && tempFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                tempFile.delete();
            }
        }
    }

    /**
     * Deletes an installed custom driver by its hash directory name.
     */
    public static boolean removeDriver(String name) {
        if (name == null) return false;
        File packagesPath = getPackagesPath();
        if (!packagesPath.exists()) return false;
        File path = new File(packagesPath, name);
        if (!path.isDirectory()) return false;
        try {
            org.apache.commons.io.FileUtils.deleteDirectory(path);
            if (name.equals(getPreferredDriverHash())) {
                setPreferredDriver(null);
            }
            return true;
        } catch (IOException e) {
            Log.e(TAG, "Unable to remove driver package " + name, e);
            return false;
        }
    }
}
