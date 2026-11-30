package com.example.lottcamp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.edit
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.lottcamp.controller.RegistrationController
import com.example.lottcamp.controller.RetainedControllers
import com.example.lottcamp.domain.UserRole
import com.example.lottcamp.repository.LotteryRepository
import com.example.lottcamp.repository.NotificationRepository
import com.example.lottcamp.ui.screens.RegistrationScreen
import com.example.lottcamp.ui.screens.admin.AdminNavGraph
import com.example.lottcamp.ui.screens.entrant.EntrantNavGraph
import com.example.lottcamp.ui.screens.owner.OwnerNavGraph
import com.example.lottcamp.ui.theme.AccessibilityController
import com.example.lottcamp.ui.theme.LottCampTheme
import com.example.lottcamp.ui.theme.loadAccessibilitySettings
import com.example.lottcamp.ui.theme.saveAccessibilitySettings
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var notificationListener: ListenerRegistration? = null

    @OptIn(ExperimentalMaterial3Api::class)
    @SuppressLint("HardwareIds")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        showNotifications(Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID))
        // Any device can draw closed lotteries, so results don't wait for the owner (US 02.05.01)
        lifecycleScope.launch { runCatching { LotteryRepository().drawDueLotteries() } }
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

    override fun onDestroy() {
        notificationListener?.remove()
        super.onDestroy()
    }

    /** Asks for notification permission, then posts every notification sent to [androidId] that wasn't shown yet. */
    private fun showNotifications(androidId: String) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Notifications", NotificationManager.IMPORTANCE_HIGH))
        val prefs = getSharedPreferences(CHANNEL_ID, MODE_PRIVATE)
        val openApp = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        notificationListener = NotificationRepository().listen(androidId, prefs.getLong(KEY_LAST_SHOWN, System.currentTimeMillis())) { doc ->
            val sentAt = doc.sentAt?.toDate()?.time ?: 0
            if (sentAt > prefs.getLong(KEY_LAST_SHOWN, 0)) prefs.edit { putLong(KEY_LAST_SHOWN, sentAt) }
            manager.notify(
                doc.id.hashCode(),
                Notification.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle(doc.title)
                    .setContentText(doc.message)
                    .setStyle(Notification.BigTextStyle().bigText(doc.message))
                    .setContentIntent(openApp)
                    .setAutoCancel(true)
                    .build(),
            )
        }
    }

    private companion object {
        const val CHANNEL_ID = "notifications"
        const val KEY_LAST_SHOWN = "lastShown"
    }
}
