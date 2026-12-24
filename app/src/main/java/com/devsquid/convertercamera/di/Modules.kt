package com.devsquid.convertercamera.di

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room.databaseBuilder
import com.devsquid.convertercamera.business.MLKitTextScanner
import com.devsquid.convertercamera.business.OcrScript
import com.devsquid.convertercamera.business.PriceConverter
import com.devsquid.convertercamera.business.TextParser
import com.devsquid.convertercamera.database.AppDatabase
import com.devsquid.convertercamera.database.SessionRepository
import com.devsquid.convertercamera.database.SettingsRepository
import com.devsquid.convertercamera.domain.CurrencyRepository
import com.devsquid.convertercamera.remote.ApiInterface
import com.devsquid.convertercamera.remote.FetchCurrencyDataTask
import com.devsquid.convertercamera.ui.appframe.AppFrameViewModel
import com.devsquid.convertercamera.ui.calculator.CalculatorViewModel
import com.devsquid.convertercamera.ui.camera.Camera
import com.devsquid.convertercamera.ui.camera.CameraViewModel
import com.devsquid.convertercamera.ui.selector.CurrencySelectorViewModel
import com.google.mlkit.vision.text.TextRecognizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.util.concurrent.Executor

/**
 * Qualifier for the scope that lives as long as the app process. Named so that a class asking for
 * a plain [CoroutineScope] fails to resolve instead of silently getting this one.
 */
val APP_SCOPE = named("appScope")

/** Top-level so there is only ever one DataStore for the "settings" file in the process. */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

val roomModule = module {
    single {
        databaseBuilder(
            androidContext(),
            AppDatabase::class.java, "cache_database"
        )
            .fallbackToDestructiveMigration(true)
            .build()
    }
    single { get<AppDatabase>().currencyDataDao() }
}

val appModule = module {
    single { CurrencyRepository(get()) }
    single { ApiInterface() }
    single { TextParser() }
    single(APP_SCOPE) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { FetchCurrencyDataTask(get(), get(), get(APP_SCOPE)) }
    single<DataStore<Preferences>> { androidContext().settingsDataStore }
    single { SessionRepository(get(), get(APP_SCOPE), get()) }
    single { SettingsRepository(get(APP_SCOPE), get()) }
    single { PriceConverter(get()) }
    factory { Camera(get()) }
    viewModelOf(::AppFrameViewModel)
    viewModelOf(::CameraViewModel)
    viewModelOf(::CalculatorViewModel)
    viewModelOf(::CurrencySelectorViewModel)
}

val ocrModule = module {
    factory<TextRecognizer> { OcrScript.LATIN.createRecognizer() }
    single<Executor> { ContextCompat.getMainExecutor(androidContext()) }
    factory<MLKitTextScanner> { MLKitTextScanner(OcrScript::createRecognizer, get(), get()) }
}