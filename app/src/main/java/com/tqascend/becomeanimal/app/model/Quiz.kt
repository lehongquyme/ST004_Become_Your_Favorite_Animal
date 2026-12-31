package com.tqascend.becomeanimal.app.model

import androidx.annotation.StringRes
import com.tqascend.becomeanimal.app.R

class Answer(val emoji: String, @StringRes val text: Int, val traits: List<Trait>)
class Question(@StringRes val text: Int, val answers: List<Answer>)

/**
 * Quiz tính cách: mỗi câu trả lời cộng 1 điểm cho 1-2 nét tính cách.
 * Điểm của con vật = 2 x điểm nét chính + điểm nét phụ; điểm cao nhất là con vật của bạn.
 */
object Quiz {
    val questions = listOf(
        Question(R.string.q1, listOf(
            Answer("🏕️", R.string.q1_a, listOf(Trait.BRAVE)),
            Answer("🛋️", R.string.q1_b, listOf(Trait.CALM)),
            Answer("🎉", R.string.q1_c, listOf(Trait.SOCIAL, Trait.PLAYFUL)),
            Answer("🧩", R.string.q1_d, listOf(Trait.CLEVER))
        )),
        Question(R.string.q2, listOf(
            Answer("🛡️", R.string.q2_a, listOf(Trait.LOYAL)),
            Answer("😂", R.string.q2_b, listOf(Trait.PLAYFUL)),
            Answer("💡", R.string.q2_c, listOf(Trait.CLEVER)),
            Answer("🧘", R.string.q2_d, listOf(Trait.CALM))
        )),
        Question(R.string.q3, listOf(
            Answer("⚡", R.string.q3_a, listOf(Trait.BRAVE)),
            Answer("🗺️", R.string.q3_b, listOf(Trait.CLEVER, Trait.CALM)),
            Answer("🤝", R.string.q3_c, listOf(Trait.SOCIAL, Trait.LOYAL)),
            Answer("🎲", R.string.q3_d, listOf(Trait.PLAYFUL))
        )),
        Question(R.string.q4, listOf(
            Answer("🌙", R.string.q4_a, listOf(Trait.CALM)),
            Answer("☀️", R.string.q4_b, listOf(Trait.PLAYFUL, Trait.SOCIAL)),
            Answer("🌅", R.string.q4_c, listOf(Trait.LOYAL)),
            Answer("⛈️", R.string.q4_d, listOf(Trait.BRAVE))
        )),
        Question(R.string.q5, listOf(
            Answer("🍕", R.string.q5_a, listOf(Trait.SOCIAL)),
            Answer("🍣", R.string.q5_b, listOf(Trait.CLEVER)),
            Answer("🍯", R.string.q5_c, listOf(Trait.CALM, Trait.LOYAL)),
            Answer("🌶️", R.string.q5_d, listOf(Trait.BRAVE, Trait.PLAYFUL))
        )),
        Question(R.string.q6, listOf(
            Answer("🦸", R.string.q6_a, listOf(Trait.BRAVE, Trait.LOYAL)),
            Answer("🔮", R.string.q6_b, listOf(Trait.CLEVER)),
            Answer("🗣️", R.string.q6_c, listOf(Trait.SOCIAL)),
            Answer("🌿", R.string.q6_d, listOf(Trait.CALM))
        )),
        Question(R.string.q7, listOf(
            Answer("📚", R.string.q7_a, listOf(Trait.CLEVER, Trait.CALM)),
            Answer("⚽", R.string.q7_b, listOf(Trait.PLAYFUL, Trait.BRAVE)),
            Answer("🎤", R.string.q7_c, listOf(Trait.SOCIAL)),
            Answer("🐕", R.string.q7_d, listOf(Trait.LOYAL))
        )),
        Question(R.string.q8, listOf(
            Answer("👑", R.string.q8_a, listOf(Trait.BRAVE, Trait.SOCIAL)),
            Answer("🫶", R.string.q8_b, listOf(Trait.LOYAL)),
            Answer("🤹", R.string.q8_c, listOf(Trait.PLAYFUL)),
            Answer("🦉", R.string.q8_d, listOf(Trait.CLEVER))
        ))
    )

    /** Trả về con vật hợp nhất với danh sách câu trả lời (chỉ số đáp án của từng câu). */
    fun result(picks: List<Int>): Animal {
        val score = HashMap<Trait, Int>()
        picks.forEachIndexed { q, a ->
            questions.getOrNull(q)?.answers?.getOrNull(a)?.traits?.forEach { score[it] = (score[it] ?: 0) + 1 }
        }
        fun s(t: Trait) = score[t] ?: 0
        // Hoà điểm thì ưu tiên nét chính cao hơn, rồi tới thứ tự cố định theo lựa chọn (để cùng đáp án luôn ra cùng con)
        val seed = picks.fold(7) { acc, i -> acc * 31 + i }
        return Animals.all.maxWith(
            compareBy<Animal>({ 2 * s(it.primary) + s(it.secondary) }, { s(it.primary) }, { (it.id.hashCode() xor seed) and 0xFFFF })
        )
    }
}
