package com.basuvaraj.auto

import com.google.auto.service.AutoService
import com.squareup.kotlinpoet.*
import java.io.File
import javax.annotation.processing.*
import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.util.Elements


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
        annotatedHandlers.forEach { element ->
            // ((TypeElement) ((DeclaredType) superclass).asElement()


            val variables = collectVariables(element)
                .filterIsInstance<VariableElement>()
                .filter { it.getAnnotation(SkipDto::class.java) == null }

            val simpleName = element.simpleName
            val fileName = "${simpleName}Dto"
            println("for $simpleName => ${variables.joinToString(", ") { it.simpleName.toString() }}")

            val pkg = getPkgName(processingEnv.elementUtils, element)
            val javaFile = FileSpec.builder("${pkg}.dto", fileName)
                .addType(
                    TypeSpec.classBuilder(fileName)
                        .primaryConstructor(
                            FunSpec.constructorBuilder()
                                .apply {
                                    variables.forEach { variableElement ->
                                        val varName = variableElement.simpleName.toString()
                                        val varType = variableElement.asType().asTypeName()
                                        addParameter(varName, varType)
                                    }
                                }
                                .build()
                        ).apply {
                            variables.forEach { variableElement ->
                                val varName = variableElement.simpleName.toString()
                                val varType = variableElement.asType().asTypeName()
                                addProperty(
                                    PropertySpec.builder(varName, varType)
                                        .initializer(varName)
                                        .build()
                                )
                            }

                        }
                        .build()
                )
                .build()


            val options = processingEnv.options
            val generatedPath = options["kapt.kotlin.generated"]!!
            javaFile.writeTo(File(generatedPath))

        }


        return true
    }


}