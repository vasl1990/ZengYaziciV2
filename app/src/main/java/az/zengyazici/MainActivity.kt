package az.zengyazici

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(CallMonitorService.PREFS, MODE_PRIVATE)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Zəng Yazıcı"
            textSize = 26f
            gravity = Gravity.CENTER
        })

        status = TextView(this).apply { textSize = 16f; setPadding(0, pad, 0, pad) }
        root.addView(status)

        root.addView(button("1) İcazələri ver") { requestAllPermissions() })
        root.addView(button("2) Batareya məhdudiyyətini ləğv et") { requestIgnoreBattery() })
        root.addView(button("3) Yazmağı BAŞLAT") { startMonitor() })
        root.addView(button("Yazmağı DAYANDIR") { stopMonitor() })

        root.addView(switch("Zəng açılanda dinamiki avtomatik aç (təmiz səs üçün)",
            CallMonitorService.KEY_SPEAKER, true))
        root.addView(switch("Çıxan zəngləri də yaz",
            CallMonitorService.KEY_OUTGOING, false))

        root.addView(TextView(this).apply {
            textSize = 14f
            setPadding(0, pad, 0, 0)
            text = "Yazılar: Daxili yaddaş / Music / ZengYazilari qovluğunda saxlanır.\n\n" +
                "Qeyd: Android 13 sıradan proqramlara zəng kanalından yazmağı qadağan edib. " +
                "Ona görə yazı mikrofondan götürülür; qarşı tərəfin səsi üçün dinamik açıq olmalıdır. " +
                "Telefonu yenidən başlatdıqdan sonra proqramı bir dəfə açıb «BAŞLAT» basın.\n\n" +
                "Hüquqi xəbərdarlıq: qarşı tərəfin razılığı olmadan yazmaq və yaymaq qanunla problem yarada bilər."
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action(); refreshStatus() }
    }

    private fun switch(label: String, key: String, def: Boolean) = Switch(this).apply {
        text = label
        isChecked = prefs.getBoolean(key, def)
        setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean(key, v).apply() }
    }

    private fun needed(): Array<String> {
        val l = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
        return l.toTypedArray()
    }

    private fun hasAll() = needed().all {
        checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestAllPermissions() {
        requestPermissions(needed(), 100)
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        refreshStatus()
    }

    private fun requestIgnoreBattery() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (pm.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, "Artıq məhdudiyyətsizdir", Toast.LENGTH_SHORT).show()
            return
        }
        startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                .setData(Uri.parse("package:$packageName"))
        )
    }

    private fun startMonitor() {
        if (!hasAll()) {
            Toast.makeText(this, "Əvvəlcə icazələri verin", Toast.LENGTH_LONG).show()
            return
        }
        // Proqram ekranda görünərkən başladılır ki, mikrofon fonda da işləsin
        startForegroundService(Intent(this, CallMonitorService::class.java))
        Toast.makeText(this, "Yazma xidməti başladı", Toast.LENGTH_SHORT).show()
    }

    private fun stopMonitor() {
        startService(Intent(this, CallMonitorService::class.java)
            .setAction(CallMonitorService.ACTION_STOP))
    }

    private fun refreshStatus() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        status.text = "İcazələr: " + (if (hasAll()) "✔ verilib" else "✘ verilməyib") +
            "\nBatareya: " + (if (pm.isIgnoringBatteryOptimizations(packageName)) "✔ məhdudiyyətsiz" else "✘ məhduddur")
    }
}
