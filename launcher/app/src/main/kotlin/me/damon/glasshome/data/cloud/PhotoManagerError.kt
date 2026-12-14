package me.damon.glasshome.data.cloud

class PhotoManagerError(
    override val message: String,
    val status: Int = 400
) : Exception(message)
