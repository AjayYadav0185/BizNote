import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

/// Dart side of the `com.biznote.notepad_app/power` MethodChannel (implemented
/// in `MainActivity.kt`).
///
/// On aggressive OEM ROMs — the TS07 head units especially, but also
/// MIUI/EMUI/ColorOS phones — a persistent foreground service is still killed
/// unless the app is (a) exempt from battery optimization / Doze and (b) on the
/// OEM "auto-start" whitelist. Neither is covered by the normal location
/// permission flow, so this service exposes the two native hooks that request
/// them.
///
/// Everything here is **fail-soft and Android-only**: on iOS, web, desktop, or
/// if the channel is missing, every call returns a safe default instead of
/// throwing. Keeping the local tracker alive must never depend on these.
class AndroidPowerService {
  AndroidPowerService._();

  static const MethodChannel _channel =
      MethodChannel('com.biznote.notepad_app/power');

  /// True only on a real Android target, where the native channel exists.
  static bool get isSupported =>
      !kIsWeb && defaultTargetPlatform == TargetPlatform.android;

  /// Whether the app is already exempt from battery optimization (Doze).
  ///
  /// Returns `false` on any platform without the channel, so callers can treat
  /// "unknown" as "not yet exempt" and prompt once.
  static Future<bool> isIgnoringBatteryOptimizations() async {
    if (!isSupported) {
      return false;
    }
    try {
      final bool? result =
          await _channel.invokeMethod<bool>('isIgnoringBatteryOptimizations');
      return result ?? false;
    } catch (error) {
      debugPrint('[Power] isIgnoringBatteryOptimizations failed: $error');
      return false;
    }
  }

  /// Shows the system "ignore battery optimization?" dialog.
  ///
  /// No-op (returns `false`) when it was already granted or the dialog could
  /// not be shown. This is self-guarding: once granted,
  /// [isIgnoringBatteryOptimizations] is `true` and the caller stops asking.
  static Future<bool> requestIgnoreBatteryOptimizations() async {
    if (!isSupported) {
      return false;
    }
    try {
      final bool? result = await _channel
          .invokeMethod<bool>('requestIgnoreBatteryOptimizations');
      return result ?? false;
    } catch (error) {
      debugPrint('[Power] requestIgnoreBatteryOptimizations failed: $error');
      return false;
    }
  }

  /// Best-effort jump to the OEM "auto-start" / "startup manager" screen, so
  /// the user can let the app launch itself on boot / ignition. Falls back to
  /// the app's own details page when no known auto-start activity exists.
  ///
  /// Returns `true` when some settings screen was opened.
  static Future<bool> openAutoStartSettings() async {
    if (!isSupported) {
      return false;
    }
    try {
      final bool? result =
          await _channel.invokeMethod<bool>('openAutoStartSettings');
      return result ?? false;
    } catch (error) {
      debugPrint('[Power] openAutoStartSettings failed: $error');
      return false;
    }
  }
}
