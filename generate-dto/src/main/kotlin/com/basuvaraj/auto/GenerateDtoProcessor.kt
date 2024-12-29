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
import javax.lang.model.util.Elements
import kotlin.metadata.isNullable
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.reflect.jvm.internal.impl.builtins.jvm.JavaToKotlinClassMap
import kotlin.reflect.jvm.internal.impl.name.FqName

@SupportedAnnotationTypes(
    "com.basuvaraj.auto.Dto", "com.basuvaraj.auto.SkipDto"
)
@SupportedSourceVersion(SourceVersion.RELEASE_21)
@AutoService(Processor::class)
class GenerateDtoProcessor : AbstractProcessor() {

    private fun getPkgName(elementUtils: Elements, typeElement: Element): String {
        val pkg = elementUtils.getPackageOf(typeElement)

        return pkg.qualifiedName.toString()
    }

    @OptIn(DelicateKotlinPoetApi::class)
    override fun process(set: Set<TypeElement?>, roundEnvironment: RoundEnvironment): Boolean {
        val annotatedHandlers: Set<Element> = roundEnvironment.getElementsAnnotatedWith(
            Dto::class.java
        )

        fun collectVariables(element: Element): List<Element> {
            val sc = (element as TypeElement).superclass
            if (sc.kind == TypeKind.DECLARED && sc.asTypeName().toString() != "io.ebean.Model") {
                val scte = (sc as DeclaredType).asElement() as TypeElement
                return element.enclosedElements + collectVariables(scte)
            } else {
                return element.enclosedElements
            }
        }
        annotatedHandlers.forEach { targetEntity ->
            // ((TypeElement) ((DeclaredType) superclass).asElement()

            val variables = collectVariables(targetEntity)
                .filterIsInstance<VariableElement>()
                .filter { it.getAnnotation(SkipDto::class.java) == null }

            val simpleName = targetEntity.simpleName
            val simpleCallName =
                simpleName.toString().mapIndexed { index, s -> if (index == 0) "$s".lowercase() else "$s" }
                    .joinToString("")

            val fileName = "${simpleName}Dto"
            println("for $simpleName => ${variables.joinToString(", ") { it.simpleName.toString() }}")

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
                                                .copy(nullable = checkNullable(variableElement))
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
                                            .copy(nullable = checkNullable(variableElement))
                                    )
                                        .initializer(varName)
                                        .build()
                                )

                            }

                        }
                        .build()
                )
                .addFunction(
                    FunSpec.builder("toDto")
                        .receiver(targetEntity.asType().asTypeName())
                        .returns(TypeVariableName(fileName))
                        .addStatement("return $fileName(${makeCallStr(variables)})")
                        .build()
                )
                .addFunction(
                    FunSpec.builder("fromDto")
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


        return true
    }

    @OptIn(DelicateKotlinPoetApi::class)
    private fun checkNullable(variableElement: VariableElement): Boolean {
        val md = variableElement.enclosingElement.getAnnotation(Metadata::class.java)
        val kcm = KotlinClassMetadata.readLenient(md)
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