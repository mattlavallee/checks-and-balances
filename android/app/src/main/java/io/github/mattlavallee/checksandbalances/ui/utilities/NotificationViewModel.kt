package io.github.mattlavallee.checksandbalances.ui.utilities

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class NotificationViewModel(application: Application): AndroidViewModel(application) {
    private val _notificationEvents = Channel<String>(Channel.BUFFERED)
    val notificationEvents = _notificationEvents.receiveAsFlow()

    fun showNotification(message: String) {
        _notificationEvents.trySend(message)
    }
}