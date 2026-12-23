package com.zariep.opennavbar

import android.content.Context
import android.graphics.Color
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceManager
import com.google.android.material.materialswitch.MaterialSwitch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Weather {
    @Volatile private var busy = false
    private var lastTry = 0L

    fun get(address: String): JSONObject {
        val c = URL(address).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        try {
            return JSONObject(c.inputStream.bufferedReader().readText())
        } finally {
            c.disconnect()
        }
    }

    private fun minutes(iso: String) = iso.substring(11, 13).toInt() * 60 + iso.substring(14, 16).toInt()

    fun refresh(context: Context, force: Boolean = false) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        if (!prefs.getBoolean("weather_enabled", false) || busy) return
        val now = System.currentTimeMillis()
        if (!force && (now - prefs.getLong("wx_last", 0L) < 600000L || now - lastTry < 300000L)) return
        busy = true
        lastTry = now
        val lat = prefs.getString("weather_lat", "-43.25")
        val lon = prefs.getString("weather_lon", "-65.31")
        Thread {
            try {
                val j = get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,cloud_cover,wind_direction_10m&daily=sunrise,sunset&timezone=auto")
                val cur = j.getJSONObject("current")
                val day = j.getJSONObject("daily")
                val code = cur.getInt("weather_code")
                val t = minutes(cur.getString("time"))
                val rise = minutes(day.getJSONArray("sunrise").getString(0))
                val set = minutes(day.getJSONArray("sunset").getString(0))
                val scene = if (code <= 1 && cur.getInt("cloud_cover") < 50) "sunny" else if (code < 51) "cloudy" else "rain"
                val phase = if (t < rise - 20 || t > set + 30) "night" else if (t >= set - 60) "sunset" else "day"
                if (lat == prefs.getString("weather_lat", "-43.25")) {
                    prefs.edit()
                        .putString("weather_temp", "${Math.round(cur.getDouble("temperature_2m"))}°C " + "↓↙←↖↑↗→↘"[((cur.getInt("wind_direction_10m") + 22) / 45) % 8])
                        .putString("weather_scene", scene)
                        .putString("weather_phase", phase)
                        .putLong("wx_last", System.currentTimeMillis())
                        .apply()
                }
            } catch (e: Exception) {
            } finally {
                busy = false
            }
        }.start()
    }
}

fun AppCompatActivity.addWeatherControls(root: LinearLayout) {
    val prefs = PreferenceManager.getDefaultSharedPreferences(this)
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.setBackgroundColor(Color.BLACK)
    val p = (12 * resources.displayMetrics.density).toInt()
    box.setPadding(p, p, p, p)
    val sw = MaterialSwitch(this)
    sw.text = "Clima real en el reloj Cielo"
    sw.setTextColor(Color.WHITE)
    sw.isChecked = prefs.getBoolean("weather_enabled", false)
    sw.setOnCheckedChangeListener { _, on ->
        if (on) ElectricFlicker.trigger(this)
        prefs.edit().putBoolean("weather_enabled", on).apply()
        Weather.refresh(this, true)
    }
    val label = TextView(this)
    label.text = "Ciudad: " + prefs.getString("weather_city", "Trelew, Argentina")
    label.setTextColor(Color.WHITE)
    val input = EditText(this)
    input.hint = "Escribí una ciudad"
    input.setSingleLine()
    input.setTextColor(Color.WHITE)
    input.setHintTextColor(Color.GRAY)
    val button = Button(this)
    button.text = "Buscar ciudad"
    button.setOnClickListener {
        val name = input.text.toString().trim()
        if (name.isNotEmpty()) Thread {
            try {
                val res = Weather.get("https://geocoding-api.open-meteo.com/v1/search?count=8&language=es&name=" + URLEncoder.encode(name, "UTF-8")).getJSONArray("results")
                val list = (0 until res.length()).map { res.getJSONObject(it) }
                val names = Array(list.size) {
                    val o = list[it]
                    listOf(o.optString("name"), o.optString("admin1"), o.optString("country")).filter { s -> s.isNotEmpty() }.joinToString(", ")
                }
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) AlertDialog.Builder(this).setTitle("Elegí la ciudad").setItems(names) { _, i ->
                        prefs.edit()
                            .putString("weather_city", names[i])
                            .putString("weather_lat", list[i].getDouble("latitude").toString())
                            .putString("weather_lon", list[i].getDouble("longitude").toString())
                            .remove("weather_temp")
                            .remove("wx_last")
                            .apply()
                        label.text = "Ciudad: " + names[i]
                        Weather.refresh(this, true)
                    }.show()
                }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this, "No encontré la ciudad. Revisá el nombre o internet.", Toast.LENGTH_LONG).show() }
            }
        }.start()
    }
    for (v in listOf(sw, label, input, button)) box.addView(v)
    root.addView(box)
}
