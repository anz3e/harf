package org.futo.inputmethod.latin.utils

/** The keyboard styles that can be picked at first setup and in settings. */
enum class HarfLayoutStyle(val id: String, val latinLayout: String, val urduLayout: String) {
    Harf("harf", "harf_qwerty", "harf_urdu"),
    Gboard("gboard", "harf_gboard_qwerty", "harf_gboard_urdu"),
    Samsung("samsung", "harf_samsung_qwerty", "harf_samsung_urdu");

    val layouts: List<String> get() = listOf(latinLayout, urduLayout)

    companion object {
        val Default = Harf

        fun fromId(id: String): HarfLayoutStyle = entries.firstOrNull { it.id == id } ?: Default
    }
}

data class StyledSubtypes(val subtypes: Set<String>, val active: String)

/** Moves subtype strings ("en_US:KeyboardLayoutSet=harf_qwerty:") between keyboard styles. */
object HarfLayoutStyles {
    private const val LAYOUT_KEY = "KeyboardLayoutSet="

    // Names used before the rebrand, still present in old settings backups
    private val legacyNames = mapOf(
        "swiftkey_qwerty" to HarfLayoutStyle.Harf.latinLayout,
        "swiftkey_urdu" to HarfLayoutStyle.Harf.urduLayout,
    )

    // Only offered where the style has a matching layout, used when no styled layout is in use yet
    private val stockNames = mapOf(
        "qwerty" to HarfLayoutStyle.Harf.latinLayout,
        "urdu_phonetic" to HarfLayoutStyle.Harf.urduLayout,
    )

    fun layoutOf(subtype: String): String? =
        subtype.split(":").getOrNull(1)?.split(",")
            ?.firstOrNull { it.startsWith(LAYOUT_KEY) }
            ?.removePrefix(LAYOUT_KEY)

    private fun localeOf(subtype: String): String = subtype.substringBefore(":")

    fun styleOf(subtype: String): HarfLayoutStyle? {
        val layout = layoutOf(subtype)?.let { legacyNames[it] ?: it } ?: return null
        return HarfLayoutStyle.entries.firstOrNull { layout in it.layouts }
    }

    /** The same layout in another style, or null if [layout] isn't part of any style. */
    fun layoutInStyle(layout: String, style: HarfLayoutStyle): String? {
        val name = legacyNames[layout] ?: layout
        return when {
            HarfLayoutStyle.entries.any { it.latinLayout == name } -> style.latinLayout
            HarfLayoutStyle.entries.any { it.urduLayout == name } -> style.urduLayout
            else -> null
        }
    }

    private fun withLayout(subtype: String, from: String, to: String): String =
        subtype.split(":").mapIndexed { i, part ->
            if(i != 1) part else part.split(",").joinToString(",") {
                if(it == LAYOUT_KEY + from) LAYOUT_KEY + to else it
            }
        }.joinToString(":")

    /**
     * Switches every layout that belongs to a style to [style], leaving all other layouts alone.
     * If none does, the stock QWERTY and Urdu layouts are switched instead, for the languages in
     * [layoutsForLocale] that offer the styled one, so that picking a style always does something
     * where it can.
     */
    fun apply(
        subtypes: Set<String>,
        active: String,
        style: HarfLayoutStyle,
        layoutsForLocale: (String) -> List<String>
    ): StyledSubtypes {
        fun styled(subtype: String): String {
            val layout = layoutOf(subtype) ?: return subtype
            return layoutInStyle(layout, style)?.let { withLayout(subtype, layout, it) } ?: subtype
        }

        fun fromStock(subtype: String): String {
            val layout = layoutOf(subtype) ?: return subtype
            val target = stockNames[layout]?.let { layoutInStyle(it, style) } ?: return subtype
            if(target !in layoutsForLocale(localeOf(subtype))) return subtype
            return withLayout(subtype, layout, target)
        }

        val change = if((subtypes + active).any { styleOf(it) != null }) ::styled else ::fromStock
        return StyledSubtypes(
            // LinkedHashSet keeps the order, which is the language switching order
            subtypes = subtypes.mapTo(LinkedHashSet()) { change(it) },
            active = change(active)
        )
    }

    /** [layouts] with the layout of the chosen [style] first, so new languages start with it. */
    fun preferStyle(layouts: List<String>, style: HarfLayoutStyle): List<String> {
        val preferred = layouts.firstOrNull()?.let { layoutInStyle(it, style) }
        return if(preferred == null || preferred !in layouts) {
            layouts
        } else {
            listOf(preferred) + (layouts - preferred)
        }
    }
}
