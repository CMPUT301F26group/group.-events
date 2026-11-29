package com.example.lottcamp.controller

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.lottcamp.domain.Admin
import com.example.lottcamp.domain.CampsiteOwner
import com.example.lottcamp.domain.Entrant
import com.example.lottcamp.domain.UserRole
import com.example.lottcamp.repository.AdminRepository
import com.example.lottcamp.repository.CampsiteOwnerRepository
import com.example.lottcamp.repository.EntrantRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Controller for account registration and role selection.
 *
 * Holds registration form fields, validation and submission state, selected role, and
 * notification opt-out preference, and persists new accounts through [entrantRepo],
 * [ownerRepo], and [adminRepo].
 *
 * @param androidId Device identifier used as the account and document ID.
 * @param scope Coroutine scope used to run repository operations.
 * @param entrantRepo Repository for reading and saving entrant profiles.
 * @param ownerRepo Repository for saving campsite owner profiles.
 * @param adminRepo Repository for saving administrator records.
 * @param onAccountCreated Invoked with the created role and available roles after persistence succeeds.
 */
class RegistrationController(
    private val androidId: String,
    private val scope: CoroutineScope,
    private val entrantRepo: EntrantRepository = EntrantRepository(),
    private val ownerRepo: CampsiteOwnerRepository = CampsiteOwnerRepository(),
    private val adminRepo: AdminRepository = AdminRepository(),
    private val onAccountCreated: (role: UserRole, availableRoles: List<UserRole>) -> Unit = { _, _ -> },
) {
    var name by mutableStateOf("")
        private set

    var phoneNumber by mutableStateOf("")
        private set

    var email by mutableStateOf("")
        private set

    /** True when the user opts out of notifications right away. */
    var optOutOfNotifications by mutableStateOf(false)
        private set

    var profilePictureUrl by mutableStateOf<String?>(null)
        private set

    /** Roles ticked on the form. A user can hold any mix of them. */
    var selectedRoles by mutableStateOf(setOf(UserRole.ADMIN))
        private set

    var nameError by mutableStateOf<String?>(null)
        private set

    var submitError by mutableStateOf<String?>(null)
        private set

    var isSubmitting by mutableStateOf(false)
        private set

    var isCheckingAccount by mutableStateOf(false)
        private set

    fun onNameChange(value: String) {
        name = value
        if (nameError != null && value.isNotBlank()) {
            nameError = null
        }
        submitError = null
    }

    fun onPhoneNumberChange(value: String) {
        phoneNumber = value
        submitError = null
    }

    fun onEmailChange(value: String) {
        email = value
        submitError = null
    }

    fun onOptOutOfNotificationsChange(optedOut: Boolean) {
        optOutOfNotifications = optedOut
    }

    fun onProfilePhotoSelected(uriString: String?) {
        profilePictureUrl = uriString
    }

    fun onRoleToggle(role: UserRole) {
        selectedRoles = if (role in selectedRoles) selectedRoles - role else selectedRoles + role
        submitError = null
    }

    /** Checks whether [androidId] already has an account and logs the user in automatically. */
    fun checkExistingAccount() {
        if (androidId.isBlank()) return

        scope.launch {
            isCheckingAccount = true
            submitError = null
            try {
                val roles = listOfNotNull(
                    UserRole.ADMIN.takeIf { adminRepo.isAdmin(androidId) },
                    UserRole.ENTRANT.takeIf { entrantRepo.getEntrantByAndroidId(androidId) != null },
                    UserRole.OWNER.takeIf { ownerRepo.getOwnerById(androidId) != null },
                )
                if (roles.isNotEmpty()) onAccountCreated(roles.first(), roles)
            } catch (e: Exception) {
                submitError = "Could not check existing account: ${e.message ?: "Unknown error"}"
            } finally {
                isCheckingAccount = false
            }
        }
    }

    /** Validates and saves the new user to Firestore under each of the [selectedRoles]. */
    fun createAccount() {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            nameError = "Name is required."
            return
        }
        if (selectedRoles.isEmpty()) {
            submitError = "Pick at least one role."
            return
        }

        val trimmedPhone = phoneNumber.trim()
        val trimmedEmail = email.trim()
        val notificationsEnabled = !optOutOfNotifications
        val roles = UserRole.entries.filter { it in selectedRoles }

        scope.launch {
            isSubmitting = true
            submitError = null
            try {
                if (UserRole.ADMIN in roles) {
                    adminRepo.saveAdmin(Admin(androidId, trimmedName, trimmedEmail, trimmedPhone))
                }

                if (UserRole.ENTRANT in roles) {
                    entrantRepo.saveEntrant(
                        Entrant(
                            androidId = androidId,
                            name = trimmedName,
                            phoneNumber = trimmedPhone,
                            email = trimmedEmail,
                            profilePictureId = profilePictureUrl,
                            notificationsEnabled = notificationsEnabled,
                        )
                    )
                }

                if (UserRole.OWNER in roles) {
                    ownerRepo.saveOwner(
                        CampsiteOwner(
                            id = androidId,
                            name = trimmedName,
                            email = trimmedEmail,
                            phoneNumber = trimmedPhone,
                        )
                    )
                }

                onAccountCreated(roles.first(), roles)
            } catch (e: Exception) {
                submitError = "Could not create account: ${e.message ?: "Unknown error"}"
            } finally {
                isSubmitting = false
            }
        }
    }
}