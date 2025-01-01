plugins {
    kotlin("jvm") version "2.1.0"
    kotlin("kapt") version "2.1.0"
    alias(libs.plugins.ebean)
}

group = "com.basuvaraj"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}
