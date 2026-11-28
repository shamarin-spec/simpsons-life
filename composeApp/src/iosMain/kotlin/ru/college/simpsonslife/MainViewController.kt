package ru.college.simpsonslife

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import platform.UIKit.UIViewController
import ru.college.simpsonslife.platform.iosPlatform

// Адрес игрового сервера для iOS-сборки
private const val SERVER_URL = "https://simpsons-life.onrender.com"

private val container: AppContainer by lazy {
    AppContainer(iosPlatform(SERVER_URL)).also { c ->
        // Свёрнутое приложение: игровое время и звук останавливаются (как onStart/onStop на Android)
        val center = NSNotificationCenter.defaultCenter
        center.addObserverForName(UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue) { _ ->
            c.setForeground(true)
        }
        center.addObserverForName(UIApplicationWillResignActiveNotification, null, NSOperationQueue.mainQueue) { _ ->
            c.setForeground(false)
        }
        c.setForeground(true)
    }
}

// Точка входа для Swift: экран приложения целиком
fun MainViewController(): UIViewController = ComposeUIViewController { App(container) }
