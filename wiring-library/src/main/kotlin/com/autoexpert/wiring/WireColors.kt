package com.autoexpert.wiring

import com.autoexpert.engine.Txt

/** Wire colour codes (DIN IEC 60757) with a fixed display colour, independent of the app theme. */
object WireColors {
    data class Code(val code: String, val name: Txt, val argb: Long, val aliases: Set<String> = emptySet())

    val ALL: List<Code> = listOf(
        Code("BK", Txt("Noir", "Black", "أسود"), 0xFF111111, setOf("SW", "B", "N")),
        Code("BN", Txt("Marron", "Brown", "بني"), 0xFF7B4A1E, setOf("BR", "MR")),
        Code("RD", Txt("Rouge", "Red", "أحمر"), 0xFFD32F2F, setOf("RT", "R", "RG")),
        Code("OG", Txt("Orange", "Orange", "برتقالي"), 0xFFF57C00, setOf("OR", "O")),
        Code("YE", Txt("Jaune", "Yellow", "أصفر"), 0xFFFBC02D, setOf("GE", "Y", "JN")),
        Code("GN", Txt("Vert", "Green", "أخضر"), 0xFF2E7D32, setOf("G", "VE")),
        Code("BU", Txt("Bleu", "Blue", "أزرق"), 0xFF1565C0, setOf("BL", "L")),
        Code("VT", Txt("Violet", "Violet", "بنفسجي"), 0xFF7B1FA2, setOf("VI", "LI", "V", "PU")),
        Code("GY", Txt("Gris", "Grey", "رمادي"), 0xFF8A8A8A, setOf("GR", "GRY")),
        Code("WH", Txt("Blanc", "White", "أبيض"), 0xFFF5F5F5, setOf("WS", "W", "BA")),
        Code("PK", Txt("Rose", "Pink", "وردي"), 0xFFF48FB1, setOf("RS", "P")),
        Code("TQ", Txt("Turquoise", "Turquoise", "فيروزي"), 0xFF00ACC1, setOf("TU")),
        Code("GD", Txt("Or", "Gold", "ذهبي"), 0xFFC9A227),
        Code("SR", Txt("Argent", "Silver", "فضي"), 0xFFBDBDBD, setOf("SI")),
        Code("GNYE", Txt("Vert/jaune (protection)", "Green/yellow (protective)", "أخضر/أصفر"), 0xFF9CCC65),
    )

    private val byCode: Map<String, Code> = buildMap {
        ALL.forEach { c -> put(c.code, c); c.aliases.forEach { put(it, c) } }
    }

    fun find(code: String): Code? = byCode[code.trim().uppercase()]

    /** A parsed colour: base colour and optional tracer stripe(s), e.g. "RD/BK" = red with black stripe. */
    data class Spec(val raw: String, val base: Code, val stripes: List<Code>) {
        val code: String get() = (listOf(base) + stripes).joinToString("/") { it.code }
        fun name(lang: String): String = base.name.get(lang) + stripes.joinToString("") { "/" + it.name.get(lang) }
    }

    /** Parses "RD", "RD/BK", "rd-bk", "RD BK". Returns null if any part is not a known code. */
    fun parse(raw: String?): Spec? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split('/', '-', ' ', '_').filter { it.isNotBlank() }
        if (parts.isEmpty() || parts.size > 3) return null
        val codes = parts.map { find(it) ?: return null }
        return Spec(raw, codes.first(), codes.drop(1))
    }
}
