package dev.vector.lineextension.hooks;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.util.Log;
import dev.vector.lineextension.LineVersion;
import dev.vector.lineextension.Vector;

/** Runtime-validated native bridge for LINE's participant-to-SSRC receive mixer. */
final class NativeCallBridge {
  private static volatile boolean available;
  private static volatile boolean attempted;

  private NativeCallBridge() {}

  private static boolean supportsRecordingMixer() {
    String version = LineVersion.getResolvedVersionName();
    // 26.15 uses the same validated recording callback signature. Installation is deliberately
    // lazy: it occurs only after the call is connected and the user presses a soundboard button
    // or enables remote TTS. Never install it from AudioControl construction.
    return "26.14.0".equals(version) || uses2615CallApi(version);
  }

  static boolean uses2615CallApi() {
    return uses2615CallApi(LineVersion.getResolvedVersionName());
  }

  static boolean uses2615CallApi(String version) {
    return "26.15.0".equals(version)
        || "26.15.1".equals(version)
        || "26.16.0".equals(version)
        || "26.17.1".equals(version)
        || isLine26182(version)
        || "26.19.2".equals(version)
        || "26.20.0".equals(version);
  }

  static boolean isLine26171() {
    return "26.17.1".equals(LineVersion.getResolvedVersionName());
  }

  static boolean isLine26182() {
    return isLine26182(LineVersion.getResolvedVersionName());
  }

  private static boolean isLine26182(String version) {
    return "26.18.2".equals(version);
  }

  static boolean isLine26200() {
    return "26.20.0".equals(LineVersion.getResolvedVersionName());
  }

  static boolean isLine26192() {
    return "26.19.2".equals(LineVersion.getResolvedVersionName());
  }

  static synchronized boolean ensureLoaded(Context context) {
    if (available) return true;
    if (attempted) return false;
    attempted = true;
    try {
      System.loadLibrary("tencha_call");
      available = true;
    } catch (Throwable classLoaderError) {
      try {
        ApplicationInfo module =
            context.getPackageManager().getApplicationInfo("dev.vector.lineextension", 0);
        System.load(module.nativeLibraryDir + "/libtencha_call.so");
        available = true;
      } catch (Throwable absolutePathError) {
        Log.e("TenchaCall", "Native bridge load failed", absolutePathError);
        Vector.log("Tencha: participant volume native bridge unavailable", absolutePathError);
      }
    }
    if (available) Vector.log("Tencha: participant volume native bridge loaded");
    return available;
  }

  static boolean setParticipantVolume(long audioSessionStream, String participantId, int percent) {
    if (!available
        || audioSessionStream == 0L
        || participantId == null
        || participantId.isEmpty()) {
      Log.e(
          "TenchaCall",
          "Rejected before JNI: available="
              + available
              + " stream="
              + audioSessionStream
              + " participant="
              + (participantId == null ? "null" : participantId.length()));
      return false;
    }
    try {
      return nativeSetParticipantVolume(
          audioSessionStream, participantId, Math.max(0, Math.min(200, percent)) / 100f);
    } catch (Throwable error) {
      Log.e("TenchaCall", "Participant volume JNI call failed", error);
      Vector.log("Tencha: participant volume call failed", error);
      return false;
    }
  }

  static boolean enqueueSoundboard(Context context, short[] pcm, String key) {
    if (!supportsRecordingMixer() || pcm == null || pcm.length == 0 || !ensureLoaded(context))
      return false;
    try {
      return installSoundboardMixer() && nativeEnqueueSoundboard(pcm, key);
    } catch (Throwable error) {
      Log.e("TenchaCall", "Soundboard PCM enqueue failed", error);
      Vector.log("Tencha: soundboard PCM enqueue failed", error);
      return false;
    }
  }

  static boolean prepareSoundboard(Context context) {
    if (!supportsRecordingMixer() || context == null || !ensureLoaded(context)) return false;
    try {
      return installSoundboardMixer();
    } catch (Throwable error) {
      Log.e("TenchaCall", "Soundboard PCM mixer installation failed", error);
      return false;
    }
  }

  static void clearSoundboard() {
    if (!available) return;
    try {
      nativeClearSoundboard();
    } catch (Throwable error) {
      Log.e("TenchaCall", "Soundboard PCM clear failed", error);
    }
  }

  static boolean enqueueTts(Context context, short[] pcm) {
    if (!supportsRecordingMixer() || pcm == null || pcm.length == 0 || !ensureLoaded(context))
      return false;
    try {
      return installSoundboardMixer() && nativeEnqueueTts(pcm);
    } catch (Throwable error) {
      Log.e("TenchaCall", "TTS PCM enqueue failed", error);
      return false;
    }
  }

  static void clearTts() {
    if (!available) return;
    try {
      nativeClearTts();
    } catch (Throwable error) {
      Log.e("TenchaCall", "TTS PCM clear failed", error);
    }
  }

  static boolean setPhysicalMicMuted(Context context, boolean muted) {
    if (!supportsRecordingMixer()) return false;
    // No native load/patch at VoIP startup or ordinary unmute. If this process has
    // never used the mixer, there is no independent mic gate to release.
    if (!muted && !available) return true;
    if (context == null || !ensureLoaded(context)) return false;
    try {
      if (muted && !installSoundboardMixer()) return false;
      nativeSetPhysicalMicMuted(muted);
      return true;
    } catch (Throwable error) {
      Log.e("TenchaCall", "Physical microphone state update failed", error);
      return false;
    }
  }

  static void resetPhysicalMicMute() {
    if (!available) return;
    try {
      nativeSetPhysicalMicMuted(false);
    } catch (Throwable error) {
      Log.e("TenchaCall", "Physical microphone mute reset failed", error);
    }
  }

  private static native boolean nativeSetParticipantVolume(
      long audioSessionStream, String participantId, float multiplier);

  private static boolean installSoundboardMixer() {
    return nativeInstallSoundboardMixer(isLine26182() || isLine26192(), isLine26200());
  }

  private static native boolean nativeInstallSoundboardMixer(boolean line26182, boolean line26200);

  private static native boolean nativeEnqueueSoundboard(short[] pcm, String key);

  private static native boolean nativeEnqueueTts(short[] pcm);

  private static native void nativeClearSoundboard();

  private static native void nativeClearTts();

  private static native void nativeSetPhysicalMicMuted(boolean muted);
}
