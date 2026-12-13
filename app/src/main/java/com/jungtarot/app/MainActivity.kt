package com.jungtarot.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jungtarot.app.auth.AuthRepository
import com.jungtarot.app.ui.about.AboutScreen
import com.jungtarot.app.ui.about.AboutViewModel
import com.jungtarot.app.ui.about.LicensesScreen
import com.jungtarot.app.ui.about.PrivacyScreen
import com.jungtarot.app.ui.auth.AuthUiState
import com.jungtarot.app.ui.auth.AuthViewModel
import com.jungtarot.app.ui.auth.LoginScreen
import com.jungtarot.app.ui.blog.ArticleScreen
import com.jungtarot.app.ui.blog.ArticleViewModel
import com.jungtarot.app.ui.blog.BlogScreen
import com.jungtarot.app.ui.blog.BlogViewModel
import com.jungtarot.app.ui.home.HomeEvent
import com.jungtarot.app.ui.home.HomeScreen
import com.jungtarot.app.ui.home.HomeViewModel
import com.jungtarot.app.ui.more.MoreScreen
import com.jungtarot.app.ui.result.ResultScreen
import com.jungtarot.app.ui.theme.TarotTheme

private const val ROUTE_HOME = "home"
private const val ROUTE_RESULT = "result"
private const val ROUTE_MORE = "more"
private const val ROUTE_LOGIN = "login"
private const val ROUTE_BLOG = "blog"
private const val ROUTE_ARTICLE = "article/{slug}"
private const val ROUTE_ABOUT = "about"
private const val ROUTE_PRIVACY = "privacy"
private const val ROUTE_LICENSES = "licenses"

private fun articleRoute(slug: String) = "article/$slug"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val authRepository = AuthRepository(applicationContext)
        setContent {
            TarotTheme {
                val authViewModel: AuthViewModel = viewModel(
                    factory = object : ViewModelProvider.Factory {
                        @Suppress("UNCHECKED_CAST")
                        override fun <T : ViewModel> create(modelClass: Class<T>): T =
                            AuthViewModel(authRepository) as T
                    }
                )
                val authState by authViewModel.state.collectAsState()
                val session = authState.session

                when {
                    authState.isRestoring -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                    session == null -> {
                        val context = LocalContext.current
                        PublicNavHost(
                            onSignIn = { authViewModel.signIn(context) },
                            authState = authState
                        )
                    }
                    else -> TarotApp(
                        accessToken = session.accessToken,
                        tokenProvider = authRepository::freshAccessToken,
                        onSignOut = authViewModel::signOut
                    )
                }
            }
        }
    }
}

@Composable
private fun PublicNavHost(
    authState: AuthUiState,
    onSignIn: () -> Unit
) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = ROUTE_LOGIN) {
        composable(ROUTE_LOGIN) {
            LoginScreen(
                state = authState,
                onSignIn = onSignIn,
                onOpenBlog = { navController.navigate(ROUTE_BLOG) }
            )
        }
        composable(ROUTE_BLOG) {
            val blogViewModel: BlogViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        BlogViewModel() as T
                }
            )
            val blogState by blogViewModel.state.collectAsState()

            BlogScreen(
                state = blogState,
                onBack = { navController.popBackStack() },
                onOpenArticle = { slug -> navController.navigate(articleRoute(slug)) },
                onRetry = blogViewModel::load
            )
        }
        composable(
            route = ROUTE_ARTICLE,
            arguments = listOf(navArgument("slug") { type = NavType.StringType })
        ) { backStackEntry ->
            val slug = backStackEntry.arguments?.getString("slug").orEmpty()
            val articleViewModel: ArticleViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        ArticleViewModel(slug = slug) as T
                }
            )
            val articleState by articleViewModel.state.collectAsState()

            ArticleScreen(
                state = articleState,
                onBack = { navController.popBackStack() },
                onRetry = articleViewModel::load
            )
        }
    }
}

@Composable
private fun TarotApp(
    accessToken: String,
    tokenProvider: suspend () -> String?,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val viewModel: HomeViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                HomeViewModel(tokenProvider = tokenProvider) as T
        }
    )
    val state by viewModel.state.collectAsState()
    val currentReading = viewModel.currentReading.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.event) {
        when (val event = state.event) {
            is HomeEvent.Error -> snackbarHostState.showSnackbar(event.message)
            is HomeEvent.ReadingReady -> navController.navigate(ROUTE_RESULT)
            null -> Unit
        }
        if (state.event != null) viewModel.onReadingConsumed()
    }

    NavHost(navController = navController, startDestination = ROUTE_HOME) {
        composable(ROUTE_HOME) {
            HomeScreen(
                state = state,
                onSpreadSelected = viewModel::onSpreadSelected,
                onCardSelected = viewModel::onCardSelected,
                onCardRemoved = viewModel::onCardRemoved,
                onRandomSelection = viewModel::onRandomSelection,
                onShuffleDeck = viewModel::onShuffleDeck,
                onResetDeck = viewModel::onResetDeck,
                onRunReading = { viewModel.runReading(accessToken) },
                onOpenMore = { navController.navigate(ROUTE_MORE) },
                onSignOut = onSignOut,
                snackbarHostState = snackbarHostState
            )
        }
        composable(ROUTE_RESULT) {
            val reading = currentReading.value
            if (reading != null) {
                ResultScreen(
                    reading = reading,
                    onBack = { navController.popBackStack() },
                    onRestart = {
                        viewModel.onResetDeck()
                        navController.popBackStack()
                    }
                )
            }
        }
        composable(ROUTE_MORE) {
            MoreScreen(
                onBack = { navController.popBackStack() },
                onOpenBlog = { navController.navigate(ROUTE_BLOG) },
                onOpenAbout = { navController.navigate(ROUTE_ABOUT) }
            )
        }
        composable(ROUTE_BLOG) {
            val blogViewModel: BlogViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        BlogViewModel(tokenProvider = tokenProvider) as T
                }
            )
            val blogState by blogViewModel.state.collectAsState()

            BlogScreen(
                state = blogState,
                onBack = { navController.popBackStack() },
                onOpenArticle = { slug -> navController.navigate(articleRoute(slug)) },
                onRetry = blogViewModel::load
            )
        }
        composable(
            route = ROUTE_ARTICLE,
            arguments = listOf(navArgument("slug") { type = NavType.StringType })
        ) { backStackEntry ->
            val slug = backStackEntry.arguments?.getString("slug").orEmpty()
            val articleViewModel: ArticleViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        ArticleViewModel(slug = slug, tokenProvider = tokenProvider) as T
                }
            )
            val articleState by articleViewModel.state.collectAsState()

            ArticleScreen(
                state = articleState,
                onBack = { navController.popBackStack() },
                onRetry = articleViewModel::load
            )
        }
        composable(ROUTE_ABOUT) {
            val aboutViewModel: AboutViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        AboutViewModel(tokenProvider = tokenProvider) as T
                }
            )
            val aboutState by aboutViewModel.state.collectAsState()

            LaunchedEffect(aboutState.accountDeleted) {
                if (aboutState.accountDeleted) onSignOut()
            }

            AboutScreen(
                state = aboutState,
                onBack = { navController.popBackStack() },
                onOpenPrivacy = { navController.navigate(ROUTE_PRIVACY) },
                onOpenLicenses = { navController.navigate(ROUTE_LICENSES) },
                onDeleteAccount = aboutViewModel::deleteAccount
            )
        }
        composable(ROUTE_PRIVACY) {
            PrivacyScreen(onBack = { navController.popBackStack() })
        }
        composable(ROUTE_LICENSES) {
            LicensesScreen(onBack = { navController.popBackStack() })
        }
    }
}
