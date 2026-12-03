package com.eshra.chemlab

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AuthResult(val token: String, val userId: String, val email: String)

object SupabaseApi {
    private fun request(path: String, method: String, body: JSONObject? = null, token: String? = null): String {
        val url = URL(BuildConfig.SUPABASE_URL + path)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                doOutput = true
                setRequestProperty("Prefer", "return=representation")
                outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val result = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) {
            val message = try { JSONObject(result).optString("msg").ifBlank { JSONObject(result).optString("message") } } catch (_: Exception) { result }
            throw IllegalStateException(message.ifBlank { "HTTP $code" })
        }
        return result
    }

    fun signUp(email: String, password: String, fullName: String): AuthResult {
        val body = JSONObject().put("email", email).put("password", password)
            .put("data", JSONObject().put("full_name", fullName))
        val obj = JSONObject(request("/auth/v1/signup", "POST", body))
        val user = obj.optJSONObject("user") ?: obj
        val token = obj.optString("access_token")
        if (token.isBlank()) throw IllegalStateException("تم إنشاء الحساب. راجع بريدك لتأكيده ثم سجل الدخول.")
        return AuthResult(token, user.optString("id"), email)
    }

    fun signIn(email: String, password: String): AuthResult {
        val body = JSONObject().put("email", email).put("password", password)
        val obj = JSONObject(request("/auth/v1/token?grant_type=password", "POST", body))
        val user = obj.getJSONObject("user")
        return AuthResult(obj.getString("access_token"), user.getString("id"), email)
    }

    fun runExperiment(token: String, experimentId: String): String {
        return request(
            "/rest/v1/rpc/run_experiment", "POST",
            JSONObject().put("p_experiment_id", experimentId), token
        )
    }
}
