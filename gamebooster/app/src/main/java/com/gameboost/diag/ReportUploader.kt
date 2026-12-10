package com.gameboost.diag

import android.net.Uri
import com.gameboost.BuildConfig
import java.net.HttpURLConnection
import java.net.URL

/**
 * Uploads a report to a Google Apps Script web app that stores it in a Drive
 * folder. Google Drive links themselves are read-only, so the script is the
 * bridge that runs as the folder owner. The app never stores Google credentials.
 *
 * The script is in tools/drive-upload.gs. It accepts the report body as text and
 * the file name in the "name" query parameter, and replies with {"ok":true}.
 */
object ReportUploader {

    data class Result(val ok: Boolean, val message: String)

    fun upload(webAppUrl: String, fileName: String, content: String): Result {
        val target = runCatching {
            Uri.parse(webAppUrl.trim())
                .buildUpon()
                .appendQueryParameter("name", fileName)
                .build()
                .toString()
        }.getOrNull() ?: return Result(false, "The upload URL is not valid.")

        if (!target.startsWith("https://")) {
            return Result(false, "The upload URL must start with https://.")
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(target).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                setRequestProperty("User-Agent", "DominantBooster/${BuildConfig.VERSION_NAME}")
            }
            connection.outputStream.use { it.write(content.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val body = runCatching {
                (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
            }.getOrDefault("")
            val compact = body.filterNot { it.isWhitespace() }

            if (code in 200..299 && compact.contains("\"ok\":true")) {
                Result(true, "Report uploaded to the Drive folder.")
            } else {
                val detail = body.take(220).ifBlank { "no response body" }
                Result(false, "Upload failed (HTTP $code): $detail")
            }
        } catch (t: Throwable) {
            Result(false, "Upload failed: ${t.message ?: t.javaClass.simpleName}")
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

}
