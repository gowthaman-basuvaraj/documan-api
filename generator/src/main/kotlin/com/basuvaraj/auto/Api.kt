package com.basuvaraj.auto

import com.basuvaraj.config.auto.DbOp

annotation class QueryFilter(val col: String, val op: DbOp, val value: String)
annotation class QueryFilters(vararg val filters: QueryFilter)
annotation class Path(
    val path: String,
    val name: String = "",
    val dto: String = "",
    val readDto: String = "",
    val getAllQuery: QueryFilters = QueryFilters(),
    val saveQuery: String = "",
    val addComment: Boolean = false,
    val manageTags: Boolean = false,
)

@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.CLASS)
annotation class Api(vararg val paths: Path)