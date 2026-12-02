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

    /** ciudades que no son una zona por sí mismas (comparten la de otra); se buscan por su nombre */
    val MORE = listOf(
        "Barcelona" to "Europe/Madrid", "Valencia" to "Europe/Madrid", "Sevilla" to "Europe/Madrid",
        "Bilbao" to "Europe/Madrid", "Málaga" to "Europe/Madrid", "Zaragoza" to "Europe/Madrid",
        "Palma de Mallorca" to "Europe/Madrid", "Granada" to "Europe/Madrid", "Santiago de Compostela" to "Europe/Madrid",
        "Milán" to "Europe/Rome", "Nápoles" to "Europe/Rome", "Turín" to "Europe/Rome", "Venecia" to "Europe/Rome",
        "Florencia" to "Europe/Rome", "Múnich" to "Europe/Berlin", "Fráncfort" to "Europe/Berlin",
        "Hamburgo" to "Europe/Berlin", "Colonia" to "Europe/Berlin", "Ámsterdam" to "Europe/Amsterdam",
        "Marsella" to "Europe/Paris", "Lyon" to "Europe/Paris", "Niza" to "Europe/Paris", "Manchester" to "Europe/London",
        "Liverpool" to "Europe/London", "Edimburgo" to "Europe/London", "Oporto" to "Europe/Lisbon",
        "Guadalajara" to "America/Mexico_City", "Monterrey" to "America/Monterrey", "Cancún" to "America/Cancun",
        "Medellín" to "America/Bogota", "Cali" to "America/Bogota", "Cartagena" to "America/Bogota",
        "Arequipa" to "America/Lima", "Cusco" to "America/Lima", "Trujillo" to "America/Lima",
        "Córdoba" to "America/Argentina/Cordoba", "Rosario" to "America/Argentina/Buenos_Aires",
        "Montevideo" to "America/Montevideo", "Valparaíso" to "America/Santiago", "Guayaquil" to "America/Guayaquil",
        "Quito" to "America/Guayaquil", "San Salvador" to "America/El_Salvador", "San José" to "America/Costa_Rica",
        "Santo Domingo" to "America/Santo_Domingo", "San Juan" to "America/Puerto_Rico",
        "Río de Janeiro" to "America/Sao_Paulo", "Brasilia" to "America/Sao_Paulo",
        "Miami" to "America/New_York", "Washington" to "America/New_York", "Boston" to "America/New_York",
        "Toronto" to "America/Toronto", "San Francisco" to "America/Los_Angeles", "Seattle" to "America/Los_Angeles",
        "Las Vegas" to "America/Los_Angeles", "Houston" to "America/Chicago", "Dallas" to "America/Chicago",
        "Pekín" to "Asia/Shanghai", "Hong Kong" to "Asia/Hong_Kong", "Osaka" to "Asia/Tokyo", "Bombay" to "Asia/Kolkata",
        "Nueva Delhi" to "Asia/Kolkata", "Estambul" to "Europe/Istanbul", "Bangkok" to "Asia/Bangkok",
        "Singapur" to "Asia/Singapore", "Melbourne" to "Australia/Melbourne", "Auckland" to "Pacific/Auckland",
        "Johannesburgo" to "Africa/Johannesburg", "Lagos" to "Africa/Lagos", "Casablanca" to "Africa/Casablanca",
    ).filter { runCatching { ZoneId.of(it.second) }.isSuccess }

    /** lo que muestra el selector: ciudad (nombre que se escribirá bajo la hora, o null) y su zona */
    class Place(val zone: String, val label: String, val name: String?)

    fun places(): List<Place> {
        val cities = zones().map { Place(it, "${city(it)} · ${offset(it)}", null) }
        val extra = MORE.map { (name, zone) -> Place(zone, "$name · ${offset(zone)}", name) }
        // las ciudades frecuentes primero, el resto por orden alfabético
        val head = cities.take(CITIES.size)
        return head + (cities.drop(CITIES.size) + extra).sortedBy { it.label }
    }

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
