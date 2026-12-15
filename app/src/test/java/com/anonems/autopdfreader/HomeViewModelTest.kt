package com.anonems.autopdfreader

import android.content.Context
import com.anonems.autopdfreader.data.PdfCacheManager
import com.anonems.autopdfreader.data.PdfDocument
import com.anonems.autopdfreader.ui.home.HomeUiState
import com.anonems.autopdfreader.ui.home.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var fakeDao: FakePdfDao

    // Contexte factice non utilisé dans ces tests de lecture
    private val dummyCacheManager = object : PdfCacheManager(DummyContext()) {}

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        fakeDao = FakePdfDao()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `quand la base est vide uiState doit etre Empty`() = runTest {
        val viewModel = HomeViewModel(fakeDao, dummyCacheManager)
        assertTrue(viewModel.uiState.value is HomeUiState.Empty)
    }

    @Test
    fun `quand des PDF existent uiState doit etre Success avec la liste`() = runTest {
        fakeDao.upsertPdf(PdfDocument("/cache/doc1.pdf", "Doc 1", lastPage = 2))
        fakeDao.upsertPdf(PdfDocument("/cache/doc2.pdf", "Doc 2", lastPage = 0))

        val viewModel = HomeViewModel(fakeDao, dummyCacheManager)
        val state = viewModel.uiState.value

        assertTrue(state is HomeUiState.Success)
        assertEquals(2, (state as HomeUiState.Success).pdfs.size)
    }
}

// Classe minimale pour satisfaire le constructeur de PdfCacheManager sans Android
private class DummyContext : android.content.ContextWrapper(null)
