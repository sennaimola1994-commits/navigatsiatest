
package pl.trucknavipl.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView

class MainActivity : Activity() {

    private val backgroundColor = Color.rgb(18, 23, 30)
    private val accentColor = Color.rgb(45, 150, 220)

    private lateinit var mapView: MapView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        MapLibre.getInstance(this)

        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(backgroundColor)
            setPadding(18, 24, 18, 18)
        }

        val title = TextView(this).apply {
            text = "TRUCK NAVI PL"
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "Профессиональная навигация для грузовиков"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        mapView = MapView(this)
        mapView.onCreate(savedInstanceState)

        root.addView(title)
        root.addView(subtitle)

        root.addView(
            mapView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply {
                setMargins(0, 24, 0, 20)
            }
        )

        root.addView(createButton("ПОСТРОИТЬ МАРШРУТ"))
        root.addView(createButton("МОЯ БАЗА"))
        root.addView(createButton("ПРОФИЛЬ ГРУЗОВИКА"))
        root.addView(createButton("НАСТРОЙКИ"))

        setContentView(root)

        mapView.getMapAsync { map ->
            map.setStyle(
                "https://tiles.openfreemap.org/styles/liberty"
            )

            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(51.9194, 19.1451))
                .zoom(5.5)
                .build()
        }
    }

    private fun createButton(label: String): Button {
        return Button(this).apply {
            text = label
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundColor(accentColor)

            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                58
            ).apply {
                setMargins(0, 5, 0, 5)
            }
        }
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
