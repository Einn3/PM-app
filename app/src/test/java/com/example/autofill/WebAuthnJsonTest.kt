package com.example.autofill

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric: WebAuthnJson usa org.json (framework Android).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WebAuthnJsonTest {

    private val createJson = """
        {
          "rp": {"id": "github.com", "name": "GitHub"},
          "user": {"id": "dXNlcjE", "name": "ana", "displayName": "Ana"},
          "challenge": "Y2hhbGxlbmdl",
          "pubKeyCredParams": [{"type": "public-key", "alg": -7}]
        }
    """.trimIndent()

    private val getJson = """
        {
          "rpId": "github.com",
          "challenge": "b3RoZXItY2hhbGxlbmdl",
          "allowCredentials": [
            {"type": "public-key", "id": "Y3JlZC0x"},
            {"type": "public-key", "id": "Y3JlZC0y"}
          ]
        }
    """.trimIndent()

    @Test
    fun parseCreateRequest() {
        val data = WebAuthnJson.parseCreateRequest(createJson)
        assertNotNull(data)
        assertEquals("github.com", data!!.rpId)
        assertEquals("GitHub", data.rpName)
        assertEquals("dXNlcjE", data.userIdB64)
        assertEquals("ana", data.userName)
        assertEquals("Ana", data.userDisplayName)
        assertEquals("Y2hhbGxlbmdl", data.challengeB64)
    }

    @Test
    fun parseCreateRequestInvalidReturnsNull() {
        assertNull(WebAuthnJson.parseCreateRequest("{}"))
        assertNull(WebAuthnJson.parseCreateRequest("no-json"))
    }

    @Test
    fun parseGetRequest() {
        val data = WebAuthnJson.parseGetRequest(getJson)
        assertNotNull(data)
        assertEquals("github.com", data!!.rpId)
        assertEquals("b3RoZXItY2hhbGxlbmdl", data.challengeB64)
        assertEquals(listOf("Y3JlZC0x", "Y3JlZC0y"), data.allowCredentialIds)
    }

    @Test
    fun buildCreateResponseJson() {
        val json = WebAuthnJson.buildCreateResponseJson("Y3JlZC0x", "Y2xpZW50", "YXR0ZXN0")
        val parsed = JSONObject(json)
        assertEquals("Y3JlZC0x", parsed.getString("id"))
        assertEquals("Y3JlZC0x", parsed.getString("rawId"))
        assertEquals("public-key", parsed.getString("type"))
        val response = parsed.getJSONObject("response")
        assertEquals("Y2xpZW50", response.getString("clientDataJSON"))
        assertEquals("YXR0ZXN0", response.getString("attestationObject"))
        assertEquals("internal", response.getJSONArray("transports").getString(0))
    }

    @Test
    fun buildGetResponseJson() {
        val json = WebAuthnJson.buildGetResponseJson("Y3JlZC0x", "Y2xpZW50", "YXV0aA", "c2ln", "dXNlcjE")
        val parsed = JSONObject(json)
        assertEquals("Y3JlZC0x", parsed.getString("id"))
        val response = parsed.getJSONObject("response")
        assertEquals("YXV0aA", response.getString("authenticatorData"))
        assertEquals("c2ln", response.getString("signature"))
        assertEquals("dXNlcjE", response.getString("userHandle"))
    }
}
