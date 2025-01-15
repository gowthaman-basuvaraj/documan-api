package com.basuvaraj.auto

annotation class Path(val path: String, val name: String = "", val dto: String = "",
                      val getAllQuery: String = "",
    val saveQuery: String = "")

@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.CLASS)
annotation class Api(vararg val paths: Path)