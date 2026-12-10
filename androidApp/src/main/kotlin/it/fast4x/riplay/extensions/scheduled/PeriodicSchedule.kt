package it.fast4x.riplay.extensions.scheduled

import java.util.Calendar

/**
 * Calcola il delay iniziale per un lavoro periodico che deve partire alle
 * [hour]:[minute] di oggi (se l'orario non e' ancora passato) oppure del
 * prossimo giorno / del prossimo lunedi'.
 *
 * La versione precedente usava `Calendar.DAY_OF_YEAR = Calendar.MONDAY`, che
 * impostava il giorno dell'anno a 2 (il valore di MONDAY) invece del giorno
 * della settimana, spostando la pianificazione su date errate.
 */
internal fun initialDelayForPeriodicWork(
    weekly: Boolean,
    hour: Int,
    minute: Int,
    now: Long = System.currentTimeMillis()
): Long {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)

        if (weekly) {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }

        if (timeInMillis <= now) {
            add(if (weekly) Calendar.WEEK_OF_YEAR else Calendar.DAY_OF_MONTH, 1)
        }
    }

    return (calendar.timeInMillis - now).coerceAtLeast(0L)
}
