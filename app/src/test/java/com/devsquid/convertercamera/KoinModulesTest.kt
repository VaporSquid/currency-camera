package com.devsquid.convertercamera

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import com.devsquid.convertercamera.di.appModule
import com.devsquid.convertercamera.di.ocrModule
import com.devsquid.convertercamera.di.roomModule
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.verify

/**
 * Checks that every constructor parameter of every class registered in Koin has a definition, so
 * a missing one fails here instead of crashing the app when that screen is opened.
 */
@OptIn(KoinExperimentalAPI::class)
class KoinModulesTest {

    @Test
    fun allModulesResolve() {
        module { includes(roomModule, appModule, ocrModule) }.verify(
            extraTypes = listOf(
                // Supplied by Android / Koin at runtime rather than by a definition.
                Context::class,
                Application::class,
                SavedStateHandle::class,
                // MLKitTextScanner's recognizer factory, passed in as a lambda.
                Function1::class,
            )
        )
    }
}
