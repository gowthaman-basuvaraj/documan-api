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

    implementation(libs.javalin.core)
    implementation(libs.ebean.core)
    implementation(libs.bitbuket.jose4j)

    implementation(libs.jackson.kotlin)
    implementation(libs.jackson.jsr310)

    implementation(libs.bouncycastle.bcprov)
    implementation(libs.bouncycastle.bcpkix)
    implementation(libs.kotlin.metadata)
    implementation(libs.kotlin.reflect)

    //config
    implementation(libs.config.core)
    implementation(libs.config.yaml)
    kapt(libs.config.compiler)

    implementation(project(":generate-dto"))
    kapt(project(":generate-dto"))
    kapt(libs.ebean.kotlin)

    implementation(libs.javalin.openapi.plugin) // for /openapi route with JSON scheme
}