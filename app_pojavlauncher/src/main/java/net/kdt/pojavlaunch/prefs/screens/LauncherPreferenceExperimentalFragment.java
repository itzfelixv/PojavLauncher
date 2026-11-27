package net.kdt.pojavlaunch.prefs.screens;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.SwitchPreference;

import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.utils.GLInfoUtils;
import net.kdt.pojavlaunch.vulkan.DriverManager;
import net.kdt.pojavlaunch.vulkan.driver.AdrenoDriver;
import net.kdt.pojavlaunch.vulkan.driver.BuiltinDriver;
import net.kdt.pojavlaunch.vulkan.driver.Driver;

import java.util.ArrayList;
import java.util.List;

public class LauncherPreferenceExperimentalFragment extends LauncherPreferenceFragment {
    private final ActivityResultLauncher<String> mDriverImportLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onDriverImportPicked);

    @Override
    public void onCreatePreferences(Bundle b, String str) {
        addPreferencesFromResource(R.xml.pref_experimental);
        boolean isAdreno = GLInfoUtils.getGlInfo().isAdreno();

        requirePreference("freedrenoSysmem", SwitchPreference.class).setVisible(isAdreno);
        requirePreference("ubwcWorkaround", SwitchPreference.class).setVisible(isAdreno);

        Preference customDriverPref = requirePreference("customVulkanDriverPref");
        customDriverPref.setVisible(isAdreno);
        if (isAdreno) {
            updateVulkanDriverSummary();
            customDriverPref.setOnPreferenceClickListener(preference -> {
                showDriverSelectionDialog();
                return true;
            });
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (GLInfoUtils.getGlInfo().isAdreno()) {
            updateVulkanDriverSummary();
        }
    }

    private void updateVulkanDriverSummary() {
        Preference customDriverPref = findPreference("customVulkanDriverPref");
        if (customDriverPref == null) return;
        Driver preferred = DriverManager.getPreferredDriver();
        if (preferred instanceof BuiltinDriver) {
            customDriverPref.setSummary(R.string.vulkan_driver_default);
        } else {
            customDriverPref.setSummary(formatDriverLabel(preferred));
        }
    }

    private String formatDriverLabel(Driver driver) {
        if (driver instanceof BuiltinDriver) {
            return getString(R.string.vulkan_driver_default);
        }
        if (driver instanceof AdrenoDriver) {
            AdrenoDriver adrenoDriver = (AdrenoDriver) driver;
            if (Tools.isValidString(adrenoDriver.driverVersion)) {
                return adrenoDriver.getName() + " (" + adrenoDriver.driverVersion + ")";
            }
        }
        return driver.getName();
    }

    private void showDriverSelectionDialog() {
        Context context = getContext();
        if (context == null) return;

        List<Driver> drivers = DriverManager.getDrivers();
        String[] labels = new String[drivers.size()];
        int checkedItem = 0;
        List<Driver> customDrivers = new ArrayList<>();
        for (int i = 0; i < drivers.size(); i++) {
            Driver driver = drivers.get(i);
            labels[i] = formatDriverLabel(driver);
            if (DriverManager.isPreferredDriver(driver)) {
                checkedItem = i;
            }
            if (!(driver instanceof BuiltinDriver)) {
                customDrivers.add(driver);
            }
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(R.string.preference_vulkan_driver_title)
                .setSingleChoiceItems(labels, checkedItem, (dialog, which) -> {
                    DriverManager.setPreferredDriver(drivers.get(which));
                    updateVulkanDriverSummary();
                    dialog.dismiss();
                })
                .setPositiveButton(R.string.vulkan_driver_import, (dialog, which) ->
                        mDriverImportLauncher.launch("application/zip"))
                .setNegativeButton(android.R.string.cancel, null);

        if (!customDrivers.isEmpty()) {
            builder.setNeutralButton(R.string.vulkan_driver_delete, (dialog, which) ->
                    showDeleteDriverDialog(customDrivers));
        }
        builder.show();
    }

    private void showDeleteDriverDialog(List<Driver> customDrivers) {
        Context context = getContext();
        if (context == null) return;

        String[] labels = new String[customDrivers.size()];
        for (int i = 0; i < customDrivers.size(); i++) {
            labels[i] = formatDriverLabel(customDrivers.get(i));
        }

        new AlertDialog.Builder(context)
                .setTitle(R.string.vulkan_driver_delete)
                .setItems(labels, (dialog, which) -> {
                    Driver target = customDrivers.get(which);
                    PojavApplication.sExecutorService.execute(() -> {
                        DriverManager.removeDriver(target.getHash());
                        Tools.runOnUiThread(() -> {
                            if (isAdded()) {
                                updateVulkanDriverSummary();
                            }
                        });
                    });
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void onDriverImportPicked(Uri uri) {
        if (uri == null) return;
        Context context = getContext();
        if (context == null) return;
        Context appContext = context.getApplicationContext();

        PojavApplication.sExecutorService.execute(() -> {
            AdrenoDriver installed = DriverManager.installDriver(appContext, uri, true);
            Tools.runOnUiThread(() -> {
                if (installed != null) {
                    DriverManager.setPreferredDriver(installed);
                    if (isAdded()) {
                        updateVulkanDriverSummary();
                    }
                    Toast.makeText(appContext, R.string.vulkan_driver_import_success, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(appContext, R.string.vulkan_driver_import_failed, Toast.LENGTH_LONG).show();
                }
            });
        });
    }
}
