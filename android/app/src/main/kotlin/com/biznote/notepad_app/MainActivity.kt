package com.biznote.notepad_app

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

/**
 * Hosts the `com.biznote.notepad_app/power` MethodChannel used by
 * `AndroidPowerService` (Dart) to keep the persistent location/beacon service
 * alive on aggressive OEM ROMs (TS07 head units, MIUI/EMUI/ColorOS, …):
 *
 *  - `isIgnoringBatteryOptimizations` — is the app already exempt from Doze?
 *  - `requestIgnoreBatteryOptimizations` — pop the system exemption dialog.
 *  - `openAutoStartSettings` — best-effort jump to the OEM "auto-start" page
 *    (there is no public API for it, so we try the known component names and
 *    fall back to the app's details screen).
 *
 * Every method is defensive: a missing activity or an old API level returns a
 * safe value instead of crashing, because tracking must degrade gracefully on
 * the cheapest hardware.
 */
class MainActivity : FlutterActivity() {
    private val channelName = "com.biznote.notepad_app/power"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            channelName,
        ).setMethodCallHandler { call, result ->
            when (call.method) {
                "isIgnoringBatteryOptimizations" ->
                    result.success(isIgnoringBatteryOptimizations())
                "requestIgnoreBatteryOptimizations" ->
                    result.success(requestIgnoreBatteryOptimizations())
                "openAutoStartSettings" ->
                    result.success(openAutoStartSettings())
                else -> result.notImplemented()
            }
        }
    }

    /** True when the app is already whitelisted from battery optimizations. */
    private fun isIgnoringBatteryOptimizations(): Boolean {
        val powerManager =
            getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(packageName)
    }

    /**
     * Shows the system "allow this app to ignore battery optimization?" dialog.
     * Returns false if it was already granted or the intent could not be shown.
     */
    private fun requestIgnoreBatteryOptimizations(): Boolean {
        if (isIgnoringBatteryOptimizations()) return false
        return try {
            @Suppress("BatteryLife")
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName"),
            )
            startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            // Some ROMs hide the dialog; fall back to the generic list so the
            // user can at least find the toggle by hand.
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                true
            } catch (e2: ActivityNotFoundException) {
                false
            }
        }
    }

    /**
     * Best-effort jump to the OEM "auto-start" / "startup manager" screen. No
     * public API exposes it, so we try the component names shipped by the major
     * Chinese OEMs (the TS07 units are usually MTK AOSP, but the same ROMs show
     * up rebranded), and fall back to the app's own details page.
     */
    private fun openAutoStartSettings(): Boolean {
        for (component in autoStartComponents) {
            try {
                val intent = Intent().apply {
                    this.component = component
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
                return true
            } catch (e: Exception) {
                // Not this OEM — try the next candidate.
            }
        }
        return openAppDetailsSettings()
    }

    private fun openAppDetailsSettings(): Boolean {
        return try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"),
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    private val autoStartComponents: List<ComponentName> = listOf(
        // Xiaomi / MIUI
        ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        // Huawei / EMUI
        ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        ),
        ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.optimize.process.ProtectActivity",
        ),
        // Oppo / ColorOS
        ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        ),
        ComponentName(
            "com.oppo.safe",
            "com.oppo.safe.permission.startup.StartupAppListActivity",
        ),
        // Vivo / FuntouchOS
        ComponentName(
            "com.vivo.permissionmanager",
            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        ),
        // Letv
        ComponentName(
            "com.letv.android.letvsafe",
            "com.letv.android.letvsafe.AutobootManageActivity",
        ),
        // Samsung (device care)
        ComponentName(
            "com.samsung.android.lool",
            "com.samsung.android.sm.ui.battery.BatteryActivity",
        ),
    )
}
