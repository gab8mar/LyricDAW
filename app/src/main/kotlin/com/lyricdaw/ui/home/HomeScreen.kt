package com.lyricdaw.ui.home

import android.content.Intent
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyricdaw.BuildConfig
import com.lyricdaw.R
import com.lyricdaw.core.database.model.CreatorRole
import com.lyricdaw.core.database.model.Project
import com.lyricdaw.core.database.model.TimeSignature
import com.lyricdaw.core.database.model.UserProfile
import com.lyricdaw.core.database.model.VirtualStudioWithMembers
import com.lyricdaw.util.AppUpdater
import com.lyricdaw.util.ShareHelper
import com.lyricdaw.util.UpdateInfo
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
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()

    var pendingZipProjectId by remember { mutableStateOf<String?>(null) }
    var pendingAudioProjectId by remember { mutableStateOf<String?>(null) }
    var pendingMp4ProjectId by remember { mutableStateOf<String?>(null) }
    var pendingMp4ImageUri by remember { mutableStateOf<Uri?>(null) }

    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val pid = pendingZipProjectId
        pendingZipProjectId = null
        if (uri != null && pid != null) {
            viewModel.onIntent(HomeIntent.SaveProjectZipLocal(pid, uri))
        }
    }

    val saveAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val pid = pendingAudioProjectId
        pendingAudioProjectId = null
        if (uri != null && pid != null) {
            viewModel.onIntent(HomeIntent.SaveProjectAudioLocal(pid, uri))
        }
    }

    val saveMp4Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { uri ->
        val pid = pendingMp4ProjectId
        val img = pendingMp4ImageUri
        pendingMp4ProjectId = null
        if (uri != null && pid != null) {
            viewModel.onIntent(HomeIntent.SaveProjectMp4Local(pid, img, uri))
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

    LaunchedEffect(state.pendingShare) {
        val share = state.pendingShare
        if (share != null) {
            val res = ShareHelper.shareFile(
                context = context,
                file = share.file,
                mimeType = share.mimeType,
                chooserTitle = share.chooserTitle
            )
            if (res.isFailure) {
                snackbarHostState.showSnackbar(
                    res.exceptionOrNull()?.message ?: "No se pudo abrir el menú de compartir"
                )
            }
            viewModel.onIntent(HomeIntent.ShareHandled)
        }
    }

    LaunchedEffect(state.pendingOpenProjectId) {
        val targetId = state.pendingOpenProjectId
        if (targetId != null) {
            viewModel.onIntent(HomeIntent.NavigationConsumed)
            onOpenProject(targetId)
        }
    }

    LaunchedEffect(state.pendingInstallApk) {
        val apk = state.pendingInstallApk
        if (apk != null) {
            val installRes = AppUpdater(context).installApk(context, apk)
            if (installRes.isFailure) {
                snackbarHostState.showSnackbar(
                    installRes.exceptionOrNull()?.message ?: "No se pudo abrir el instalador"
                )
            }
            viewModel.onIntent(HomeIntent.InstallApkHandled)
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
                studiosCount = state.studios.size,
                onChangePhoto = { pickAvatarLauncher.launch(arrayOf("image/*")) },
                onEditProfile = {
                    coroutineScope.launch { drawerState.close() }
                    viewModel.onIntent(HomeIntent.OpenEditProfile)
                },
                onOpenStudios = {
                    coroutineScope.launch { drawerState.close() }
                    viewModel.onIntent(HomeIntent.OpenStudiosHub)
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
                onOpenUpdate = {
                    coroutineScope.launch { drawerState.close() }
                    viewModel.onIntent(HomeIntent.OpenUpdateDialog)
                },
                onOpenSupport = {
                    coroutineScope.launch { drawerState.close() }
                    viewModel.onIntent(HomeIntent.OpenSupportDialog)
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
                                                                onShare = {
                                                                    viewModel.onIntent(
                                                                        HomeIntent.RequestShare(project)
                                                                    )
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
                                                    onShare = {
                                                        viewModel.onIntent(HomeIntent.RequestShare(project))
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
            onCreate = { name, isPublic -> viewModel.onIntent(HomeIntent.CreateStudio(name, isPublic)) }
        )
    }

    if (state.showStudiosHubDialog) {
        val personalProjectsCount = state.projects.count { it.studioId == null }
        StudiosHubDialog(
            studios = state.studios,
            personalProjectsCount = personalProjectsCount,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissStudiosHub) },
            onCreateStudio = { name, isPublic ->
                viewModel.onIntent(HomeIntent.CreateStudio(name, isPublic))
            },
            onToggleVisibility = { id, isPublic ->
                viewModel.onIntent(HomeIntent.SetStudioVisibility(id, isPublic))
            },
            onManageMembers = { id ->
                viewModel.onIntent(HomeIntent.DismissStudiosHub)
                viewModel.onIntent(HomeIntent.OpenManageStudio(id))
            },
            onDeleteStudio = { id ->
                viewModel.onIntent(HomeIntent.DeleteStudio(id))
            }
        )
    }

    if (state.showInviteDialog) {
        InviteCollaboratorDialog(
            studios = state.studios.filter { it.studio.isPublic },
            defaultStudioId = (state.activeFilter as? StudioFilter.Studio)?.studioId,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissInviteDialog) },
            onInvite = { studioId, newStudioName, username, role, canEdit ->
                viewModel.onIntent(
                    HomeIntent.InviteUser(studioId, newStudioName, username, role, canEdit)
                )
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
            onToggleVisibility = { isPublic ->
                viewModel.onIntent(HomeIntent.SetStudioVisibility(manageStudio.studio.id, isPublic))
            },
            onAddMember = { username, role, canEdit ->
                viewModel.onIntent(
                    HomeIntent.AddStudioMember(manageStudio.studio.id, username, role, canEdit)
                )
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

    val shareTarget = state.shareTarget
    if (shareTarget != null) {
        val safeTitle = shareTarget.title.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "LyricDAW" }
        HomeProjectShareDialog(
            project = shareTarget,
            isExporting = state.isExporting,
            errorMessage = state.exportError,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissShareDialog) },
            onShareZip = { viewModel.onIntent(HomeIntent.ShareProjectZip(shareTarget.id)) },
            onSaveZipLocal = {
                pendingZipProjectId = shareTarget.id
                saveZipLauncher.launch("$safeTitle.zip")
            },
            onShareAudio = { viewModel.onIntent(HomeIntent.ShareProjectAudio(shareTarget.id)) },
            onSaveAudioLocal = {
                pendingAudioProjectId = shareTarget.id
                saveAudioLauncher.launch("$safeTitle.wav")
            },
            onShareMp4 = { imgUri -> viewModel.onIntent(HomeIntent.ShareProjectMp4(shareTarget.id, imgUri)) },
            onSaveMp4Local = { imgUri ->
                pendingMp4ProjectId = shareTarget.id
                pendingMp4ImageUri = imgUri
                saveMp4Launcher.launch("$safeTitle.mp4")
            }
        )
    }

    if (state.showUpdateDialog) {
        AppUpdateDialog(
            currentVersion = BuildConfig.VERSION_NAME,
            isChecking = state.isCheckingUpdate,
            isDownloading = state.isDownloadingUpdate,
            progress = state.updateProgress,
            updateInfo = state.updateInfo,
            errorMessage = state.updateError,
            onDismiss = { viewModel.onIntent(HomeIntent.DismissUpdateDialog) },
            onRetryCheck = { viewModel.onIntent(HomeIntent.CheckForUpdates) },
            onDownloadAndInstall = { viewModel.onIntent(HomeIntent.DownloadAndInstallUpdate) }
        )
    }

    if (state.showSupportDialog) {
        SupportPatreonDialog(
            onDismiss = { viewModel.onIntent(HomeIntent.DismissSupportDialog) },
            onOpenPatreon = {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.patreon.com/c/gab8mar")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                runCatching { context.startActivity(intent) }
                viewModel.onIntent(HomeIntent.DismissSupportDialog)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileDrawerSheet(
    profile: UserProfile?,
    studiosCount: Int,
    onChangePhoto: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenStudios: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenUpdate: () -> Unit,
    onOpenSupport: () -> Unit,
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
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_studio_dome),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
            },
            label = { Text("Estudios ($studiosCount)") },
            selected = false,
            onClick = onOpenStudios
        )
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
        NavigationDrawerItem(
            icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null) },
            label = { Text("Actualizar") },
            selected = false,
            onClick = onOpenUpdate
        )
        NavigationDrawerItem(
            icon = {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            label = { Text("Apóyame") },
            selected = false,
            onClick = onOpenSupport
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
    val isPublic: Boolean,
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
            isPublic = false,
            title = "Personal (Fuera de estudio)",
            subtitle = "Solo visible para ti",
            projects = personalProjects
        )
        studios.forEach { swm ->
            val visLabel = if (swm.studio.isPublic) "Público" else "Privado"
            val membersDesc = if (!swm.studio.isPublic) {
                "Estudio privado · Solo tú trabajas aquí"
            } else if (swm.members.isEmpty()) {
                "Estudio público · Sin colaboradores aún"
            } else {
                val listText = swm.members.joinToString(", ") {
                    val perm = if (it.canEdit) "Edita" else "Escucha"
                    "@${it.username} (${it.role.displayName} · $perm)"
                }
                "$visLabel · $listText"
            }
            list += StudioSection(
                id = swm.studio.id,
                studioId = swm.studio.id,
                isPublic = swm.studio.isPublic,
                title = "${swm.studio.name} [$visLabel]",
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
            isPublic = false,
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
            val visLabel = if (swm.studio.isPublic) "Público" else "Privado"
            val membersDesc = if (!swm.studio.isPublic) {
                "Privado · Solo tú (${swm.studio.ownerUsername})"
            } else if (swm.members.isEmpty()) {
                "Público · Solo tú (${swm.studio.ownerUsername})"
            } else {
                swm.members.joinToString(", ") {
                    val perm = if (it.canEdit) "Edita" else "Escucha"
                    "@${it.username} (${it.role.displayName} · $perm)"
                }
            }
            listOf(
                StudioSection(
                    id = swm.studio.id,
                    studioId = swm.studio.id,
                    isPublic = swm.studio.isPublic,
                    title = "${swm.studio.name} [$visLabel]",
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
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = { Text("Personal") }
        )
        studios.forEach { swm ->
            val selected = (activeFilter as? StudioFilter.Studio)?.studioId == swm.studio.id
            FilterChip(
                selected = selected,
                onClick = { onSelectFilter(StudioFilter.Studio(swm.studio.id)) },
                leadingIcon = {
                    Icon(
                        imageVector = if (swm.studio.isPublic) Icons.Default.Public else Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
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
                    Text(if (section.isPublic) "Equipo" else "Ajustes")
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
    onShare: () -> Unit,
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
                            text = { Text("Compartir") },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            }
                        )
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

@Composable
private fun HomeProjectShareDialog(
    project: Project,
    isExporting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onShareZip: () -> Unit,
    onSaveZipLocal: () -> Unit,
    onShareAudio: () -> Unit,
    onSaveAudioLocal: () -> Unit,
    onShareMp4: (Uri?) -> Unit,
    onSaveMp4Local: (Uri?) -> Unit
) {
    val context = LocalContext.current
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedImageName by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            selectedImageName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) cursor.getString(idx) else null
                        } else null
                    }
            }.getOrNull() ?: "Imagen seleccionada"
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        title = { Text("Compartir \"${project.title}\"") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (isExporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Preparando archivo para compartir...",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text("Proyecto completo (.zip)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isExporting,
                        onClick = onShareZip,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Compartir ZIP")
                    }
                    OutlinedButton(
                        enabled = !isExporting,
                        onClick = onSaveZipLocal,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar ZIP")
                    }
                }

                HorizontalDivider()

                Text("Mezcla de Audio (.wav)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isExporting,
                        onClick = onShareAudio,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("WhatsApp / Apps")
                    }
                    OutlinedButton(
                        enabled = !isExporting,
                        onClick = onSaveAudioLocal,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar WAV")
                    }
                }

                HorizontalDivider()

                Text("Video (.mp4) con Imagen", style = MaterialTheme.typography.titleSmall)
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
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = selectedImageName ?: "Portada automática (o elige imagen)",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selectedImageUri != null) {
                            IconButton(onClick = {
                                selectedImageUri = null
                                selectedImageName = null
                            }) {
                                Icon(Icons.Default.Clear, contentDescription = "Quitar imagen")
                            }
                        } else {
                            TextButton(
                                enabled = !isExporting,
                                onClick = { imagePicker.launch(arrayOf("image/*")) }
                            ) {
                                Text("Imagen")
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isExporting,
                        onClick = { onShareMp4(selectedImageUri) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Compartir MP4")
                    }
                    OutlinedButton(
                        enabled = !isExporting,
                        onClick = { onSaveMp4Local(selectedImageUri) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Guardar MP4")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isExporting, onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun StudiosHubDialog(
    studios: List<VirtualStudioWithMembers>,
    personalProjectsCount: Int,
    onDismiss: () -> Unit,
    onCreateStudio: (name: String, isPublic: Boolean) -> Unit,
    onToggleVisibility: (studioId: String, isPublic: Boolean) -> Unit,
    onManageMembers: (studioId: String) -> Unit,
    onDeleteStudio: (studioId: String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newIsPublic by remember { mutableStateOf(true) }

    val publicStudios = studios.filter { it.studio.isPublic }
    val privateStudios = studios.filter { !it.studio.isPublic }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_studio_dome),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Text("Gestión de Estudios")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Crear estudio") },
                    placeholder = { Text("ej. Estudio Central") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (newIsPublic) "Público (colaborativo)" else "Privado (solo tú)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Switch(checked = newIsPublic, onCheckedChange = { newIsPublic = it })
                }
                Button(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        onCreateStudio(newName.trim(), newIsPublic)
                        newName = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Crear estudio")
                }

                HorizontalDivider()

                Text(
                    text = "Estudios Públicos (${publicStudios.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (publicStudios.isEmpty()) {
                    Text(
                        text = "Sin estudios públicos. Úsalos para invitar gente a escuchar o editar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    publicStudios.forEach { swm ->
                        StudioHubRow(
                            swm = swm,
                            onToggleVisibility = { onToggleVisibility(swm.studio.id, false) },
                            onManageMembers = { onManageMembers(swm.studio.id) },
                            onDelete = { onDeleteStudio(swm.studio.id) }
                        )
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Estudios Privados (${privateStudios.size + 1})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                // Default Personal space lives inside Estudios Privados
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Personal (Predeterminado)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "Solo tú trabajas aquí · $personalProjectsCount proyecto(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                privateStudios.forEach { swm ->
                    StudioHubRow(
                        swm = swm,
                        onToggleVisibility = { onToggleVisibility(swm.studio.id, true) },
                        onManageMembers = { onManageMembers(swm.studio.id) },
                        onDelete = { onDeleteStudio(swm.studio.id) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun AppUpdateDialog(
    currentVersion: String,
    isChecking: Boolean,
    isDownloading: Boolean,
    progress: Float,
    updateInfo: UpdateInfo?,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onRetryCheck: () -> Unit,
    onDownloadAndInstall: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Actualizar LyricDAW")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Versión instalada: v$currentVersion",
                    style = MaterialTheme.typography.labelLarge
                )

                if (isChecking) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Buscando la última versión en GitHub...")
                    }
                } else if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(onClick = onRetryCheck) {
                        Text("Reintentar")
                    }
                } else if (updateInfo != null) {
                    if (updateInfo.isUpdateAvailable) {
                        Text(
                            text = "¡Nueva versión disponible: ${updateInfo.latestTag}!",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (updateInfo.releaseNotes.isNotBlank()) {
                            Text(
                                text = updateInfo.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isDownloading) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Descargando APK... ${(progress * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall
                            )
                        } else if (updateInfo.apkDownloadUrl != null) {
                            Button(
                                onClick = onDownloadAndInstall,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Descargar e instalar ahora")
                            }
                        }
                    } else {
                        Text(
                            text = "Ya tienes la versión más reciente (${updateInfo.latestTag}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !isDownloading, onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun SupportPatreonDialog(
    onDismiss: () -> Unit,
    onOpenPatreon: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Apoya a LyricDAW")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "LyricDAW nació para que cualquier compositor pueda grabar, escribir y producir sus canciones sin bloqueos de pago ni límites de 3 días.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Es 100% gratuita, abierta y sin servidores de pago. Si te ayuda en tu música, puedes apoyar el desarrollo en Patreon.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onOpenPatreon) {
                Text("Apoyar en Patreon")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun StudioHubRow(
    swm: VirtualStudioWithMembers,
    onToggleVisibility: () -> Unit,
    onManageMembers: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (swm.studio.isPublic) Icons.Default.Public else Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = swm.studio.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = "Eliminar estudio")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                TextButton(onClick = onToggleVisibility, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(if (swm.studio.isPublic) "Hacer privado" else "Hacer público")
                }
                if (swm.studio.isPublic) {
                    TextButton(onClick = onManageMembers, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Equipo (${swm.members.size})")
                    }
                }
            }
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
    onInvite: (
        studioId: String?,
        newStudioName: String?,
        username: String,
        role: CreatorRole,
        canEdit: Boolean
    ) -> Unit
) {
    var selectedStudioId by remember {
        mutableStateOf(
            defaultStudioId?.takeIf { id -> studios.any { it.studio.id == id } }
                ?: studios.firstOrNull()?.studio?.id
        )
    }
    var newStudioName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(CreatorRole.SINGER) }
    var canEdit by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Invitar colaborador") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Solo los estudios públicos permiten invitar colaboradores:",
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
                            label = { Text("+ Estudio público nuevo") }
                        )
                    }
                }
                if (selectedStudioId == null || studios.isEmpty()) {
                    OutlinedTextField(
                        value = newStudioName,
                        onValueChange = { newStudioName = it },
                        label = { Text("Nombre del estudio público") },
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (canEdit) "Permiso: Puede editar proyectos" else "Permiso: Solo escuchar",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Switch(checked = canEdit, onCheckedChange = { canEdit = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = username.isNotBlank(),
                onClick = {
                    onInvite(
                        selectedStudioId,
                        newStudioName.trim().ifEmpty { null },
                        username.trim(),
                        selectedRole,
                        canEdit
                    )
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
    onCreate: (name: String, isPublic: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo estudio virtual") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del estudio") },
                    placeholder = { Text("ej. Estudio Norte") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isPublic) "Estudio Público" else "Estudio Privado",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = if (isPublic) {
                                "Puedes añadir usuarios para escuchar o editar"
                            } else {
                                "Solo tú trabajas aquí"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onCreate(name.trim(), isPublic) }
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
    onToggleVisibility: (Boolean) -> Unit,
    onAddMember: (username: String, role: CreatorRole, canEdit: Boolean) -> Unit,
    onRemoveMember: (memberId: String) -> Unit,
    onDeleteStudio: () -> Unit
) {
    var memberUsername by remember { mutableStateOf("") }
    var memberRole by remember { mutableStateOf(CreatorRole.SINGER) }
    var canEdit by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(studioWithMembers.studio.name) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Dueño: @${studioWithMembers.studio.ownerUsername}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (studioWithMembers.studio.isPublic) "Estudio Público" else "Estudio Privado",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Switch(
                        checked = studioWithMembers.studio.isPublic,
                        onCheckedChange = onToggleVisibility
                    )
                }

                if (studioWithMembers.studio.isPublic) {
                    HorizontalDivider()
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (canEdit) "Puede editar" else "Solo escuchar",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Switch(checked = canEdit, onCheckedChange = { canEdit = it })
                    }
                    OutlinedButton(
                        enabled = memberUsername.isNotBlank(),
                        onClick = {
                            onAddMember(memberUsername.trim(), memberRole, canEdit)
                            memberUsername = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Añadir colaborador")
                    }

                    if (studioWithMembers.members.isNotEmpty()) {
                        HorizontalDivider()
                        studioWithMembers.members.forEach { member ->
                            val perm = if (member.canEdit) "Edita" else "Escucha"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "@${member.username} · ${member.role.displayName} ($perm)",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onRemoveMember(member.id) }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Quitar")
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "En un estudio privado solo tú trabajas. Cambia a Público si quieres invitar a otros usuarios.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
