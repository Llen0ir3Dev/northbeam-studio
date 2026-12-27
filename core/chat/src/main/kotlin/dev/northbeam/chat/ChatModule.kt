package dev.northbeam.chat

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Isolated chat module boundary. No chat backend, account, auth or networking is
 * implemented in this release; the UI shows an explicitly disabled placeholder.
 * This interface exists only so live chat can be added later without touching
 * studio, encoder, or publisher code.
 */
interface ChatModule {
    val available: Boolean
    val status: Flow<ChatStatus>
    fun connect(config: ChatConnectionConfig)
    fun disconnect()
}

data class ChatConnectionConfig(
    val platformLabel: String,
    val channelId: String,
)

enum class ChatStatus { DISABLED, CONNECTING, CONNECTED, ERROR }

object DisabledChatModule : ChatModule {
    override val available: Boolean = false
    override val status: Flow<ChatStatus> = flowOf(ChatStatus.DISABLED)
    override fun connect(config: ChatConnectionConfig) = Unit
    override fun disconnect() = Unit
}
