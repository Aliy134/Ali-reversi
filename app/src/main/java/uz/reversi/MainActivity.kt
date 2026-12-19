package uz.reversi

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        val info = TextView(this).apply {
            text = "1) Pastdagi tugma bilan \"Maxsus imkoniyatlar\" sozlamasini oching va " +
                "\"Reversi bot\" xizmatini yoqing.\n\n" +
                "2) Shu yerda o'zingiz o'ynayotgan rangni tanlang.\n\n" +
                "3) Botni yoqing va o'yinga o'ting."
            textSize = 16f
        }

        val openSettings = Button(this).apply {
            text = "Maxsus imkoniyatlar sozlamasi"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val black = RadioButton(this).apply {
            id = View.generateViewId()
            text = "Men qora donalar bilanman"
        }
        val white = RadioButton(this).apply {
            id = View.generateViewId()
            text = "Men oq donalar bilanman"
        }
        val group = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
            addView(black)
            addView(white)
            check(if (BotState.myColor == BoardReader.BLACK) black.id else white.id)
            setOnCheckedChangeListener { _, checkedId ->
                BotState.myColor = if (checkedId == black.id) BoardReader.BLACK else BoardReader.WHITE
            }
        }

        val toggle = Switch(this).apply {
            text = "Bot yoqilgan"
            isChecked = BotState.enabled
            setOnCheckedChangeListener { _, on -> BotState.enabled = on }
        }

        root.addView(info)
        root.addView(openSettings)
        root.addView(group)
        root.addView(toggle)
        setContentView(root)
    }
}
