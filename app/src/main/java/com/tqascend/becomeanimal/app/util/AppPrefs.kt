package com.tqascend.becomeanimal.app.util

import android.content.Context

object AppPrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("app", Context.MODE_PRIVATE)

    fun isRated(ctx: Context) = p(ctx).getBoolean("rated", false)
    fun setRated(ctx: Context) = p(ctx).edit().putBoolean("rated", true).apply()
    fun backCount(ctx: Context) = p(ctx).getInt("back_count", 0)
    fun setBackCount(ctx: Context, n: Int) = p(ctx).edit().putInt("back_count", n).apply()

    /** Con vật của bạn (kết quả quiz gần nhất). */
    fun myAnimal(ctx: Context): String? = p(ctx).getString("my_animal", null)
    fun setMyAnimal(ctx: Context, id: String) = p(ctx).edit().putString("my_animal", id).putInt("quiz_count", quizCount(ctx) + 1).apply()
    fun quizCount(ctx: Context) = p(ctx).getInt("quiz_count", 0)

    /** Bộ sưu tập: các con vật bạn đã hoá thân (đã lưu ít nhất 1 ảnh). */
    fun collected(ctx: Context): Set<String> = p(ctx).getStringSet("collected", emptySet()).orEmpty().toSet()
    /** Thêm vào bộ sưu tập, trả về các con MỚI được thêm. */
    fun collect(ctx: Context, ids: Collection<String>): Set<String> {
        val old = collected(ctx)
        val added = ids.toSet() - old
        if (added.isNotEmpty()) p(ctx).edit().putStringSet("collected", old + added).apply()
        return added
    }
}
