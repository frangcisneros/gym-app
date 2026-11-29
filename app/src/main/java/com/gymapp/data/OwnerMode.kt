package com.gymapp.data

import android.content.Context

/** Código secreto del dueño, cargado una vez en Ajustes. Sin código, la app es la pública. */
object OwnerMode {
    private const val PREFS = "owner"
    private const val KEY = "token"

    fun token(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()

    fun setToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, token.trim()).apply()
    }
}
