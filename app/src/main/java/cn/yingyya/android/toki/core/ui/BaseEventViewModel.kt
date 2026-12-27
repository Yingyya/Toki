package cn.yingyya.android.toki.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * 带一次性事件能力的 ViewModel 基类
 * @param E 事件类型，通常用 sealed interface 定义
 */
abstract class BaseEventViewModel<E : Any> : ViewModel() {

    private val _events = Channel<E>(Channel.BUFFERED)
    val events: Flow<E> = _events.receiveAsFlow()

    protected fun sendEvent(event: E) {
        viewModelScope.launch {
            _events.send(event)
        }
    }

    protected fun trySendEvent(event: E): Boolean =
        _events.trySend(event).isSuccess

    override fun onCleared() {
        _events.close()
    }
}

@Composable
fun <E : Any> BaseEventViewModel<E>.CollectEvent(
    onEvent: (E) -> Unit
) {
    LaunchedEffect(this) {
        events.collect(onEvent)
    }
}