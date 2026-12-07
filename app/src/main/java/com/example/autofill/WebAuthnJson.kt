package com.example.autofill

import org.json.JSONObject

/** Datos mínimos de una petición WebAuthn de creación de passkey. */
data class CreatePasskeyRequestData(
    val rpId: String,
    val rpName: String,
    val userIdB64: String,
    val userName: String,
    val userDisplayName: String,
    val challengeB64: String
)

/** Datos mínimos de una petición WebAuthn de uso de passkey. */
data class GetPasskeyRequestData(
    val rpId: String,
    val challengeB64: String,
    val allowCredentialIds: List<String>
)

/** Parseo y construcción de los JSON WebAuthn (org.json, sin dependencias nuevas). */
object WebAuthnJson {

    fun parseCreateRequest(requestJson: String): CreatePasskeyRequestData? = runCatching {
        val root = JSONObject(requestJson)
        val rp = root.getJSONObject("rp")
        val user = root.getJSONObject("user")
        CreatePasskeyRequestData(
            rpId = rp.getString("id"),
            rpName = rp.optString("name", rp.getString("id")),
            userIdB64 = user.getString("id"),
            userName = user.optString("name", ""),
            userDisplayName = user.optString("displayName", user.optString("name", "")),
            challengeB64 = root.getString("challenge")
        )
    }.getOrNull()

    fun parseGetRequest(requestJson: String): GetPasskeyRequestData? = runCatching {
        val root = JSONObject(requestJson)
        val allow = mutableListOf<String>()
        val arr = root.optJSONArray("allowCredentials")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                if (entry.optString("type", "public-key") == "public-key") {
                    allow += entry.getString("id")
                }
            }
        }
        GetPasskeyRequestData(
            rpId = root.getString("rpId"),
            challengeB64 = root.getString("challenge"),
            allowCredentialIds = allow
        )
    }.getOrNull()

    fun buildCreateResponseJson(
        credentialIdB64: String,
        clientDataJsonB64: String,
        attestationObjectB64: String
    ): String = JSONObject().apply {
        put("id", credentialIdB64)
        put("rawId", credentialIdB64)
        put("type", "public-key")
        put("response", JSONObject().apply {
            put("clientDataJSON", clientDataJsonB64)
            put("attestationObject", attestationObjectB64)
            put("transports", org.json.JSONArray().put("internal"))
        })
    }.toString()

    fun buildGetResponseJson(
        credentialIdB64: String,
        clientDataJsonB64: String,
        authenticatorDataB64: String,
        signatureB64: String,
        userHandleB64: String?
    ): String = JSONObject().apply {
        put("id", credentialIdB64)
        put("rawId", credentialIdB64)
        put("type", "public-key")
        put("response", JSONObject().apply {
            put("clientDataJSON", clientDataJsonB64)
            put("authenticatorData", authenticatorDataB64)
            put("signature", signatureB64)
            if (!userHandleB64.isNullOrBlank()) put("userHandle", userHandleB64)
        })
    }.toString()
}
