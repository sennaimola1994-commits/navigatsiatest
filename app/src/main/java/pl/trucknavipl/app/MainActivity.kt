package pl.trucknavipl.app

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView

class MainActivity : Activity() {

    private val backgroundColor = Color.rgb(7, 16, 28)
    private val panelColor = Color.rgb(13, 29, 46)
    private val accentColor = Color.rgb(45, 190, 255)
    private val mutedColor = Color.rgb(164, 190, 211)

    private lateinit var mapView: MapView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        val root = FrameLayout(this).apply {
            setBackgroundColor(backgroundColor)
        }

        mapView = MapView(this)
        mapView.onCreate(savedInstanceState)
        root.addView(
            mapView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // Верхняя панель: название, указатели полос и скорость.
        val topPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(10))
            background = rounded(panelColor, 18)
            elevation = dp(8).toFloat()
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandRow.addView(label("TRUCK NAVI", 18f, Color.WHITE, true), weightParams())
        brandRow.addView(label("PL  •  GPS", 11f, accentColor, true))

        val guidanceRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val lanes = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(20, 48, 70), 12)
            setPadding(dp(8), dp(7), dp(8), dp(7))
        }
        lanes.addView(lane("↖", "A2"))
        lanes.addView(lane("↑", "прямо"))
        lanes.addView(lane("↗", "съезд"))
        guidanceRow.addView(lanes, LinearLayout.LayoutParams(0, dp(64), 1f))

        val speedCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(20, 48, 70), 12)
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        val currentSpeed = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        currentSpeed.addView(label("--", 27f, Color.WHITE, true))
        currentSpeed.addView(label("км/ч", 10f, mutedColor))
        val speedLimit = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), 0, 0, 0)
        }
        speedLimit.addView(label("80", 22f, accentColor, true))
        speedLimit.addView(label("лимит", 10f, mutedColor))
        speedCard.addView(currentSpeed)
        speedCard.addView(speedLimit)
        val speedParams = LinearLayout.LayoutParams(dp(142), dp(64))
        speedParams.setMargins(dp(8), 0, 0, 0)
        guidanceRow.addView(speedCard, speedParams)

        topPanel.addView(brandRow)
        val gap = View(this)
        topPanel.addView(gap, LinearLayout.LayoutParams(1, dp(9)))
        topPanel.addView(guidanceRow)

        root.addView(
            topPanel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply {
                setMargins(dp(12), dp(12), dp(12), 0)
            }
        )

        // Нижняя карточка маршрута и панель быстрых разделов.
        val bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panelColor, 20)
            setPadding(dp(14), dp(13), dp(14), dp(12))
            elevation = dp(10).toFloat()
        }

        val destinationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        destinationRow.addView(label("МАРШРУТ", 11f, accentColor, true), weightParams())
        destinationRow.addView(label("Ожидание маршрута", 12f, mutedColor))
        bottomPanel.addView(destinationRow)

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(12))
        }
        metrics.addView(metric("-- км", "до пункта"), weightParams())
        metrics.addView(metric("--:--", "в пути"), weightParams())
        metrics.addView(metric("--:--", "прибытие"), weightParams())
        bottomPanel.addView(metrics)

        val separator = View(this).apply { setBackgroundColor(Color.rgb(39, 63, 83)) }
        bottomPanel.addView(separator, LinearLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, dp(1)
        ))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }
        actions.addView(action("⌕", "Маршрут") { showRouteDialog() }, weightParams())
        actions.addView(action("P", "Паркинг") { showComingSoon("Поиск парковок") }, weightParams())
        actions.addView(action("⛽", "Топливо") { showComingSoon("Поиск заправок") }, weightParams())
        actions.addView(action("☰", "Меню") { showMainMenu() }, weightParams())
        bottomPanel.addView(actions)

        root.addView(
            bottomPanel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                setMargins(dp(12), 0, dp(12), dp(12))
            }
        )

        // Кнопка центрирования карты.
        val recenter = TextView(this).apply {
            text = "◎"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(accentColor)
            background = rounded(panelColor, 16)
            elevation = dp(8).toFloat()
            setOnClickListener {
                mapView.getMapAsync { map ->
                    map.animateCamera(
                        org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                            LatLng(51.9194, 19.1451), 6.0
                        )
                    )
                }
            }
        }
        root.addView(
            recenter,
            FrameLayout.LayoutParams(dp(52), dp(52), Gravity.END or Gravity.CENTER_VERTICAL)
                .apply { setMargins(0, 0, dp(14), dp(105)) }
        )

        setContentView(root)

        mapView.getMapAsync { map ->
            map.setStyle("https://tiles.openfreemap.org/styles/liberty")
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(51.9194, 19.1451))
                .zoom(5.5)
                .build()
        }
    }

    private fun showMainMenu() {
        val dialog = Dialog(this)
        val menuRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(9, 20, 34), Color.rgb(14, 35, 54), Color.rgb(7, 17, 29))
            ).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.rgb(43, 91, 122))
            }
            setPadding(dp(18), dp(18), dp(18), dp(14))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        heading.addView(label("TRUCK NAVI", 11f, accentColor, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.16f
        })
        heading.addView(TextView(this).apply {
            text = "Главное меню"
            textSize = 25f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.START
            setPadding(0, dp(3), 0, 0)
        })
        header.addView(heading)

        val closeButton = TextView(this).apply {
            text = "×"
            textSize = 27f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(24, 48, 68), 14)
            isClickable = true
            isFocusable = true
            contentDescription = "Закрыть меню"
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(closeButton, LinearLayout.LayoutParams(dp(42), dp(42)))
        menuRoot.addView(header)

        val description = TextView(this).apply {
            text = "Все инструменты водителя в одном месте"
            textSize = 12f
            setTextColor(mutedColor)
            setPadding(0, dp(7), 0, dp(15))
        }
        menuRoot.addView(description)

        val divider = View(this).apply {
            setBackgroundColor(Color.rgb(38, 69, 91))
        }
        menuRoot.addView(divider, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
        ))

        val items = listOf(
            Triple("⌖", "Маршрут", "Создать и настроить поездку"),
            Triple("☷", "Настройка окна навигации", "Элементы и вид карты"),
            Triple("P", "Парковки", "Места отдыха и стоянки"),
            Triple("⛽", "Заправки", "Дизель и сервисы"),
            Triple("Ad", "AdBlue", "Точки заправки AdBlue"),
            Triple("⚖", "Весовые пункты", "Контроль веса и ограничения"),
            Triple("€", "Платные дороги", "Оплата и дорожные сборы"),
            Triple("◷", "Тахограф", "Время вождения и отдыха"),
            Triple("⚙", "Настройки", "Параметры приложения")
        )

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, dp(8))
        }
        items.chunked(2).forEach { rowItems ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            rowItems.forEachIndexed { index, item ->
                val tile = menuTile(item.first, item.second, item.third) {
                    dialog.dismiss()
                    when (item.second) {
                        "Маршрут" -> showRouteDialog()
                        else -> showComingSoon(item.second)
                    }
                }
                val params = LinearLayout.LayoutParams(0, dp(112), 1f)
                if (index == 0) params.setMargins(0, 0, dp(7), dp(8))
                else params.setMargins(dp(7), 0, 0, dp(8))
                row.addView(tile, params)
            }
            if (rowItems.size == 1) {
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(112), 1f))
            }
            grid.addView(row)
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(grid)
        }
        menuRoot.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(7), dp(2), 0)
        }
        val footerDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accentColor)
            }
        }
        footer.addView(footerDot, LinearLayout.LayoutParams(dp(7), dp(7)))
        footer.addView(TextView(this).apply {
            text = "  TRUCK NAVI  •  ПОМОЩНИК В ДОРОГЕ"
            textSize = 9f
            setTextColor(mutedColor)
            letterSpacing = 0.08f
        })
        menuRoot.addView(footer)

        dialog.setContentView(menuRoot)
        dialog.window?.let { window ->
            window.setBackgroundDrawableResource(android.R.color.transparent)
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setDimAmount(0.78f)
            window.setLayout(
                resources.displayMetrics.widthPixels - dp(28),
                (resources.displayMetrics.heightPixels * 0.82f).toInt()
            )
            window.setGravity(Gravity.CENTER)
        }
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(
            resources.displayMetrics.widthPixels - dp(28),
            (resources.displayMetrics.heightPixels * 0.82f).toInt()
        )
    }

    private fun menuTile(
        symbol: String,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(10), dp(10), dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(22, 48, 69), Color.rgb(13, 30, 47))
            ).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.rgb(43, 79, 104))
            }
            elevation = dp(3).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = "$title. $subtitle"
            setOnClickListener { onClick() }
        }

        val iconBadge = TextView(this).apply {
            text = symbol
            textSize = if (symbol == "Ad") 15f else 23f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(12, 39, 59), 12)
        }
        tile.addView(iconBadge, LinearLayout.LayoutParams(dp(39), dp(37)))

        tile.addView(TextView(this).apply {
            text = title
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            maxLines = 2
            setPadding(0, dp(8), 0, dp(2))
        })

        tile.addView(TextView(this).apply {
            text = subtitle
            textSize = 10f
            setTextColor(mutedColor)
            maxLines = 2
        })
        return tile
    }

    private fun showRouteDialog() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }

        val addressInput = EditText(this).apply {
            hint = "Введите адрес или координаты"
            textSize = 16f
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(mutedColor)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(Color.rgb(20, 48, 70), 10)
        }
        content.addView(addressInput, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(54)
        ))

        val favoritesButton = TextView(this).apply {
            text = "☆  Выбрать адрес из избранного"
            textSize = 14f
            setTextColor(accentColor)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(14), dp(4), dp(8))
            setOnClickListener {
                showComingSoon("Избранные адреса")
            }
        }
        content.addView(favoritesButton)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Маршрут")
            .setView(content)
            .setPositiveButton("Продолжить", null)
            .setNegativeButton("Закрыть", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val destination = addressInput.text.toString().trim()
                if (destination.isEmpty()) {
                    addressInput.error = "Введите адрес или координаты"
                } else {
                    dialog.dismiss()
                    showComingSoon("Поиск маршрута: $destination")
                }
            }
        }
        dialog.show()
    }

    private fun lane(arrow: String, caption: String): View {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(7), 0, dp(7), 0)
        }
        item.addView(label(arrow, 25f, Color.WHITE, true))
        item.addView(label(caption, 9f, mutedColor))
        return item
    }

    private fun metric(value: String, caption: String): View {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        item.addView(label(value, 20f, Color.WHITE, true))
        item.addView(label(caption, 10f, mutedColor))
        return item
    }

    private fun action(symbol: String, caption: String, onClick: () -> Unit): View {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(6), dp(3), dp(6))
            minimumHeight = dp(58)
            isClickable = true
            isFocusable = true
            contentDescription = caption
            setOnClickListener { onClick() }
        }
        item.addView(label(symbol, 23f, accentColor, true))
        item.addView(label(caption, 10f, Color.WHITE))
        return item
    }

    private fun label(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.rgb(34, 65, 88))
        }

    private fun weightParams() =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun showComingSoon(feature: String) {
        Toast.makeText(this, "$feature — следующий этап разработки", Toast.LENGTH_SHORT).show()
    }

    override fun onStart() {
        super.onStart()
        mapView.onStart()
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        mapView.onPause()
        super.onPause()
    }

    override fun onStop() {
        mapView.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        mapView.onDestroy()
        super.onDestroy()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
    }
}
