package com.example.data.model

enum class EmergencyType(val displayName: String, val shortHint: String) {
  GENERAL("General", "Emergencia vecinal"),
  MEDICAL("Médica", "Asistencia médica urgente"),
  SECURITY("Seguridad", "Riesgo o intrusión"),
  FIRE("Incendio", "Fuego o humo");

  companion object {
    fun fromNameOrDefault(value: String?): EmergencyType =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GENERAL
  }
}
