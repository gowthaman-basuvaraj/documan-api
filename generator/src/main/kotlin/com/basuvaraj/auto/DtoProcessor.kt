package com.basuvaraj.auto

import com.google.auto.service.AutoService
import com.hanggrian.kotlinpoet.classNamed
import com.squareup.kotlinpoet.*
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import jakarta.persistence.ManyToOne
import java.io.File
import java.util.*
import javax.annotation.processing.*
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import kotlin.metadata.KmProperty
import kotlin.metadata.isNullable
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.reflect.jvm.internal.impl.builtins.jvm.JavaToKotlinClassMap
import kotlin.reflect.jvm.internal.impl.name.FqName

@SupportedAnnotationTypes(
    "com.basuvaraj.auto.Dto", "com.basuvaraj.auto.SkipDto", "com.basuvaraj.auto.ReadonlyDto"
)
@SupportedSourceVersion(SourceVersion.RELEASE_21)
@AutoService(Processor::class)
class DtoProcessor : AbstractProcessor() {


    private val idClassMade = arrayListOf<String>()

    @OptIn(DelicateKotlinPoetApi::class)
    override fun process(set: Set<TypeElement?>, roundEnvironment: RoundEnvironment): Boolean {
        val annotatedHandlers: Set<Element> = roundEnvironment.getElementsAnnotatedWith(
            Dto::class.java
        )

        fun collectVariables(element: Element): List<Element> {
            val sc = (element as TypeElement).superclass
            if (sc.kind == TypeKind.DECLARED && sc.asTypeName().toString() != "io.ebean.Model") {
                val superClassTypeElement = (sc as DeclaredType).asElement() as TypeElement
                return element.enclosedElements + collectVariables(superClassTypeElement)
            } else {
                return element.enclosedElements
            }
        }
        annotatedHandlers.forEach { targetEntity ->

            val md = targetEntity.getAnnotation(Metadata::class.java)
            val kcm = KotlinClassMetadata.readLenient(md)
            val simpleName = targetEntity.simpleName.toString()
            val allVariables = collectVariables(targetEntity).filterIsInstance<VariableElement>()
            val dto = targetEntity.getAnnotation(Dto::class.java)!!

            val toGenerate = if (dto.extraDto.isEmpty()) {
                val fileName = "${simpleName}Dto"
                arrayOf(ExtraDto(fileName))
            } else {
                val fileName = "${simpleName}Dto"
                if (dto.makeDefault) {
                    arrayOf(ExtraDto(fileName)) + dto.extraDto
                } else {
                    dto.extraDto
                }
            }


            val options = processingEnv.options
            val generatedPath = options["kapt.kotlin.generated"]!!
            val pkg = getPkgName(processingEnv.elementUtils, targetEntity)

            //generate ManyToOne Id Class


            for (extraDto in toGenerate) {
                val fileName = extraDto.name
                val isReadDto = extraDto.readonly
                val variables = allVariables
                    .filter {
                        //if extraFields are mentioned then add
                        (extraDto.fields.contains(it.simpleName.toString()) ||
                                //if skipDto is not present, then add
                                it.getAnnotation(SkipDto::class.java) == null
                                )
                    }.filter {
                        //if readDto, then add if it contains the annotation, else skip for rest
                        isReadDto || (extraDto.fields.contains(it.simpleName.toString()) || it.getAnnotation(ReadonlyDto::class.java) == null)
                    }

                val manyToOnes = allVariables.filter {
                    it.getAnnotation(ManyToOne::class.java) != null
                }

                manyToOnes.forEach {
                    val type = (it.asType().asTypeName() as ClassName).simpleName
                    if (!idClassMade.contains(type)) {
                        makeIdClass(pkg, type, generatedPath)
                        idClassMade.add(type)
                    }
                }
                val javaFile =
                    FileSpec.builder("${pkg}.dto", fileName)
                        .addImport(pkg, manyToOnes.map { ve ->
                            val className = ve.asType().asTypeName() as ClassName
                            className.simpleName
                        }) //a temp hack
                        .addImport("io.javalin.http", "BadRequestResponse", "NotFoundResponse")
                        .addType(
                            TypeSpec.classBuilder(fileName)
                                .addModifiers(KModifier.DATA)
                                .primaryConstructor(FunSpec.constructorBuilder().apply {
                                    variables.forEach { variableElement ->
                                        val varName = variableElement.simpleName.toString()
                                        val varType = variableElement.asType()
                                        val isRef = isManyToOne(variableElement)
                                        val isEmb = isReadDto && isEmbed(variableElement)

                                        if (isRef != null) {
                                            val cn = varType.asTypeName() as ClassName
                                            val isOptional = isOptional(variableElement)

                                            if (isEmb) {
                                                val emb = getEmbed(variableElement)
                                                if (emb.name.isEmpty()) {

                                                    addParameter(
                                                        varName,
                                                        classNamed("$pkg.${cn.simpleName}").copy(nullable = isOptional)
                                                    )
                                                } else {

                                                    addParameter(
                                                        varName,
                                                        classNamed("$pkg.dto.${emb.name}").copy(nullable = isOptional)
                                                    )
                                                }
                                            } else {
                                                addParameter(
                                                    varName,
                                                    classNamed("$pkg.dto.${cn.simpleName}Id").copy(nullable = isOptional)
                                                )
                                            }
                                        } else {
                                            addParameter(
                                                ParameterSpec.builder(
                                                    varName,
                                                    varType.asTypeName().javaToKotlinType()
                                                        .copy(nullable = checkNullable(kcm, variableElement))
                                                ).apply {
                                                    if (varName == "id") {
                                                        defaultValue("0")
                                                    }
                                                }.build()
                                            )
                                        }

                                    }
                                }.build()).apply {
                                    variables.forEach { variableElement ->
                                        val varName = variableElement.simpleName.toString()
                                        val varType = variableElement.asType().asTypeName()

                                        val isRef = isManyToOne(variableElement)
                                        val isEmb = isReadDto && isEmbed(variableElement)

                                        if (isRef != null) {
                                            val cn = varType as ClassName
                                            val isOptional = isOptional(variableElement)
                                            if (isEmb) {
                                                val emb = getEmbed(variableElement)
                                                if (emb.name.isEmpty()) {
                                                    addProperty(
                                                        PropertySpec.builder(
                                                            varName,
                                                            classNamed("$pkg.${cn.simpleName}").copy(nullable = isOptional)
                                                        ).initializer(varName).build()
                                                    )
                                                } else {
                                                    addProperty(
                                                        PropertySpec.builder(
                                                            varName,
                                                            classNamed("$pkg.dto.${emb.name}").copy(nullable = isOptional)
                                                        ).initializer(varName).build()
                                                    )
                                                }
                                            } else {
                                                addProperty(
                                                    PropertySpec.builder(
                                                        varName,
                                                        classNamed("$pkg.dto.${cn.simpleName}Id").copy(nullable = isOptional)
                                                    ).initializer(varName).build()
                                                )
                                            }
                                        } else {
                                            addProperty(
                                                PropertySpec
                                                    .builder(
                                                        varName,
                                                        varType.javaToKotlinType()
                                                            .copy(nullable = checkNullable(kcm, variableElement))
                                                    )
                                                    .initializer(varName)
                                                    .build()
                                            )
                                        }


                                    }

                                }.build()
                        )
                        .addFunction(
                            FunSpec.builder("to$fileName")
                                .receiver(targetEntity.asType().asTypeName())
                                .returns(TypeVariableName(fileName))
                                .addStatement("return $fileName(${makeCallStr(variables, isReadDto)})").build()
                        )
                        .addFunction(
                            FunSpec.builder("from$fileName").receiver(targetEntity.asType().asTypeName())
                                .addParameter("dto", TypeVariableName(fileName))
                                .returns(targetEntity.asType().asTypeName()).apply {
                                    variables.forEach { ve ->
                                        val isRef = isManyToOne(ve)
                                        val isEmb = isReadDto && isEmbed(ve)
                                        if (isRef != null) {
                                            val className = ve.asType().asTypeName() as ClassName
                                            val type = className.simpleName
                                            if (isEmb) {
                                                val emb = getEmbed(ve)
                                                val nullable = isOptional(ve)
                                                if (emb.name.isEmpty()) {
                                                    addStatement("this.${ve.simpleName} = dto.${ve.simpleName}")
                                                } else {
                                                    if (nullable) {
                                                        addStatement(
                                                            """this.${ve.simpleName} = ${type}().apply {
                                                        |   if(dto.${ve.simpleName} != null) {
                                                        |       from${emb.name}(dto.${ve.simpleName})
                                                        |   }
                                                        |} """.trimMargin()
                                                        )
                                                    } else {
                                                        addStatement(
                                                            """this.${ve.simpleName} = ${type}().apply {
                                                        |       from${emb.name}(dto.${ve.simpleName} ?: throw BadRequestResponse("${ve.simpleName} is required"))
                                                        |} """.trimMargin()
                                                        )
                                                    }
                                                }
                                            } else {
                                                addStatement("this.${ve.simpleName} = dto.${ve.simpleName}?.to${type}()")
                                            }
                                        } else {
                                            if (ve.simpleName.toString() != "id") {
                                                addStatement("this.${ve.simpleName} = dto.${ve.simpleName}")
                                            }
                                        }
                                    }
                                }.addStatement("return this").build()
                        ).build()


                javaFile.writeTo(File(generatedPath))
            }


        }


        return true
    }

    @OptIn(DelicateKotlinPoetApi::class)
    private fun isManyToOne(variableElement: VariableElement): String? {
        return variableElement.annotationMirrors
            .map {
                it.annotationType.asTypeName().toString()
            }
            .firstOrNull {
                it.contains("manytoone", ignoreCase = true) &&
                        !it.contains("embeddto", ignoreCase = true)
            }
    }

    private fun getEmbed(variableElement: VariableElement): EmbedDto {
        return variableElement.getAnnotation(EmbedDto::class.java)
    }

    private fun isOptional(variableElement: VariableElement): Boolean {
        return isManyToOne(variableElement) != null && variableElement.getAnnotation(ManyToOne::class.java).optional
    }

    @OptIn(DelicateKotlinPoetApi::class)
    private fun isEmbed(variableElement: VariableElement): Boolean {
        return variableElement.annotationMirrors
            .map {
                it.annotationType.asTypeName().toString()
            }
            .firstOrNull {
                it.contains("embeddto", ignoreCase = true)
            } != null
    }

    private fun makeIdClass(pkg: String, type: String, generatedPath: String) {
        val idClassName = "${type}Id"
        val actualClass = classNamed("$pkg.$type")

        val javaFile = FileSpec.builder("${pkg}.dto", idClassName)
            .addType(
                TypeSpec.classBuilder(idClassName)
                    .primaryConstructor(
                        FunSpec.constructorBuilder().addParameter(
                            "id", LONG
                        ).build()
                    )
                    .addProperty(
                        PropertySpec.builder(
                            "id", LONG
                        ).initializer("id").build()
                    )
                    .addFunction(
                        FunSpec.builder("to$type")
                            .returns(actualClass)
                            .addStatement("val x =  $type()")
                            .addStatement("x.id = id")
                            .addStatement("return x")
                            .build()
                    )
                    .build()
            )
            .addFunction(
                FunSpec.builder("toId")
                    .receiver(actualClass)
                    .returns(TypeVariableName(idClassName))
                    .addStatement("return $idClassName(id)").build()
            )
            .build()


        javaFile.writeTo(File(generatedPath))
    }

    private fun getKProperty(kcm: KotlinClassMetadata, variableElement: VariableElement): Optional<KmProperty> {
        if (kcm is KotlinClassMetadata.Class) {
            val kmc = kcm.kmClass
            for (property in kmc.properties) {
                if (property.name == variableElement.simpleName.toString()) {
                    return Optional.of(property)
                }
            }
        }
        return Optional.empty()
    }

    private fun checkNullable(kcm: KotlinClassMetadata, variableElement: VariableElement): Boolean {
        return getKProperty(kcm, variableElement).map { it.returnType.isNullable }.orElse(false)
    }

    @OptIn(DelicateKotlinPoetApi::class)
    private fun makeCallStr(variables: List<VariableElement>, isReadDto: Boolean): String {
        return "\n\t" + variables.joinToString(",\n\t") { ve ->
            val isRef = isManyToOne(ve)
            val isEmb = isReadDto && isEmbed(ve)

            if (isRef != null) {
                val className = ve.asType().asTypeName() as ClassName
                val type = className.simpleName
                val nullable = isOptional(ve)

                if (isEmb) {
                    val emb = getEmbed(ve)
                    if (emb.name.isEmpty()) {
                        "${ve.simpleName} = this.${ve.simpleName}"
                    } else {
                        if (nullable)
                            "${ve.simpleName} = this.${ve.simpleName}?.to${emb.name}()"
                        else
                            """${ve.simpleName} = this.${ve.simpleName}?.to${emb.name}() ?: throw BadRequestResponse("${ve.simpleName} is required")"""
                    }
                } else {
                    if (nullable) {
                        "${ve.simpleName} = this.${ve.simpleName}?.toId()"
                    } else {
                        """${ve.simpleName} = this.${ve.simpleName}?.toId()  ?: throw BadRequestResponse("${ve.simpleName} is required")"""
                    }
                }
            } else {
                "${ve.simpleName} = this.${ve.simpleName}"
            }
        } + "\n"
    }

    private fun TypeName.javaToKotlinType(): TypeName = if (this is ParameterizedTypeName) {
        (rawType.javaToKotlinType() as ClassName).parameterizedBy(
            *typeArguments.map { it.javaToKotlinType() }.toTypedArray()
        )
    } else {
        val className = JavaToKotlinClassMap.INSTANCE.mapJavaToKotlin(FqName(toString()))?.asSingleFqName()?.asString()
        if (className == null) this
        else ClassName.bestGuess(className)
    }

}