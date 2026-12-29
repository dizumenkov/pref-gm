package com.dizumenkov.prefgm.model

enum class Suit { SPADES, CLUBS, DIAMONDS, HEARTS }
enum class Rank { SEVEN, EIGHT, NINE, TEN, JACK, QUEEN, KING, ACE }
data class Card(val suit: Suit, val rank: Rank)
enum class GameVariant { SOCHI, LENINGRAD, ROSTOV }
enum class Difficulty { EASY, MEDIUM, HARD }
enum class GamePhase { DEALING, AUCTION, TALON, DISCARD, CONTRACT, WHISTING, PLAYING, DEAL_SCORING, DEAL_COMPLETED, GAME_COMPLETED }
data class BotSettings(val name: String, val difficulty: Difficulty, val riskLevel: Int = 50, val analysisDepth: Int = 50) {
    init { require(riskLevel in 0..100 && analysisDepth in 0..100) }
}
data class GameSettings(val variant: GameVariant, val playerCount: Int, val pulyaLimit: Int, val opponents: List<BotSettings>, val stalingrad: Boolean = false, val misereOverbiddable: Boolean = true, val raspassTalon:Boolean=false) {
    init { require(playerCount in 3..4 && pulyaLimit > 0 && opponents.size == playerCount - 1) }
}
data class PlayerScore(val playerId: Int, val pulya: Int = 0, val mountain: Int = 0, val whists: Map<Int, Int> = emptyMap())
data class ScoreBoard(val players: List<PlayerScore>, val dealNumber: Int = 0)
