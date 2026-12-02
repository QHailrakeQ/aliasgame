package com.aliasgame.app.domain.model

/**
 * Immutable view of a game session at one moment, produced by the game engine.
 */
data class GameState(
    val phase: GamePhase,
    val currentTeam: Team,
    val currentWord: Word?,
    /** Points earned by [currentTeam] in the current turn (not yet added to its score). */
    val turnScore: Int,
    /** Exact remaining time of the turn; whole seconds are in [secondsRemaining]. */
    val timeRemainingMillis: Long,
    /** Length of a turn in seconds. */
    val roundTime: Long,
    val teams: List<Team>,
    val roundResults: List<RoundResult>,
    /** Non-empty only in [GamePhase.FINISHED]; more than one team means a draw. */
    val winners: List<Team>
) {
    /** The remaining time in whole seconds, as the countdown shows it. */
    val secondsRemaining: Long
        get() = countdownSeconds(timeRemainingMillis)
}

/** Milliseconds per second of the turn countdown. */
const val MILLIS_PER_SECOND = 1000L

/**
 * [millis] as whole countdown seconds, rounded up: the display reads 1 until the time is really
 * over and 0 only when it is.
 */
fun countdownSeconds(millis: Long): Long = (millis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND
