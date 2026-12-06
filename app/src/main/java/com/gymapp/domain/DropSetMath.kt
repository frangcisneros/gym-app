package com.gymapp.domain

/**
 * Peso sugerido para un drop: 90% del peso del padre/drop anterior, redondeado
 * al escalón real del equipo (barra, mancuerna, máquina o polea).
 */
fun recommendDropWeight(
    parentWeightKg: Double,
    equipment: EquipmentKind,
    incrementKg: Double,
    barWeightKg: Double
): Double = ProgressionEngine.roundWeight(parentWeightKg * 0.9, equipment, incrementKg, barWeightKg)
