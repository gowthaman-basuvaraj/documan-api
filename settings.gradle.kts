plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}
rootProject.name = "documan2"
include("api")
include("models")
include("config")
include("generate-dto")

