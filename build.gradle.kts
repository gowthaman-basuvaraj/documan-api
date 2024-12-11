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
    testImplementation(kotlin("test"))
    implementation("io.javalin:javalin:6.3.0")
    implementation("io.ebean:ebean:15.8.0")
    implementation("io.ebean:ebean-ddl-generator:15.8.0")
    implementation("io.ebean:ebean-platform-postgres:15.8.0")
    implementation("io.ebean:ebean-migration:14.2.0")
    kapt("io.ebean:kotlin-querybean-generator:15.8.0")
}

tasks.test {
    useJUnitPlatform()
}
kotlin {
    jvmToolchain(21)
}
ebean {
    debugLevel = 1
}