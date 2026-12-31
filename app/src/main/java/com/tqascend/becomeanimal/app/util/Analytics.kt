package com.tqascend.becomeanimal.app.util

import android.os.Bundle
import com.leking.ads.event.AdmobEvent

/**
 * Log event lên Firebase qua Adsmod (giống logEvent của ST001).
 * Tên event chỉ gồm chữ thường, số, dấu gạch dưới và tối đa 40 ký tự (giới hạn của Firebase).
 */
object Analytics {
    fun log(name: String, item: String? = null) {
        val bundle = Bundle().apply { if (item != null) putString("item", item) }
        runCatching { AdmobEvent.logEvent(Str.app, name.take(40), bundle) }
    }
}
