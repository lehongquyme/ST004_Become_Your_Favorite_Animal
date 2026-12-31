package com.tqascend.becomeanimal.app.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.tqascend.becomeanimal.app.R

object Config {
    // TODO: thay bằng link chính sách bảo mật thật của app trước khi phát hành
    const val PRIVACY_URL = "https://sites.google.com/view/become-your-favorite-animal/home"
}

/** 6 nét tính cách dùng để tính điểm quiz. */
enum class Trait { BRAVE, CALM, SOCIAL, CLEVER, PLAYFUL, LOYAL }

// ── Mặt nạ con vật (vẽ bằng Canvas, không cần ảnh) ───────────────────────────
enum class EarShape { TRIANGLE, ROUND, LONG, FLOPPY, MANE }
enum class NoseShape { TRIANGLE, ROUND, SNOUT }

data class MaskStyle(
    val ears: EarShape,
    val earColor: Color,
    val innerColor: Color,
    val nose: NoseShape,
    val noseColor: Color,
    val whiskers: Boolean = false,
    val stripes: Boolean = false,
    val blush: Boolean = false,
    val maneColor: Color = earColor
)

data class Animal(
    val id: String,
    val emoji: String,
    @StringRes val nameRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val descRes: Int,
    val color: Color,
    /** Nét chính (x2 điểm) và nét phụ (x1 điểm). */
    val primary: Trait,
    val secondary: Trait,
    val mask: MaskStyle
)

object Animals {
    private val black = Color(0xFF212121)
    private val pink = Color(0xFFFF8FA3)

    val all = listOf(
        Animal("lion", "🦁", R.string.a_lion, R.string.a_lion_title, R.string.a_lion_desc, Color(0xFFFFA726), Trait.BRAVE, Trait.SOCIAL,
            MaskStyle(EarShape.MANE, Color(0xFFFFB74D), Color(0xFFFFE0B2), NoseShape.TRIANGLE, Color(0xFF5D4037), whiskers = true, maneColor = Color(0xFFE65100))),
        Animal("tiger", "🐯", R.string.a_tiger, R.string.a_tiger_title, R.string.a_tiger_desc, Color(0xFFFF7043), Trait.BRAVE, Trait.CALM,
            MaskStyle(EarShape.TRIANGLE, Color(0xFFFF8F00), Color(0xFFFFF3E0), NoseShape.TRIANGLE, Color(0xFFD84315), whiskers = true, stripes = true)),
        Animal("wolf", "🐺", R.string.a_wolf, R.string.a_wolf_title, R.string.a_wolf_desc, Color(0xFF78909C), Trait.LOYAL, Trait.BRAVE,
            MaskStyle(EarShape.TRIANGLE, Color(0xFF78909C), Color(0xFFECEFF1), NoseShape.ROUND, black)),
        Animal("dog", "🐶", R.string.a_dog, R.string.a_dog_title, R.string.a_dog_desc, Color(0xFF8D6E63), Trait.LOYAL, Trait.PLAYFUL,
            MaskStyle(EarShape.FLOPPY, Color(0xFF8D6E63), Color(0xFFBCAAA4), NoseShape.ROUND, black, blush = true)),
        Animal("cat", "🐱", R.string.a_cat, R.string.a_cat_title, R.string.a_cat_desc, Color(0xFFAB47BC), Trait.CALM, Trait.CLEVER,
            MaskStyle(EarShape.TRIANGLE, Color(0xFF616161), pink, NoseShape.TRIANGLE, pink, whiskers = true, blush = true)),
        Animal("koala", "🐨", R.string.a_koala, R.string.a_koala_title, R.string.a_koala_desc, Color(0xFF90A4AE), Trait.CALM, Trait.LOYAL,
            MaskStyle(EarShape.ROUND, Color(0xFF9E9E9E), Color(0xFFF5F5F5), NoseShape.ROUND, Color(0xFF424242))),
        Animal("bear", "🐻", R.string.a_bear, R.string.a_bear_title, R.string.a_bear_desc, Color(0xFF6D4C41), Trait.CALM, Trait.BRAVE,
            MaskStyle(EarShape.ROUND, Color(0xFF6D4C41), Color(0xFFD7B899), NoseShape.ROUND, Color(0xFF3E2723), blush = true)),
        Animal("fox", "🦊", R.string.a_fox, R.string.a_fox_title, R.string.a_fox_desc, Color(0xFFFF6D00), Trait.CLEVER, Trait.PLAYFUL,
            MaskStyle(EarShape.TRIANGLE, Color(0xFFFF6D00), Color(0xFFFFFFFF), NoseShape.ROUND, black, whiskers = true)),
        Animal("mouse", "🐭", R.string.a_mouse, R.string.a_mouse_title, R.string.a_mouse_desc, Color(0xFF9FA8DA), Trait.CLEVER, Trait.SOCIAL,
            MaskStyle(EarShape.ROUND, Color(0xFFBDBDBD), pink, NoseShape.ROUND, pink, whiskers = true)),
        Animal("rabbit", "🐰", R.string.a_rabbit, R.string.a_rabbit_title, R.string.a_rabbit_desc, Color(0xFFF06292), Trait.PLAYFUL, Trait.SOCIAL,
            MaskStyle(EarShape.LONG, Color(0xFFFAFAFA), pink, NoseShape.TRIANGLE, pink, whiskers = true, blush = true)),
        Animal("panda", "🐼", R.string.a_panda, R.string.a_panda_title, R.string.a_panda_desc, Color(0xFF66BB6A), Trait.PLAYFUL, Trait.CALM,
            MaskStyle(EarShape.ROUND, black, Color(0xFF424242), NoseShape.ROUND, black, blush = true)),
        Animal("pig", "🐷", R.string.a_pig, R.string.a_pig_title, R.string.a_pig_desc, Color(0xFFEC407A), Trait.SOCIAL, Trait.PLAYFUL,
            MaskStyle(EarShape.TRIANGLE, Color(0xFFF8A5C2), Color(0xFFF06292), NoseShape.SNOUT, Color(0xFFF8A5C2), blush = true))
    )

    fun byId(id: String?): Animal? = all.firstOrNull { it.id == id }
}

/** Sticker trang trí thêm lên ảnh: [FREE] cái đầu dùng ngay, mỗi con vật sưu tập được mở thêm 1 cái. */
object Stickers {
    const val FREE = 8
    fun unlocked(collectedCount: Int) = (FREE + collectedCount).coerceAtMost(all.size)
    val all = listOf("👑", "🎀", "🕶️", "🎩", "🌸", "💖", "✨", "⭐", "🐾", "🦴", "🍖", "🥕", "🎋", "🧀", "🌈", "🔥", "😻", "💤", "🎉", "🍀")
}
