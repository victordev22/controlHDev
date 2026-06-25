package com.example.controlh.data

import com.google.gson.annotations.SerializedName
import java.sql.Time

data class User(
    @SerializedName("nickname") val nickname: String,
    @SerializedName("email") val email: String,
    @SerializedName("roles") val roles: List<Role>,
    @SerializedName("role") val role: String? = null
)
