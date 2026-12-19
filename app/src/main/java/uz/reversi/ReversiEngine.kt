package uz.reversi

/**
 * Reversi dvigateli (negamax + alpha-beta + iterative deepening).
 *
 * Taxta: 64 ta son, indeks = qator * 8 + ustun.
 *   0 = bo'sh, 1 = birinchi o'yinchi, 2 = ikkinchi o'yinchi.
 *
 * Ishlatish:
 *   val move = ReversiEngine.bestMove(board, player = 1, timeLimitMs = 1500)
 *   // move = 0..63, yurish yo'q bo'lsa -1
 */
object ReversiEngine {

    // 10x10 taxta (atrofida devor = 3), shuning uchun chegarani tekshirish shart emas
    private val DIR = intArrayOf(-11, -10, -9, -1, 1, 9, 10, 11)

    // Kataklar og'irligi: burchaklar qimmat, burchak yonidagilar xavfli
    private val WT = intArrayOf(
        100, -20, 10, 5, 5, 10, -20, 100,
        -20, -50, -2, -2, -2, -2, -50, -20,
        10, -2, 1, 1, 1, 1, -2, 10,
        5, -2, 1, 0, 0, 1, -2, 5,
        5, -2, 1, 0, 0, 1, -2, 5,
        10, -2, 1, 1, 1, 1, -2, 10,
        -20, -50, -2, -2, -2, -2, -50, -20,
        100, -20, 10, 5, 5, 10, -20, 100
    )

    private val WE = IntArray(100)
    private val ORD: IntArray

    init {
        val list = ArrayList<Int>()
        for (r in 0 until 8) for (c in 0 until 8) {
            val q = r * 10 + c + 11
            WE[q] = WT[r * 8 + c]
            list.add(q)
        }
        // Yaxshi kataklar birinchi tekshiriladi: alpha-beta tezroq kesadi
        list.sortByDescending { WE[it] }
        ORD = list.toIntArray()
    }

    private class TimeUp : RuntimeException() {
        override fun fillInStackTrace(): Throwable = this
    }

    private var nodes = 0L
    private var deadline = 0L

    private const val INF = 1_000_000_000

    // ---- Qoidalar ----

    private fun canMove(b: IntArray, pos: Int, p: Int): Boolean {
        if (b[pos] != 0) return false
        val o = 3 - p
        for (d in DIR) {
            var q = pos + d
            if (b[q] != o) continue
            while (b[q] == o) q += d
            if (b[q] == p) return true
        }
        return false
    }

    /** Shu yurishda aylanadigan kataklar; yurish mumkin bo'lmasa null. */
    private fun flipsOf(b: IntArray, pos: Int, p: Int): IntArray? {
        if (b[pos] != 0) return null
        val o = 3 - p
        val buf = IntArray(20)
        var size = 0
        for (d in DIR) {
            var q = pos + d
            var n = 0
            while (b[q] == o) { q += d; n++ }
            if (n > 0 && b[q] == p) {
                var t = pos + d
                for (j in 0 until n) { buf[size++] = t; t += d }
            }
        }
        return if (size == 0) null else buf.copyOf(size)
    }

    private fun mobility(b: IntArray, p: Int): Int {
        var n = 0
        for (pos in ORD) if (canMove(b, pos, p)) n++
        return n
    }

    private fun hasMove(b: IntArray, p: Int): Boolean {
        for (pos in ORD) if (canMove(b, pos, p)) return true
        return false
    }

    // ---- Baholash ----

    /** O'yin tugaganda: yutuq/yutqazish juda katta, farq esa aniqlik uchun. */
    private fun finalScore(b: IntArray, p: Int): Int {
        val o = 3 - p
        var m = 0
        var t = 0
        for (pos in ORD) {
            if (b[pos] == p) m++ else if (b[pos] == o) t++
        }
        val d = m - t
        return if (d > 0) 10000 + d else if (d < 0) -10000 + d else 0
    }

    /** O'rta o'yin baholash: kataklar og'irligi + yurish imkoniyati (mobility). */
    private fun evaluate(b: IntArray, p: Int): Int {
        val o = 3 - p
        var s = 0
        var m = 0
        var t = 0
        for (pos in ORD) {
            val v = b[pos]
            if (v == p) { s += WE[pos]; m++ }
            else if (v == o) { s -= WE[pos]; t++ }
        }
        s += 6 * (mobility(b, p) - mobility(b, o))
        if (64 - m - t < 14) s += (m - t) * 3
        return s
    }

    // ---- Qidiruv ----

    private fun negamax(b: IntArray, p: Int, depth: Int, alphaIn: Int, beta: Int, emp: Int): Int {
        if ((++nodes and 1023L) == 0L && System.currentTimeMillis() > deadline) throw TimeUp()
        if (depth == 0) return if (emp == 0) finalScore(b, p) else evaluate(b, p)

        var alpha = alphaIn
        val o = 3 - p
        var best = -INF
        var any = false

        for (pos in ORD) {
            val f = flipsOf(b, pos, p) ?: continue
            any = true
            b[pos] = p
            for (x in f) b[x] = p
            val v = -negamax(b, o, depth - 1, -beta, -alpha, emp - 1)
            b[pos] = 0
            for (x in f) b[x] = o
            if (v > best) best = v
            if (v > alpha) alpha = v
            if (alpha >= beta) break
        }

        if (!any) {
            if (!hasMove(b, o)) return finalScore(b, p)
            return -negamax(b, o, depth, -beta, -alpha, emp) // yurishni o'tkazib yuborish
        }
        return best
    }

    private fun search(b: IntArray, p: Int, timeLimitMs: Long): Int {
        var emp = 0
        for (pos in ORD) if (b[pos] == 0) emp++

        val maxDepth = if (emp <= 13) emp else 14
        // Oxirgi 13 ta katakda to'liq hisoblash uchun ko'proq vaqt beramiz
        deadline = System.currentTimeMillis() + if (emp <= 13) timeLimitMs * 3 else timeLimitMs
        nodes = 0

        val order = ArrayList<Int>()
        for (pos in ORD) if (canMove(b, pos, p)) order.add(pos)
        if (order.isEmpty()) return -1
        if (order.size == 1) return order[0]

        var best = order[0]
        try {
            for (d in 1..maxDepth) {
                var cur = -1
                var curV = -INF
                var alpha = -INF
                for (pos in order.toList()) {
                    val f = flipsOf(b, pos, p)!!
                    b[pos] = p
                    for (x in f) b[x] = p
                    val v = -negamax(b, 3 - p, d - 1, -INF, -alpha, emp - 1)
                    b[pos] = 0
                    for (x in f) b[x] = 3 - p
                    if (v > curV) { curV = v; cur = pos }
                    if (v > alpha) alpha = v
                }
                best = cur
                // Eng yaxshi yurishni keyingi chuqurlikda birinchi tekshiramiz
                order.removeAt(order.indexOf(cur))
                order.add(0, cur)
            }
        } catch (e: TimeUp) {
            // Vaqt tugadi: oxirgi to'liq hisoblangan chuqurlikdagi natija qoladi
        }
        return best
    }

    // ---- Tashqi API ----

    /**
     * @param board 64 ta son (0 bo'sh, 1 va 2 o'yinchilar)
     * @param player hozir kim yuradi (1 yoki 2)
     * @return eng yaxshi yurish indeksi (0..63), yurish yo'q bo'lsa -1
     */
    fun bestMove(board: IntArray, player: Int, timeLimitMs: Long = 1500L): Int {
        require(board.size == 64) { "Taxta 64 ta kataklikdan iborat bo'lishi kerak" }
        val b = IntArray(100) { 3 }
        for (r in 0 until 8) for (c in 0 until 8) b[r * 10 + c + 11] = board[r * 8 + c]
        val pos = search(b, player, timeLimitMs)
        return if (pos < 0) -1 else (pos / 10 - 1) * 8 + (pos % 10 - 1)
    }

    /** Qaysi kataklarga yurish mumkin (tekshirish va sinash uchun). */
    fun legalMoves(board: IntArray, player: Int): List<Int> {
        val b = IntArray(100) { 3 }
        for (r in 0 until 8) for (c in 0 until 8) b[r * 10 + c + 11] = board[r * 8 + c]
        val res = ArrayList<Int>()
        for (i in 0 until 64) {
            val pos = (i / 8) * 10 + (i % 8) + 11
            if (canMove(b, pos, player)) res.add(i)
        }
        return res
    }
}
