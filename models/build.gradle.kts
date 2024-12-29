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
    implementation("org.jetbrains.kotlin:kotlin-metadata-jvm:2.1.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.1.0")
    implementation("io.ebean:ebean:15.8.0")
    implementation(project(":generate-dto"))
    kapt(project(":generate-dto"))
    kapt("io.ebean:kotlin-querybean-generator:15.8.0")
}