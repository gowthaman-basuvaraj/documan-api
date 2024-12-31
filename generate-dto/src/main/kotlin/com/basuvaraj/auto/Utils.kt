package com.basuvaraj.auto

import javax.lang.model.element.Element
import javax.lang.model.util.Elements

fun getPkgName(elementUtils: Elements, typeElement: Element): String {
    val pkg = elementUtils.getPackageOf(typeElement)

    return pkg.qualifiedName.toString()
}