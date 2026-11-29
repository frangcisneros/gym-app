package com.gymapp.domain

import com.gymapp.data.AppLanguage
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Traduce el volumen de una sesión a objetos reconocibles ("el equivalente a 1.2 elefantes")
 * y le asigna un emoji para que el resumen lo muestre con dibujito y festejo.
 */
data class VolumeEquivalent(
    val kg: Double,
    val singularEs: String,
    val pluralEs: String,
    val singularEn: String,
    val pluralEn: String,
    val emoji: String
)

data class VolumeFact(val text: String, val emoji: String)

object VolumeFunFacts {

    private val equivalents = listOf(
        VolumeEquivalent(12_000.0, "micro", "micros", "bus", "buses", "🚌"),
        VolumeEquivalent(4_000.0, "elefante", "elefantes", "elephant", "elephants", "🐘"),
        VolumeEquivalent(1_400.0, "auto", "autos", "car", "cars", "🚗"),
        VolumeEquivalent(1_000.0, "jirafa", "jirafas", "giraffe", "giraffes", "🦒"),
        VolumeEquivalent(800.0, "lancha", "lanchas", "motorboat", "motorboats", "🚤"),
        VolumeEquivalent(450.0, "vaca", "vacas", "cow", "cows", "🐄"),
        VolumeEquivalent(400.0, "oso", "osos", "bear", "bears", "🐻"),
        VolumeEquivalent(200.0, "moto", "motos", "motorcycle", "motorcycles", "🏍️"),
        VolumeEquivalent(160.0, "heladera", "heladeras", "fridge", "fridges", "🧊"),
        VolumeEquivalent(75.0, "persona", "personas", "person", "people", "🧍"),
        VolumeEquivalent(25.0, "bolsa de cemento", "bolsas de cemento", "bag of cement", "bags of cement", "🧱"),
        VolumeEquivalent(5.0, "disco de 5 kg", "discos de 5 kg", "5 kg plate", "5 kg plates", "🏋️"),
        VolumeEquivalent(1.0, "kilo", "kilos", "kilo", "kilos", "⚖️")
    )

    fun describe(volumeKg: Double, language: AppLanguage): String? = fact(volumeKg, language)?.text

    /** Texto + emoji del equivalente; null si el volumen no es positivo. */
    fun fact(volumeKg: Double, language: AppLanguage): VolumeFact? {
        if (!volumeKg.isFinite() || volumeKg <= 0.0) return null
        val equivalent = equivalents.firstOrNull { volumeKg >= it.kg } ?: return null
        val count = volumeKg / equivalent.kg
        val countText = if (count >= 10.0) {
            count.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", count).trimEnd('0').trimEnd('.')
        }
        val isOne = countText == "1"
        val unit = when (language) {
            AppLanguage.ES -> if (isOne) equivalent.singularEs else equivalent.pluralEs
            AppLanguage.EN -> if (isOne) equivalent.singularEn else equivalent.pluralEn
        }
        val text = when (language) {
            AppLanguage.ES -> "Levantaste el equivalente a $countText $unit"
            AppLanguage.EN -> "You lifted the equivalent of $countText $unit"
        }
        return VolumeFact(text = text, emoji = equivalent.emoji)
    }
}
