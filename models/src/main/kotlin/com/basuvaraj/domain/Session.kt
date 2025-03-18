package com.basuvaraj.domain

import com.basuvaraj.auth.AuthUser
import com.basuvaraj.config.AppConfig.Companion.appConfig
import com.basuvaraj.config.auto.DbFilter
import com.basuvaraj.config.auto.DbOp
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import io.ebean.Database
import io.ebean.DatabaseFactory
import io.ebean.ExpressionList
import io.ebean.config.CurrentTenantProvider
import io.ebean.config.CurrentUserProvider
import io.ebean.config.DatabaseConfig
import io.ebean.config.TenantMode
import io.ebean.datasource.DataSourceConfig
import io.javalin.http.BadRequestResponse
import org.bouncycastle.openssl.jcajce.JcaPEMWriter
import org.bouncycastle.util.io.pem.PemReader
import org.jose4j.jwk.JsonWebKey
import org.jose4j.jwk.PublicJsonWebKey
import org.jose4j.jwk.RsaJsonWebKey
import org.jose4j.jwk.RsaJwkGenerator
import org.slf4j.LoggerFactory
import java.io.StringReader
import java.io.StringWriter
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.concurrent.thread

enum class Event {
    SAVE, UPDATE
}

object Session {
    private val KEY_ID = "${appConfig.appName()}-KEY"
    private val logger = LoggerFactory.getLogger("session")
    private val currentUser = object : ThreadLocal<AuthUser>() {
        override fun initialValue(): AuthUser {
            return AuthUser("", null, emptyList(), "", LocalDateTime.now(), emptyList(), null)
        }
    }

    fun applyFilter(w: ExpressionList<*>, x: Map<String, DbFilter>) {
        fun castValue(v: Any, t: String?): Any {
            if (t == "datetime" && v is String) {
                try {
                    return LocalDateTime.parse(v)
                } catch (e: Exception) {
                    logger.warn("$v is not a datetime?", e)
                }
            }
            return v
        }
        x.entries.forEach { entry ->
            val op = entry.value.op
            val value = castValue(entry.value.value, entry.value.type)
            when (op) {
                DbOp.EQ -> w.eq(entry.key, value)
                DbOp.NE -> w.ne(entry.key, value)
                DbOp.GT -> w.gt(entry.key, value)
                DbOp.GTE -> w.ge(entry.key, value)
                DbOp.LT -> w.lt(entry.key, value)
                DbOp.LTE -> w.le(entry.key, value)
                DbOp.CONTAINS -> w.`in`(entry.key, value)
                DbOp.IN_ARRAY -> {
                    if (value is List<*>) {
                        //stupid HACK, need to find a better wat to do this
                        val json: String = om.writeValueAsString(value)
                        w.arrayContains(
                            entry.key,
                            *om.readValue<List<Any>>(json).toTypedArray()
                        )
                    } else {
                        w.arrayContains(entry.key, value)
                    }
                }

                DbOp.NOT_IN_ARRAY -> {
                    if (value is List<*>) {
                        //stupid HACK, need to find a better wat to do this
                        val json: String = om.writeValueAsString(value)
                        w.arrayNotContains(
                            entry.key,
                            *om.readValue<List<Any>>(json).toTypedArray()
                        )
                    } else {
                        w.arrayNotContains(entry.key, value)
                    }
                }
                DbOp.NOT_CONTAINS -> w.notIn(entry.key, value)
                DbOp.BETWEEN -> {
                    if (value is List<*>) w.between(entry.key, value.first()!!, value.last()!!)
                    else throw BadRequestResponse("${entry.key} is not a having list of values")
                }
            }
        }

    }

    fun setAuthorizedUser(a: AuthUser) = currentUser.set(a)

    //if not passed in ENV, then we shall generate and print
    private fun makeRsaJsonWebKey(publicKey: String, privateKey: String): RsaJsonWebKey {
        logger.warn("making KeyPair from Config \n$publicKey\n\n$privateKey")
        val newPublicKey = readPublicKey(publicKey)
        val newPrivateKey = readPrivateKey(privateKey)
        val rsa = PublicJsonWebKey.Factory.newPublicJwk(newPublicKey) as RsaJsonWebKey
        rsa.privateKey = newPrivateKey
        rsa.keyId = KEY_ID
        return rsa
    }

    private val keyFactory = KeyFactory.getInstance("RSA")

    private fun readPublicKey(file: String): RSAPublicKey {
        StringReader(file).use { keyReader ->
            PemReader(keyReader).use { pemReader ->
                val pemObject = pemReader.readPemObject()
                val content = pemObject.content
                val pubKeySpec = X509EncodedKeySpec(content)
                return keyFactory.generatePublic(pubKeySpec) as RSAPublicKey
            }
        }
    }

    private fun readPrivateKey(file: String): RSAPrivateKey {
        StringReader(file).use { keyReader ->
            PemReader(keyReader).use { pemReader ->
                val pemObject = pemReader.readPemObject()
                val content = pemObject.content
                val privKeySpec = PKCS8EncodedKeySpec(content)
                return keyFactory.generatePrivate(privKeySpec) as RSAPrivateKey
            }
        }
    }

    private val keypair: RsaJsonWebKey by lazy {
        if (appConfig.privateKey().isPresent && appConfig.publicKey().isPresent) {
            makeRsaJsonWebKey(
                appConfig.publicKey().get(),
                appConfig.privateKey().get()
            )

        } else {
            RsaJwkGenerator.generateJwk(2048).apply {
                keyId = KEY_ID
                logger.warn("Save this PrivateKey/PublicKey and pass it in the Config File from next time")
                StringWriter().use { s ->
                    JcaPEMWriter(s).use { p ->
                        p.writeObject(privateKey)
                    }
                    logger.warn("Private Key\n$s")

                }

                StringWriter().use { s ->
                    JcaPEMWriter(s).use { p ->
                        p.writeObject(publicKey)
                    }

                    logger.warn("Public Key\n$s")
                }
            }
        }

    }


    val om = jacksonObjectMapper().apply {
        configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
        configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false)
        findAndRegisterModules()
    }


    val database: Database = DatabaseFactory.create(DatabaseConfig().also { dc ->
        dc.setDataSourceConfig(DataSourceConfig().also {
            it.username = appConfig.dbUser()
            it.password = appConfig.dbPass()
            it.url = appConfig.dbUrl()
        })
        dc.tenantMode = TenantMode.PARTITION
        dc.currentTenantProvider = CurrentTenantProvider { currentTenant() }
        dc.currentUserProvider = CurrentUserProvider { currentUser() }
        dc.objectMapper = om
        dc.setRunMigration(true)
    })


    fun currentUser() = currentUser.get().userName
    fun currentTenant() = currentUser.get().tenant
    fun currentRoles() = currentUser.get().roles

    private val subscribers = ConcurrentHashMap<Event, CopyOnWriteArraySet<EventConsumer>>()

    init {
        Event.entries.forEach { event ->
            subscribers[event] = CopyOnWriteArraySet()
        }
    }

    fun registerConsumer(evt: Event, consumer: EventConsumer) {
        subscribers[evt]?.add(consumer)
    }

    fun postEvent(c: Any, evt: Event) {
        thread(start = true) {
            subscribers[evt]?.forEach {
                try {
                    it.consume(c, evt)
                } catch (ex: Exception) {
                    logger.warn("exception in consumer $it", ex)
                }
            }
        }
    }

    fun jwk(): MutableMap<String, Any> = keypair.toParams(JsonWebKey.OutputControlLevel.PUBLIC_ONLY)


}

@FunctionalInterface
interface EventConsumer {
    fun consume(c: Any, event: Event)
}
