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
    implementation("com.squareup:kotlinpoet:2.0.0")
    implementation ("com.google.auto.service:auto-service:1.1.1")
}