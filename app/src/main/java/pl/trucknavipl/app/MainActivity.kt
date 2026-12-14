package pl.trucknavipl.app

import android.Manifest
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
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

import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style

class MainActivity : Activity() {

    private val backgroundColor = Color.rgb(7, 16, 28)
    private val panelColor = Color.rgb(13, 29, 46)
    private val accentColor = Color.rgb(45, 190, 255)
    private val mutedColor = Color.rgb(164, 190, 211)

    private lateinit var mapView: MapView
    private lateinit var locationManager: LocationManager
    private var truckMap: org.maplibre.android.maps.MapLibreMap? = null
    private var locationArrowView: ImageView? = null
    private var lastKnownLocation: Location? = null
    private var locationInfo: TextView? = null
    private var locationUpdatesStarted = false
    private var mapStyleReady = false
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
    private val locationPermissionRequest = 4102

    private val gpsListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            showMyLocation(location)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        val root = FrameLayout(this).apply {
            setBackgroundColor(backgroundColor)
        }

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
        root.addView(
            mapView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        root.addView(
            locationArrowView,
            FrameLayout.LayoutParams(dp(64), dp(64), Gravity.CENTER)
        )

        // Responsive layout: tablets use compact horizontal navigation bars.
        val tabletLayout = resources.configuration.smallestScreenWidthDp >= 600

        val topPanel = LinearLayout(this).apply {
            orientation = if (tabletLayout) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(if (tabletLayout) 12 else 14), dp(if (tabletLayout) 8 else 12),
                dp(if (tabletLayout) 12 else 14), dp(if (tabletLayout) 8 else 10))
            background = rounded(panelColor, 18)
            elevation = dp(8).toFloat()
        }

        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandRow.addView(label("TRUCK NAVI", if (tabletLayout) 15f else 18f, Color.WHITE, true),
            if (tabletLayout) LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) else weightParams())
        brandRow.addView(label("PL  •  GPS", 10f, accentColor, true))

        val guidanceRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val lanes = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(20, 48, 70), 12)
            setPadding(dp(6), dp(if (tabletLayout) 3 else 7), dp(6), dp(if (tabletLayout) 3 else 7))
        }
        lanes.addView(lane("↖", "A2"))
        lanes.addView(lane("↑", "прямо"))
        lanes.addView(lane("↗", "съезд"))
        guidanceRow.addView(lanes, LinearLayout.LayoutParams(0, dp(if (tabletLayout) 50 else 64), 1f))

        val speedCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(20, 48, 70), 12)
            setPadding(dp(10), dp(3), dp(10), dp(3))
        }
        val currentSpeed = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        currentSpeed.addView(label("--", if (tabletLayout) 22f else 27f, Color.WHITE, true))
        currentSpeed.addView(label("км/ч", 9f, mutedColor))
        val speedLimit = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, 0, 0)
        }
        speedLimit.addView(label("80", if (tabletLayout) 19f else 22f, accentColor, true))
        speedLimit.addView(label("лимит", 9f, mutedColor))
        speedCard.addView(currentSpeed)
        speedCard.addView(speedLimit)
        val speedParams = LinearLayout.LayoutParams(dp(if (tabletLayout) 126 else 142), dp(if (tabletLayout) 50 else 64))
        speedParams.setMargins(dp(8), 0, 0, 0)
        guidanceRow.addView(speedCard, speedParams)

        if (tabletLayout) {
            topPanel.addView(brandRow, LinearLayout.LayoutParams(dp(145), LinearLayout.LayoutParams.WRAP_CONTENT))
            topPanel.addView(guidanceRow, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        } else {
            topPanel.addView(brandRow)
            topPanel.addView(View(this), LinearLayout.LayoutParams(1, dp(9)))
            topPanel.addView(guidanceRow)
        }

        root.addView(
            topPanel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply { setMargins(dp(if (tabletLayout) 8 else 12), dp(if (tabletLayout) 8 else 12),
                dp(if (tabletLayout) 8 else 12), 0) }
        )

        // Phone: stacked route card. Tablet: route data and shortcuts share one row.
        val bottomPanel = LinearLayout(this).apply {
            orientation = if (tabletLayout) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(panelColor, 20)
            setPadding(dp(if (tabletLayout) 12 else 14), dp(if (tabletLayout) 7 else 13),
                dp(if (tabletLayout) 12 else 14), dp(if (tabletLayout) 7 else 12))
            elevation = dp(10).toFloat()
        }

        val routeInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val destinationRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        destinationRow.addView(label("МАРШРУТ", 10f, accentColor, true), weightParams())
        destinationRow.addView(label("Ожидание маршрута", 11f, mutedColor))
        routeInfo.addView(destinationRow)

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(if (tabletLayout) 7 else 12), 0, dp(if (tabletLayout) 7 else 12))
        }
        metrics.addView(metric("-- км", "до пункта"), weightParams())
        metrics.addView(metric("--:--", "в пути"), weightParams())
        metrics.addView(metric("--:--", "прибытие"), weightParams())
        routeInfo.addView(metrics)

        if (tabletLayout) {
            bottomPanel.addView(routeInfo, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f))
        } else {
            bottomPanel.addView(routeInfo)
        }

        val separator = View(this).apply { setBackgroundColor(Color.rgb(39, 63, 83)) }
        bottomPanel.addView(separator, if (tabletLayout)
            LinearLayout.LayoutParams(dp(1), dp(54)).apply { setMargins(dp(10), 0, dp(10), 0) }
        else LinearLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(1)))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(if (tabletLayout) 0 else 0, if (tabletLayout) 0 else dp(10), 0, 0)
        }
        actions.addView(action("⌕", "Маршрут") { showRouteDialog() }, weightParams())
        actions.addView(action("P", "Паркинг") { showComingSoon("Поиск парковок") }, weightParams())
        actions.addView(action("⛽", "Топливо") { showComingSoon("Поиск заправок") }, weightParams())
        actions.addView(action("☰", "Меню") { showMainMenu() }, weightParams())
        bottomPanel.addView(actions, if (tabletLayout)
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        else LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        root.addView(
            bottomPanel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply { setMargins(dp(if (tabletLayout) 8 else 12), 0, dp(if (tabletLayout) 8 else 12),
                dp(if (tabletLayout) 8 else 12)) }
        )

        // Индикатор состояния GPS и координат текущего местоположения.
        locationInfo = TextView(this).apply {
            text = "GPS  •  ПОИСК СИГНАЛА"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(Color.rgb(10, 29, 46), 12)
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
        root.addView(locationInfo, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        ).apply { setMargins(0, dp(if (tabletLayout) 76 else 140), dp(14), 0) })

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
                    val location = lastKnownLocation
                    navigationFollowEnabled = location != null
                    if (location != null) {
                        navigationDisplayLatitude = location.latitude
                        navigationDisplayLongitude = location.longitude
                        navigationDisplayBearing = lastHeading
                    }
                    map.animateCamera(
                        org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                            location?.let { LatLng(it.latitude, it.longitude) } ?: (map.cameraPosition.target ?: LatLng(51.9194, 19.1451)),
                            if (location != null) 16.5 else 6.0
                        ),
                        650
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
            truckMap = map
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == org.maplibre.android.maps.MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                    navigationFollowEnabled = false
                    // The centered puck represents the live position only while following.
                    locationArrowView?.visibility = View.INVISIBLE
                }
            }
            map.setStyle("https://tiles.openfreemap.org/styles/liberty", object : Style.OnStyleLoaded {
                override fun onStyleLoaded(style: Style) {
                    mapStyleReady = true
                    ensureLocationPermission()
                }
            })
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(51.9194, 19.1451))
                .zoom(5.5)
                .build()
        }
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
            // Use every available provider. Some devices report GPS as enabled but do not
            // deliver fixes immediately; the network provider can supply the first position.
            // Try all location sources supported by Android, including PASSIVE.
            // This prevents a blank map when one device has no active network provider.
            val providers = locationManager.getProviders(true)
                .filter {
                    it == LocationManager.GPS_PROVIDER ||
                    it == LocationManager.NETWORK_PROVIDER ||
                    it == LocationManager.PASSIVE_PROVIDER
                }
                .distinct()

            if (providers.isEmpty()) {
                locationInfo?.text = "GPS  •  ВКЛЮЧИ ГЕОЛОКАЦИЮ"
                return
            }

            val lastFix = providers.mapNotNull { provider ->
                try { locationManager.getLastKnownLocation(provider) } catch (_: SecurityException) { null }
            }.maxByOrNull { it.time }
            lastFix?.let { showMyLocation(it) }

            providers.forEach { provider ->
                try {
                    if (provider == LocationManager.GPS_PROVIDER && !fineGranted) return@forEach
                    locationManager.requestLocationUpdates(provider, 1000L, 0f, gpsListener, mainLooper)
                    started = true
                } catch (_: SecurityException) {
                    // Continue with the other provider if this one is not permitted.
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

        // Filter GPS noise lightly. The render loop below, not the GPS callback,
        // is responsible for moving the camera on every display frame.
        val previous = smoothedLocation
        val filtered = Location(rawLocation)
        if (previous != null) {
            val distance = previous.distanceTo(rawLocation)
            val elapsedMs = (rawLocation.time - previous.time).coerceAtLeast(0L)
            val jump = distance > 250f && elapsedMs < 10_000L
            if (!jump) {
                val accuracy = if (rawLocation.hasAccuracy()) rawLocation.accuracy else 25f
                val alpha = when {
                    accuracy <= 8f -> 0.78f
                    accuracy <= 20f -> 0.68f
                    else -> 0.56f
                }
                filtered.latitude = previous.latitude + (rawLocation.latitude - previous.latitude) * alpha
                filtered.longitude = previous.longitude + (rawLocation.longitude - previous.longitude) * alpha
            }
        }

        var targetHeading = lastHeading
        if (filtered.hasBearing() && filtered.hasSpeed() && filtered.speed >= 1.2f) {
            targetHeading = filtered.bearing
        } else if (previous != null && previous.distanceTo(filtered) >= 2.5f) {
            targetHeading = previous.bearingTo(filtered)
        }
        targetHeading = (targetHeading + 360f) % 360f

        smoothedLocation = filtered
        latestNavigationFix = Location(filtered)
        lastKnownLocation = filtered
        lastGpsReceivedElapsedMs = SystemClock.elapsedRealtime()
        locationArrowView?.visibility = if (navigationFollowEnabled) View.VISIBLE else View.INVISIBLE
        locationArrowView?.rotation = 0f

        val target = LatLng(filtered.latitude, filtered.longitude)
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

        val accuracy = if (filtered.hasAccuracy()) "±${filtered.accuracy.toInt()} м" else "GPS"
        val coordinates = String.format(Locale.US, "%.5f, %.5f", filtered.latitude, filtered.longitude)
        locationInfo?.text = "GPS  •  $accuracy\\n$coordinates"
        locationInfo?.contentDescription =
            "Ваше местоположение: $coordinates. Точность: $accuracy"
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
                intArrayOf(Color.rgb(178, 246, 255), Color.rgb(0, 158, 255), Color.rgb(0, 91, 210)),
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
            color = Color.argb(105, 225, 250, 255)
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

    private fun showMainMenu() {
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        val menuRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 14, 25), Color.rgb(10, 29, 46), Color.rgb(5, 14, 25))
            )
            setPadding(dp(20), dp(28), dp(20), dp(18))
            fitsSystemWindows = true
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        heading.addView(label("TRUCK NAVI  •  PL", 11f, accentColor, true).apply {
            gravity = Gravity.START
            letterSpacing = 0.18f
        })
        heading.addView(TextView(this).apply {
            text = "Главное меню"
            textSize = 29f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.START
            setPadding(0, dp(5), 0, 0)
        })
        header.addView(heading)
        val closeButton = TextView(this).apply {
            text = "×"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(20, 45, 65), 15)
            isClickable = true
            isFocusable = true
            contentDescription = "Вернуться на карту"
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(closeButton, LinearLayout.LayoutParams(dp(48), dp(48)))
        menuRoot.addView(header)

        menuRoot.addView(TextView(this).apply {
            text = "Управление навигацией и функциями водителя"
            textSize = 13f
            setTextColor(mutedColor)
            setPadding(0, dp(8), 0, dp(20))
        })

        val divider = View(this).apply { setBackgroundColor(Color.rgb(35, 69, 92)) }
        menuRoot.addView(divider, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
        ))

        val items = listOf(
            Triple("⌖", "Маршрут", "Создать маршрут и выбрать пункт назначения"),
            Triple("☷", "Настройка окна навигации", "Настроить вид карты и информационные блоки"),
            Triple("🚛", "Профиль грузовика", "Параметры и ограничения вашего грузовика"),
            Triple("▣", "Камера", "Камеры и дорожные предупреждения"),
            Triple("⚙", "Настройки", "Звуковые уведомления и язык приложения")
        )

        val scrollContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(17), 0, dp(12))
        }
        items.forEach { item ->
            val tile = menuTile(item.first, item.second, item.third) {
                dialog.dismiss()
                when (item.second) {
                    "Маршрут" -> showRouteDialog()
                    "Настройки" -> showSettingsDialog()
                    else -> showComingSoon(item.second)
                }
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(91)
            )
            params.setMargins(0, 0, 0, dp(11))
            scrollContent.addView(tile, params)
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(scrollContent)
        }
        menuRoot.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val mapButton = TextView(this).apply {
            text = "⌖     ВЕРНУТЬСЯ НА ГЛАВНЫЙ ЭКРАН"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.06f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(0, 137, 199), Color.rgb(31, 184, 232))
            ).apply { cornerRadius = dp(16).toFloat() }
            isClickable = true
            isFocusable = true
            setOnClickListener { dialog.dismiss() }
        }
        menuRoot.addView(mapButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(56)
        ))

        val exitButton = TextView(this).apply {
            text = "ВЫХОД ИЗ ПРИЛОЖЕНИЯ"
            textSize = 12f
            setTextColor(mutedColor)
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener {
                dialog.dismiss()
                finishAffinity()
            }
        }
        menuRoot.addView(exitButton, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(43)
        ))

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
            statusBarColor = Color.rgb(5, 14, 25)
            navigationBarColor = Color.rgb(5, 14, 25)
            decorView.systemUiVisibility = 0
        }
    }

    private fun showSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle("Настройки")
            .setItems(arrayOf("Звуковые уведомления", "Язык приложения")) { _, which ->
                showComingSoon(if (which == 0) "Звуковые уведомления" else "Язык приложения")
            }
            .setNegativeButton("Назад", null)
            .show()
    }

    private fun menuTile(
        symbol: String,
        title: String,
        subtitle: String,
        onClick: () -> Unit
    ): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(10), dp(14), dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(22, 49, 72), Color.rgb(12, 29, 46))
            ).apply {
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(43, 82, 109))
            }
            elevation = dp(4).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = "$title. $subtitle"
            setOnClickListener { onClick() }
        }

        val iconBadge = TextView(this).apply {
            text = symbol
            textSize = if (symbol == "🚛") 23f else 25f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accentColor)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(17, 61, 88), Color.rgb(10, 39, 61))
            ).apply {
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(35, 91, 124))
            }
        }
        tile.addView(iconBadge, LinearLayout.LayoutParams(dp(51), dp(51)))

        val textBlock = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), 0, dp(7), 0)
        }
        textBlock.addView(TextView(this).apply {
            text = title
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            maxLines = 1
        })
        textBlock.addView(TextView(this).apply {
            text = subtitle
            textSize = 11f
            setTextColor(mutedColor)
            maxLines = 2
            setPadding(0, dp(4), 0, 0)
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))
        tile.addView(textBlock, LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.MATCH_PARENT, 1f
        ))

        tile.addView(TextView(this).apply {
            text = "›"
            textSize = 30f
            setTextColor(Color.rgb(91, 169, 205))
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(22), dp(48)))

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
