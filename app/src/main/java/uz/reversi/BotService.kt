package uz.reversi

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.Executors

/** Ilova holati: UI shu yerga yozadi, xizmat shu yerdan o'qiydi. */
object BotState {
    @Volatile var enabled = false
    /** Biz qaysi rangdamiz: 1 = qora, 2 = oq */
    @Volatile var myColor = BoardReader.BLACK
}

/**
 * Har ~1 soniyada ekran rasmini oladi, taxtani o'qiydi va bizning navbatimiz
 * bo'lsa, dvigatel tanlagan katakka bosadi.
 *
 * Navbatni aniqlash: taxta ikki o'qishda bir xil qolsa (animatsiya tugagan)
 * va bizda yurish bo'lsa, bosamiz. Agar navbat raqibda bo'lsa, o'yin bosishni
 * e'tiborsiz qoldiradi; bir holat uchun ko'pi bilan 2 marta urinamiz.
 */
class BotService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()

    private var lastBoard: IntArray? = null
    private var stable = 0
    private var attempts = 0

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onServiceConnected() {
        super.onServiceConnected()
        main.postDelayed(tick, 1000)
    }

    override fun onDestroy() {
        main.removeCallbacks(tick)
        worker.shutdownNow()
        super.onDestroy()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!BotState.enabled) {
                scheduleNext()
                return
            }
            try {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    worker,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(result: ScreenshotResult) = handle(result)
                        override fun onFailure(errorCode: Int) = scheduleNext()
                    }
                )
            } catch (e: Exception) {
                scheduleNext()
            }
        }
    }

    private fun scheduleNext() {
        main.postDelayed(tick, 900)
    }

    /** Worker oqimida ishlaydi. */
    private fun handle(result: ScreenshotResult) {
        try {
            val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
            val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
            result.hardwareBuffer.close()
            if (bmp != null) process(bmp)
        } catch (e: Exception) {
            // keyingi urinishda qayta harakat qilamiz
        } finally {
            scheduleNext()
        }
    }

    private fun process(bmp: Bitmap) {
        val board = BoardReader.read(bmp)

        // O'yin ekrani emas bo'lsa (donalar deyarli yo'q), hech narsa qilmaymiz
        if (board.count { it != BoardReader.EMPTY } < 4) return

        val same = lastBoard?.contentEquals(board) == true
        if (same) {
            stable++
        } else {
            lastBoard = board
            stable = 1
            attempts = 0
        }
        if (stable < 2 || attempts >= 2) return

        val me = BotState.myColor
        if (ReversiEngine.legalMoves(board, me).isEmpty()) return

        val move = ReversiEngine.bestMove(board, me, 1500L)
        if (move < 0) return

        attempts++
        val (x, y) = BoardReader.cellCenter(bmp.width, bmp.height, move)
        main.post { tap(x, y) }
    }

    private fun tap(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        dispatchGesture(gesture, null, null)
    }
}
