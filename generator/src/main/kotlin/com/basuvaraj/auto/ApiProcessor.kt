package com.basuvaraj.auto

import com.basuvaraj.config.auto.DbOp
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

                    val javaFile = TypeSpec.objectBuilder(fileName)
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
                                    addMember("summary = %S", "Save/Update a $entityName")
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
                                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${dtoName}::class, mimeType = \"application/json\")])]"
                                    )
                                }
                            )
                            append(
                                """
            |val t = ctx.bodyAsClass(${dtoName}::class.java)
            |if (t.id == 0L) {
            |    database.save($clsName().apply {
            |        from$dtoName(t)
            |        ${path.saveQuery}
            |    })
            |} else {
            |    database.update(
            |        database.find($clsName::class.java, t.id)?.apply {
            |            from$dtoName(t)
            |            ${path.saveQuery}
            |        } ?: throw NotFoundResponse()
            |    )
            |}
            |ctx.json(t)""".trimMargin()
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
                                    addMember("queryParams = %L", "[OpenApiParam(\"orderBy\", example = \"createdAt\"), OpenApiParam(\"q\", type = Map::class, example = \"{\\\"createdAt\\\": {\\\"op\\\":\\\"LT\\\", \\\"value\\\":\\\"2024-01-01\\\"}, \\\"createdBy\\\": {\\\"op\\\":\\\"EQ\\\", \\\"value\\\":\\\"admin\\\"}}\\\"\"  )]")
                                    addMember("tags = %L", "[\"$simpleName\"]")
                                    addMember("methods = %L", "[HttpMethod.GET]")
                                    addMember(
                                        "responses = %L",
                                        "[OpenApiResponse(\"200\", [OpenApiContent(from = Array<${dtoName}>::class, mimeType = \"application/json\")])]"
                                    )
                                }
                            )
                            val queryFiltersFromAnnotation = path.getAllQuery.filters.joinToString("\n") {
                                ".${it.op.dbOps}(\"${it.col}\", ${it.value})"
                            }
                            appendLine(
                                """
                            |val orderBy = ctx.queryParam("orderBy") ?: "createdAt"
                            |val q = ctx.queryParam("q") ?: "{}"
                            |val x = om.readValue<Map<String,DbFilter>>(q)
                            |ctx.json(
                            |database.find($clsName::class.java)
                            |.apply {
                            |   val w = this.where()
                            |   $queryFiltersFromAnnotation
                            |   applyFilter(w, x)
                            |}
                            |.orderBy(orderBy)
                            |.findList()
                            |.map { it.to$dtoName() }
                            |)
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
                                        "[OpenApiResponse(\"200\", [OpenApiContent(from = ${dtoName}::class, mimeType = \"application/json\")])]"
                                    )
                                }
                            )
                            append(
                                """
                            |ctx.json(
                            |   database.find($clsName::class.java, ctx.pathParam("id"))?.apply {
                            |       delete()
                            |   }?.to$dtoName() ?: throw NotFoundResponse()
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

}