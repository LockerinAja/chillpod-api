package com.chillpod.api.common

import jakarta.persistence.AttributeConverter

@Suppress("ConverterNotAnnotatedInspection")
abstract class LowercaseEnumConverter<E : Enum<E>>(private val type: Class<E>) : AttributeConverter<E, String> {
    override fun convertToDatabaseColumn(attribute: E): String = attribute.name.lowercase()
    override fun convertToEntityAttribute(dbData: String): E = java.lang.Enum.valueOf(type, dbData.uppercase())
}