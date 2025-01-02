package com.basuvaraj.auto

import com.google.auto.service.AutoService
import com.hanggrian.kotlinpoet.buildAnnotationSpec
import com.hanggrian.kotlinpoet.buildFunSpec
import com.hanggrian.kotlinpoet.buildParameterSpec
import com.hanggrian.kotlinpoet.classNamed
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.ParameterizedTypeName
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import java.io.File
import javax.annotation.processing.*
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.reflect.jvm.internal.impl.builtins.jvm.JavaToKotlinClassMap
import kotlin.reflect.jvm.internal.impl.name.FqName

@SupportedAnnotationTypes(
    "com.basuvaraj.auto.Api"
)
@SupportedSourceVersion(SourceVersion.RELEASE_21)
@AutoService(Processor::class)
class GenerateApiProcessor : AbstractProcessor() {

    override fun process(set: Set<TypeElement?>, roundEnvironment: RoundEnvironment): Boolean {
        val annotatedHandlers: Set<Element> = roundEnvironment.getElementsAnnotatedWith(
            Api::class.java
        )


        annotatedHandlers.forEach { targetEntity ->
            val md = targetEntity.getAnnotation(Metadata::class.java)
            val kcm = KotlinClassMetadata.readLenient(md)
            val pkg = getPkgName(processingEnv.elementUtils, targetEntity)
            val simpleName = targetEntity.simpleName
            val simpleNameLS =
                simpleName.mapIndexed { index, c -> if (index == 0) "$c".lowercase() else c }.joinToString("")
            val fileName = "${simpleName}Ctrl"
            if (kcm is KotlinClassMetadata.Class) {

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
                                addMember("summary = %S", "Save/Update a $simpleName")
                                addMember("operationId = %S", "save$simpleName")
                                addMember("path = %S", "/api/admin/$simpleNameLS")
                                addMember("tags = %L", "[\"$simpleName\"]")
                                addMember("methods = %L", "[HttpMethod.POST]")
                                addMember("requestBody = %L", "OpenApiRequestBody(content = [OpenApiContent(${simpleName}Dto::class)])")
                                addMember(
                                    "responses = %L",
                                    "[OpenApiResponse(\"200\", [OpenApiContent(from = ${simpleName}Dto::class, mimeType = \"application/json\")])]"
                                )
                            }
                        )
                        append(
                            """
            |val t = ctx.bodyAsClass(${simpleName}Dto::class.java)
            |if (t.id == 0L) {
            |    database.save($simpleName().apply {
            |        fromDto(t)
            |    })
            |} else {
            |    database.update(
            |        database.find($simpleName::class.java, t.id)?.apply {
            |            fromDto(t)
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
                                addMember("summary = %S", "Get all $simpleName")
                                addMember("operationId = %S", "getAll$simpleName")
                                addMember("path = %S", "/api/admin/$simpleNameLS")
                                addMember("tags = %L", "[\"$simpleName\"]")
                                addMember("methods = %L", "[HttpMethod.GET]")
                                addMember(
                                    "responses = %L",
                                    "[OpenApiResponse(\"200\", [OpenApiContent(from = Array<${simpleName}Dto>::class, mimeType = \"application/json\")])]"
                                )
                            }
                        )
                        appendLine(
                            """
                            |ctx.json(
                            |database.find($simpleName::class.java).findList().map { it.toDto() }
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
                                addMember("summary = %S", "Delete a $simpleName")
                                addMember("operationId = %S", "delete$simpleName")
                                addMember("path = %S", "/api/admin/$simpleNameLS/{id}")
                                addMember("tags = %L", "[\"$simpleName\"]")
                                addMember("pathParams = %L", "[OpenApiParam(name = \"id\", required = true)]")
                                addMember("methods = %L", "[HttpMethod.DELETE]")
                                addMember(
                                    "responses = %L",
                                    "[OpenApiResponse(\"200\", [OpenApiContent(from = ${simpleName}Dto::class, mimeType = \"application/json\")])]"
                                )
                            }
                        )
                        append(
                            """
                            |ctx.json(
                            |   database.find($simpleName::class.java, ctx.pathParam("id"))?.apply {
                            |       delete()
                            |   }?.toDto() ?: throw NotFoundResponse()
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
                        |import com.basuvaraj.domain.dto.*
                        |import io.javalin.openapi.*
                        |
                        |$javaFile
                    """.trimMargin()
                    )
                }

            }


        }


        return true
    }


    private fun makeCallStr(variables: List<VariableElement>): String {
        return variables.joinToString(", ") { ve -> "${ve.simpleName} = this.${ve.simpleName}" }
    }

    private fun TypeName.javaToKotlinType(): TypeName = if (this is ParameterizedTypeName) {
        (rawType.javaToKotlinType() as ClassName).parameterizedBy(
            *typeArguments.map { it.javaToKotlinType() }.toTypedArray()
        )
    } else {
        val className = JavaToKotlinClassMap.INSTANCE
            .mapJavaToKotlin(FqName(toString()))?.asSingleFqName()?.asString()
        if (className == null) this
        else ClassName.bestGuess(className)
    }

}