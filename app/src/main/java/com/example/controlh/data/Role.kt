package com.example.controlh.data


import com.google.gson.annotations.SerializedName

/**
 * Data class representing a role returned from the API.
 * The @SerializedName annotation maps the JSON key to the class property.
 */
data class Role(
    @SerializedName("erole")
    val erole: String
)