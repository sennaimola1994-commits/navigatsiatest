package pl.trucknavipl.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.text.TextWatcher
import android.text.Editable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.MapLibreMap

class MainActivity : Activity() {
    private val bg = Color.rgb(7, 15, 25)
    private val panel = Color.rgb(16, 29, 43)
    private val panel2 = Color.rgb(21, 38, 55)
    private val accent = Color.rgb(0, 205, 211)
    private val white = Color.rgb(239, 245, 250)
    private val muted = Color.rgb(157, 177, 195)
    private val stroke = Color.rgb(43, 64, 82)
    private lateinit var root: FrameLayout
    private lateinit var mapView: MapView
    private var truckMap: MapLibreMap? = null
    private var mapStyleLoaded = false
    private var mapPickerCoordinates: TextView? = null
    private var selectedPoint = LatLng(52.2297, 21.0122)
    private var driverLogin = ""
    private var driverName = ""
    private val companies = mutableListOf<Company>()

    data class Review(val author: String, val date: String, val rating: Int, val text: String)
    data class Company(val name: String, val address: String, val note: String,
        val lat: Double, val lon: Double, val reviews: MutableList<Review> = mutableListOf())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        root = FrameLayout(this).apply { setBackgroundColor(bg) }
        mapView = MapView(this)
        mapView.onCreate(savedInstanceState)
        mapView.isClickable = true
        mapView.isFocusable = true
        mapView.getMapAsync { map ->
            truckMap = map
            // Keep every native map gesture explicitly enabled: one-finger pan,
            // pinch zoom, rotation and tilt. Do not put the map inside a ScrollView.
            map.uiSettings.isScrollGesturesEnabled = true
            map.uiSettings.isZoomGesturesEnabled = true
            map.uiSettings.isRotateGesturesEnabled = true
            map.uiSettings.isTiltGesturesEnabled = true
            map.uiSettings.isDoubleTapGesturesEnabled = true
            map.uiSettings.isQuickZoomGesturesEnabled = true
            map.setStyle("https://tiles.openfreemap.org/styles/liberty") {
                if (!mapStyleLoaded) {
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(52.0, 19.2)).zoom(5.5).build()
                    mapStyleLoaded = true
                }
            }
        }
        loadData()
        val prefs = getPreferences(0)
        driverName = prefs.getString("driver_name", "") ?: ""
        driverLogin = prefs.getString("driver_login", "") ?: ""
        setContentView(root)
        showHome()
        if (driverLogin.isBlank()) root.post { showProfile(true) }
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

    private fun showHome() {
        root.removeAllViews()
        (mapView.parent as? ViewGroup)?.removeView(mapView)
        root.addView(mapView, FrameLayout.LayoutParams(-1, -1))
        val top = col().apply { background = cardBg(panel, 18); setPadding(dp(16), dp(12), dp(16), dp(12)) }
        val brand = row()
        brand.addView(txt("TRUCK NAVI PL", 19f, white, true), weight())
        brand.addView(txt("● GPS", 11f, accent, true))
        top.addView(brand)
        top.addView(txt("Профессиональная навигация для водителей", 11f, muted))
        root.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply { setMargins(dp(12), dp(12), dp(12), 0) })
        val bottom = col().apply { background = cardBg(panel, 20); setPadding(dp(14), dp(12), dp(14), dp(12)) }
        bottom.addView(txt("МАРШРУТ", 11f, accent, true))
        bottom.addView(txt("Куда направляемся?", 20f, white, true).apply { setPadding(0, dp(5), 0, dp(10)) })
        bottom.addView(primary("Выбрать пункт назначения") { showRouteMenu() })
        val nav = row()
        nav.addView(navItem("⌖", "Маршрут") { showRouteMenu() }, weight())
        nav.addView(navItem("▤", "База") { showDirectory() }, weight())
        nav.addView(navItem("◎", "Карта") { showHome() }, weight())
        nav.addView(navItem("◉", "Профиль") { showProfile(false) }, weight())
        bottom.addView(nav)
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })
    }

    private fun showRouteMenu() {
        val b = page("Маршрут", "Выберите способ указания пункта назначения")
        option(b, "⌖", "Ввести адрес", "Страна, индекс, город, улица, номер дома") { showAddress() }
        option(b, "◎", "GPS-координаты", "Широта и долгота") { showCoordinates() }
        option(b, "▧", "Выбрать на карте", "Перемещайте карту и коснитесь нужного места") { showMapPicker() }
        option(b, "▦", "База предприятий", "Поиск фирм и отзывы водителей") { showDirectory() }
        b.addView(secondary("Назад к карте") { showHome() })
        showPage(b)
    }

    private fun showAddress() {
        val b = page("Ввести адрес", "Введите полный адрес пункта назначения")
        val country = field(b, "Страна", "Polska")
        val postal = field(b, "Почтовый индекс", "")
        val city = field(b, "Город", "")
        val street = field(b, "Улица", "")
        val house = field(b, "Номер дома", "")
        b.addView(note("Язык клавиатуры переключается стандартной кнопкой глобуса на клавиатуре Android."))
        b.addView(primary("Найти адрес") {
            if (city.text.isBlank() || street.text.isBlank()) toast("Укажите город и улицу")
            else {
                val address = listOf(country.text, postal.text, city.text, street.text, house.text)
                    .map { it.toString().trim() }.filter { it.isNotBlank() }.joinToString(", ")
                showAddressResult(address)
            }
        })
        b.addView(secondary("Назад") { showRouteMenu() })
        showPage(b)
    }

    private fun showAddressResult(address: String) {
        val b = page("Проверка адреса", "Проверьте пункт назначения")
        b.addView(info("Введённый адрес", address))
        b.addView(note("Автоматическое определение координат по адресу будет подключено через сервис геокодирования."))
        b.addView(primary("Добавить адрес в базу предприятий") { showAddCompany(address) })
        b.addView(secondary("Изменить адрес") { showAddress() })
        b.addView(secondary("Назад") { showRouteMenu() })
        showPage(b)
    }

    private fun showCoordinates() {
        val b = page("GPS-координаты", "Введите широту и долготу")
        val lat = field(b, "Широта (Latitude)", "")
        lat.inputType = InputType.TYPE_CLASS_NUMBER or InputType.NUMBER_FLAG_DECIMAL or InputType.NUMBER_FLAG_SIGNED
        val lon = field(b, "Долгота (Longitude)", "")
        lon.inputType = InputType.TYPE_CLASS_NUMBER or InputType.NUMBER_FLAG_DECIMAL or InputType.NUMBER_FLAG_SIGNED
        b.addView(secondary("Вставить из буфера обмена") {
            val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val value = if (cm.hasPrimaryClip()) cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty() else ""
            val p = value.split(",", ";", " ").map { it.trim() }.filter { it.isNotBlank() }
            if (p.size >= 2) { lat.setText(p[0]); lon.setText(p[1]) } else toast("Координаты не найдены в буфере")
        })
        b.addView(primary("Показать на карте") {
            val x = lat.text.toString().toDoubleOrNull()
            val y = lon.text.toString().toDoubleOrNull()
            if (x == null || y == null || x !in -90.0..90.0 || y !in -180.0..180.0) toast("Проверьте координаты")
            else { selectedPoint = LatLng(x, y); showMapPicker() }
        })
        b.addView(secondary("Назад") { showRouteMenu() })
        showPage(b)
    }

    private fun showMapPicker() {
        root.removeAllViews()
        (mapView.parent as? ViewGroup)?.removeView(mapView)
        val frame = FrameLayout(this)
        frame.addView(mapView, FrameLayout.LayoutParams(-1, -1))
        root.addView(frame, FrameLayout.LayoutParams(-1, -1))
        mapView.isClickable = true
        mapView.isFocusable = true
        mapView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        mapView.getMapAsync { map ->
            truckMap = map
            map.uiSettings.isScrollGesturesEnabled = true
            map.uiSettings.isZoomGesturesEnabled = true
            map.uiSettings.isRotateGesturesEnabled = true
            map.uiSettings.isTiltGesturesEnabled = true
            map.uiSettings.isDoubleTapGesturesEnabled = true
            map.uiSettings.isQuickZoomGesturesEnabled = true
            // The style is loaded once in onCreate. Re-setting it on every screen
            // switch interrupts gestures and can make panning appear unresponsive.
            map.cameraPosition = CameraPosition.Builder().target(selectedPoint).zoom(13.0).build()
            map.addOnMapClickListener { point ->
                selectedPoint = point
                mapPickerCoordinates?.text = "%.5f, %.5f".format(point.latitude, point.longitude)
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
        bottom.addView(primary("Подтвердить точку") {
            showAddressResult("%.6f, %.6f".format(selectedPoint.latitude, selectedPoint.longitude))
        })
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { setMargins(dp(12), 0, dp(12), dp(12)) })
    }

    private fun showDirectory() {
        val b = page("База предприятий", "Адреса, фотографии и отзывы сообщества водителей")
        val search = EditText(this).apply {
            hint = "Название фирмы или адрес"; setTextColor(white); setHintTextColor(muted)
            textSize = 15f; singleLine = true; setPadding(dp(13), dp(11), dp(13), dp(11)); background = cardBg(panel2, 13)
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
        b.addView(secondary("Назад к карте") { showHome() })
        showPage(b)
    }

    private fun showCompany(c: Company) {
        val b = page(c.name, c.address)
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
        b.addView(secondary("Назад к базе") { showDirectory() })
        showPage(b)
    }

    private fun showAddCompany(prefill: String) {
        val b = page("Добавить предприятие", "Поделитесь полезным адресом с другими водителями")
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
        b.addView(secondary("Отмена") { showDirectory() })
        showPage(b)
    }

    private fun showReview(c: Company) {
        val b = page("Добавить отзыв", c.name)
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
        val b = page("Профиль водителя", "Профиль будет отображаться рядом с вашими отзывами")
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

    private fun page(title: String, subtitle: String): LinearLayout {
        val b = col()
        val head = row().apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(textButton("‹").apply { setOnClickListener { showRouteMenu() } })
        head.addView(txt("TRUCK NAVI PL", 12f, accent, true), weight())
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
        scroll.addView(contentFrame, ScrollView.LayoutParams(-1, -2))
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
        text = value; isAllCaps = false; textSize = 14f; setTextColor(Color.rgb(3, 24, 31))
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
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(value: String) = Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { mapView.onPause(); super.onPause() }
    override fun onStop() { mapView.onStop(); super.onStop() }
    override fun onDestroy() { mapView.onDestroy(); super.onDestroy() }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); mapView.onSaveInstanceState(outState) }
}
