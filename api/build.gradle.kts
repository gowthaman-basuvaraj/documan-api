plugins {
    alias(libs.plugins.ebean)
    alias(libs.plugins.shadow)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.kapt)
}

repositories {
    mavenCentral()
}

dependencies {


    implementation(libs.config.core)
    implementation(libs.config.yaml)
    implementation(libs.config.json)
    kapt(libs.config.compiler)

    //openapi
    implementation(libs.javalin.openapi.plugin) // for /openapi route with JSON scheme
    implementation(libs.javalin.swagger.plugin) // for Swagger UI
    implementation(libs.javalin.redoc.plugin) // for ReDoc UI
    kapt(libs.javalin.openapi.apt)

    implementation(project(":config"))
    implementation(project(":models"))
    kapt(project(":models"))

    implementation(libs.jackson.databind)
    implementation(libs.jackson.kotlin)

    implementation(libs.javalin.core)
    //ebean
    implementation(libs.ebean.core)
    implementation(libs.ebean.ddl.generator)
    implementation(libs.ebean.platform.postgres)
    implementation(libs.ebean.migration)
    implementation(libs.postgresql.db)
    kapt(libs.ebean.kotlin)

    implementation(libs.minio)
    implementation(libs.jackson.kotlin)
    implementation(libs.jackson.jsr310)
    implementation(libs.http.client)
    implementation(libs.commons.io)
    implementation(libs.apache.poi)
    implementation(libs.apache.poi.ooxml)
    implementation(libs.expiring.map)
    implementation(libs.bitbuket.jose4j)
    implementation(libs.redis.jedis)
    implementation(libs.github.brotli4j)

    implementation(libs.bouncycastle.bcpkix)
    implementation(libs.bouncycastle.bcprov)

    //logging
    implementation(libs.logback.classic)
    implementation(libs.logback.core)

    implementation(libs.sdnotify)

}

kapt {
    sourceSets.getByName("main") {
        //this is for openapi annotation to process the generated controllers
        java.srcDir("../models/build/generated/source/kaptKotlin/main")
        //this is for config annotation processor
        java.srcDir("../config/src/main")
    }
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

tasks {
    jar {
        manifest {
            attributes(
                "Main-Class" to "com.basuvaraj.MainKt"
            )
        }
    }
}
