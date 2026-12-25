// DeadEye — MainActivity.kt
package com.deadeye

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.math.roundToInt
import kotlin.math.sqrt

class MainActivity : Activity() {

    private lateinit var projectionManager: MediaProjectionManager

    private lateinit var chipCapture: TextView
    private lateinit var chipAccess: TextView
    private lateinit var chipOverlay: TextView

    private lateinit var pageControl: LinearLayout
    private lateinit var pageTune: LinearLayout
    private lateinit var pageInfo: LinearLayout

    private lateinit var tabControl: TextView
    private lateinit var tabTune: TextView
    private lateinit var tabInfo: TextView

    private lateinit var espToggle: Switch
    private lateinit var aimToggle: Switch
    private lateinit var triggerToggle: Switch

    private lateinit var fovLabel: TextView
    private lateinit var smoothLabel: TextView
    private lateinit var jitterLabel: TextView
    private lateinit var profileLabel: TextView
    private lateinit var targetLabel: TextView

    private val uiHandler = Handler(Looper.getMainLooper())
    private var captureRequested = false
    private var activeDialog: AlertDialog? = null

    private val RED = Color.parseColor("#D32F2F")
    private val RED_DARK = Color.parseColor("#9A0007")
    private val BLACK = Color.parseColor("#000000")
    private val CARD = Color.parseColor("#121212")
    private val CARD_BORDER = Color.parseColor("#2A2A2A")
    private val TEXT_DIM = Color.parseColor("#888888")
    private val TEXT = Color.parseColor("#FFFFFF")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Config.load(this)
        projectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BLACK)
            setPadding(32, 24, 32, 24)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "DEADEYE"
            textSize = 24f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(RED)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(TextView(this).apply {
            text = "v1.0"
            textSize = 11f
            setTextColor(TEXT_DIM)
        })
        root.addView(header)

        val statusRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 12)
        }
        chipCapture = makeChip("CAPTURE")
        chipAccess = makeChip("ACCESS")
        chipOverlay = makeChip("OVERLAY")
        statusRow.addView(chipCapture)
        statusRow.addView(chipAccess)
        statusRow.addView(chipOverlay)
        root.addView(statusRow)

        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 12)
        }
        tabControl = makeTab("CONTROL") { showPage(0) }
        tabTune = makeTab("TUNE") { showPage(1) }
        tabInfo = makeTab("INFO") { showPage(2) }
        tabRow.addView(tabControl)
        tabRow.addView(tabTune)
        tabRow.addView(tabInfo)
        root.addView(tabRow)

        pageControl = buildControlPage()
        pageTune = buildTunePage()
        pageInfo = buildInfoPage()

        val container = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        container.addView(pageControl)
        container.addView(pageTune)
        container.addView(pageInfo)
        root.addView(container)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 0)
        }
        footer.addView(Button(this).apply {
            text = "START"
            setTextColor(BLACK)
            setBackgroundColor(RED)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f)
            setOnClickListener { startCapture() }
        })
        footer.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(12, 1)
        })
        footer.addView(Button(this).apply {
            text = "STOP"
            setTextColor(TEXT)
            setBackgroundColor(RED_DARK)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { stopAll() }
        })
        root.addView(footer)

        setContentView(root)
        showPage(0)
        startUiLoop()
    }

    private fun buildControlPage(): LinearLayout {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        espToggle = makeSwitch("ESP", Config.active.espEnabled) { Config.active.espEnabled = it }
        aimToggle = makeSwitch("AIM", Config.active.aimEnabled) { Config.active.aimEnabled = it }
        triggerToggle = makeSwitch("TRIGGER", Config.active.triggerEnabled) { Config.active.triggerEnabled = it }

        page.addView(wrapCard(espToggle))
        page.addView(wrapCard(aimToggle))
        page.addView(wrapCard(triggerToggle))

        return page
    }

    private fun buildTunePage(): LinearLayout {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        fovLabel = makeValueLabel("FOV  ${Config.active.fovRadius.roundToInt()} px")
        page.addView(fovLabel)
        page.addView(SeekBar(this).apply {
            max = 600
            progress = Config.active.fovRadius.roundToInt().coerceIn(40, 600)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, p: Int, fromUser: Boolean) {
                    if (p < 40) { sb.progress = 40; return }
                    Config.active.fovRadius = p.toFloat()
                    fovLabel.text = "FOV  $p px"
                }
                override fun onStartTrackingTouch(sb: SeekBar) {}
                override fun onStopTrackingTouch(sb: SeekBar) { Config.save(this@MainActivity) }
            })
        })

        smoothLabel = makeValueLabel("SMOOTH  ${Config.active.smoothMs} ms")
        page.addView(smoothLabel)
        page.addView(SeekBar(this).apply {
            max = 600
            progress = (Config.active.smoothMs - 60L).toInt().coerceIn(0, 600)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, p: Int, fromUser: Boolean) {
                    val v = p + 60L
                    Config.active.smoothMs = v
                    smoothLabel.text = "SMOOTH  $v ms"
                }
                override fun onStartTrackingTouch(sb: SeekBar) {}
                override fun onStopTrackingTouch(sb: SeekBar) { Config.save(this@MainActivity) }
            })
        })

        jitterLabel = makeValueLabel("JITTER  ${Config.active.jitterPx.roundToInt()} px")
        page.addView(jitterLabel)
        page.addView(SeekBar(this).apply {
            max = 20
            progress = Config.active.jitterPx.roundToInt().coerceIn(0, 20)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar, p: Int, fromUser: Boolean) {
                    Config.active.jitterPx = p.toFloat()
                    jitterLabel.text = "JITTER  $p px"
                }
                override fun onStartTrackingTouch(sb: SeekBar) {}
                override fun onStopTrackingTouch(sb: SeekBar) { Config.save(this@MainActivity) }
            })
        })

        profileLabel = makeValueLabel("PROFILE  ${Config.activeSlot + 1}/3")
        page.addView(profileLabel)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        for (i in 0 until 3) {
            row.addView(Button(this).apply {
                text = "P${i + 1}"
                setTextColor(BLACK)
                setBackgroundColor(RED)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    Config.switchSlot(this@MainActivity, i)
                    reloadUiFromConfig()
                }
            })
        }
        page.addView(row)

        return page
    }

    private fun buildInfoPage(): LinearLayout {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        targetLabel = TextView(this).apply {
            text = "aguardando alvo…"
            textSize = 13f
            setTextColor(TEXT)
            setPadding(4, 4, 4, 4)
        }
        page.addView(wrapCard(targetLabel))

        page.addView(TextView(this).apply {
            text = "Se o ESP não marcar nada, o contorno do inimigo no Standoff 2 pode estar fora da faixa HSV atual. Abra a imagem do jogo num color picker, pegue H/S/V do contorno e ajuste RED_LO/RED_HI em VisionDetector.kt."
            textSize = 11f
            setTextColor(TEXT_DIM)
            setPadding(4, 12, 4, 0)
        })

        return page
    }

    private fun makeChip(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 10f
        setTextColor(TEXT_DIM)
        setTypeface(Typeface.DEFAULT_BOLD)
        gravity = Gravity.CENTER
        setPadding(12, 6, 12, 6)
        background = GradientDrawable().apply {
            cornerRadius = 8f
            setColor(CARD)
            setStroke(1, CARD_BORDER)
        }
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = 6
        }
    }

    private fun makeTab(text: String, onClick: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTypeface(Typeface.DEFAULT_BOLD)
        gravity = Gravity.CENTER
        setPadding(0, 12, 0, 12)
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        setOnClickListener { onClick() }
    }

    private fun makeValueLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 13f
        setTextColor(TEXT)
        setPadding(4, 12, 4, 0)
    }

    private fun makeSwitch(label: String, initial: Boolean, onChange: (Boolean) -> Unit): Switch =
        Switch(this).apply {
            text = label
            setTextColor(TEXT)
            textSize = 14f
            isChecked = initial
            setOnCheckedChangeListener { _, v -> onChange(v) }
        }

    private fun wrapCard(v: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16, 8, 16, 8)
        background = GradientDrawable().apply {
            cornerRadius = 12f
            setColor(CARD)
            setStroke(1, CARD_BORDER)
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 8 }
        addView(v)
    }

    private fun showPage(index: Int) {
        pageControl.visibility = if (index == 0) View.VISIBLE else View.GONE
        pageTune.visibility = if (index == 1) View.VISIBLE else View.GONE
        pageInfo.visibility = if (index == 2) View.VISIBLE else View.GONE

        tabControl.setTextColor(if (index == 0) RED else TEXT_DIM)
        tabTune.setTextColor(if (index == 1) RED else TEXT_DIM)
        tabInfo.setTextColor(if (index == 2) RED else TEXT_DIM)

        tabControl.background = tabBackground(index == 0)
        tabTune.background = tabBackground(index == 1)
        tabInfo.background = tabBackground(index == 2)
    }

    private fun tabBackground(active: Boolean): GradientDrawable = GradientDrawable().apply {
        cornerRadius = 8f
        setColor(if (active) Color.parseColor("#1F0000") else Color.TRANSPARENT)
        if (active) setStroke(1, RED)
    }

    private fun reloadUiFromConfig() {
        espToggle.isChecked = Config.active.espEnabled
        aimToggle.isChecked = Config.active.aimEnabled
        triggerToggle.isChecked = Config.active.triggerEnabled
        fovLabel.text = "FOV  ${Config.active.fovRadius.roundToInt()} px"
        smoothLabel.text = "SMOOTH  ${Config.active.smoothMs} ms"
        jitterLabel.text = "JITTER  ${Config.active.jitterPx.roundToInt()} px"
        profileLabel.text = "PROFILE  ${Config.activeSlot + 1}/3"
    }

    private fun startCapture() {
        val missing = mutableListOf<String>()
        if (!Settings.canDrawOverlays(this)) missing.add("Sobrepor outros apps")
        if (!isAccessibilityEnabled()) missing.add("Acessibilidade")

        if (missing.isNotEmpty()) {
            showChecklist(missing)
            return
        }
        proceedStart()
    }

    private fun showChecklist(missing: List<String>) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(CARD)
            setPadding(48, 32, 48, 32)
        }

        box.addView(TextView(this).apply {
            text = "Antes de começar"
            textSize = 18f
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextColor(RED)
            setPadding(0, 0, 0, 8)
        })

        box.addView(TextView(this).apply {
            text = "Ative o que estiver faltando e tente de novo:"
            textSize = 12f
            setTextColor(TEXT_DIM)
            setPadding(0, 0, 0, 16)
        })

        for (item in missing) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 14, 0, 14)
            }
            row.addView(TextView(this).apply {
                text = "●"
                textSize = 14f
                setTextColor(RED)
            })
            row.addView(TextView(this).apply {
                text = item
                textSize = 14f
                setTextColor(TEXT)
                setPadding(12, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.setOnClickListener {
                if (item == "Sobrepor outros apps") {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                } else {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
            box.addView(row)
        }

        box.addView(Button(this).apply {
            text = "FECHAR"
            setTextColor(BLACK)
            setBackgroundColor(RED)
            setOnClickListener { dismissDialog() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 16 }
        })

        val dialog = AlertDialog.Builder(this)
            .setView(box)
            .create()
        dialog.show()
        activeDialog = dialog
    }

    private fun dismissDialog() {
        activeDialog?.dismiss()
        activeDialog = null
    }

    private fun proceedStart() {
        Config.save(this)
        val intent = projectionManager.createScreenCaptureIntent()
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQ_CAPTURE)
    }

    private fun stopAll() {
        stopService(Intent(this, ScreenCaptureService::class.java))
        OverlayService.detach(this)
        captureRequested = false
        Toast.makeText(this, "DeadEye parado", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAPTURE && resultCode == RESULT_OK && data != null) {
            captureRequested = true
            val svc = Intent(this, ScreenCaptureService::class.java).apply {
                putExtra("resultCode", resultCode)
                putExtra("data", data)
            }
            startForegroundService(svc)
        }
    }

    override fun onResume() {
        super.onResume()
        dismissDialog()
        Config.load(this)
        reloadUiFromConfig()
    }

    override fun onPause() {
        super.onPause()
        Config.save(this)
    }

    private fun startUiLoop() {
        uiHandler.post(object : Runnable {
            override fun run() {
                updateChips()
                updateTargetInfo()
                uiHandler.postDelayed(this, 500L)
            }
        })
    }

    private fun updateChips() {
        paintChip(chipCapture, captureRequested)
        paintChip(chipAccess, isAccessibilityEnabled())
        paintChip(chipOverlay, Settings.canDrawOverlays(this))
    }

    private fun paintChip(chip: TextView, active: Boolean) {
        chip.setTextColor(if (active) TEXT else TEXT_DIM)
        chip.background = GradientDrawable().apply {
            cornerRadius = 8f
            setColor(if (active) Color.parseColor("#1F0000") else CARD)
            setStroke(1, if (active) RED else CARD_BORDER)
        }
    }

    private fun updateTargetInfo() {
        if (VisionDetector.hasTarget) {
            val cx = VisionDetector.lastTargetX
            val cy = VisionDetector.lastTargetY
            val screenW = resources.displayMetrics.widthPixels.toFloat()
            val screenH = resources.displayMetrics.heightPixels.toFloat()
            val dist = sqrt((cx - screenW / 2f).let { it * it } + (cy - screenH / 2f).let { it * it })
            targetLabel.text = "alvo  X=${cx.roundToInt()}  Y=${cy.roundToInt()}\ndist=${dist.roundToInt()} px"
        } else {
            targetLabel.text = "aguardando alvo…\nverifique faixa HSV no VisionDetector.kt"
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val cls = AimService::class.java.name
        val forms = listOf(
            "$packageName/$cls",
            "$packageName/.${AimService::class.java.simpleName}"
        )
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(':').any { s -> forms.any { it.equals(s, ignoreCase = true) } }
    }

    companion object {
        private const val REQ_CAPTURE = 1001
    }
}
