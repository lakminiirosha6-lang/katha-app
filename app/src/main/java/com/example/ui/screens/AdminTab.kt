package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.LocalKathaStrings
import com.example.core.TimeFormatter
import com.example.core.UiState
import com.example.data.AppVersionConfig
import com.example.data.BannedUser
import com.example.data.Message
import com.example.data.UserPrivateProfile
import com.example.data.UserReport

@Composable
fun AdminTab(
    reportsState: UiState<List<UserReport>>,
    bansState: UiState<List<BannedUser>>,
    appVersionConfig: AppVersionConfig?,
    inspectedTargetUid: String?,
    inspectedUserDetails: UserPrivateProfile?,
    inspectedUserMessages: List<Message>,
    isInspecting: Boolean,
    onBanByUsername: (username: String, reason: String) -> Unit,
    onBanFromReport: (report: UserReport, reason: String) -> Unit,
    onUnbanUser: (userId: String) -> Unit,
    onMarkReportReviewed: (reportId: String) -> Unit,
    onInspectUser: (userId: String) -> Unit,
    onPublishUpdate: (versionCode: Int, versionName: String, forceUpdate: Boolean, releaseNotes: String, downloadUrl: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalKathaStrings.current

    var usernameInput by remember { mutableStateOf("") }
    var reasonInput by remember { mutableStateOf("") }
    var expandedReportId by remember { mutableStateOf<String?>(null) }

    var versionCodeInput by remember(appVersionConfig?.latestVersionCode) {
        mutableStateOf(((appVersionConfig?.latestVersionCode ?: BuildConfig.VERSION_CODE) + 1).toString())
    }
    var versionNameInput by remember(appVersionConfig?.latestVersionName) {
        mutableStateOf(appVersionConfig?.latestVersionName ?: "1.1")
    }
    var releaseNotesInput by remember { mutableStateOf(appVersionConfig?.releaseNotes.orEmpty()) }
    var downloadUrlInput by remember { mutableStateOf(appVersionConfig?.downloadUrl.orEmpty()) }
    var forceUpdateChecked by remember { mutableStateOf(false) }

    val bannedList = (bansState as? UiState.Success)?.data.orEmpty()
    val bannedIds = remember(bannedList) { bannedList.map { it.userId }.toSet() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Admin Publish App Update Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.adminPublishUpdateTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.currentVersionLabel(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = versionCodeInput,
                            onValueChange = { versionCodeInput = it.filter { c -> c.isDigit() }.take(6) },
                            label = { Text(strings.adminVersionCodeLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_update_code_input")
                        )
                        OutlinedTextField(
                            value = versionNameInput,
                            onValueChange = { versionNameInput = it.take(32) },
                            label = { Text(strings.adminVersionNameLabel) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_update_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = releaseNotesInput,
                        onValueChange = { if (it.length <= 500) releaseNotesInput = it },
                        label = { Text(strings.adminReleaseNotesLabel) },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_update_notes_input")
                    )

                    OutlinedTextField(
                        value = downloadUrlInput,
                        onValueChange = { if (it.length <= 500) downloadUrlInput = it },
                        label = { Text(strings.adminDownloadUrlLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_update_url_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.adminForceUpdateLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = forceUpdateChecked,
                            onCheckedChange = { forceUpdateChecked = it },
                            modifier = Modifier.testTag("admin_force_update_switch")
                        )
                    }

                    Button(
                        onClick = {
                            val code = versionCodeInput.toIntOrNull() ?: 0
                            onPublishUpdate(
                                code,
                                versionNameInput,
                                forceUpdateChecked,
                                releaseNotesInput,
                                downloadUrlInput
                            )
                        },
                        enabled = (versionCodeInput.toIntOrNull() ?: 0) >= 1 && versionNameInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_publish_update_button")
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.adminPublishUpdateButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Admin Ban / Unban Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.adminBanByUsernameTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { raw ->
                            usernameInput = raw.lowercase().removePrefix("@").filter { it.isLetterOrDigit() || it == '_' }.take(24)
                        },
                        label = { Text(strings.usernameLabel) },
                        placeholder = { Text(strings.usernameHint) },
                        leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_ban_username_input")
                    )

                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { if (it.length <= 200) reasonInput = it },
                        label = { Text(strings.adminBanReasonHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_ban_reason_input")
                    )

                    Button(
                        onClick = {
                            if (usernameInput.isNotBlank()) {
                                onBanByUsername(usernameInput, reasonInput)
                                usernameInput = ""
                                reasonInput = ""
                            }
                        },
                        enabled = usernameInput.length >= 3,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_ban_submit_button")
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.banUserButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Active Bans List
        if (bannedList.isNotEmpty()) {
            item {
                Text(
                    text = "${strings.bannedBadge} (${bannedList.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                )
            }
            items(bannedList, key = { "ban_${it.userId}" }) { ban ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "@${ban.username.ifBlank { ban.userId.take(12) }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            if (ban.reason.isNotBlank()) {
                                Text(
                                    text = ban.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onUnbanUser(ban.userId) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("admin_unban_${ban.userId}")
                        ) {
                            Icon(Icons.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.unbanUserButton, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Reports Inbox Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Report,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = strings.adminReportsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        when (reportsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = reportsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            is UiState.Success -> {
                val reports = reportsState.data
                if (reports.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.adminNoReports,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(reports, key = { it.id }) { report ->
                        val isExpanded = expandedReportId == report.id
                        val isUserBanned = bannedIds.contains(report.reportedUserId)
                        val isInspectingThis = inspectedTargetUid == report.reportedUserId

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_report_card_${report.id}")
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedReportId = if (isExpanded) null else report.id
                                            if (!isExpanded) {
                                                onInspectUser(report.reportedUserId)
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = report.reportedName.ifBlank { "User" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (report.reportedUsername.isNotBlank()) {
                                                Text(
                                                    text = "@${report.reportedUsername}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            if (isUserBanned || report.status == "banned") {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.errorContainer
                                                ) {
                                                    Text(
                                                        text = strings.bannedBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "By: ${report.reporterName} (@${report.reporterUsername}) • ${TimeFormatter.formatChatListTime(report.createdAt, strings)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = report.reason,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier.padding(top = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                        // User Private Details
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.adminUserDetails, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text("UID: ${report.reportedUserId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                if (isInspectingThis && inspectedUserDetails != null) {
                                                    if (inspectedUserDetails.email.isNotBlank()) {
                                                        Text("Email: ${inspectedUserDetails.email}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                    if (inspectedUserDetails.phoneNumber.isNotBlank()) {
                                                        Text("Phone: ${inspectedUserDetails.phoneNumber}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                    if (inspectedUserDetails.about.isNotBlank()) {
                                                        Text("About: ${inspectedUserDetails.about}", style = MaterialTheme.typography.bodySmall)
                                                    }
                                                } else if (report.reportedAbout.isNotBlank()) {
                                                    Text("About: ${report.reportedAbout}", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }

                                        // Snapshot of Reported Chat Messages
                                        Text(
                                            text = "${strings.adminReportedChatMsgs} (${report.chatMessagesSnapshot.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        if (report.chatMessagesSnapshot.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    report.chatMessagesSnapshot.forEach { entry ->
                                                        val sName = entry["senderName"]?.toString().orEmpty()
                                                        val sText = entry["text"]?.toString().orEmpty()
                                                        val hasImg = entry["hasImage"] == true
                                                        Text(
                                                            text = "$sName: ${if (hasImg && sText.isBlank()) "[Photo]" else if (hasImg) "[Photo] $sText" else sText}",
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // All Messages Sent by This User (Cross-Chat Inspector)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.adminAllUserMsgs, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        }

                                        if (isInspectingThis && isInspecting) {
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                        } else if (isInspectingThis && inspectedUserMessages.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    inspectedUserMessages.take(25).forEach { m ->
                                                        val body = when {
                                                            m.deleted -> "[deleted]"
                                                            m.hasImage() && m.text.isBlank() -> "[Photo]"
                                                            m.hasImage() -> "[Photo] ${m.text}"
                                                            else -> m.text
                                                        }
                                                        Text(
                                                            text = "[${m.chatId.take(12)}] $body",
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            TextButton(
                                                onClick = { onInspectUser(report.reportedUserId) },
                                                modifier = Modifier.testTag("admin_load_msgs_${report.id}")
                                            ) {
                                                Text(strings.loadAllMessagesButton)
                                            }
                                        }

                                        // Moderation Action Buttons
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (isUserBanned) {
                                                OutlinedButton(
                                                    onClick = { onUnbanUser(report.reportedUserId) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(strings.unbanUserButton)
                                                }
                                            } else {
                                                Button(
                                                    onClick = { onBanFromReport(report, report.reason) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(strings.banUserButton)
                                                }
                                            }
                                            if (report.status == "open") {
                                                OutlinedButton(
                                                    onClick = { onMarkReportReviewed(report.id) },
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(strings.markReviewedButton)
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
        }
    }
}
