package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.KhataDatabase
import com.example.data.remote.FirestoreSyncService
import com.example.data.repository.KhataRepository
import com.example.ui.KhataAppScaffold
import com.example.ui.KhataViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutMerchant
import com.example.ui.theme.KhataFlowTheme
import com.example.util.AppLanguage
import com.example.util.ConnectivityMonitor
import com.example.util.LanguagePreferences
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.stringsFor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KhataFlowTheme {
                KhataAppContent()
            }
        }
    }
}

@Composable
fun KhataAppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val selectedLanguage by remember(context) {
        LanguagePreferences.observeLanguage(context)
    }.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val appStrings = remember(selectedLanguage) { stringsFor(selectedLanguage) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides selectedLanguage,
        LocalAppStrings provides appStrings
    ) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        } else {
            val uid = user.uid
            val userEmail = user.email.orEmpty()
            val displayName = user.displayName.orEmpty().ifBlank { "Merchant" }

            key(uid) {
                val viewModel: KhataViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val firestore = FirebaseFirestore.getInstance(databaseId)
                            val db = KhataDatabase.getInstance(app)
                            val repository = KhataRepository(
                                dao = db.khataDao(),
                                syncService = FirestoreSyncService(firestore)
                            )
                            val connectivityMonitor = ConnectivityMonitor(app)
                            KhataViewModel(
                                repository = repository,
                                connectivityMonitor = connectivityMonitor,
                                currentUserId = uid,
                                defaultOwnerName = displayName
                            )
                        }
                    }
                )

                KhataAppScaffold(
                    viewModel = viewModel,
                    userEmail = userEmail,
                    defaultOwnerName = displayName,
                    onSelectLanguage = { lang ->
                        scope.launch {
                            LanguagePreferences.setLanguage(context, lang)
                        }
                    },
                    onSignOut = {
                        signOutMerchant(credentialManager = credentialManager, scope = scope)
                    }
                )
            }
        }
    }
}
