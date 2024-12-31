plugins {
    kotlin("jvm") version "2.1.0"
    kotlin("kapt") version "2.1.0"
    id("io.ebean") version "15.8.0"
}

group = "com.basuvaraj"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}
dependencies {
    kapt ("com.google.auto.service:auto-service:1.1.1")
    implementation("io.javalin:javalin:6.3.0")
    implementation("com.hanggrian:kotlinpoet-dsl:0.2")
    implementation("org.jetbrains.kotlin:kotlin-metadata-jvm:2.1.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.1.0")
    implementation("com.squareup:kotlinpoet:2.0.0")
    implementation("com.squareup:kotlinpoet-metadata:2.0.0")
    implementation ("com.google.auto.service:auto-service:1.1.1")
}