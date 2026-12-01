package com.example.lottcamp.ui.components

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost

/** NavHost that slides screens side to side instead of the default fade. */
@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: String,
    modifier: Modifier = Modifier,
    builder: NavGraphBuilder.() -> Unit,
) = NavHost(
    navController = navController,
    startDestination = startDestination,
    modifier = modifier,
    enterTransition = { slideIntoContainer(SlideDirection.Start) },
    exitTransition = { slideOutOfContainer(SlideDirection.Start) },
    popEnterTransition = { slideIntoContainer(SlideDirection.End) },
    popExitTransition = { slideOutOfContainer(SlideDirection.End) },
    // Back gesture would otherwise shrink the page instead of sliding it
    predictivePopEnterTransition = { slideIntoContainer(SlideDirection.End) },
    predictivePopExitTransition = { slideOutOfContainer(SlideDirection.End) },
    builder = builder,
)
