package io.github.cigizeta.alfiere.core.sources

/** A feed no longer has the shape alfiere expects: its source shows "format changed?". */
class FormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
