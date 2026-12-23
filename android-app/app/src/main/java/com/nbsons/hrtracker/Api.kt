package com.nbsons.hrtracker

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Api {
    fun normalizeServer(server: String): String {
        var s = server.trim()
        if (s.isEmpty()) return s
        if (!s.startsWith("http://") && !s.startsWith("https://")) s = "https://$s"
        while (s.endsWith("/")) s = s.dropLast(1)
        return s
    }

    private fun encode(params: Map<String, String>): String =
        params.entries.joinToString("&") {
            URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
        }

    /** POST form-encoded. Returns the parsed JSON with an extra "_code" int for the HTTP status. */
    fun post(server: String, path: String, params: Map<String, String>, token: String? = null): JSONObject {
        val url = URL(normalizeServer(server) + path)
        val c = url.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 20000
            c.readTimeout = 20000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            if (token != null && token.isNotEmpty()) c.setRequestProperty("Authorization", "Bearer $token")
            c.outputStream.use { it.write(encode(params).toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
            val j = try {
                JSONObject(body)
            } catch (e: Exception) {
                JSONObject()
            }
            j.put("_code", code)
            return j
        } finally {
            c.disconnect()
        }
    }
}
