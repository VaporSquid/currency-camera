package com.devsquid.convertercamera.scanner

import com.devsquid.convertercamera.scanner.api.LabelColorSampler
import com.devsquid.convertercamera.scanner.api.TextScanner
import com.devsquid.convertercamera.scanner.basic.BasicTextScanner
import org.koin.dsl.module

val scannerModule = module {
    factory<TextScanner> { BasicTextScanner(get()) }
    // Labels are drawn in the theme's colors.
    single { LabelColorSampler { _, _, _ -> null } }
}
