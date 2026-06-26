package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupWork
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

@Composable
fun SearchResultsSection(query: String, onNavigateToChat: (String, Boolean) -> Unit) {
    var results by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    val db = FirebaseFirestore.getInstance()

    LaunchedEffect(query) {
        if (query.length >= 2) {
            isLoading = true
            try {
                // Search users by username
                val usersSnapshot = db.collection("users")
                    .orderBy("username")
                    .startAt(query)
                    .endAt(query + "\uf8ff")
                    .get()
                    .await()
                
                val foundUsers = usersSnapshot.documents.mapNotNull { doc ->
                    val data = doc.data
                    if (data != null) data.plus("type" to "user") else null
                }
                
                results = foundUsers
            } catch (e: Exception) {
                e.printStackTrace()
                results = emptyList()
            } finally {
                isLoading = false
            }
        } else {
            results = emptyList()
        }
    }

    Column {
        Text(
            text = "SEARCH RESULTS",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else if (results.isEmpty()) {
            Text("No results found for \"$query\"", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (item in results) {
                    val isGroup = item["type"] == "group"
                    val id = item["uid"] as? String ?: item["id"] as? String ?: ""
                    val name = (item["name"] as? String) ?: (item["username"] as? String) ?: "Unknown"
                    val desc = if (isGroup) "Group" else "@${item["username"]}"
                    
                    GroupCard(
                        name = name,
                        members = desc,
                        icon = if (isGroup) Icons.Default.Group else Icons.Default.Person,
                        isPrimary = false,
                        isMember = !isGroup, // If it's a user, they just chat
                        onJoin = {
                            val currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
                            if (isGroup) {
                                // Add to group if not already a member
                                val membersList = item["members"] as? List<String> ?: emptyList()
                                if (!membersList.contains(currentUserId) && currentUserId.isNotEmpty()) {
                                    db.collection("groups").document(id).update(
                                        "members", com.google.firebase.firestore.FieldValue.arrayUnion(currentUserId),
                                        "memberCount", com.google.firebase.firestore.FieldValue.increment(1)
                                    )
                                }
                                onNavigateToChat(id, true)
                            } else {
                                // Create a chat ID for 1-on-1 chat by sorting UIDs to make it consistent
                                val chatId = if (currentUserId < id) "${currentUserId}_$id" else "${id}_$currentUserId"
                                onNavigateToChat(chatId, false)
                            }
                        }
                    )
                }
            }
        }
    }
}


@Composable
fun HomeScreen(
    modifier: Modifier = Modifier, 
    isDarkMode: Boolean = false,
    onThemeChanged: (Boolean) -> Unit = {},
    onLogout: () -> Unit = {}, 
    onNavigateToChat: (String, Boolean) -> Unit = { _, _ -> }
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = { AppBottomNavigation(selectedTab) { selectedTab = it } },
        floatingActionButton = {
            if (selectedTab == 0 || selectedTab == 1) {
                FloatingActionButton(
                    onClick = { showCreateGroupDialog = true },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Icon(Icons.Default.Group, contentDescription = "New Group")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            HeaderSection(
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onLogout = onLogout
            )
            
            if (selectedTab == 2) {
                ProfileSection()
            }
            
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                if (searchQuery.isNotBlank()) {
                    item { SearchResultsSection(searchQuery, onNavigateToChat) }
                } else {
                    if (selectedTab == 0) {
                        item { AllUsersSection(onNavigateToChat) }
                    } else if (selectedTab == 1) {
                        item { SuggestedGroupsSection(onNavigateToChat) }
                    } else if (selectedTab == 3) {
                        item {
                            SettingsSection(isDarkMode, onThemeChanged, onLogout)
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            onDismiss = { showCreateGroupDialog = false },
            onCreate = { groupName ->
                val db = FirebaseFirestore.getInstance()
                val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                if (currentUser != null) {
                    val newGroupRef = db.collection("groups").document()
                    val groupMap = hashMapOf(
                        "id" to newGroupRef.id,
                        "name" to groupName,
                        "type" to "group",
                        "createdBy" to currentUser.uid,
                        "members" to listOf(currentUser.uid),
                        "memberCount" to 1
                    )
                    newGroupRef.set(groupMap)
                        .addOnSuccessListener {
                            showCreateGroupDialog = false
                        }
                }
            }
        )
    }
}

@Composable
fun CreateGroupDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var groupName by remember { mutableStateOf("") }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Group") },
        text = {
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it },
                label = { Text("Group Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { 
                    if (groupName.isNotBlank()) {
                        onCreate(groupName)
                    }
                },
                enabled = groupName.isNotBlank()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeaderSection(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onLogout: () -> Unit = {}
) {
    Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SearchBarBg, CircleShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            TextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { 
                    Text("Search users or groups...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 16.sp) 
                },
                modifier = Modifier.weight(1f),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                singleLine = true
            )
            IconButton(
                onClick = onLogout,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Logout",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
fun ProfileSection() {
    val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
    var displayName by remember { mutableStateOf(user?.displayName ?: "User") }
    var initial by remember { mutableStateOf(displayName.firstOrNull()?.toString()?.uppercase() ?: "U") }
    val email = user?.email ?: "@user"
    var photoUrl by remember { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    val db = FirebaseFirestore.getInstance()
    
    LaunchedEffect(user?.uid) {
        user?.uid?.let { uid ->
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                if (doc.exists()) {
                    photoUrl = doc.getString("photoUrl")
                    doc.getString("name")?.let { 
                        displayName = it
                        initial = it.firstOrNull()?.toString()?.uppercase() ?: "U"
                    }
                }
            }
        }
    }

    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri != null && user != null) {
            isUploading = true
            val storageRef = com.google.firebase.storage.FirebaseStorage.getInstance().reference.child("profiles/${user.uid}.jpg")
            storageRef.putFile(uri).addOnSuccessListener {
                storageRef.downloadUrl.addOnSuccessListener { downloadUri ->
                    val urlString = downloadUri.toString()
                    db.collection("users").document(user.uid).set(mapOf("photoUrl" to urlString), com.google.firebase.firestore.SetOptions.merge())
                    val profileUpdates = com.google.firebase.auth.UserProfileChangeRequest.Builder()
                        .setPhotoUri(downloadUri)
                        .build()
                    user.updateProfile(profileUpdates)
                    photoUrl = urlString
                    isUploading = false
                }.addOnFailureListener {
                    isUploading = false
                }
            }.addOnFailureListener {
                isUploading = false
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    )
                    .clickable { launcher.launch("image/*") },
                contentAlignment = Alignment.Center
            ) {
                if (isUploading) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                } else if (photoUrl != null) {
                    coil.compose.AsyncImage(
                        model = photoUrl,
                        contentDescription = "Profile Photo",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop
                    )
                } else {
                    Text(
                        text = initial,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = displayName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = email,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        }
        OutlinedButton(
            onClick = { launcher.launch("image/*") },
            shape = CircleShape,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            modifier = Modifier.height(36.dp)
        ) {
            Text(
                text = "Change Photo",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
fun SuggestedGroupsSection(onNavigateToChat: (String, Boolean) -> Unit) {
    var groups by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    val db = FirebaseFirestore.getInstance()

    LaunchedEffect(Unit) {
        db.collection("groups")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val loadedGroups = snapshot.documents.mapNotNull { it.data }
                    groups = loadedGroups
                }
            }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ALL GROUPS",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        
        if (groups.isEmpty()) {
            Text("No groups available. Create one!", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (group in groups) {
                    val name = group["name"] as? String ?: "Unnamed Group"
                    val id = group["id"] as? String ?: ""
                    val count = (group["memberCount"] as? Number)?.toInt() ?: 1
                    
                    val currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
                    val membersList = group["members"] as? List<String> ?: emptyList()
                    val isMember = membersList.contains(currentUserId)

                    GroupCard(
                        name = name,
                        members = "$count members",
                        icon = Icons.Default.Group,
                        isPrimary = isMember,
                        isMember = isMember,
                        onJoin = { 
                            if (!isMember && currentUserId.isNotEmpty()) {
                                db.collection("groups").document(id).update(
                                    "members", com.google.firebase.firestore.FieldValue.arrayUnion(currentUserId),
                                    "memberCount", com.google.firebase.firestore.FieldValue.increment(1)
                                )
                            }
                            onNavigateToChat(id, true) 
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun GroupCard(name: String, members: String, icon: androidx.compose.ui.graphics.vector.ImageVector, isPrimary: Boolean, isMember: Boolean = false, onJoin: () -> Unit = {}) {
    val bgColor = if (isPrimary) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
    val iconBgColor = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
    val iconColor = if (isPrimary) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                1.dp, 
                if (isPrimary) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), 
                RoundedCornerShape(16.dp)
            )
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = name,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = name,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = members,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Button(
            onClick = onJoin,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
            modifier = Modifier.height(36.dp).defaultMinSize(minWidth = 72.dp)
        ) {
            Text(if (isMember) "CHAT" else "JOIN", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AllUsersSection(onNavigateToChat: (String, Boolean) -> Unit) {
    var users by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    val db = FirebaseFirestore.getInstance()
    val currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid

    LaunchedEffect(Unit) {
        db.collection("users")
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val loadedUsers = snapshot.documents.mapNotNull { it.data }
                        .filter { it["uid"] != currentUserId } // Exclude self
                    users = loadedUsers
                }
            }
    }

    Column {
        Text(
            text = "ALL USERS",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        
        if (users.isEmpty()) {
            Text("No other users found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (user in users) {
                    val id = user["uid"] as? String ?: ""
                    val name = user["name"] as? String ?: "Unknown"
                    val username = user["username"] as? String ?: ""
                    val initials = if (name.isNotBlank()) name.take(2).uppercase() else "?"
                    
                    ChatItem(
                        initials = initials,
                        name = name,
                        time = "@$username",
                        preview = "Tap to chat",
                        isOnline = true,
                        avatarBg = MaterialTheme.colorScheme.primaryContainer,
                        onClick = {
                            val chatId = if (currentUserId != null && currentUserId < id) "${currentUserId}_$id" else "${id}_${currentUserId}"
                            onNavigateToChat(chatId, false)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ChatItem(
    initials: String, 
    name: String, 
    time: String, 
    preview: String, 
    isOnline: Boolean, 
    avatarBg: Color,
    previewHighlight: Boolean = false,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(avatarBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            if (isOnline) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                        .align(Alignment.BottomEnd)
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .drawBehindBorder()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = name,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = time,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = preview,
                fontSize = 13.sp,
                fontWeight = if (previewHighlight) FontWeight.SemiBold else FontWeight.Normal,
                color = if (previewHighlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SettingsSection(isDarkMode: Boolean, onThemeChanged: (Boolean) -> Unit, onLogout: () -> Unit) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            text = "SETTINGS",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Notifications", fontSize = 16.sp)
                }
                var notificationsEnabled by remember { mutableStateOf(true) }
                Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
            }
        }
        
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, contentDescription = "Theme Settings")
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Dark Mode", fontSize = 16.sp)
                }
                Switch(checked = isDarkMode, onCheckedChange = onThemeChanged)
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).clickable { onLogout() },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(12.dp))
                Text("Logout", fontSize = 16.sp, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// Helper to draw the bottom border on chat items similar to the Tailwind CSS
@Composable
private fun Modifier.drawBehindBorder(): Modifier = this.then(
    Modifier.padding(bottom = 8.dp)
)

@Composable
fun AppBottomNavigation(selectedTab: Int, onTabSelected: (Int) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 0.dp,
        modifier = Modifier.height(80.dp)
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onTabSelected(0) },
            icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Chats") },
            label = { Text("Chats", fontWeight = FontWeight.Medium) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer
            )
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onTabSelected(1) },
            icon = { Icon(Icons.Default.GroupWork, contentDescription = "Groups") },
            label = { Text("Groups", fontWeight = FontWeight.Medium) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer
            )
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onTabSelected(2) },
            icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
            label = { Text("Profile", fontWeight = FontWeight.Medium) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer
            )
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onTabSelected(3) },
            icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
            label = { Text("Settings", fontWeight = FontWeight.Medium) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer
            )
        )
    }
}
