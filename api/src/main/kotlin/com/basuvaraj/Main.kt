package com.basuvaraj

import com.basuvaraj.auth.Auth
import com.basuvaraj.config.AppConfig
import com.basuvaraj.domain.Session
import com.basuvaraj.domain.Session.currentRoles
import com.basuvaraj.domain.controller.DocumentTypeCtrl
import com.basuvaraj.domain.controller.RoleCtrl
import com.basuvaraj.domain.controller.TenantCtrl
import com.basuvaraj.domain.controller.UserCtrl
import info.faljse.SDNotify.SDNotify
import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder.*
import io.javalin.http.UnauthorizedResponse
import io.javalin.openapi.plugin.OpenApiPlugin
import io.javalin.openapi.plugin.redoc.ReDocPlugin
import io.javalin.openapi.plugin.swagger.SwaggerPlugin
import net.cactusthorn.config.core.factory.ConfigFactory
import net.cactusthorn.config.core.loader.LoadStrategy
import net.cactusthorn.config.extras.yaml.UrlYAMLLoader
import org.yaml.snakeyaml.Yaml
import java.io.FileInputStream

fun main() {
    Class.forName("org.postgresql.Driver")
    val possibleFiles = listOf("./app.yaml", "/var/tmp/vatapp/app.yaml")
    fun printValue(it: Map.Entry<String, Any>) {
        if (it.value is Map<*, *>) {
            (it.value as Map<String, Any>).entries.forEach {
                printValue(it)
            }
        } else {
            println("${it.key} = ${it.value}")
        }
    }
    possibleFiles.forEach { file ->
        val mapping = Yaml().load<Map<String, Any>>(FileInputStream(file))
        mapping.entries.forEach {
            printValue(it)
        }
    }
    AppConfig.appConfig = ConfigFactory.builder()
        .addLoader(UrlYAMLLoader::class.java)
        .apply {
            possibleFiles.forEach {
                addSource("file:${it}")
            }
        }
        .setLoadStrategy(LoadStrategy.FIRST_KEYCASEINSENSITIVE)
        .build().create(AppConfig::class.java)

    val app = Javalin.create { cfg ->
        cfg.registerPlugin(OpenApiPlugin { pluginConfig ->
            pluginConfig.withDefinitionConfiguration { version, definition ->
                definition
                    .withInfo {
                        it.title = "Documan API"
                    }
                    .withSecurity {
                        it.withBearerAuth()
                    }
            }

        })
        cfg.registerPlugin(SwaggerPlugin())
        cfg.registerPlugin(ReDocPlugin())
        cfg.http.brotliAndGzipCompression()
        cfg.router.apiBuilder {
            path("/auth") {
                get("/init", Auth::init)
                get("/code", Auth::code)
                get("/logout", Auth::logout)
                get("/refresh", Auth::refreshToken)
            }
            path("/api") {
                before {
                    try {
                        val authToken = it.header("authorization")
                            ?.replace("bearer", "", ignoreCase = true)
                            ?.replace("bearer:", "", ignoreCase = true)
                            ?.trim() ?: throw UnauthorizedResponse("authorization not sent")

                        Session.setAuthorizedUser(
                            Auth.validateAuthToken(authToken, skipValidate = false)
                        )

                    } catch (e: Exception) {
                        throw UnauthorizedResponse("unable to validate auth-token")
                    }
                }
                path("/admin") {
                    before {
                        if (!currentRoles().contains("ROLE_ADMIN")) {
                            throw UnauthorizedResponse("user does not have role role_admin")
                        }
                    }
                    path("/tenant") {
                        get("", TenantCtrl::getAll)
                        post("", TenantCtrl::save)
                        delete("/{id}", TenantCtrl::delete)
                    }
                    path("/role") {
                        get("", RoleCtrl::getAll)
                        post("", RoleCtrl::save)
                        delete("/{id}", RoleCtrl::delete)
                    }
                    path("/user") {
                        get("", UserCtrl::getAll)
                        post("", UserCtrl::save)
                        delete("/{id}", UserCtrl::delete)
                    }
                    path("/documentType") {
                        get("", DocumentTypeCtrl::getAll)
                        post("", DocumentTypeCtrl::save)
                        delete("/{id}", DocumentTypeCtrl::delete)
                    }
                }
            }
        }
    }
    app.start(7654)
    SDNotify.sendNotify()
}