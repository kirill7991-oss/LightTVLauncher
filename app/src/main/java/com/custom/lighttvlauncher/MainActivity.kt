package com.custom.lighttvlauncher

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

data class AppItem(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val isPinned: Boolean = false
)

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private val prefs by lazy { getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(48, 36, 48, 24)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 24 }
        }

        val clock = TextClock(this).apply {
            format24Hour = "HH:mm   •   EEE, d MMM"
            format12Hour = null
            textSize = 26f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val settingsBtn = TextView(this).apply {
            text = "⚙ Настройки"
            textSize = 16f
            setTextColor(Color.LTGRAY)
            setPadding(24, 12, 24, 12)
            isFocusable = true
            isFocusableInTouchMode = true
            background = createTileBackground(false)
            setOnFocusChangeListener { v, hasFocus ->
                v.background = createTileBackground(hasFocus)
                (v as TextView).setTextColor(if (hasFocus) Color.BLACK else Color.LTGRAY)
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        topBar.addView(clock)
        topBar.addView(settingsBtn)

        recyclerView = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 5)
            itemAnimator = null
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        rootLayout.addView(topBar)
        rootLayout.addView(recyclerView)
        setContentView(rootLayout)

        loadApps()
    }

    override fun onResume() {
        super.onResume()
        loadApps()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {}

    private fun loadApps() {
        val pm = packageManager
        val hiddenSet = prefs.getStringSet("hidden", emptySet()) ?: emptySet()
        val pinnedSet = prefs.getStringSet("pinned", emptySet()) ?: emptySet()

        val appsMap = mutableMapOf<String, AppItem>()

        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )

        for (intent in intents) {
            val resolveInfos = pm.queryIntentActivities(intent, 0)
            for (info in resolveInfos) {
                val pkg = info.activityInfo.packageName
                if (pkg == packageName || hiddenSet.contains(pkg) || appsMap.containsKey(pkg)) continue
                val label = info.loadLabel(pm).toString()
                val icon = info.loadIcon(pm)
                appsMap[pkg] = AppItem(label, pkg, icon, pinnedSet.contains(pkg))
            }
        }

        val sortedApps = appsMap.values.sortedWith(
            compareByDescending<AppItem> { it.isPinned }.thenBy { it.label.lowercase() }
        )

        recyclerView.adapter = AppsAdapter(sortedApps)
    }

    private fun showAppOptions(app: AppItem) {
        val pinnedSet = prefs.getStringSet("pinned", emptySet())?.toMutableSet() ?: mutableSetOf()
        val hiddenSet = prefs.getStringSet("hidden", emptySet())?.toMutableSet() ?: mutableSetOf()

        val pinText = if (app.isPinned) "Открепить из начала" else "Закрепить в начале (Избранное)"
        val options = arrayOf(pinText, "Скрыть приложение", "Показать все скрытые")

        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        if (app.isPinned) pinnedSet.remove(app.packageName) else pinnedSet.add(app.packageName)
                        prefs.edit().putStringSet("pinned", pinnedSet).apply()
                        loadApps()
                    }
                    1 -> {
                        hiddenSet.add(app.packageName)
                        prefs.edit().putStringSet("hidden", hiddenSet).apply()
                        loadApps()
                    }
                    2 -> {
                        prefs.edit().remove("hidden").apply()
                        loadApps()
                    }
                }
            }
            .show()
    }

    private fun createTileBackground(focused: Boolean): Drawable {
        return GradientDrawable().apply {
            cornerRadius = 16f
            if (focused) {
                setColor(Color.WHITE)
                setStroke(4, Color.CYAN)
            } else {
                setColor(Color.parseColor("#161616"))
                setStroke(2, Color.parseColor("#2A2A2A"))
            }
        }
    }

    inner class AppsAdapter(private val items: List<AppItem>) :
        RecyclerView.Adapter<AppsAdapter.ViewHolder>() {

        inner class ViewHolder(val container: LinearLayout, val iconView: ImageView, val titleView: TextView) :
            RecyclerView.ViewHolder(container)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val container = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(16, 20, 16, 20)
                isFocusable = true
                isFocusableInTouchMode = true
                background = createTileBackground(false)
                layoutParams = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    210
                ).apply {
                    setMargins(12, 12, 12, 12)
                }
            }

            val iconView = ImageView(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(96, 96).apply {
                    bottomMargin = 12
                }
            }

            val titleView = TextView(parent.context).apply {
                textSize = 14f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }

            container.addView(iconView)
            container.addView(titleView)
            return ViewHolder(container, iconView, titleView)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val item = items[position]
            holder.iconView.setImageDrawable(item.icon)
            holder.titleView.text = if (item.isPinned) "★ ${item.label}" else item.label

            holder.container.setOnFocusChangeListener { v, hasFocus ->
                v.background = createTileBackground(hasFocus)
                holder.titleView.setTextColor(if (hasFocus) Color.BLACK else Color.WHITE)
            }

            holder.container.setOnClickListener {
                val launchIntent = packageManager.getLeanbackLaunchIntentForPackage(item.packageName)
                    ?: packageManager.getLaunchIntentForPackage(item.packageName)
                if (launchIntent != null) {
                    startActivity(launchIntent)
                }
            }

            holder.container.setOnLongClickListener {
                showAppOptions(item)
                true
            }
        }

        override fun getItemCount() = items.size
    }
}
