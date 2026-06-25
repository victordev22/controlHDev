package com.example.controlh.service

import com.example.controlh.data.JwtResponse
import com.example.controlh.data.LoginRequest
import com.example.controlh.data.Role
import com.example.controlh.data.SignupRequest
import com.example.controlh.data.UpdateUserRequest
import com.example.controlh.data.UserFull
import com.example.controlh.data.UserMe
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface AuthService {

    // ── Autenticación ────────────────────────────────────────────────────────

    @POST("/auth/signin")
    suspend fun login(@Body request: LoginRequest): Response<JwtResponse>

    @POST("/auth/signup")
    suspend fun signup(@Body request: SignupRequest): Response<ResponseBody>

    /** Sincronizar usuario tras login con Keycloak. Llamar después de recibir el JWT. */
    @POST("/auth/callback")
    suspend fun syncUserAfterKeycloak(): Response<UserMe>

    // ── Perfil del usuario autenticado ───────────────────────────────────────

    /** Retorna el perfil simplificado + token. Mapeado a UserMe por conveniencia. */
    @GET("/auth/me")
    suspend fun getCurrentUser(): Response<UserMe>

    @GET("/auth/me")
    suspend fun getRawCurrentUserJson(): Response<UserMe>

    @PATCH("/auth/user")
    suspend fun updateOwnProfile(@Body request: UpdateUserRequest): Response<UserFull>

    @DELETE("/auth/user")
    suspend fun deleteOwnAccount(): Response<ResponseBody>

    // ── Pruebas de Acceso ──────────────────────────────────────────────────

    @GET("/test/user")
    suspend fun getProtectedResource(): Response<String>

    // ── Administración de usuarios (requiere ROLE_ADMIN) ─────────────────────

    @GET("/auth/admin/users")
    suspend fun getAllUsers(): Response<List<UserFull>>

    @GET("/auth/admin/user/{email}")
    suspend fun getUserByEmail(@Path("email") email: String): Response<UserFull>

    @GET("/auth/admin/roles")
    suspend fun getAllRoles(): Response<List<Role>>

    @POST("/auth/admin/user/{email}/role/{roleName}")
    suspend fun assignRole(
        @Path("email") email: String,
        @Path("roleName") roleName: String
    ): Response<UserFull>

    @PATCH("/auth/admin/user/{email}")
    suspend fun updateUserByEmail(
        @Path("email") email: String,
        @Body request: UpdateUserRequest
    ): Response<UserFull>

    @DELETE("/auth/admin/user/{email}")
    suspend fun deleteUserByEmail(@Path("email") email: String): Response<ResponseBody>

    // ── SSH ──────────────────────────────────────────────────────────────────

    @GET("api/ssh/execute")
    suspend fun sendCommand(@Query("command") command: String): Response<Void>
}
