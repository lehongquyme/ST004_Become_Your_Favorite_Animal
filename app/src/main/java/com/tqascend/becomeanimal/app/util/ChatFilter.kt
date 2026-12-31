package com.tqascend.becomeanimal.app.util

/**
 * Lọc chat cho trẻ em (chạy trên máy, áp dụng cả tin gửi đi lẫn tin nhận về):
 * - tối đa [MAX] ký tự;
 * - che toàn bộ chữ số (không chia sẻ số điện thoại, tuổi, địa chỉ nhà);
 * - chặn hẳn email / đường link;
 * - che từ xấu (tiếng Anh + tiếng Việt) bằng ★.
 */
object ChatFilter {
    const val MAX = 40

    private val badWords = setOf(
        // English
        "fuck", "fucking", "fucker", "shit", "bitch", "bastard", "damn", "ass", "asshole", "dick", "pussy", "cock",
        "sex", "sexy", "porn", "nude", "naked", "kill", "die", "stupid", "idiot", "dumb", "loser", "hate", "ugly",
        "shut", "wtf", "stfu", "fat", "retard", "slut", "whore", "crap",
        // Tiếng Việt (có dấu và không dấu)
        "đm", "dm", "đmm", "dmm", "đéo", "deo", "địt", "dit", "lồn", "cặc", "buồi", "đĩ", "ngu", "đần", "khốn",
        "cút", "vcl", "vl", "clm", "cmm", "cc", "đcm", "dcm", "mẹ mày", "chết", "điên", "xấu xí", "óc chó", "oc cho"
    )
    private val linkLike = Regex("""(@|https?:|www\.|\.(com|net|org|vn|io|me|gg|co|app|ly)\b)""", RegexOption.IGNORE_CASE)
    private val word = Regex("""[\p{L}\p{M}]+""")

    /** Trả về câu đã lọc, hoặc null nếu bị chặn/trống. */
    fun clean(raw: String): String? {
        var s = raw.replace(Regex("""\s+"""), " ").trim().take(MAX)
        if (s.isEmpty() || linkLike.containsMatchIn(s)) return null
        s = s.replace(Regex("""\d"""), "*")
        // cụm 2 từ trước, rồi từng từ
        badWords.filter { ' ' in it }.forEach { phrase ->
            s = s.replace(Regex(Regex.escape(phrase), RegexOption.IGNORE_CASE)) { "★".repeat(it.value.length) }
        }
        s = word.replace(s) { m -> if (m.value.lowercase() in badWords) "★".repeat(m.value.length) else m.value }
        return s.takeIf { it.any { c -> c.isLetter() || !c.isWhitespace() } }
    }

    /** true nếu câu gốc bị sửa hoặc bị chặn (để nhắc bé nói lời hay). */
    fun wasChanged(raw: String): Boolean = clean(raw) != raw.replace(Regex("""\s+"""), " ").trim().take(MAX)
}
