package com.example.lottcamp.ui.screens.admin

import com.example.lottcamp.ui.components.AppNoticeDialog
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import com.example.lottcamp.ui.components.AppNavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.lottcamp.controller.AdminController
import com.example.lottcamp.controller.AdminHomeController
import com.example.lottcamp.controller.AdminRoutes
import com.example.lottcamp.controller.rememberRetained
import com.example.lottcamp.domain.UserRole
import com.example.lottcamp.repository.AdminRepository
import com.example.lottcamp.ui.components.AppNavBar
import com.example.lottcamp.ui.components.AppNavItem
import com.example.lottcamp.ui.screens.ProfileRoutes
import com.example.lottcamp.ui.screens.profileRoutes

/**
 * Navigation between all admin screens, starting at the admin home screen, with a bottom nav bar.
 * Loads the admin data once and keeps it across role switches, and shows a dialog if loading or a
 * removal fails.
 *
 * @param modifier Applied to the scaffold around the admin screens.
 * @param data Where the admin data comes from.
 * @param roles Roles the admin can switch to from the home screen header.
 * @param onRoleSelected Called with the role picked in the header.
 * @param onRolesChanged Called with the roles saved on the profile, empty once it is deleted.
 */
@Composable
fun AdminNavGraph(
    modifier: Modifier = Modifier,
    data: AdminRepository = AdminRepository(),
    roles: List<UserRole> = emptyList(),
    onRolesChanged: (List<UserRole>) -> Unit = {},
    onRoleSelected: (UserRole) -> Unit = {},
) {
    val controller = rememberRetained("admin") { AdminController(data, it).apply { refresh() } }
    val navController = rememberNavController()
    val back: () -> Unit = { navController.popBackStack() }
    val go: (String) -> Unit = { navController.navigate(it) }
    val currentRoute = navController.currentBackStackEntryAsState().value?.destination?.route

    AppNoticeDialog(controller.error, { controller.clearError() })

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AppNavBar {
                AppNavItem(
                    selected = currentRoute == AdminRoutes.HOME,
                    onClick = {
                        navController.navigate(AdminRoutes.HOME) {
                            popUpTo(AdminRoutes.HOME)
                            launchSingleTop = true
                        }
                    },
                    label = "Explore",
                    icon = Icons.Outlined.Home,
                )
                AppNavItem(
                    selected = currentRoute == AdminRoutes.NOTIFICATIONS,
                    onClick = {
                        navController.navigate(AdminRoutes.notifications()) { launchSingleTop = true }
                    },
                    label = "Notifications",
                    icon = Icons.Outlined.Notifications,
                )
                AppNavItem(
                    selected = currentRoute == AdminRoutes.MESSAGES,
                    onClick = {
                        navController.navigate(AdminRoutes.MESSAGES) { launchSingleTop = true }
                    },
                    label = "Messages",
                    icon = Icons.AutoMirrored.Outlined.Chat,
                )
                AppNavItem(
                    selected = ProfileRoutes.isProfileRoute(currentRoute),
                    onClick = {
                        navController.navigate(ProfileRoutes.PROFILE) { launchSingleTop = true }
                    },
                    label = "Profile",
                    icon = Icons.Outlined.Person,
                )
            }
        },
    ) { innerPadding ->
        AppNavHost(navController, startDestination = AdminRoutes.HOME, modifier = Modifier.padding(innerPadding)) {
            composable(AdminRoutes.HOME) {
                AdminHomeScreen(
                    controller = remember { AdminHomeController(controller, go) },
                    roles = roles,
                    onRoleSelected = onRoleSelected,
                )
            }
            composable(AdminRoutes.USERS) {
                AdminUsersScreen(controller, back) { go(AdminRoutes.user(it.id)) }
            }
            composable(AdminRoutes.CAMPSITES) {
                AdminCampsitesScreen(controller, back) { go(AdminRoutes.campsite(it.id)) }
            }
            composable(AdminRoutes.IMAGES) {
                AdminImagesScreen(controller, back) { go(AdminRoutes.image(it.id)) }
            }
            composable(AdminRoutes.NOTIFICATIONS, arguments = listOf(navArgument("query") { defaultValue = "" })) {
                AdminNotificationsScreen(controller, back, initialQuery = it.arguments?.getString("query") ?: "")
            }
            composable(AdminRoutes.MESSAGES) { AdminMessagesScreen(controller, back) }
            composable(AdminRoutes.USER) {
                AdminUserDetailScreen(
                    controller,
                    getId(it),
                    back,
                    onViewCampsites = { go(AdminRoutes.CAMPSITES) },
                    onViewNotifications = { go(AdminRoutes.notifications(getId(it))) },
                )
            }
            composable(AdminRoutes.CAMPSITE) { entry ->
                AdminCampsiteDetailScreen(controller, getId(entry), back) { go(AdminRoutes.reviews(getId(entry))) }
            }
            composable(AdminRoutes.REVIEWS) { AdminReviewsScreen(controller, getId(it), back) }
            composable(AdminRoutes.IMAGE) {
                AdminImageDetailScreen(controller, getId(it), back) { userId -> go(AdminRoutes.user(userId)) }
            }
            profileRoutes(navController, imageRepo = controller.imageRepo, onRolesChanged = onRolesChanged)
        }
    }
}

/** The `{id}` argument of a detail route. */
private fun getId(entry: NavBackStackEntry): String {
    return entry.arguments?.getString("id") ?: ""
}
