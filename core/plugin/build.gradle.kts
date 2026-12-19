plugins {
    alias(libs.plugins.muzyakich.android.library)
    alias(libs.plugins.muzyakich.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ru.resodostudio.muzyakich.core.plugin"
}

dependencies {
    implementation(projects.core.common)
    api(projects.core.model)

    api(libs.okhttp)
    api(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
