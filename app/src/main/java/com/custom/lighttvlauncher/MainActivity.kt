package com.custom.lighttvlauncher

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Random

data class AppItem(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val isPinned: Boolean = false
)

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var wallpaperView: ScenicWallpaperView
    private val prefs by lazy { getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootFrame = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Слой полноэкранных векторных обоев (0 МБ нагрузки на ОЗУ)
        val savedTheme = prefs.getInt("wallpaper_theme", 0)
        wallpaperView = ScenicWallpaperView(this).apply {
            themeIndex = savedTheme
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        rootFrame.addView(wallpaperView)

        // 2. Слой интерфейса (верхняя панель + нижняя полоса приложений в стиле Apple TV)
        val contentLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(64, 44, 64, 44)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Верхняя панель: крупные часы слева, кнопки управления справа
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val clockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val timeClock = TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = null
            textSize = 48f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setShadowLayer(12f, 0f, 4f, Color.parseColor("#80000000"))
        }

        val dateClock = TextClock(this).apply {
            format24Hour = "EEEE, d MMMM"
            format12Hour = null
            textSize = 15f
            setTextColor(Color.parseColor("#D0DCEB"))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setShadowLayer(8f, 0f, 2f, Color.parseColor("#80000000"))
        }

        clockContainer.addView(timeClock)
        clockContainer.addView(dateClock)

        val wallpaperBtn = createTopPillButton("🎨  Фон") {
            val nextTheme = (wallpaperView.themeIndex + 1) % 4
            wallpaperView.themeIndex = nextTheme
            wallpaperView.invalidate()
            prefs.edit().putInt("wallpaper_theme", nextTheme).apply()
            val names = arrayOf("Северное сияние", "Закат в горах", "Неоновый горизонт", "Глубокий космос")
            Toast.makeText(this, "Фон: ${names[nextTheme]}", Toast.LENGTH_SHORT).show()
        }

        val settingsBtn = createTopPillButton("⚙  Настройки") {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).leftMargin = 16
        }

        topBar.addView(clockContainer)
        topBar.addView(wallpaperBtn)
        topBar.addView(settingsBtn)

        // Пустое пространство посередине, чтобы любоваться обоями
        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        // Подпись над доком приложений
        val dockLabel = TextView(this).apply {
            text = "ПРИЛОЖЕНИЯ  •  Удерживайте ОК для закрепления или скрытия"
            textSize = 12f
            letterSpacing = 0.08f
            setTextColor(Color.parseColor("#99FFFFFF"))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 16 }
        }

        // Нижняя горизонтальная полоса крупных стеклянных карточек
        recyclerView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity, LinearLayoutManager.HORIZONTAL, false)
            itemAnimator = null
            clipToPadding = false
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                220
            )
        }

        contentLayout.addView(topBar)
        contentLayout.addView(spacer)
        contentLayout.addView(dockLabel)
        contentLayout.addView(recyclerView)

        rootFrame.addView(contentLayout)
        setContentView(rootFrame)

        loadApps()
    }

    private fun createTopPillButton(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.WHITE)
            setPadding(28, 14, 28, 14)
            isFocusable = true
            isFocusableInTouchMode = true
            background = createGlassPill(false)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnFocusChangeListener { v, hasFocus ->
                v.background = createGlassPill(hasFocus)
                (v as TextView).setTextColor(if (hasFocus) Color.parseColor("#0B0F19") else Color.WHITE)
                v.animate().scaleX(if (hasFocus) 1.06f else 1.0f).scaleY(if (hasFocus) 1.06f else 1.0f).setDuration(110).start()
            }
            setOnClickListener { onClick() }
        }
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

    private fun createGlassCard(focused: Boolean, isPinned: Boolean): Drawable {
        return GradientDrawable().apply {
            cornerRadius = 26f
            if (focused) {
                setColor(Color.parseColor("#E6FFFFFF"))
                setStroke(4, Color.parseColor("#38BDF8"))
            } else {
                setColor(Color.parseColor(if (isPinned) "#661E293B" else "#4D0F172A"))
                setStroke(2, Color.parseColor(if (isPinned) "#55FFFFFF" else "#26FFFFFF"))
            }
        }
    }

    private fun createGlassPill(focused: Boolean): Drawable {
        return GradientDrawable().apply {
            cornerRadius = 50f
            if (focused) {
                setColor(Color.WHITE)
            } else {
                setColor(Color.parseColor("#550F172A"))
                setStroke(2, Color.parseColor("#33FFFFFF"))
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
                setPadding(20, 20, 20, 18)
                isFocusable = true
                isFocusableInTouchMode = true
                clipChildren = false
                clipToPadding = false
                layoutParams = ViewGroup.MarginLayoutParams(210, 195).apply {
                    setMargins(0, 10, 22, 10)
                }
            }

            val iconView = ImageView(parent.context).apply {
                layoutParams = LinearLayout.LayoutParams(96, 96).apply {
                    bottomMargin = 14
                }
            }

            val titleView = TextView(parent.context).apply {
                textSize = 14f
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
            holder.titleView.setTextColor(Color.parseColor("#E2E8F0"))
            holder.container.background = createGlassCard(false, item.isPinned)

            holder.container.setOnFocusChangeListener { v, hasFocus ->
                v.background = createGlassCard(hasFocus, item.isPinned)
                holder.titleView.setTextColor(if (hasFocus) Color.parseColor("#0F172A") else Color.parseColor("#E2E8F0"))
                v.animate()
                    .scaleX(if (hasFocus) 1.08f else 1.0f)
                    .scaleY(if (hasFocus) 1.08f else 1.0f)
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

    // Встроенный генератор 4K-сцен (рисуется видеочипом без расхода памяти)
    class ScenicWallpaperView(context: Context) : View(context) {
        var themeIndex: Int = 0
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w == 0f || h == 0f) return

            when (themeIndex) {
                0 -> drawAurora(canvas, w, h)
                1 -> drawSunsetMountains(canvas, w, h)
                2 -> drawNeonHorizon(canvas, w, h)
                else -> drawDeepSpace(canvas, w, h)
            }

            // Мягкая затемняющая виньетка снизу и сверху для идеальной читаемости текста
            paint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(
                    Color.parseColor("#66000000"),
                    Color.TRANSPARENT,
                    Color.TRANSPARENT,
                    Color.parseColor("#B3050811")
                ),
                floatArrayOf(0f, 0.25f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        }

        private fun drawAurora(canvas: Canvas, w: Float, h: Float) {
            paint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(Color.parseColor("#040B16"), Color.parseColor("#0A1F33"), Color.parseColor("#07131E")),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)

            drawStars(canvas, w, h * 0.65f, 70, 42)

            // Свечение северного сияния
            paint.shader = RadialGradient(
                w * 0.6f, h * 0.32f, w * 0.55f,
                intArrayOf(Color.parseColor("#5510B981"), Color.parseColor("#223B82F6"), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(w * 0.6f, h * 0.32f, w * 0.55f, paint)
            paint.shader = null

            // Силуэты гор
            drawMountainLayer(canvas, w, h, 0.66f, 0.52f, Color.parseColor("#0A1624"), 11)
            drawMountainLayer(canvas, w, h, 0.74f, 0.62f, Color.parseColor("#060D17"), 22)
        }

        private fun drawSunsetMountains(canvas: Canvas, w: Float, h: Float) {
            paint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(Color.parseColor("#1A103C"), Color.parseColor("#6D28D9"), Color.parseColor("#EA580C"), Color.parseColor("#FBBF24")),
                floatArrayOf(0f, 0.35f, 0.62f, 0.78f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)
            paint.shader = null

            // Солнце
            paint.color = Color.parseColor("#FEF3C7")
            canvas.drawCircle(w * 0.5f, h * 0.56f, h * 0.13f, paint)

            drawMountainLayer(canvas, w, h, 0.60f, 0.48f, Color.parseColor("#3B174A"), 33)
            drawMountainLayer(canvas, w, h, 0.68f, 0.56f, Color.parseColor("#230E30"), 44)
            drawMountainLayer(canvas, w, h, 0.76f, 0.65f, Color.parseColor("#11071A"), 55)
        }

        private fun drawNeonHorizon(canvas: Canvas, w: Float, h: Float) {
            paint.shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(Color.parseColor("#090418"), Color.parseColor("#1E1B4B"), Color.parseColor("#311042")),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)

            drawStars(canvas, w, h * 0.5f, 50, 99)

            // Неоновый диск
            paint.shader = LinearGradient(
                0f, h * 0.3f, 0f, h * 0.62f,
                intArrayOf(Color.parseColor("#F43F5E"), Color.parseColor("#F59E0B")),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(w * 0.5f, h * 0.48f, h * 0.17f, paint)
            paint.shader = null

            // Горизонт и световая полоса
            paint.color = Color.parseColor("#0B0719")
            canvas.drawRect(0f, h * 0.58f, w, h, paint)

            paint.color = Color.parseColor("#EC4899")
            paint.strokeWidth = 3f
            canvas.drawLine(0f, h * 0.58f, w, h * 0.58f, paint)

            // Перспективная сетка
            paint.color = Color.parseColor("#44EC4899")
            paint.strokeWidth = 2f
            for (i in -8..8) {
                canvas.drawLine(w * 0.5f + i * (w * 0.04f), h * 0.58f, w * 0.5f + i * (w * 0.16f), h, paint)
            }
            for (j in 1..5) {
                val y = h * 0.58f + (h * 0.42f) * (j * j / 25f)
                canvas.drawLine(0f, y, w, y, paint)
            }
        }

        private fun drawDeepSpace(canvas: Canvas, w: Float, h: Float) {
            paint.shader = RadialGradient(
                w * 0.35f, h * 0.4f, w * 0.75f,
                intArrayOf(Color.parseColor("#172554"), Color.parseColor("#090D16"), Color.parseColor("#030508")),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, w, h, paint)

            paint.shader = RadialGradient(
                w * 0.75f, h * 0.3f, w * 0.4f,
                intArrayOf(Color.parseColor("#336366F1"), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP
            )
            canvas.drawCircle(w * 0.75f, h * 0.3f, w * 0.4f, paint)
            paint.shader = null

            drawStars(canvas, w, h * 0.85f, 110, 77)
        }

        private fun drawStars(canvas: Canvas, w: Float, maxH: Float, count: Int, seed: Long) {
            val rnd = Random(seed)
            for (i in 0 until count) {
                val sx = rnd.nextFloat() * w
                val sy = rnd.nextFloat() * maxH
                val radius = 1f + rnd.nextFloat() * 1.8f
                paint.color = Color.argb(100 + rnd.nextInt(155), 255, 255, 255)
                canvas.drawCircle(sx, sy, radius, paint)
            }
        }

        private fun drawMountainLayer(canvas: Canvas, w: Float, h: Float, baseRatio: Float, peakRatio: Float, color: Int, seed: Long) {
            val rnd = Random(seed)
            path.reset()
            path.moveTo(0f, h)
            path.lineTo(0f, h * baseRatio)
            val steps = 8
            val stepW = w / steps
            for (i in 1..steps) {
                val px = i * stepW
                val py = h * (peakRatio + rnd.nextFloat() * (baseRatio - peakRatio))
                path.lineTo(px, py)
            }
            path.lineTo(w, h)
            path.close()
            paint.color = color
            canvas.drawPath(path, paint)
        }
    }
}
