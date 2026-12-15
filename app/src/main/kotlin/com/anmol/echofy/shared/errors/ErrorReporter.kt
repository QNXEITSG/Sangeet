package com.anmol.echofy.shared.errors

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

interface ErrorSink {
    fun write(line: String)
}

/**
 * Local rotating-file sink for [ErrorReporter].
 * Never logs bearer tokens, cookies, or signed stream URLs.
 */
class RotatingFileErrorSink(
    private val logDir: File,
    private val maxFileBytes: Long = 512L * 1024L,
    private val maxFiles: Int = 3,
) : ErrorSink {
    private val lock = Any()
    private val currentFile: File
        get() = File(logDir, "sangeet-errors-0.log")

    override fun write(line: String) {
        synchronized(lock) {
            runCatching {
                if (!logDir.exists()) logDir.mkdirs()
                val file = currentFile
                if (file.exists() && file.length() >= maxFileBytes) {
                    rotate()
                }
                file.appendText(line + "\n")
            }
        }
    }

    private fun rotate() {
        for (idx in (maxFiles - 1) downTo 1) {
            val src = File(logDir, "sangeet-errors-${idx - 1}.log")
            val dst = File(logDir, "sangeet-errors-$idx.log")
            if (src.exists()) {
                if (dst.exists()) dst.delete()
                src.renameTo(dst)
            }
        }
    }
}

/**
 * Central error capture & redaction service.
 *
 * // TODO(integrate): Replace 74 silent catch blocks (see docs/refactor/00-audit.md) with ErrorReporter.capture(...).
 */
class ErrorReporter(
    private val sinks: List<ErrorSink> = emptyList(),
) {
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US)

    fun capture(
        err: Throwable,
        context: Map<String, String> = emptyMap(),
    ) {
        val kind = (err as? AppError)?.kind ?: AppErrorKind.UNEXPECTED
        val safeMessage = redactSecrets(err.message.orEmpty())
        val safeContext = context.mapValues { (_, v) -> redactSecrets(v) }
        val timestamp = synchronized(dateFormat) { dateFormat.format(Date()) }
        val entry = "[$timestamp] [$kind] $safeMessage ctx=$safeContext"

        sinks.forEach { sink ->
            runCatching { sink.write(entry) }
        }
        // TODO(integrate): Forward non-sensitive summary to Timber / optional remote sink.
    }

    companion object {
        private val TOKEN_REGEX = Regex("""(Bearer\s+[A-Za-z0-9\-._~+/]+=*|token=[^&\s]+|sig=[^&\s]+|signature=[^&\s]+)""", RegexOption.IGNORE_CASE)
        private val SIGNED_URL_REGEX = Regex("""https?://[^\s]*?(googlevideo\.com|expire=|signature=|sig=)[^\s]*""", RegexOption.IGNORE_CASE)

        fun redactSecrets(input: String): String {
            if (input.isBlank()) return input
            return input
                .replace(SIGNED_URL_REGEX, "[REDACTED_SIGNED_URL]")
                .replace(TOKEN_REGEX, "[REDACTED_SECRET]")
        }
    }
}
