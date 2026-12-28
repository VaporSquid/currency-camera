package com.vaporsquid.currencycamera.scanner

import com.vaporsquid.currencycamera.scanner.api.LabelColorSampler
import com.vaporsquid.currencycamera.scanner.api.TextScanner
import com.vaporsquid.currencycamera.scanner.basic.BasicTextScanner
import org.koin.dsl.module

val scannerModule = module {
    factory<TextScanner> { BasicTextScanner(get()) }
    // Labels are drawn in the theme's colors.
    single { LabelColorSampler { _, _, _ -> null } }
}
