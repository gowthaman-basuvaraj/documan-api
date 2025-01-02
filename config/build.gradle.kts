plugins {
    alias(libs.plugins.kotlin.jvm)
}

group = "com.basuvaraj"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}
dependencies {

    //config
    implementation(libs.config.core)

}