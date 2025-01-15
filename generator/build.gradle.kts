plugins {
    alias(libs.plugins.ebean)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.kapt)
}

repositories {
    mavenCentral()
}
dependencies {
    kapt (libs.google.auto)
    implementation(project(":config"))

    implementation(libs.jackson.kotlin)
    implementation(libs.jackson.jsr310)
    implementation(libs.javalin.core)
    implementation(libs.kotlin.poet.dsl)
    implementation(libs.kotlin.metadata)
    implementation(libs.kotlin.reflect)
    implementation(libs.kotlin.poet)
    implementation(libs.kotlin.poet.metadata)
    implementation (libs.google.auto)
    implementation(libs.jakarta.persistence.api)
}