package com.tqascend.becomeanimal.app.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Kiểm tra mạng: có Internet thật (đã được hệ thống xác thực), không chỉ là đang bắt Wi-Fi. */
object Net {
    fun isOnline(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}

/** Trạng thái mạng dạng State cho Compose, tự cập nhật khi bật/tắt mạng. */
@Composable
fun rememberOnline(): State<Boolean> {
    val ctx = LocalContext.current.applicationContext
    val state = remember { mutableStateOf(Net.isOnline(ctx)) }
    DisposableEffect(Unit) {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { state.value = Net.isOnline(ctx) }
            override fun onLost(network: Network) { state.value = Net.isOnline(ctx) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { state.value = Net.isOnline(ctx) }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }
    return state
}
