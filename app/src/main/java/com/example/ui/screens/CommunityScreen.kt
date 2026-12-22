package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.model.CommunityPost
import com.example.data.model.PostComment
import com.example.data.model.PrivateUser
import com.example.data.model.PublicProfile
import com.example.ui.components.JexoraAnimatedLoader
import com.example.ui.components.JexoraAvatar
import com.example.ui.components.JexoraEmptyState
import com.example.ui.components.JexoraGlassCard
import com.example.ui.components.JexoraGradientButton
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.viewmodel.CommunityFeedState
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.MessengerViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    communityViewModel: CommunityViewModel,
    messengerViewModel: MessengerViewModel,
    currentUser: PrivateUser,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val feedState by communityViewModel.feedState.collectAsStateWithLifecycle()
    val selectedCategory by communityViewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by communityViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedPostId by communityViewModel.selectedPostId.collectAsStateWithLifecycle()
    val comments by communityViewModel.commentsForSelectedPost.collectAsStateWithLifecycle()
    val savedPosts by communityViewModel.savedPosts.collectAsStateWithLifecycle()
    val notifications by communityViewModel.notifications.collectAsStateWithLifecycle()
    val viewedProfile by communityViewModel.viewedProfile.collectAsStateWithLifecycle()
    val statusMessage by communityViewModel.statusMessage.collectAsStateWithLifecycle()

    val friends by messengerViewModel.friends.collectAsStateWithLifecycle()
    val friendRequests by messengerViewModel.friendRequests.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var reportTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val categories = remember {
        listOf("All", "Tech & AI", "Health & Wellness", "Coding", "Education", "Science", "General")
    }
    val savedPostIds = remember(savedPosts) { savedPosts.map { it.postId }.toSet() }
    val unreadNotifsCount = remember(notifications) { notifications.count { it.unread } }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            communityViewModel.clearStatusMessage()
        }
    }

    val selectedPost = remember(feedState, selectedPostId) {
        (feedState as? CommunityFeedState.Ready)?.posts?.firstOrNull { it.id == selectedPostId }
    }

    if (selectedPost != null) {
        BackHandler { communityViewModel.openPost(null) }
        CommunityPostDetailView(
            post = selectedPost,
            comments = comments,
            currentUser = currentUser,
            isSaved = selectedPost.id in savedPostIds,
            onBack = { communityViewModel.openPost(null) },
            onToggleLike = { communityViewModel.toggleLike(selectedPost, currentUser.fullName) },
            onToggleSave = { communityViewModel.toggleSavePost(selectedPost, selectedPost.id in savedPostIds) },
            onViewAuthor = { communityViewModel.loadPublicProfile(selectedPost.authorId) },
            onAddComment = { body, parentId ->
                communityViewModel.addComment(currentUser, selectedPost, body, parentId)
            },
            onMarkSolution = { comment ->
                communityViewModel.markAcceptedSolution(selectedPost, comment)
            },
            onReport = { reportTarget = "POST" to selectedPost.id },
            modifier = modifier,
        )
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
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
                    text = strings.communityTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { showNotificationsSheet = true },
                    modifier = Modifier.testTag("community_notifications_button"),
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotifsCount > 0) {
                                Badge { Text(unreadNotifsCount.toString()) }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Notifications, contentDescription = strings.notificationsTitle)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { communityViewModel.updateSearchQuery(it) },
                placeholder = { Text(strings.searchPostsOrUsers) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { communityViewModel.updateSearchQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = strings.cancelLabel)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("community_search_input"),
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { category ->
                    val label = if (category == "All") strings.categoryAll else category
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { communityViewModel.selectCategory(category) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("community_cat_$category"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (val state = feedState) {
                CommunityFeedState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        JexoraAnimatedLoader(label = strings.loadingLabel)
                    }
                }
                is CommunityFeedState.Error -> {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                is CommunityFeedState.Ready -> {
                    if (state.posts.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            JexoraEmptyState(
                                icon = Icons.Rounded.Forum,
                                title = strings.communityTitle,
                                subtitle = strings.postBodyLabel,
                                action = {
                                    JexoraGradientButton(
                                        text = strings.createPost,
                                        icon = Icons.Rounded.Add,
                                        testTag = "community_empty_create_button",
                                        onClick = { showCreateDialog = true },
                                    )
                                },
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                            contentPadding = PaddingValues(bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.posts, key = { it.id }) { post ->
                                CommunityPostCard(
                                    post = post,
                                    isSaved = post.id in savedPostIds,
                                    onOpenPost = { communityViewModel.openPost(post.id) },
                                    onViewAuthor = { communityViewModel.loadPublicProfile(post.authorId) },
                                    onToggleLike = { communityViewModel.toggleLike(post, currentUser.fullName) },
                                    onToggleSave = { communityViewModel.toggleSavePost(post, post.id in savedPostIds) },
                                    onReport = { reportTarget = "POST" to post.id },
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = ext.electricBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("community_new_post_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = strings.createPost)
        }
    }

    if (showCreateDialog) {
        CreatePostDialog(
            categories = categories.filter { it != "All" },
            onDismiss = { showCreateDialog = false },
            onPublish = { title, body, category, imageData, docName ->
                communityViewModel.createPost(
                    user = currentUser,
                    title = title,
                    body = body,
                    category = category,
                    imageData = imageData,
                    documentName = docName,
                    onSuccess = { showCreateDialog = false },
                )
            },
        )
    }

    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .heightIn(max = 420.dp),
            ) {
                Text(
                    text = strings.notificationsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (notifications.isEmpty()) {
                    Text(
                        text = strings.loadingLabel.take(0).ifEmpty { "No notifications yet." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 24.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            JexoraGlassCard(
                                onClick = {
                                    if (notif.unread) communityViewModel.markNotificationRead(notif.id)
                                    if (notif.refId.isNotBlank() && notif.type != "FRIEND_REQUEST") {
                                        communityViewModel.openPost(notif.refId)
                                        showNotificationsSheet = false
                                    }
                                },
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = notif.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (notif.unread) FontWeight.Bold else FontWeight.Medium,
                                        )
                                        if (notif.body.isNotBlank()) {
                                            Text(
                                                text = notif.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (notif.unread) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(ext.cyanAccent)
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

    viewedProfile?.let { profile ->
        PublicProfileSheet(
            profile = profile,
            currentUser = currentUser,
            isFriend = friends.any { it.friendUid == profile.userId },
            hasPendingRequest = friendRequests.any {
                it.status == "PENDING" &&
                    ((it.fromUid == currentUser.userId && it.toUid == profile.userId) ||
                        (it.fromUid == profile.userId && it.toUid == currentUser.userId))
            },
            onDismiss = { communityViewModel.clearViewedProfile() },
            onAddFriend = { messengerViewModel.sendFriendRequest(currentUser, profile) },
            onBlock = { communityViewModel.blockUser(profile.userId, profile.fullName) },
            onReport = {
                communityViewModel.clearViewedProfile()
                reportTarget = "USER" to profile.userId
            },
        )
    }

    reportTarget?.let { (targetType, targetId) ->
        ReportContentDialog(
            onDismiss = { reportTarget = null },
            onSubmit = { reason ->
                communityViewModel.reportContent(targetType, targetId, reason)
                reportTarget = null
            },
        )
    }
}

@Composable
private fun CommunityPostCard(
    post: CommunityPost,
    isSaved: Boolean,
    onOpenPost: () -> Unit,
    onViewAuthor: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onReport: () -> Unit,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    val postBitmap = remember(post.imageData) { ImageEncodingUtil.decodeDataUriToBitmap(post.imageData) }

    JexoraGlassCard(
        onClick = onOpenPost,
        modifier = Modifier.fillMaxWidth().testTag("community_post_${post.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onViewAuthor),
            ) {
                JexoraAvatar(
                    name = post.authorName,
                    photoData = post.authorPhotoData,
                    size = 40.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = post.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "@${post.authorJexoraId} • ${post.category}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (post.acceptedCommentId.isNotBlank()) {
                Surface(
                    color = ext.verifiedGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Verified,
                            contentDescription = strings.acceptedSolution,
                            tint = ext.verifiedGreen,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.acceptedSolution,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.verifiedGreen,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = strings.savePost,
                    tint = if (isSaved) ext.cyanAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = post.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = post.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )

        if (postBitmap != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Image(
                bitmap = postBitmap.asImageBitmap(),
                contentDescription = post.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
        }

        if (post.documentName.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.cyanAccent)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(post.documentName, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onToggleLike) {
                    Icon(
                        imageVector = if (post.likesCount > 0) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (post.likesCount > 0) ext.purpleAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${post.likesCount}")
                }
                TextButton(onClick = onOpenPost) {
                    Icon(Icons.Rounded.Forum, contentDescription = "Comments", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("${post.commentsCount}")
                }
            }
            IconButton(onClick = onReport) {
                Icon(
                    Icons.Rounded.Flag,
                    contentDescription = strings.reportUser,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun CommunityPostDetailView(
    post: CommunityPost,
    comments: List<PostComment>,
    currentUser: PrivateUser,
    isSaved: Boolean,
    onBack: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onViewAuthor: () -> Unit,
    onAddComment: (String, String?) -> Unit,
    onMarkSolution: (PostComment) -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    var commentText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<PostComment?>(null) }

    val topComments = remember(comments) { comments.filter { it.parentCommentId.isBlank() } }
    val repliesByParent = remember(comments) {
        comments.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }
    }
    val postBitmap = remember(post.imageData) { ImageEncodingUtil.decodeDataUriToBitmap(post.imageData) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("post_detail_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.cancelLabel)
            }
            Text(
                text = post.category,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onToggleSave) {
                Icon(
                    if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = strings.savePost,
                    tint = if (isSaved) ext.cyanAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onReport) {
                Icon(Icons.Rounded.Flag, contentDescription = strings.reportUser)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 720.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable(onClick = onViewAuthor),
                    ) {
                        JexoraAvatar(name = post.authorName, photoData = post.authorPhotoData, size = 42.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(post.authorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("@${post.authorJexoraId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(post.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(post.body, style = MaterialTheme.typography.bodyLarge)
                    if (postBitmap != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Image(
                            bitmap = postBitmap.asImageBitmap(),
                            contentDescription = post.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).clip(RoundedCornerShape(14.dp)),
                        )
                    }
                    if (post.documentName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Document: ${post.documentName}", style = MaterialTheme.typography.labelMedium, color = ext.cyanAccent)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onToggleLike) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${post.likesCount}")
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("${post.commentsCount} answers", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            items(topComments, key = { it.id }) { comment ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CommentCard(
                        comment = comment,
                        isPostAuthor = post.authorId == currentUser.userId,
                        onReply = { replyingTo = comment },
                        onMarkSolution = { onMarkSolution(comment) },
                        onViewAuthor = { communityViewModelLoadPlaceholder(comment.authorId, onViewAuthor) },
                    )
                    val replies = repliesByParent[comment.id].orEmpty()
                    replies.forEach { reply ->
                        CommentCard(
                            comment = reply,
                            isPostAuthor = post.authorId == currentUser.userId,
                            isReply = true,
                            onReply = { replyingTo = comment },
                            onMarkSolution = { onMarkSolution(reply) },
                            onViewAuthor = { },
                        )
                    }
                }
            }
        }

        if (replyingTo != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).padding(vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${strings.replyLabel}: @${replyingTo?.authorJexoraId}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    IconButton(onClick = { replyingTo = null }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.cancelLabel, modifier = Modifier.size(16.dp))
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = commentText,
                onValueChange = { commentText = it },
                placeholder = { Text(strings.writeCommentHint) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("post_comment_input"),
            )
            IconButton(
                onClick = {
                    val trimmed = commentText.trim()
                    if (trimmed.isNotEmpty()) {
                        onAddComment(trimmed, replyingTo?.id)
                        commentText = ""
                        replyingTo = null
                    }
                },
                modifier = Modifier.testTag("post_comment_send"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = strings.replyLabel, tint = ext.cyanAccent)
            }
        }
    }
}

private fun communityViewModelLoadPlaceholder(authorId: String, onViewAuthor: () -> Unit) {
    if (authorId.isNotBlank()) onViewAuthor()
}

@Composable
private fun CommentCard(
    comment: PostComment,
    isPostAuthor: Boolean,
    isReply: Boolean = false,
    onReply: () -> Unit,
    onMarkSolution: () -> Unit,
    onViewAuthor: () -> Unit,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    JexoraGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 24.dp else 0.dp),
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.clickable(onClick = onViewAuthor)) {
                Text(comment.authorName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text("@${comment.authorJexoraId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (comment.acceptedSolution) {
                Surface(
                    color = ext.verifiedGreen.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = strings.acceptedSolution, tint = ext.verifiedGreen, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.acceptedSolution, style = MaterialTheme.typography.labelSmall, color = ext.verifiedGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(comment.body, style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!isReply) {
                TextButton(onClick = onReply) {
                    Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.replyLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (isPostAuthor && !comment.acceptedSolution) {
                TextButton(
                    onClick = onMarkSolution,
                    modifier = Modifier.testTag("mark_solution_${comment.id}"),
                ) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = ext.verifiedGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.markAcceptedSolution, color = ext.verifiedGreen, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun CreatePostDialog(
    categories: List<String>,
    onDismiss: () -> Unit,
    onPublish: (String, String, String, String?, String?) -> Unit,
) {
    val strings = jexoraStrings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(categories.firstOrNull() ?: "General") }
    var encodedImage by remember { mutableStateOf<String?>(null) }
    var docName by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageEncodingUtil.decodeBitmapFromUri(context, uri, 640)
                if (bmp != null) {
                    encodedImage = ImageEncodingUtil.encodeBitmapToDataUri(bmp, 480, 72)
                }
            }
        }
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                ImageEncodingUtil.readDocumentAttachment(context, uri).onSuccess {
                    docName = it.fileName
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.createPost, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorText = null },
                    label = { Text(strings.postTitleLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_post_title"),
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it; errorText = null },
                    label = { Text(strings.postBodyLabel) },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("create_post_body"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (encodedImage != null) "Image ✓" else strings.attachImage)
                    }
                    OutlinedButton(onClick = { docPicker.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(docName ?: strings.attachDocument, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (errorText != null) {
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty() || body.trim().isEmpty()) {
                        errorText = "Please enter both a title and problem description."
                    } else {
                        onPublish(title.trim(), body.trim(), selectedCategory, encodedImage, docName)
                    }
                },
                modifier = Modifier.testTag("publish_post_button"),
            ) {
                Text(strings.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PublicProfileSheet(
    profile: PublicProfile,
    currentUser: PrivateUser,
    isFriend: Boolean,
    hasPendingRequest: Boolean,
    onDismiss: () -> Unit,
    onAddFriend: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
) {
    val strings = jexoraStrings
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            JexoraAvatar(name = profile.fullName, photoData = profile.photoData, size = 72.dp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(profile.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("@${profile.jexoraId}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (profile.bio.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(profile.bio, style = MaterialTheme.typography.bodyMedium)
            }
            if (profile.userId != currentUser.userId) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!isFriend && profile.allowFriendRequests) {
                        Button(
                            onClick = onAddFriend,
                            enabled = !hasPendingRequest,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (hasPendingRequest) strings.requestSent else strings.sendFriendRequest)
                        }
                    }
                    OutlinedButton(onClick = onBlock, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.blockUser)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onReport) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.reportUser)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ReportContentDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val strings = jexoraStrings
    val reasons = listOf("Spam or misleading", "Harassment or abuse", "Unsafe medical advice", "Inappropriate content")
    var selected by remember { mutableStateOf(reasons.first()) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.reportUser) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                reasons.forEach { r ->
                    FilterChip(
                        selected = selected == r,
                        onClick = { selected = r },
                        label = { Text(r) },
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Optional details...") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(if (notes.isBlank()) selected else "$selected: ${notes.trim()}") }) {
                Text(strings.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
        },
    )
}
