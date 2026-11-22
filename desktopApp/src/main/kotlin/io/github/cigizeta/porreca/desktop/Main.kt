package io.github.cigizeta.porreca.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.cigizeta.porreca.core.Porreca
import io.github.cigizeta.porreca.ui.App

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = Porreca.NAME) {
        App()
    }
}
