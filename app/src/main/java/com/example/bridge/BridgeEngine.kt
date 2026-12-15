package com.example.bridge

enum class Color {
    BLACK, WHITE;

    fun flip(): Color = if (this == BLACK) WHITE else BLACK

    fun label(): String = if (this == BLACK) "ĐEN" else "TRẮNG"
}

class BridgeEngine {

    companion object {
        const val WINDOW = 10
        const val STRATEGY_COUNT = 3
    }

    // index 0 = lượt mới nhất, index 9 = lượt cũ nhất
    private val history = mutableListOf<Color>()

    // Chiến lược đang dùng: thua thì đổi, thắng thì giữ
    var strategy = 0
        private set

    val results: List<Color> get() = history.toList()

    /** Đang nhập 10 lượt đầu tiên thủ công. */
    val isCollecting: Boolean get() = history.size < WINDOW

    /** Thêm 1 lượt thủ công (chỉ dùng khi đang nhập đủ 10 lượt). */
    fun addManual(color: Color) {
        if (!isCollecting) return
        history.add(0, color)
    }

    /** Đoán lượt tiếp theo dựa trên chiến lược hiện tại. */
    fun predict(): Color {
        check(!isCollecting) { "Chưa đủ $WINDOW lượt" }
        return when (strategy) {
            0 -> history[0]                       // theo cầu: lặp lượt gần nhất
            1 -> history[0].flip()                // bẻ cầu: ngược lượt gần nhất
            else -> {                             // theo số đông trong 10 lượt
                val blacks = history.count { it == Color.BLACK }
                when {
                    blacks > history.size - blacks -> Color.BLACK
                    blacks < history.size - blacks -> Color.WHITE
                    else -> history[0]
                }
            }
        }
    }

    /**
     * Nhận kết quả sau khi dự đoán.
     * - Thắng: kết quả thực = dự đoán, giữ nguyên chiến lược.
     * - Thua: kết quả thực = ngược dự đoán, đổi sang chiến lược kế tiếp.
     * Sau đó đưa kết quả mới lên đầu, xóa lượt thứ 10 (cửa sổ trượt).
     */
    fun applyOutcome(win: Boolean) {
        val predicted = predict()
        val actual = if (win) predicted else predicted.flip()

        if (!win) strategy = (strategy + 1) % STRATEGY_COUNT

        history.add(0, actual)
        if (history.size > WINDOW) history.removeAt(history.lastIndex)
    }

    fun reset() {
        history.clear()
        strategy = 0
    }
}
