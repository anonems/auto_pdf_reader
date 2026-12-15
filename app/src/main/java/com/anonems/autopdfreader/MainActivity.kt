package com.anonems.autopdfreader

import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.anonems.autopdfreader.data.AppDatabase
import com.anonems.autopdfreader.data.PdfCacheManager
import com.anonems.autopdfreader.ui.home.HomeScreen
import com.anonems.autopdfreader.ui.home.HomeViewModel
import com.anonems.autopdfreader.ui.reader.ReaderScreen
import com.anonems.autopdfreader.ui.reader.ReaderViewModel
import com.anonems.autopdfreader.ui.theme.AutoPDFReaderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AutoPDFReaderTheme {
                AutoPdfApp()
            }
        }
    }
}

@Composable
fun AutoPdfApp() {
    val context = LocalContext.current
    val navController = rememberNavController()

    // Initialisation unique de la base Room et du gestionnaire de cache
    val database = remember { AppDatabase.getDatabase(context) }
    val cacheManager = remember { PdfCacheManager(context) }

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        // Écran 1 : Liste des PDF récents + sélecteur
        composable("home") {
            val homeViewModel: HomeViewModel = viewModel {
                HomeViewModel(database.pdfDao(), cacheManager)
            }

            HomeScreen(
                viewModel = homeViewModel,
                onOpenPdf = { filePath ->
                    // Encodage sécurisé du chemin pour l'URL de navigation
                    val encodedPath = Base64.encodeToString(
                        filePath.toByteArray(),
                        Base64.URL_SAFE or Base64.NO_WRAP
                    )
                    navController.navigate("reader/$encodedPath")
                }
            )
        }

        // Écran 2 : Lecteur PDF
        composable(
            route = "reader/{encodedPath}",
            arguments = listOf(navArgument("encodedPath") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedPath = backStackEntry.arguments?.getString("encodedPath") ?: ""
            val filePath = remember(encodedPath) {
                String(Base64.decode(encodedPath, Base64.URL_SAFE or Base64.NO_WRAP))
            }

            val readerViewModel: ReaderViewModel = viewModel(key = filePath) {
                ReaderViewModel(database.pdfDao(), filePath)
            }

            ReaderScreen(
                viewModel = readerViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
