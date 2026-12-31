package com.tqascend.becomeanimal.app.model

import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import com.tqascend.becomeanimal.app.R

// ── Đồ trang trí mua bằng xu (xu kiếm trong game, KHÔNG có mua bằng tiền thật) ──
enum class Slot { HEAD, FACE }

data class Accessory(val id: String, val emoji: String, @StringRes val nameRes: Int, val price: Int, val slot: Slot, val minLevel: Int = 1)

object Accessories {
    val all = listOf(
        Accessory("flower", "🌸", R.string.acc_flower, 30, Slot.HEAD),
        Accessory("bow", "🎀", R.string.acc_bow, 40, Slot.HEAD),
        Accessory("cap", "🧢", R.string.acc_cap, 50, Slot.HEAD, 2),
        Accessory("glasses", "🕶️", R.string.acc_glasses, 60, Slot.FACE, 2),
        Accessory("tophat", "🎩", R.string.acc_tophat, 80, Slot.HEAD, 3),
        Accessory("party", "🥳", R.string.acc_party, 90, Slot.FACE, 3),
        Accessory("gradcap", "🎓", R.string.acc_gradcap, 100, Slot.HEAD, 4),
        Accessory("crown", "👑", R.string.acc_crown, 150, Slot.HEAD, 5)
    )
    fun byId(id: String?) = all.firstOrNull { it.id == id }
}

// ── Bản đồ ───────────────────────────────────────────────────────────────────
enum class SpotType { FISHING, ORCHARD, SHOP, HOUSE, BOARD }

data class Spot(val type: SpotType, val pos: Offset, val emoji: String, @StringRes val actionRes: Int)

/** Bạn thú do máy điều khiển: đi dạo quanh [home], có câu chào riêng. */
data class Npc(val id: String, val emoji: String, @StringRes val nameRes: Int, val home: Offset, val lines: List<Int>)

object Town {
    /** Kích thước thế giới, tính bằng dp. */
    const val W = 1200f
    const val H = 1600f
    val start = Offset(600f, 880f)

    // hồ nước (không đi vào được)
    val pondCenter = Offset(260f, 360f)
    const val pondRx = 180f
    const val pondRy = 125f
    // đài phun nước giữa quảng trường
    val fountain = Offset(600f, 780f)
    const val fountainR = 48f

    val spots = listOf(
        Spot(SpotType.FISHING, Offset(260f, 520f), "🎣", R.string.act_fish),
        Spot(SpotType.ORCHARD, Offset(960f, 470f), "🧺", R.string.act_orchard),
        Spot(SpotType.SHOP, Offset(280f, 1200f), "🏪", R.string.act_shop),
        Spot(SpotType.HOUSE, Offset(930f, 1200f), "🏡", R.string.act_house),
        Spot(SpotType.BOARD, Offset(700f, 700f), "📋", R.string.act_board)
    )

    val npcs = listOf(
        Npc("bella", "🐰", R.string.npc_bella, Offset(480f, 950f), listOf(R.string.npc_bella_1, R.string.npc_bella_2)),
        Npc("pip", "🐼", R.string.npc_pip, Offset(900f, 620f), listOf(R.string.npc_pip_1, R.string.npc_pip_2)),
        Npc("finn", "🦊", R.string.npc_finn, Offset(330f, 640f), listOf(R.string.npc_finn_1, R.string.npc_finn_2)),
        Npc("bruno", "🐻", R.string.npc_bruno, Offset(760f, 1150f), listOf(R.string.npc_bruno_1, R.string.npc_bruno_2)),
        Npc("penny", "🐷", R.string.npc_penny, Offset(420f, 1300f), listOf(R.string.npc_penny_1, R.string.npc_penny_2)),
        Npc("kiki", "🐨", R.string.npc_kiki, Offset(820f, 300f), listOf(R.string.npc_kiki_1, R.string.npc_kiki_2))
    )

    /** Câu bạn thú tự nói khi đi dạo. */
    val ambient = listOf(R.string.amb_1, R.string.amb_2, R.string.amb_3, R.string.amb_4, R.string.amb_5, R.string.amb_6)
}

/**
 * Chat nhanh: chỉ chọn câu/emoji có sẵn, không gõ chữ tự do (an toàn cho trẻ em, không lộ thông tin cá nhân).
 * [replies] song song với [phrases]: câu bạn thú trả lời.
 */
object QuickChat {
    val phrases = listOf(R.string.qc_hi, R.string.qc_play, R.string.qc_cool, R.string.qc_fish, R.string.qc_love, R.string.qc_thanks, R.string.qc_haha, R.string.qc_bye)
    val replies = listOf(R.string.qr_hi, R.string.qr_play, R.string.qr_cool, R.string.qr_fish, R.string.qr_love, R.string.qr_thanks, R.string.qr_haha, R.string.qr_bye)
    val emojis = listOf("😀", "😍", "😮", "😢", "👍", "❤️", "🎉", "🐾", "😴", "🤩")
    val emojiReplies = listOf("😄", "🥰", "🤗", "👍", "🎉", "❤️")
}

// ── Nhiệm vụ hằng ngày ───────────────────────────────────────────────────────
enum class QuestType { FISH, FRUIT, TALK, CHAT }

data class Quest(val type: QuestType, val goal: Int, val reward: Int, @StringRes val titleRes: Int)

object Quests {
    val daily = listOf(
        Quest(QuestType.FISH, 3, 30, R.string.quest_fish),
        Quest(QuestType.FRUIT, 15, 30, R.string.quest_fruit),
        Quest(QuestType.TALK, 3, 20, R.string.quest_talk),
        Quest(QuestType.CHAT, 5, 15, R.string.quest_chat)
    )
}

/** Cá câu được: emoji, số xu, độ hiếm (trọng số). */
data class Catch(val emoji: String, val coins: Int, val weight: Int)

object Catches {
    val all = listOf(
        Catch("🐟", 5, 40), Catch("🐠", 8, 25), Catch("🦐", 6, 20), Catch("🐡", 10, 12),
        Catch("🦀", 12, 10), Catch("🐙", 15, 6), Catch("👢", 1, 8), Catch("💎", 30, 2)
    )
    fun random(r: kotlin.random.Random = kotlin.random.Random): Catch {
        var n = r.nextInt(all.sumOf { it.weight })
        for (c in all) { n -= c.weight; if (n < 0) return c }
        return all.first()
    }
}
