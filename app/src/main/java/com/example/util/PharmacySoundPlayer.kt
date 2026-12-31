package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.R
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class PharmacySound(val rawResId: Int) {
    /** 1120Hz crisp beep, 60ms, -6dB — confirms continuous barcode scan add */
    SCAN_SUCCESS(R.raw.snd_scan_success),

    /** Dual low muted tone (350Hz -> 310Hz), 180ms, -6dB — unknown barcode / cap error */
    SCAN_ERROR(R.raw.snd_scan_error),

    /** Ascending two-note harmonic chime (C5 -> G5), 200ms, -6dB — invoice completed */
    CHECKOUT_SUCCESS(R.raw.snd_checkout_success),

    /** Triple 800Hz warning beep, 250ms, -4.5dB — expired medicine / out of stock */
    CRITICAL_ALERT(R.raw.snd_critical_alert),

    /** Very soft click/pop, 30ms, -9dB — quantity increment/decrement tap */
    QTY_TICK(R.raw.snd_qty_tick),

    /** Soft muted downward swipe, 75ms, -8dB — removing an item or clearing cart */
    ITEM_DELETE(R.raw.snd_item_delete),

    /** Subtle muted ping, 160ms, -8.5dB — low stock alert (once per item per cart) */
    LOW_STOCK_PING(R.raw.snd_low_stock_ping),
}

/**
 * Zero-latency, 100% offline pharmacy cashier sound engine backed by Android SoundPool.
 * All audio files are pre-bundled in res/raw/ and loaded into memory once on startup.
 * Mute state is persisted offline via local SharedPreferences.
 */
class PharmacySoundPlayer(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val released = AtomicBoolean(false)
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()
    private val soundIdByType = ConcurrentHashMap<PharmacySound, Int>()

    @Volatile
    var isMuted: Boolean = prefs.getBoolean(KEY_MUTED, false)
        private set

    private val soundPool: SoundPool? = runCatching {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(MAX_STREAMS)
            .setAudioAttributes(attrs)
            .build()
            .apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        loadedSampleIds.add(sampleId)
                    }
                }
            }
    }.getOrNull()

    init {
        preloadAll()
    }

    private fun preloadAll() {
        val pool = soundPool ?: return
        PharmacySound.entries.forEach { sound ->
            runCatching {
                val id = pool.load(appContext, sound.rawResId, 1)
                if (id != 0) {
                    soundIdByType[sound] = id
                }
            }
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        prefs.edit().putBoolean(KEY_MUTED, muted).apply()
    }

    fun toggleMuted(): Boolean {
        val next = !isMuted
        setMuted(next)
        return next
    }

    fun play(sound: PharmacySound) {
        if (isMuted || released.get()) return
        val pool = soundPool ?: return
        val sampleId = soundIdByType[sound] ?: return
        if (!loadedSampleIds.contains(sampleId)) return
        val priority = when (sound) {
            PharmacySound.CRITICAL_ALERT -> 3
            PharmacySound.SCAN_ERROR, PharmacySound.CHECKOUT_SUCCESS -> 2
            else -> 1
        }
        runCatching {
            // Audio files are already normalized to ~-6dB (critical at -4.5dB), so play at unity gain.
            pool.play(sampleId, 1f, 1f, priority, 0, 1f)
        }
    }

    fun release() {
        if (released.compareAndSet(false, true)) {
            loadedSampleIds.clear()
            soundIdByType.clear()
            runCatching { soundPool?.release() }
        }
    }

    companion object {
        private const val PREFS_NAME = "campharma_sound_prefs"
        private const val KEY_MUTED = "is_muted"
        private const val MAX_STREAMS = 6
    }
}
