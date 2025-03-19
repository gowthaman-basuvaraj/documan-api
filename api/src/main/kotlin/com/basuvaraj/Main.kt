package com.basuvaraj

import com.basuvaraj.auth.Auth
import com.basuvaraj.config.AppConfig
import com.basuvaraj.controllers.CustomerExtraCtrl
import com.basuvaraj.controllers.Entities
import com.basuvaraj.controllers.common.FileCtrl
import com.basuvaraj.controllers.tenant.Dashboard
import com.basuvaraj.controllers.tenant.TasksStepCtrl
import com.basuvaraj.domain.*
import com.basuvaraj.domain.Session.currentRoles
import com.basuvaraj.domain.Session.currentTenant
import com.basuvaraj.domain.Session.database
import com.basuvaraj.domain.Session.om
import com.basuvaraj.domain.controller.*
import com.fasterxml.jackson.databind.exc.InvalidFormatException
import com.fasterxml.jackson.module.kotlin.MissingKotlinParameterException
import info.faljse.SDNotify.SDNotify
import io.ebean.DuplicateKeyException
import io.javalin.Javalin
import io.javalin.apibuilder.ApiBuilder.*
import io.javalin.http.HandlerType
import io.javalin.http.UnauthorizedResponse
import io.javalin.json.JavalinJackson
import io.javalin.openapi.plugin.OpenApiPlugin
import io.javalin.openapi.plugin.redoc.ReDocPlugin
import io.javalin.openapi.plugin.swagger.SwaggerPlugin
import net.cactusthorn.config.core.factory.ConfigFactory
import net.cactusthorn.config.core.loader.LoadStrategy
import net.cactusthorn.config.extras.yaml.UrlYAMLLoader
import org.slf4j.LoggerFactory

private val logger = LoggerFactory.getLogger("Main")
fun main() {
    Class.forName("org.postgresql.Driver")
    val possibleFiles = listOf("file:./app.yaml", "file:/var/tmp/vatapp/app.yaml")
    AppConfig.appConfig = ConfigFactory.builder()
        .addLoader(UrlYAMLLoader::class.java)
        .addSource(*possibleFiles.toTypedArray())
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
        cfg.jsonMapper(JavalinJackson(om))
        cfg.registerPlugin(SwaggerPlugin())
        cfg.registerPlugin(ReDocPlugin())
        cfg.http.gzipOnlyCompression()
        cfg.bundledPlugins.enableCors { cors ->
            cors.addRule {
                System.err.println("reflectClientOrigin = true")
                it.reflectClientOrigin = true
                it.exposeHeader("x-max-pages")
                it.exposeHeader("x-current-page")
                it.exposeHeader("x-per-page")
                it.exposeHeader("x-total-records")
            }
        }
        cfg.router.apiBuilder {
            path("/auth") {
                get("/init", Auth::init)
                get("/code", Auth::code)
                get("/logout", Auth::logout)
                get("/refresh", Auth::refreshToken)
            }
            path("/api") {
                before {
                    if (it.method() == HandlerType.OPTIONS) {
                        return@before
                    }
                    try {
                        val authToken = it.header("authorization")
                            ?.replace("bearer", "", ignoreCase = true)
                            ?.replace("bearer:", "", ignoreCase = true)
                            ?.trim() ?: throw UnauthorizedResponse("authorization not sent")

                        Session.setAuthorizedUser(
                            Auth.validateAuthToken(authToken, skipValidate = false)
                        )

                    } catch (e: Exception) {
                        logger.warn("exception in validating authToken", e)
                        throw UnauthorizedResponse("unable to validate auth-token, it's either invalid or expired")
                    }
                }
                path("/tenant") {
                    before {

                        if (it.method() == HandlerType.OPTIONS) {
                            return@before
                        }
                        if (!currentRoles().contains("ROLE_TENANT_ADMIN") && !currentRoles().contains("ROLE_TENANT_USER")) {
                            throw UnauthorizedResponse("user does not have role ROLE_TENANT_ADMIN/ROLE_TENANT_USER")
                        }
                        if (currentTenant() == null) {
                            throw UnauthorizedResponse("user does not belong to a tenant")
                        }
                    }
                    get("/dashboard", Dashboard::dashboard)
                    get("/role", RoleCtrl::getAll)
                    get("/documentType", DocumentTypeCtrl::getAll)
                    get("/workflow", SystemWorkflowCtrl::getAll)
                    get("/workflow/{id}", SystemWorkflowCtrl::getOne)
                    path("/user") {
                        get("", TenantUserCtrl::getAll)
                        post("", TenantUserCtrl::save)
                        post("/{id}", TenantUserCtrl::update)
                        get("/{id}", TenantUserCtrl::getOne)
                        delete("/{id}", TenantUserCtrl::delete)
                    }
                    path("/customer") {
                        get("", CustomerCtrl::getAll)
                        post("", CustomerCtrl::save)
                        get("/gstin", CustomerExtraCtrl::getGstin)
                        post("/{id}", CustomerCtrl::update)
                        get("/{id}", CustomerCtrl::getOne)
                        delete("/{id}", CustomerCtrl::delete)
                        post("/{id}/comment", CustomerCtrl::addComment)
                        post("/{id}/tags", CustomerCtrl::manageTags)
                    }
                    path("/task") {
                        get("", TaskCtrl::getAll)
                        post("", TaskCtrl::save)
                        post("/{id}", TaskCtrl::update)
                        get("/{id}/view", TasksStepCtrl::view)
                        get("/{id}", TaskCtrl::getOne)
                        delete("/{id}", TaskCtrl::delete)
                        post("/{id}/comment", TaskCtrl::addComment)
                        post("/{id}/tags", TaskCtrl::manageTags)
                        post("/{id}/next", TasksStepCtrl::next)
                    }
                    path("/person") {
                        get("", CustomerContactCtrl::getAll)
                        post("", CustomerContactCtrl::save)
                        post("/{id}", CustomerContactCtrl::update)
                        get("/{id}", CustomerContactCtrl::getOne)
                        delete("/{id}", CustomerContactCtrl::delete)
                    }
                    path("/document") {
                        post("/upload", FileCtrl::uploadFile)
                        get("", DocumentCtrl::getAll)
                        post("", DocumentCtrl::save)
                        post("/{id}", DocumentCtrl::update)
                        get("/{id}", DocumentCtrl::getOne)
                        delete("/{id}", DocumentCtrl::delete)
                        post("/{id}/comment", DocumentCtrl::addComment)
                        post("/{id}/tags", DocumentCtrl::manageTags)
                    }

                    get("/{entity}", Entities::getAll)
                    post("/{entity}/next", Entities::getNextSeqNo)
                    get("/{entity}/{id}", Entities::view)
                    post("/{entity}/search", Entities::search)
                    post("/{entity}", Entities::create)

                    put("/{entity}/{id}", Entities::update)
                    delete("/{entity}/{id}", Entities::delete)
                }
                path("/admin") {
                    before {

                        if (it.method() == HandlerType.OPTIONS) {
                            return@before
                        }
                        if (!currentRoles().contains("ROLE_ADMIN")) {
                            throw UnauthorizedResponse("user does not have role role_admin")
                        }
                    }
                    path("/tenant") {
                        get("", TenantCtrl::getAll)
                        post("", TenantCtrl::save)
                        post("/{id}", TenantCtrl::update)
                        get("/{id}", TenantCtrl::getOne)
                        delete("/{id}", TenantCtrl::delete)
                    }
                    path("/role") {
                        get("", RoleCtrl::getAll)
                        post("", RoleCtrl::save)
                        post("/{id}", RoleCtrl::update)
                        get("/{id}", RoleCtrl::getOne)
                        delete("/{id}", RoleCtrl::delete)
                    }
                    path("/user") {
                        get("", UserCtrl::getAll)
                        post("", UserCtrl::save)
                        post("/{id}", UserCtrl::update)
                        get("/{id}", UserCtrl::getOne)
                        delete("/{id}", UserCtrl::delete)
                    }
                    path("/documentType") {
                        get("", DocumentTypeCtrl::getAll)
                        post("", DocumentTypeCtrl::save)
                        post("/{id}", DocumentTypeCtrl::update)
                        get("/{id}", DocumentTypeCtrl::getOne)
                        delete("/{id}", DocumentTypeCtrl::delete)
                    }
                    path("/workflow") {
                        get("", SystemWorkflowCtrl::getAll)
                        post("", SystemWorkflowCtrl::save)
                        post("/{id}", SystemWorkflowCtrl::update)
                        get("/{id}", SystemWorkflowCtrl::getOne)
                        delete("/{id}", SystemWorkflowCtrl::delete)
                    }
                }
            }
        }
    }
    app.exception(DuplicateKeyException::class.java) { _, ctx ->
        ctx.status(400).json(mapOf("status" to false, "message" to "An Object of same name/id exists"))
    }
    app.exception(InvalidFormatException::class.java) { ife, ctx ->
        logger.error("exception in format", ife)
        ctx.status(400).json(mapOf("status" to false, "message" to "invalid data format, ${ife.message}"))
    }
    app.exception(MissingKotlinParameterException::class.java) { ife, ctx ->
        logger.error("exception in kotlin parameter", ife)
        ctx.status(400).json(
            mapOf(
                "status" to false,
                "message" to "invalid data format, ${ife.parameter.name} is missing in payload"
            )
        )
    }
    app.start(7654)
    SDNotify.sendNotify()
    Session.registerConsumer(Event.SAVE, object : EventConsumer {
        override fun consume(c: Any, event: Event) {
            if (c is WorkflowInstance && event == Event.SAVE) {
                val wfId = c.workflow?.id
                if (wfId != null) {
                    val wf = database.find(Workflow::class.java, wfId) ?: return
                    c.totalSteps = wf.workflowSteps.size
                    c.currentStep = wf.workflowSteps.first().idx
                    logger.warn("Updated Task Steps with ${c.totalSteps}")
                    c.update()
                }
            }
        }

    })
    logger.warn("App Started v1.1")
}