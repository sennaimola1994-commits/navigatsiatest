package pl.trucknavipl.app

import android.Manifest
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable
import android.view.ViewGroup
import android.widget.Button
import org.json.JSONArray
import org.json.JSONObject
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.Shader
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import java.util.Locale
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.speech.tts.TextToSpeech
import android.util.Log

import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.Polyline
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.camera.CameraUpdateFactory
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : Activity() {

    // TRUCK NAVI graphite and soft-white monochrome design system.
    private val backgroundColor = Color.rgb(17, 19, 23)
    private val panelColor = Color.rgb(34, 37, 43)
    private val accentColor = Color.rgb(235, 236, 238)
    private val mutedColor = Color.rgb(174, 177, 183)
    private val bg = backgroundColor
    private val panel = panelColor
    private val panel2 = Color.rgb(47, 50, 56)
    private val accent = accentColor
    private val white = Color.rgb(246, 246, 243)
    private val muted = mutedColor
    private val stroke = Color.rgb(69, 72, 78)

    private lateinit var mapView: MapView
    private lateinit var root: FrameLayout
    private lateinit var homeContent: FrameLayout
    private var mapPickerCoordinates: TextView? = null
    private var selectedPoint = LatLng(52.2297, 21.0122)
    private var citySelectionMode = false
    private var citySelectionLabel = ""
    private var activeRoutePolyline: Polyline? = null
    private val routePreviewPolylines = mutableListOf<Polyline>()
    private var routePreviewPanel: View? = null
    private var routePreviewHeader: View? = null
    private var navigationGuidancePanel: View? = null
    private var navigationSummaryPanel: View? = null
    private var homeBottomDock: View? = null
    private var homeBottomDockParams: FrameLayout.LayoutParams? = null
    private var navigationCameraFocusedForStart = false
    private var turnInfoPanel: LinearLayout? = null
    private var speedLimitBadge: LinearLayout? = null
    private var mapControlsPanel: LinearLayout? = null
    private var lastSpeedLimitQueryMs = 0L
    private var lastSpeedLimitLatitude = 0.0
    private var lastSpeedLimitLongitude = 0.0
    private var speedLimitQueryRunning = false
    private var currentSpeedLimitKmh: Int? = null
    private var dashboardMetricsContainer: LinearLayout? = null
    private var navigationActive = false
    private var navigationArrivalSamples = 0
    private var navigationDestinationPoint: LatLng? = null
    private var recoveryTargetPoint: LatLng? = null
    private var offRouteSamples = 0
    private var rerouteInProgress = false
    private var recoveryRouteActive = false
    private var lastRerouteAtMs = 0L
    private var activeRoutePoints: List<LatLng> = emptyList()
    private var activeRouteDistanceKm = 0.0
    private var activeRouteDurationSeconds = 0.0
    private var activeRouteDestination = ""
    private var activeRouteManeuvers: List<RouteManeuver> = emptyList()
    private var lastAnnouncedManeuverIndex = -1
    private var turnWarningTts: TextToSpeech? = null
    private var turnWarningTtsReady = false
    private data class RouteManeuver(val instruction: String, val beginShapeIndex: Int, val laneGuidance: String = "")
    private data class RouteOption(
        val points: List<LatLng>, val distanceKm: Double, val durationSeconds: Double,
        val instructions: List<String>, val label: String,
        val maneuvers: List<RouteManeuver>
    )
    private var routeOptions: List<RouteOption> = emptyList()
    private var selectedRouteIndex = 0
    private var driverLogin = ""
    private var driverName = ""
    private val companies = mutableListOf<Company>()

    data class Review(val author: String, val date: String, val rating: Int, val text: String)
    data class Company(val name: String, val address: String, val note: String,
        val lat: Double, val lon: Double, val reviews: MutableList<Review> = mutableListOf())
    private lateinit var locationManager: LocationManager
    private var truckMap: org.maplibre.android.maps.MapLibreMap? = null
    private var locationArrowView: ImageView? = null
    // Geographic GPS marker remains attached to the real coordinate while the user browses the map.
    private var gpsMarker: Marker? = null
    // A separate map pin marks the exact point most recently tapped by the driver.
    private var selectedMapMarker: Marker? = null
    private var lastKnownLocation: Location? = null
    private var locationInfo: TextView? = null
    private var locationUpdatesStarted = false
    private var mapStyleReady = false
    private var nightMapMode = true
    private var mapThemeButton: TextView? = null
    private var smoothedLocation: Location? = null
    private var lastHeading = 0f
    private var lastCameraUpdateMs = 0L
    private var markerAnimator: ValueAnimator? = null
    private var latestNavigationFix: Location? = null
    private var navigationDisplayLatitude = 0.0
    private var navigationDisplayLongitude = 0.0
    private var navigationDisplayBearing = 0f
    private var lastNavigationFrameMs = 0L
    private var lastGpsReceivedElapsedMs = 0L
    // User gestures temporarily take control from the GPS follow camera.
    private var navigationFollowEnabled = true
    // Remember which screen opened the directory so Back returns to that parent.
    private var directoryOpenedFromMainMenu = false
    // Explicit screen history callback: Android Back follows the same parent path as the visible back arrow.
    private var currentBackAction: (() -> Unit)? = null
    private val locationPermissionRequest = 4102

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            showMyLocation(location)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        turnWarningTts = TextToSpeech(this) { status ->
            turnWarningTtsReady = status == TextToSpeech.SUCCESS
            if (turnWarningTtsReady) turnWarningTts?.language = Locale("ru", "RU")
        }

        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        // Draw inside Android's safe content area so system navigation controls never cover app UI.
        window.decorView.systemUiVisibility = 0
        // Keep the display awake while TRUCK NAVI is in the foreground.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        root = FrameLayout(this).apply {
            setBackgroundColor(backgroundColor)
            // Apply status-bar, cutout and bottom navigation-bar insets to the content frame.
            // Children are laid out only inside the remaining safe area, including gesture navigation.
            setOnApplyWindowInsetsListener { view, insets ->
                view.setPadding(
                    insets.systemWindowInsetLeft,
                    insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight,
                    insets.systemWindowInsetBottom
                )
                insets.consumeSystemWindowInsets()
            }
        }
        homeContent = FrameLayout(this).apply { setBackgroundColor(backgroundColor) }

        mapView = MapView(this)
        mapView.onCreate(savedInstanceState)

        // A fixed screen-space navigation puck: it never gets removed/re-added by
        // map annotations, so it cannot blink while the map follows the vehicle.
        locationArrowView = ImageView(this).apply {
            setImageBitmap(createLocationArrow())
            scaleType = ImageView.ScaleType.FIT_CENTER
            visibility = View.INVISIBLE
            elevation = dp(6).toFloat()
        }
        homeContent.addView(
            mapView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        homeContent.addView(
            locationArrowView,
            FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
        )

        turnInfoPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg(Color.argb(242, 19, 22, 28), 14)
            setPadding(dp(10), dp(7), dp(10), dp(7))
            elevation = dp(12).toFloat()
            visibility = View.GONE
            addView(txt("ПОВОРОТ", 8f, Color.rgb(135, 178, 235), true).apply { tag = "turn_title" })
            addView(txt("—", 14f, Color.WHITE, true).apply { tag = "turn_instruction"; maxLines = 2 })
            addView(txt("", 10f, Color.rgb(176, 184, 195)).apply { tag = "turn_distance" })
            addView(txt("", 17f, Color.rgb(116, 178, 255), true).apply { tag = "turn_lanes" })
        }
        homeContent.addView(turnInfoPanel, FrameLayout.LayoutParams(dp(220),
            FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.START)
            .apply { setMargins(dp(9), dp(9), dp(9), 0) })

        speedLimitBadge = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = null
            elevation = dp(12).toFloat()
            // The complete sign (number and unit) stays inside one circular face.
            // No separate caption can drift over the map controls or be clipped.
            val signFace = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.WHITE)
                    setStroke(dp(4), Color.rgb(205, 35, 42))
                }
                addView(txt("—", 27f, Color.rgb(18, 20, 24), true).apply {
                    tag = "speed_limit_value"
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                })
                addView(txt("км/ч", 8f, Color.rgb(45, 45, 45), true).apply {
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                })
            }
            addView(signFace, LinearLayout.LayoutParams(dp(76), dp(76)))
        }
        homeContent.addView(speedLimitBadge, FrameLayout.LayoutParams(dp(82), dp(82),
            Gravity.TOP or Gravity.END).apply { setMargins(0, dp(12), dp(12), 0) })

        // Compact map HUD: only route distance, remaining drive time, ETA and menu.
        val wideLayout = resources.configuration.orientation ==
            android.content.res.Configuration.ORIENTATION_LANDSCAPE ||
            resources.configuration.smallestScreenWidthDp >= 600
        val bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(27, 30, 36), Color.rgb(14, 16, 20))).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(64, 69, 78))
            }
            setPadding(dp(6), dp(4), dp(6), dp(4))
            elevation = dp(10).toFloat()
        }
        fun hudMetric(caption: String, tagName: String, value: String): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), 0, dp(3), 0)
                addView(TextView(this@MainActivity).apply {
                    text = value; textSize = 13f; typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.rgb(245, 246, 248)); gravity = Gravity.CENTER
                    tag = tagName
                })
                addView(TextView(this@MainActivity).apply {
                    text = caption; textSize = 7f; setTextColor(Color.rgb(158, 164, 174))
                    gravity = Gravity.CENTER
                })
            }
        bottomPanel.addView(hudMetric("КМ ДО ФИНИША", "navigation_remaining", "--"), LinearLayout.LayoutParams(0, dp(34), 1f))
        bottomPanel.addView(View(this).apply { setBackgroundColor(Color.rgb(66, 70, 78)) },
            LinearLayout.LayoutParams(dp(1), dp(23)))
        bottomPanel.addView(hudMetric("ОСТАЛОСЬ ЕХАТЬ", "navigation_time_left", "--"), LinearLayout.LayoutParams(0, dp(42), 1f))
        bottomPanel.addView(View(this).apply { setBackgroundColor(Color.rgb(66, 70, 78)) },
            LinearLayout.LayoutParams(dp(1), dp(28)))
        bottomPanel.addView(hudMetric("ПРИБЫТИЕ", "navigation_eta", "--:--"), LinearLayout.LayoutParams(0, dp(42), 1f))
        val menuButton = TextView(this).apply {
            text = "☰"; textSize = 18f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(239, 241, 244))
            background = rounded(Color.rgb(42, 46, 54), 13)
            contentDescription = "Меню"
            isClickable = true; isFocusable = true
            setOnClickListener { showMainMenu() }
        }
        val resetButton = TextView(this).apply {
            text = "Отменить маршрут"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(255, 132, 132))
            setPadding(dp(7), 0, dp(7), 0)
            background = GradientDrawable().apply {
                setColor(Color.rgb(38, 27, 30))
                cornerRadius = dp(9).toFloat()
                setStroke(dp(1), Color.rgb(190, 65, 72))
            }
            contentDescription = "Отменить маршрут"
            isClickable = true; isFocusable = true
            setOnClickListener {
                if (navigationActive || activeRoutePoints.isNotEmpty() || routeOptions.isNotEmpty()) {
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage("Отменить текущий маршрут?")
                        .setNegativeButton("Нет", null)
                        .setPositiveButton("Отменить маршрут") { _, _ ->
                            finishNavigation()
                        }.show()
                } else toast("Активного маршрута нет")
            }
        }
        // Keep the clearly labelled cancel action on the home screen at all times.
        // This dock is created once, so hiding/adding the button conditionally here
        // would make it disappear when a route is selected later.
        bottomPanel.addView(resetButton, LinearLayout.LayoutParams(dp(104), dp(34)).apply {
            leftMargin = dp(4)
        })
        bottomPanel.addView(menuButton, LinearLayout.LayoutParams(dp(34), dp(34)).apply { leftMargin = dp(4) })
        homeBottomDock = bottomPanel
        homeBottomDockParams = FrameLayout.LayoutParams(
            if (wideLayout) dp(420) else FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            if (wideLayout) Gravity.END or Gravity.BOTTOM else Gravity.BOTTOM
        ).apply {
            if (wideLayout) setMargins(0, 0, dp(9), dp(8))
            else setMargins(dp(7), 0, dp(7), dp(7))
        }
        homeContent.addView(bottomPanel, homeBottomDockParams)

        mapThemeButton = TextView(this).apply {
            text = if (nightMapMode) "☾" else "☼"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = rounded(Color.argb(232, 15, 18, 23), 16)
            elevation = dp(8).toFloat()
            contentDescription = "Переключить дневную и ночную карту"
            isClickable = true
            isFocusable = true
            setOnClickListener { toggleMapTheme() }
        }
        renderDashboardMetrics()

        // GPS coordinates remain available from the compact status chip.
        locationInfo = TextView(this).apply {
            text = "GPS  •  ПОИСК СИГНАЛА"
            textSize = 9f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(7), dp(9), dp(7))
            background = rounded(Color.rgb(31, 34, 39), 10)
            elevation = dp(7).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = "Нажмите, чтобы скопировать текущие координаты"
            setOnClickListener {
                val coordinates = lastKnownLocation?.let {
                    String.format(Locale.US, "%.5f, %.5f", it.latitude, it.longitude)
                }
                if (coordinates == null) {
                    Toast.makeText(this@MainActivity, "Координаты пока недоступны", Toast.LENGTH_SHORT).show()
                } else {
                    val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Координаты TRUCK NAVI", coordinates))
                    Toast.makeText(this@MainActivity, "Координаты скопированы: $coordinates", Toast.LENGTH_SHORT).show()
                }
            }
        }
        // GPS details are available from the configurable bottom metrics, not as a top overlay.
        locationInfo?.visibility = View.GONE

        // Floating map recenter control, styled as a cockpit control.
        val recenter = TextView(this).apply {
            text = "◎"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(accentColor)
            background = rounded(Color.rgb(28, 30, 35), 15)
            elevation = dp(8).toFloat()
            setOnClickListener {
                mapView.getMapAsync { map ->
                    val location = lastKnownLocation ?: latestNavigationFix
                    if (location == null) {
                        Toast.makeText(this@MainActivity, "Ожидаю сигнал GPS", Toast.LENGTH_SHORT).show()
                        return@getMapAsync
                    }
                    navigationFollowEnabled = true
                    navigationDisplayLatitude = location.latitude
                    navigationDisplayLongitude = location.longitude
                    navigationDisplayBearing = lastHeading
                    lastNavigationFrameMs = SystemClock.elapsedRealtime()
                    locationArrowView?.visibility = View.VISIBLE
                    locationArrowView?.rotation = 0f
                    gpsMarker?.let { map.removeMarker(it) }
                    gpsMarker = null
                    val cameraPosition = CameraPosition.Builder()
                        .target(LatLng(location.latitude, location.longitude))
                        .zoom(17.0)
                        .bearing(lastHeading.toDouble())
                        .tilt(45.0)
                        .build()
                    map.moveCamera(org.maplibre.android.camera.CameraUpdateFactory.newCameraPosition(cameraPosition))
                    navigationDisplayLatitude = location.latitude
                    navigationDisplayLongitude = location.longitude
                    navigationDisplayBearing = lastHeading
                    lastNavigationFrameMs = SystemClock.elapsedRealtime()
                }
            }
        }
        recenter.background = rounded(Color.argb(232, 15, 18, 23), 16)
        recenter.setTextColor(Color.WHITE)
        val mapControls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(Color.argb(145, 10, 12, 16), 20)
            setPadding(dp(5), dp(5), dp(5), dp(5))
            elevation = dp(14).toFloat()
            addView(recenter, LinearLayout.LayoutParams(dp(46), dp(46)))
            addView(mapThemeButton, LinearLayout.LayoutParams(dp(46), dp(46)).apply { topMargin = dp(5) })
        }
        mapControlsPanel = mapControls
        homeContent.addView(mapControls, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.END or Gravity.CENTER_VERTICAL
        ).apply { rightMargin = dp(10) })
        // Keep the two map actions grouped on the right, clearly below the speed sign.
        mapControls.translationY = dp(175).toFloat()

        loadData()
        val prefs = getPreferences(0)
        driverName = prefs.getString("driver_name", "") ?: ""
        driverLogin = prefs.getString("driver_login", "") ?: ""
        root.addView(homeContent, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        // First launch must complete truck setup before the driver can enter the map.
        if (!getPreferences(0).getBoolean("truck_profile_configured", false)) {
            showTruckProfile(firstSetup = true)
        }

        mapView.getMapAsync { map ->
            truckMap = map
            // Keep the basic map gestures explicitly enabled. Pause the live-follow
            // camera as soon as a multi-touch gesture begins, otherwise its 60 fps
            // updates can compete with MapLibre's pinch-zoom animation.
            map.uiSettings.isZoomGesturesEnabled = true
            map.uiSettings.isScrollGesturesEnabled = true
            map.uiSettings.isRotateGesturesEnabled = false
            mapView.setOnTouchListener { _, event ->
                if (event.actionMasked == android.view.MotionEvent.ACTION_POINTER_DOWN ||
                    (event.actionMasked == android.view.MotionEvent.ACTION_MOVE && event.pointerCount >= 2)) {
                    navigationFollowEnabled = false
                }
                false
            }
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == org.maplibre.android.maps.MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    navigationFollowEnabled = false
                }
            }
            map.addOnMapClickListener { point ->
                showSelectedMapPoint(map, point)
                if (citySelectionMode) {
                    citySelectionMode = false
                    val destinationLabel = "$citySelectionLabel • выбранная точка"
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Точка назначения")
                        .setMessage("Выберите, как использовать эту точку.")
                        .setNegativeButton("Выбрать другую") { _, _ -> citySelectionMode = true }
                        .setItems(arrayOf("Навигация до точки", "Промежуточный пункт", "Сохранить место")) { _, which ->
                            when (which) {
                                0 -> calculateTruckRoute(point, destinationLabel)
                                1 -> addIntermediateMapPoint(point)
                                2 -> saveMapPoint(point)
                            }
                        }.show()
                } else {
                    showMapPointActions(point)
                }
                true
            }
            map.addOnCameraMoveListener {
                // Keep the GPS arrow as a screen-space view and project the real
                // coordinate into the current map viewport. This avoids bitmap
                // marker rotation/offset errors during pinch zoom and map gestures.
                latestNavigationFix?.let { updateLocationArrowPosition(map, it) }
            }
            nightMapMode = getPreferences(0).getBoolean("night_map_mode", true)
            applyMapTheme(map, restoreOverlays = false)
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(51.9194, 19.1451))
                .zoom(5.5)
                .build()
        }
    }

    private fun showSelectedMapPoint(map: org.maplibre.android.maps.MapLibreMap, point: LatLng) {
        selectedPoint = point
        selectedMapMarker?.let { map.removeMarker(it) }
        val coordinates = String.format(Locale.US, "%.5f, %.5f", point.latitude, point.longitude)
        selectedMapMarker = map.addMarker(
            MarkerOptions()
                .position(point)
                .title("Выбранная точка")
                .snippet(coordinates)
                .icon(IconFactory.getInstance(this).defaultMarker())
        )
    }

    private fun showMapPointActions(point: LatLng) {
        val coords = String.format(Locale.US, "%.5f, %.5f", point.latitude, point.longitude)
        AlertDialog.Builder(this)
            .setTitle("Точка на карте")
            .setMessage(coords)
            .setItems(arrayOf("Навигация до точки", "Промежуточный пункт", "Сохранить место")) { _, which ->
                when (which) {
                    0 -> calculateTruckRoute(point, "Выбранная точка")
                    1 -> addIntermediateMapPoint(point)
                    2 -> saveMapPoint(point)
                }
            }.show()
    }

    private fun addIntermediateMapPoint(point: LatLng) {
        val destination = navigationDestinationPoint ?: activeRoutePoints.lastOrNull()
        if (destination == null || activeRouteDestination.isBlank()) {
            toast("Сначала выберите конечный пункт назначения")
            return
        }
        calculateTruckRoute(destination, activeRouteDestination, point)
    }

    private fun saveMapPoint(point: LatLng) {
        val edit = EditText(this).apply {
            hint = "Например: парковка, въезд, склад"
            setSingleLine(true)
            setText("Сохранённое место")
        }
        AlertDialog.Builder(this)
            .setTitle("Сохранить место")
            .setMessage(String.format(Locale.US, "%.5f, %.5f", point.latitude, point.longitude))
            .setView(edit)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                val name = edit.text.toString().trim().ifBlank { "Сохранённое место" }
                val prefs = getPreferences(0)
                val places = try { JSONArray(prefs.getString("saved_map_places", "[]") ?: "[]") }
                    catch (_: Exception) { JSONArray() }
                places.put(JSONObject().put("name", name).put("lat", point.latitude)
                    .put("lon", point.longitude).put("coordinates",
                        String.format(Locale.US, "%.6f, %.6f", point.latitude, point.longitude)))
                prefs.edit().putString("saved_map_places", places.toString()).apply()
                toast("Место «$name» сохранено")
            }.show()
    }

    private fun toggleMapTheme() {
        nightMapMode = !nightMapMode
        mapThemeButton?.text = if (nightMapMode) "☾" else "☼"
        getPreferences(0).edit().putBoolean("night_map_mode", nightMapMode).apply()
        mapView.getMapAsync { map -> applyMapTheme(map, restoreOverlays = true) }
        Toast.makeText(this, if (nightMapMode) "Ночная карта" else "Дневная карта", Toast.LENGTH_SHORT).show()
    }

    private fun applyMapTheme(
        map: org.maplibre.android.maps.MapLibreMap,
        restoreOverlays: Boolean
    ) {
        mapStyleReady = false
        val styleUrl = if (nightMapMode) {
            "https://tiles.openfreemap.org/styles/dark"
        } else {
            "https://tiles.openfreemap.org/styles/liberty"
        }
        map.setStyle(styleUrl, object : Style.OnStyleLoaded {
            override fun onStyleLoaded(style: Style) {
                mapStyleReady = true
                ensureLocationPermission()
                if (restoreOverlays) {
                    if (navigationActive && activeRoutePoints.size >= 2) {
                        drawActiveNavigationRoute()
                    } else if (routeOptions.isNotEmpty()) {
                        drawRoutePreviewLines()
                    }
                    latestNavigationFix?.let { updateLocationArrowPosition(map, it) }
                }
            }
        })
    }

    private fun loadData() {
        val raw = getPreferences(0).getString("companies", null)
        if (!raw.isNullOrBlank()) try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val reviews = mutableListOf<Review>()
                val ra = o.optJSONArray("reviews") ?: JSONArray()
                for (j in 0 until ra.length()) {
                    val r = ra.getJSONObject(j)
                    reviews.add(Review(r.optString("author"), r.optString("date"), r.optInt("rating", 5), r.optString("text")))
                }
                companies.add(Company(o.optString("name"), o.optString("address"), o.optString("note"),
                    o.optDouble("lat", 52.0), o.optDouble("lon", 19.0), reviews))
            }
        } catch (_: Exception) { companies.clear() }
        if (companies.isEmpty()) companies.add(Company("ABC Logistics",
            "Poznań, ul. Przemysłowa 15, Polska", "Wjazd dla ciężarówek od strony magazynu.",
            52.4064, 16.9252, mutableListOf(Review("TruckMaster", "Przykładowy wpis", 5,
                "Wygodny wjazd, jest parking dla ciężarówek."))))
    }

    private fun saveData() {
        val a = JSONArray()
        companies.forEach { c ->
            val o = JSONObject().put("name", c.name).put("address", c.address).put("note", c.note)
                .put("lat", c.lat).put("lon", c.lon)
            val ra = JSONArray()
            c.reviews.forEach { r -> ra.put(JSONObject().put("author", r.author).put("date", r.date)
                .put("rating", r.rating).put("text", r.text)) }
            o.put("reviews", ra); a.put(o)
        }
        getPreferences(0).edit().putString("companies", a.toString()).apply()
    }

    private fun showRouteMenu() {
        val b = page("Маршрут", "Выберите способ указания пункта назначения") { showHome() }
        option(b, "⌖", "Ввести адрес", "Страна, индекс, город, улица, номер дома") { showAddress() }
        option(b, "◎", "GPS-координаты", "Широта и долгота") { showCoordinates() }
        option(b, "▧", "Выбрать на карте", "Перемещайте карту и коснитесь нужного места") { showMapPicker() }
        option(b, "▦", "База предприятий", "Поиск фирм и отзывы водителей") { showDirectory(fromMainMenu = false) }
        b.addView(secondary("Назад к карте") { showHome() })
        showPage(b)
    }

    private fun showTruckProfile(firstSetup: Boolean = false) {
        val prefs = getPreferences(0)
        val subtitle = if (firstSetup) "Сначала настроим ваш транспорт. Эти параметры можно изменить позже в главном меню." else "Параметры транспорта для расчёта грузового маршрута"
        val b = page("Профиль грузовика", subtitle, onBack = { if (!firstSetup) showMainMenu() }, showBack = !firstSetup)

        val hero = col().apply {
            background = cardBg(panel, 18)
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        hero.addView(txt("🚛", 42f, white, true))
        hero.addView(txt("МОЙ ТРАНСПОРТ", 11f, accent, true).apply { setPadding(0, dp(8), 0, dp(4)) })
        hero.addView(txt("Настройте характеристики автомобиля", 16f, white, true))
        hero.addView(txt("Эти данные помогут учитывать ограничения для грузовых автомобилей.", 12f, muted).apply { setPadding(0, dp(5), 0, 0) })
        b.addView(hero, match().apply { bottomMargin = dp(14) })

        b.addView(txt("ТРАНСПОРТ", 12f, accent, true).apply { setPadding(dp(2), dp(8), 0, dp(5)) })
        truckProfileChoice(b, "Тип транспортного средства", "truck_type",
            listOf("Тягач + полуприцеп", "Одиночный грузовик", "Грузовой фургон", "Автопоезд", "Малотоннажный грузовик"),
            "Тягач + полуприцеп")
        truckProfileChoice(b, "Максимальная разрешённая масса автопоезда", "truck_mass",
            listOf("3,5 т", "7,5 т", "12 т", "18 т", "26 т", "32 т", "40 т", "44 т", "Другое"),
            "40 т")
        truckProfileChoice(b, "Длина прицепа / полуприцепа", "trailer_length",
            listOf("Нет прицепа", "7,2 м", "8,0 м", "10,0 м", "12,0 м", "13,6 м", "15,0 м", "16,5 м", "18,75 м", "Другое"),
            "13,6 м")
        truckProfileChoice(b, "Общая длина транспортного средства", "truck_total_length",
            listOf("6,0 м", "7,5 м", "10,0 м", "12,0 м", "16,5 м", "18,75 м", "20,0 м", "25,25 м"), "16,5 м")
        truckProfileChoice(b, "Количество осей", "truck_axle_count", listOf("2", "3", "4", "5", "6", "7", "8"), "5")
        truckProfileChoice(b, "Максимальная нагрузка на одну ось", "truck_axle_load",
            listOf("7,5 т", "8,0 т", "9,0 т", "10,0 т", "11,5 т"), "9,0 т")
        truckProfileChoice(b, "Высота транспортного средства", "truck_height",
            listOf("До 3,0 м", "3,0–3,5 м", "3,5–4,0 м", "4,0 м", "Другая"),
            "4,0 м")
        truckProfileChoice(b, "Ширина транспортного средства", "truck_width",
            listOf("До 2,3 м", "2,3–2,5 м", "2,5–2,55 м", "2,55 м", "Другая"),
            "2,55 м")

        b.addView(txt("ТИП ГРУЗА", 12f, accent, true).apply { setPadding(dp(2), dp(16), 0, dp(5)) })
        truckProfileChoice(b, "Основной тип груза", "cargo_type",
            listOf("Генеральный груз", "Рефрижераторный", "Замороженные продукты", "Контейнер", "Цистерна", "Насыпной груз", "Негабаритный груз", "Автомобили", "Смешанный груз"),
            "Генеральный груз")

        b.addView(txt("ОПАСНЫЕ ГРУЗЫ", 12f, accent, true).apply { setPadding(dp(2), dp(16), 0, dp(5)) })
        truckProfileChoice(b, "Допуск ADR", "truck_adr",
            listOf("Нет ADR", "Есть ADR"),
            "Нет ADR")
        truckProfileChoice(b, "Класс ADR", "truck_adr_class",
            listOf("Не применяется", "Класс 1 — взрывчатые вещества", "Класс 2 — газы", "Класс 3 — легковоспламеняющиеся жидкости", "Класс 4 — легковоспламеняющиеся твёрдые вещества", "Класс 5 — окисляющие вещества", "Класс 6 — токсичные и инфекционные вещества", "Класс 7 — радиоактивные материалы", "Класс 8 — коррозионные вещества", "Класс 9 — прочие опасные вещества"),
            "Не применяется")

        b.addView(note("Профиль сохраняется на этом устройстве и будет загружаться при каждом следующем запуске. Его можно изменить в главном меню. При построении маршрута приложение должно учитывать эти характеристики вместе с дорожными ограничениями. Выбор профиля сам по себе не подтверждает наличие допуска ADR или документов на груз."))
        b.addView(primary(if (firstSetup) "Сохранить профиль и начать" else "Сохранить изменения") {
            prefs.edit().putBoolean("truck_profile_configured", true).apply()
            toast(if (firstSetup) "Профиль грузовика сохранён" else "Изменения профиля сохранены")
            if (firstSetup) showHome() else showMainMenu()
        })
        if (!firstSetup) b.addView(secondary("Отмена") { showMainMenu() })
        showPage(b)
    }

    private fun truckProfileChoice(
        parent: LinearLayout,
        title: String,
        key: String,
        choices: List<String>,
        defaultValue: String
    ) {
        val prefs = getPreferences(0)
        parent.addView(txt(title, 12f, muted, true).apply { setPadding(dp(2), dp(8), 0, dp(5)) })
        val value = txt(prefs.getString(key, defaultValue) ?: defaultValue, 15f, white, true)
        val selector = row().apply {
            background = cardBg(panel2, 12)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(14), dp(12), dp(14))
            isClickable = true
            isFocusable = true
        }
        selector.addView(value, weight())
        selector.addView(txt("⌄", 21f, accent, true))
        selector.setOnClickListener {
            val current = value.text.toString()
            val selected = choices.indexOf(current).coerceAtLeast(0)
            android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(choices.toTypedArray(), selected) { dialog, which ->
                    val chosen = choices[which]
                    value.text = chosen
                    prefs.edit().putString(key, chosen).apply()
                    dialog.dismiss()
                }
                .setNegativeButton("Отмена", null)
                .show()
        }
        parent.addView(selector, match().apply { bottomMargin = dp(5) })
    }

    private fun showAddress() {
        val b = page("Ввести адрес", "Выберите город и улицу из автоматических подсказок") { showRouteMenu() }
        val country = field(b, "Страна", "Polska")
        val postal = field(b, "Почтовый индекс", "")
        val city = autocompleteField(
            b, "Город", "Начните вводить город (например, Poznań)", "city"
        ) { cityQuery ->
            cityQuery
        }
        val street = autocompleteField(
            b, "Улица", "Сначала выберите город", "street"
        ) { streetQuery ->
            "$streetQuery, ${city.text}, Polska"
        }
        street.isEnabled = false
        city.setOnItemClickListener { _, _, _, _ ->
            street.setText("")
            street.isEnabled = city.text.isNotBlank()
            street.hint = if (street.isEnabled) "Начните вводить улицу" else "Сначала выберите город"
            street.requestFocus()
        }
        val house = field(b, "Номер дома", "")
        b.addView(note("Подсказки появляются по мере ввода. Сначала выберите город, затем улицу. После ввода номера дома приложение найдёт координаты и построит грузовой маршрут."))
        b.addView(primary("Далее") {
            val cityValue = city.text.toString().trim()
            val streetValue = street.text.toString().trim()
            val houseValue = house.text.toString().trim()
            if (cityValue.isBlank()) {
                toast("Введите населённый пункт")
            } else if (streetValue.isBlank() && houseValue.isBlank()) {
                // City-only destination: open the map framed to the selected settlement.
                showCitySelectionMap(cityValue)
            } else {
                val query = listOf(streetValue, houseValue, postal.text.toString(),
                    cityValue, country.text.toString())
                    .map { it.trim() }.filter { it.isNotBlank() }.joinToString(", ")
                geocodeAddressAndRoute(query)
            }
        })
        showPage(b)
    }


    private fun showCitySelectionMap(cityName: String) {
        // Leave the address form and reattach the persistent MapView before geocoding.
        // showPage() detaches MapView, so camera updates alone cannot reveal the map.
        citySelectionLabel = cityName
        citySelectionMode = false
        // City browsing is a deliberate map-search mode: stop the GPS follow
        // camera before moving to the searched settlement, otherwise the
        // 16 ms navigation frame loop immediately pulls the map back to the truck.
        navigationFollowEnabled = false
        locationArrowView?.visibility = View.INVISIBLE
        showHome()
        toast("Загружаю карту населённого пункта…")
        Thread {
            try {
                val query = URLEncoder.encode("$cityName, Polska", "UTF-8")
                val url = "https://nominatim.openstreetmap.org/search?q=$query&format=jsonv2&addressdetails=1&limit=8&countrycodes=pl"
                val results = JSONArray(requestGeocoderJson(url, "TruckersPolska/1.0 (Android city selection)"))
                var chosen: JSONObject? = null
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val address = item.optJSONObject("address") ?: JSONObject()
                    val isPlace = item.optString("type") in setOf("city", "town", "village", "municipality", "hamlet") ||
                        item.optString("addresstype") in setOf("city", "town", "village", "municipality", "hamlet") ||
                        listOf("city", "town", "village", "municipality").any { address.has(it) }
                    if (isPlace && item.optJSONArray("boundingbox")?.length() == 4) {
                        chosen = item
                        break
                    }
                }
                val result = chosen
                if (result == null) {
                    runOnUiThread { toast("Не удалось определить границы города. Уточните название.") }
                    return@Thread
                }
                val box = result.getJSONArray("boundingbox")
                val south = box.getString(0).toDouble()
                val north = box.getString(1).toDouble()
                val west = box.getString(2).toDouble()
                val east = box.getString(3).toDouble()
                val bounds = org.maplibre.android.geometry.LatLngBounds.Builder()
                    .include(LatLng(south, west))
                    .include(LatLng(north, east))
                    .build()
                runOnUiThread {
                    citySelectionMode = true
                    navigationFollowEnabled = false
                    locationArrowView?.visibility = View.INVISIBLE
                    mapView.getMapAsync { map ->
                        map.uiSettings.isRotateGesturesEnabled = false
                        // Fit the whole settlement while keeping the GPS follow
                        // loop detached from this camera position.
                        map.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, dp(56)), 700)
                    }
                    toast("Показан весь город: $cityName. Коснитесь карты, чтобы выбрать точку назначения.")
                }
            } catch (_: Exception) {
                runOnUiThread { toast("Не удалось загрузить город. Проверьте интернет и повторите поиск.") }
            }
        }.start()
    }

    private fun autocompleteField(
        parent: LinearLayout,
        title: String,
        hintText: String,
        layer: String,
        queryBuilder: (String) -> String
    ): AutoCompleteTextView {
        parent.addView(txt(title, 12f, muted, true).apply {
            setPadding(dp(2), dp(8), 0, dp(5))
        })
        val input = AutoCompleteTextView(this).apply {
            hint = hintText
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 15f
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = cardBg(panel2, 12)
            threshold = 2
            dropDownHeight = dp(240)
            setSingleLine(true)
        }
        // Do not let AutoCompleteTextView's default prefix filter discard transliterated
        // matches (for example typed "Lodz" versus the Polish label "Łódź").
        val adapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_dropdown_item_1line, mutableListOf<String>()
        ) {
            override fun getFilter(): android.widget.Filter = object : android.widget.Filter() {
                override fun performFiltering(constraint: CharSequence?): FilterResults {
                    val results = FilterResults()
                    val all = (0 until count).mapNotNull { getItem(it) }
                    results.values = all
                    results.count = all.size
                    return results
                }
                override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
                    notifyDataSetChanged()
                }
            }
        }
        input.setAdapter(adapter)
        parent.addView(input, match().apply { bottomMargin = dp(3) })

        val handler = Handler(Looper.getMainLooper())
        var pending: Runnable? = null
        var latestQuery = ""
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val typed = s?.toString()?.trim().orEmpty()
                latestQuery = typed
                pending?.let { handler.removeCallbacks(it) }
                if (typed.length < 2) {
                    adapter.clear()
                    input.dismissDropDown()
                    return
                }
                val task = Runnable {
                    val request = queryBuilder(typed).trim()
                    Thread {
                        var requestError: String? = null
                        val suggestions = try {
                            fetchPhotonSuggestions(request, layer)
                        } catch (error: Exception) {
                            requestError = "${error.javaClass.simpleName}: ${error.message ?: "no details"}"
                            Log.e("TruckersPolska", "Photon autocomplete failed for layer=$layer", error)
                            emptyList()
                        }
                        runOnUiThread {
                            if (latestQuery == typed && input.hasFocus()) {
                                adapter.clear()
                                adapter.addAll(suggestions)
                                adapter.notifyDataSetChanged()
                                input.error = when {
                                    requestError != null -> "Ошибка подсказок: $requestError"
                                    suggestions.isEmpty() -> "Совпадений нет. Попробуйте другое написание."
                                    else -> null
                                }
                                if (suggestions.isNotEmpty()) input.showDropDown()
                            }
                        }
                    }.start()
                }
                pending = task
                handler.postDelayed(task, 450L)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        return input
    }

    private fun fetchPhotonSuggestions(query: String, layer: String): List<String> {
        val cleanQuery = query.trim().replace(Regex("\\s+"), " ")
        if (cleanQuery.isBlank()) return emptyList()
        val suggestions = linkedSetOf<String>()
        val isCity = layer == "city"
        val normalized = java.text.Normalizer.normalize(cleanQuery, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
        val variants = linkedSetOf(cleanQuery)
        if (isCity) {
            // Polish settlement names must be searchable from an English keyboard.
            if (normalized == "lodz") variants.add("Łódź")
            if (normalized == "poznan") variants.add("Poznań")
            if (normalized == "wroclaw") variants.add("Wrocław")
            if (normalized == "gdansk") variants.add("Gdańsk")
            if (normalized == "krakow") variants.add("Kraków")
            variants.add("$cleanQuery, Polska")
            variants.add("$cleanQuery, Poland")
            if (normalized == "lodz") {
                variants.add("Łódź, Polska")
                variants.add("Łódź, Poland")
            }
        }

        // Photon gives quick suggestions. Do not stop at an arbitrary eight
        // partially relevant objects before the dedicated Polish geocoder runs.
        for (variant in variants) {
            try {
                val encoded = URLEncoder.encode(variant, "UTF-8").replace("+", "%20")
                val url = "https://photon.komoot.io/api/?q=$encoded&limit=50&lang=pl"
                val features = JSONObject(requestGeocoderJson(
                    url, "TRUCK-NAVI-PL/1.2 (Android city and street search)"
                )).optJSONArray("features") ?: JSONArray()
                for (index in 0 until features.length()) {
                    val feature = features.optJSONObject(index) ?: continue
                    val properties = feature.optJSONObject("properties") ?: continue
                    val countryCode = properties.optString("countrycode")
                    val countryName = properties.optString("country")
                    if (countryCode.isNotBlank() && !countryCode.equals("PL", true)) continue
                    if (countryCode.isBlank() && countryName.isNotBlank() &&
                        !countryName.equals("Polska", true) && !countryName.equals("Poland", true)) continue
                    val type = properties.optString("type").lowercase(Locale.ROOT)
                    val primary = if (isCity) {
                        properties.optString("name").ifBlank { properties.optString("city") }
                    } else properties.optString("street").ifBlank { properties.optString("name") }
                    if (primary.isBlank() || primary == "null") continue
                    if (isCity && type.isNotBlank() &&
                        type !in setOf("city", "town", "village", "municipality", "hamlet", "locality", "district", "administrative")) continue
                    if (!isCity && properties.optString("street").isBlank() &&
                        type !in setOf("street", "house")) continue
                    val region = properties.optString("state").ifBlank { properties.optString("county") }
                    suggestions.add(if (isCity && region.isNotBlank() && !region.equals(primary, true))
                        "$primary, $region" else primary)
                    if (suggestions.size >= 12) break
                }
            } catch (error: Exception) {
                Log.w("TruckersPolska", "Photon autocomplete failed for '$variant'", error)
            }
            if (suggestions.size >= 12) break
        }

        // Nominatim provides a second independent path, with Polish language
        // labels and country restriction. Keep its results separate so Photon
        // suggestions cannot crowd out the exact Łódź match.
        val nominatimSuggestions = linkedSetOf<String>()
        if (isCity || suggestions.size < 8) {
            for (variant in variants) {
                try {
                    val encoded = URLEncoder.encode(variant, "UTF-8").replace("+", "%20")
                    val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&addressdetails=1&namedetails=1&accept-language=pl,en&limit=30&countrycodes=pl"
                    val results = JSONArray(requestGeocoderJson(
                        url, "TRUCK-NAVI-PL/1.2 (Android autocomplete; contact: support@truckerspolska.app)"
                    ))
                    for (index in 0 until results.length()) {
                        val item = results.optJSONObject(index) ?: continue
                        val address = item.optJSONObject("address") ?: JSONObject()
                        val namedetails = item.optJSONObject("namedetails") ?: JSONObject()
                        val placeType = item.optString("type").lowercase(Locale.ROOT)
                        val addressType = item.optString("addresstype").lowercase(Locale.ROOT)
                        if (isCity) {
                            val accepted = placeType in setOf("city", "town", "village", "municipality", "hamlet", "locality", "administrative") ||
                                addressType in setOf("city", "town", "village", "municipality", "hamlet", "locality")
                            if (!accepted) continue
                        } else if (address.optString("road").isBlank() &&
                            placeType !in setOf("road", "street", "house")) continue
                        val label = if (isCity) {
                            address.optString("city").ifBlank {
                                address.optString("town").ifBlank {
                                    address.optString("village").ifBlank {
                                        address.optString("municipality").ifBlank {
                                            address.optString("hamlet").ifBlank {
                                                namedetails.optString("name").ifBlank { item.optString("name") }
                                            }
                                        }
                                    }
                                }
                            }
                        } else address.optString("road").ifBlank {
                            namedetails.optString("name").ifBlank { item.optString("name") }
                        }
                        if (label.isBlank() || label == "null") continue
                        val context = if (isCity) address.optString("state").ifBlank {
                            address.optString("county")
                        } else address.optString("city").ifBlank {
                            address.optString("town").ifBlank { address.optString("village") }
                        }
                        nominatimSuggestions.add(if (context.isNotBlank() && !label.contains(context, true))
                            "$label, $context" else label)
                        if (nominatimSuggestions.size >= 12) break
                    }
                } catch (error: Exception) {
                    Log.e("TruckersPolska", "Nominatim autocomplete failed for '$variant'", error)
                }
                if (nominatimSuggestions.size >= 12) break
            }
        }
        return (nominatimSuggestions.toList() + suggestions.toList()).distinct().take(12)
    }

    private fun showCoordinates() {
        val b = page("GPS-координаты", "Введите широту и долготу пункта назначения") { showRouteMenu() }
        val lat = field(b, "Широта (Latitude)", "")
        lat.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        val lon = field(b, "Долгота (Longitude)", "")
        lon.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        b.addView(secondary("Вставить из буфера обмена") {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val value = if (cm.hasPrimaryClip()) cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty() else ""
            val p = value.split(",", ";", " ").map { it.trim() }.filter { it.isNotBlank() }
            if (p.size >= 2) { lat.setText(p[0]); lon.setText(p[1]) } else toast("Координаты не найдены в буфере")
        })
        b.addView(primary("Построить маршрут") {
            val x = lat.text.toString().replace(',', '.').toDoubleOrNull()
            val y = lon.text.toString().replace(',', '.').toDoubleOrNull()
            if (x == null || y == null || x !in -90.0..90.0 || y !in -180.0..180.0) toast("Проверьте координаты")
            else calculateTruckRoute(LatLng(x, y), "%.6f, %.6f".format(Locale.US, x, y))
        })
        b.addView(secondary("Назад") { showRouteMenu() })
        showPage(b)
    }

    private data class GeocodedAddress(val point: LatLng, val label: String)

    private fun requestGeocoderJson(url: String, userAgent: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10000
            readTimeout = 12000
            useCaches = false
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/json")
        }
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = body.replace(Regex("\\s+"), " ").take(240)
                throw java.io.IOException("HTTP $status${if (detail.isNotBlank()) ": $detail" else ""}")
            }
            if (body.isBlank()) throw java.io.IOException("Empty geocoder response")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun findWithPhoton(address: String): GeocodedAddress? {
        val query = URLEncoder.encode(address, "UTF-8")
        val url = "https://photon.komoot.io/api/?q=$query&limit=8&lang=pl"
        val json = JSONObject(requestGeocoderJson(url, "TruckersPolska/1.0 (Android address search)"))
        val features = json.optJSONArray("features") ?: return null
        for (index in 0 until features.length()) {
            val feature = features.optJSONObject(index) ?: continue
            val coordinates = feature.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            if (coordinates.length() < 2) continue
            val lon = coordinates.optDouble(0, Double.NaN)
            val lat = coordinates.optDouble(1, Double.NaN)
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
            val properties = feature.optJSONObject("properties") ?: JSONObject()
            val label = listOf(
                properties.optString("street"),
                properties.optString("housenumber"),
                properties.optString("postcode"),
                properties.optString("city").ifBlank { properties.optString("name") },
                properties.optString("country")
            ).filter { it.isNotBlank() && it != "null" }.joinToString(", ").ifBlank { address }
            return GeocodedAddress(LatLng(lat, lon), label)
        }
        return null
    }

    private fun findWithNominatim(address: String): GeocodedAddress? {
        val query = URLEncoder.encode(address, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?q=$query&format=jsonv2&addressdetails=1&limit=5&countrycodes=pl"
        val json = JSONArray(requestGeocoderJson(url, "TruckersPolska/1.0 (Android address search)"))
        for (index in 0 until json.length()) {
            val item = json.optJSONObject(index) ?: continue
            val lat = item.optString("lat").toDoubleOrNull() ?: continue
            val lon = item.optString("lon").toDoubleOrNull() ?: continue
            if (!lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0) continue
            val label = item.optString("display_name").ifBlank { address }
            return GeocodedAddress(LatLng(lat, lon), label)
        }
        return null
    }

    private fun geocodeAddressAndRoute(address: String) {
        val cleanAddress = address.trim().replace(Regex("\\s+"), " ")
        if (cleanAddress.isBlank()) {
            toast("Введите адрес назначения")
            return
        }
        toast("Ищем адрес…")
        Thread {
            var result: GeocodedAddress? = null
            var networkFailure = false
            try {
                result = findWithPhoton(cleanAddress)
            } catch (_: Exception) {
                networkFailure = true
            }
            if (result == null) {
                try {
                    result = findWithNominatim(cleanAddress)
                } catch (_: Exception) {
                    networkFailure = true
                }
            }
            val found = result
            runOnUiThread {
                if (found != null) {
                    calculateTruckRoute(found.point, found.label)
                } else {
                    val message = if (networkFailure) {
                        "Сервис поиска временно недоступен. Проверьте подключение к интернету и попробуйте ещё раз. Ваш адрес не потерян: вернитесь к форме и повторите поиск."
                    } else {
                        "По этому адресу нет точного совпадения. Проверьте город, улицу, номер дома и индекс. Выберите город и улицу из подсказок."
                    }
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(if (networkFailure) "Поиск временно недоступен" else "Адрес не найден")
                        .setMessage(message)
                        .setPositiveButton("Понятно", null)
                        .show()
                }
            }
        }.start()
    }

    private fun profileNumber(key: String, fallback: Double): Double {
        val raw = getPreferences(0).getString(key, null) ?: return fallback
        return Regex("-?\\d+(?:[.,]\\d+)?").find(raw)?.value?.replace(',', '.')?.toDoubleOrNull() ?: fallback
    }

    private fun calculateTruckRoute(destination: LatLng, label: String, intermediate: LatLng? = null) {
        val origin = lastKnownLocation ?: latestNavigationFix
        if (origin == null) {
            toast("Адрес найден, но GPS ещё не определён. Включите геолокацию и подождите фикса.")
            ensureLocationPermission()
            return
        }
        val prefs = getPreferences(0)
        val mass = profileNumber("truck_mass", 40.0)
        val heightText = prefs.getString("truck_height", "4,0 м") ?: "4,0 м"
        val widthText = prefs.getString("truck_width", "2,55 м") ?: "2,55 м"
        val height = if (heightText.contains("До 3")) 3.0 else if (heightText.contains("3,0–3,5")) 3.5 else if (heightText.contains("3,5–4,0")) 4.0 else 4.0
        val width = if (widthText.contains("До 2,3")) 2.3 else if (widthText.contains("2,3–2,5")) 2.5 else if (widthText.contains("2,5–2,55")) 2.55 else 2.55
        val adr = (prefs.getString("truck_adr", "Нет ADR") ?: "Нет ADR").contains("Есть")
        val locations = JSONArray()
            .put(JSONObject().put("lat", origin.latitude).put("lon", origin.longitude))
        if (intermediate != null) {
            locations.put(JSONObject().put("lat", intermediate.latitude).put("lon", intermediate.longitude))
        }
        locations.put(JSONObject().put("lat", destination.latitude).put("lon", destination.longitude))
        val request = JSONObject().put("locations", locations)
            .put("costing", "truck")
            .put("costing_options", JSONObject().put("truck", JSONObject()
                .put("height", height).put("width", width)
                .put("length", profileNumber("truck_total_length", 16.5))
                .put("weight", mass).put("axle_load", profileNumber("truck_axle_load", 9.0))
                .put("axle_count", profileNumber("truck_axle_count", 5.0).toInt())
                .put("hazmat", adr).put("use_truck_route", 0.8)))
            .put("units", "kilometers").put("directions_type", "maneuvers")
            .put("shape_format", "polyline6").put("alternates", 2)
        toast("Рассчитываем грузовой маршрут…")
        Thread {
            var c: HttpURLConnection? = null
            try {
                c = (URL("https://valhalla1.openstreetmap.de/route").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000; doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("User-Agent", "TruckersPolska/1.0 (Android)")
                }
                c.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
                val status = c.responseCode
                val stream = if (status in 200..299) c.inputStream else c.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) throw IllegalStateException("Маршрутизатор вернул HTTP $status")
                val response = JSONObject(body)
                fun readOption(trip: JSONObject, routeName: String): RouteOption {
                    val legs = trip.getJSONArray("legs")
                    val points = mutableListOf<LatLng>()
                    val maneuvers = mutableListOf<RouteManeuver>()
                    var distanceKm = 0.0
                    var durationSeconds = 0.0
                    for (legIndex in 0 until legs.length()) {
                        val leg = legs.getJSONObject(legIndex)
                        val legPoints = decodePolyline6(leg.getString("shape"))
                        val offset = points.size - if (points.isNotEmpty() && legPoints.isNotEmpty()) 1 else 0
                        if (points.isEmpty()) points.addAll(legPoints)
                        else points.addAll(legPoints.drop(1))
                        val summary = leg.optJSONObject("summary") ?: JSONObject()
                        distanceKm += summary.optDouble("length", 0.0)
                        durationSeconds += summary.optDouble("time", 0.0)
                        val steps = leg.optJSONArray("maneuvers") ?: JSONArray()
                        for (index in 0 until steps.length()) {
                            val maneuver = steps.optJSONObject(index) ?: continue
                            val instruction = maneuver.optString("instruction").trim()
                            if (instruction.isNotBlank()) {
                                val lanes = maneuver.optJSONArray("turn_lanes") ?: maneuver.optJSONArray("lanes")
                                val laneText = if (lanes != null) (0 until lanes.length()).mapNotNull { laneIndex ->
                                    val lane = lanes.optJSONObject(laneIndex)
                                    lane?.optString("indications")?.takeIf { it.isNotBlank() }
                                        ?: lane?.optString("direction")?.takeIf { it.isNotBlank() }
                                }.joinToString("   ") else ""
                                maneuvers.add(RouteManeuver(instruction,
                                    (offset + maneuver.optInt("begin_shape_index", 0)).coerceIn(0, (points.size - 1).coerceAtLeast(0)),
                                    laneText))
                            }
                        }
                    }
                    val summary = trip.optJSONObject("summary")
                    if (summary != null) {
                        distanceKm = summary.optDouble("length", distanceKm)
                        durationSeconds = summary.optDouble("time", durationSeconds)
                    }
                    val instructions = maneuvers.take(4).map { it.instruction }
                    return RouteOption(points, distanceKm, durationSeconds, instructions, routeName, maneuvers)
                }
                val options = mutableListOf<RouteOption>()
                options.add(readOption(response.getJSONObject("trip"), "Основной маршрут"))
                val alternates = response.optJSONArray("alternates") ?: JSONArray()
                for (i in 0 until alternates.length()) {
                    val item = alternates.getJSONObject(i)
                    val trip = item.optJSONObject("trip") ?: item
                    try { options.add(readOption(trip, "Альтернативный маршрут " + (i + 1))) }
                    catch (_: Exception) { /* Ignore malformed alternatives, keep valid routes. */ }
                }
                runOnUiThread {
                    routeOptions = options
                    selectedRouteIndex = 0
                    activeRouteDestination = label
                    applySelectedRoute()
                    showRoutePreview(adr)
                }
            } catch (e: Exception) { runOnUiThread { toast(e.message ?: "Не удалось построить маршрут") } }
            finally { c?.disconnect() }
        }.start()
    }

    private fun decodePolyline6(encoded: String): List<LatLng> {
        val points = mutableListOf<LatLng>()
        var i = 0; var lat = 0; var lon = 0
        while (i < encoded.length) {
            var shift = 0; var result = 0; var b: Int
            do { if (i >= encoded.length) throw IllegalArgumentException("Повреждён маршрут")
                b = encoded[i++].code - 63; result = result or ((b and 31) shl shift); shift += 5
            } while (b >= 32)
            lat += if ((result and 1) != 0) (result shr 1).inv() else result shr 1
            shift = 0; result = 0
            do { if (i >= encoded.length) throw IllegalArgumentException("Повреждён маршрут")
                b = encoded[i++].code - 63; result = result or ((b and 31) shl shift); shift += 5
            } while (b >= 32)
            lon += if ((result and 1) != 0) (result shr 1).inv() else result shr 1
            points.add(LatLng(lat / 1e6, lon / 1e6))
        }
        return points
    }

    private fun applySelectedRoute() {
        val option = routeOptions.getOrNull(selectedRouteIndex) ?: return
        activeRoutePoints = option.points
        activeRouteDistanceKm = option.distanceKm
        activeRouteDurationSeconds = option.durationSeconds
        activeRouteManeuvers = option.maneuvers
        lastAnnouncedManeuverIndex = -1
        updateRouteHud(
            option.distanceKm,
            option.durationSeconds,
            System.currentTimeMillis() + (option.durationSeconds * 1000.0).toLong()
        )
    }

    private fun updateRouteHud(distanceKm: Double, durationSeconds: Double, etaMillis: Long) {
        val distanceText = "%.1f км".format(Locale.US, distanceKm.coerceAtLeast(0.0))
        val minutes = (durationSeconds.coerceAtLeast(0.0) / 60.0).toInt()
        val timeText = if (minutes >= 60) "${minutes / 60} ч ${minutes % 60} мин" else "${minutes} мин"
        val etaText = java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(java.util.Date(etaMillis))
        listOf(homeBottomDock, navigationSummaryPanel).forEach { panel ->
            panel?.findViewWithTag<TextView>("navigation_remaining")?.text = distanceText
            panel?.findViewWithTag<TextView>("navigation_time_left")?.text = timeText
            panel?.findViewWithTag<TextView>("navigation_eta")?.text = etaText
        }
    }

    private fun showRoutePreview(adr: Boolean) {
        if (routeOptions.isEmpty()) { toast("Нет доступных вариантов маршрута"); showRouteMenu(); return }
        navigationActive = false
        showHome()
        currentBackAction = { clearRoutePreview(); showRouteMenu() }

        val panel = col().apply {
            background = cardBg(Color.rgb(20, 23, 29), 18)
            setPadding(dp(10), dp(9), dp(10), dp(9))
            elevation = dp(12).toFloat()
        }
        panel.addView(txt("МАРШРУТ ДО ПУНКТА НАЗНАЧЕНИЯ", 9f, muted, true))
        panel.addView(txt(activeRouteDestination, 13f, white, true)
            .apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        panel.addView(txt("Выберите вариант", 10f, muted))
        val cardsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        routeOptions.forEachIndexed { index, option ->
            val selected = index == selectedRouteIndex
            val h = (option.durationSeconds / 3600).toInt()
            val m = ((option.durationSeconds % 3600) / 60).toInt()
            val card = col().apply {
                background = cardBg(if (selected) Color.rgb(38, 48, 65) else panel2, 15)
                setPadding(dp(10), dp(9), dp(10), dp(9))
                minimumWidth = dp(142)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    selectedRouteIndex = index
                    applySelectedRoute()
                    showRoutePreview(adr)
                }
            }
            card.addView(txt(if (selected) "●  ВЫБРАН" else option.label, 10f,
                if (selected) Color.rgb(112, 174, 255) else muted, true))
            card.addView(txt("%.0f км".format(Locale.US, option.distanceKm), 20f, white, true))
            card.addView(txt(if (h > 0) "$h ч $m мин" else "$m мин", 12f, muted))
            card.addView(txt(if (selected) "Оптимальный выбор" else "Другой вариант", 9f, muted))
            if (adr) card.addView(txt("ADR учтён", 10f, muted))
            cardsRow.addView(card, LinearLayout.LayoutParams(dp(150), -2).apply { marginEnd = dp(7) })
        }
        val horizontal = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(cardsRow)
        }
        panel.addView(horizontal, match().apply { topMargin = dp(9); bottomMargin = dp(5) })
        panel.addView(primary("Начать движение") { startNavigation() })
        routePreviewPanel = panel
        homeContent.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(9), 0, dp(9), dp(9))
        })
        drawRoutePreviewLines()
    }

    private fun clearRoutePreview() {
        routePreviewPanel?.let { (it.parent as? ViewGroup)?.removeView(it) }
        routePreviewPanel = null
        routePreviewHeader?.let { (it.parent as? ViewGroup)?.removeView(it) }
        routePreviewHeader = null
        clearRouteLines()
    }

    private fun clearRouteLines() {
        val map = truckMap
        routePreviewPolylines.forEach { line -> try { map?.removePolyline(line) } catch (_: Exception) {} }
        routePreviewPolylines.clear()
        activeRoutePolyline = null
    }

    private fun drawRoutePreviewLines() {
        mapView.getMapAsync { map ->
            clearRouteLines()
            routeOptions.forEachIndexed { index, option ->
                if (index == selectedRouteIndex || option.points.size < 2) return@forEachIndexed
                // Muted, hairline alternatives keep the selected road visually dominant.
                routePreviewPolylines.add(map.addPolyline(PolylineOptions().addAll(option.points)
                    .color(Color.rgb(112, 119, 124)).width(dp(2).toFloat())))
            }
            val selected = routeOptions.getOrNull(selectedRouteIndex) ?: return@getMapAsync
            if (selected.points.size >= 2) {
                // Valhalla geometry follows the road centreline. A narrow green stroke
                // keeps the highlight inside the carriageway instead of painting a wide halo.
                activeRoutePolyline = map.addPolyline(PolylineOptions().addAll(selected.points)
                    .color(Color.rgb(76, 175, 112)).width(dp(3).toFloat()))
                routePreviewPolylines.add(activeRoutePolyline!!)
                try {
                    // Fit only the currently selected route from its first point to its destination.
                    // Alternatives can take different corridors and must not zoom the chosen route out.
                    val bounds = org.maplibre.android.geometry.LatLngBounds.Builder().apply {
                        selected.points.forEach { include(it) }
                    }.build()
                    mapView.post {
                        try {
                            val sidePadding = dp(34)
                            // Keep the entire route visible above the bottom route-choice panel.
                            val bottomPadding = (routePreviewPanel?.height ?: dp(220)) + dp(28)
                            map.animateCamera(CameraUpdateFactory.newLatLngBounds(
                                bounds, sidePadding, dp(42), sidePadding, bottomPadding
                            ), 450)
                        } catch (_: Exception) {
                            map.animateCamera(CameraUpdateFactory.newLatLngZoom(selected.points.last(), 6.0))
                        }
                    }
                } catch (_: Exception) {
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(selected.points.last(), 6.0))
                }
            }
        }
    }

    private fun startNavigation() {
        if (activeRoutePoints.size < 2) { toast("Сначала выберите корректный маршрут"); return }
        navigationActive = true
        navigationCameraFocusedForStart = false
        navigationArrivalSamples = 0
        navigationDestinationPoint = activeRoutePoints.lastOrNull()
        recoveryTargetPoint = null
        offRouteSamples = 0
        recoveryRouteActive = false
        rerouteInProgress = false
        routePreviewPanel?.let { (it.parent as? ViewGroup)?.removeView(it) }
        routePreviewPanel = null
        showHome()
        currentBackAction = {
            AlertDialog.Builder(this).setTitle("Завершить навигацию?")
                .setMessage("Текущий маршрут будет закрыт.")
                .setNegativeButton("Продолжить", null)
                .setPositiveButton("Завершить") { _, _ -> finishNavigation() }.show()
        }
        drawActiveNavigationRoute()
        navigationFollowEnabled = true
        latestNavigationFix?.let { updateNavigationProgress(it) }
        focusNavigationCamera()
    }

    // Switch from the full-route overview to a close, forward-facing driving view
    // as soon as the driver starts the selected route.
    private fun focusNavigationCamera() {
        mapView.post {
            mapView.getMapAsync { map ->
                val fix = latestNavigationFix ?: lastKnownLocation
                val target = fix?.let { LatLng(it.latitude, it.longitude) }
                    ?: activeRoutePoints.firstOrNull()
                    ?: return@getMapAsync
                navigationCameraFocusedForStart = fix != null
                val heading = fix?.takeIf { it.hasBearing() }?.bearing ?: lastHeading
                navigationDisplayLatitude = target.latitude
                navigationDisplayLongitude = target.longitude
                navigationDisplayBearing = heading
                lastHeading = heading
                navigationFollowEnabled = true
                val camera = CameraPosition.Builder()
                    .target(target)
                    .zoom(17.5)
                    .bearing(heading.toDouble())
                    .tilt(48.0)
                    .build()
                // The live GPS frame loop also moves the camera every 16 ms. An animated
                // camera transition is overwritten by that loop before its zoom completes.
                // Apply the driving zoom/tilt immediately; the frame loop then keeps this zoom
                // while smoothly following the latest GPS position and heading.
                map.moveCamera(CameraUpdateFactory.newCameraPosition(camera))
            }
        }
    }

    private fun drawActiveNavigationRoute() {
        mapView.getMapAsync { map ->
            clearRouteLines()
            if (activeRoutePoints.size < 2) return@getMapAsync
            routePreviewPolylines.add(map.addPolyline(PolylineOptions().addAll(activeRoutePoints)
                .color(Color.argb(220, 8, 24, 42)).width(dp(7).toFloat())))
            activeRoutePolyline = map.addPolyline(PolylineOptions().addAll(activeRoutePoints)
                .color(Color.rgb(0, 112, 255)).width(dp(4).toFloat()))
            routePreviewPolylines.add(activeRoutePolyline!!)
        }
    }

    private fun showNavigationGuidance() {
        navigationGuidancePanel?.let { (it.parent as? ViewGroup)?.removeView(it) }
        navigationGuidancePanel = null

        val summary = row().apply {
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(Color.argb(238, 20, 23, 29), 16)
            setPadding(dp(8), dp(7), dp(7), dp(7))
            elevation = dp(10).toFloat()
        }
        fun gauge(caption: String, tagName: String, initial: String): LinearLayout =
            col().apply {
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(2), dp(6), dp(2))
                addView(txt(caption, 8f, muted, true))
                addView(txt(initial, 15f, white, true).apply { tag = tagName })
            }
        summary.addView(gauge("КМ ОСТАЛОСЬ", "navigation_remaining", "--"), weight())
        summary.addView(gauge("ВРЕМЯ В ПУТИ", "navigation_time_left", "--"), weight())
        summary.addView(gauge("ПРИБЫТИЕ", "navigation_eta", "--:--"), weight())
        val cancel = TextView(this).apply {
            text = "×"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(238, 240, 244))
            background = rounded(Color.rgb(52, 55, 62), 11)
            contentDescription = "Сбросить маршрут"
            isClickable = true
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setMessage("Отменить текущий маршрут?")
                    .setNegativeButton("Нет", null)
                    .setPositiveButton("Отменить") { _, _ -> finishNavigation() }
                    .show()
            }
        }
        summary.addView(cancel, LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            leftMargin = dp(4)
        })
        navigationSummaryPanel = summary
        homeContent.addView(summary, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(7), 0, dp(7), dp(7))
        })
    }

    private fun updateNavigationProgress(location: Location) {
        if (!navigationActive || activeRoutePoints.isEmpty()) return
        var nearestIndex = 0
        var nearestDistance = Float.MAX_VALUE
        activeRoutePoints.forEachIndexed { index, point ->
            val result = FloatArray(1)
            Location.distanceBetween(location.latitude, location.longitude, point.latitude, point.longitude, result)
            if (result[0] < nearestDistance) { nearestDistance = result[0]; nearestIndex = index }
        }
        val destination = navigationDestinationPoint ?: activeRoutePoints.last()
        val destinationDistance = FloatArray(1)
        Location.distanceBetween(location.latitude, location.longitude, destination.latitude, destination.longitude, destinationDistance)
        checkOffRoute(location, nearestIndex, nearestDistance)
        announceUpcomingTurn(nearestIndex)
        updateTurnInfo(nearestIndex)
        if (recoveryRouteActive && recoveryTargetPoint != null) {
            val recoveryDistance = FloatArray(1)
            Location.distanceBetween(location.latitude, location.longitude,
                recoveryTargetPoint!!.latitude, recoveryTargetPoint!!.longitude, recoveryDistance)
            if (recoveryDistance[0] <= 85f && !rerouteInProgress) {
                recoveryRouteActive = false
                recoveryTargetPoint = null
                requestNavigationReroute(destination, recovery = false)
            }
        }
        if (destinationDistance[0] <= 65f) navigationArrivalSamples++ else navigationArrivalSamples = 0
        if (navigationArrivalSamples >= 3) { finishNavigation(arrived = true); return }

        var remainingMeters = 0.0
        for (index in nearestIndex until activeRoutePoints.lastIndex) {
            val a = activeRoutePoints[index]
            val b = activeRoutePoints[index + 1]
            val segment = FloatArray(1)
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, segment)
            remainingMeters += segment[0]
        }
        val remainingKm = remainingMeters / 1000.0
        val totalKm = activeRouteDistanceKm.coerceAtLeast(0.1)
        val remainingSeconds = activeRouteDurationSeconds * (remainingKm / totalKm).coerceIn(0.0, 1.0)
        val eta = java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(java.util.Date(System.currentTimeMillis() + (remainingSeconds * 1000).toLong()))
        // Navigation stays map-first: no persistent instruction banner at the top.
        // The bottom HUD contains only distance, remaining drive time and ETA.
        updateRouteHud(remainingKm, remainingSeconds,
            System.currentTimeMillis() + (remainingSeconds * 1000.0).toLong())
    }

    private fun updateTurnInfo(nearestIndex: Int) {
        val next = activeRouteManeuvers.firstOrNull { it.beginShapeIndex > nearestIndex }
        if (!navigationActive || next == null || activeRoutePoints.isEmpty()) {
            turnInfoPanel?.visibility = View.GONE
            return
        }
        var meters = 0.0
        val end = next.beginShapeIndex.coerceAtMost(activeRoutePoints.lastIndex)
        for (index in nearestIndex until end) {
            val a = activeRoutePoints[index]
            val b = activeRoutePoints[index + 1]
            val segment = FloatArray(1)
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, segment)
            meters += segment[0]
        }
        if (meters > 350.0) {
            turnInfoPanel?.visibility = View.GONE
            return
        }
        turnInfoPanel?.visibility = View.VISIBLE
        turnInfoPanel?.findViewWithTag<TextView>("turn_instruction")?.text = next.instruction
        turnInfoPanel?.findViewWithTag<TextView>("turn_distance")?.text =
            if (meters >= 1000) String.format(Locale.US, "Через %.1f км", meters / 1000.0)
            else "Через " + meters.toInt() + " м"
        val laneView = turnInfoPanel?.findViewWithTag<TextView>("turn_lanes")
        laneView?.text = next.laneGuidance
        laneView?.visibility = if (next.laneGuidance.isBlank()) View.GONE else View.VISIBLE
    }

    private fun announceUpcomingTurn(nearestIndex: Int) {
        if (!navigationActive || !turnWarningTtsReady || activeRouteManeuvers.isEmpty()) return
        val maneuver = activeRouteManeuvers.firstOrNull {
            it.beginShapeIndex > nearestIndex && it.beginShapeIndex != lastAnnouncedManeuverIndex
        } ?: return
        var distanceMeters = 0.0
        val endIndex = maneuver.beginShapeIndex.coerceAtMost(activeRoutePoints.lastIndex)
        for (index in nearestIndex until endIndex) {
            val a = activeRoutePoints[index]
            val b = activeRoutePoints[index + 1]
            val segment = FloatArray(1)
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, segment)
            distanceMeters += segment[0]
        }
        if (distanceMeters <= 300.0) {
            lastAnnouncedManeuverIndex = maneuver.beginShapeIndex
            val cleanInstruction = maneuver.instruction.replace(Regex("\\s+"), " ").trim()
            val message = if (cleanInstruction.isBlank()) "Через триста метров поворот."
                else "Через триста метров " + cleanInstruction
            turnWarningTts?.speak(message, TextToSpeech.QUEUE_ADD, null, "turn_" + maneuver.beginShapeIndex)
        }
    }

    private fun checkOffRoute(location: Location, nearestIndex: Int, nearestDistance: Float) {
        if (!navigationActive || rerouteInProgress) return
        if (location.hasAccuracy() && location.accuracy > 40f) return
        if (SystemClock.elapsedRealtime() - lastRerouteAtMs < 12_000L) return
        if (nearestDistance > 95f) offRouteSamples++ else offRouteSamples = 0
        if (offRouteSamples < 3) return
        offRouteSamples = 0
        val destination = navigationDestinationPoint ?: activeRoutePoints.lastOrNull() ?: return
        if (!recoveryRouteActive) {
            val target = activeRoutePoints.getOrNull(nearestIndex) ?: return
            recoveryTargetPoint = target
            requestNavigationReroute(target, recovery = true)
            toast("Вы отклонились от маршрута. Строим путь для возврата.")
        } else {
            // The suggested return manoeuvre was missed: route from the live GPS fix
            // directly to the original destination instead of repeating the same advice.
            recoveryRouteActive = false
            recoveryTargetPoint = null
            requestNavigationReroute(destination, recovery = false)
            toast("Поворот для возврата пропущен. Перестраиваем путь от текущего положения.")
        }
    }

    private fun requestNavigationReroute(destination: LatLng, recovery: Boolean) {
        val origin = latestNavigationFix ?: lastKnownLocation ?: return
        if (rerouteInProgress) return
        rerouteInProgress = true
        lastRerouteAtMs = SystemClock.elapsedRealtime()
        val prefs = getPreferences(0)
        val mass = profileNumber("truck_mass", 40.0)
        val heightText = prefs.getString("truck_height", "4,0 м") ?: "4,0 м"
        val widthText = prefs.getString("truck_width", "2,55 м") ?: "2,55 м"
        val height = if (heightText.contains("До 3")) 3.0 else if (heightText.contains("3,0–3,5")) 3.5 else 4.0
        val width = if (widthText.contains("До 2,3")) 2.3 else if (widthText.contains("2,3–2,5")) 2.5 else 2.55
        val adr = (prefs.getString("truck_adr", "Нет ADR") ?: "Нет ADR").contains("Есть")
        val request = JSONObject().put("locations", JSONArray()
            .put(JSONObject().put("lat", origin.latitude).put("lon", origin.longitude))
            .put(JSONObject().put("lat", destination.latitude).put("lon", destination.longitude)))
            .put("costing", "truck")
            .put("costing_options", JSONObject().put("truck", JSONObject()
                .put("height", height).put("width", width)
                .put("length", profileNumber("truck_total_length", 16.5))
                .put("weight", mass).put("axle_load", profileNumber("truck_axle_load", 9.0))
                .put("axle_count", profileNumber("truck_axle_count", 5.0).toInt())
                .put("hazmat", adr).put("use_truck_route", 0.8)))
            .put("units", "kilometers").put("directions_type", "maneuvers")
            .put("shape_format", "polyline6").put("alternates", 0)
        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("https://valhalla1.openstreetmap.de/route").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 30000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("User-Agent", "TruckersPolska/1.0 (Android)")
                }
                connection.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) throw IllegalStateException("HTTP $status")
                val trip = JSONObject(body).getJSONObject("trip")
                val leg = trip.getJSONArray("legs").getJSONObject(0)
                val points = decodePolyline6(leg.getString("shape"))
                val summary = trip.optJSONObject("summary") ?: leg.optJSONObject("summary") ?: JSONObject()
                val steps = leg.optJSONArray("maneuvers") ?: JSONArray()
                val maneuvers = (0 until steps.length()).mapNotNull { i ->
                    val maneuver = steps.optJSONObject(i) ?: return@mapNotNull null
                    val instruction = maneuver.optString("instruction").trim()
                    if (instruction.isBlank()) null else RouteManeuver(instruction,
                        maneuver.optInt("begin_shape_index", 0).coerceIn(0, (points.size - 1).coerceAtLeast(0)))
                }
                val option = RouteOption(points, summary.optDouble("length", 0.0),
                    summary.optDouble("time", 0.0), maneuvers.take(4).map { it.instruction },
                    if (recovery) "Возврат на маршрут" else "Перестроенный маршрут", maneuvers)
                if (points.size < 2) throw IllegalStateException("Маршрут не найден")
                runOnUiThread {
                    rerouteInProgress = false
                    if (!navigationActive) return@runOnUiThread
                    routeOptions = listOf(option)
                    selectedRouteIndex = 0
                    activeRouteManeuvers = option.maneuvers
                    lastAnnouncedManeuverIndex = -1
                    activeRoutePoints = option.points
                    activeRouteDistanceKm = option.distanceKm
                    activeRouteDurationSeconds = option.durationSeconds
                    if (recovery) recoveryRouteActive = true
                    else {
                        recoveryRouteActive = false
                        recoveryTargetPoint = null
                    }
                    drawActiveNavigationRoute()
                    latestNavigationFix?.let { updateNavigationProgress(it) }
                    if (!recovery) toast("Маршрут обновлён от текущего положения.")
                }
            } catch (error: Exception) {
                runOnUiThread {
                    rerouteInProgress = false
                    offRouteSamples = 0
                    toast("Не удалось перестроить маршрут. Повторим при следующем GPS-обновлении.")
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun finishNavigation(arrived: Boolean = false) {
        navigationActive = false
        activeRouteManeuvers = emptyList()
        lastAnnouncedManeuverIndex = -1
        turnInfoPanel?.visibility = View.GONE
        navigationArrivalSamples = 0
        navigationDestinationPoint = null
        recoveryTargetPoint = null
        offRouteSamples = 0
        rerouteInProgress = false
        recoveryRouteActive = false
        navigationGuidancePanel?.let { (it.parent as? ViewGroup)?.removeView(it) }
        navigationGuidancePanel = null
        updateRouteHud(0.0, 0.0, System.currentTimeMillis())
        routePreviewPanel?.let { (it.parent as? ViewGroup)?.removeView(it) }
        routePreviewPanel = null
        clearRouteLines()
        activeRoutePoints = emptyList()
        activeRouteDistanceKm = 0.0
        activeRouteDurationSeconds = 0.0
        activeRouteDestination = ""
        routeOptions = emptyList()
        selectedRouteIndex = 0
        currentBackAction = null
        showHome()
        if (arrived) toast("Вы прибыли. Навигация завершена.") else toast("Навигация завершена")
    }

    private fun showRouteOnMap() { startNavigation() }

    private fun showMapPicker() {
        currentBackAction = { showRouteMenu() }
        root.removeAllViews()
        (mapView.parent as? ViewGroup)?.removeView(mapView)
        val frame = FrameLayout(this)
        frame.addView(mapView, FrameLayout.LayoutParams(-1, -1))
        root.addView(frame, FrameLayout.LayoutParams(-1, -1))
        mapView.isClickable = true
        mapView.isFocusable = true
        mapView.getMapAsync { map ->
            truckMap = map
            map.uiSettings.isScrollGesturesEnabled = true
            map.uiSettings.isZoomGesturesEnabled = true
            // Keep the map north-up while allowing normal pinch zoom and panning.
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = true
            map.uiSettings.isDoubleTapGesturesEnabled = true
            map.uiSettings.isQuickZoomGesturesEnabled = true
            // The style is loaded once in onCreate. Re-setting it on every screen
            // switch interrupts gestures and can make panning appear unresponsive.
            map.cameraPosition = CameraPosition.Builder().target(selectedPoint).zoom(13.0).build()
            map.addOnMapClickListener { point ->
                showSelectedMapPoint(map, point)
                mapPickerCoordinates?.text = String.format(Locale.US, "%.5f, %.5f", point.latitude, point.longitude)
                true
            }
            map.addOnCameraMoveListener {
                val center = map.cameraPosition.target
                if (center != null) {
                    selectedPoint = center
                    mapPickerCoordinates?.text = "%.5f, %.5f".format(center.latitude, center.longitude)
                }
            }
        }
        val top = row().apply { background = cardBg(panel, 16); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        top.addView(textButton("‹").apply { setOnClickListener { showRouteMenu() } })
        top.addView(txt("Выбрать на карте", 17f, white, true), weight())
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { setMargins(dp(12), dp(12), dp(12), 0) })
        val bottom = col().apply { background = cardBg(panel, 18); setPadding(dp(14), dp(12), dp(14), dp(12)) }
        bottom.addView(txt("Коснитесь карты, чтобы выбрать точку", 13f, muted))
        mapPickerCoordinates = txt("%.5f, %.5f".format(selectedPoint.latitude, selectedPoint.longitude), 14f, white, true)
        bottom.addView(mapPickerCoordinates)
        bottom.addView(primary("Построить маршрут сюда") {
            calculateTruckRoute(selectedPoint, "%.6f, %.6f".format(Locale.US, selectedPoint.latitude, selectedPoint.longitude))
        })
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })
    }

    private fun showDirectory(fromMainMenu: Boolean = false) {
        directoryOpenedFromMainMenu = fromMainMenu
        val b = page("База предприятий", "Адреса, фотографии и отзывы сообщества водителей") {
            if (directoryOpenedFromMainMenu) showMainMenu() else showRouteMenu()
        }
        val search = EditText(this).apply {
            hint = "Название фирмы или адрес"; setTextColor(white); setHintTextColor(muted)
            textSize = 15f; setSingleLine(true); setPadding(dp(13), dp(11), dp(13), dp(11)); background = cardBg(panel2, 13)
        }
        b.addView(search, match())
        val results = col()
        b.addView(results)
        fun refresh(q: String) {
            results.removeAllViews()
            companies.filter { it.name.contains(q, true) || it.address.contains(q, true) }.forEach { c ->
                val item = col().apply { background = cardBg(panel, 15); setPadding(dp(13), dp(12), dp(13), dp(12)) }
                val top = row()
                top.addView(txt("▣", 26f, accent, true))
                val details = col().apply { setPadding(dp(12), 0, dp(4), 0) }
                details.addView(txt(c.name, 16f, white, true))
                details.addView(txt(c.address, 12f, muted))
                top.addView(details, weight())
                val avg = if (c.reviews.isEmpty()) "—" else "★ %.1f".format(c.reviews.map { it.rating }.average())
                top.addView(txt(avg, 13f, accent, true))
                item.addView(top)
                item.addView(txt(c.note.ifBlank { "Пока нет полезных заметок" }, 12f, muted).apply { setPadding(0, dp(8), 0, 0) })
                item.addView(txt(c.reviews.size.toString() + " отзывов водителей", 11f, accent).apply { setPadding(0, dp(5), 0, 0) })
                item.setOnClickListener { showCompany(c) }
                results.addView(item, match().apply { bottomMargin = dp(9) })
            }
            if (results.childCount == 0) results.addView(note("Ничего не найдено. Вы можете добавить предприятие."))
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, before: Int, count: Int) { refresh(s?.toString() ?: "") }
            override fun afterTextChanged(e: Editable?) {}
        })
        refresh("")
        b.addView(primary("＋ Добавить предприятие") { showAddCompany("") })
        b.addView(secondary(if (directoryOpenedFromMainMenu) "Назад в меню" else "Назад к маршруту") {
            if (directoryOpenedFromMainMenu) showMainMenu() else showRouteMenu()
        })
        showPage(b)
    }

    private fun showCompany(c: Company) {
        val b = page(c.name, c.address) { showDirectory(fromMainMenu = directoryOpenedFromMainMenu) }
        b.addView(info("Информация от водителей", c.note.ifBlank { "Пока нет заметок." }))
        val score = if (c.reviews.isEmpty()) "Пока нет оценок" else
            "★ %.1f · %d отзывов".format(c.reviews.map { it.rating }.average(), c.reviews.size)
        b.addView(txt(score, 16f, accent, true))
        b.addView(txt("Отзывы водителей", 16f, white, true).apply { setPadding(0, dp(12), 0, dp(8)) })
        if (c.reviews.isEmpty()) b.addView(note("Будьте первым, кто оставит отзыв."))
        c.reviews.asReversed().forEach { r ->
            val item = col().apply { background = cardBg(panel, 13); setPadding(dp(12), dp(10), dp(12), dp(10)) }
            item.addView(txt(r.author + " · " + r.date, 13f, white, true))
            item.addView(txt("★".repeat(r.rating) + "☆".repeat(5-r.rating), 14f, accent))
            item.addView(txt(r.text, 13f, muted))
            b.addView(item, match().apply { bottomMargin = dp(8) })
        }
        b.addView(primary("Написать отзыв") { showReview(c) })
        b.addView(secondary("Построить маршрут") { selectedPoint = LatLng(c.lat, c.lon); showMapPicker() })
        b.addView(secondary("Назад к базе") { showDirectory(fromMainMenu = directoryOpenedFromMainMenu) })
        showPage(b)
    }

    private fun showAddCompany(prefill: String) {
        val b = page("Добавить предприятие", "Поделитесь полезным адресом с другими водителями") {
            showDirectory(fromMainMenu = directoryOpenedFromMainMenu)
        }
        val name = field(b, "Название фирмы *", "")
        val address = field(b, "Подробный адрес *", prefill)
        val note = field(b, "Полезное сообщение о фирме", "")
        note.minLines = 3; note.gravity = Gravity.TOP
        b.addView(note("Например: въезд для грузовиков, регистрация на проходной, парковка, часы работы."))
        b.addView(primary("Сохранить предприятие") {
            if (name.text.isBlank() || address.text.isBlank()) toast("Заполните название и адрес")
            else if (companies.any { it.name.equals(name.text.toString().trim(), true) && it.address.equals(address.text.toString().trim(), true) })
                toast("Такое предприятие уже есть в локальной базе")
            else {
                val c = Company(name.text.toString().trim(), address.text.toString().trim(), note.text.toString().trim(),
                    selectedPoint.latitude, selectedPoint.longitude)
                companies.add(c); saveData(); showCompany(c)
            }
        })
        b.addView(secondary("Отмена") { showDirectory(fromMainMenu = directoryOpenedFromMainMenu) })
        showPage(b)
    }

    private fun showReview(c: Company) {
        val b = page("Добавить отзыв", c.name) { showCompany(c) }
        var rating = 5
        val stars = txt("★★★★★  5 / 5", 24f, accent, true)
        stars.setOnClickListener { rating = if (rating <= 1) 5 else rating - 1; stars.text = "★".repeat(rating) + "☆".repeat(5-rating) + "  " + rating + " / 5" }
        b.addView(txt("Оценка — нажимайте на звёзды, чтобы изменить", 12f, muted))
        b.addView(stars)
        val comment = field(b, "Ваш комментарий", "")
        comment.minLines = 4; comment.gravity = Gravity.TOP
        b.addView(primary("Опубликовать отзыв") {
            if (comment.text.isBlank()) toast("Напишите комментарий")
            else {
                c.reviews.add(Review(driverLogin.ifBlank { "Водитель" }, "только что", rating, comment.text.toString().trim()))
                saveData(); showCompany(c)
            }
        })
        b.addView(secondary("Отмена") { showCompany(c) })
        showPage(b)
    }

    private fun showProfile(first: Boolean) {
        val b = page("Профиль водителя", "Профиль будет отображаться рядом с вашими отзывами") { showHome() }
        val name = field(b, "Имя или псевдоним", driverName)
        val login = field(b, "Логин", driverLogin)
        b.addView(note("Сейчас профиль хранится локально на этом телефоне. Для входа с разных устройств и общей базы подключим серверную авторизацию."))
        b.addView(primary("Сохранить профиль") {
            if (login.text.isBlank()) toast("Укажите логин")
            else {
                driverName = name.text.toString().trim()
                driverLogin = login.text.toString().trim().removePrefix("@")
                getPreferences(0).edit().putString("driver_name", driverName).putString("driver_login", driverLogin).apply()
                toast("Профиль сохранён"); showHome()
            }
        })
        if (!first) b.addView(secondary("Назад") { showHome() })
        showPage(b)
    }

    // Every menu page receives its own parent-navigation action.
    private fun page(title: String, subtitle: String, showBack: Boolean = true, onBack: () -> Unit): LinearLayout {
        currentBackAction = onBack
        val b = col()
        val head = row().apply { gravity = Gravity.CENTER_VERTICAL }
        if (showBack) head.addView(textButton("‹").apply { contentDescription = "Назад"; setOnClickListener { onBack() } })
        head.addView(txt("TRUCKERS POLSKA", 12f, accent, true), weight())
        b.addView(head)
        b.addView(txt(title, 25f, white, true).apply { setPadding(0, dp(13), 0, dp(4)) })
        b.addView(txt(subtitle, 13f, muted).apply { setPadding(0, 0, 0, dp(16)) })
        return b
    }

    private fun showPage(content: LinearLayout) {
        root.removeAllViews()
        (mapView.parent as? ViewGroup)?.removeView(mapView)
        val scroll = ScrollView(this).apply { isFillViewport = true; setBackgroundColor(bg); setPadding(dp(14), dp(12), dp(14), dp(24)) }
        // On tablets keep forms and cards at a comfortable reading width and center
        // them instead of stretching controls across the entire display.
        val tablet = resources.configuration.smallestScreenWidthDp >= 600
        val contentWidth = if (tablet) dp(720).coerceAtMost(resources.displayMetrics.widthPixels - dp(48)) else -1
        val contentFrame = FrameLayout(this)
        contentFrame.addView(content, FrameLayout.LayoutParams(contentWidth, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        scroll.addView(contentFrame, ViewGroup.LayoutParams(-1, -2))
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
    }

    private fun option(parent: LinearLayout, icon: String, title: String, sub: String, click: () -> Unit) {
        val item = row().apply { background = cardBg(panel, 15); gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(15), dp(12), dp(15)) }
        item.addView(txt(icon, 27f, accent, true))
        val text = col().apply { setPadding(dp(13), 0, dp(8), 0) }
        text.addView(txt(title, 16f, white, true))
        text.addView(txt(sub, 12f, muted))
        item.addView(text, weight())
        item.addView(txt("›", 25f, muted))
        item.setOnClickListener { click() }
        parent.addView(item, match().apply { bottomMargin = dp(10) })
    }

    private fun field(parent: LinearLayout, title: String, value: String): EditText {
        parent.addView(txt(title, 12f, muted, true).apply { setPadding(dp(2), dp(8), 0, dp(5)) })
        val e = EditText(this).apply {
            setText(value); setTextColor(white); setHintTextColor(muted); textSize = 15f
            setPadding(dp(13), dp(10), dp(13), dp(10)); background = cardBg(panel2, 12)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        parent.addView(e, match())
        return e
    }

    private fun info(title: String, value: String) = col().apply {
        background = cardBg(panel, 14); setPadding(dp(13), dp(11), dp(13), dp(11))
        addView(txt(title, 12f, accent, true)); addView(txt(value, 14f, white))
    }
    private fun note(value: String) = txt(value, 11f, muted).apply { setPadding(dp(2), dp(8), dp(2), dp(8)) }
    private fun primary(value: String, click: () -> Unit) = Button(this).apply {
        text = value; isAllCaps = false; textSize = 14f; setTextColor(Color.rgb(28, 25, 16))
        background = cardBg(accent, 13); setOnClickListener { click() }
        layoutParams = match().apply { topMargin = dp(12); bottomMargin = dp(5) }
    }
    private fun secondary(value: String, click: () -> Unit) = Button(this).apply {
        text = value; isAllCaps = false; textSize = 13f; setTextColor(white)
        background = cardBg(panel2, 13); setOnClickListener { click() }
        layoutParams = match().apply { topMargin = dp(7); bottomMargin = dp(4) }
    }
    private fun textButton(value: String) = TextView(this).apply {
        text = value; textSize = 25f; setTextColor(accent); gravity = Gravity.CENTER
        setPadding(dp(8), dp(2), dp(12), dp(2))
    }
    private fun navItem(icon: String, name: String, click: () -> Unit) = col().apply {
        gravity = Gravity.CENTER; setPadding(dp(3), dp(12), dp(3), dp(4))
        addView(txt(icon, 21f, accent, true)); addView(txt(name, 10f, muted))
        setOnClickListener { click() }
    }
    private fun col() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    private fun txt(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER_VERTICAL
    }
    private fun cardBg(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke)
    }
    private fun weight() = LinearLayout.LayoutParams(0, -2, 1f)
    private fun match() = LinearLayout.LayoutParams(-1, -2)
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (!getPreferences(0).getBoolean("truck_profile_configured", false)) {
            showTruckProfile(firstSetup = true)
            return
        }
        val back = currentBackAction
        if (back != null) {
            back.invoke()
        } else {
            super.onBackPressed()
        }
    }

    private fun showHome() {
        currentBackAction = null
        routePreviewPanel?.let { (it.parent as? ViewGroup)?.removeView(it) }
        routePreviewPanel = null
        routePreviewHeader?.let { (it.parent as? ViewGroup)?.removeView(it) }
        routePreviewHeader = null
        navigationGuidancePanel?.let { (it.parent as? ViewGroup)?.removeView(it) }
        navigationGuidancePanel = null
        navigationSummaryPanel?.takeIf { it !== homeBottomDock }?.let {
            (it.parent as? ViewGroup)?.removeView(it)
        }
        navigationSummaryPanel = null
        root.removeAllViews()
        (mapView.parent as? ViewGroup)?.removeView(mapView)
        homeContent.addView(mapView, 0, FrameLayout.LayoutParams(-1, -1))
        root.addView(homeContent, FrameLayout.LayoutParams(-1, -1))
        // showHome() also runs after route preview/navigation screens. Reattach the
        // persistent home dock after those screens detach the navigation summary.
        homeBottomDock?.let { dock ->
            (dock.parent as? ViewGroup)?.removeView(dock)
            val params = homeBottomDockParams?.let { FrameLayout.LayoutParams(it) }
                ?: FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
                    setMargins(dp(7), 0, dp(7), dp(7))
                }
            dock.visibility = View.VISIBLE
            homeContent.addView(dock, params)
            dock.bringToFront()
        }
        mapThemeButton?.bringToFront()
        turnInfoPanel?.bringToFront()
        speedLimitBadge?.bringToFront()
        mapControlsPanel?.bringToFront()
    }

    private fun ensureLocationPermission() {
        val fineGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fineGranted || coarseGranted) {
            startLocationUpdates()
        } else {
            locationInfo?.text = "GPS  •  НУЖНО РАЗРЕШЕНИЕ"
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                locationPermissionRequest
            )
        }
    }

    private fun startLocationUpdates() {
        if (locationUpdatesStarted || !::locationManager.isInitialized) return
        val fineGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) return

        var started = false
        try {
            // Prefer satellite GPS. Network location is only a fallback until the
            // first real GPS fix arrives; PASSIVE updates are deliberately excluded.
            val gpsEnabled = fineGranted && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            val providers = if (gpsEnabled) {
                listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                    .filter { it in locationManager.getProviders(true) }
            } else {
                listOf(LocationManager.NETWORK_PROVIDER)
                    .filter { it in locationManager.getProviders(true) }
            }

            if (providers.isEmpty()) {
                locationInfo?.text = "GPS  •  ВКЛЮЧИ ГЕОЛОКАЦИЮ"
                return
            }

            val knownFixes = providers.mapNotNull { provider ->
                try { locationManager.getLastKnownLocation(provider) } catch (_: SecurityException) { null }
            }.filter { it.time > System.currentTimeMillis() - 20_000L }
            val lastFix = knownFixes.firstOrNull { it.provider == LocationManager.GPS_PROVIDER }
                ?: knownFixes.maxByOrNull { it.time }
            lastFix?.let { showMyLocation(it) }

            providers.forEach { provider ->
                try {
                    locationManager.requestLocationUpdates(provider, 1000L, 0f, gpsListener, mainLooper)
                    started = true
                } catch (_: SecurityException) {
                    // Continue with the remaining permitted fallback provider.
                } catch (_: IllegalArgumentException) {
                    // Provider is unavailable on this device.
                }
            }

            locationUpdatesStarted = started
            locationInfo?.text = when {
                started && fineGranted -> "GPS  •  ПОИСК СПУТНИКА"
                started -> "GPS  •  ПРИБЛИЗИТЕЛЬНО"
                else -> "GPS  •  НЕТ ДОСТУПНОГО СИГНАЛА"
            }
        } catch (_: SecurityException) {
            locationInfo?.text = "GPS  •  НЕТ ДОСТУПА"
        }
    }

    private fun stopLocationUpdates() {
        if (!locationUpdatesStarted) return
        try {
            locationManager.removeUpdates(gpsListener)
        } catch (_: SecurityException) {
        }
        locationUpdatesStarted = false
    }

    private fun showMyLocation(rawLocation: Location) {
        val map = truckMap ?: return

        // A network fix may initialize the map, but it must never overwrite a
        // satellite fix. Ignore passive and stale samples entirely.
        val nowWallClock = System.currentTimeMillis()
        if (rawLocation.time <= 0L || nowWallClock - rawLocation.time > 20_000L) return
        val isSatelliteFix = rawLocation.provider == LocationManager.GPS_PROVIDER
        if (!isSatelliteFix && rawLocation.provider != LocationManager.NETWORK_PROVIDER) return
        if (!isSatelliteFix && smoothedLocation?.provider == LocationManager.GPS_PROVIDER) return

        val accuracy = if (rawLocation.hasAccuracy()) rawLocation.accuracy else 100f
        if (isSatelliteFix && accuracy > 65f) return

        // Reject physically implausible jumps using elapsed fix time and both
        // samples' reported accuracy, rather than a fixed distance threshold.
        val previous = smoothedLocation?.takeIf {
            !(isSatelliteFix && it.provider != LocationManager.GPS_PROVIDER)
        }
        if (previous != null) {
            val elapsedMs = rawLocation.time - previous.time
            if (elapsedMs <= 0L) return
            val distance = previous.distanceTo(rawLocation)
            val elapsedSeconds = elapsedMs / 1000f
            val previousAccuracy = if (previous.hasAccuracy()) previous.accuracy else 35f
            val allowedMeters = (elapsedSeconds * 55f + accuracy + previousAccuracy + 25f)
                .coerceAtLeast(90f)
            if (distance > allowedMeters) return
        }

        // Keep the position filter responsive while reducing low-quality GPS jitter.
        val filtered = Location(rawLocation)
        if (previous != null) {
            val alpha = when {
                accuracy <= 8f -> 0.86f
                accuracy <= 20f -> 0.76f
                accuracy <= 35f -> 0.66f
                else -> 0.52f
            }
            filtered.latitude = previous.latitude + (rawLocation.latitude - previous.latitude) * alpha
            filtered.longitude = previous.longitude + (rawLocation.longitude - previous.longitude) * alpha
        }

        var targetHeading = lastHeading
        val bearingQualityGood = !filtered.hasBearingAccuracy() ||
            filtered.bearingAccuracyDegrees <= 30f
        if (filtered.hasBearing() && filtered.hasSpeed() &&
            filtered.speed >= 2.5f && accuracy <= 35f && bearingQualityGood) {
            targetHeading = filtered.bearing
        } else if (previous != null && previous.distanceTo(filtered) >= 5f) {
            targetHeading = previous.bearingTo(filtered)
        }
        targetHeading = (targetHeading + 360f) % 360f

        smoothedLocation = filtered
        latestNavigationFix = Location(filtered)
        lastKnownLocation = filtered
        if (navigationActive) {
            updateNavigationProgress(filtered)
            if (!navigationCameraFocusedForStart) focusNavigationCamera()
        }
        lastGpsReceivedElapsedMs = SystemClock.elapsedRealtime()
        refreshSpeedLimitForLocation(filtered)
        locationArrowView?.visibility = View.VISIBLE
        locationArrowView?.rotation = 0f

        val target = LatLng(filtered.latitude, filtered.longitude)
        gpsMarker?.let { map.removeMarker(it) }
        gpsMarker = null
        updateLocationArrowPosition(map, filtered)
        if (lastCameraUpdateMs == 0L || map.cameraPosition.target == null) {
            navigationDisplayLatitude = target.latitude
            navigationDisplayLongitude = target.longitude
            navigationDisplayBearing = targetHeading
            map.moveCamera(
                org.maplibre.android.camera.CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(target)
                        .zoom(17.0)
                        .bearing(targetHeading.toDouble())
                        .tilt(45.0)
                        .build()
                )
            )
            lastNavigationFrameMs = SystemClock.elapsedRealtime()
        }

        lastHeading = targetHeading
        lastCameraUpdateMs = SystemClock.elapsedRealtime()
        startNavigationFrameLoop()

        val accuracyLabel = if (filtered.hasAccuracy()) "±${filtered.accuracy.toInt()} м" else "GPS"
        val coordinates = String.format(Locale.US, "%.5f, %.5f", filtered.latitude, filtered.longitude)
        locationInfo?.text = "GPS  •  $accuracyLabel\\n$coordinates"
        locationInfo?.contentDescription =
            "Ваше местоположение: $coordinates. Точность: $accuracyLabel"
    }

    // Read maxspeed tags from OpenStreetMap near the current GPS position.
    // Unknown data remains a dash; never infer a limit from road type or vehicle speed.
    private fun refreshSpeedLimitForLocation(location: Location) {
        val now = SystemClock.elapsedRealtime()
        val previous = Location("").apply { latitude = lastSpeedLimitLatitude; longitude = lastSpeedLimitLongitude }
        if (speedLimitQueryRunning || now - lastSpeedLimitQueryMs < 15_000L) return
        if (lastSpeedLimitQueryMs > 0L && previous.distanceTo(location) < 60f) return
        lastSpeedLimitQueryMs = now
        lastSpeedLimitLatitude = location.latitude
        lastSpeedLimitLongitude = location.longitude
        speedLimitQueryRunning = true
        Thread {
            var connection: HttpURLConnection? = null
            try {
                val query = "[out:json][timeout:22];way(around:120,${location.latitude},${location.longitude})[highway][maxspeed];out tags geom;"
                val encoded = URLEncoder.encode(query, "UTF-8")
                val endpoints = listOf(
                    "https://overpass-api.de/api/interpreter?data=$encoded",
                    "https://overpass.kumi.systems/api/interpreter?data=$encoded",
                    "https://overpass.private.coffee/api/interpreter?data=$encoded"
                )
                var json: JSONObject? = null
                var lastError: Exception? = null
                for (endpoint in endpoints) {
                    try {
                        connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 10_000
                            readTimeout = 20_000
                            setRequestProperty("User-Agent", "TRUCK-NAVI-PL/1.1 (Android)")
                        }
                        val status = connection.responseCode
                        if (status !in 200..299) throw IllegalStateException("HTTP $status")
                        json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                        break
                    } catch (endpointError: Exception) {
                        lastError = endpointError
                        connection?.disconnect()
                        connection = null
                    }
                }
                val response = json ?: throw (lastError ?: IllegalStateException("Overpass unavailable"))
                val elements = response.optJSONArray("elements") ?: JSONArray()
                var nearestLimit: Int? = null
                var nearestDistance = Float.MAX_VALUE
                for (i in 0 until elements.length()) {
                    val element = elements.optJSONObject(i) ?: continue
                    val tags = element.optJSONObject("tags") ?: continue
                    val geometry = element.optJSONArray("geometry") ?: continue
                    var wayDistance = Float.MAX_VALUE
                    for (j in 0 until geometry.length()) {
                        val node = geometry.optJSONObject(j) ?: continue
                        val lat = node.optDouble("lat", Double.NaN)
                        val lon = node.optDouble("lon", Double.NaN)
                        if (!lat.isFinite() || !lon.isFinite()) continue
                        val distance = FloatArray(1)
                        Location.distanceBetween(location.latitude, location.longitude, lat, lon, distance)
                        if (distance[0] < wayDistance) wayDistance = distance[0]
                    }
                    if (wayDistance >= nearestDistance) continue
                    val raw = tags.optString("maxspeed").ifBlank {
                        tags.optString("maxspeed:forward").ifBlank { tags.optString("maxspeed:backward") }
                    }.trim().lowercase(Locale.ROOT)
                    val number = Regex("\\d+(?:[.,]\\d+)?").find(raw)?.value?.replace(",", ".")?.toDoubleOrNull() ?: continue
                    val kmh = if (raw.contains("mph")) (number * 1.60934).toInt() else number.toInt()
                    if (kmh in 5..140) {
                        nearestDistance = wayDistance
                        nearestLimit = kmh
                    }
                }
                val selected = nearestLimit.takeIf { nearestDistance <= 55f }
                runOnUiThread {
                    currentSpeedLimitKmh = selected
                    speedLimitBadge?.findViewWithTag<TextView>("speed_limit_value")?.text = selected?.toString() ?: "—"
                    speedLimitBadge?.contentDescription = selected?.let { "Ограничение скорости $it км/ч по данным OpenStreetMap" }
                        ?: "Ограничение скорости не указано в OpenStreetMap"
                }
            } catch (e: Exception) {
                Log.w("TRUCK_NAVI_SPEED", "Не удалось получить ограничение скорости", e)
                runOnUiThread { speedLimitBadge?.contentDescription = "Не удалось определить ограничение скорости" }
            } finally {
                connection?.disconnect()
                speedLimitQueryRunning = false
            }
        }.start()
    }

    private fun updateLocationArrowPosition(map: org.maplibre.android.maps.MapLibreMap, fix: Location) {
        val arrow = locationArrowView ?: return
        if (arrow.parent !== homeContent) return
        if (citySelectionMode) {
            arrow.visibility = View.INVISIBLE
            return
        }
        val point = map.projection.toScreenLocation(LatLng(fix.latitude, fix.longitude))
        val width = mapView.width
        val height = mapView.height
        val half = dp(32)
        val visible = point.x >= -half && point.x <= width + half &&
            point.y >= -half && point.y <= height + half
        arrow.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        if (!visible) return
        val params = arrow.layoutParams as? FrameLayout.LayoutParams ?: return
        params.gravity = Gravity.TOP or Gravity.LEFT
        params.leftMargin = (point.x - half).toInt()
        params.topMargin = (point.y - half).toInt()
        arrow.layoutParams = params
        // The navigation camera remains north-up relative to the vehicle heading;
        // never rotate the arrow bitmap itself during map zoom/pan gestures.
        arrow.rotation = 0f
    }

    private fun startNavigationFrameLoop() {
        if (markerAnimator?.isStarted == true) return

        markerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 16L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            addUpdateListener {
                val map = truckMap ?: return@addUpdateListener
                val fix = latestNavigationFix ?: return@addUpdateListener
                val now = SystemClock.elapsedRealtime()
                val dt = ((now - lastNavigationFrameMs).coerceIn(1L, 50L)).toFloat() / 1000f
                lastNavigationFrameMs = now

                // Predict only a short distance between GPS fixes. This prevents
                // the camera from stopping for a visible beat between 1 Hz updates.
                val fixAge = ((now - lastGpsReceivedElapsedMs).coerceAtLeast(0L) / 1000f)
                    .coerceAtMost(0.9f)
                val speed = if (fix.hasSpeed()) fix.speed.coerceIn(0f, 45f) else 0f
                val bearing = if (fix.hasBearing() && speed >= 1.2f) fix.bearing else navigationDisplayBearing
                val travelMeters = speed * fixAge
                val bearingRadians = Math.toRadians(bearing.toDouble())
                val latitudeRadians = Math.toRadians(fix.latitude)
                val predictedLatitude = fix.latitude +
                    (travelMeters * kotlin.math.cos(bearingRadians) / 111_111.0)
                val longitudeScale = (111_111.0 * kotlin.math.cos(latitudeRadians))
                    .coerceAtLeast(1.0)
                val predictedLongitude = fix.longitude +
                    (travelMeters * kotlin.math.sin(bearingRadians) / longitudeScale)

                // Time-based exponential smoothing is independent of GPS callback rate.
                val positionAlpha = (1.0 - kotlin.math.exp(-dt / 0.22f)).toFloat()
                navigationDisplayLatitude +=
                    (predictedLatitude - navigationDisplayLatitude) * positionAlpha
                navigationDisplayLongitude +=
                    (predictedLongitude - navigationDisplayLongitude) * positionAlpha

                val headingDelta = ((bearing - navigationDisplayBearing + 540f) % 360f) - 180f
                val headingAlpha = (1.0 - kotlin.math.exp(-dt / 0.28f)).toFloat()
                navigationDisplayBearing =
                    (navigationDisplayBearing + headingDelta * headingAlpha + 360f) % 360f

                if (!navigationFollowEnabled) return@addUpdateListener

                val camera = map.cameraPosition
                map.moveCamera(
                    org.maplibre.android.camera.CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(navigationDisplayLatitude, navigationDisplayLongitude))
                            .zoom(camera.zoom)
                            .bearing(navigationDisplayBearing.toDouble())
                            .tilt(45.0)
                            .build()
                    )
                )
            }
            start()
        }
    }

    private fun createRotatedLocationArrow(bearing: Float): Bitmap {
        val source = createLocationArrow()
        val rotated = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(rotated).apply {
            rotate(bearing, source.width / 2f, source.height / 2f)
            drawBitmap(source, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        return rotated
    }

    private fun createLocationArrow(): Bitmap {
        val size = dp(64)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // Прозрачный фон без круговой подложки и теней, создававших чёрное пятно.
        val face = Path().apply {
            moveTo(size * 0.50f, size * 0.08f)
            lineTo(size * 0.86f, size * 0.88f)
            lineTo(size * 0.50f, size * 0.69f)
            lineTo(size * 0.14f, size * 0.88f)
            close()
        }
        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, size * 0.08f, size.toFloat(), size.toFloat(),
                intArrayOf(Color.rgb(250, 250, 248), Color.rgb(224, 226, 229), Color.rgb(170, 174, 180)),
                null, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(face, facePaint)
        val facet = Path().apply {
            moveTo(size * 0.50f, size * 0.08f)
            lineTo(size * 0.50f, size * 0.69f)
            lineTo(size * 0.14f, size * 0.88f)
            close()
        }
        canvas.drawPath(facet, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(70, 255, 255, 255)
        })
        canvas.drawPath(face, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = dp(2).toFloat()
            strokeJoin = Paint.Join.ROUND
        })
        return bitmap
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == locationPermissionRequest) {
            if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
                if (mapStyleReady) startLocationUpdates()
            } else {
                locationInfo?.text = "GPS  •  РАЗРЕШЕНИЕ ОТКЛОНЕНО"
                Toast.makeText(this, "Разреши доступ к местоположению, чтобы видеть себя на карте", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun dashboardMetricOptions(): List<Pair<String, String>> = listOf(
        "speed" to "Скорость",
        "limit" to "Ограничение",
        "distance" to "Осталось км",
        "duration" to "В пути",
        "arrival" to "Прибытие",
        "next_turn" to "Манёвр",
        "coordinates" to "Координаты"
    )

    private fun selectedDashboardMetrics(): MutableSet<String> {
        val defaults = "speed,distance,arrival,next_turn"
        val stored = getPreferences(0).getString("dashboard_metrics", defaults) ?: defaults
        return stored.split(",").filter { it.isNotBlank() }.toMutableSet()
    }

    private fun renderDashboardMetrics() {
        val container = dashboardMetricsContainer ?: return
        container.removeAllViews()
        val liveSpeed = lastKnownLocation?.takeIf { it.hasSpeed() }
            ?.let { (it.speed * 3.6f).toInt().toString() } ?: "--"
        val values = mapOf(
            "speed" to (liveSpeed to "км/ч"),
            "limit" to ("--" to "лимит"),
            "distance" to ("--" to "км осталось"),
            "duration" to ("--:--" to "в пути"),
            "arrival" to ("--:--" to "прибытие"),
            "next_turn" to ("—" to "манёвр"),
            "coordinates" to ("GPS" to "координаты")
        )
        val options = dashboardMetricOptions().toMap()
        selectedDashboardMetrics().forEach { key ->
            val item = values[key] ?: return@forEach
            val chip = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(9), dp(2), dp(9), dp(2))
                background = rounded(Color.rgb(36, 39, 45), 10)
            }
            chip.addView(label(item.first, 14f, white, true))
            chip.addView(label(item.second, 8f, mutedColor, true).apply {
                setPadding(0, dp(1), 0, 0)
            })
            chip.contentDescription = options[key] ?: item.second
            if (key == "coordinates") {
                chip.isClickable = true
                chip.setOnClickListener {
                    val location = lastKnownLocation
                    if (location == null) {
                        Toast.makeText(this, "Координаты пока недоступны", Toast.LENGTH_SHORT).show()
                    } else {
                        val coordinates = String.format(Locale.US, "%.5f, %.5f", location.latitude, location.longitude)
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Координаты Truckers Polska", coordinates))
                        Toast.makeText(this, "Координаты скопированы", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            container.addView(chip, LinearLayout.LayoutParams(-2, dp(39)).apply {
                rightMargin = dp(5)
            })
        }
        if (container.childCount == 0) {
            container.addView(label("Нажмите ＋, чтобы добавить показатели", 10f, mutedColor))
        }
    }

    private fun showDashboardSettings() {
        val options = dashboardMetricOptions()
        val selected = selectedDashboardMetrics()
        val labels = options.map { it.second }.toTypedArray()
        val checked = options.map { selected.contains(it.first) }.toBooleanArray()
        AlertDialog.Builder(this)
            .setTitle("Нижняя панель")
            .setMessage("Выберите показатели, которые хотите видеть на карте.")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                if (isChecked) selected.add(options[which].first)
                else selected.remove(options[which].first)
            }
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить") { _, _ ->
                getPreferences(0).edit()
                    .putString("dashboard_metrics", selected.joinToString(","))
                    .apply()
                renderDashboardMetrics()
            }
            .show()
    }

    private fun showMainMenu() {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val tablet = resources.configuration.smallestScreenWidthDp >= 600
        val horizontal = if (tablet) 34 else 22
        val menuRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(13, 14, 17))
            setPadding(dp(horizontal), dp(28), dp(horizontal), dp(18))
            fitsSystemWindows = true
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        heading.addView(TextView(this).apply {
            text = "TRUCKERS POLSKA"
            textSize = 10f
            letterSpacing = 0.22f
            setTextColor(Color.rgb(150, 153, 159))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        heading.addView(TextView(this).apply {
            text = "Меню водителя"
            textSize = 29f
            letterSpacing = -0.025f
            setTextColor(Color.rgb(248, 248, 246))
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, dp(5), 0, 0)
        })
        header.addView(heading)
        header.addView(TextView(this).apply {
            text = "×"
            textSize = 27f
            setTextColor(Color.rgb(225, 226, 228))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.rgb(31, 33, 38))
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.rgb(61, 64, 70))
            }
            isClickable = true
            isFocusable = true
            contentDescription = "Закрыть меню"
            setOnClickListener { dialog.dismiss() }
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        menuRoot.addView(header)

        menuRoot.addView(TextView(this).apply {
            text = "НАВИГАЦИЯ И ИНСТРУМЕНТЫ"
            textSize = 10f
            letterSpacing = 0.15f
            setTextColor(Color.rgb(133, 136, 143))
            setPadding(0, dp(25), 0, dp(13))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val routeCard = menuTile("route", "Маршрут", "Поиск адреса, координат и построение пути") {
            dialog.dismiss()
            showRouteMenu()
        }
        routeCard.background = GradientDrawable().apply {
            setColor(Color.rgb(35, 37, 42))
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.rgb(91, 94, 101))
        }
        content.addView(routeCard, LinearLayout.LayoutParams(-1, dp(84)).apply { bottomMargin = dp(11) })

        val entries = listOf(
            Triple("dashboard", "Настройка окна навигации", "Вид карты, панели и показатели"),
            Triple("truck", "Профиль грузовика", "Масса, габариты, тип груза и ADR"),
            Triple("database", "База предприятий", "Адреса, въезды и заметки водителей"),
            Triple("star", "Избранное", "Сохранённые места и маршруты"),
            Triple("settings", "Настройки приложения", "Язык и звуковые уведомления"),
            Triple("info", "О приложении", "Информация о Truckers Polska")
        )
        entries.forEach { entry ->
            val tile = menuTile(entry.first, entry.second, entry.third) {
                dialog.dismiss()
                when (entry.second) {
                    "Настройка окна навигации" -> showDashboardSettings()
                    "Профиль грузовика" -> showTruckProfile()
                    "База предприятий" -> showDirectory(fromMainMenu = true)
                    "Избранное" -> showComingSoon("Избранное")
                    "Настройки приложения" -> showSettingsDialog()
                    else -> showComingSoon("О приложении")
                }
            }
            content.addView(tile, LinearLayout.LayoutParams(-1, dp(76)).apply { bottomMargin = dp(9) })
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(content)
        }
        menuRoot.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        menuRoot.addView(primary("Вернуться к карте") { dialog.dismiss() },
            LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(12) })
        menuRoot.addView(View(this).apply { setBackgroundColor(Color.rgb(48, 50, 56)) },
            LinearLayout.LayoutParams(-1, dp(1)).apply {
                topMargin = dp(13)
                bottomMargin = dp(10)
            })
        menuRoot.addView(TextView(this).apply {
            text = "TRUCKERS POLSKA  •  RAZEM NA TRASIE"
            textSize = 9f
            letterSpacing = 0.14f
            setTextColor(Color.rgb(116, 119, 125))
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(28)))
        menuRoot.addView(secondary("Выйти из приложения") { dialog.dismiss(); confirmExitApplication() },
            LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(7) })

        dialog.setContentView(menuRoot)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT
            )
            statusBarColor = Color.rgb(13, 14, 17)
            navigationBarColor = Color.rgb(13, 14, 17)
            decorView.systemUiVisibility = 0
        }
    }

    private fun confirmExitApplication() {
        AlertDialog.Builder(this)
            .setTitle("Выйти из Truckers Polska?")
            .setMessage("Приложение будет закрыто.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Выйти") { _, _ -> finishAffinity() }
            .show()
    }

    private fun showSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle("Настройки")
            .setItems(arrayOf("Звуковые уведомления", "Язык приложения")) { _, which ->
                showComingSoon(if (which == 0) "Звуковые уведомления" else "Язык приложения")
            }
            .setNegativeButton("Назад") { _, _ -> showMainMenu() }
            .setOnCancelListener { showMainMenu() }
            .show()
    }

    private fun menuTile(
        iconName: String,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = GradientDrawable().apply {
                setColor(Color.rgb(25, 27, 31))
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.rgb(49, 52, 58))
            }
            isClickable = true
            isFocusable = true
            contentDescription = "$title. $subtitle"
            setOnClickListener { onClick() }
        }
        val iconFrame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(37, 39, 44))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(60, 63, 69))
            }
            addView(menuLineIcon(iconName), FrameLayout.LayoutParams(dp(31), dp(31), Gravity.CENTER))
        }
        tile.addView(iconFrame, LinearLayout.LayoutParams(dp(52), dp(52)))

        val textBlock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(7), 0)
        }
        textBlock.addView(TextView(this).apply {
            text = title
            textSize = 15f
            letterSpacing = -0.01f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.rgb(246, 246, 244))
            maxLines = 1
        })
        textBlock.addView(TextView(this).apply {
            text = subtitle
            textSize = 11f
            letterSpacing = 0.01f
            setTextColor(Color.rgb(151, 154, 160))
            maxLines = 2
            setPadding(0, dp(4), 0, 0)
        })
        tile.addView(textBlock, LinearLayout.LayoutParams(0, -1, 1f))
        tile.addView(TextView(this).apply {
            text = "›"
            textSize = 24f
            setTextColor(Color.rgb(177, 180, 185))
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(20), dp(46)))
        return tile
    }

    private fun menuLineIcon(kind: String): View {
        return object : View(this) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(239, 240, 241)
                style = Paint.Style.STROKE
                strokeWidth = dp(2).toFloat()
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            private val path = Path()
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val sx = width / 48f
                val sy = height / 48f
                canvas.save()
                canvas.scale(sx, sy)
                fun line(x1: Float, y1: Float, x2: Float, y2: Float) = canvas.drawLine(x1, y1, x2, y2, p)
                fun circle(x: Float, y: Float, r: Float) = canvas.drawCircle(x, y, r, p)
                fun rect(l: Float, t: Float, r: Float, b: Float, radius: Float) =
                    canvas.drawRoundRect(l, t, r, b, radius, radius, p)
                when (kind) {
                    "route" -> {
                        circle(12f, 35f, 4f); circle(36f, 13f, 4f)
                        path.reset(); path.moveTo(15f, 32f); path.cubicTo(19f, 23f, 27f, 27f, 33f, 16f)
                        canvas.drawPath(path, p)
                        line(24f, 23f, 31f, 23f); line(28f, 20f, 31f, 23f); line(28f, 26f, 31f, 23f)
                    }
                    "dashboard" -> {
                        line(9f, 13f, 39f, 13f); line(9f, 24f, 39f, 24f); line(9f, 35f, 39f, 35f)
                        circle(19f, 13f, 3f); circle(31f, 24f, 3f); circle(16f, 35f, 3f)
                    }
                    "truck" -> {
                        rect(5f, 15f, 29f, 33f, 3f)
                        path.reset(); path.moveTo(29f, 21f); path.lineTo(36f, 21f); path.lineTo(43f, 28f); path.lineTo(43f, 33f); path.lineTo(29f, 33f)
                        canvas.drawPath(path, p)
                        circle(14f, 35f, 3.5f); circle(36f, 35f, 3.5f)
                        line(34f, 23f, 34f, 28f); line(34f, 28f, 41f, 28f)
                    }
                    "database" -> {
                        path.reset(); path.moveTo(7f, 19f); path.lineTo(24f, 8f); path.lineTo(41f, 19f); path.lineTo(7f, 19f)
                        canvas.drawPath(path, p)
                        line(10f, 20f, 10f, 38f); line(38f, 20f, 38f, 38f); line(7f, 39f, 41f, 39f)
                        line(17f, 22f, 17f, 35f); line(24f, 22f, 24f, 35f); line(31f, 22f, 31f, 35f)
                    }
                    "star" -> {
                        path.reset()
                        for (i in 0 until 10) {
                            val angle = Math.PI * i / 5.0 - Math.PI / 2.0
                            val radius = if (i % 2 == 0) 17.0 else 7.5
                            val x = (24.0 + kotlin.math.cos(angle) * radius).toFloat()
                            val y = (24.0 + kotlin.math.sin(angle) * radius).toFloat()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close(); canvas.drawPath(path, p)
                    }
                    "settings" -> {
                        circle(24f, 24f, 7f); circle(24f, 24f, 16f)
                        for (i in 0 until 8) {
                            val angle = Math.PI * i / 4.0
                            val x1 = (24.0 + kotlin.math.cos(angle) * 17.5).toFloat()
                            val y1 = (24.0 + kotlin.math.sin(angle) * 17.5).toFloat()
                            val x2 = (24.0 + kotlin.math.cos(angle) * 21.0).toFloat()
                            val y2 = (24.0 + kotlin.math.sin(angle) * 21.0).toFloat()
                            line(x1, y1, x2, y2)
                        }
                    }
                    else -> {
                        circle(24f, 24f, 17f); line(24f, 21f, 24f, 33f); circle(24f, 15f, 1f)
                    }
                }
                canvas.restore()
            }
        }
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
            minimumHeight = dp(if (resources.configuration.smallestScreenWidthDp >= 600) 48 else 58)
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
            setStroke(dp(1), Color.rgb(75, 78, 84))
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
        // Re-check after the MapView resumes. The style callback also starts GPS
        // on a cold launch, while this path reliably restores updates after returning.
        mapView.post {
            if (mapStyleReady) ensureLocationPermission()
        }
    }

    override fun onPause() {
        stopLocationUpdates()
        mapView.onPause()
        super.onPause()
    }

    override fun onStop() {
        mapView.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        turnWarningTts?.stop()
        turnWarningTts?.shutdown()
        turnWarningTts = null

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
