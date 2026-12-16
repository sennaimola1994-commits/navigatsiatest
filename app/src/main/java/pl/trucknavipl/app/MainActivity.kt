package pl.trucknavipl.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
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
        val items = arrayOf(
            "Маршрут",
            "Настройка окна навигации",
            "Профиль грузовика",
            "Камера",
            "Выход из навигации"
        )

        AlertDialog.Builder(this)
            .setTitle("Главное меню")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showRouteDialog()
                    1 -> showComingSoon("Настройка окна навигации")
                    2 -> showComingSoon("Профиль грузовика")
                    3 -> showComingSoon("Камера")
                    4 -> finishAffinity()
                }
            }
            .setNegativeButton("Закрыть", null)
            .show()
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
