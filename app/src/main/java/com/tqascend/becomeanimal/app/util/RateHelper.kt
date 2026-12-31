package com.tqascend.becomeanimal.app.util

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.google.android.play.core.review.ReviewManagerFactory
import com.tqascend.becomeanimal.app.R
import com.tqascend.becomeanimal.app.model.Config

object RateHelper {
    /** Google Play in-app review; nếu không dùng được thì mở trang app trên store. */
    fun reviewApp(activity: Activity, onDone: () -> Unit) {
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                manager.launchReviewFlow(activity, task.result).addOnCompleteListener { onDone() }
            } else {
                openStore(activity)
                onDone()
            }
        }
    }

    fun openStore(activity: Activity) {
        val pkg = activity.packageName
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (e: Exception) {
            runCatching {
                activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")))
            }
        }
    }

    fun shareApp(activity: Activity) {
        val text = Str.get(R.string.share_app_text) +
            "\nhttps://play.google.com/store/apps/details?id=${activity.packageName}"
        activity.startActivity(
            Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
        )
    }

    fun openPolicy(activity: Activity) {
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Config.PRIVACY_URL))) }
    }
}
