package uz.reversi

import android.graphics.Bitmap

/**
 * Ekran rasmidan Reversi taxtasini o'qiydi.
 * Natija: 64 ta son (qator * 8 + ustun): 0 = bo'sh, 1 = qora dona, 2 = oq dona.
 *
 * Koordinatalar 1080x2261 o'lchamli skrinshot bo'yicha olingan va ekran
 * o'lchamiga nisbat (ulush) sifatida saqlangan, shuning uchun boshqa
 * telefonlarda ham ishlaydi (agar o'yin maketi bir xil bo'lsa).
 */
object BoardReader {

    // Taxtaning ichki maydoni (A1 chap-yuqori katak, H8 o'ng-past katak)
    const val LEFT = 145f / 1080f
    const val RIGHT = 932f / 1080f
    const val TOP = 885f / 2261f
    const val BOTTOM = 1672f / 2261f

    const val EMPTY = 0
    const val BLACK = 1
    const val WHITE = 2

    // O'lchangan qiymatlar (HSV "yorqinlik" V):
    //   oq dona    ~ 0.92 - 0.93
    //   bo'sh katak ~ 0.49 - 0.87
    //   qora dona  ~ 0.27
    private const val WHITE_MIN_V = 0.895f
    private const val BLACK_MAX_V = 0.40f

    fun read(bmp: Bitmap): IntArray {
        val w = bmp.width
        val h = bmp.height
        val x0 = LEFT * w
        val y0 = TOP * h
        val cw = (RIGHT - LEFT) * w / 8f
        val ch = (BOTTOM - TOP) * h / 8f
        val rad = (cw * 0.18f).toInt().coerceAtLeast(2)

        val board = IntArray(64)
        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val cx = (x0 + cw * (c + 0.5f)).toInt()
                val cy = (y0 + ch * (r + 0.5f)).toInt()
                board[r * 8 + c] = classify(bmp, cx, cy, rad)
            }
        }
        return board
    }

    private fun classify(bmp: Bitmap, cx: Int, cy: Int, rad: Int): Int {
        val vs = ArrayList<Float>()
        var dy = -rad
        while (dy <= rad) {
            var dx = -rad
            while (dx <= rad) {
                val x = (cx + dx).coerceIn(0, bmp.width - 1)
                val y = (cy + dy).coerceIn(0, bmp.height - 1)
                val p = bmp.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                vs.add(maxOf(r, g, b) / 255f)
                dx += 3
            }
            dy += 3
        }
        vs.sort()
        val median = vs[vs.size / 2]
        return when {
            median >= WHITE_MIN_V -> WHITE
            median <= BLACK_MAX_V -> BLACK
            else -> EMPTY
        }
    }

    /** Katak markazining ekrandagi piksel koordinatasi (bosish uchun). */
    fun cellCenter(screenW: Int, screenH: Int, index: Int): Pair<Float, Float> {
        val r = index / 8
        val c = index % 8
        val x0 = LEFT * screenW
        val y0 = TOP * screenH
        val cw = (RIGHT - LEFT) * screenW / 8f
        val ch = (BOTTOM - TOP) * screenH / 8f
        return Pair(x0 + cw * (c + 0.5f), y0 + ch * (r + 0.5f))
    }
}
