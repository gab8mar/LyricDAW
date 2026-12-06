package com.lyricdaw.ui.home

import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.model.VirtualStudioWithMembers
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    windowSizeClass: WindowSizeClass,
    onOpenProject: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    var pendingExportProjectId by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val projectId = pendingExportProjectId
        pendingExportProjectId = null
        if (uri != null && projectId != null) {
            viewModel.onIntent(HomeIntent.ExportProject(projectId, uri))
        }
    }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onIntent(HomeIntent.ImportProject(uri))
        }
    }

    val pickAvatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onIntent(HomeIntent.UpdateProfilePhoto(uri))
        }
    }

    LaunchedEffect(state.pendingOpenProjectId) {
        val targetId = state.pendingOpenProjectId
        if (targetId != null) {
            viewModel.onIntent(HomeIntent.NavigationConsumed)
            onOpenProject(targetId)
        }
    }

    LaunchedEffect(state.message) {
        val msg = state.message
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.onIntent(HomeIntent.MessageShown)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ProfileDrawerSheet(
                profile = state.profile,
                onChangePhoto = { pickAvatarLauncher.launch(arrayOf("image/*")) },
                onEditProfile = {
                    coroutineScope.launch { drawerState.close() }
                    viewModel.onIntent(HomeIntent.OpenEditProfile)
                },
                onImportBackup = {
                    coroutineScope.launch { drawerState.close() }
                    importZipLauncher.launch(
                        arrayOf(
                            "application/zip",
                            "application/octet-stream",
                            "application/x-zip-compressed"
                        )
                    )
                },
                onSignOut = {
                    coroutineScope.launch { drawerState.close() }
                    viewModel.onIntent(HomeIntent.SignOut)
                }
            )
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { coroutineScope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "Abrir menú de perfil"
                            )
                        }
                    },
                    title = {
                        Column {
                            Text("LyricDAW")
                            state.profile?.let { prof ->
                                val rolesLabel = prof.roles.joinToString(" · ") { it.displayName }
                                Text(
                                    text = "@${prof.username} · $rolesLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.onIntent(HomeIntent.OpenInviteDialog) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = "Invitar usuarios a un proyecto/estudio"
                            )
                        }
                    }
                )
            },
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { viewModel.onIntent(HomeIntent.ShowCreateDialog) }
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Nuevo proyecto")
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                StudioFilterRow(
                    studios = state.studios,
                    activeFilter = state.activeFilter,
                    onSelectFilter = { viewModel.onIntent(HomeIntent.SelectFilter(it)) },
                    onCreateStudio = { viewModel.onIntent(HomeIntent.ShowCreateStudioDialog) },
                    onManageStudio = { studioId ->
                        viewModel.onIntent(HomeIntent.OpenManageStudio(studioId))
                    }
                )

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state.isLoading -> {
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        }

                        else -> {
                            val isMultiColumn =
                                windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
                            val sections = buildStudioSections(
                                studios = state.studios,
                                projects = state.projects,
                                filter = state.activeFilter
                            )

                            if (sections.all { it.projects.isEmpty() } && state.projects.isEmpty()) {
                                EmptyHomeState(
                                    onCreateClick = { viewModel.onIntent(HomeIntent.ShowCreateDialog) },
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    sections.forEach { section ->
                                        item(key = "header_${section.id}") {
                                            StudioSectionHeader(
                                                section = section,
                                                onManageMembers = section.studioId?.let { id ->
                                                    { viewModel.onIntent(HomeIntent.OpenManageStudio(id)) }
                                                }
                                            )
                                        }
                                        if (section.projects.isEmpty()) {
                                            item(key = "empty_${section.id}") {
                                                Text(
                                                    text = "Sin proyectos en este espacio todavía.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                                                )
                                            }
                                        } else if (isMultiColumn) {
                                            val chunked = section.projects.chunked(2)
                                            items(
                                                chunked,
                                                key = { row -> row.joinToString("_") { it.id } }
                                            ) { rowProjects ->
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    rowProjects.forEach { project ->
                                                        Box(modifier = Modifier.weight(1f)) {
                                                            ProjectCard(
                                                                project = project,
                                                                onClick = { onOpenProject(project.id) },
                                                                onRename = {
                                                                    viewModel.onIntent(
                                                                        HomeIntent.RequestRename(project)
                                                                    )
                                                                },
                                                                onMove = {
                                                                    viewModel.onIntent(
                                                                        HomeIntent.RequestMove(project)
                                                                    )
                                                                },
                                                                onCopy = {
                                                                    viewModel.onIntent(
                                                                        HomeIntent.RequestCopy(project)
                                                                    )
                                                                },
                                                                onExport = {
                                                                    pendingExportProjectId = project.id
                                                                    val safeTitle = project.title
                                                                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                                                        .ifBlank { "proyecto" }
                                                                    exportLauncher.launch("$safeTitle.zip")
                                                                },
                                                                onDelete = {
                                                                    viewModel.onIntent(
                                                                        HomeIntent.DeleteProject(project.id)
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    }
                                                    if (rowProjects.size == 1) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        } else {
                                            items(section.projects, key = { it.id }) { project ->
                                                ProjectCard(
                                                    project = project,
                                                    onClick = { onOpenProject(project.id) },
                                                    onRename = {
                                                        viewModel.onIntent(HomeIntent.RequestRename(project))
                                                    },
                                                    onMove = {
                                                        viewModel.onIntent(HomeIntent.RequestMove(project))
                                                    },
                                                    onCopy = {
                                                        viewModel.onIntent(HomeIntent.RequestCopy(project))
                                                    },
                                                    onExport = {
                                                        pendingExportProjectId = project.id
                                                        val safeTitle = project.title
                                                            .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                                            .ifBlank { "proyecto" }
                                                        exportLauncher.launch("$safeTitle.zip")
                                                    },
                                                    onDelete = {
                                                        viewModel.onIntent(HomeIntent.DeleteProject(project.id))
                                                    }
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
        }
    }

    if (state.showCreateDialog) {
        val defaultStudioId = (state.activeFilter as? StudioFilter.Studio)?.studioId
        CreateProjectDialog(
            studios = state.studios,
            defaultStudioId = defaultStudioId,
            isCreating = state.isCreatingProject,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissCreateDialog) },
            onCreate = { title, bpm, timeSignature, studioId, audioUri ->
                viewModel.onIntent(
                    HomeIntent.CreateProject(
                        title = title,
                        bpm = bpm,
                        timeSignature = timeSignature,
                        studioId = studioId,
                        optionalAudioUri = audioUri
                    )
                )
            }
        )
    }

    if (state.showCreateStudioDialog) {
        CreateStudioDialog(
            onDismiss = { viewModel.onIntent(HomeIntent.DismissCreateStudioDialog) },
            onCreate = { name -> viewModel.onIntent(HomeIntent.CreateStudio(name)) }
        )
    }

    if (state.showInviteDialog) {
        InviteCollaboratorDialog(
            studios = state.studios,
            defaultStudioId = (state.activeFilter as? StudioFilter.Studio)?.studioId,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissInviteDialog) },
            onInvite = { studioId, newStudioName, username, role ->
                viewModel.onIntent(HomeIntent.InviteUser(studioId, newStudioName, username, role))
            }
        )
    }

    if (state.showEditProfileDialog && state.profile != null) {
        EditProfileDialog(
            profile = state.profile!!,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissEditProfile) },
            onSave = { username, roles ->
                viewModel.onIntent(HomeIntent.UpdateProfile(username, roles))
            }
        )
    }

    val manageStudio = state.studios.firstOrNull { it.studio.id == state.manageStudioId }
    if (manageStudio != null) {
        ManageStudioDialog(
            studioWithMembers = manageStudio,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissManageStudio) },
            onAddMember = { username, role ->
                viewModel.onIntent(HomeIntent.AddStudioMember(manageStudio.studio.id, username, role))
            },
            onRemoveMember = { memberId ->
                viewModel.onIntent(HomeIntent.RemoveStudioMember(memberId))
            },
            onDeleteStudio = {
                viewModel.onIntent(HomeIntent.DeleteStudio(manageStudio.studio.id))
            }
        )
    }

    val renameTarget = state.renameTarget
    if (renameTarget != null) {
        RenameProjectDialog(
            initialTitle = renameTarget.title,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissRenameDialog) },
            onConfirm = { newTitle ->
                viewModel.onIntent(HomeIntent.RenameProject(renameTarget.id, newTitle))
            }
        )
    }

    val moveTarget = state.moveTarget
    if (moveTarget != null) {
        StudioTargetPickerDialog(
            title = "Mover \"${moveTarget.title}\" de estudio",
            confirmLabel = "Mover",
            studios = state.studios,
            initialStudioId = moveTarget.studioId,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissMoveDialog) },
            onConfirm = { targetId ->
                viewModel.onIntent(HomeIntent.MoveProjectToStudio(moveTarget.id, targetId))
            }
        )
    }

    val copyTarget = state.copyTarget
    if (copyTarget != null) {
        StudioTargetPickerDialog(
            title = "Copiar \"${copyTarget.title}\" a:",
            confirmLabel = "Copiar",
            studios = state.studios,
            initialStudioId = copyTarget.studioId,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissCopyDialog) },
            onConfirm = { targetId ->
                viewModel.onIntent(HomeIntent.CopyProjectToStudio(copyTarget.id, targetId))
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileDrawerSheet(
    profile: UserProfile?,
    onChangePhoto: () -> Unit,
    onEditProfile: () -> Unit,
    onImportBackup: () -> Unit,
    onSignOut: () -> Unit
) {
    val avatarBitmap = remember(profile?.avatarPath) {
        profile?.avatarPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }

    ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onChangePhoto)
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap,
                        contentDescription = "Foto de perfil",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val initial = profile?.username?.firstOrNull()?.uppercaseChar()?.toString() ?: "L"
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column {
                Text(
                    text = "@${profile?.username ?: "Usuario"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                profile?.googleEmail?.let { email ->
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            profile?.let { prof ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    prof.roles.forEach { role ->
                        AssistChip(onClick = onEditProfile, label = { Text(role.displayName) })
                    }
                }
            }
        }

        HorizontalDivider()

        NavigationDrawerItem(
            icon = { Icon(Icons.Default.Edit, contentDescription = null) },
            label = { Text("Editar perfil y roles") },
            selected = false,
            onClick = onEditProfile
        )
        NavigationDrawerItem(
            icon = { Icon(Icons.Default.PhotoCamera, contentDescription = null) },
            label = { Text("Cambiar foto de perfil") },
            selected = false,
            onClick = onChangePhoto
        )
        NavigationDrawerItem(
            icon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
            label = { Text("Importar respaldo (.zip)") },
            selected = false,
            onClick = onImportBackup
        )

        Spacer(modifier = Modifier.weight(1f))
        HorizontalDivider()

        NavigationDrawerItem(
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            label = {
                Column {
                    Text(
                        text = "Cerrar sesión / Cambiar cuenta",
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "Tus proyectos locales se mantienen guardados",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            selected = false,
            onClick = onSignOut
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private data class StudioSection(
    val id: String,
    val studioId: String?,
    val title: String,
    val subtitle: String,
    val projects: List<Project>
)

private fun buildStudioSections(
    studios: List<VirtualStudioWithMembers>,
    projects: List<Project>,
    filter: StudioFilter
): List<StudioSection> = when (filter) {
    StudioFilter.All -> {
        val list = mutableListOf<StudioSection>()
        val personalProjects = projects.filter { it.studioId == null }
        list += StudioSection(
            id = "personal",
            studioId = null,
            title = "Personal (Fuera de estudio)",
            subtitle = "Solo visible para ti",
            projects = personalProjects
        )
        studios.forEach { swm ->
            val membersDesc = if (swm.members.isEmpty()) {
                "Sin colaboradores aún"
            } else {
                swm.members.joinToString(", ") { "@${it.username} (${it.role.displayName})" }
            }
            list += StudioSection(
                id = swm.studio.id,
                studioId = swm.studio.id,
                title = swm.studio.name,
                subtitle = membersDesc,
                projects = projects.filter { it.studioId == swm.studio.id }
            )
        }
        list
    }

    StudioFilter.Personal -> listOf(
        StudioSection(
            id = "personal",
            studioId = null,
            title = "Personal (Fuera de estudio)",
            subtitle = "Solo visible para ti",
            projects = projects.filter { it.studioId == null }
        )
    )

    is StudioFilter.Studio -> {
        val swm = studios.firstOrNull { it.studio.id == filter.studioId }
        if (swm == null) {
            emptyList()
        } else {
            val membersDesc = if (swm.members.isEmpty()) {
                "Solo tú (${swm.studio.ownerUsername})"
            } else {
                swm.members.joinToString(", ") { "@${it.username} (${it.role.displayName})" }
            }
            listOf(
                StudioSection(
                    id = swm.studio.id,
                    studioId = swm.studio.id,
                    title = swm.studio.name,
                    subtitle = membersDesc,
                    projects = projects.filter { it.studioId == swm.studio.id }
                )
            )
        }
    }
}

@Composable
private fun StudioFilterRow(
    studios: List<VirtualStudioWithMembers>,
    activeFilter: StudioFilter,
    onSelectFilter: (StudioFilter) -> Unit,
    onCreateStudio: () -> Unit,
    onManageStudio: (String) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        FilterChip(
            selected = activeFilter is StudioFilter.All,
            onClick = { onSelectFilter(StudioFilter.All) },
            label = { Text("Todos") }
        )
        FilterChip(
            selected = activeFilter is StudioFilter.Personal,
            onClick = { onSelectFilter(StudioFilter.Personal) },
            label = { Text("Personal") }
        )
        studios.forEach { swm ->
            val selected = (activeFilter as? StudioFilter.Studio)?.studioId == swm.studio.id
            FilterChip(
                selected = selected,
                onClick = { onSelectFilter(StudioFilter.Studio(swm.studio.id)) },
                label = { Text(swm.studio.name) },
                trailingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = "Gestionar equipo",
                            modifier = Modifier.clickable { onManageStudio(swm.studio.id) }
                        )
                    }
                } else null
            )
        }
        AssistChip(
            onClick = onCreateStudio,
            label = { Text("+ Estudio") }
        )
    }
}

@Composable
private fun StudioSectionHeader(
    section: StudioSection,
    onManageMembers: (() -> Unit)?
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = section.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onManageMembers != null) {
                TextButton(onClick = onManageMembers) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text("Equipo")
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider()
    }
}

@Composable
private fun EmptyHomeState(
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(24.dp)
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Sin proyectos todavía",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Crea un proyecto nuevo (con o sin pista) y empieza a componer",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        TextButton(onClick = onCreateClick) {
            Text("Crear proyecto")
        }
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val formattedDate = remember(project.updatedAt) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(project.updatedAt))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opciones del proyecto"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Mover de estudio") },
                            onClick = {
                                menuExpanded = false
                                onMove()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Copiar a estudio...") },
                            onClick = {
                                menuExpanded = false
                                onCopy()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Renombrar") },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Exportar (.zip)") },
                            onClick = {
                                menuExpanded = false
                                onExport()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar") },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text("${project.bpm} BPM") })
                AssistChip(onClick = {}, label = { Text(project.timeSignature.displayText) })
                project.musicalKey?.let { key ->
                    AssistChip(onClick = {}, label = { Text(key) })
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Modificado: $formattedDate",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateProjectDialog(
    studios: List<VirtualStudioWithMembers>,
    defaultStudioId: String?,
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        bpm: Int,
        timeSignature: TimeSignature,
        studioId: String?,
        audioUri: Uri?
    ) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var bpmSlider by remember { mutableFloatStateOf(Project.DEFAULT_BPM.toFloat()) }
    var selectedSignature by remember { mutableStateOf(TimeSignature.FOUR_FOUR) }
    var selectedStudioId by remember { mutableStateOf(defaultStudioId) }
    var pickedAudioUri by remember { mutableStateOf<Uri?>(null) }
    var pickedAudioName by remember { mutableStateOf<String?>(null) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedAudioUri = uri
            pickedAudioName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) cursor.getString(idx) else null
                        } else null
                    }
            }.getOrNull() ?: "Pista seleccionada"
        }
    }

    val signatures = TimeSignature.SUPPORTED

    AlertDialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        title = { Text("Nuevo proyecto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("¿Para qué estudio es?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = selectedStudioId == null,
                        onClick = { selectedStudioId = null },
                        label = { Text("Personal") }
                    )
                    studios.forEach { swm ->
                        FilterChip(
                            selected = selectedStudioId == swm.studio.id,
                            onClick = { selectedStudioId = swm.studio.id },
                            label = { Text(swm.studio.name) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nombre del proyecto") },
                    placeholder = { Text("Mi nueva canción") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AudioFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pickedAudioName ?: "Pista opcional (puedes ponerla luego)",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (pickedAudioUri != null) {
                            IconButton(onClick = {
                                pickedAudioUri = null
                                pickedAudioName = null
                            }) {
                                Icon(Icons.Default.Clear, contentDescription = "Quitar pista")
                            }
                        } else {
                            TextButton(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                                Text("Elegir")
                            }
                        }
                    }
                }

                if (pickedAudioUri == null) {
                    Column {
                        Text(
                            text = "Tempo inicial: ${bpmSlider.roundToInt()} BPM",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = bpmSlider,
                            onValueChange = { bpmSlider = it },
                            valueRange = Project.BPM_RANGE.first.toFloat()..Project.BPM_RANGE.last.toFloat()
                        )
                    }
                } else {
                    Text(
                        text = "Al crear se detectarán BPM y tono automáticamente.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Column {
                    Text("Compás", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(4.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        signatures.forEachIndexed { index, sig ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = signatures.size
                                ),
                                onClick = { selectedSignature = sig },
                                selected = selectedSignature == sig
                            ) {
                                Text(sig.displayText)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isCreating,
                onClick = {
                    val effectiveTitle = title.trim().ifEmpty { "Sin título" }
                    onCreate(
                        effectiveTitle,
                        bpmSlider.roundToInt(),
                        selectedSignature,
                        selectedStudioId,
                        pickedAudioUri
                    )
                }
            ) {
                if (isCreating) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                } else {
                    Text("Crear y escribir")
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isCreating, onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InviteCollaboratorDialog(
    studios: List<VirtualStudioWithMembers>,
    defaultStudioId: String?,
    onDismiss: () -> Unit,
    onInvite: (studioId: String?, newStudioName: String?, username: String, role: CreatorRole) -> Unit
) {
    var selectedStudioId by remember {
        mutableStateOf(defaultStudioId ?: studios.firstOrNull()?.studio?.id)
    }
    var newStudioName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(CreatorRole.SINGER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invitar colaborador") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Selecciona el estudio o crea uno nuevo para compartir proyectos:",
                    style = MaterialTheme.typography.bodySmall
                )
                if (studios.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        studios.forEach { swm ->
                            FilterChip(
                                selected = selectedStudioId == swm.studio.id,
                                onClick = { selectedStudioId = swm.studio.id },
                                label = { Text(swm.studio.name) }
                            )
                        }
                        FilterChip(
                            selected = selectedStudioId == null,
                            onClick = { selectedStudioId = null },
                            label = { Text("+ Estudio nuevo") }
                        )
                    }
                }
                if (selectedStudioId == null || studios.isEmpty()) {
                    OutlinedTextField(
                        value = newStudioName,
                        onValueChange = { newStudioName = it },
                        label = { Text("Nombre del nuevo estudio") },
                        placeholder = { Text("Estudio Colaborativo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Usuario a invitar") },
                    placeholder = { Text("ej. carlos_prod") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Puesto en el estudio", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CreatorRole.entries.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.displayName) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = username.isNotBlank(),
                onClick = {
                    onInvite(selectedStudioId, newStudioName.trim().ifEmpty { null }, username.trim(), selectedRole)
                }
            ) {
                Text("Invitar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (username: String, roles: Set<CreatorRole>) -> Unit
) {
    var username by remember(profile.username) { mutableStateOf(profile.username) }
    var roles by remember(profile.roles) { mutableStateOf(profile.roles) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar perfil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Nombre de usuario") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Tus roles", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CreatorRole.entries.forEach { role ->
                        val selected = role in roles
                        FilterChip(
                            selected = selected,
                            onClick = {
                                roles = if (selected && roles.size > 1) {
                                    roles - role
                                } else {
                                    roles + role
                                }
                            },
                            label = { Text(role.displayName) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = username.isNotBlank() && roles.isNotEmpty(),
                onClick = { onSave(username.trim(), roles) }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun CreateStudioDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo estudio virtual") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre del estudio") },
                placeholder = { Text("ej. Estudio Norte") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onCreate(name.trim()) }
            ) {
                Text("Crear estudio")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageStudioDialog(
    studioWithMembers: VirtualStudioWithMembers,
    onDismiss: () -> Unit,
    onAddMember: (username: String, role: CreatorRole) -> Unit,
    onRemoveMember: (memberId: String) -> Unit,
    onDeleteStudio: () -> Unit
) {
    var memberUsername by remember { mutableStateOf("") }
    var memberRole by remember { mutableStateOf(CreatorRole.SINGER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Equipo de ${studioWithMembers.studio.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Dueño: @${studioWithMembers.studio.ownerUsername}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = memberUsername,
                    onValueChange = { memberUsername = it },
                    label = { Text("Usuario a añadir") },
                    placeholder = { Text("ej. maria_voz") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CreatorRole.entries.forEach { role ->
                        FilterChip(
                            selected = memberRole == role,
                            onClick = { memberRole = role },
                            label = { Text(role.displayName) }
                        )
                    }
                }
                OutlinedButton(
                    enabled = memberUsername.isNotBlank(),
                    onClick = {
                        onAddMember(memberUsername.trim(), memberRole)
                        memberUsername = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Añadir colaborador")
                }

                if (studioWithMembers.members.isNotEmpty()) {
                    HorizontalDivider()
                    studioWithMembers.members.forEach { member ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "@${member.username} · ${member.role.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onRemoveMember(member.id) }) {
                                Icon(Icons.Default.Clear, contentDescription = "Quitar")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDeleteStudio) {
                Text("Eliminar estudio", color = MaterialTheme.colorScheme.error)
            }
        }
    )
}

@Composable
private fun StudioTargetPickerDialog(
    title: String,
    confirmLabel: String,
    studios: List<VirtualStudioWithMembers>,
    initialStudioId: String?,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var selected by remember { mutableStateOf(initialStudioId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = null }
                        .padding(vertical = 4.dp)
                ) {
                    RadioButton(selected = selected == null, onClick = { selected = null })
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Personal (Fuera de estudio)")
                }
                studios.forEach { swm ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = swm.studio.id }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = selected == swm.studio.id,
                            onClick = { selected = swm.studio.id }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(swm.studio.name)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun RenameProjectDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Renombrar proyecto") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Nuevo título") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { onConfirm(title.trim()) }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
