package com.basuvaraj.auto

import com.google.auto.service.AutoService
import com.squareup.kotlinpoet.*
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import java.io.File
import javax.annotation.processing.*
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import kotlin.metadata.isNullable
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.reflect.jvm.internal.impl.builtins.jvm.JavaToKotlinClassMap
import kotlin.reflect.jvm.internal.impl.name.FqName

@SupportedAnnotationTypes(
    "com.basuvaraj.auto.Dto", "com.basuvaraj.auto.SkipDto"
)
@SupportedSourceVersion(SourceVersion.RELEASE_21)
@AutoService(Processor::class)
class DtoProcessor : AbstractProcessor() {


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
            val simpleName = targetEntity.simpleName

            val dto = targetEntity.getAnnotation(Dto::class.java)!!
            val toGenerate = if (dto.extraDto.isEmpty()) {
                val fileName = "${simpleName}Dto"

                arrayOf(ExtraDto(fileName))
            } else {
                val fileName = "${simpleName}Dto"
                arrayOf(ExtraDto(fileName)) + dto.extraDto
            }
            val allVariables = collectVariables(targetEntity)
                .filterIsInstance<VariableElement>()
            for (extraDto in toGenerate) {
                val variables = allVariables
                    .filter { it.getAnnotation(SkipDto::class.java) == null || extraDto.fields.contains(it.simpleName.toString()) }
                val fileName = extraDto.name

                println("for $fileName => ${variables.joinToString(", ") { it.simpleName.toString() }}")

                val pkg = getPkgName(processingEnv.elementUtils, targetEntity)

                val javaFile = FileSpec
                    .builder("${pkg}.dto", fileName)
                    .addType(
                        TypeSpec.classBuilder(fileName)
                            .primaryConstructor(
                                FunSpec.constructorBuilder()
                                    .apply {
                                        variables.forEach { variableElement ->
                                            val varName = variableElement.simpleName.toString()
                                            val varType = variableElement.asType()
                                            addParameter(
                                                varName,
                                                varType.asTypeName().javaToKotlinType()
                                                    .copy(nullable = checkNullable(kcm, variableElement))
                                            )
                                        }
                                    }
                                    .build()
                            ).apply {
                                variables.forEach { variableElement ->
                                    val varName = variableElement.simpleName.toString()
                                    val varType = variableElement.asType().asTypeName()
                                    addProperty(
                                        PropertySpec.builder(
                                            varName, varType.javaToKotlinType()
                                                .copy(nullable = checkNullable(kcm, variableElement))
                                        )
                                            .initializer(varName)
                                            .build()
                                    )

                                }

                            }
                            .build()
                    )
                    .addFunction(
                        FunSpec.builder("to$fileName")
                            .receiver(targetEntity.asType().asTypeName())
                            .returns(TypeVariableName(fileName))
                            .addStatement("return $fileName(${makeCallStr(variables)})")
                            .build()
                    )
                    .addFunction(
                        FunSpec.builder("from$fileName")
                            .receiver(targetEntity.asType().asTypeName())
                            .addParameter("dto", TypeVariableName(fileName))
                            .returns(targetEntity.asType().asTypeName())
                            .apply {
                                variables.forEach { variableElement ->
                                    addStatement("this.${variableElement.simpleName} = dto.${variableElement.simpleName}")
                                }
                            }
                            .addStatement("return this")
                            .build()
                    )
                    .build()


                val options = processingEnv.options
                val generatedPath = options["kapt.kotlin.generated"]!!
                javaFile.writeTo(File(generatedPath))
            }


        }


        return true
    }

    @OptIn(DelicateKotlinPoetApi::class)
    private fun checkNullable(kcm: KotlinClassMetadata, variableElement: VariableElement): Boolean {
        if (kcm is KotlinClassMetadata.Class) {
            val kmc = kcm.kmClass
            for (property in kmc.properties) {
                if (property.name == variableElement.simpleName.toString()) {
                    return property.returnType.isNullable
                }
            }
        }
        return variableElement.asType().asTypeName().toString().startsWith("com.basuvaraj")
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