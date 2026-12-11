package com.srams.app.citizen.ui.screens.complaints

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.srams.app.BuildConfig
import com.srams.app.citizen.di.AppContainer
import com.srams.app.citizen.ui.components.BackendStatusChip
import com.srams.app.citizen.ui.components.EmptyState
import com.srams.app.citizen.ui.components.ErrorState
import com.srams.app.citizen.ui.components.LoadingState
import com.srams.app.citizen.ui.components.PrimaryButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComplaintDetailScreen(
    complaintId: String,
    onBack: () -> Unit,
    viewModel: CitizenComplaintDetailViewModel = viewModel(
        key = "complaint_detail_$complaintId",
        factory = AppContainer.citizenComplaintDetailViewModelFactory(complaintId)
    )
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val imageLoader = AppContainer.citizenImageLoader(context)
    var commentText by rememberSaveable { mutableStateOf("") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        uiState.complaint?.reportId?.take(12)?.uppercase()
                            ?: complaintId.take(12).uppercase()
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                uiState.isLoading -> item { LoadingState("Loading complaint details...") }
                uiState.errorMessage != null -> item {
                    ErrorState(
                        message = uiState.errorMessage.orEmpty(),
                        onRetry = { viewModel.loadDetail() }
                    )
                }
                uiState.complaint == null -> item {
                    EmptyState(
                        title = "Complaint not found",
                        message = "Details for this report are unavailable right now."
                    )
                }
                else -> {
                    val complaint = uiState.complaint!!
                    item {
                        BackendStatusChip(backendStatus = complaint.complaintStatus)
                    }

                    item {
                        Text(
                            "Photos (${complaint.attachments.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (complaint.attachments.isEmpty()) {
                            Text(
                                text = "No photographs attached.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val baseUrl = BuildConfig.API_BASE_URL.trimEnd('/')
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(complaint.attachments, key = { it.attachmentId }) { att ->
                                    val fullUrl = if (att.url.startsWith("http")) att.url else "$baseUrl${att.url}"
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(width = 160.dp, height = 120.dp)
                                    ) {
                                        AsyncImage(
                                            model = fullUrl,
                                            imageLoader = imageLoader,
                                            contentDescription = att.originalFilename,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(MaterialTheme.shapes.medium)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DetailRow("Title", complaint.title)
                                DetailRow(
                                    "Category",
                                    complaint.category.replace('_', ' ').replaceFirstChar { it.uppercase() }
                                )
                                DetailRow(
                                    "Road / Location",
                                    complaint.roadName?.takeIf { it.isNotBlank() }
                                        ?: "Lat ${"%.5f".format(complaint.latitude)}, Lon ${"%.5f".format(complaint.longitude)}"
                                )
                                DetailRow("Submitted", complaint.submittedAt ?: "-")
                                DetailRow("Description", complaint.description)
                            }
                        }
                    }

                    item {
                        Text("Status timeline", style = MaterialTheme.typography.titleMedium)
                    }
                    if (complaint.statusHistory.isEmpty()) {
                        item {
                            Text(
                                text = "No status updates recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(complaint.statusHistory, key = { it.historyId }) { step ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = step.newStatus.replace('_', ' '),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = step.changedAt?.take(16)?.replace('T', ' ') ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (step.remarks.isNotBlank()) {
                                        Text(
                                            text = step.remarks,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Comments (${complaint.comments.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    if (complaint.comments.isEmpty()) {
                        item {
                            Text(
                                text = "No comments yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(complaint.comments, key = { it.commentId }) { comment ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = comment.authorName.ifBlank { comment.authorType },
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = comment.createdAt?.take(16)?.replace('T', ' ') ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(text = comment.message, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = commentText,
                                onValueChange = {
                                    commentText = it
                                    viewModel.clearCommentError()
                                },
                                label = { Text("Add a comment") },
                                enabled = !uiState.isPostingComment,
                                isError = uiState.commentError != null,
                                supportingText = uiState.commentError?.let { { Text(it) } },
                                modifier = Modifier.fillMaxWidth()
                            )
                            PrimaryButton(
                                text = if (uiState.isPostingComment) "Posting..." else "Post comment",
                                enabled = !uiState.isPostingComment,
                                onClick = {
                                    viewModel.postComment(commentText) {
                                        commentText = ""
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}
