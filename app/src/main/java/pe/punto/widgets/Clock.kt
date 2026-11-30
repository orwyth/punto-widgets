package pe.punto.widgets

import android.content.Context
import android.text.format.DateFormat
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.time.temporal.ChronoField
import java.util.Locale

/** Hora y fecha en la zona elegida para cada widget. */
object Time {
    private val ES = Locale("es", "PE")

    private val CITIES = mapOf(
        "America/Lima" to "Lima", "America/Bogota" to "Bogotá", "America/Mexico_City" to "Ciudad de México",
        "America/Argentina/Buenos_Aires" to "Buenos Aires", "America/Santiago" to "Santiago",
        "America/Caracas" to "Caracas", "America/La_Paz" to "La Paz", "America/Guayaquil" to "Quito / Guayaquil",
        "America/Sao_Paulo" to "São Paulo", "America/New_York" to "Nueva York", "America/Los_Angeles" to "Los Ángeles",
        "America/Chicago" to "Chicago", "America/Havana" to "La Habana", "America/Panama" to "Panamá",
        "Europe/Madrid" to "Madrid", "Europe/London" to "Londres", "Europe/Paris" to "París", "Europe/Rome" to "Roma",
        "Europe/Berlin" to "Berlín", "Europe/Moscow" to "Moscú", "Asia/Tokyo" to "Tokio", "Asia/Seoul" to "Seúl",
        "Asia/Shanghai" to "Shanghái", "Asia/Kolkata" to "India", "Asia/Dubai" to "Dubái",
        "Australia/Sydney" to "Sídney", "Africa/Cairo" to "El Cairo", "UTC" to "UTC",
    )

    fun city(zone: String): String = CITIES[zone] ?: zone.substringAfterLast('/').replace('_', ' ')

    /** zonas disponibles: primero las más usadas */
    fun zones(): List<String> {
        val all = ZoneId.getAvailableZoneIds().filter { '/' in it && !it.startsWith("Etc/") && !it.startsWith("SystemV") }
        return CITIES.keys.toList() + all.filter { it !in CITIES }.sorted()
    }

    fun offset(zone: String): String {
        val id = ZonedDateTime.now(ZoneId.of(zone)).offset.id
        return if (id == "Z") "UTC" else "UTC$id"
    }

    fun now(zone: String?): ZonedDateTime {
        val id = try {
            zone?.let { ZoneId.of(it) }
        } catch (e: Exception) {
            null
        }
        return ZonedDateTime.now(id ?: ZoneId.systemDefault())
    }

    private fun is24(ctx: Context, hours: Int) = if (hours == 0) DateFormat.is24HourFormat(ctx) else hours == 24

    private fun two(n: Int) = "%02d".format(Locale.ROOT, n)

    fun hour(ctx: Context, t: ZonedDateTime, hours: Int): String =
        two(if (is24(ctx, hours)) t.hour else t.get(ChronoField.CLOCK_HOUR_OF_AMPM))

    fun minute(t: ZonedDateTime) = two(t.minute)

    /** texto bajo la hora: nombre elegido, o la ciudad (con AM/PM si corresponde) */
    fun caption(ctx: Context, t: ZonedDateTime, config: Config): String {
        val name = config.caption.ifBlank { config.zone?.let { city(it) }.orEmpty() }
        val half = if (is24(ctx, config.hours)) "" else if (t.hour < 12) "AM" else "PM"
        return listOf(name, half).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    private fun weekday(t: ZonedDateTime, style: TextStyle) = t.dayOfWeek.getDisplayName(style, ES).uppercase(ES).trimEnd('.')

    private fun month(t: ZonedDateTime, style: TextStyle) = t.month.getDisplayName(style, ES).uppercase(ES).trimEnd('.')

    fun day(t: ZonedDateTime, config: Config): Faces.Day {
        val first = t.withDayOfMonth(1)
        return Faces.Day(
            t.dayOfMonth, weekday(t, TextStyle.FULL), month(t, TextStyle.FULL),
            first.dayOfWeek.value - 1,   // la semana empieza en lunes
            t.toLocalDate().lengthOfMonth(),
            config.caption.ifBlank { config.zone?.let { city(it) }.orEmpty() },
        )
    }

    /** variables de tiempo disponibles para los plugins */
    fun variables(ctx: Context, config: Config): Map<String, String> {
        val t = now(config.zone)
        val date = t.toLocalDate()
        val minutes = t.hour * 60 + t.minute
        return mapOf(
            "hora" to hour(ctx, t, config.hours), "minuto" to minute(t), "ampm" to if (t.hour < 12) "AM" else "PM",
            "dia" to two(t.dayOfMonth), "diaDelMes" to t.dayOfMonth.toString(), "mes" to two(t.monthValue),
            "año" to t.year.toString(), "diaSemana" to weekday(t, TextStyle.FULL),
            "diaSemanaCorto" to weekday(t, TextStyle.SHORT), "mesNombre" to month(t, TextStyle.FULL),
            "mesCorto" to month(t, TextStyle.SHORT), "diasDelMes" to date.lengthOfMonth().toString(),
            "diaDelAño" to t.dayOfYear.toString(), "diasDelAño" to date.lengthOfYear().toString(),
            "semana" to ((t.dayOfYear - 1) / 7 + 1).toString(),
            "porcentajeDia" to (minutes * 100 / 1440).toString(),
            "porcentajeAño" to (t.dayOfYear * 100 / date.lengthOfYear()).toString(),
            "ciudad" to city(config.zone ?: t.zone.id),
        )
    }
}
