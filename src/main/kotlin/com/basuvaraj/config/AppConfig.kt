package com.basuvaraj.config

import net.cactusthorn.config.core.Config
import net.cactusthorn.config.core.Default
import net.cactusthorn.config.core.Key
import net.cactusthorn.config.core.factory.ConfigFactory
import net.cactusthorn.config.core.loader.LoadStrategy
import java.util.Optional

@Config(
    sources = [
        "file:./app.properties",
        "file:~/app.properties",
        "file:./app.yaml",
        "file:~/app.yaml",
        "system:env",
    ],
    loadStrategy = LoadStrategy.FIRST_KEYCASEINSENSITIVE
)
interface AppConfig {
    @Key("app.cors.enabled")
    @Default("false")
    fun corsEnabled(): Boolean

    @Key("app.name")
    @Default("RestAPI")
    fun appName(): String

    @Key("app.port")
    @Default("9001")
    fun portNumber(): Int

    @Key("app.cors.hosts")
    @Default("*")
    fun corsHosts(): List<String>

    @Key("app.db.user")
    fun dbUser(): String

    @Key("app.db.pass")
    fun dbPass(): String

    @Key("app.db.url")
    fun dbUrl(): String

    @Key("app.db.run_migration")
    fun dbRunMigration(): Boolean

    @Key("app.iam.url")
    fun iamUrl(): String

    @Key("app.iam.realm")
    fun iamRealm(): String

    @Key("app.iam.client")
    fun iamClient(): String

    @Key("app.iam.client_redirect_uri")
    fun iamClientRedirectUri(): String

    @Key("app.iam.client_id")
    fun iamClientId(): Optional<String>

    @Key("app.iam.client_secret")
    fun iamClientSecret(): Optional<String>

    @Key("app.integration.rmc")
    @Default("https://www.readymixerp.com")
    fun integrationRmc(): String

    @Key("app.cache.redis_uri")
    fun redisUri(): Optional<String>

    @Key("app.network.rate_limit")
    fun rateLimit(): Optional<Int>

    @Key("app.security.enforce_role_restriction")
    @Default("true")
    fun enforceRoleRestriction(): Boolean

    @Key("app.security.enforce_payload_encryption")
    @Default("false")
    fun enforcePayloadEncryption(): Boolean

    @Key("app.scripts.path")
    fun scriptsPath(): String

    @Key("app.security.private_key")
    fun privateKey(): Optional<String>

    @Key("app.security.public_key")
    fun publicKey(): Optional<String>

    @Key("app.locate.api_key")
    fun locateApiKey(): Optional<String>

    @Key("app.s3.url")
    fun s3Url(): Optional<String>

    @Key("app.s3.bucket")
    fun s3Bucket(): Optional<String>

    @Key("app.s3.access_key")
    fun s3AccessKey(): Optional<String>

    @Key("app.s3.secret_key")
    fun s3SecretKey(): Optional<String>

    companion object {
        val appConfig: AppConfig = ConfigFactory.builder().build().create(AppConfig::class.java)
    }
}