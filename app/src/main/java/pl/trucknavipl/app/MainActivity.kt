package pl.trucknavipl.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.LinearLayout
import android.text.InputType
import android.widget.TextView
import android.widget.Toast

import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapView
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    private val backgroundColor = Color.rgb(7, 16, 28)
    private val panelColor = Color.rgb(13, 29, 46)
    private val accentColor = Color.rgb(45, 190, 255)
    private val mutedColor = Color.rgb(164, 190, 211)

    private lateinit var mapView: MapView
    private lateinit var rootLayout: FrameLayout
    private var selectedMapPoint: LatLng? = null
    private var mapPointMarker: TextView? = null
    private var mapPointMenu: LinearLayout? = null
    private var routeSearchPanel: LinearLayout? = null
    private var citySelectionMode = false
    private val geocodingExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        rootLayout = FrameLayout(this).apply {
            setBackgroundColor(backgroundColor)
        }

        mapView = MapView(this)
        mapView.onCreate(savedInstanceState)
        rootLayout.addView(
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

        rootLayout.addView(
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
        actions.addView(action("⌖", "Маршрут") { showRouteSearch() }, weightParams())
        actions.addView(action("P", "Паркинг") { showComingSoon("Поиск парковок") }, weightParams())
        actions.addView(action("⛽", "Топливо") { showComingSoon("Поиск заправок") }, weightParams())
        actions.addView(action("☰", "Меню") { showComingSoon("Главное меню") }, weightParams())
        bottomPanel.addView(actions)

        rootLayout.addView(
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
        rootLayout.addView(
            recenter,
            FrameLayout.LayoutParams(dp(52), dp(52), Gravity.END or Gravity.CENTER_VERTICAL)
                .apply { setMargins(0, 0, dp(14), dp(105)) }
        )

        setContentView(rootLayout)

        mapView.getMapAsync { map ->
            map.setStyle("https://tiles.openfreemap.org/styles/liberty")
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(51.9194, 19.1451))
                .zoom(5.5)
                .build()

            map.addOnMapClickListener { point ->
                if (citySelectionMode) {
                    citySelectionMode = false
                    showMapPointActions(point)
                } else {
                    showMapPointActions(point)
                }
                true
            }
        }
    }


    // Контекстные действия для выбранной точки карты.
    private fun showMapPointActions(point: LatLng) {
        selectedMapPoint = point
        mapPointMarker?.let { rootLayout.removeView(it) }
        mapPointMenu?.let { rootLayout.removeView(it) }

        mapView.getMapAsync { map ->
            val screenPoint = map.projection.toScreenLocation(point)
            val marker = TextView(this).apply {
                text = "➤"
                textSize = 25f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = rounded(Color.rgb(25, 28, 32), 24)
                elevation = dp(12).toFloat()
                rotation = 45f
            }
            val markerSize = dp(46)
            val markerParams = FrameLayout.LayoutParams(markerSize, markerSize).apply {
                leftMargin = (screenPoint.x.toInt() - markerSize / 2).coerceIn(0, resources.displayMetrics.widthPixels - markerSize)
                topMargin = (screenPoint.y.toInt() - markerSize / 2).coerceIn(0, resources.displayMetrics.heightPixels - markerSize)
            }
            rootLayout.addView(marker, markerParams)
            mapPointMarker = marker
            showPointMenu(point)
        }
    }

    private fun showPointMenu(point: LatLng) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.rgb(20, 22, 25), 18)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            elevation = dp(16).toFloat()
        }

        panel.addView(label("ВЫБРАННАЯ ТОЧКА", 10f, mutedColor, true))
        panel.addView(label(
            String.format(java.util.Locale.US, "%.5f, %.5f", point.latitude, point.longitude),
            11f, Color.WHITE
        ).apply { setPadding(0, dp(7), 0, dp(10)) })

        panel.addView(pointAction("➤", "Начать движение") {
            val prefs = getSharedPreferences("truck_navi_route", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("destination", "${point.latitude},${point.longitude}")
                .putString("via_points", "")
                .putString("route_request", "BUILD_TO_DESTINATION")
                .putLong("route_request_id", System.currentTimeMillis())
                .apply()
            closePointMenu()
            Toast.makeText(this, "Точка назначена конечной. Для построения дороги нужен подключённый грузовой маршрутизатор.", Toast.LENGTH_LONG).show()
        })
        panel.addView(pointAction("☆", "Сохранить в избранное") {
            showSaveFavoriteDialog(point)
        })
        panel.addView(pointAction("▣", "Скопировать координаты") {
            val coordinates = String.format(java.util.Locale.US, "%.6f, %.6f", point.latitude, point.longitude)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Координаты", coordinates))
            closePointMenu()
            Toast.makeText(this, "Координаты скопированы", Toast.LENGTH_SHORT).show()
        })
        panel.addView(pointAction("＋", "Промежуточная точка") {
            val prefs = getSharedPreferences("truck_navi_route", Context.MODE_PRIVATE)
            val oldPoints = (prefs.getString("via_points", "") ?: "")
                .split("\\n").filter { it.isNotBlank() }.toMutableList()
            val entry = "${point.latitude},${point.longitude}"
            if (!oldPoints.contains(entry)) oldPoints.add(entry)
            prefs.edit()
                .putString("via_points", oldPoints.joinToString("\\n"))
                .putString("route_request", "RECALCULATE_WITH_VIA")
                .putLong("route_request_id", System.currentTimeMillis())
                .apply()
            closePointMenu()
            Toast.makeText(this, "Промежуточная точка добавлена. Для перестроения дороги нужен подключённый грузовой маршрутизатор.", Toast.LENGTH_LONG).show()
        })

        val close = TextView(this).apply {
            text = "Закрыть"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(mutedColor)
            setPadding(0, dp(12), 0, dp(2))
            setOnClickListener { closePointMenu() }
        }
        panel.addView(close)

        val params = FrameLayout.LayoutParams(dp(244), FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.END or Gravity.CENTER_VERTICAL).apply {
            setMargins(0, 0, dp(10), 0)
        }
        rootLayout.addView(panel, params)
        mapPointMenu = panel
        panel.translationX = dp(260).toFloat()
        panel.animate().translationX(0f).setDuration(180).start()
    }


    // Поиск города или полного адреса. Для города сначала выбирается точка на карте.
    private fun showRouteSearch() {
        routeSearchPanel?.let { rootLayout.removeView(it) }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.rgb(20, 22, 25), 18)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            elevation = dp(18).toFloat()
        }
        panel.addView(label("КУДА ЕДЕМ?", 12f, mutedColor, true))
        val input = EditText(this).apply {
            hint = "Город, улица и номер дома"
            setSingleLine(true)
            textSize = 16f
            setTextColor(Color.WHITE)
            setHintTextColor(mutedColor)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            background = rounded(Color.rgb(34, 38, 43), 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val inputParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(52)
        ).apply { topMargin = dp(10) }
        panel.addView(input, inputParams)

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val cancel = TextView(this).apply {
            text = "Закрыть"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(mutedColor)
            setPadding(dp(12), dp(14), dp(12), dp(8))
            setOnClickListener {
                rootLayout.removeView(panel)
                routeSearchPanel = null
                citySelectionMode = false
            }
        }
        val go = TextView(this).apply {
            text = "Вперёд"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(48, 57, 67), 12)
            setPadding(dp(22), dp(12), dp(22), dp(12))
            setOnClickListener {
                val query = input.text.toString().trim()
                if (query.isBlank()) {
                    input.error = "Введите город или адрес"
                } else {
                    text = "Поиск…"
                    isEnabled = false
                    geocodeDestination(query) {
                        text = "Вперёд"
                        isEnabled = true
                    }
                }
            }
        }
        buttons.addView(cancel, LinearLayout.LayoutParams(0, dp(48), 1f))
        buttons.addView(go, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, dp(48)
        ))
        panel.addView(buttons)
        rootLayout.addView(panel, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        ).apply { setMargins(dp(12), dp(12), dp(12), 0) })
        routeSearchPanel = panel
        input.requestFocus()
    }

    private fun geocodeDestination(query: String, onFinished: () -> Unit) {
        geocodingExecutor.execute {
            try {
                val encoded = URLEncoder.encode("$query, Poland", "UTF-8")
                val url = URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=5&addressdetails=1&countrycodes=pl&q=$encoded")
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10000
                    readTimeout = 12000
                    setRequestProperty("User-Agent", "TruckersPolska/1.0 (Android navigation app)")
                    setRequestProperty("Accept", "application/json")
                }
                val response = connection.inputStream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val results = JSONArray(response)
                if (results.length() == 0) {
                    runOnUiThread {
                        Toast.makeText(this, "Место не найдено. Уточните запрос.", Toast.LENGTH_LONG).show()
                        onFinished()
                    }
                    return@execute
                }
                val result = results.getJSONObject(0)
                val point = LatLng(result.getDouble("lat"), result.getDouble("lon"))
                val type = result.optString("type").lowercase()
                val isCity = type in setOf("city", "town", "village", "municipality", "hamlet")
                val boundsArray = result.optJSONArray("boundingbox")
                runOnUiThread {
                    routeSearchPanel?.let { rootLayout.removeView(it) }
                    routeSearchPanel = null
                    if (isCity && boundsArray != null && boundsArray.length() >= 4) {
                        try {
                            val south = boundsArray.getString(0).toDouble()
                            val north = boundsArray.getString(1).toDouble()
                            val west = boundsArray.getString(2).toDouble()
                            val east = boundsArray.getString(3).toDouble()
                            val bounds = LatLngBounds.Builder()
                                .include(LatLng(south, west))
                                .include(LatLng(north, east))
                                .build()
                            citySelectionMode = true
                            mapView.getMapAsync { map ->
                                map.animateCamera(
                                    org.maplibre.android.camera.CameraUpdateFactory.newLatLngBounds(
                                        bounds, dp(48)
                                    ), 650
                                )
                            }
                            Toast.makeText(this, "Город показан целиком. Коснитесь карты, чтобы выбрать точку назначения.", Toast.LENGTH_LONG).show()
                        } catch (_: Exception) {
                            citySelectionMode = true
                            mapView.getMapAsync { map ->
                                map.animateCamera(
                                    org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(point, 11.5)
                                )
                            }
                            Toast.makeText(this, "Выберите точку назначения на карте.", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        citySelectionMode = false
                        mapView.getMapAsync { map ->
                            map.animateCamera(
                                org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(point, 16.0)
                            )
                            showMapPointActions(point)
                        }
                    }
                    onFinished()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Не удалось выполнить поиск. Проверьте подключение к интернету.", Toast.LENGTH_LONG).show()
                    onFinished()
                }
            }
        }
    }

    private fun showSaveFavoriteDialog(point: LatLng) {
        val input = EditText(this).apply {
            hint = "Например: склад, парковка, въезд"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(mutedColor)
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), 0)
            addView(label(
                String.format(java.util.Locale.US, "%.6f, %.6f", point.latitude, point.longitude),
                12f, mutedColor
            ))
            addView(input, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) })
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Сохранить в избранное")
            .setView(content)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = input.text.toString().trim()
                if (name.isBlank()) {
                    input.error = "Укажите название места"
                    return@setOnClickListener
                }
                val prefs = getSharedPreferences("truck_navi_places", Context.MODE_PRIVATE)
                val favorites = try {
                    JSONArray(prefs.getString("favorites", "[]") ?: "[]")
                } catch (_: Exception) {
                    JSONArray()
                }
                val coordinateKey = "${point.latitude},${point.longitude}"
                val alreadySaved = (0 until favorites.length()).any { index ->
                    favorites.optJSONObject(index)?.optString("coordinates") == coordinateKey
                }
                if (!alreadySaved) {
                    favorites.put(JSONObject().apply {
                        put("name", name)
                        put("latitude", point.latitude)
                        put("longitude", point.longitude)
                        put("coordinates", coordinateKey)
                        put("created_at", System.currentTimeMillis())
                    })
                    prefs.edit().putString("favorites", favorites.toString()).apply()
                }
                dialog.dismiss()
                closePointMenu()
                Toast.makeText(
                    this,
                    if (alreadySaved) "Это место уже есть в избранном" else "Место сохранено в избранное",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        dialog.show()
    }

    private fun pointAction(symbol: String, title: String, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(12), dp(5), dp(12))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        row.addView(label(symbol, 20f, Color.WHITE, true).apply {
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(30))
        })
        row.addView(label(title, 13f, Color.WHITE).apply {
            gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        return row
    }

    private fun closePointMenu() {
        mapPointMenu?.let { panel ->
            panel.animate().translationX(dp(260).toFloat()).setDuration(140).withEndAction {
                rootLayout.removeView(panel)
            }.start()
        }
        mapPointMenu = null
        mapPointMarker?.let { rootLayout.removeView(it) }
        mapPointMarker = null
        selectedMapPoint = null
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
            setPadding(dp(3), dp(3), dp(3), dp(3))
            isClickable = true
            isFocusable = true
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
