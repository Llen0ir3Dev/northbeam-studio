package dev.northbeam.studio

import android.content.Context
import dev.northbeam.chat.ChatModule
import dev.northbeam.chat.DisabledChatModule
import dev.northbeam.datastore.LocalStore
import dev.northbeam.datastore.SecureSecrets
import dev.northbeam.engine.StudioEngine

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val localStore = LocalStore(appContext)
    val secrets = SecureSecrets(appContext)
    val chat: ChatModule = DisabledChatModule
    val engine = StudioEngine(appContext, secrets)
}
