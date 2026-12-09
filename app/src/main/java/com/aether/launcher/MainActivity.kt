package com.aether.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private data class Theme(val name: String, val background: Int, val foreground: Int, val muted: Int, val accent: Int)
    private val themes = listOf(
        Theme("Blush Botanical", 0xFFF8E5E7.toInt(), 0xFF34272A.toInt(), 0xFF856D70.toInt(), 0xFFD38F9B.toInt()),
        Theme("Midnight Type", 0xFF111111.toInt(), Color.WHITE, 0xFFA7A7A7.toInt(), 0xFFE7E7E7.toInt()),
        Theme("Quiet Horizon", 0xFF242426.toInt(), Color.WHITE, 0xFFC0C0C0.toInt(), 0xFFBFC0C2.toInt()),
        Theme("Noir Signature", 0xFF050506.toInt(), Color.WHITE, 0xFF9D9DA0.toInt(), 0xFFF1F1F1.toInt()),
        Theme("Cloud Garden", 0xFFDFF4FB.toInt(), 0xFF263A45.toInt(), 0xFF526F7C.toInt(), 0xFF63B5D4.toInt()),
        Theme("Violet Dusk", 0xFF14112F.toInt(), Color.WHITE, 0xFFC0B8DC.toInt(), 0xFFF2B96B.toInt()),
        Theme("Amber City", 0xFF281D19.toInt(), Color.WHITE, 0xFFD0A18B.toInt(), 0xFFF36D42.toInt()),
        Theme("Paper Minimal", 0xFFFAFAFA.toInt(), 0xFF1B1B1B.toInt(), 0xFF6B6B6B.toInt(), 0xFF2D2D2D.toInt()),
        Theme("Watercolour Journey", 0xFF26323A.toInt(), Color.WHITE, 0xFFC3C9C9.toInt(), 0xFFC94D48.toInt())
    )
    private lateinit var root: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var content: LinearLayout
    private lateinit var search: EditText
    private lateinit var favorites: MutableSet<String>
    private var allApps = false
    private var themeIndex = 0
    private var apps: List<ResolveInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("aether", MODE_PRIVATE)
        themeIndex = prefs.getInt("theme", 0).coerceIn(0, themes.lastIndex)
        favorites = prefs.getStringSet("favorites", null)?.toMutableSet() ?: mutableSetOf()
        loadApps()
        if (favorites.isEmpty()) {
            val preferred = listOf("com.whatsapp", "com.google.android.youtube", "com.facebook.katana",
                "com.google.android.gm", "com.android.chrome", "com.truecaller", "com.facebook.orca")
            preferred.forEach { p -> apps.firstOrNull { it.activityInfo.packageName == p }?.let { favorites.add(it.activityInfo.packageName) } }
            if (favorites.isEmpty()) apps.take(6).forEach { favorites.add(it.activityInfo.packageName) }
            savePrefs()
        }
        render()
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()) }
    }

    private fun savePrefs() {
        getSharedPreferences("aether", MODE_PRIVATE).edit()
            .putInt("theme", themeIndex).putStringSet("favorites", favorites.toSet()).apply()
    }

    private fun render() {
        val t = themes[themeIndex]
        window.statusBarColor = t.background
        window.navigationBarColor = t.background
        window.decorView.systemUiVisibility = if (themeIndex == 1 || themeIndex == 5 || themeIndex == 8)
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(18), dp(18))
            setBackgroundColor(t.background)
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val clock = TextClock(this).apply {
            format12Hour = "h:mm"
            format24Hour = "HH:mm"
            textSize = 42f
            setTextColor(t.foreground)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        top.addView(clock, LinearLayout.LayoutParams(0, dp(58), 1f))
        val settings = TextView(this).apply {
            text = "⋯"; textSize = 30f; gravity = Gravity.CENTER; setTextColor(t.foreground)
            setOnClickListener { showSettings() }
        }
        top.addView(settings, LinearLayout.LayoutParams(dp(42), dp(48)))
        root.addView(top)

        val date = TextView(this).apply {
            text = SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date()) + "  •  " + batteryPercent() + " battery"
            textSize = 12f; letterSpacing = 0.06f; setTextColor(t.muted)
        }
        root.addView(date)
        root.addView(TextView(this).apply {
            text = "A E T H E R"; textSize = 10f; letterSpacing = 0.28f; setTextColor(t.muted)
            setPadding(0, dp(24), 0, dp(12))
        })
        search = EditText(this).apply {
            hint = if (allApps) "Search apps" else "Find an app"
            textSize = 14f; setSingleLine(true); setTextColor(t.foreground); setHintTextColor(t.muted)
            background = rounded(t.foreground, 28, 18); setPadding(dp(14), 0, dp(14), 0)
            addTextChangedListener(SimpleWatcher { renderAppList() })
        }
        root.addView(search, LinearLayout.LayoutParams(-1, dp(42)))
        root.addView(TextView(this).apply {
            text = if (allApps) "FAVOURITES     /     ALL APPS  ·  A–Z" else "FAVOURITES     /     OPEN ALL APPS  →"
            textSize = 10f; letterSpacing = 0.1f; setTextColor(t.accent); setPadding(0, dp(22), 0, dp(12))
            setOnClickListener { allApps = !allApps; render() }
        })

        val body = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, dp(8), dp(20)) }
        scroll.addView(content)
        body.addView(scroll, LinearLayout.LayoutParams(0, -1, 1f))
        if (allApps) {
            val alphabet = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ".forEach { letter ->
                alphabet.addView(TextView(this).apply {
                    text = letter.toString(); textSize = 8f; gravity = Gravity.CENTER; setTextColor(t.muted)
                    setOnClickListener { jumpTo(letter) }
                }, LinearLayout.LayoutParams(dp(18), 0, 1f))
            }
            body.addView(alphabet, LinearLayout.LayoutParams(dp(20), -1))
        }
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        renderAppList()
    }

    private fun renderAppList() {
        if (!::content.isInitialized || !::search.isInitialized) return
        val t = themes[themeIndex]
        content.removeAllViews()
        val query = search.text.toString().trim().lowercase(Locale.getDefault())
        val visible = apps.filter { it.loadLabel(packageManager).toString().lowercase(Locale.getDefault()).contains(query) }
        val shown = if (allApps) visible else visible.filter { favorites.contains(it.activityInfo.packageName) }
        if (shown.isEmpty()) content.addView(TextView(this).apply {
            text = if (allApps) "No apps found" else "No favourites yet. Open all apps and hold an app to add it."
            setTextColor(t.muted); textSize = 13f; setPadding(0, dp(18), 0, dp(18))
        })
        shown.forEach { info ->
            val pkg = info.activityInfo.packageName
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(2), dp(8), dp(4), dp(8))
                tag = info.loadLabel(packageManager).toString().firstOrNull()?.uppercaseChar() ?: '#'
            }
            val icon = ImageView(this).apply { setImageDrawable(info.loadIcon(packageManager)) }
            row.addView(icon, LinearLayout.LayoutParams(dp(30), dp(30)))
            row.addView(TextView(this).apply {
                text = info.loadLabel(packageManager).toString(); textSize = 15f; setTextColor(t.foreground)
                setPadding(dp(14), 0, 0, 0)
            }, LinearLayout.LayoutParams(0, dp(42), 1f))
            if (allApps) row.addView(TextView(this).apply {
                text = if (favorites.contains(pkg)) "★" else "＋"; textSize = 17f; setTextColor(t.accent); gravity = Gravity.CENTER
                setOnClickListener {
                    if (favorites.contains(pkg)) favorites.remove(pkg) else favorites.add(pkg)
                    savePrefs()
                    renderAppList()
                }
            }, LinearLayout.LayoutParams(dp(30), dp(42)))
            row.setOnClickListener { packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) } }
            row.setOnLongClickListener {
                if (favorites.contains(pkg)) favorites.remove(pkg) else favorites.add(pkg)
                savePrefs(); renderAppList(); true
            }
            content.addView(row)
        }
    }

    private fun jumpTo(letter: Char) {
        val target = content.childrenOfType().firstOrNull { (it.tag as? Char) == letter }
        if (target != null) scroll.smoothScrollTo(0, target.top)
    }

    private fun showSettings() {
        val names = themes.mapIndexed { i, theme -> (if (i == themeIndex) "✓  " else "") + "${i + 1}. ${theme.name}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("AETHER themes")
            .setSingleChoiceItems(names, themeIndex) { dialog, which ->
                themeIndex = which; savePrefs(); dialog.dismiss(); render()
            }.setNeutralButton("Done", null).show()
    }

    private fun batteryPercent(): String {
        val intent = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra("level", -1) ?: -1
        val scale = intent?.getIntExtra("scale", -1) ?: -1
        return if (level >= 0 && scale > 0) "${level * 100 / scale}%" else "—%"
    }

    private fun rounded(color: Int, radius: Int, alpha: Int): GradientDrawable =
        GradientDrawable().apply { setColor((color and 0x00FFFFFF) or (alpha shl 24)); cornerRadius = dp(radius).toFloat() }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private class SimpleWatcher(val changed: () -> Unit) : android.text.TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed() }
        override fun afterTextChanged(s: android.text.Editable?) {}
    }

    private fun LinearLayout.childrenOfType(): List<LinearLayout> =
        (0 until childCount).mapNotNull { getChildAt(it) as? LinearLayout }
}
