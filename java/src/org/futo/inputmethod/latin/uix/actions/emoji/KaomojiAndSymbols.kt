package org.futo.inputmethod.latin.uix.actions.emoji

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.futo.inputmethod.latin.uix.AutoFitText
import org.futo.inputmethod.latin.uix.FavoriteGlyph
import org.futo.inputmethod.latin.uix.FavoriteGlyphType
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.theme.LocalCompatEmojiFamily
import org.futo.inputmethod.latin.uix.theme.LocalCompatEmojiTypeface
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.uix.theme.emojiNeedsCompat

enum class EmojiPanelTab(val label: String) {
    Favorites("★"),
    Emoji("Emoji"),
    Kaomoji("Kaomoji"),
    Symbols("Symbols"),
}

internal fun filterFavoriteGlyphs(
    items: List<FavoriteGlyph>,
    isSearching: Boolean,
    query: String,
    extraKeywords: (FavoriteGlyph) -> List<String> = { emptyList() },
): List<FavoriteGlyph> {
    val trimmed = query.trim().lowercase()
    if (!isSearching || trimmed.isEmpty()) return items
    return items.filter { fav ->
        fav.value.lowercase().contains(trimmed) ||
            extraKeywords(fav).any { it.lowercase().contains(trimmed) } ||
            KaomojiItems.any { it.value == fav.value && (it.keywords.lowercase().contains(trimmed) || it.category.lowercase().contains(trimmed)) } ||
            SymbolItems.any { it.value == fav.value && (it.keywords.lowercase().contains(trimmed) || it.category.lowercase().contains(trimmed)) }
    }
}

data class TextGlyphItem(
    val value: String,
    val keywords: String,
    val category: String,
)

internal fun filterGlyphItems(
    items: List<TextGlyphItem>,
    selectedCategory: String?,
    isSearching: Boolean,
    query: String,
): List<TextGlyphItem> {
    val trimmed = query.trim().lowercase()
    if (isSearching && trimmed.isNotEmpty()) {
        return items.filter {
            it.value.lowercase().contains(trimmed) ||
                it.keywords.lowercase().contains(trimmed) ||
                it.category.lowercase().contains(trimmed)
        }
    }
    if (selectedCategory == null || selectedCategory == "All") return items
    return items.filter { it.category == selectedCategory }
}

val KaomojiItems: List<TextGlyphItem> = listOf(
    // Happy
    TextGlyphItem("(◕‿◕)", "happy smile cute joy", "Happy"),
    TextGlyphItem("(^‿^)", "happy smile cheerful", "Happy"),
    TextGlyphItem("(≧▽≦)", "happy excited grin", "Happy"),
    TextGlyphItem("(*^▽^*)", "happy blush cheer", "Happy"),
    TextGlyphItem("(✿◠‿◠)", "happy flower cute", "Happy"),
    TextGlyphItem("(◠‿◠)", "happy gentle smile", "Happy"),
    TextGlyphItem("ヽ(^o^)ノ", "happy yay celebrate", "Happy"),
    TextGlyphItem("\\(^ヮ^)/", "happy cheer yay", "Happy"),
    TextGlyphItem("(•‿•)", "happy simple smile", "Happy"),
    // Love
    TextGlyphItem("(♡‿♡)", "love heart eyes", "Love"),
    TextGlyphItem("(づ｡◕‿‿◕｡)づ", "love hug cuddle", "Love"),
    TextGlyphItem("(っ˘з(˘⌣˘ )", "love kiss couple", "Love"),
    TextGlyphItem("(♥ω♥*)", "love heart blush", "Love"),
    TextGlyphItem("(´∀｀)♡", "love cute heart", "Love"),
    TextGlyphItem("(*˘︶˘*).｡.:*♡", "love peaceful heart", "Love"),
    TextGlyphItem("⊂((・▽・))⊃", "love hug embrace", "Love"),
    // Shrug
    TextGlyphItem("¯\\_(ツ)_/¯", "shrug dunno idk whatever", "Shrug"),
    TextGlyphItem("¯\\_(⊙_ʖ⊙)_/¯", "shrug confused idk", "Shrug"),
    TextGlyphItem("┐(￣ヘ￣)┌", "shrug sigh whatever", "Shrug"),
    TextGlyphItem("╮(╯▽╰)╭", "shrug helpless", "Shrug"),
    TextGlyphItem("¯\\_( ͡° ͜ʖ ͡°)_/¯", "shrug lenny smirk", "Shrug"),
    TextGlyphItem("乁( •_• )ㄏ", "shrug idk", "Shrug"),
    // Sad
    TextGlyphItem("(ಥ﹏ಥ)", "sad cry tears", "Sad"),
    TextGlyphItem("(T_T)", "sad crying", "Sad"),
    TextGlyphItem("(;_;)", "sad tears", "Sad"),
    TextGlyphItem("(｡•́︿•̀｡)", "sad pout disappointed", "Sad"),
    TextGlyphItem("(っ- ‸ – ς)", "sad tired sigh", "Sad"),
    TextGlyphItem("(´;︵;`)", "sad cry", "Sad"),
    TextGlyphItem("(╯︵╰,)", "sad tear", "Sad"),
    // Angry
    TextGlyphItem("(╯°□°)╯︵ ┻━┻", "angry table flip rage", "Angry"),
    TextGlyphItem("┬─┬ノ( º _ ºノ)", "table fix calm unflip", "Angry"),
    TextGlyphItem("(ಠ_ಠ)", "angry stare disapprove", "Angry"),
    TextGlyphItem("(ง'̀-'́)ง", "angry fight ready", "Angry"),
    TextGlyphItem("(ノಠ益ಠ)ノ", "angry rage yell", "Angry"),
    TextGlyphItem("(`皿´＃)", "angry mad", "Angry"),
    TextGlyphItem("(¬_¬)", "annoyed side eye", "Angry"),
    // Surprise
    TextGlyphItem("(⊙_⊙)", "surprise shock wide eyes", "Surprise"),
    TextGlyphItem("(°o°)", "surprise oh wow", "Surprise"),
    TextGlyphItem("Σ(°△°|||)", "surprise shocked gasp", "Surprise"),
    TextGlyphItem("(゜ロ゜)", "surprise stunned", "Surprise"),
    TextGlyphItem("w(°ｏ°)w", "surprise wow", "Surprise"),
    TextGlyphItem("(O_O)", "surprise stare", "Surprise"),
    // Cool / Playful
    TextGlyphItem("(⌐■_■)", "cool sunglasses deal with it", "Cool"),
    TextGlyphItem("( ͡° ͜ʖ ͡°)", "lenny smirk cheeky", "Cool"),
    TextGlyphItem("(☞ﾟヮﾟ)☞", "point finger guns cool", "Cool"),
    TextGlyphItem("☜(ﾟヮﾟ☜)", "point finger guns left", "Cool"),
    TextGlyphItem("(•_•)>⌐■-■", "cool sunglasses put on", "Cool"),
    TextGlyphItem("(¬‿¬)", "smirk sly playful", "Cool"),
    TextGlyphItem("(ง ˙ω˙)ว", "dance playful wiggle", "Cool"),
    TextGlyphItem("ƪ(˘⌣˘)ʃ", "chill dance relax", "Cool"),
    // Animals
    TextGlyphItem("ʕ•ᴥ•ʔ", "bear animal cute", "Animals"),
    TextGlyphItem("(=^･ω･^=)", "cat kitty meow animal", "Animals"),
    TextGlyphItem("(^・x・^)", "cat bunny animal", "Animals"),
    TextGlyphItem("▼・ᴥ・▼", "dog puppy animal", "Animals"),
    TextGlyphItem("／(˃ᆺ˂)＼", "rabbit bunny animal", "Animals"),
    TextGlyphItem("(・⊝・)", "bird penguin animal", "Animals"),
)

val SymbolItems: List<TextGlyphItem> = listOf(
    // Arrows
    TextGlyphItem("←", "left arrow back", "Arrows"),
    TextGlyphItem("→", "right arrow next", "Arrows"),
    TextGlyphItem("↑", "up arrow", "Arrows"),
    TextGlyphItem("↓", "down arrow", "Arrows"),
    TextGlyphItem("↔", "left right arrow both", "Arrows"),
    TextGlyphItem("↕", "up down arrow", "Arrows"),
    TextGlyphItem("↗", "up right arrow diagonal", "Arrows"),
    TextGlyphItem("↘", "down right arrow diagonal", "Arrows"),
    TextGlyphItem("↙", "down left arrow diagonal", "Arrows"),
    TextGlyphItem("↖", "up left arrow diagonal", "Arrows"),
    TextGlyphItem("⇒", "double right arrow implies", "Arrows"),
    TextGlyphItem("⇐", "double left arrow", "Arrows"),
    TextGlyphItem("⇔", "double arrow iff", "Arrows"),
    TextGlyphItem("➜", "heavy right arrow", "Arrows"),
    TextGlyphItem("↩", "return arrow undo", "Arrows"),
    TextGlyphItem("↪", "forward arrow redo", "Arrows"),
    TextGlyphItem("↺", "counterclockwise refresh", "Arrows"),
    TextGlyphItem("↻", "clockwise refresh", "Arrows"),
    // Math
    TextGlyphItem("±", "plus minus math", "Math"),
    TextGlyphItem("×", "multiply times cross math", "Math"),
    TextGlyphItem("÷", "divide division math", "Math"),
    TextGlyphItem("≠", "not equal math", "Math"),
    TextGlyphItem("≈", "approx approximately math", "Math"),
    TextGlyphItem("≤", "less than equal math", "Math"),
    TextGlyphItem("≥", "greater than equal math", "Math"),
    TextGlyphItem("∞", "infinity math", "Math"),
    TextGlyphItem("√", "square root radical math", "Math"),
    TextGlyphItem("∑", "sum sigma math", "Math"),
    TextGlyphItem("∏", "product pi math", "Math"),
    TextGlyphItem("∫", "integral calculus math", "Math"),
    TextGlyphItem("∂", "partial derivative math", "Math"),
    TextGlyphItem("∆", "delta triangle change math", "Math"),
    TextGlyphItem("π", "pi math", "Math"),
    TextGlyphItem("°", "degree temperature angle", "Math"),
    TextGlyphItem("‰", "per mille percent", "Math"),
    TextGlyphItem("∴", "therefore math", "Math"),
    TextGlyphItem("∵", "because math", "Math"),
    TextGlyphItem("∈", "element in set math", "Math"),
    TextGlyphItem("∉", "not element set math", "Math"),
    TextGlyphItem("⊂", "subset math", "Math"),
    TextGlyphItem("∪", "union set math", "Math"),
    TextGlyphItem("∩", "intersection set math", "Math"),
    // Fractions & Powers
    TextGlyphItem("½", "half one half fraction", "Fractions"),
    TextGlyphItem("⅓", "one third fraction", "Fractions"),
    TextGlyphItem("⅔", "two thirds fraction", "Fractions"),
    TextGlyphItem("¼", "quarter one fourth fraction", "Fractions"),
    TextGlyphItem("¾", "three fourths fraction", "Fractions"),
    TextGlyphItem("⅕", "one fifth fraction", "Fractions"),
    TextGlyphItem("⅛", "one eighth fraction", "Fractions"),
    TextGlyphItem("⁰", "superscript zero power", "Fractions"),
    TextGlyphItem("¹", "superscript one power", "Fractions"),
    TextGlyphItem("²", "squared superscript two power", "Fractions"),
    TextGlyphItem("³", "cubed superscript three power", "Fractions"),
    TextGlyphItem("⁴", "superscript four power", "Fractions"),
    TextGlyphItem("⁵", "superscript five power", "Fractions"),
    TextGlyphItem("ⁿ", "superscript n power", "Fractions"),
    TextGlyphItem("₀", "subscript zero", "Fractions"),
    TextGlyphItem("₁", "subscript one", "Fractions"),
    TextGlyphItem("₂", "subscript two", "Fractions"),
    TextGlyphItem("₃", "subscript three", "Fractions"),
    // Currency
    TextGlyphItem("$", "dollar usd currency money", "Currency"),
    TextGlyphItem("€", "euro eur currency money", "Currency"),
    TextGlyphItem("£", "pound gbp currency money", "Currency"),
    TextGlyphItem("¥", "yen yuan jpy currency money", "Currency"),
    TextGlyphItem("₹", "indian rupee inr currency money", "Currency"),
    TextGlyphItem("₨", "rupee pkr currency money", "Currency"),
    TextGlyphItem("₽", "ruble rub currency money", "Currency"),
    TextGlyphItem("₩", "won krw currency money", "Currency"),
    TextGlyphItem("₺", "lira try currency money", "Currency"),
    TextGlyphItem("฿", "baht thb currency money", "Currency"),
    TextGlyphItem("₱", "peso php currency money", "Currency"),
    TextGlyphItem("₿", "bitcoin btc crypto money", "Currency"),
    TextGlyphItem("¢", "cent currency money", "Currency"),
    TextGlyphItem("¤", "currency generic", "Currency"),
    // Punctuation & Marks
    TextGlyphItem("—", "em dash long dash", "Marks"),
    TextGlyphItem("–", "en dash range", "Marks"),
    TextGlyphItem("…", "ellipsis dots", "Marks"),
    TextGlyphItem("•", "bullet dot", "Marks"),
    TextGlyphItem("·", "middle dot interpunct", "Marks"),
    TextGlyphItem("§", "section legal", "Marks"),
    TextGlyphItem("¶", "pilcrow paragraph", "Marks"),
    TextGlyphItem("†", "dagger footnote", "Marks"),
    TextGlyphItem("©", "copyright", "Marks"),
    TextGlyphItem("®", "registered trademark", "Marks"),
    TextGlyphItem("™", "trademark tm", "Marks"),
    TextGlyphItem("№", "numero number", "Marks"),
    TextGlyphItem("✓", "check tick yes done", "Marks"),
    TextGlyphItem("✗", "cross x no fail", "Marks"),
    TextGlyphItem("★", "star filled favorite", "Marks"),
    TextGlyphItem("☆", "star outline", "Marks"),
    TextGlyphItem("♪", "music note", "Marks"),
    TextGlyphItem("♫", "music notes", "Marks"),
    TextGlyphItem("«", "left guillemet quote", "Marks"),
    TextGlyphItem("»", "right guillemet quote", "Marks"),
    TextGlyphItem("“", "left double quote", "Marks"),
    TextGlyphItem("”", "right double quote", "Marks"),
    // Shapes & Box
    TextGlyphItem("▪", "small black square bullet", "Shapes"),
    TextGlyphItem("▫", "small white square bullet", "Shapes"),
    TextGlyphItem("■", "black square", "Shapes"),
    TextGlyphItem("□", "white square", "Shapes"),
    TextGlyphItem("◆", "black diamond", "Shapes"),
    TextGlyphItem("◇", "white diamond", "Shapes"),
    TextGlyphItem("●", "black circle bullet", "Shapes"),
    TextGlyphItem("○", "white circle", "Shapes"),
    TextGlyphItem("▸", "right triangle bullet", "Shapes"),
    TextGlyphItem("▾", "down triangle", "Shapes"),
    TextGlyphItem("♠", "spade suit card", "Shapes"),
    TextGlyphItem("♥", "heart suit card", "Shapes"),
    TextGlyphItem("♦", "diamond suit card", "Shapes"),
    TextGlyphItem("♣", "club suit card", "Shapes"),
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TextGlyphGrid(
    items: List<TextGlyphItem>,
    columns: Int,
    onSelect: (TextGlyphItem) -> Unit,
    leadingNav: (@Composable () -> Unit)?,
    trailingNav: (@Composable () -> Unit)?,
    isSearching: Boolean,
    searchFilter: String,
    showBottomBar: Boolean,
    favoritedValues: Set<String> = emptySet(),
    onLongPress: ((TextGlyphItem) -> Unit)? = null,
) {
    val categories = remember(items) { listOf("All") + items.map { it.category }.distinct() }
    var selectedCategory by remember(items) { mutableStateOf("All") }
    val filtered = remember(items, selectedCategory, isSearching, searchFilter) {
        filterGlyphItems(items, selectedCategory, isSearching, searchFilter)
    }

    val containerBg = LocalKeyboardScheme.current.keyboardContainer
    val tileBg = LocalKeyboardScheme.current.keyboardSurface
    val textColor = LocalKeyboardScheme.current.onKeyboardContainer
    val starColor = MaterialTheme.colorScheme.primary

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.0f)
                .background(containerBg, RoundedCornerShape(9.dp))
        ) {
            if (filtered.isEmpty()) {
                Text(
                    text = "No results found",
                    style = Typography.SmallMl,
                    color = textColor.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { "${it.category}:${it.value}" }) { item ->
                        val isFav = item.value in favoritedValues
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tileBg)
                                .combinedClickable(
                                    onClick = { onSelect(item) },
                                    onLongClick = onLongPress?.let { cb -> { cb(item) } }
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (columns <= 3) {
                                AutoFitText(
                                    text = item.value,
                                    style = Typography.SmallMl.copy(
                                        color = textColor,
                                        fontSize = 15.sp,
                                    )
                                )
                            } else {
                                Text(
                                    text = item.value,
                                    color = textColor,
                                    fontSize = 20.sp,
                                    maxLines = 1,
                                )
                            }
                            if (isFav) {
                                Text(
                                    text = "★",
                                    color = starColor,
                                    fontSize = 8.sp,
                                    modifier = Modifier.align(Alignment.TopEnd)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showBottomBar) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                leadingNav?.invoke()
                LazyRow(
                    modifier = Modifier
                        .weight(1.0f)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(categories) { category ->
                        val isSelected = category == selectedCategory
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else LocalKeyboardScheme.current.keyboardContainer
                                )
                                .clickable { selectedCategory = category }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = category,
                                style = Typography.SmallMl,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                else LocalKeyboardScheme.current.onKeyboardContainer,
                            )
                        }
                    }
                }
                trailingNav?.invoke()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FavoritesGlyphGrid(
    items: List<FavoriteGlyph>,
    onSelect: (FavoriteGlyph) -> Unit,
    onRemove: (FavoriteGlyph) -> Unit,
    leadingNav: (@Composable () -> Unit)?,
    trailingNav: (@Composable () -> Unit)?,
    isSearching: Boolean,
    searchFilter: String,
    showBottomBar: Boolean,
    extraKeywords: (FavoriteGlyph) -> List<String> = { emptyList() },
) {
    val filtered = remember(items, isSearching, searchFilter, extraKeywords) {
        filterFavoriteGlyphs(items, isSearching, searchFilter, extraKeywords)
    }

    val containerBg = LocalKeyboardScheme.current.keyboardContainer
    val tileBg = LocalKeyboardScheme.current.keyboardSurface
    val textColor = LocalKeyboardScheme.current.onKeyboardContainer
    val compatFamily = LocalCompatEmojiFamily.current
    val emojiTypeface = LocalCompatEmojiTypeface.current

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1.0f)
                .background(containerBg, RoundedCornerShape(9.dp))
        ) {
            if (filtered.isEmpty()) {
                Text(
                    text = if (items.isEmpty()) {
                        "Long-press any emoji, kaomoji, or symbol to pin it here"
                    } else {
                        "No results found"
                    },
                    style = Typography.SmallMl,
                    color = textColor.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(6),
                    contentPadding = PaddingValues(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(
                        items = filtered,
                        key = { "${it.type.code}:${it.value}" },
                        span = { item ->
                            val wide = item.type == FavoriteGlyphType.Kaomoji ||
                                item.type == FavoriteGlyphType.AsciiEmoji
                            GridItemSpan(if (wide) 2 else 1)
                        }
                    ) { item ->
                        val isWide = item.type == FavoriteGlyphType.Kaomoji ||
                            item.type == FavoriteGlyphType.AsciiEmoji
                        Box(
                            modifier = Modifier
                                .height(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(tileBg)
                                .combinedClickable(
                                    onClick = { onSelect(item) },
                                    onLongClick = { onRemove(item) }
                                )
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isWide) {
                                AutoFitText(
                                    text = item.value,
                                    style = Typography.SmallMl.copy(
                                        color = textColor,
                                        fontSize = 15.sp,
                                    )
                                )
                            } else {
                                val family = if (item.type == FavoriteGlyphType.Emoji && emojiNeedsCompat(item.value, emojiTypeface)) {
                                    compatFamily
                                } else {
                                    null
                                }
                                Text(
                                    text = item.value,
                                    color = textColor,
                                    fontFamily = family,
                                    fontSize = if (item.type == FavoriteGlyphType.Emoji) 22.sp else 20.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showBottomBar) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                leadingNav?.invoke()
                if (items.isNotEmpty()) {
                    Text(
                        text = "Long-press an item to remove",
                        style = Typography.SmallMl,
                        color = textColor.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1.0f),
                        maxLines = 1,
                    )
                } else {
                    Spacer(Modifier.weight(1.0f))
                }
                trailingNav?.invoke()
            }
        }
    }
}
