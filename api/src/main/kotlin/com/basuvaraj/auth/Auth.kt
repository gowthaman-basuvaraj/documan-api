package com.basuvaraj.auth


import com.basuvaraj.config.AppConfig.Companion.appConfig
import com.basuvaraj.domain.AuthTokenCache
import com.basuvaraj.domain.RefreshHistory
import com.basuvaraj.domain.Session
import com.basuvaraj.domain.Session.database
import com.basuvaraj.domain.Session.om
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.module.kotlin.readValue
import io.javalin.http.BadRequestResponse
import io.javalin.http.ContentType
import io.javalin.http.Context
import io.javalin.http.UnauthorizedResponse
import org.jose4j.jwk.HttpsJwks
import org.jose4j.jwt.consumer.JwtConsumer
import org.jose4j.jwt.consumer.JwtConsumerBuilder
import org.jose4j.keys.resolvers.HttpsJwksVerificationKeyResolver
import org.slf4j.LoggerFactory
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.*
import java.util.concurrent.ConcurrentHashMap


private fun getFormDataAsString(formData: Map<String, String>): String {

    return formData.entries.joinToString("&") {
        val key = URLEncoder.encode(it.key, StandardCharsets.UTF_8)
        val value = URLEncoder.encode(it.value, StandardCharsets.UTF_8)
        "$key=$value"
    }
}


data class AuthEndpoint(
    @JsonProperty("acr_values_supported") val acrValuesSupported: List<String>,
    @JsonProperty("authorization_encryption_alg_values_supported") val authorizationEncryptionAlgValuesSupported: List<String>,
    @JsonProperty("authorization_encryption_enc_values_supported") val authorizationEncryptionEncValuesSupported: List<String>,
    @JsonProperty("authorization_endpoint") val authorizationEndpoint: String,
    @JsonProperty("authorization_signing_alg_values_supported") val authorizationSigningAlgValuesSupported: List<String>,
    @JsonProperty("backchannel_authentication_endpoint") val backchannelAuthenticationEndpoint: String,
    @JsonProperty("backchannel_authentication_request_signing_alg_values_supported") val backchannelAuthenticationRequestSigningAlgValuesSupported: List<String>,
    @JsonProperty("backchannel_logout_session_supported") val backchannelLogoutSessionSupported: Boolean,
    @JsonProperty("backchannel_logout_supported") val backchannelLogoutSupported: Boolean,
    @JsonProperty("backchannel_token_delivery_modes_supported") val backchannelTokenDeliveryModesSupported: List<String>,
    @JsonProperty("check_session_iframe") val checkSessionIframe: String,
    @JsonProperty("claim_types_supported") val claimTypesSupported: List<String>,
    @JsonProperty("claims_parameter_supported") val claimsParameterSupported: Boolean,
    @JsonProperty("claims_supported") val claimsSupported: List<String>,
    @JsonProperty("code_challenge_methods_supported") val codeChallengeMethodsSupported: List<String>,
    @JsonProperty("device_authorization_endpoint") val deviceAuthorizationEndpoint: String,
    @JsonProperty("end_session_endpoint") val endSessionEndpoint: String,
    @JsonProperty("frontchannel_logout_session_supported") val frontchannelLogoutSessionSupported: Boolean,
    @JsonProperty("frontchannel_logout_supported") val frontchannelLogoutSupported: Boolean,
    @JsonProperty("grant_types_supported") val grantTypesSupported: List<String>,
    @JsonProperty("id_token_encryption_alg_values_supported") val idTokenEncryptionAlgValuesSupported: List<String>,
    @JsonProperty("id_token_encryption_enc_values_supported") val idTokenEncryptionEncValuesSupported: List<String>,
    @JsonProperty("id_token_signing_alg_values_supported") val idTokenSigningAlgValuesSupported: List<String>,
    @JsonProperty("introspection_endpoint") val introspectionEndpoint: String,
    @JsonProperty("introspection_endpoint_auth_methods_supported") val introspectionEndpointAuthMethodsSupported: List<String>,
    @JsonProperty("introspection_endpoint_auth_signing_alg_values_supported") val introspectionEndpointAuthSigningAlgValuesSupported: List<String>,
    @JsonProperty("issuer") val issuer: String,
    @JsonProperty("jwks_uri") val jwksUri: String,
    @JsonProperty("mtls_endpoint_aliases") val mtlsEndpointAliases: MtlsEndpointAliases,
    @JsonProperty("pushed_authorization_request_endpoint") val pushedAuthorizationRequestEndpoint: String,
    @JsonProperty("registration_endpoint") val registrationEndpoint: String,
    @JsonProperty("request_object_encryption_alg_values_supported") val requestObjectEncryptionAlgValuesSupported: List<String>,
    @JsonProperty("request_object_encryption_enc_values_supported") val requestObjectEncryptionEncValuesSupported: List<String>,
    @JsonProperty("request_object_signing_alg_values_supported") val requestObjectSigningAlgValuesSupported: List<String>,
    @JsonProperty("request_parameter_supported") val requestParameterSupported: Boolean,
    @JsonProperty("request_uri_parameter_supported") val requestUriParameterSupported: Boolean,
    @JsonProperty("require_pushed_authorization_requests") val requirePushedAuthorizationRequests: Boolean,
    @JsonProperty("require_request_uri_registration") val requireRequestUriRegistration: Boolean,
    @JsonProperty("response_modes_supported") val responseModesSupported: List<String>,
    @JsonProperty("response_types_supported") val responseTypesSupported: List<String>,
    @JsonProperty("revocation_endpoint") val revocationEndpoint: String,
    @JsonProperty("revocation_endpoint_auth_methods_supported") val revocationEndpointAuthMethodsSupported: List<String>,
    @JsonProperty("revocation_endpoint_auth_signing_alg_values_supported") val revocationEndpointAuthSigningAlgValuesSupported: List<String>,
    @JsonProperty("scopes_supported") val scopesSupported: List<String>,
    @JsonProperty("subject_types_supported") val subjectTypesSupported: List<String>,
    @JsonProperty("tls_client_certificate_bound_access_tokens") val tlsClientCertificateBoundAccessTokens: Boolean,
    @JsonProperty("token_endpoint") val tokenEndpoint: String,
    @JsonProperty("token_endpoint_auth_methods_supported") val tokenEndpointAuthMethodsSupported: List<String>,
    @JsonProperty("token_endpoint_auth_signing_alg_values_supported") val tokenEndpointAuthSigningAlgValuesSupported: List<String>,
    @JsonProperty("userinfo_encryption_alg_values_supported") val userinfoEncryptionAlgValuesSupported: List<String>,
    @JsonProperty("userinfo_encryption_enc_values_supported") val userinfoEncryptionEncValuesSupported: List<String>,
    @JsonProperty("userinfo_endpoint") val userinfoEndpoint: String,
    @JsonProperty("userinfo_signing_alg_values_supported") val userinfoSigningAlgValuesSupported: List<String>
) {
    data class MtlsEndpointAliases(
        @JsonProperty("backchannel_authentication_endpoint") val backchannelAuthenticationEndpoint: String,
        @JsonProperty("device_authorization_endpoint") val deviceAuthorizationEndpoint: String,
        @JsonProperty("introspection_endpoint") val introspectionEndpoint: String,
        @JsonProperty("pushed_authorization_request_endpoint") val pushedAuthorizationRequestEndpoint: String,
        @JsonProperty("registration_endpoint") val registrationEndpoint: String,
        @JsonProperty("revocation_endpoint") val revocationEndpoint: String,
        @JsonProperty("token_endpoint") val tokenEndpoint: String,
        @JsonProperty("userinfo_endpoint") val userinfoEndpoint: String
    )
}


data class AuthTokenResponse(
    @JsonProperty("access_token") val accessToken: String,
    @JsonProperty("expires_in") val expiresIn: Int,
    @JsonProperty("not-before-policy") val notBeforePolicy: Int,
    @JsonProperty("refresh_expires_in") val refreshExpiresIn: Int,
    @JsonProperty("refresh_token") val refreshToken: String,
    @JsonProperty("scope") val scope: String,
    @JsonProperty("session_state") val sessionState: String,
    @JsonProperty("token_type") val tokenType: String,
    val createdAt: LocalDateTime? = null
)

object Auth {

    private val logger = LoggerFactory.getLogger("Auth")
    private val authCache = ConcurrentHashMap<String, AuthEndpoint>()

    private fun getAuthEndpoint(): AuthEndpoint {
        return authCache.computeIfAbsent("AUTH") {
            val wellKnown = "${appConfig.iamUrl()}/realms/${appConfig.iamRealm()}/.well-known/openid-configuration"
            logger.warn("wellKnown = $wellKnown")
            val client = HttpClient.newHttpClient()

            val req = HttpRequest.newBuilder().uri(URI.create(wellKnown)).GET().build()

            om.readValue<AuthEndpoint>(
                client.send(req, HttpResponse.BodyHandlers.ofString()).body()
            )
        }
    }

    private val jwtConsumer: JwtConsumer by lazy {

        JwtConsumerBuilder().setRequireExpirationTime().setAllowedClockSkewInSeconds(30).setRequireSubject()
            .setExpectedAudience("account")
            .setExpectedIssuer(getAuthEndpoint().issuer)
            .setVerificationKeyResolver(HttpsJwksVerificationKeyResolver(HttpsJwks(getAuthEndpoint().jwksUri))).build()
    }

    private val jwtConsumerSkipValidate : JwtConsumer by lazy {
        JwtConsumerBuilder().setSkipAllValidators()
            .setVerificationKeyResolver(HttpsJwksVerificationKeyResolver(HttpsJwks(getAuthEndpoint().jwksUri))).build()
    }

    fun validateAuthToken(authToken: String, skipValidate: Boolean = false): AuthUser {

        //  Validate the JWT and process it to the Claims
        val jwtClaims = if (skipValidate) jwtConsumerSkipValidate.process(authToken) else jwtConsumer.process(authToken)
        val userId = jwtClaims.jwtClaims.claimsMap["preferred_username"] as String
        val tenant = (jwtClaims.jwtClaims.claimsMap["tenant"] as String?)?.toLongOrNull()
        val customer = (jwtClaims.jwtClaims.claimsMap["customer"] as String?)?.toLongOrNull()
        val roles = ((jwtClaims.jwtClaims.claimsMap["realm_access"] as Map<*, *>)["roles"]) as List<*>
        val date = Date(jwtClaims.jwtClaims.expirationTime.valueInMillis)

        return AuthUser(
            userName = userId,
            tenant = tenant,
            roles = roles.map { it.toString() },
            token = authToken,
            expiry = LocalDateTime.from(date.toInstant().atZone(ZoneId.systemDefault())),
            plantIds = emptyList(),
            customer = customer
        )
    }

    fun keys(ctx: Context) {
        ctx.json(Session.jwk())
    }

    fun endPoint(ctx: Context) {
        ctx.json(getAuthEndpoint())
    }

    fun init(ctx: Context) {
        val endpoint = getAuthEndpoint().authorizationEndpoint

        val redirectUrl =
            "$endpoint?response_type=code&client_id=${appConfig.iamClient()}&redirect_uri=${appConfig.iamClientRedirectUri()}&scope=profile&state=1234zyx"
        ctx.redirect(redirectUrl)
    }

    fun code(ctx: Context) {
        val code = ctx.queryParam("code") ?: throw BadRequestResponse("code not found")
        val redirectUri = ctx.queryParam("redirectUrl") ?: appConfig.iamClientRedirectUri()
        val iamClient = ctx.queryParam("client") ?: appConfig.iamClient()

        val ep = getAuthEndpoint().tokenEndpoint
        val httpClient = HttpClient.newHttpClient()
        val formData = mapOf(
            "code" to code,
            "redirect_uri" to redirectUri,
            "client_id" to iamClient,
            "grant_type" to "authorization_code",
        )
        val req = HttpRequest.newBuilder().uri(URI.create(ep))
            .POST(
                HttpRequest.BodyPublishers.ofString(
                    getFormDataAsString(
                        formData
                    )
                )
            )
            .header("Content-Type", "application/x-www-form-urlencoded").build()

        val httpResponse = httpClient.send(req, HttpResponse.BodyHandlers.ofString())
        val message = httpResponse.body()
        logger.info("for code payload $formData, status ${httpResponse.statusCode()}, response $message")
        if(httpResponse.statusCode() != 200) {
            ctx.result(message).contentType(ContentType.TEXT_PLAIN).status(400)
            return
        }

        val atResponse = om.readValue<AuthTokenResponse>(message)
        val parsed = validateAuthToken(atResponse.accessToken)

        database.save(AuthTokenCache().apply {
            this.roles = parsed.roles
            this.userId = parsed.userName
            this.authToken = atResponse.accessToken
            this.expiresAt = LocalDateTime.now().plusSeconds(atResponse.expiresIn.toLong())
            this.refreshToken = atResponse.refreshToken
            this.refreshExpiresAt = LocalDateTime.now().plusSeconds(atResponse.refreshExpiresIn.toLong())
            this.refreshHistory = arrayListOf()
        })
        ctx.result(atResponse.accessToken).contentType(ContentType.TEXT_PLAIN)
    }

    fun logout(ctx: Context) {
        val authToken = ctx.header("Authorization")
            ?.replace("Bearer ", "")
            ?.replace("Bearer: ", "")
            ?.trim() ?: return
        val authUser = validateAuthToken(authToken, skipValidate = true)
        logger.warn("User ${authUser.userName} is logging out")

        database.updateAll(
            database.find(AuthTokenCache::class.java).where()
                .eq("authToken", authToken)
                .findList()
                .onEach {
                    it.loggedOut = true
                }
        )

        ctx.json(mapOf("status" to true))
    }

    fun refreshToken(ctx: Context) {
        //refresh authToken
        val authToken = ctx.header("Authorization")?.replace("Bearer ", "")?.replace("Bearer: ", "")?.trim()
            ?: throw UnauthorizedResponse()

        val authUser = validateAuthToken(authToken, skipValidate = true)
        val client = ctx.queryParam("client") ?: throw BadRequestResponse("client not sent")
        val redirectUri = ctx.queryParam("redirectUri") ?: throw BadRequestResponse("redirectUri not sent")

        val foundOldAt = database.find(AuthTokenCache::class.java).where()
            .eq("userId", authUser.userName).eq("expired", false).eq("loggedOut", false)
            .gt("refreshExpiresAt", LocalDateTime.now())
            .findList()
            .firstOrNull {
                it.authToken.equals(authToken, ignoreCase = true)
            } ?: throw BadRequestResponse("we did not find an entry for this auth token $authToken")

        val createdAt = foundOldAt.createdAt
        val expiresAt = foundOldAt.expiresAt
        val rtExpiresAt = foundOldAt.refreshExpiresAt

        val now = LocalDateTime.now()
        logger.warn("can we refresh the token for ${authUser.userName}, created = $createdAt expires = $expiresAt, refresh Till = $rtExpiresAt")

        val authTokenValid = expiresAt.isAfter(now)
        if (authTokenValid) {
            ctx.result(authToken).contentType(ContentType.TEXT_PLAIN)
            return
        }

        //we can refresh if at is expired, but we still have time for refresh
        val refreshTokenValid = rtExpiresAt.isAfter(now)
        if (refreshTokenValid) {
            logger.warn("We can refresh the token for ${authUser.userName}, expires = $expiresAt, refresh Till = $rtExpiresAt")
            val ep = getAuthEndpoint().tokenEndpoint
            val httpClient = HttpClient.newHttpClient()
            val req = HttpRequest.newBuilder().uri(URI.create(ep)).POST(
                HttpRequest.BodyPublishers.ofString(
                    getFormDataAsString(
                        mapOf(
                            "refresh_token" to foundOldAt.refreshToken,
                            "redirect_uri" to redirectUri,
                            "client_id" to client,
                            "grant_type" to "refresh_token",
                        )
                    )
                )
            ).header("Content-Type", "application/x-www-form-urlencoded").build()
            val message = httpClient.send(req, HttpResponse.BodyHandlers.ofString()).body()
            val atResponse = om.readValue<AuthTokenResponse>(message)

            foundOldAt.authToken = atResponse.accessToken
            foundOldAt.expiresAt = LocalDateTime.now().plusSeconds(atResponse.expiresIn.toLong())
            foundOldAt.refreshExpiresAt = LocalDateTime.now().plusSeconds(atResponse.refreshExpiresIn.toLong())
            foundOldAt.refreshToken = atResponse.refreshToken
            foundOldAt.refreshHistory = (foundOldAt.refreshHistory ?: arrayListOf()).apply {
                add(
                    RefreshHistory(
                        oldAt = authUser.token,
                        oldExpiryAt = expiresAt.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                        newAt = atResponse.accessToken,
                        newExpiryAt = LocalDateTime.now().plusSeconds(atResponse.expiresIn.toLong())
                            .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                        createdAt = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    )
                )
            }
            database.update(foundOldAt)

            ctx.result(atResponse.accessToken).contentType(ContentType.TEXT_PLAIN)
        } else {
            //at is still valid
            //we have exceeded the refresh time, so we shall ask the user to login again
            logger.warn("We can't refresh the token for ${authUser.userName}, as refresh-time [$rtExpiresAt] is expired")
            throw UnauthorizedResponse()
        }
    }

}


