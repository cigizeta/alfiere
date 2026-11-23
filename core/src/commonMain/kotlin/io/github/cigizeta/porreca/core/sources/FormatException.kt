package io.github.cigizeta.porreca.core.sources

/** A feed no longer has the shape porreca expects: its source shows "format changed?". */
class FormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
