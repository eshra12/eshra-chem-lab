package com.eshra.chemlab

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object SupabaseApi {
    private fun request(path: String, method: String = "GET", body: JSONObject? = null, token: String? = null, prefer: String? = null): String {
        val conn = (URL(BuildConfig.SUPABASE_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20000
            readTimeout = 20000
            setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${token ?: BuildConfig.SUPABASE_KEY}")
            if (prefer != null) setRequestProperty("Prefer", prefer)
            if (body != null) { doOutput = true; outputStream.use { it.write(body.toString().toByteArray()) } }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val result = stream?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) {
            val msg = try { JSONObject(result).optString("message").ifBlank { JSONObject(result).optString("msg") }.ifBlank { JSONObject(result).optString("error_description") } } catch (_: Exception) { result }
            throw IllegalStateException(msg.ifBlank { "تعذر تنفيذ الطلب (HTTP $code)" })
        }
        return result
    }

    data class Session(val accessToken: String, val userId: String, val email: String)
    fun signUp(email: String, password: String, name: String): Session {
        val body = JSONObject().put("email", email).put("password", password).put("data", JSONObject().put("full_name", name))
        val obj = JSONObject(request("/auth/v1/signup", "POST", body))
        val user = obj.optJSONObject("user") ?: obj
        val token = obj.optString("access_token")
        if (token.isBlank()) throw IllegalStateException("تم إنشاء الحساب. أكّد بريدك الإلكتروني ثم سجّل الدخول.")
        return Session(token, user.optString("id"), email)
    }
    fun signIn(email: String, password: String): Session {
        val obj = JSONObject(request("/auth/v1/token?grant_type=password", "POST", JSONObject().put("email", email).put("password", password)))
        val user = obj.getJSONObject("user")
        return Session(obj.getString("access_token"), user.getString("id"), email)
    }
    fun profile(token: String): JSONObject {
        val arr = JSONArray(request("/rest/v1/profiles?select=full_name,role", "GET", token = token))
        return if (arr.length() > 0) arr.getJSONObject(0) else JSONObject()
    }
    fun experiments(token: String): JSONArray = JSONArray(request("/rest/v1/experiments?select=id,title,description,equation,level,is_premium,category&is_active=eq.true&order=sort_order.asc", token = token))
    fun plans(token: String): JSONArray = JSONArray(request("/rest/v1/subscription_plans?select=id,name,price_egp,duration_days,description,features,is_active&is_active=eq.true&order=price_egp.asc", token = token))
    fun runExperiment(token: String, id: String): JSONObject = JSONObject(request("/rest/v1/rpc/run_experiment", "POST", JSONObject().put("p_experiment_id", id), token))
    fun history(token: String): JSONArray = JSONArray(request("/rest/v1/experiment_history?select=id,created_at,result_summary,experiments(title)&order=created_at.desc&limit=30", token = token))
    fun teacherGroups(token: String, userId: String): JSONArray = JSONArray(request("/rest/v1/teacher_groups?select=id,name,join_code,created_at&teacher_id=eq.$userId&order=created_at.desc", token = token))
    fun createTeacherGroup(token: String, userId: String, name: String): String = request("/rest/v1/teacher_groups", "POST", JSONObject().put("teacher_id", userId).put("name", name), token, "return=representation")
    fun joinTeacherGroup(token: String, code: String): String = request("/rest/v1/rpc/join_teacher_group", "POST", JSONObject().put("p_code", code), token)
}
