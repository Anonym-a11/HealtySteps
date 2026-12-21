package com.example.data

import kotlin.random.Random

object MascotMotivations {
    val quotes: List<String> = listOf(
        "Harika gidiyorsun, bir adım daha!",
        "Küçük adımlar büyük fark yaratır!",
        "Bugün yürümek için harika bir gün!",
        "Su içmeyi unutma, devam et!",
        "Enerjin harika görünüyor!",
        "Biraz esneme molasına ne dersin?",
        "Hedefine her adımda biraz daha yakınsın!",
        "Kısa bir yürüyüş zihnini tazeler!",
        "Kendine iyi bak, ritmini koru!",
        "Dünden daha aktif bir gün olsun!",
        "Her adım sağlığına bir hediye!",
        "Müthiş bir tempo, sakın bırakma!",
    )

    fun randomQuote(exclude: String? = null): String {
        val pool = if (exclude != null && quotes.size > 1) {
            quotes.filter { it != exclude }
        } else {
            quotes
        }
        return pool[Random.nextInt(pool.size)]
    }

    fun contextualQuote(steps: Int, goal: Int, exclude: String? = null): String {
        if (goal > 0 && steps >= goal) {
            val celebration = listOf(
                "Hedefi tamamladın, süpersin!",
                "Tebrikler, bugün harikasın!",
                "Günlük hedefin tamam, tebrikler!",
            )
            val filtered = celebration.filter { it != exclude }.ifEmpty { celebration }
            return filtered[Random.nextInt(filtered.size)]
        }
        if (goal > 0 && steps >= goal / 2) {
            val halfway = listOf(
                "Yolun yarısını geçtin, harika!",
                "Hedefe çok az kaldı, devam!",
                "Tempo çok iyi, yarıyı aştın!",
            )
            val filtered = (halfway + quotes).filter { it != exclude }
            return filtered[Random.nextInt(filtered.size)]
        }
        return randomQuote(exclude)
    }
}
