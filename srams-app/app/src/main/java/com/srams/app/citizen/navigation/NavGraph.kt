package com.srams.app.citizen.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.srams.app.citizen.data.repo.CitizenAuthResult
import com.srams.app.citizen.di.AppContainer
import com.srams.app.citizen.ui.screens.auth.LoginScreen
import com.srams.app.citizen.ui.screens.auth.RegisterScreen
import com.srams.app.citizen.ui.screens.complaints.ComplaintDetailScreen
import com.srams.app.citizen.ui.screens.complaints.ComplaintsScreen
import com.srams.app.citizen.ui.screens.department.DepartmentSelectionScreen
import com.srams.app.citizen.ui.screens.home.HomeScreen
import com.srams.app.citizen.ui.screens.notifications.CitizenNotificationsScreen
import com.srams.app.citizen.ui.screens.profile.ProfileScreen
import com.srams.app.citizen.ui.screens.report.ReportDetailsScreen
import com.srams.app.citizen.ui.screens.report.ReportDraftState
import com.srams.app.citizen.ui.screens.report.ReportFormViewModel
import com.srams.app.citizen.ui.screens.report.ReportLocationScreen
import com.srams.app.citizen.ui.screens.report.ReportPhotosScreen
import com.srams.app.citizen.ui.screens.report.ReportReviewScreen
import com.srams.app.citizen.ui.screens.success.ReportSuccessScreen
import com.srams.app.citizen.ui.screens.welcome.WelcomeScreen
import com.srams.shared.ui.theme.CitizenTheme

object Routes {
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val DEPARTMENT = "department"
    const val REPORT_PHOTOS = "report/photos"
    const val REPORT_DETAILS = "report/details"
    const val REPORT_LOCATION = "report/location"
    const val REPORT_REVIEW = "report/review"
    const val REPORT_SUCCESS = "report/success/{reportId}"
    const val COMPLAINTS = "complaints"
    const val COMPLAINT_DETAIL = "complaint/{id}"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"

    fun reportSuccess(reportId: String): String = "report/success/$reportId"
    fun complaintDetail(id: String): String = "complaint/$id"
}

private fun NavGraphBuilder.citizenRoute(
    route: String,
    navController: NavHostController? = null,
    content: @Composable () -> Unit
) {
    composable(route) {
        if (navController != null && route !in setOf(Routes.WELCOME, Routes.LOGIN, Routes.REGISTER)) {
            val sessionExpired by AppContainer.citizenAuthRepository.sessionExpired
                .collectAsStateWithLifecycle()
            LaunchedEffect(sessionExpired) {
                if (sessionExpired) {
                    AppContainer.citizenAuthRepository.consumeSessionExpired()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.WELCOME) { inclusive = false }
                    }
                }
            }
        }
        CitizenTheme { content() }
    }
}

fun NavGraphBuilder.citizenNavGraph(
    navController: NavHostController,
    reportDraft: ReportDraftState,
    formViewModel: ReportFormViewModel
) {
    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val enterToHome: () -> Unit = {
        navController.navigate(Routes.HOME) {
            popUpTo(Routes.WELCOME) { inclusive = true }
        }
    }

    navigation(startDestination = Routes.WELCOME, route = "citizen/start") {
        citizenRoute(Routes.WELCOME) {
            LaunchedEffect(Unit) {
                if (AppContainer.citizenAuthRepository.restoreSession() is CitizenAuthResult.Success) {
                    enterToHome()
                }
            }
            WelcomeScreen(
                onLoginClick = { navController.navigate(Routes.LOGIN) },
                onRegisterClick = { navController.navigate(Routes.REGISTER) }
            )
        }
        citizenRoute(Routes.LOGIN) {
            LoginScreen(
                onBack = { navController.popBackStack() },
                onLoginValid = enterToHome,
                onGoToRegister = { navController.navigate(Routes.REGISTER) }
            )
        }
        citizenRoute(Routes.REGISTER) {
            RegisterScreen(
                onBack = { navController.popBackStack() },
                onRegisterValid = enterToHome,
                onGoToLogin = { navController.navigate(Routes.LOGIN) }
            )
        }
        citizenRoute(Routes.HOME, navController) {
            HomeScreen(
                onStartReport = {
                    formViewModel.startFreshDraft()
                    navController.navigate(Routes.DEPARTMENT)
                },
                onComplaintClick = { id -> navController.navigate(Routes.complaintDetail(id)) },
                onBottomNavigate = navigateToTab,
                onNotificationsClick = { navController.navigate(Routes.NOTIFICATIONS) }
            )
        }
        citizenRoute(Routes.NOTIFICATIONS, navController) {
            CitizenNotificationsScreen(
                onBack = { navController.popBackStack() },
                onOpenComplaint = { id -> navController.navigate(Routes.complaintDetail(id)) }
            )
        }
        citizenRoute(Routes.DEPARTMENT, navController) {
            DepartmentSelectionScreen(
                selectedDepartment = reportDraft.departmentName,
                onConfirmDepartment = { dept ->
                    reportDraft.departmentName = dept
                    formViewModel.onDepartmentSelected(dept)
                    navController.navigate(Routes.REPORT_PHOTOS)
                },
                onBack = { navController.popBackStack() }
            )
        }
        citizenRoute(Routes.REPORT_PHOTOS, navController) {
            ReportPhotosScreen(
                draft = reportDraft,
                onBack = { navController.popBackStack() },
                onNext = { navController.navigate(Routes.REPORT_DETAILS) }
            )
        }
        citizenRoute(Routes.REPORT_DETAILS, navController) {
            ReportDetailsScreen(
                viewModel = formViewModel,
                onBack = { navController.popBackStack() },
                onNext = { navController.navigate(Routes.REPORT_LOCATION) }
            )
        }
        citizenRoute(Routes.REPORT_LOCATION, navController) {
            ReportLocationScreen(
                viewModel = formViewModel,
                onBack = { navController.popBackStack() },
                onNext = { navController.navigate(Routes.REPORT_REVIEW) }
            )
        }
        citizenRoute(Routes.REPORT_REVIEW, navController) {
            ReportReviewScreen(
                viewModel = formViewModel,
                onBack = { navController.popBackStack() },
                onEditDepartment = { navController.popBackStack(Routes.DEPARTMENT, false) },
                onEditPhotos = { navController.popBackStack(Routes.REPORT_PHOTOS, false) },
                onEditDetails = { navController.popBackStack(Routes.REPORT_DETAILS, false) },
                onEditLocation = { navController.popBackStack(Routes.REPORT_LOCATION, false) },
                onSubmitSuccess = { reportId ->
                    navController.navigate(Routes.reportSuccess(reportId)) {
                        popUpTo(Routes.HOME) { inclusive = false }
                    }
                }
            )
        }
        composable(
            route = Routes.REPORT_SUCCESS,
            arguments = listOf(navArgument("reportId") { type = NavType.StringType })
        ) { backStackEntry ->
            val reportId = backStackEntry.arguments?.getString("reportId").orEmpty()
            CitizenTheme {
                ReportSuccessScreen(
                    referenceNumber = reportId.take(12).uppercase().ifBlank { "SUBMITTED" },
                    onViewComplaint = {
                        navController.navigate(Routes.complaintDetail(reportId)) {
                            popUpTo(Routes.HOME) { inclusive = false }
                        }
                    },
                    onBackToHome = { navController.popBackStack(Routes.HOME, inclusive = false) }
                )
            }
        }
        citizenRoute(Routes.COMPLAINTS, navController) {
            ComplaintsScreen(
                onComplaintClick = { id -> navController.navigate(Routes.complaintDetail(id)) },
                onStartReport = {
                    formViewModel.startFreshDraft()
                    navController.navigate(Routes.DEPARTMENT)
                },
                onBottomNavigate = navigateToTab
            )
        }
        composable(
            route = Routes.COMPLAINT_DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { backStackEntry ->
            val id = backStackEntry.arguments?.getString("id").orEmpty()
            CitizenTheme {
                ComplaintDetailScreen(complaintId = id, onBack = { navController.popBackStack() })
            }
        }
        citizenRoute(Routes.PROFILE, navController) {
            val sessionExpired by AppContainer.citizenAuthRepository.sessionExpired
                .collectAsStateWithLifecycle()
            LaunchedEffect(sessionExpired) {
                if (sessionExpired) {
                    AppContainer.citizenAuthRepository.consumeSessionExpired()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.WELCOME) { inclusive = false }
                    }
                }
            }
            ProfileScreen(
                onLogout = {
                    navController.navigate(Routes.WELCOME) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                onBottomNavigate = navigateToTab
            )
        }
    }
}
