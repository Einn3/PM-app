package com.example.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming
import retrofit2.http.Url

interface NodeWardenApi {

    @POST("identity/accounts/prelogin")
    suspend fun prelogin(@Body request: PreloginRequest): Response<PreloginResponse>

    @FormUrlEncoded
    @POST("identity/connect/token")
    suspend fun login(
        @FieldMap fields: Map<String, String>,
        @Header("Auth-Email") authEmailBase64: String? = null
    ): Response<TokenResponse>

    @GET("api/sync")
    suspend fun sync(
        @Header("Authorization") bearerToken: String
    ): Response<SyncResponse>

    @POST("api/ciphers")
    suspend fun createCipher(
        @Header("Authorization") bearerToken: String,
        @Body request: CipherCreateRequest
    ): Response<CipherDto>

    @PUT("api/ciphers/{id}")
    suspend fun updateCipher(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: String,
        @Body request: CipherCreateRequest
    ): Response<CipherDto>

    @PUT("api/ciphers/{id}/delete")
    suspend fun softDeleteCipher(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: String
    ): Response<Unit>

    @DELETE("api/ciphers/{id}")
    suspend fun hardDeleteCipher(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: String
    ): Response<Unit>

    @PUT("api/ciphers/{id}/restore")
    suspend fun restoreCipher(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: String
    ): Response<CipherDto>

    @Multipart
    @POST("api/ciphers/{id}/attachment")
    suspend fun uploadAttachment(
        @Header("Authorization") bearerToken: String,
        @Path("id") cipherId: String,
        @Part("key") key: RequestBody,
        @Part data: MultipartBody.Part
    ): Response<CipherDto>

    @GET("api/ciphers/{cipherId}/attachment/{attachmentId}")
    suspend fun getAttachment(
        @Header("Authorization") bearerToken: String,
        @Path("cipherId") cipherId: String,
        @Path("attachmentId") attachmentId: String
    ): Response<CipherAttachmentDto>

    @Streaming
    @GET
    suspend fun downloadAttachmentRaw(
        @Url url: String,
        @Header("Authorization") bearerToken: String? = null
    ): Response<ResponseBody>

    @DELETE("api/ciphers/{cipherId}/attachment/{attachmentId}")
    suspend fun deleteAttachment(
        @Header("Authorization") bearerToken: String,
        @Path("cipherId") cipherId: String,
        @Path("attachmentId") attachmentId: String
    ): Response<Unit>

    @POST("api/folders")
    suspend fun createFolder(
        @Header("Authorization") bearerToken: String,
        @Body request: FolderRequest
    ): Response<FolderDto>

    @DELETE("api/folders/{id}")
    suspend fun deleteFolder(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: String
    ): Response<Unit>
}
