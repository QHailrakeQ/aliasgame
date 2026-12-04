package com.aliasgame.app.domain.usecase

import com.aliasgame.app.domain.model.Word
import com.aliasgame.app.domain.repository.WordsRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class EmptyWordPackException : Exception()

/**
 * The words of a pack, for every caller that starts or continues a game.
 *
 * A game cannot be played without words, so an empty pack is reported as
 * [EmptyWordPackException] instead of an empty list. Errors of the repository are returned as
 * a failed [Result]; cancellation is passed on.
 */
class GetWordsUseCase @Inject constructor(
    private val repository: WordsRepository
) {
    suspend operator fun invoke(language: String, packId: String): Result<List<Word>> {
        return try {
            val words = repository.getWords(language, packId)
            if (words.isEmpty()) {
                Result.failure(EmptyWordPackException())
            } else {
                Result.success(words)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
