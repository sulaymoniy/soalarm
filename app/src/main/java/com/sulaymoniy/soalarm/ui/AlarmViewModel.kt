package com.sulaymoniy.soalarm.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sulaymoniy.soalarm.alarm.AlarmScheduler
import com.sulaymoniy.soalarm.alarm.AlarmTime
import com.sulaymoniy.soalarm.alarm.WakeLogQueue
import kotlinx.coroutines.Dispatchers
import com.sulaymoniy.soalarm.alarm.RingExtras
import com.sulaymoniy.soalarm.data.Alarm
import com.sulaymoniy.soalarm.data.AlarmDatabase
import com.sulaymoniy.soalarm.ring.Wallpapers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

class AlarmViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AlarmDatabase.get(app).alarmDao()

    /** null until the database has answered once (so we don't flash "no alarms"). */
    val alarms: StateFlow<List<Alarm>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        // Wake-ups dismissed before the first unlock wait in device-protected storage.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { WakeLogQueue.flush(app) }
            runCatching { com.sulaymoniy.soalarm.sleep.SleepStore.flush(app) }
            // Night sound clips are kept for 7 days only.
            runCatching { com.sulaymoniy.soalarm.sleep.NightSounds.prune(app) }
        }
        com.sulaymoniy.soalarm.sleep.SleepService.refresh(app)
    }

    /** Saves the alarm and calls [onScheduled] with the next ring time. */
    fun save(alarm: Alarm, onScheduled: (ZonedDateTime?) -> Unit) {
        viewModelScope.launch {
            val saved = if (alarm.id == 0L) {
                alarm.copy(id = dao.insert(alarm))
            } else {
                alarm.also { dao.update(it) }
            }
            onScheduled(AlarmScheduler.schedule(getApplication(), saved))
            // Remove gallery wallpaper copies no alarm uses any more.
            Wallpapers.pruneGallery(getApplication(), dao.getAll().mapNotNull { it.wallpaperUri }.toSet())
        }
    }

    fun setEnabled(alarm: Alarm, enabled: Boolean, onScheduled: (ZonedDateTime?) -> Unit) {
        save(alarm.copy(enabled = enabled), onScheduled)
    }

    /** Skips only the next occurrence; later ones ring as usual. */
    /**
     * Skips only the next ring. Repeating alarms carry on afterwards; a one-time alarm has
     * nothing after it, so skipping it turns it off.
     */
    fun skipOnce(alarm: Alarm, onScheduled: (ZonedDateTime?) -> Unit) {
        if (!alarm.repeats) {
            save(alarm.copy(enabled = false, skipNextUntil = 0), onScheduled)
            return
        }
        val skipped = AlarmTime.nextTrigger(alarm.copy(skipNextUntil = 0))
        save(alarm.copy(skipNextUntil = skipped.toInstant().toEpochMilli()), onScheduled)
    }

    fun undoSkip(alarm: Alarm, onScheduled: (ZonedDateTime?) -> Unit) {
        save(alarm.copy(skipNextUntil = 0), onScheduled)
    }

    /** An exact copy (all settings, challenges, wallpaper, sound) saved as a new alarm. */
    fun duplicate(alarm: Alarm, onSaved: (Long) -> Unit) {
        viewModelScope.launch {
            val copy = alarm.copy(id = 0, quick = false, skipNextUntil = 0)
            val id = dao.insert(copy)
            AlarmScheduler.schedule(getApplication(), copy.copy(id = id))
            onSaved(id)
        }
    }

    /** Undo of [delete]: the same alarm (same id) back in the list and scheduled again. */
    fun restore(alarm: Alarm) {
        viewModelScope.launch {
            dao.insert(alarm)
            AlarmScheduler.schedule(getApplication(), alarm)
        }
    }

    fun delete(alarm: Alarm) {
        viewModelScope.launch {
            AlarmScheduler.cancel(getApplication(), alarm.id)
            RingExtras.remove(getApplication(), alarm.id)
            dao.delete(alarm)
        }
    }
}
