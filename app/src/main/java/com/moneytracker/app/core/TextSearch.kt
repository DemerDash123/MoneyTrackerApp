package com.moneytracker.app.core

/**
 * Makes text comparable for searching: ignores letter case, Arabic diacritics and the spelling
 * variants people mix up when typing (أ/إ/آ/ا, ى/ي, ة/ه), and treats Arabic-Indic digits as 0-9.
 */
object TextSearch {
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in MoneyFormatter.normalizeDigits(s).lowercase()) {
            when (c) {
                in '\u064B'..'\u065F', '\u0670', '\u0640' -> Unit // diacritics and tatweel
                '\u0623', '\u0625', '\u0622', '\u0671' -> sb.append('\u0627')
                '\u0649' -> sb.append('\u064A')
                '\u0629' -> sb.append('\u0647')
                else -> sb.append(c)
            }
        }
        return sb.toString().trim()
    }
}
