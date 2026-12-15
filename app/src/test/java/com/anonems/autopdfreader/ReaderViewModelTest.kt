package com.anonems.autopdfreader

import com.anonems.autopdfreader.ui.reader.ReaderUiState
import com.anonems.autopdfreader.ui.reader.ReaderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var fakeDao: FakePdfDao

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
    fun `si le fichier PDF est introuvable uiState doit passer en Error`() = runTest {
        val viewModel = ReaderViewModel(fakeDao, "/chemin/inexistant/test.pdf")
        assertTrue(viewModel.uiState.value is ReaderUiState.Error)
    }
}
