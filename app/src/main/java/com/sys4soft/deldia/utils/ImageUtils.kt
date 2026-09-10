package com.sys4soft.deldia.utils

private val THUMBNAIL_EXTENSION_REGEX = Regex("\\.(png|jpg|jpeg)(\\?|$)", RegexOption.IGNORE_CASE)

// La miniatura conserva la extension original (png/jpg/jpeg); antes se asumia ".png" y las .jpg/.jpeg cargaban la imagen completa
fun String.toThumbnailUrl(size: Int = 100): String {
    return THUMBNAIL_EXTENSION_REGEX.replace(this) { match ->
        "_thumb_${size}.${match.groupValues[1]}${match.groupValues[2]}"
    }
}
