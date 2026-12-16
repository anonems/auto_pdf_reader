package com.anonems.autopdfreader

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Base64
import android.view.KeyEvent
import android.view.MotionEvent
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

/**
 * Activité principale de l'application (point d'entrée unique).
 * Gère le conteneur Jetpack Compose et intercepte les commandes matérielles
 * de la molette droite du volant (via boîtier Android Auto / Reiio).
 */
class MainActivity : ComponentActivity() {

    // Distance de défilement (en pixels) appliquée à chaque cran de molette
    private val scrollStepPixels = 300f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AutoPDFReaderTheme {
                AutoPdfApp()
            }
        }
    }

    /**
     * Intercepte les événements analogiques et de molette (souris sur émulateur
     * ou encodeur rotatif transmis par le boîtier voiture sur les axes V et H).
     */
    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_SCROLL) {
            val vScroll = ev.getAxisValue(MotionEvent.AXIS_VSCROLL)
            val hScroll = ev.getAxisValue(MotionEvent.AXIS_HSCROLL)
            val wheelScroll = ev.getAxisValue(MotionEvent.AXIS_SCROLL)

            // Sélectionne l'axe actif selon la traduction effectuée par le boîtier
            val delta = when {
                vScroll != 0f -> -vScroll
                hScroll != 0f -> hScroll
                else -> -wheelScroll
            }

            if (delta != 0f) {
                ScrollEventBus.emitScroll(delta * scrollStepPixels)
                return true
            }
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    /**
     * Intercepte les crans de la molette droite lorsqu'ils sont traduits
     * en touches de navigation (flèches directionnelles ou tabulation).
     * La molette gauche (volume) n'est pas interceptée pour garder son rôle natif.
     */
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                // Sens horaire / suivant -> fait descendre le document PDF
                KeyEvent.KEYCODE_DPAD_DOWN,
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_TAB,
                KeyEvent.KEYCODE_NAVIGATE_NEXT -> {
                    ScrollEventBus.emitScroll(scrollStepPixels)
                    return true
                }

                // Sens antihoraire / précédent -> fait remonter le document PDF
                KeyEvent.KEYCODE_DPAD_UP,
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_NAVIGATE_PREVIOUS -> {
                    ScrollEventBus.emitScroll(-scrollStepPixels)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}

/**
 * Composable racine gérant la navigation entre les deux écrans (Home et Reader)
 * ainsi que l'injection des dépendances (Base Room et CacheManager) aux ViewModels.
 */
@Composable
fun AutoPdfApp() {
    val context = LocalContext.current
    val navController = rememberNavController()

    // Initialisation unique des composants de données (couche Model)
    val database = remember { AppDatabase.getDatabase(context) }
    val cacheManager = remember { PdfCacheManager(context) }

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        // Écran 1 : Liste des PDF récents et sélection d'un nouveau fichier
        composable("home") {
            val homeViewModel: HomeViewModel = viewModel {
                HomeViewModel(database.pdfDao(), cacheManager)
            }

            HomeScreen(
                viewModel = homeViewModel,
                onOpenPdf = { filePath ->
                    // Encodage Base64 URL-safe pour transmettre le chemin de fichier
                    // dans la route de navigation sans conflit avec les caractères '/'
                    val encodedPath = Base64.encodeToString(
                        filePath.toByteArray(),
                        Base64.URL_SAFE or Base64.NO_WRAP
                    )
                    navController.navigate("reader/$encodedPath")
                }
            )
        }

        // Écran 2 : Lecteur PDF continu avec reprise automatique de page
        composable(
            route = "reader/{encodedPath}",
            arguments = listOf(navArgument("encodedPath") { type = NavType.StringType })
        ) { backStackEntry ->
            val encodedPath = backStackEntry.arguments?.getString("encodedPath") ?: ""
            val filePath = remember(encodedPath) {
                String(Base64.decode(encodedPath, Base64.URL_SAFE or Base64.NO_WRAP))
            }

            // La clé 'filePath' garantit la création d'un ViewModel distinct par document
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
