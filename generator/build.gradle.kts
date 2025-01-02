plugins {
    alias(libs.plugins.ebean)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.kapt)
}

group = "com.basuvaraj"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}
dependencies {
    kapt (libs.google.auto)
    implementation(libs.javalin.core)
    implementation(libs.kotlin.poet.dsl)
    implementation(libs.kotlin.metadata)
    implementation(libs.kotlin.reflect)
    implementation(libs.kotlin.poet)
    implementation(libs.kotlin.poet.metadata)
    implementation (libs.google.auto)
}