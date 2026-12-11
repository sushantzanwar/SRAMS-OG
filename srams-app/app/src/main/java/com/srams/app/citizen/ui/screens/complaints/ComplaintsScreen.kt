package com.srams.app.citizen.ui.screens.complaints

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.srams.app.citizen.di.AppContainer
import com.srams.app.citizen.navigation.Routes
import com.srams.app.citizen.ui.components.CitizenReportCard
import com.srams.app.citizen.ui.components.EmptyState
import com.srams.app.citizen.ui.components.ErrorState
import com.srams.app.citizen.ui.components.LoadingState
import com.srams.app.citizen.ui.components.SramsBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintsScreen(
    onComplaintClick: (String) -> Unit,
    onStartReport: () -> Unit,
    onBottomNavigate: (String) -> Unit,
    viewModel: CitizenComplaintsViewModel = viewModel(factory = AppContainer.citizenComplaintsViewModelFactory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("My Complaints") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = { SramsBottomBar(currentRoute = Routes.COMPLAINTS, onNavigate = onBottomNavigate) }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.load(isRefresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when {
                    uiState.isLoading -> item { LoadingState("Loading your complaints...") }
                    uiState.errorMessage != null -> item {
                        ErrorState(
                            message = uiState.errorMessage.orEmpty(),
                            onRetry = { viewModel.load(isRefresh = false) }
                        )
                    }
                    uiState.complaints.isEmpty() -> item {
                        Box {
                            EmptyState(
                                title = "No complaints submitted",
                                message = "You have not submitted any road reports yet. Pull down to refresh or start a new report.",
                                actionLabel = "Report a Road Problem",
                                onAction = onStartReport
                            )
                        }
                    }
                    else -> {
                        items(uiState.complaints, key = { it.reportId }) { complaint ->
                            CitizenReportCard(
                                complaint = complaint,
                                onClick = { onComplaintClick(complaint.reportId) }
                            )
                        }
                    }
                }
            }
        }
    }
}
