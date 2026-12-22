/*
 * VoidX Launcher - modified version of Zalith Launcher 2
 * This file is part of VoidX and is licensed under the GNU General Public License v3.0 or later.
 */

package com.movtery.zalithlauncher.game.control

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Converts PojavLauncher-style custom control files (the `mControlDataList` format, also used by
 * many Pojav forks) into the layout format this launcher uses, so they can be imported as-is.
 *
 * Supported: buttons with keyboard keys, mouse buttons, scroll, keyboard and menu actions,
 * toggle / swipe / pass-through flags, colors, borders and rounded corners, and dynamic positions.
 * Not converted: joysticks and button drawers. Skipped items are listed in the layout description.
 */
object PojavLayoutConverter {
    //Pojav positions are written as expressions in dp; they are resolved against a typical phone
    //screen, then stored as percentages so the layout scales to any device.
    private const val SCREEN_W = 914.0
    private const val SCREEN_H = 411.0
    private const val MARGIN = 2.0
    private const val EDITOR_VERSION = 12

    private val keyNames: Map<Int, String> by lazy { buildKeyNames() }
    private val androidKeyNames: Map<Int, String> by lazy { buildAndroidKeyNames() }

    /** Returns the converted layout JSON, or null when [json] is not a Pojav control file. */
    fun convertOrNull(json: String): String? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val list = root.optJSONArray("mControlDataList") ?: return null

        val styleIds = LinkedHashMap<String, String>()
        val styles = JSONArray()
        val buttons = JSONArray()
        val android = usesAndroidKeycodes(list)
        var skippedButtons = 0
        var unsupportedKeys = 0

        for (i in 0 until list.length()) {
            val b = list.optJSONObject(i) ?: continue
            val inGame = b.optBoolean("displayInGame", true)
            val inMenu = b.optBoolean("displayInMenu", true)
            if (!inGame && !inMenu) { skippedButtons++; continue }

            val w = max(5.0, b.optDouble("width", 50.0))
            val h = max(5.0, b.optDouble("height", 50.0))
            val vars = mapOf(
                "screen_width" to SCREEN_W, "screen_height" to SCREEN_H,
                "width" to w, "height" to h,
                "left" to 0.0, "top" to 0.0,
                "right" to SCREEN_W - w, "bottom" to SCREEN_H - h,
                "margin" to MARGIN, "preferred_scale" to 100.0
            )
            val xDp = evaluate(b.optString("dynamicX", "0"), vars)
            val yDp = evaluate(b.optString("dynamicY", "0"), vars)

            val events = JSONArray()
            val codes = b.optJSONArray("keycodes") ?: JSONArray()
            for (k in 0 until codes.length()) {
                val code = codes.optInt(k, 0)
                if (code == 0) continue
                val event = toEvent(code, android)
                if (event == null) unsupportedKeys++ else events.put(event)
            }
            if (events.length() == 0) { skippedButtons++; continue }

            val bg = b.optInt("bgColor", 0x4D000000)
            val stroke = b.optInt("strokeColor", -1)
            val strokeWidth = b.optInt("strokeWidth", 0).coerceIn(0, 50)
            val opacity = b.optDouble("opacity", 1.0).coerceIn(0.0, 1.0)
            val radiusDp = (b.optDouble("cornerRadius", 0.0).coerceIn(0.0, 100.0) / 100.0) * (min(w, h) / 2.0)
            val styleKey = "$bg|$stroke|$strokeWidth|$opacity|${radiusDp.roundToInt()}"
            val styleId = styleIds.getOrPut(styleKey) {
                val id = newId(12)
                styles.put(
                    JSONObject()
                        .put("name", "imported-${styleIds.size + 1}")
                        .put("uuid", id)
                        .put("animateSwap", false)
                        .put("commonStyle", true)
                        .put("lightStyle", styleConfig(opacity, bg, stroke, strokeWidth, radiusDp.roundToInt().toDouble()))
                        .put("darkStyle", styleConfig(opacity, bg, stroke, strokeWidth, radiusDp.roundToInt().toDouble()))
                )
                id
            }

            val visibility = when {
                inGame && inMenu -> "always"
                inGame -> "in_game"
                else -> "in_menu"
            }

            buttons.put(
                JSONObject()
                    .put("text", translatable(b.optString("name", "")))
                    .put("uuid", newId(18))
                    .put("position", JSONObject()
                        .put("x", toPosition(xDp, SCREEN_W - w))
                        .put("y", toPosition(yDp, SCREEN_H - h)))
                    .put("buttonSize", JSONObject()
                        .put("type", "dp")
                        .put("widthDp", w)
                        .put("heightDp", h)
                        .put("widthPercentage", 1400)
                        .put("heightPercentage", 1400)
                        .put("widthReference", "screen_height")
                        .put("heightReference", "screen_height"))
                    .put("buttonStyle", styleId)
                    .put("visibilityType", visibility)
                    .put("clickEvents", events)
                    .put("isSwipple", b.optBoolean("isSwipeable", false))
                    .put("isPenetrable", b.optBoolean("passThruEnabled", false))
                    .put("isToggleable", b.optBoolean("isToggle", false))
            )
        }

        val joysticks = root.optJSONArray("mJoystickDataList")?.length() ?: 0
        val drawers = root.optJSONArray("mDrawerDataList")?.length() ?: 0
        val description = buildString {
            append("Imported from a PojavLauncher-format layout (${buttons.length()} buttons).")
            val skipped = mutableListOf<String>()
            if (skippedButtons > 0) skipped += "$skippedButtons buttons without a usable action or hidden everywhere"
            if (unsupportedKeys > 0) skipped += "$unsupportedKeys actions with no equivalent (such as virtual mouse and GUI toggle)"
            if (joysticks > 0) skipped += "$joysticks joysticks"
            if (drawers > 0) skipped += "$drawers button drawers"
            if (skipped.isNotEmpty()) append(" Not converted: ${skipped.joinToString(", ")}.")
        }

        val layer = JSONObject()
            .put("name", "main")
            .put("uuid", newId(12))
            .put("hide", false)
            .put("visibilityType", "always")
            .put("normalButtons", buttons)

        return JSONObject()
            .put("info", JSONObject()
                .put("name", translatable("Imported (Pojav)"))
                .put("author", translatable("Imported"))
                .put("description", translatable(description))
                .put("versionCode", 0)
                .put("versionName", "pojav-import"))
            .put("layers", JSONArray().put(layer))
            .put("styles", styles)
            .put("joystickStyles", JSONArray())
            .put("editorVersion", EDITOR_VERSION)
            .toString()
    }

    /**
     * Newer Pojav-family launchers (including Mojo) store Android key codes, older ones store GLFW
     * codes. Pick the family from the codes that appear in the file.
     */
    private fun usesAndroidKeycodes(list: JSONArray): Boolean {
        var glfwOnly = 0
        for (i in 0 until list.length()) {
            val codes = list.optJSONObject(i)?.optJSONArray("keycodes") ?: continue
            for (k in 0 until codes.length()) {
                val c = codes.optInt(k, 0)
                if (c >= 256) return false
                if (c == 65 || c in 77..90) glfwOnly++
            }
        }
        return glfwOnly < 3
    }

    private fun toEvent(code: Int, android: Boolean): JSONObject? {
        if (code > 0) {
            val name = (if (android) androidKeyNames else keyNames)[code] ?: return null
            return JSONObject().put("type", "key").put("key", name)
        }
        val launcher = when (code) {
            -1 -> "launcher.event.switch_ime"
            -3 -> "GLFW_MOUSE_BUTTON_LEFT"
            -4 -> "GLFW_MOUSE_BUTTON_RIGHT"
            -6 -> "GLFW_MOUSE_BUTTON_MIDDLE"
            -7 -> "launcher.event.scroll_up.single"
            -8 -> "launcher.event.scroll_down.single"
            -9 -> "launcher.event.switch_menu"
            else -> return null
        }
        return JSONObject().put("type", "launcher_event").put("key", launcher)
    }

    private fun toPosition(valueDp: Double, availableDp: Double): Int =
        ((valueDp / max(1.0, availableDp)) * 10000.0).roundToInt().coerceIn(0, 10000)

    private fun unsigned(color: Int): Long = color.toLong() and 0xFFFFFFFFL

    private fun pressedColor(color: Int): Int {
        val a = min(255, (color ushr 24) + 80)
        fun mix(ch: Int) = (ch + (255 - ch) * 0.3).roundToInt()
        val r = mix((color shr 16) and 255)
        val g = mix((color shr 8) and 255)
        val bl = mix(color and 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or bl
    }

    private fun radius(r: Double) = JSONObject()
        .put("topStart", r).put("topEnd", r).put("bottomEnd", r).put("bottomStart", r)

    private fun styleConfig(alpha: Double, bg: Int, stroke: Int, strokeWidth: Int, radiusDp: Double) = JSONObject()
        .put("alpha", alpha)
        .put("pressedAlpha", alpha)
        .put("backgroundColor", unsigned(bg))
        .put("pressedBackgroundColor", unsigned(pressedColor(bg)))
        .put("contentColor", 0xFFFFFFFFL)
        .put("pressedContentColor", 0xFFFFFFFFL)
        .put("borderWidth", strokeWidth)
        .put("pressedBorderWidth", strokeWidth)
        .put("borderColor", unsigned(stroke))
        .put("pressedBorderColor", unsigned(stroke))
        .put("borderRadius", radius(radiusDp))
        .put("pressedBorderRadius", radius(radiusDp))

    private fun translatable(text: String) = JSONObject().put("default", text).put("matchQueue", JSONArray())

    private fun newId(length: Int) = UUID.randomUUID().toString().replace("-", "").take(length)

    private fun buildAndroidKeyNames(): Map<Int, String> {
        val m = HashMap<Int, String>()
        for (i in 0..25) m[29 + i] = "GLFW_KEY_${'A' + i}"
        for (i in 0..9) m[7 + i] = "GLFW_KEY_$i"
        m[62] = "GLFW_KEY_SPACE"; m[66] = "GLFW_KEY_ENTER"; m[67] = "GLFW_KEY_BACKSPACE"
        m[112] = "GLFW_KEY_DELETE"; m[61] = "GLFW_KEY_TAB"; m[111] = "GLFW_KEY_ESCAPE"
        m[59] = "GLFW_KEY_LEFT_SHIFT"; m[60] = "GLFW_KEY_RIGHT_SHIFT"
        m[113] = "GLFW_KEY_LEFT_CONTROL"; m[114] = "GLFW_KEY_RIGHT_CONTROL"
        m[57] = "GLFW_KEY_LEFT_ALT"; m[58] = "GLFW_KEY_RIGHT_ALT"
        m[19] = "GLFW_KEY_UP"; m[20] = "GLFW_KEY_DOWN"; m[21] = "GLFW_KEY_LEFT"; m[22] = "GLFW_KEY_RIGHT"
        for (n in 1..12) m[130 + n] = "GLFW_KEY_F$n"
        m[68] = "GLFW_KEY_GRAVE_ACCENT"; m[69] = "GLFW_KEY_MINUS"; m[70] = "GLFW_KEY_EQUAL"
        m[71] = "GLFW_KEY_LEFT_BRACKET"; m[72] = "GLFW_KEY_RIGHT_BRACKET"; m[73] = "GLFW_KEY_BACKSLASH"
        m[74] = "GLFW_KEY_SEMICOLON"; m[75] = "GLFW_KEY_APOSTROPHE"; m[76] = "GLFW_KEY_SLASH"
        m[55] = "GLFW_KEY_COMMA"; m[56] = "GLFW_KEY_PERIOD"
        m[92] = "GLFW_KEY_PAGE_UP"; m[93] = "GLFW_KEY_PAGE_DOWN"; m[122] = "GLFW_KEY_HOME"
        m[123] = "GLFW_KEY_END"; m[124] = "GLFW_KEY_INSERT"; m[115] = "GLFW_KEY_CAPS_LOCK"
        for (n in 0..9) m[144 + n] = "GLFW_KEY_KP_$n"
        return m
    }

    private fun buildKeyNames(): Map<Int, String> {
        val m = HashMap<Int, String>()
        for (c in 'A'..'Z') m[c.code] = "GLFW_KEY_$c"
        for (c in '0'..'9') m[c.code] = "GLFW_KEY_$c"
        m[32] = "GLFW_KEY_SPACE"; m[39] = "GLFW_KEY_APOSTROPHE"; m[44] = "GLFW_KEY_COMMA"
        m[45] = "GLFW_KEY_MINUS"; m[46] = "GLFW_KEY_PERIOD"; m[47] = "GLFW_KEY_SLASH"
        m[59] = "GLFW_KEY_SEMICOLON"; m[61] = "GLFW_KEY_EQUAL"; m[91] = "GLFW_KEY_LEFT_BRACKET"
        m[92] = "GLFW_KEY_BACKSLASH"; m[93] = "GLFW_KEY_RIGHT_BRACKET"; m[96] = "GLFW_KEY_GRAVE_ACCENT"
        m[256] = "GLFW_KEY_ESCAPE"; m[257] = "GLFW_KEY_ENTER"; m[258] = "GLFW_KEY_TAB"
        m[259] = "GLFW_KEY_BACKSPACE"; m[260] = "GLFW_KEY_INSERT"; m[261] = "GLFW_KEY_DELETE"
        m[262] = "GLFW_KEY_RIGHT"; m[263] = "GLFW_KEY_LEFT"; m[264] = "GLFW_KEY_DOWN"; m[265] = "GLFW_KEY_UP"
        m[266] = "GLFW_KEY_PAGE_UP"; m[267] = "GLFW_KEY_PAGE_DOWN"; m[268] = "GLFW_KEY_HOME"; m[269] = "GLFW_KEY_END"
        m[280] = "GLFW_KEY_CAPS_LOCK"; m[281] = "GLFW_KEY_SCROLL_LOCK"; m[282] = "GLFW_KEY_NUM_LOCK"
        m[283] = "GLFW_KEY_PRINT_SCREEN"; m[284] = "GLFW_KEY_PAUSE"
        for (n in 1..12) m[289 + n] = "GLFW_KEY_F$n"
        for (n in 0..9) m[320 + n] = "GLFW_KEY_KP_$n"
        m[330] = "GLFW_KEY_KP_DECIMAL"; m[331] = "GLFW_KEY_KP_DIVIDE"; m[332] = "GLFW_KEY_KP_MULTIPLY"
        m[333] = "GLFW_KEY_KP_SUBTRACT"; m[334] = "GLFW_KEY_KP_ADD"; m[335] = "GLFW_KEY_KP_ENTER"
        m[340] = "GLFW_KEY_LEFT_SHIFT"; m[341] = "GLFW_KEY_LEFT_CONTROL"; m[342] = "GLFW_KEY_LEFT_ALT"
        m[344] = "GLFW_KEY_RIGHT_SHIFT"; m[345] = "GLFW_KEY_RIGHT_CONTROL"; m[346] = "GLFW_KEY_RIGHT_ALT"
        return m
    }

    // ---- tiny arithmetic evaluator for Pojav's "dynamicX / dynamicY" expressions

    private fun evaluate(expr: String, vars: Map<String, Double>): Double {
        val replaced = Regex("\\$\\{([a-z_]+)\\}").replace(expr) { match ->
            val v = vars[match.groupValues[1]] ?: 0.0
            "(" + String.format(Locale.US, "%.4f", v) + ")"
        }
        return ExpressionParser(replaced).parse()
    }

    private class ExpressionParser(private val s: String) {
        private var i = 0

        fun parse(): Double {
            val v = expression()
            return if (v.isFinite()) v else 0.0
        }

        private fun skip() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun expression(): Double {
            var v = term()
            while (true) {
                skip()
                if (i < s.length && (s[i] == '+' || s[i] == '-')) {
                    val op = s[i++]
                    val r = term()
                    v = if (op == '+') v + r else v - r
                } else return v
            }
        }

        private fun term(): Double {
            var v = factor()
            while (true) {
                skip()
                if (i < s.length && (s[i] == '*' || s[i] == '/')) {
                    val op = s[i++]
                    val r = factor()
                    v = if (op == '*') v * r else if (r == 0.0) 0.0 else v / r
                } else return v
            }
        }

        private fun factor(): Double {
            skip()
            if (i >= s.length) return 0.0
            return when (s[i]) {
                '-' -> { i++; -factor() }
                '+' -> { i++; factor() }
                '(' -> {
                    i++
                    val v = expression()
                    skip()
                    if (i < s.length && s[i] == ')') i++
                    v
                }
                else -> if (s[i].isLetter()) function() else number()
            }
        }

        /** px(x) and dp(x) convert units in Pojav; here everything is already dp, so they return x. */
        private fun function(): Double {
            while (i < s.length && (s[i].isLetter() || s[i] == '_')) i++
            skip()
            if (i < s.length && s[i] == '(') {
                i++
                val v = expression()
                skip()
                if (i < s.length && s[i] == ')') i++
                return v
            }
            return 0.0
        }

        private fun number(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (i > start && i < s.length && (s[i] == 'e' || s[i] == 'E')) {
                var j = i + 1
                if (j < s.length && (s[j] == '+' || s[j] == '-')) j++
                if (j < s.length && s[j].isDigit()) {
                    while (j < s.length && s[j].isDigit()) j++
                    i = j
                }
            }
            if (i == start) { i++; return 0.0 }
            return s.substring(start, i).toDoubleOrNull() ?: 0.0
        }
    }
}
