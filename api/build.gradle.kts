plugins {
    kotlin("jvm") version "2.1.0"
    kotlin("kapt") version "2.1.0"
    id("io.ebean") version "15.8.0"
}

repositories {
    mavenCentral()
}

dependencies {
    val openapi = "6.3.0"

    kapt(project(":models"))
    implementation(project(":models"))

    implementation("io.javalin:javalin:6.3.0")
    //ebean
    implementation("io.ebean:ebean:15.8.0")
    implementation("io.ebean:ebean-ddl-generator:15.8.0")
    implementation("io.ebean:ebean-platform-postgres:15.8.0")
    implementation("io.ebean:ebean-migration:14.2.0")
    implementation("org.postgresql:postgresql:42.7.4")
    kapt("io.ebean:kotlin-querybean-generator:15.8.0")

    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.16.+")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.16.+")
    implementation("org.apache.httpcomponents:httpclient:4.5.14")
    implementation("commons-io:commons-io:2.18.0")
    implementation("org.apache.poi:poi:5.3.0")
    implementation("org.apache.poi:poi-ooxml:5.3.0")
    implementation("net.jodah:expiringmap:0.5.11")
    implementation("org.bitbucket.b_c:jose4j:0.9.6")
    implementation("redis.clients:jedis:5.0.2")
    implementation("com.aayushatharva.brotli4j:brotli4j:1.16.0")

    implementation("org.bouncycastle:bcprov-jdk18on:1.79")
    implementation("org.bouncycastle:bcpkix-jdk18on:1.79")

    //logging
    implementation("ch.qos.logback:logback-classic:1.5.15")
    implementation("ch.qos.logback:logback-core:1.5.15")

    //openapi
    implementation("io.javalin.community.openapi:javalin-openapi-plugin:$openapi") // for /openapi route with JSON scheme
    implementation("io.javalin.community.openapi:javalin-swagger-plugin:$openapi") // for Swagger UI
    implementation("io.javalin.community.openapi:javalin-redoc-plugin:$openapi") // for ReDoc UI
    kapt("io.javalin.community.openapi:openapi-annotation-processor:$openapi")

    //config
    implementation("net.cactusthorn.config:config-core:0.81")
    implementation("net.cactusthorn.config:config-yaml:0.81")
    kapt("net.cactusthorn.config:config-compiler:0.81")
}

kapt {
    sourceSets.getByName("main") {
        java.srcDir("build/generated/source/kaptKotlin/main")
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
