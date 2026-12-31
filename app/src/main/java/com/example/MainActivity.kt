package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.firebase.AdminValidators
import com.example.data.firebase.AuthState
import com.example.data.firebase.RoleDestination
import com.example.ui.SwiftDropRoot
import com.example.ui.SwiftDropViewModel
import com.example.ui.admin.AdministratorDashboardScreen
import com.example.ui.admin.AdministratorViewModel
import com.example.ui.owner.OwnerDashboardScreen
import com.example.ui.owner.OwnerViewModel
import com.example.ui.rider.RiderDashboardScreen
import com.example.ui.rider.RiderViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.SwiftDropTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SwiftDropApp
        setContent {
            SwiftDropTheme {
                val authState by app.authManager.authState.collectAsStateWithLifecycle()
                val scope = rememberCoroutineScope()
                var authLoading by remember { mutableStateOf(false) }
                var authError by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(Unit) {
                    if (authState is AuthState.SignedOut) {
                        app.authManager.trySilentGoogleSignIn(this@MainActivity)
                    }
                }

                when (val current = authState) {
                    AuthState.Loading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    AuthState.SignedOut -> {
                        AuthScreen(
                            isLoading = authLoading,
                            errorMessage = authError,
                            onGoogleSignIn = {
                                authLoading = true
                                authError = null
                                scope.launch {
                                    val result = app.authManager.signInWithGoogle(this@MainActivity)
                                    authLoading = false
                                    result.onFailure { err ->
                                        if (err !is GetCredentialCancellationException) {
                                            authError = err.message ?: "Unable to sign in with Google."
                                        }
                                    }
                                }
                            },
                        )
                    }

                    is AuthState.SignedIn -> {
                        val user = current.user
                        key(user.uid) {
                            val profileResult by remember(user.uid) {
                                app.repository.observeUserProfile(user.uid)
                            }.collectAsStateWithLifecycle(initialValue = null)

                            val hasAdminDoc by remember(user.uid) {
                                app.administratorRepository.observeHasAdminDoc(user.uid)
                            }.collectAsStateWithLifecycle(initialValue = false)

                            val firebaseUser = Firebase.auth.currentUser
                            val isTrustedEmailAdmin = AdminValidators.isVerifiedTrustedAdminEmail(
                                email = firebaseUser?.email,
                                emailVerified = firebaseUser?.isEmailVerified == true,
                            )

                            val profile = profileResult?.getOrNull()
                            val destination = AdminValidators.resolveEffectiveDestination(
                                profileRole = profile?.parsedRole,
                                hasTrustedAdminAccess = hasAdminDoc || isTrustedEmailAdmin,
                            )
                            val doSignOut: () -> Unit = {
                                scope.launch { app.authManager.signOut() }
                            }

                            if (profile?.suspended == true && destination != RoleDestination.ADMINISTRATOR) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .windowInsetsPadding(WindowInsets.safeDrawing)
                                        .padding(24.dp),
                                ) {
                                    Text(
                                        text = "Account Suspended",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Contact an administrator to reactivate your SwiftDrop account.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    Button(
                                        onClick = doSignOut,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("suspended_sign_out_button"),
                                    ) {
                                        Text("Sign out")
                                    }
                                }
                            } else when (destination) {
                                RoleDestination.CUSTOMER -> {
                                    val vm: SwiftDropViewModel = viewModel(
                                        key = "cust_${user.uid}",
                                        factory = SwiftDropViewModel.Factory(
                                            repository = app.repository,
                                            currentUser = user,
                                            connectivityObserver = app.connectivityObserver,
                                        ),
                                    )
                                    SwiftDropRoot(
                                        viewModel = vm,
                                        onSignOut = doSignOut,
                                    )
                                }

                                RoleDestination.RESTAURANT_OWNER -> {
                                    val ownerVm: OwnerViewModel = viewModel(
                                        key = "owner_${user.uid}",
                                        factory = OwnerViewModel.Factory(
                                            ownerRepository = app.restaurantOwnerRepository,
                                            swiftDropRepository = app.repository,
                                            currentUser = user,
                                        ),
                                    )
                                    OwnerDashboardScreen(
                                        viewModel = ownerVm,
                                        onSignOut = doSignOut,
                                    )
                                }

                                RoleDestination.DELIVERY_RIDER -> {
                                    val riderVm: RiderViewModel = viewModel(
                                        key = "rider_${user.uid}",
                                        factory = RiderViewModel.Factory(
                                            riderRepository = app.deliveryRiderRepository,
                                            swiftDropRepository = app.repository,
                                            connectivityObserver = app.connectivityObserver,
                                            currentUser = user,
                                        ),
                                    )
                                    RiderDashboardScreen(
                                        viewModel = riderVm,
                                        onSignOut = doSignOut,
                                    )
                                }

                                RoleDestination.ADMINISTRATOR -> {
                                    val adminVm: AdministratorViewModel = viewModel(
                                        key = "admin_${user.uid}",
                                        factory = AdministratorViewModel.Factory(
                                            adminRepository = app.administratorRepository,
                                            swiftDropRepository = app.repository,
                                            connectivityObserver = app.connectivityObserver,
                                            currentUser = user,
                                        ),
                                    )
                                    AdministratorDashboardScreen(
                                        viewModel = adminVm,
                                        onSignOut = doSignOut,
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
