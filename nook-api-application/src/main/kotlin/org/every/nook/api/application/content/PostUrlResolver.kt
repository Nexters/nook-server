package org.every.nook.api.application.content

fun interface PostUrlResolver {
    fun resolve(url: String): String
}
