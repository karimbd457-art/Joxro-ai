package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.jexoraStrings
import com.example.core.util.ImageEncodingUtil
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.FriendLink
import com.example.data.model.PrivateUser
import com.example.ui.components.JexoraAvatar
import com.example.ui.components.JexoraEmptyState
import com.example.ui.components.JexoraGlassCard
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.MessengerViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessengerScreen(
    messengerViewModel: MessengerViewModel,
    communityViewModel: CommunityViewModel,
    currentUser: PrivateUser,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    val context = LocalContext.current

    val conversations by messengerViewModel.conversations.collectAsStateWithLifecycle()
    val friendRequests by messengerViewModel.friendRequests.collectAsStateWithLifecycle()
    val friends by messengerViewModel.friends.collectAsStateWithLifecycle()
    val activeConversationId by messengerViewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessages by messengerViewModel.activeMessages.collectAsStateWithLifecycle()
    val searchResults by messengerViewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by messengerViewModel.isSearching.collectAsStateWithLifecycle()
    val statusMessage by messengerViewModel.statusMessage.collectAsStateWithLifecycle()
    val blockedUsers by communityViewModel.blockedUsers.collectAsStateWithLifecycle()

    val blockedIds = remember(blockedUsers) { blockedUsers.map { it.blockedUid }.toSet() }
    val visibleConversations = remember(conversations, blockedIds) {
        conversations.filter { conv ->
            if (conv.type == "DIRECT") {
                val peer = conv.memberUids.firstOrNull { it != currentUser.userId }
                peer == null || peer !in blockedIds
            } else true
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var peopleQuery by remember { mutableStateOf("") }
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            messengerViewModel.clearStatusMessage()
        }
    }

    val activeConversation = remember(visibleConversations, activeConversationId) {
        visibleConversations.firstOrNull { it.id == activeConversationId }
    }

    if (activeConversation != null) {
        BackHandler { messengerViewModel.openConversation(null) }
        MessengerChatThreadScreen(
            conversation = activeConversation,
            messages = activeMessages,
            friends = friends,
            currentUser = currentUser,
            messengerViewModel = messengerViewModel,
            onBack = { messengerViewModel.openConversation(null) },
            modifier = modifier,
        )
        return
    }

    val incomingPendingCount = remember(friendRequests, currentUser.userId) {
        friendRequests.count { it.toUid == currentUser.userId && it.status == "PENDING" }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = strings.messengerTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            OutlinedButton(
                onClick = { showCreateGroupDialog = true },
                modifier = Modifier.testTag("messenger_new_group_button"),
            ) {
                Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.newGroup)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        ) {
            Text(
                text = strings.noCallsNotice,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.chatsTab, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("messenger_tab_chats"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    val badge = if (incomingPendingCount > 0) " ($incomingPendingCount)" else ""
                    Text("${strings.requestsTab}$badge", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                modifier = Modifier.testTag("messenger_tab_requests"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = {
                    selectedTab = 2
                    if (searchResults.isEmpty()) messengerViewModel.searchPeople(peopleQuery)
                },
                text = { Text(strings.searchPeopleTab, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("messenger_tab_people"),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedTab) {
            0 -> {
                if (visibleConversations.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        JexoraEmptyState(
                            icon = Icons.AutoMirrored.Rounded.Chat,
                            title = strings.chatsTab,
                            subtitle = strings.searchByNameOrId,
                            action = {
                                Button(onClick = { selectedTab = 2 }) {
                                    Text(strings.searchPeopleTab)
                                }
                            },
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(visibleConversations, key = { it.id }) { conv ->
                            val isGroup = conv.type == "GROUP"
                            JexoraGlassCard(
                                onClick = { messengerViewModel.openConversation(conv.id) },
                                contentPadding = PaddingValues(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("conversation_card_${conv.id}"),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isGroup) {
                                        Surface(
                                            color = ext.purpleAccent.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(22.dp),
                                            modifier = Modifier.size(44.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Group, contentDescription = conv.title, tint = ext.purpleAccent)
                                            }
                                        }
                                    } else {
                                        JexoraAvatar(name = conv.title.ifBlank { "Chat" }, photoData = null, size = 44.dp)
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conv.title.ifBlank { "Conversation" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = conv.lastMessage.ifBlank { strings.messageHint },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (isGroup) {
                                        Text(
                                            text = "${conv.memberUids.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.cyanAccent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    val incoming = friendRequests.filter { it.toUid == currentUser.userId && it.status == "PENDING" }
                    if (incoming.isNotEmpty()) {
                        item {
                            Text(
                                text = strings.requestsTab,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(incoming, key = { it.id }) { req ->
                            JexoraGlassCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.fromName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("@${req.fromJexoraId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = { messengerViewModel.respondToRequest(currentUser, req, true) },
                                            modifier = Modifier.testTag("accept_request_${req.id}"),
                                        ) {
                                            Icon(Icons.Rounded.Check, contentDescription = strings.acceptLabel, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.acceptLabel)
                                        }
                                        OutlinedButton(
                                            onClick = { messengerViewModel.respondToRequest(currentUser, req, false) },
                                            modifier = Modifier.testTag("reject_request_${req.id}"),
                                        ) {
                                            Text(strings.rejectLabel)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (friends.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.myFriends,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(friends.filter { it.friendUid !in blockedIds }, key = { it.id }) { friend ->
                            JexoraGlassCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        JexoraAvatar(name = friend.friendName, photoData = friend.friendPhotoData, size = 40.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(friend.friendName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("@${friend.friendJexoraId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            messengerViewModel.startDirectChat(currentUser, friend.friendUid, friend.friendName)
                                        },
                                        modifier = Modifier.testTag("start_chat_${friend.friendUid}"),
                                    ) {
                                        Text(strings.chatsTab)
                                    }
                                }
                            }
                        }
                    }

                    val outgoing = friendRequests.filter { it.fromUid == currentUser.userId }
                    if (outgoing.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.requestSent,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        items(outgoing, key = { it.id }) { req ->
                            JexoraGlassCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(req.toName, style = MaterialTheme.typography.titleSmall)
                                        Text("@${req.toJexoraId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(req.status, style = MaterialTheme.typography.labelMedium, color = ext.cyanAccent)
                                }
                            }
                        }
                    }

                    if (incoming.isEmpty() && friends.isEmpty() && outgoing.isEmpty()) {
                        item {
                            JexoraEmptyState(
                                icon = Icons.Rounded.PersonAdd,
                                title = strings.requestsTab,
                                subtitle = strings.searchByNameOrId,
                            )
                        }
                    }
                }
            }
            else -> {
                Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = peopleQuery,
                            onValueChange = {
                                peopleQuery = it
                                messengerViewModel.searchPeople(it)
                            },
                            placeholder = { Text(strings.searchByNameOrId) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("messenger_people_search"),
                        )
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(searchResults.filter { it.userId !in blockedIds }, key = { it.userId }) { person ->
                            val isAlreadyFriend = friends.any { it.friendUid == person.userId }
                            val pending = friendRequests.any {
                                it.status == "PENDING" &&
                                    ((it.fromUid == currentUser.userId && it.toUid == person.userId) ||
                                        (it.fromUid == person.userId && it.toUid == currentUser.userId))
                            }
                            JexoraGlassCard(contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        JexoraAvatar(name = person.fullName, photoData = person.photoData, size = 44.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(person.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("@${person.jexoraId}", style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                                            if (person.bio.isNotBlank()) {
                                                Text(person.bio, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                    when {
                                        isAlreadyFriend -> {
                                            Button(onClick = {
                                                messengerViewModel.startDirectChat(currentUser, person.userId, person.fullName)
                                            }) {
                                                Text(strings.chatsTab)
                                            }
                                        }
                                        pending -> {
                                            OutlinedButton(onClick = {}, enabled = false) {
                                                Text(strings.requestSent)
                                            }
                                        }
                                        person.allowFriendRequests -> {
                                            Button(onClick = { messengerViewModel.sendFriendRequest(currentUser, person) }) {
                                                Text(strings.sendFriendRequest)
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

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            friends = friends.filter { it.friendUid !in blockedIds },
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { title, members ->
                messengerViewModel.createGroupChat(title, members) {
                    showCreateGroupDialog = false
                }
            },
        )
    }
}

@Composable
private fun MessengerChatThreadScreen(
    conversation: Conversation,
    messages: List<ChatMessage>,
    friends: List<FriendLink>,
    currentUser: PrivateUser,
    messengerViewModel: MessengerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var textInput by remember { mutableStateOf("") }
    var attachedImageData by remember { mutableStateOf<String?>(null) }
    var attachedDocName by remember { mutableStateOf<String?>(null) }
    var attachedDocType by remember { mutableStateOf<String?>(null) }
    var showManageGroup by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageEncodingUtil.decodeBitmapFromUri(context, uri, 640)
                if (bmp != null) {
                    attachedImageData = ImageEncodingUtil.encodeBitmapToDataUri(bmp, 480, 72)
                }
            }
        }
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageEncodingUtil.readDocumentAttachment(context, uri).onSuccess {
                    attachedDocName = it.fileName
                    attachedDocType = it.mimeType
                }
            }
        }
    }

    LaunchedEffect(messages.size, conversation.id, currentUser.readReceipts) {
        messengerViewModel.markConversationRead(conversation.id, messages, currentUser.readReceipts)
    }

    val peerUid = remember(conversation, currentUser.userId) {
        conversation.memberUids.firstOrNull { it != currentUser.userId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_thread_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.cancelLabel)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation.title.ifBlank { "Chat" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (conversation.type == "GROUP") {
                    Text(
                        text = "${conversation.memberUids.size} members",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.cyanAccent,
                    )
                }
            }
            if (conversation.type == "GROUP") {
                IconButton(onClick = { showManageGroup = true }) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = strings.addMembers)
                }
            } else if (peerUid != null) {
                IconButton(onClick = { showBlockDialog = true }) {
                    Icon(Icons.Rounded.Block, contentDescription = strings.blockUser)
                }
            }
        }

        HorizontalDivider()

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 720.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == currentUser.userId
                val msgBitmap = remember(msg.imageData) { ImageEncodingUtil.decodeDataUriToBitmap(msg.imageData) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                ) {
                    Surface(
                        color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.widthIn(max = 310.dp),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (!isMine && conversation.type == "GROUP") {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.cyanAccent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (msgBitmap != null) {
                                Image(
                                    bitmap = msgBitmap.asImageBitmap(),
                                    contentDescription = msg.text.ifBlank { "Image" },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                if (msg.text.isNotBlank()) Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (msg.attachmentName.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.cyanAccent)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(msg.attachmentName, style = MaterialTheme.typography.labelMedium)
                                }
                                if (msg.text.isNotBlank()) Spacer(modifier = Modifier.height(4.dp))
                            }
                            if (msg.text.isNotBlank()) {
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (isMine) {
                                val isRead = msg.deliveryStatus == "READ" || msg.readBy.any { it != currentUser.userId }
                                Row(
                                    modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (isRead || msg.deliveryStatus == "DELIVERED") Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                        contentDescription = msg.deliveryStatus,
                                        tint = if (isRead) ext.cyanAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (attachedImageData != null || attachedDocName != null) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (attachedImageData != null) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Image ready", style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { attachedImageData = null }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
                if (attachedDocName != null) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(attachedDocName.orEmpty(), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            IconButton(onClick = { attachedDocName = null; attachedDocType = null }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) {
                Icon(Icons.Rounded.Image, contentDescription = strings.attachImage)
            }
            IconButton(onClick = { docPicker.launch(arrayOf("*/*")) }) {
                Icon(Icons.Rounded.AttachFile, contentDescription = strings.attachDocument)
            }
            OutlinedTextField(
                value = textInput,
                onValueChange = { textInput = it },
                placeholder = { Text(strings.messageHint) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("messenger_composer_input"),
            )
            IconButton(
                onClick = {
                    val txt = textInput.trim()
                    if (txt.isNotEmpty() || attachedImageData != null || attachedDocName != null) {
                        messengerViewModel.sendMessage(
                            sender = currentUser,
                            conversation = conversation,
                            text = txt,
                            attachmentName = attachedDocName,
                            attachmentType = attachedDocType,
                            imageData = attachedImageData,
                        )
                        textInput = ""
                        attachedImageData = null
                        attachedDocName = null
                        attachedDocType = null
                    }
                },
                modifier = Modifier.testTag("messenger_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = ext.cyanAccent)
            }
        }
    }

    if (showManageGroup) {
        ManageGroupDialog(
            conversation = conversation,
            friends = friends,
            currentUid = currentUser.userId,
            onDismiss = { showManageGroup = false },
            onSave = { newTitle, members ->
                messengerViewModel.updateGroup(conversation.id, newTitle, members)
                showManageGroup = false
            },
            onLeave = {
                messengerViewModel.leaveGroup(conversation)
                showManageGroup = false
            },
        )
    }

    if (showBlockDialog && peerUid != null) {
        AlertDialog(
            onDismissRequest = { showBlockDialog = false },
            title = { Text("${strings.blockUser} & ${strings.reportUser}") },
            text = { Text("Block ${conversation.title} and report this conversation?") },
            confirmButton = {
                Button(onClick = {
                    messengerViewModel.blockAndReportPeer(peerUid, conversation.title, "Blocked from Messenger")
                    showBlockDialog = false
                }) {
                    Text(strings.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockDialog = false }) { Text(strings.cancelLabel) }
            },
        )
    }
}

@Composable
private fun CreateGroupDialog(
    friends: List<FriendLink>,
    onDismiss: () -> Unit,
    onCreate: (String, List<String>) -> Unit,
) {
    val strings = jexoraStrings
    var groupTitle by remember { mutableStateOf("") }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.newGroup, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { groupTitle = it },
                    label = { Text(strings.groupNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_group_name_input"),
                )
                Text(strings.addMembers, style = MaterialTheme.typography.titleSmall)
                if (friends.isEmpty()) {
                    Text(
                        text = "Add friends first to include them in a group.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                        items(friends, key = { it.friendUid }) { f ->
                            val checked = f.friendUid in selectedUids
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedUids = if (it) selectedUids + f.friendUid else selectedUids - f.friendUid
                                    },
                                )
                                Text("${f.friendName} (@${f.friendJexoraId})", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val name = groupTitle.trim().ifEmpty { "JEXORA Group" }
                    onCreate(name, selectedUids.toList())
                },
                modifier = Modifier.testTag("confirm_create_group_button"),
            ) {
                Text(strings.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
        },
    )
}

@Composable
private fun ManageGroupDialog(
    conversation: Conversation,
    friends: List<FriendLink>,
    currentUid: String,
    onDismiss: () -> Unit,
    onSave: (String, List<String>) -> Unit,
    onLeave: () -> Unit,
) {
    val strings = jexoraStrings
    var groupTitle by remember { mutableStateOf(conversation.title) }
    var memberUids by remember { mutableStateOf(conversation.memberUids.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addMembers) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { groupTitle = it },
                    label = { Text(strings.groupNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                friends.forEach { friend ->
                    val included = friend.friendUid in memberUids
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = included,
                            onCheckedChange = {
                                memberUids = if (it) memberUids + friend.friendUid else memberUids - friend.friendUid
                            },
                        )
                        Text(friend.friendName, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                TextButton(onClick = onLeave) {
                    Text("Leave Group", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(groupTitle.trim().ifEmpty { conversation.title }, (memberUids + currentUid).toList()) }) {
                Text(strings.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
        },
    )
}
