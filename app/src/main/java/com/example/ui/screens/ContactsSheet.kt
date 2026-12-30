package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LocalKathaStrings
import com.example.data.ChatInvite
import com.example.data.DirectoryUser
import com.example.ui.components.KathaAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsSheet(
    currentUserId: String,
    directoryUsers: List<DirectoryUser>,
    invites: List<ChatInvite>,
    isPhoneLookupBusy: Boolean = false,
    onSendInvite: (DirectoryUser) -> Unit,
    onOpenAcceptedChat: (ChatInvite, DirectoryUser) -> Unit,
    onRespondInvite: (ChatInvite, Boolean) -> Unit,
    onSavePhoneAndInvite: (String) -> Unit,
    onOpenSavedMessages: () -> Unit,
    onCreateGroup: (title: String, members: List<DirectoryUser>) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalKathaStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var search by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var isGroupMode by remember { mutableStateOf(false) }
    var groupTitle by remember { mutableStateOf("") }
    val selectedMemberIds = remember { mutableStateListOf<String>() }

    val incomingPending = remember(invites, currentUserId) {
        invites.filter { it.toUid == currentUserId && it.isPending() }
    }
    val inviteByPeerUid = remember(invites, currentUserId) {
        invites.mapNotNull { inv ->
            val peer = inv.memberUids.firstOrNull { it != currentUserId }
            if (peer != null) peer to inv else null
        }.toMap()
    }
    val acceptedPeerIds = remember(invites, currentUserId) {
        invites.filter { it.isAccepted() }
            .mapNotNull { it.memberUids.firstOrNull { id -> id != currentUserId } }
            .toSet()
    }

    val matchingUsers = remember(directoryUsers, currentUserId, search, isGroupMode, acceptedPeerIds) {
        val q = search.trim().lowercase().removePrefix("@")
        directoryUsers
            .filter { it.userId != currentUserId && !it.banned }
            .filter { user ->
                if (isGroupMode) acceptedPeerIds.contains(user.userId)
                else q.isEmpty() ||
                    user.username.lowercase().contains(q) ||
                    user.displayName.lowercase().contains(q)
            }
            .sortedBy { it.username.ifBlank { it.displayName }.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 680.dp)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isGroupMode) {
                    IconButton(onClick = { isGroupMode = false }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
                Text(
                    text = if (isGroupMode) strings.newGroupTitle else strings.newChatTitle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            if (isGroupMode) {
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { if (it.length <= 60) groupTitle = it },
                    label = { Text(strings.groupNameHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input")
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = strings.selectMembersHint,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
            } else {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(strings.searchUsernameHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contacts_search_input")
                )
                Spacer(Modifier.height(8.dp))
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isGroupMode) {
                    // Incoming pending invites section
                    if (incomingPending.isNotEmpty()) {
                        item {
                            Text(
                                text = "${strings.pendingInvitesTitle} (${incomingPending.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                            )
                        }
                        items(incomingPending, key = { "inc_${it.id}" }) { inv ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        KathaAvatar(
                                            name = inv.fromName,
                                            photoUrl = inv.fromPhotoUrl,
                                            size = 42.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = inv.fromName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (inv.fromUsername.isNotBlank()) {
                                                Text(
                                                    text = "@${inv.fromUsername}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onRespondInvite(inv, true) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("accept_invite_${inv.id}")
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.acceptButton, style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = { onRespondInvite(inv, false) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("decline_invite_${inv.id}")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.declineButton, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }

                    // Add Contact & Invite by Phone Number
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Phone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = strings.addByPhoneTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = phoneInput,
                                        onValueChange = { raw ->
                                            phoneInput = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                                        },
                                        placeholder = { Text(strings.phoneHint) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("phone_invite_input")
                                    )
                                    Button(
                                        onClick = {
                                            if (phoneInput.isNotBlank()) {
                                                onSavePhoneAndInvite(phoneInput)
                                                phoneInput = ""
                                            }
                                        },
                                        enabled = phoneInput.isNotBlank() && !isPhoneLookupBusy,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("phone_invite_button")
                                    ) {
                                        if (isPhoneLookupBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        } else {
                                            Icon(Icons.Filled.PersonAdd, contentDescription = strings.saveContactAndInvite, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick Actions: Saved Messages & New Group
                    item {
                        QuickActionRow(
                            icon = {
                                KathaAvatar(
                                    name = strings.savedMessagesTitle,
                                    size = 44.dp,
                                    isSelf = true
                                )
                            },
                            title = strings.savedMessagesTitle,
                            subtitle = strings.savedMessagesSubtitle,
                            onClick = onOpenSavedMessages,
                            testTag = "sheet_saved_messages_row"
                        )
                    }
                    item {
                        QuickActionRow(
                            icon = {
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.GroupAdd,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            },
                            title = strings.newGroupTitle,
                            subtitle = strings.groupChatLabel,
                            onClick = { isGroupMode = true },
                            testTag = "sheet_new_group_row"
                        )
                    }
                    item {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                        Text(
                            text = strings.contactsSection,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        Text(
                            text = strings.inviteRequiredNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }

                if (matchingUsers.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = strings.noOtherContacts,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = strings.shareAppHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(matchingUsers, key = { it.userId }) { user ->
                        val isChecked = selectedMemberIds.contains(user.userId)
                        val existingInvite = inviteByPeerUid[user.userId]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isGroupMode) {
                                        if (isChecked) selectedMemberIds.remove(user.userId)
                                        else selectedMemberIds.add(user.userId)
                                    } else {
                                        when {
                                            existingInvite?.isAccepted() == true -> onOpenAcceptedChat(existingInvite, user)
                                            existingInvite?.toUid == currentUserId && existingInvite.isPending() -> onRespondInvite(existingInvite, true)
                                            existingInvite == null || (existingInvite.fromUid == currentUserId && existingInvite.isDeclined()) -> onSendInvite(user)
                                        }
                                    }
                                }
                                .padding(vertical = 10.dp)
                                .testTag("contact_row_${user.userId}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KathaAvatar(
                                name = user.displayName,
                                photoUrl = user.photoUrl,
                                size = 46.dp,
                                online = user.online
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (user.username.isNotBlank()) {
                                    Text(
                                        text = "@${user.username}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = user.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isGroupMode) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            if (!selectedMemberIds.contains(user.userId)) {
                                                selectedMemberIds.add(user.userId)
                                            }
                                        } else {
                                            selectedMemberIds.remove(user.userId)
                                        }
                                    }
                                )
                            } else {
                                when {
                                    existingInvite?.isAccepted() == true -> {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = strings.inviteAcceptedBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    existingInvite?.toUid == currentUserId && existingInvite.isPending() -> {
                                        Button(
                                            onClick = { onRespondInvite(existingInvite, true) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(strings.acceptButton, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    existingInvite?.fromUid == currentUserId && existingInvite.isPending() -> {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Text(
                                                text = strings.inviteSentBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    else -> {
                                        OutlinedButton(
                                            onClick = { onSendInvite(user) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("send_invite_${user.userId}")
                                        ) {
                                            Text(strings.sendInviteButton, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isGroupMode) {
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val chosen = directoryUsers.filter { selectedMemberIds.contains(it.userId) }
                        onCreateGroup(groupTitle, chosen)
                    },
                    enabled = groupTitle.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_group_confirm_button")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(strings.createGroupButton, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
