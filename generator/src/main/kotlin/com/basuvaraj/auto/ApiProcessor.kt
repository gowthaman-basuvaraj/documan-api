package com.basuvaraj.auto

import com.google.auto.service.AutoService
import com.hanggrian.kotlinpoet.buildAnnotationSpec
import com.hanggrian.kotlinpoet.buildFunSpec
import com.hanggrian.kotlinpoet.buildParameterSpec
import com.hanggrian.kotlinpoet.classNamed
import com.squareup.kotlinpoet.TypeSpec
import java.io.File
import javax.annotation.processing.*
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import kotlin.metadata.jvm.KotlinClassMetadata

@SupportedAnnotationTypes(
    "com.basuvaraj.auto.Api"
)
@SupportedSourceVersion(SourceVersion.RELEASE_21)
@AutoService(Processor::class)
class ApiProcessor : AbstractProcessor() {

    override fun process(set: Set<TypeElement?>, roundEnvironment: RoundEnvironment): Boolean {
        val annotatedHandlers: Set<Element> = roundEnvironment.getElementsAnnotatedWith(
            Api::class.java
        )

        annotatedHandlers.forEach { targetEntity ->
            val api = targetEntity.getAnnotation(Api::class.java)

            val md = targetEntity.getAnnotation(Metadata::class.java)
            val kcm = KotlinClassMetadata.readLenient(md)
            val pkg = getPkgName(processingEnv.elementUtils, targetEntity)
            if (kcm is KotlinClassMetadata.Class) {
                val clsName = targetEntity.simpleName.toString()
                api.paths.forEach { path ->
                    val entityName = path.name.ifEmpty { clsName }
                    val simpleName = entityName.replace(" ", "")
                    val fileName = "${simpleName}Ctrl"
                    val dtoName = path.dto.ifEmpty {
                        "${clsName}Dto"
                    }
                    val viewDto = path.readDto.ifEmpty {
                        dtoName
                    }

                    val commentFun = getCommentsFun(entityName, simpleName, path, dtoName, clsName, viewDto)
                    val tagsFun = getTagsFun(entityName, simpleName, path, dtoName, clsName, viewDto)
                    val javaFile = TypeSpec.objectBuilder(fileName)
                        .apply {
                            if (path.addComment) {
                                addFunction(commentFun)
                            }
                            if (path.manageTags) {
                                addFunction(tagsFun)
                            }
                        }
                        .addFunction(buildFunSpec("getOne") {
                            parameters.add(
                                buildParameterSpec(
                                    "ctx",
                                    classNamed("Context"),
                                ) {
                                })
                            annotations.add(
                                buildAnnotationSpec(classNamed("OpenApi")) {
                                    addMember("summary = %S", "Get a $entityName")
                                    addMember("operationId = %S", "get$simpleName")
                                    addMember("path = %S", "${path.path}/{id}")
                                    addMember("tags = %L", "[\"$simpleName\"]")
                                    addMember("pathParams = %L", "[OpenApiParam(name = \"id\", required = true)]")
                                    addMember("methods = %L", "[HttpMethod.GET]")
                                    addMember(
                                        "responses = %L",
                                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${viewDto}::class, mimeType = \"application/json\")])]"
                                    )
                                }
                            )
                            append(
                                """
                            |ctx.json(
                            |   database.find($clsName::class.java, ctx.pathParam("id"))?.to$viewDto() ?: throw NotFoundResponse()
                            |)
                        """.trimMargin()
                            )
                        })
                        .addFunction(buildFunSpec("save") {
                            parameters.add(
                                buildParameterSpec(
                                    "ctx",
                                    classNamed("Context"),
                                ) {
                                }
                            )
                            annotations.add(
                                buildAnnotationSpec(classNamed("OpenApi")) {
                                    addMember("summary = %S", "Save a $entityName")
                                    addMember("operationId = %S", "save$simpleName")
                                    addMember("path = %S", path.path)
                                    addMember("tags = %L", "[\"$simpleName\"]")
                                    addMember("methods = %L", "[HttpMethod.POST]")
                                    addMember(
                                        "requestBody = %L",
                                        "OpenApiRequestBody(content = [OpenApiContent(${dtoName}::class)])"
                                    )
                                    addMember(
                                        "responses = %L",
                                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${viewDto}::class, mimeType = \"application/json\")])]"
                                    )
                                }
                            )
                            //language=kotlin
                            append(
                                """
            |val t = ctx.bodyAsClass(${dtoName}::class.java)
            |ctx.json(
            |    
            |        $clsName().apply {
            |            from$dtoName(t)
            |            ${path.saveQuery}
            |            save()
            |        }
            |    .apply{postEvent(this, Event.SAVE)}.to$viewDto()
            |)""".trimMargin()
                            )
                        })
                        .addFunction(buildFunSpec("update") {
                            parameters.add(
                                buildParameterSpec(
                                    "ctx",
                                    classNamed("Context"),
                                ) {
                                }
                            )
                            annotations.add(
                                buildAnnotationSpec(classNamed("OpenApi")) {
                                    addMember("summary = %S", "Update a $entityName")
                                    addMember("operationId = %S", "update$simpleName")
                                    addMember("path = %S", "${path.path}/{id}")
                                    addMember("pathParams = %L", "[OpenApiParam(name = \"id\", required = true)]")
                                    addMember("tags = %L", "[\"$simpleName\"]")
                                    addMember("methods = %L", "[HttpMethod.POST]")
                                    addMember(
                                        "requestBody = %L",
                                        "OpenApiRequestBody(content = [OpenApiContent(${dtoName}::class)])"
                                    )
                                    addMember(
                                        "responses = %L",
                                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${viewDto}::class, mimeType = \"application/json\")])]"
                                    )
                                }
                            )
                            //language=kotlin
                            append(
                                """
            |val t = ctx.bodyAsClass(${dtoName}::class.java)
            |val id = ctx.pathParam("id")
            |val ent = database.find($clsName::class.java, id)?.apply {
            |                from$dtoName(t)
            |                ${path.saveQuery}
            |                update()
            |            } ?: throw NotFoundResponse()
            |ctx.json(ent.apply{postEvent(this, Event.UPDATE)}.to$viewDto())""".trimMargin()
                            )
                        })
                        .addFunction(buildFunSpec("getAll") {
                            parameters.add(
                                buildParameterSpec(
                                    "ctx",
                                    classNamed("Context"),
                                ) {
                                }
                            )
                            annotations.add(
                                buildAnnotationSpec(classNamed("OpenApi")) {
                                    addMember("summary = %S", "Get all $entityName")
                                    addMember("operationId = %S", "getAll$simpleName")
                                    addMember("path = %S", path.path)
                                    addMember(
                                        "queryParams = %L", """[
                                        |OpenApiParam("orderBy", example = "createdAt"),
                                        |OpenApiParam("order", example = "asc"), 
                                        |OpenApiParam("page", example = "1", type = Int::class), 
                                        |OpenApiParam("q", type = Map::class, example = "{\"createdAt\": {\"op\":\"LT\", \"value\":\"2024-01-01\"}, \"createdBy\": {\"op\":\"EQ\", \"value\":\"admin\"}}\""  )
                                        |]""".trimMargin()
                                    )
                                    addMember("tags = %L", "[\"$simpleName\"]")
                                    addMember("methods = %L", "[HttpMethod.GET]")
                                    addMember(
                                        "responses = %L",
                                        """[
                                            |OpenApiResponse("200", 
                                            |[OpenApiContent(from = Array<${viewDto}>::class, mimeType = "application/json")], 
                                            |headers = [
                                            |   OpenApiParam("x-max-pages", description = "maximum pages in this result", type = Int::class), 
                                            |   OpenApiParam("x-current-page", description = "current page of result", type = Int::class), 
                                            |   OpenApiParam("x-total-records", description = "total number of records", type = Int::class), 
                                            |   OpenApiParam("x-per-page", description = "number of records per page", type = Int::class)
                                            |   ])
                                            |]""".trimMargin()
                                    )
                                }
                            )
                            val queryFiltersFromAnnotation = path.getAllQuery.filters.joinToString("\n") {
                                ".${it.op.dbOps}(\"${it.col}\", ${it.value})"
                            }
                            //language=kotlin
                            appendLine(
                                """
                            |val orderBy = ctx.queryParam("orderBy") ?: "createdAt"
                            |val order = ctx.queryParam("order") ?: "desc"
                            |val page = ctx.queryParam("page")?.toIntOrNull() ?: 1
                            |val q = ctx.queryParam("q") ?: "{}"
                            |val x = om.readValue<Map<String,DbFilter>>(q)
                            |val records = database.find($clsName::class.java)
                            |.apply {
                            |   val w = this.where()
                            |   $queryFiltersFromAnnotation
                            |   applyFilter(w, x)
                            |}
                            |.orderBy("${'$'}orderBy ${'$'}order")
                            |.setFirstRow((page-1)*100).setMaxRows(100).findPagedList()
                            |ctx.json(records.list.map { it.to$viewDto() })
                            |.header("x-max-pages", records.totalPageCount.toString())
                            |.header("x-current-page", page.toString())
                            |.header("x-total-records", records.totalCount.toString())
                            |.header("x-per-page", "100")
                        """.trimMargin()
                            )
                        })
                        .addFunction(buildFunSpec("delete") {
                            parameters.add(
                                buildParameterSpec(
                                    "ctx",
                                    classNamed("Context"),
                                ) {
                                }
                            )

                            annotations.add(
                                buildAnnotationSpec(classNamed("OpenApi")) {
                                    addMember("summary = %S", "Delete a $entityName")
                                    addMember("operationId = %S", "delete$simpleName")
                                    addMember("path = %S", "${path.path}/{id}")
                                    addMember("tags = %L", "[\"$simpleName\"]")
                                    addMember("pathParams = %L", "[OpenApiParam(name = \"id\", required = true)]")
                                    addMember("methods = %L", "[HttpMethod.DELETE]")
                                    addMember(
                                        "responses = %L",
                                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${viewDto}::class, mimeType = \"application/json\")])]"
                                    )
                                }
                            )
                            append(
                                """
                            |ctx.json(
                            |   database.find($clsName::class.java, ctx.pathParam("id"))?.apply {
                            |       delete()
                            |   }?.to$viewDto() ?: throw NotFoundResponse()
                            |)
                        """.trimMargin()
                            )
                        })
                        .build()


                    val options = processingEnv.options
                    val generatedPath = options["kapt.kotlin.generated"]!!

                    val pf = File.separatorChar
                    val s = generatedPath + pf + pkg.replace('.', pf) + pf + "controller"
                    File(s).apply {
                        println(absolutePath)
                        mkdirs()
                        File(this, "${fileName}.kt").writeText(
                            """
                        |package ${pkg}.controller
                        |import io.javalin.http.*
                        |import $pkg.*
                        |import com.basuvaraj.domain.Session.database
                        |import com.basuvaraj.domain.Session.om
                        |import com.basuvaraj.domain.Session.postEvent
                        |import com.basuvaraj.domain.Session.applyFilter
                        |import com.fasterxml.jackson.module.kotlin.readValue
                        |import com.basuvaraj.config.auto.*
                        |import com.basuvaraj.domain.dto.*
                        |import io.javalin.openapi.*
                        |
                        |$javaFile
                    """.trimMargin()
                        )
                    }
                }
            }


        }


        return true
    }

    private fun getCommentsFun(entityName: String, simpleName: String, path: Path, dtoName: String, clsName: String, viewDto: String) =
        buildFunSpec("addComment") {
            parameters.add(
                buildParameterSpec(
                    "ctx",
                    classNamed("Context"),
                ) {
                })
            annotations.add(
                buildAnnotationSpec(classNamed("OpenApi")) {
                    addMember("summary = %S", "Add Comment To $entityName")
                    addMember("operationId = %S", "addCommentTo$simpleName")
                    addMember("path = %S", "${path.path}/{id}/comment")
                    addMember("tags = %L", "[\"$simpleName\"]")
                    addMember("pathParams = %L", "[OpenApiParam(name = \"id\", required = true)]")
                    addMember(
                        "requestBody = %L",
                        "OpenApiRequestBody(content = [OpenApiContent(Comment::class)])"
                    )
                    addMember("methods = %L", "[HttpMethod.POST]")
                    addMember(
                        "responses = %L",
                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${viewDto}::class, mimeType = \"application/json\")])]"
                    )
                }
            )
            append(
                """
                                |val t = ctx.bodyAsClass(Comment::class.java)
                                |val d = database.find($clsName::class.java, ctx.pathParam("id")) ?: throw NotFoundResponse()
                                |d.comments += listOf(t)
                                |database.update(d)
                                |ctx.json(d.to${viewDto}())
                            """.trimMargin()
            )
        }

    private fun getTagsFun(entityName: String, simpleName: String, path: Path, dtoName: String, clsName: String, viewDto: String) =
        buildFunSpec("manageTags") {
            parameters.add(
                buildParameterSpec(
                    "ctx",
                    classNamed("Context"),
                ) {
                })
            annotations.add(
                buildAnnotationSpec(classNamed("OpenApi")) {
                    addMember("summary = %S", "Manage Tags Of $entityName (will replace)")
                    addMember("operationId = %S", "manageTagsOf$simpleName")
                    addMember("path = %S", "${path.path}/{id}/tags")
                    addMember("tags = %L", "[\"$simpleName\"]")
                    addMember("pathParams = %L", "[OpenApiParam(name = \"id\", required = true)]")
                    addMember(
                        "requestBody = %L",
                        "OpenApiRequestBody(content = [OpenApiContent(Tags::class)])"
                    )
                    addMember("methods = %L", "[HttpMethod.POST]")
                    addMember(
                        "responses = %L",
                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${viewDto}::class, mimeType = \"application/json\")])]"
                    )
                }
            )
            append(
                """
                                    |val t = ctx.bodyAsClass(Tags::class.java)
                                    |val d = database.find($clsName::class.java, ctx.pathParam("id")) ?: throw NotFoundResponse()
                                    |d.tags = t.tags
                                    |database.update(d)
                                    |ctx.json(d.to${viewDto}())
                                """.trimMargin()
            )
        }


}