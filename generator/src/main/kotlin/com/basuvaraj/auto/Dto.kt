package com.basuvaraj.auto

annotation class ExtraDto(val name: String, val fields: Array<String> = [], val readonly: Boolean = false)

@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.CLASS)
annotation class Dto(val extraDto: Array<ExtraDto> = [], val makeDefault: Boolean = true)

@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.FIELD)
annotation class SkipDto

@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.FIELD)
annotation class ReadonlyDto

@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.FIELD)
annotation class EmbedDto(val name : String = "")