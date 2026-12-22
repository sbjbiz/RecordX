package com.sbjbiz.recordx.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "recordx_settings")

class SettingsManager(private val context: Context) {
    companion object {
        val KEY_FPS = intPreferencesKey("fps")
        val KEY_RESOLUTION = stringPreferencesKey("resolution")
        val KEY_BITRATE = intPreferencesKey("bitrate") // in bps, e.g. 8000000 for 8Mbps
        val KEY_AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val KEY_COUNTDOWN = intPreferencesKey("countdown")
        val KEY_SHOW_FLOATING = booleanPreferencesKey("show_floating")
        val KEY_HIDE_DURING_RECORD = booleanPreferencesKey("hide_during_record")
        val KEY_SAVE_LOCATION = stringPreferencesKey("save_location")
        val KEY_ADAPTIVE_THEME = booleanPreferencesKey("adaptive_theme")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SHAKE_TO_STOP = booleanPreferencesKey("shake_to_stop")
        val KEY_ORIENTATION = stringPreferencesKey("orientation")
        val KEY_FLOATING_SHOW_MODE = stringPreferencesKey("floating_show_mode")
        val KEY_GALLERY_GRID_VIEW = booleanPreferencesKey("gallery_grid_view")
        val KEY_SAFE_STORAGE_STOP = booleanPreferencesKey("safe_storage_stop")
        val KEY_SAFE_STORAGE_THRESHOLD_MB = intPreferencesKey("safe_storage_threshold_mb")
        // Dual audio ducking & gain staging keys
        val KEY_VOICE_PRIORITY = booleanPreferencesKey("voice_priority")
        val KEY_MIC_VOLUME = intPreferencesKey("mic_volume_percent")
        val KEY_INTERNAL_AUDIO_VOLUME = intPreferencesKey("internal_volume_percent")
        val KEY_VOCAL_CLARITY = booleanPreferencesKey("vocal_clarity_filter")
        // ADB capture: "mediaprojection" | "adb" | "ask"
        val KEY_ADB_CAPTURE_MODE = stringPreferencesKey("adb_capture_mode")
        val KEY_ADB_ENABLED      = booleanPreferencesKey("adb_enabled")
        // ADB wireless connection state
        val KEY_ADB_PORT         = intPreferencesKey("adb_port")         // wireless-debug connection port
        val KEY_ADB_PAIRED       = booleanPreferencesKey("adb_paired")   // true once paired successfully
        val KEY_ADB_PRIVATE_KEY  = stringPreferencesKey("adb_private_key") // Base64 RSA private key
        val KEY_ADB_PUBLIC_KEY   = stringPreferencesKey("adb_public_key")  // Base64 RSA public key
        // Auto-split and merge ADB recordings past 3-minute limit
        val KEY_ADB_AUTO_MERGE   = booleanPreferencesKey("adb_auto_merge")
        // Speaker audio capture in ADB mode (via acoustic mic DSP, 0 MediaProjection dialog)
        val KEY_ADB_RECORD_AUDIO = booleanPreferencesKey("adb_record_audio")
        val KEY_ADB_AUDIO_GAIN   = intPreferencesKey("adb_audio_gain_percent")
        val KEY_ADB_AUDIO_CLARITY = booleanPreferencesKey("adb_audio_clarity")
        // Stop recording when screen turns off
        val KEY_STOP_ON_SCREEN_OFF = booleanPreferencesKey("stop_on_screen_off")
        // Keep screen awake while recording/countdown
        val KEY_KEEP_SCREEN_AWAKE  = booleanPreferencesKey("keep_screen_awake")
        // Live status bar pill (Android 15/16+ Promoted Live Update, One UI 7 Now Bar, HyperOS, ColorOS)
        val KEY_SHOW_STATUS_BAR_PILL = booleanPreferencesKey("show_status_bar_pill")
        // Automatic update check on app launch
        val KEY_AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        // Swap primary big card and secondary stealth card on Home Screen
        val KEY_SWAP_HOME_CARDS = booleanPreferencesKey("swap_home_cards")
        // App language code (en, es, uk, ru, hi)
        val KEY_LANGUAGE = stringPreferencesKey("app_language")
        private const val SYNC_PREFS_NAME = "recordx_sync_prefs"
        private const val SYNC_KEY_LANG = "sync_language"

        fun getLanguageSync(context: Context): String {
            val prefs = context.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(SYNC_KEY_LANG, null)
            if (!saved.isNullOrEmpty()) return saved
            val deviceLang = java.util.Locale.getDefault().language
            return if (deviceLang in listOf("es", "uk", "ru", "hi")) deviceLang else "en"
        }
    }

    val languageFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_LANGUAGE] ?: getLanguageSync(context)
    }

    val fpsFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_FPS] ?: com.sbjbiz.recordx.utils.DeviceCapabilitiesHelper.getDefaultFps(context)
    }

    val resolutionFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_RESOLUTION] ?: "1080p"
    }

    val bitrateFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_BITRATE] ?: com.sbjbiz.recordx.utils.DeviceCapabilitiesHelper.getDefaultBitrate()
    }

    val audioSourceFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_AUDIO_SOURCE] ?: "Mic"
    }

    val countdownFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_COUNTDOWN] ?: 3
    }

    val showFloatingFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_SHOW_FLOATING] ?: true
    }

    val hideDuringRecordFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_HIDE_DURING_RECORD] ?: false
    }

    val saveLocationFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_SAVE_LOCATION] ?: "Movies/RecordX"
    }

    val themeModeFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_THEME_MODE] ?: "system"
    }

    val adaptiveThemeFlow: Flow<Boolean> = themeModeFlow.map { it == "dynamic" }

    val shakeToStopFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_SHAKE_TO_STOP] ?: false
    }

    val stopOnScreenOffFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_STOP_ON_SCREEN_OFF] ?: false
    }

    val keepScreenAwakeFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_KEEP_SCREEN_AWAKE] ?: false
    }

    val showStatusBarPillFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_SHOW_STATUS_BAR_PILL] ?: true
    }

    val autoCheckUpdatesFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_AUTO_CHECK_UPDATES] ?: true
    }

    val swapHomeCardsFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_SWAP_HOME_CARDS] ?: false
    }

    val orientationFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_ORIENTATION] ?: "Auto"
    }

    val floatingShowModeFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_FLOATING_SHOW_MODE] ?: "Only when recording"
    }

    val galleryGridViewFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_GALLERY_GRID_VIEW] ?: true
    }

    val safeStorageStopFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_SAFE_STORAGE_STOP] ?: true
    }

    val safeStorageThresholdMbFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_SAFE_STORAGE_THRESHOLD_MB] ?: 150
    }

    val voicePriorityFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_VOICE_PRIORITY] ?: true
    }

    val micVolumeFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_MIC_VOLUME] ?: 200
    }

    val internalAudioVolumeFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_INTERNAL_AUDIO_VOLUME] ?: 100
    }

    val vocalClarityFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_VOCAL_CLARITY] ?: true
    }

    /** "mediaprojection" | "adb" | "ask" — default is MediaProjection (standard) */
    val adbCaptureModeFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_CAPTURE_MODE] ?: "mediaprojection"
    }

    val adbEnabledFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_ENABLED] ?: false
    }

    val adbPortFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_PORT] ?: 0
    }

    val adbPairedFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_PAIRED] ?: false
    }

    val adbPrivateKeyFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_PRIVATE_KEY] ?: ""
    }

    val adbPublicKeyFlow: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_PUBLIC_KEY] ?: ""
    }

    val adbAutoMergeFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_AUTO_MERGE] ?: true
    }

    val adbRecordAudioFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_RECORD_AUDIO] ?: false
    }

    val adbAudioGainPercentFlow: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_AUDIO_GAIN] ?: 250
    }

    val adbAudioClarityFlow: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[KEY_ADB_AUDIO_CLARITY] ?: true
    }

    suspend fun setFps(fps: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FPS] = fps
        }
    }

    suspend fun setResolution(resolution: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_RESOLUTION] = resolution
        }
    }

    suspend fun setBitrate(bitrate: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_BITRATE] = bitrate
        }
    }

    suspend fun setAudioSource(source: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_AUDIO_SOURCE] = source
        }
    }

    suspend fun setCountdown(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_COUNTDOWN] = seconds
        }
    }

    suspend fun setShowFloating(show: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SHOW_FLOATING] = show
        }
    }

    suspend fun setHideDuringRecord(hide: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_HIDE_DURING_RECORD] = hide
        }
    }

    suspend fun setSaveLocation(location: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SAVE_LOCATION] = location
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME_MODE] = mode
        }
    }

    suspend fun setAdaptiveTheme(adaptive: Boolean) {
        setThemeMode(if (adaptive) "dynamic" else "system")
    }

    suspend fun setShakeToStop(shake: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SHAKE_TO_STOP] = shake
        }
    }

    suspend fun setOrientation(orientation: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ORIENTATION] = orientation
        }
    }

    suspend fun setFloatingShowMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_FLOATING_SHOW_MODE] = mode
        }
    }

    suspend fun setGalleryGridView(isGridView: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_GALLERY_GRID_VIEW] = isGridView
        }
    }

    suspend fun setSafeStorageStop(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SAFE_STORAGE_STOP] = enabled
        }
    }

    suspend fun setSafeStorageThresholdMb(thresholdMb: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SAFE_STORAGE_THRESHOLD_MB] = thresholdMb
        }
    }

    suspend fun setVoicePriority(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_VOICE_PRIORITY] = enabled
        }
    }

    suspend fun setMicVolume(percent: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_MIC_VOLUME] = percent
        }
    }

    suspend fun setInternalAudioVolume(percent: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_INTERNAL_AUDIO_VOLUME] = percent
        }
    }

    suspend fun setVocalClarity(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_VOCAL_CLARITY] = enabled
        }
    }

    suspend fun setAdbEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_ENABLED] = enabled
        }
    }

    suspend fun setAdbCaptureMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_CAPTURE_MODE] = mode
        }
    }

    suspend fun setAdbPort(port: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_PORT] = port
        }
    }

    suspend fun setAdbPaired(paired: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_PAIRED] = paired
        }
    }

    suspend fun setAdbKeys(privateKeyB64: String, publicKeyB64: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_PRIVATE_KEY] = privateKeyB64
            preferences[KEY_ADB_PUBLIC_KEY]  = publicKeyB64
        }
    }

    suspend fun setAdbAutoMerge(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_AUTO_MERGE] = enabled
        }
    }

    suspend fun setAdbRecordAudio(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_RECORD_AUDIO] = enabled
        }
    }

    suspend fun setAdbAudioGainPercent(gainPercent: Int) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_AUDIO_GAIN] = gainPercent
        }
    }

    suspend fun setAdbAudioClarity(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_ADB_AUDIO_CLARITY] = enabled
        }
    }

    suspend fun setStopOnScreenOff(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_STOP_ON_SCREEN_OFF] = enabled
        }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_KEEP_SCREEN_AWAKE] = enabled
        }
    }

    suspend fun setShowStatusBarPill(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SHOW_STATUS_BAR_PILL] = enabled
        }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_AUTO_CHECK_UPDATES] = enabled
        }
    }

    suspend fun setSwapHomeCards(swap: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[KEY_SWAP_HOME_CARDS] = swap
        }
    }

    suspend fun setLanguage(languageCode: String) {
        context.getSharedPreferences(SYNC_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(SYNC_KEY_LANG, languageCode)
            .commit()

        context.dataStore.edit { preferences ->
            preferences[KEY_LANGUAGE] = languageCode
        }

        com.sbjbiz.recordx.utils.LocaleHelper.updateSystemLocales(context, languageCode)
    }
}
