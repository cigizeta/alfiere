package io.github.cigizeta.porreca.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.cigizeta.porreca.core.Porreca
import io.github.cigizeta.porreca.desktop.toast.registerIdentity
import io.github.cigizeta.porreca.desktop.toast.showToast
import io.github.cigizeta.porreca.ui.App

fun main(args: Array<String>) {
    // Temporary: proves WinRT toasts from a plain JVM before the --check code is written.
    if (args.size == 2 && args[0] == "--toast-spike") {
        registerIdentity()
        showToast("Toast spike", "Click to open ${args[1]}", args[1])
        return
    }
    application {
        Window(onCloseRequest = ::exitApplication, title = Porreca.NAME) {
            App()
        }
    }
}
