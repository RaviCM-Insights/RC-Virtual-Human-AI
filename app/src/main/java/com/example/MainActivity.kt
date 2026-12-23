package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromAcademy
import com.example.ui.screens.AcademyHomeScreen
import com.example.ui.screens.BodyLanguageLabScreen
import com.example.ui.screens.ControlCenterScreen
import com.example.ui.screens.MentorsAndCustomizeScreen
import com.example.ui.screens.WorldsAndRoutineScreen
import com.example.ui.theme.RcAcademyTheme
import com.example.viewmodel.VirtualHumanViewModel
import com.example.virtualhuman.data.AcademyRepository
import com.example.virtualhuman.data.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class AcademyTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
) {
    STUDIO("Studio", Icons.Default.Face, "nav_tab_studio"),
    WORLDS("Worlds", Icons.Default.Apartment, "nav_tab_worlds"),
    BODY_LAB("Posture", Icons.Default.AccessibilityNew, "nav_tab_body_lab"),
    MENTORS("Mentors", Icons.Default.Person, "nav_tab_mentors"),
    CONTROL("Control", Icons.Default.Tune, "nav_tab_control"),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure Firebase App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            RcAcademyTheme {
                AcademyAppRoot()
            }
        }
    }
}

@Composable
fun AcademyAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser?.displayName ?: "Learner"
        key(uid) {
            AuthenticatedAcademyShell(
                currentUserId = uid,
                initialDisplayName = displayName,
                onUserSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun AuthenticatedAcademyShell(
    currentUserId: String,
    initialDisplayName: String,
    onUserSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val academyViewModel: VirtualHumanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(
                    appContext.getString(R.string.firestore_database_id)
                )
                VirtualHumanViewModel(
                    repository = AcademyRepository(db),
                    appContext = appContext,
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                )
            }
        },
    )

    var selectedTab by rememberSaveable { mutableStateOf(AcademyTab.STUDIO) }

    BackHandler(enabled = selectedTab != AcademyTab.STUDIO) {
        selectedTab = AcademyTab.STUDIO
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        AcademyTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        AcademyTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                when (selectedTab) {
                    AcademyTab.STUDIO -> AcademyHomeScreen(
                        viewModel = academyViewModel,
                        modifier = Modifier.weight(1f),
                    )
                    AcademyTab.WORLDS -> WorldsAndRoutineScreen(
                        viewModel = academyViewModel,
                        onJumpToStage = { selectedTab = AcademyTab.STUDIO },
                        modifier = Modifier.weight(1f),
                    )
                    AcademyTab.BODY_LAB -> BodyLanguageLabScreen(
                        viewModel = academyViewModel,
                        onJumpToStage = { selectedTab = AcademyTab.STUDIO },
                        modifier = Modifier.weight(1f),
                    )
                    AcademyTab.MENTORS -> MentorsAndCustomizeScreen(
                        viewModel = academyViewModel,
                        onSignOut = {
                            signOutFromAcademy(
                                credentialManager = credentialManager,
                                scope = scope,
                                onSignOutComplete = onUserSignedOut,
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AcademyTab.CONTROL -> ControlCenterScreen(
                        viewModel = academyViewModel,
                        onJumpToStage = { selectedTab = AcademyTab.STUDIO },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
