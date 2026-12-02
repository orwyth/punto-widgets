package pe.punto.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeTest {
    @Test
    fun ciudadesQueNoSonZona() {
        val places = Time.places()
        val barcelona = places.first { it.name == "Barcelona" }
        assertEquals("Europe/Madrid", barcelona.zone)
        assertTrue(barcelona.label, barcelona.label.startsWith("Barcelona · UTC"))
        for (city in listOf("Valencia", "Milán", "Medellín", "Miami", "Hong Kong")) {
            assertTrue(city, places.any { it.name == city })
        }
        // todas las zonas son válidas y las frecuentes siguen al principio
        assertEquals("Lima", places.first().label.substringBefore(" · "))
    }
}
