package com.basuvaraj.auto

annotation class ExtraDto(val name: String, val fields: Array<String> = [])

@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.CLASS)
annotation class Dto(val extraDto: Array<ExtraDto> = [])