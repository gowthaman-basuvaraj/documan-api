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
    val openapi = "6.3.0"

    implementation("io.javalin:javalin:6.3.0")
    implementation("io.ebean:ebean:15.8.0")
    implementation("org.bitbucket.b_c:jose4j:0.9.6")

    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.16.+")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.16.+")

    implementation("org.bouncycastle:bcprov-jdk18on:1.79")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.79")
    implementation("org.jetbrains.kotlin:kotlin-metadata-jvm:2.1.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.1.0")
    implementation("io.ebean:ebean:15.8.0")



    //config
    implementation("net.cactusthorn.config:config-core:0.81")
    implementation("net.cactusthorn.config:config-yaml:0.81")
    kapt("net.cactusthorn.config:config-compiler:0.81")

    implementation(project(":generate-dto"))
    kapt(project(":generate-dto"))
    kapt("io.ebean:kotlin-querybean-generator:15.8.0")

    implementation("io.javalin.community.openapi:javalin-openapi-plugin:$openapi") // for /openapi route with JSON scheme
    implementation("io.javalin.community.openapi:javalin-swagger-plugin:$openapi") // for Swagger UI
    implementation("io.javalin.community.openapi:javalin-redoc-plugin:$openapi") // for ReDoc UI
    kapt("io.javalin.community.openapi:openapi-annotation-processor:$openapi")


}