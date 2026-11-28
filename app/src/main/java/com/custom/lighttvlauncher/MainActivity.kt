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
import android.view.View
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

        // Благородный глубокий градиент (не грузит ОЗУ, но дает объем)
        val bgGradient = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#0B0F19"),
                Color.parseColor("#131B2E"),
                Color.parseColor("#090C12")
            )
        )

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bgGradient
            setPadding(64, 44, 64, 32)
        }

        // Верхняя панель: минималистичные часы + аккуратная кнопка настроек
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 36 }
        }

        val clockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val timeClock = TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = null
            textSize = 36f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }

        val dateClock = TextClock(this).apply {
            format24Hour = "EEEE, d MMMM"
            format12Hour = null
            textSize = 14f
            setTextColor(Color.parseColor("#8A99B8"))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

        clockContainer.addView(timeClock)
        clockContainer.addView(dateClock)

        val settingsBtn = TextView(this).apply {
            text = "⚙  Система"
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.parseColor("#B0BED9"))
            setPadding(28, 14, 28, 14)
            isFocusable = true
            isFocusableInTouchMode = true
            background = createPillBackground(false)
            setOnFocusChangeListener { v, hasFocus ->
                v.background = createPillBackground(hasFocus)
                (v as TextView).setTextColor(if (hasFocus) Color.parseColor("#0B0F19") else Color.parseColor("#B0BED9"))
                v.animate().scaleX(if (hasFocus) 1.05f else 1.0f).scaleY(if (hasFocus) 1.05f else 1.0f).setDuration(120).start()
            }
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }

        topBar.addView(clockContainer)
        topBar.addView(settingsBtn)

        // Сетка на 4 крупные колонки с просторными отступами
        recyclerView = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 4)
            itemAnimator = null
            clipToPadding = false
            clipChildren = false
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

    private fun createCardBackground(focused: Boolean, isPinned: Boolean): Drawable {
        return GradientDrawable().apply {
            cornerRadius = 28f
            if (focused) {
                setColor(Color.parseColor("#253352"))
                setStroke(5, Color.parseColor("#38BDF8")) // Неоново-голубой контур фокуса
            } else {
                setColor(Color.parseColor(if (isPinned) "#192236" else "#141B29"))
                setStroke(2, Color.parseColor(if (isPinned) "#2C3D5E" else "#1F293D"))
            }
        }
    }

    private fun createPillBackground(focused: Boolean): Drawable {
        return GradientDrawable().apply {
            cornerRadius = 50f
            if (focused) {
                setColor(Color.parseColor("#38BDF8"))
            } else {
                setColor(Color.parseColor("#182236"))
                setStroke(2, Color.parseColor("#2A3954"))
            }
        }
    }

    inner class AppsAdapter(private val items: List<AppItem>) :
        RecyclerView.Adapter<AppsAdapter.ViewHolder>() {

        inner class ViewHolder(
            val container: LinearLayout,
            val iconView: ImageView,
            val titleView: TextView
        ) : RecyclerView.ViewHolder(container)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val container = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(20, 24, 20, 20)
                isFocusable = true
                isFocusableInTouchMode = true
                clipChildren = false
                clipToPadding = false
                layoutParams = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    240
                ).apply {
                    setMargins(18, 18, 18, 18)
                }
            }

            val iconView = ImageView(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(112, 112).apply {
                    bottomMargin = 16
                }
            }

            val titleView = TextView(parent.context).apply {
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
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
            holder.titleView.text = item.label
            holder.titleView.setTextColor(Color.parseColor("#94A3B8"))
            holder.container.background = createCardBackground(false, item.isPinned)

            holder.container.setOnFocusChangeListener { v, hasFocus ->
                v.background = createCardBackground(hasFocus, item.isPinned)
                holder.titleView.setTextColor(if (hasFocus) Color.WHITE else Color.parseColor("#94A3B8"))
                // Легкое парящее увеличение активной карточки
                v.animate()
                    .scaleX(if (hasFocus) 1.07f else 1.0f)
                    .scaleY(if (hasFocus) 1.07f else 1.0f)
                    .setDuration(110)
                    .start()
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
