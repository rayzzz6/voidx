package com.voidx.accounts

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class AuthException(message: String) : IOException(message)

data class DeviceCode(
    val userCode: String,
    val deviceCode: String,
    val verificationUri: String,
    val intervalSec: Int,
    val expiresInSec: Int
)

/**
 * Microsoft device-code login -> Xbox Live -> XSTS -> Minecraft services.
 * Needs an Azure app (client) ID with the "consumers" audience and public-client flows enabled.
 */
class MicrosoftAuth(private val client: OkHttpClient, private val clientId: String) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json".toMediaType()
    private val msBase = "https://login.microsoftonline.com/consumers/oauth2/v2.0"
    private val scope = "XboxLive.signin offline_access"

    suspend fun requestDeviceCode(): DeviceCode {
        require(clientId.isNotBlank()) { "MS_CLIENT_ID is not set (see README)" }
        val body = FormBody.Builder().add("client_id", clientId).add("scope", scope).build()
        val o = postForm("$msBase/devicecode", body).second
        return DeviceCode(
            userCode = o.str("user_code"),
            deviceCode = o.str("device_code"),
            verificationUri = o.str("verification_uri"),
            intervalSec = o["interval"]?.jsonPrimitive?.int ?: 5,
            expiresInSec = o["expires_in"]?.jsonPrimitive?.int ?: 900
        )
    }

    /** Polls until the user finishes signing in, then returns a ready Minecraft account. */
    suspend fun awaitLogin(code: DeviceCode): Account {
        var interval = code.intervalSec
        val deadline = System.currentTimeMillis() + code.expiresInSec * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            val body = FormBody.Builder()
                .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                .add("client_id", clientId)
                .add("device_code", code.deviceCode)
                .build()
            val (ok, o) = postForm("$msBase/token", body, allowError = true)
            if (ok) return finishLogin(o.str("access_token"), o.str("refresh_token"))
            when (o["error"]?.jsonPrimitive?.content) {
                "authorization_pending" -> Unit
                "slow_down" -> interval += 5
                "authorization_declined" -> throw AuthException("Sign-in was declined")
                "expired_token" -> throw AuthException("The code expired, please try again")
                else -> throw AuthException(o["error_description"]?.jsonPrimitive?.content ?: "Sign-in failed")
            }
        }
        throw AuthException("The code expired, please try again")
    }

    suspend fun refresh(account: Account): Account {
        val refresh = account.msRefreshToken ?: throw AuthException("No refresh token, sign in again")
        val body = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("client_id", clientId)
            .add("refresh_token", refresh)
            .add("scope", scope)
            .build()
        val o = postForm("$msBase/token", body).second
        return finishLogin(o.str("access_token"), o["refresh_token"]?.jsonPrimitive?.content ?: refresh)
    }

    private suspend fun finishLogin(msAccess: String, msRefresh: String): Account {
        val xbl = postJson(
            "https://user.auth.xboxlive.com/user/authenticate",
            buildJsonObject {
                put("Properties", buildJsonObject {
                    put("AuthMethod", "RPS"); put("SiteName", "user.auth.xboxlive.com"); put("RpsTicket", "d=$msAccess")
                })
                put("RelyingParty", "http://auth.xboxlive.com"); put("TokenType", "JWT")
            }
        )
        val xblToken = xbl.str("Token")
        val uhs = xbl["DisplayClaims"]!!.jsonObject["xui"]!!.jsonArray[0].jsonObject.str("uhs")

        val xsts = postJson(
            "https://xsts.auth.xboxlive.com/xsts/authorize",
            buildJsonObject {
                put("Properties", buildJsonObject {
                    put("SandboxId", "RETAIL")
                    put("UserTokens", buildJsonArray { add(JsonPrimitive(xblToken)) })
                })
                put("RelyingParty", "rp://api.minecraftservices.com/"); put("TokenType", "JWT")
            },
            xstsErrors = true
        )

        val mc = postJson(
            "https://api.minecraftservices.com/authentication/login_with_xbox",
            buildJsonObject { put("identityToken", "XBL3.0 x=$uhs;${xsts.str("Token")}") }
        )
        val mcToken = mc.str("access_token")
        val expiresIn = mc["expires_in"]?.jsonPrimitive?.long ?: 86400L

        val profile = get("https://api.minecraftservices.com/minecraft/profile", mcToken)
            ?: throw AuthException("This Microsoft account does not own Minecraft: Java Edition")
        val id = profile.str("id")
        val uuid = "${id.substring(0, 8)}-${id.substring(8, 12)}-${id.substring(12, 16)}-${id.substring(16, 20)}-${id.substring(20)}"
        return Account(
            uuid = uuid,
            username = profile.str("name"),
            type = AccountType.MICROSOFT,
            msRefreshToken = msRefresh,
            mcAccessToken = mcToken,
            mcExpiresAtMillis = System.currentTimeMillis() + expiresIn * 1000L
        )
    }

    // ---- HTTP helpers

    private suspend fun postForm(url: String, body: FormBody, allowError: Boolean = false): Pair<Boolean, JsonObject> =
        withContext(Dispatchers.IO) {
            client.newCall(Request.Builder().url(url).post(body).build()).execute().use { r ->
                val o = parse(r.body?.string())
                if (!r.isSuccessful && !allowError) {
                    throw AuthException(o["error_description"]?.jsonPrimitive?.content ?: "HTTP ${r.code}")
                }
                r.isSuccessful to o
            }
        }

    private suspend fun postJson(url: String, payload: JsonObject, xstsErrors: Boolean = false): JsonObject =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(url)
                .header("Accept", "application/json")
                .post(payload.toString().toRequestBody(jsonType)).build()
            client.newCall(req).execute().use { r ->
                val o = parse(r.body?.string())
                if (!r.isSuccessful) {
                    if (xstsErrors) throw AuthException(xstsMessage(o["XErr"]?.jsonPrimitive?.long))
                    throw AuthException("HTTP ${r.code} from $url")
                }
                o
            }
        }

    private suspend fun get(url: String, bearer: String): JsonObject? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("Authorization", "Bearer $bearer").build()
        client.newCall(req).execute().use { r ->
            if (r.code == 404) return@use null
            if (!r.isSuccessful) throw AuthException("HTTP ${r.code} from $url")
            parse(r.body?.string())
        }
    }

    private fun parse(text: String?): JsonObject =
        runCatching { json.parseToJsonElement(text.orEmpty()).jsonObject }.getOrDefault(JsonObject(emptyMap()))

    private fun JsonObject.str(key: String): String =
        this[key]?.jsonPrimitive?.content ?: throw AuthException("Unexpected response: missing '$key'")

    private fun xstsMessage(code: Long?): String = when (code) {
        2148916233L -> "This Microsoft account has no Xbox profile. Create one at xbox.com first."
        2148916235L -> "Xbox Live is not available in your country or region."
        2148916238L -> "This is a child account. Add it to a Microsoft family to play."
        else -> "Xbox sign-in failed (code ${code ?: "unknown"})"
    }
}
