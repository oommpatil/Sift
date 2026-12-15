package com.sift.assist

import android.content.Context

val LANGUAGES = listOf("hin" to "Hindi", "mar" to "Marathi", "ben" to "Bengali", "guj" to "Gujarati", "tam" to "Tamil",
    "tel" to "Telugu", "kan" to "Kannada", "mal" to "Malayalam", "pan" to "Punjabi", "urd" to "Urdu", "ara" to "Arabic",
    "chi_sim" to "Chinese (Simplified)", "jpn" to "Japanese", "kor" to "Korean", "rus" to "Russian", "fra" to "French",
    "spa" to "Spanish", "deu" to "German", "ita" to "Italian", "por" to "Portuguese")

fun chosenLanguages(c: Context): Set<String> =
    c.getSharedPreferences("sift", 0).getStringSet("langs", setOf("hin"))!!.toSet()

fun toggleLanguage(c: Context, code: String): Boolean {
    val set = chosenLanguages(c).toMutableSet()
    if (!set.remove(code)) { if (set.size >= 3) return false; set.add(code) }
    c.getSharedPreferences("sift", 0).edit().putStringSet("langs", set).apply()
    return true
}
