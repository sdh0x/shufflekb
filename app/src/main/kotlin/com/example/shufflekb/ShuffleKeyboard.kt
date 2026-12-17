package com.example.shufflekb

import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import java.security.SecureRandom
import java.util.Collections

private const val COLOR_BG = 0xFF25272B.toInt()
private const val COLOR_KEY = 0xFF3D4046.toInt()
private const val COLOR_FUNC = 0xFF3A4963.toInt()
private const val COLOR_PRESSED = 0xFF5A5F66.toInt()
private const val COLOR_TEXT = 0xFFE8EAED.toInt()
private const val COLOR_HINT = 0xFFBDC1C6.toInt()
private const val COLOR_ACCENT = 0xFF8AB4F8.toInt()

class ShuffleKeyboard : InputMethodService() {

    private class KeyGroup(val symbols: MutableList<String>, val isLetterGroup: Boolean) {
        val views = mutableListOf<TextView>()
    }

    private val random = SecureRandom()
    private val mainLooperHandler = Handler(Looper.getMainLooper())
    private var rootLayout: LinearLayout? = null
    private var groups = listOf<KeyGroup>()
    private var shiftButton: TextView? = null
    private var currentPage = 0
    private var shiftState = 0
    private var lastShiftPressMs = 0L
    private var rowHeightDp = 52
    private var isRepeatingDelete = false

    private val repeatDeleteTask = object : Runnable {
        override fun run() {
            if (!isRepeatingDelete) return
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            mainLooperHandler.postDelayed(this, 60L)
        }
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_BG)
            setPadding(dp(3), dp(6), dp(3), dp(12))
        }
        drawKeyboard()
        return rootLayout!!
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        currentPage = 0
        shiftState = 0
        syncAutoCaps()
        drawKeyboard()
    }

    override fun onDestroy() {
        isRepeatingDelete = false
        mainLooperHandler.removeCallbacks(repeatDeleteTask)
        super.onDestroy()
    }

    private fun drawKeyboard() {
        val root = rootLayout ?: return
        root.removeAllViews()
        rowHeightDp = if (currentPage == 0) 52 else 66
        shiftButton = null

        val builtGroups = mutableListOf<KeyGroup>()
        fun makeGroup(chars: String, letters: Boolean = false): KeyGroup {
            val group = KeyGroup(chars.map { it.toString() }.toMutableList(), letters)
            builtGroups.add(group)
            return group
        }

        if (currentPage != 2) {
            root.addView(makeRow(makeGroupKeys(makeGroup("0123456789"), 10)))
        }

        when (currentPage) {
            0 -> {
                val letters = makeGroupKeys(makeGroup("abcdefghijklmnopqrstuvwxyz", letters = true), 26)
                root.addView(makeRow(letters.subList(0, 10)))
                root.addView(makeRow(listOf(makeSpacer()) + letters.subList(10, 19) + makeSpacer()))
                val shiftView = makeFuncKey("⇧", 1.5f) { toggleShift() }
                shiftButton = shiftView
                root.addView(makeRow(listOf(shiftView) + letters.subList(19, 26) + makeBackspaceKey()))
            }
            1 -> {
                root.addView(makeRow(makeGroupKeys(makeGroup("@#\$_&-+()/"), 10)))
                root.addView(
                    makeRow(
                        listOf(makeFuncKey("=\\<", 1.5f) { currentPage = 2; drawKeyboard() }) +
                            makeGroupKeys(makeGroup("*\"':;!?"), 7) +
                            makeBackspaceKey()
                    )
                )
            }
            else -> {
                root.addView(makeRow(makeGroupKeys(makeGroup("~`|·√π÷×§Δ"), 10)))
                root.addView(makeRow(makeGroupKeys(makeGroup("£¢€¥^°={}\\"), 10)))
                root.addView(
                    makeRow(
                        listOf(makeFuncKey("?123", 1.5f) { currentPage = 1; drawKeyboard() }) +
                            makeGroupKeys(makeGroup("%©®™✓[]"), 7) +
                            makeBackspaceKey()
                    )
                )
            }
        }

        val (leftMark, rightMark) = if (currentPage == 2) "<" to ">" else "," to "."
        root.addView(
            makeRow(
                listOf(
                    makeFuncKey(if (currentPage == 0) "?123" else "ABC", 1.5f) {
                        currentPage = if (currentPage == 0) 1 else 0
                        drawKeyboard()
                    },
                    makeFuncKey(leftMark, 1f) { sendText(leftMark) },
                    makeFuncKey("🌐", 1f) { openKeyboardPicker() },
                    makeSpaceKey(),
                    makeFuncKey(rightMark, 1f) { sendText(rightMark) },
                    makeKey("↵", 1.5f, COLOR_FUNC, 26f) { pressEnter() }
                )
            )
        )

        groups = builtGroups
        shuffleGroups()
    }

    private fun makeGroupKeys(group: KeyGroup, count: Int) = List(count) {
        makeKey("", 1f) { view ->
            sendText((view as TextView).text.toString())
        }.also { group.views.add(it) }
    }

    private fun shuffleGroups() {
        for (group in groups) {
            Collections.shuffle(group.symbols, random)
            group.views.forEachIndexed { index, view ->
                val symbol = group.symbols[index]
                view.text = if (group.isLetterGroup && shiftState > 0) symbol.uppercase() else symbol
            }
        }
        shiftButton?.apply {
            text = if (shiftState == 2) "⇪" else "⇧"
            setTextColor(if (shiftState > 0) COLOR_ACCENT else COLOR_TEXT)
        }
    }

    private fun sendText(rawText: String) {
        val finalText = if (shiftState > 0) rawText.uppercase() else rawText
        currentInputConnection?.commitText(finalText, 1)
        if (shiftState == 1) shiftState = 0
        syncAutoCaps()
        shuffleGroups()
    }

    private fun toggleShift() {
        val now = System.currentTimeMillis()
        shiftState = when {
            now - lastShiftPressMs < 350L -> 2
            shiftState == 0 -> 1
            else -> 0
        }
        lastShiftPressMs = now
        shuffleGroups()
    }

    private fun syncAutoCaps() {
        if (shiftState == 2) return
        val caps = currentInputConnection?.getCursorCapsMode(currentInputEditorInfo?.inputType ?: 0) ?: 0
        shiftState = if (caps != 0) 1 else 0
    }

    private fun pressEnter() {
        val options = currentInputEditorInfo?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        if ((options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0 &&
            action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED
        ) {
            currentInputConnection?.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
        syncAutoCaps()
        shuffleGroups()
    }

    private fun openKeyboardPicker() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showInputMethodPicker()
    }

    private fun makeSpaceKey() = makeKey("English", 4f, size = 16f) {
        sendText(" ")
    }.apply {
        setTextColor(COLOR_HINT)
        setOnLongClickListener {
            openKeyboardPicker()
            true
        }
    }

    private fun makeBackspaceKey() = makeFuncKey("⌫", 1.5f) {
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        syncAutoCaps()
        shuffleGroups()
    }.apply {
        setOnLongClickListener {
            isRepeatingDelete = true
            mainLooperHandler.post(repeatDeleteTask)
            true
        }
        setOnTouchListener { _, event ->
            if (isRepeatingDelete &&
                (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL)
            ) {
                isRepeatingDelete = false
                mainLooperHandler.removeCallbacks(repeatDeleteTask)
                syncAutoCaps()
                shuffleGroups()
            }
            false
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun makeRoundedBg(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(8).toFloat()
    }

    private fun makeSpacer() = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(0, 0, 0.5f)
    }

    private fun makeRow(children: List<View>) = LinearLayout(this).apply {
        gravity = Gravity.CENTER
        children.forEach { addView(it) }
    }

    private fun makeFuncKey(label: String, weight: Float, onTap: (View) -> Unit) =
        makeKey(label, weight, COLOR_FUNC, 18f, onTap)

    private fun makeKey(
        label: String,
        weight: Float,
        fillColor: Int = COLOR_KEY,
        size: Float = 24f,
        onTap: (View) -> Unit
    ) = TextView(this).apply {
        text = label
        textSize = size
        setTextColor(COLOR_TEXT)
        gravity = Gravity.CENTER
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), makeRoundedBg(COLOR_PRESSED))
            addState(intArrayOf(), makeRoundedBg(fillColor))
        }
        layoutParams = LinearLayout.LayoutParams(0, dp(rowHeightDp), weight).apply {
            setMargins(dp(2), dp(3), dp(2), dp(3))
        }
        setOnClickListener {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            onTap(it)
        }
    }
}
