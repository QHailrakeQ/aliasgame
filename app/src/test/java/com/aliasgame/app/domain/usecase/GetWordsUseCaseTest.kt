package com.aliasgame.app.domain.usecase

import com.aliasgame.app.domain.model.Word
import com.aliasgame.app.domain.model.WordPack
import com.aliasgame.app.domain.repository.WordsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class GetWordsUseCaseTest {

    private class FakeWordsRepository(private val load: () -> List<Word>) : WordsRepository {
        var lastRequest: Pair<String, String>? = null
        override suspend fun getWords(language: String, packId: String): List<Word> {
            lastRequest = language to packId
            return load()
        }
        override suspend fun getLanguages() = listOf("EN")
        override suspend fun getPacks(language: String) = emptyList<WordPack>()
    }

    @Test
    fun `returns the words of the requested pack`() = runTest {
        val words = listOf(Word("Cat", "Easy"), Word("Dog", "Easy"))
        val repository = FakeWordsRepository { words }

        val result = GetWordsUseCase(repository)("DE", "Easy")

        assertEquals(words, result.getOrNull())
        assertEquals("DE" to "Easy", repository.lastRequest)
    }

    @Test
    fun `an empty pack is a failure, not an empty game`() = runTest {
        val result = GetWordsUseCase(FakeWordsRepository { emptyList() })("EN", "Easy")

        assertTrue(result.exceptionOrNull() is EmptyWordPackException)
    }

    @Test
    fun `a repository error is returned as a failure`() = runTest {
        val result = GetWordsUseCase(FakeWordsRepository { throw IOException("asset missing") })("EN", "Easy")

        assertTrue(result.exceptionOrNull() is IOException)
    }
}
