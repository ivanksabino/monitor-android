plugins {
    alias(libs.plugins.monitor.android.feature)
}

android {
    // Testes de semântica da tela Entenda (títulos, abas, blocos, tags) precisam das strings.
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    // Fachada de analytics recebida pela factory (arquitetura §2, D-03).
    implementation(project(":core:analytics"))

    // Compose UI Test + Robolectric na JVM (motor Vintage ao lado dos testes JUnit 5 dos ViewModels), como no Explorar.
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
    testImplementation(libs.androidx.compose.ui.test.manifest)
}
