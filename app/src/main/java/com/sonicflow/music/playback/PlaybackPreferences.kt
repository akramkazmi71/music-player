package com.sonicflow.music.playback

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playbackDataStore by preferencesDataStore(name = "playback_preferences")

class PlaybackPreferences(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.playbackDataStore)

    val smartShuffleDays: Flow<Int> = store.data.map { preferences ->
        preferences[SMART_SHUFFLE_DAYS]
            ?.takeIf(SUPPORTED_SMART_SHUFFLE_DAYS::contains)
            ?: DEFAULT_SMART_SHUFFLE_DAYS
    }

    val audioEffects: Flow<AudioEffectsSettings> = store.data.map { preferences ->
        val bands = preferences[AUDIO_EQUALIZER_BANDS]
            ?.split(",")
            ?.mapNotNull(String::toIntOrNull)
            ?.takeIf { it.size == AudioEffectsSettings.EQUALIZER_BAND_COUNT }
            ?: List(AudioEffectsSettings.EQUALIZER_BAND_COUNT) { 0 }
        AudioEffectsSettings(
            enabled = preferences[AUDIO_EFFECTS_ENABLED] ?: false,
            equalizerBandsMillibels = bands.map {
                it.coerceIn(
                    AudioEffectsSettings.MIN_EQUALIZER_MILLIBELS,
                    AudioEffectsSettings.MAX_EQUALIZER_MILLIBELS,
                )
            },
            bassBoostStrength = preferences[AUDIO_BASS_BOOST]?.coerceIn(0, 1_000) ?: 0,
            virtualizerStrength = preferences[AUDIO_VIRTUALIZER]?.coerceIn(0, 1_000) ?: 0,
        )
    }

    val playbackParameters: Flow<PlaybackParameterSettings> = store.data.map { preferences ->
        PlaybackParameterSettings(
            speed = preferences[PLAYBACK_SPEED]
                ?.takeIf(Float::isFinite)
                ?.coerceIn(PlaybackParameterSettings.MIN_VALUE, PlaybackParameterSettings.MAX_VALUE)
                ?: PlaybackParameterSettings.DEFAULT_VALUE,
            pitch = preferences[PLAYBACK_PITCH]
                ?.takeIf(Float::isFinite)
                ?.coerceIn(PlaybackParameterSettings.MIN_VALUE, PlaybackParameterSettings.MAX_VALUE)
                ?: PlaybackParameterSettings.DEFAULT_VALUE,
        )
    }

    val channelBalance: Flow<Float> = store.data.map { preferences ->
        preferences[CHANNEL_BALANCE]
            ?.takeIf(Float::isFinite)
            ?.coerceIn(ChannelBalanceProcessor.MIN_BALANCE, ChannelBalanceProcessor.MAX_BALANCE)
            ?: ChannelBalanceProcessor.CENTER_BALANCE
    }

    suspend fun setSmartShuffleDays(days: Int) {
        require(days in SUPPORTED_SMART_SHUFFLE_DAYS) { "Unsupported Smart Shuffle exclusion period." }
        store.edit { it[SMART_SHUFFLE_DAYS] = days }
    }

    suspend fun setAudioEffects(settings: AudioEffectsSettings) {
        store.edit { preferences ->
            preferences[AUDIO_EFFECTS_ENABLED] = settings.enabled
            preferences[AUDIO_EQUALIZER_BANDS] = settings.equalizerBandsMillibels.joinToString(",")
            preferences[AUDIO_BASS_BOOST] = settings.bassBoostStrength
            preferences[AUDIO_VIRTUALIZER] = settings.virtualizerStrength
        }
    }

    suspend fun setPlaybackParameters(settings: PlaybackParameterSettings) {
        store.edit { preferences ->
            preferences[PLAYBACK_SPEED] = settings.speed
            preferences[PLAYBACK_PITCH] = settings.pitch
        }
    }

    suspend fun setChannelBalance(balance: Float) {
        require(balance.isFinite() && balance in ChannelBalanceProcessor.MIN_BALANCE..ChannelBalanceProcessor.MAX_BALANCE) {
            "Channel balance must be between -1.0 and 1.0."
        }
        store.edit { it[CHANNEL_BALANCE] = balance }
    }

    companion object {
        const val DEFAULT_SMART_SHUFFLE_DAYS = 7
        val SUPPORTED_SMART_SHUFFLE_DAYS = setOf(1, 3, 7, 14, 30)
        const val MILLIS_PER_DAY = 24L * 60 * 60 * 1_000
        private val SMART_SHUFFLE_DAYS = intPreferencesKey("smart_shuffle_exclusion_days")
        private val AUDIO_EFFECTS_ENABLED = booleanPreferencesKey("audio_effects_enabled")
        private val AUDIO_EQUALIZER_BANDS = stringPreferencesKey("audio_equalizer_bands_millibels")
        private val AUDIO_BASS_BOOST = intPreferencesKey("audio_bass_boost_strength")
        private val AUDIO_VIRTUALIZER = intPreferencesKey("audio_virtualizer_strength")
        private val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        private val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        private val CHANNEL_BALANCE = floatPreferencesKey("channel_balance")
    }
}
