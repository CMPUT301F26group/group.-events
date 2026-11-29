package com.example.lottcamp

import android.annotation.SuppressLint
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.lifecycle.ViewModelProvider
import com.example.lottcamp.controller.RegistrationController
import com.example.lottcamp.controller.RetainedControllers
import com.example.lottcamp.domain.UserRole
import com.example.lottcamp.ui.screens.RegistrationScreen
import com.example.lottcamp.ui.screens.admin.AdminNavGraph
import com.example.lottcamp.ui.screens.entrant.EntrantNavGraph
import com.example.lottcamp.ui.screens.owner.OwnerNavGraph
import com.example.lottcamp.ui.theme.AccessibilityController
import com.example.lottcamp.ui.theme.LottCampTheme
import com.example.lottcamp.ui.theme.loadAccessibilitySettings
import com.example.lottcamp.ui.theme.saveAccessibilitySettings

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    @SuppressLint("HardwareIds")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val accessibilityController = remember {
                AccessibilityController(
                    initial = loadAccessibilitySettings(this),
                    onSave = { saveAccessibilitySettings(this, it) },
                )
            }
            LottCampTheme(accessibilityController = accessibilityController) {
                val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
                val scope = rememberCoroutineScope()
                var availableRoles by remember { mutableStateOf<List<UserRole>>(emptyList()) }
                var activeRole by rememberSaveable { mutableStateOf<UserRole?>(null) }

                // Saves each role's back stack so it comes back after switching roles
                val roleScreens = rememberSaveableStateHolder()
                var reloading by remember { mutableStateOf(false) }

                val pullOnlyFromTop = remember {
                    object : NestedScrollConnection {
                        var listScrolled = false

                        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                            if (source == NestedScrollSource.UserInput && consumed.y != 0f) listScrolled = true
                            return if (listScrolled) available else Offset.Zero
                        }

                        override suspend fun onPreFling(available: Velocity): Velocity {
                            listScrolled = false
                            return Velocity.Zero
                        }
                    }
                }

                val registrationController = remember(androidId, scope) {
                    RegistrationController(
                        androidId = androidId,
                        scope = scope,
                        onAccountCreated = { role, roles ->
                            availableRoles = roles
                            activeRole = role
                        },
                    )
                }

                // Keeps the role switcher in step with the profile. With no roles left the profile was
                // deleted, so the user's screens and data are forgotten and account creation shows again
                val onRolesChanged = { roles: List<UserRole> ->
                    availableRoles = roles
                    if (roles.isEmpty()) {
                        ViewModelProvider(this@MainActivity)[RetainedControllers::class.java].clear()
                        UserRole.entries.forEach { roleScreens.removeState(it.name) }
                    }
                    if (activeRole !in roles) activeRole = roles.firstOrNull()
                }

                LaunchedEffect(registrationController) {
                    if (activeRole == null) {
                        registrationController.checkExistingAccount()
                    }
                }

                when (val role = activeRole) {
                    null -> {
                        if (!registrationController.isCheckingAccount) {
                            RegistrationScreen(
                                name = registrationController.name,
                                onNameChange = registrationController::onNameChange,
                                phoneNumber = registrationController.phoneNumber,
                                onPhoneNumberChange = registrationController::onPhoneNumberChange,
                                email = registrationController.email,
                                onEmailChange = registrationController::onEmailChange,
                                optOutOfNotifications = registrationController.optOutOfNotifications,
                                onOptOutOfNotificationsChange = registrationController::onOptOutOfNotificationsChange,
                                profilePictureUrl = registrationController.profilePictureUrl,
                                onProfilePhotoSelected = registrationController::onProfilePhotoSelected,
                                selectedRoles = registrationController.selectedRoles,
                                onRoleToggle = registrationController::onRoleToggle,
                                onCreateAccountClick = registrationController::createAccount,
                                nameError = registrationController.nameError,
                                submitError = registrationController.submitError,
                                isSubmitting = registrationController.isSubmitting,
                            )
                        }
                    }
                    else -> PullToRefreshBox(
                        isRefreshing = false,
                        onRefresh = {
                            ViewModelProvider(this@MainActivity)[RetainedControllers::class.java].clear()
                            reloading = true
                        },
                    ) {
                        Box(Modifier.nestedScroll(pullOnlyFromTop)) {
                            if (reloading) {
                                LaunchedEffect(Unit) { reloading = false }
                            } else {
                                roleScreens.SaveableStateProvider(role.name) {
                                    when (role) {
                                        UserRole.ADMIN -> AdminNavGraph(
                                            roles = availableRoles,
                                            onRoleSelected = { activeRole = it },
                                            onRolesChanged = onRolesChanged,
                                        )

                                        UserRole.ENTRANT -> EntrantNavGraph(
                                            roles = availableRoles,
                                            onRoleSelected = { activeRole = it },
                                            onRolesChanged = onRolesChanged,
                                        )

                                        UserRole.OWNER -> OwnerNavGraph(
                                            ownerId = androidId,
                                            availableRoles = availableRoles,
                                            onRoleChange = { activeRole = it },
                                            onRolesChanged = onRolesChanged,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}