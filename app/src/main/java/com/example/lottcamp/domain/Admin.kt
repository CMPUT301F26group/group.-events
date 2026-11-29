package com.example.lottcamp.domain

/**
 * Domain model representing an Administrator user moderating the platform.
 */
data class Admin(
    val id: String,
    val name: String = "",
    val email: String = "",
    val phoneNumber: String = "",
)
