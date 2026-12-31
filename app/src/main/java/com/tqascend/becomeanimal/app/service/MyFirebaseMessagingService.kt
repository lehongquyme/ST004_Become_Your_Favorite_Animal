package com.tqascend.becomeanimal.app.service

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class MyFirebaseMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // Gửi token lên server nếu cần gửi thông báo tới riêng thiết bị này.
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        // Xử lý data payload / notification payload khi app đang mở (foreground).
    }
}
