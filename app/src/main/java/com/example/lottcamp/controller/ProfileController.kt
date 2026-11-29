package com.example.lottcamp.controller

import android.content.Context
import android.net.Uri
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
import com.example.lottcamp.repository.ImageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds

/** Shared profile controller used across entrant, owner, and admin screens. */
class ProfileController(
    private val userId: String,
    private val scope: CoroutineScope,
    private val entrantRepo: EntrantRepository = EntrantRepository(),
    private val ownerRepo: CampsiteOwnerRepository = CampsiteOwnerRepository(),
    val imageRepo: ImageRepository = ImageRepository(),
    private val adminRepo: AdminRepository = AdminRepository(),
) {
    private var existingEntrant: Entrant? = null
    private var submitted by mutableStateOf(false)

    var name by mutableStateOf("")
        private set
    var email by mutableStateOf("")
        private set
    var phoneNumber by mutableStateOf("")
        private set
    var profilePictureId by mutableStateOf<String?>(null)
        private set
    var notificationsEnabled by mutableStateOf(true)
        private set

    /** Roles ticked on the form. */
    var roles by mutableStateOf(emptySet<UserRole>())
        private set

    /** Roles the user holds after the last save, or empty once the profile is deleted. */
    var savedRoles by mutableStateOf<List<UserRole>?>(null)
        private set

    var isSaving by mutableStateOf(false)
        private set
    var isUploadingPhoto by mutableStateOf(false)
        private set
    var showDeleteDialog by mutableStateOf(false)
        private set
    var statusMessage by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    val nameError: String?
        get() = if (submitted && name.isBlank()) "Required" else null

    val emailError: String?
        get() = when {
            !submitted -> null
            email.isBlank() -> "Required"
            !email.trim().contains("@") -> "Enter a valid email"
            else -> null
        }

    val phoneError: String?
        get() = if (submitted && phoneNumber.isBlank()) "Required" else null

    val rolesError: String?
        get() = if (submitted && roles.isEmpty()) "Pick at least one role" else null

    /** Loads the user's profile from Firestore. */
    fun refresh() = launchTask("Couldn't load profile") {
        withTimeout(10_000L.milliseconds) {
            val loadedEntrant = entrantRepo.getEntrantByAndroidId(userId)
            val loadedOwner = ownerRepo.getOwnerById(userId)
            val loadedAdmin = adminRepo.getAdmin(userId)
            existingEntrant = loadedEntrant
            roles = setOfNotNull(
                UserRole.ADMIN.takeIf { loadedAdmin != null },
                UserRole.ENTRANT.takeIf { loadedEntrant != null },
                UserRole.OWNER.takeIf { loadedOwner != null },
            )

            // Each role keeps its own copy of the details, so use the first one that is filled in
            fun firstFilled(vararg values: String?) = values.firstOrNull { !it.isNullOrBlank() } ?: ""
            name = firstFilled(loadedEntrant?.name, loadedOwner?.name, loadedAdmin?.name)
            email = firstFilled(loadedEntrant?.email, loadedOwner?.email, loadedAdmin?.email)
            phoneNumber = firstFilled(loadedEntrant?.phoneNumber, loadedOwner?.phoneNumber, loadedAdmin?.phoneNumber)
            profilePictureId = loadedEntrant?.profilePictureId
            notificationsEnabled = loadedEntrant?.notificationsEnabled ?: true
        }
    }

    fun onNameChange(value: String) { name = value; statusMessage = null }
    fun onEmailChange(value: String) { email = value; statusMessage = null }
    fun onPhoneNumberChange(value: String) { phoneNumber = value; statusMessage = null }
    fun onNotificationsChange(enabled: Boolean) { notificationsEnabled = enabled; statusMessage = null }
    fun onRoleToggle(role: UserRole) { roles = if (role in roles) roles - role else roles + role; statusMessage = null }
    fun onDeleteClick() { showDeleteDialog = true }
    fun dismissDeleteDialog() { showDeleteDialog = false }
    fun clearError() { error = null }

    /** Uploads [uri] as the profile photo and replaces any previous stored image. */
    fun onPhotoPicked(context: Context, uri: Uri) {
        if (isUploadingPhoto) return
        launchTask("Couldn't update photo") {
            isUploadingPhoto = true
            statusMessage = null
            try {
                val newImageId = withTimeout(15_000L.milliseconds) { imageRepo.saveFromUri(context, uri) }
                val previousId = profilePictureId
                profilePictureId = newImageId
                existingEntrant?.let {
                    val updated = it.copy(profilePictureId = newImageId)
                    entrantRepo.saveEntrant(updated)
                    existingEntrant = updated
                }
                if (previousId != null && previousId != newImageId) {
                    runCatching { imageRepo.delete(previousId) }
                }
            } finally {
                isUploadingPhoto = false
            }
        }
    }

    /** Clears the current profile photo. */
    fun onRemovePhotoClick() {
        val currentId = profilePictureId ?: return
        profilePictureId = null
        statusMessage = null
        launchTask("Couldn't remove photo") {
            existingEntrant?.let {
                val updated = it.copy(profilePictureId = null)
                entrantRepo.saveEntrant(updated)
                existingEntrant = updated
            }
            runCatching { imageRepo.delete(currentId) }
        }
    }

    /** Validates fields and persists profile changes. */
    fun onSaveClick() {
        submitted = true
        if (nameError != null || emailError != null || phoneError != null || rolesError != null || isSaving) return
        saveRoles(roles, "Couldn't save profile", "Changes saved")
    }

    /** Deletes the profile by taking away every role. */
    fun confirmDeleteProfile() {
        showDeleteDialog = false
        if (isSaving) return
        saveRoles(emptySet(), "Couldn't delete profile", "Profile deleted")
    }

    /** Saves the details under each role in [target] and deletes the records of every other role. */
    private fun saveRoles(target: Set<UserRole>, errorMessage: String, doneMessage: String) = launchTask(errorMessage) {
        isSaving = true
        statusMessage = null
        try {
            val entrant = Entrant(
                androidId = userId,
                name = name.trim(),
                phoneNumber = phoneNumber.trim(),
                email = email.trim(),
                profilePictureId = profilePictureId,
                notificationsEnabled = notificationsEnabled,
            )
            withTimeout(30_000L.milliseconds) {
                if (UserRole.ADMIN in target) {
                    adminRepo.saveAdmin(Admin(userId, entrant.name, entrant.email, entrant.phoneNumber))
                } else {
                    adminRepo.deleteAdmin(userId)
                }
                if (UserRole.ENTRANT in target) entrantRepo.saveEntrant(entrant) else entrantRepo.deleteEntrant(userId)
                if (UserRole.OWNER in target) {
                    ownerRepo.saveOwner(CampsiteOwner(userId, entrant.name, entrant.email, entrant.phoneNumber))
                } else {
                    ownerRepo.deleteOwner(userId)
                }
            }
            existingEntrant = entrant.takeIf { UserRole.ENTRANT in target }
            savedRoles = UserRole.entries.filter { it in target }
            statusMessage = doneMessage
        } finally {
            isSaving = false
        }
    }

    private fun launchTask(errorMessage: String, block: suspend () -> Unit) {
        scope.launch {
            error = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = "$errorMessage: ${e.message ?: e::class.simpleName}"
            }
        }
    }
}
