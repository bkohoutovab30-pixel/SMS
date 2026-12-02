package cz.bkohoutova.sms

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private data class Recipient(val name: String, val phone: String)
    private var messageText: String = ""
    private var recipients: List<Recipient> = emptyList()
    private lateinit var summary: TextView
    private lateinit var sendButton: Button

    private val openFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) loadBatch(uri)
    }

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.READ_PHONE_STATE] == true &&
            result[Manifest.permission.SEND_SMS] == true) {
            showSimAndConfirm()
        } else {
            status("Bez oprávnění pro kontrolu SIM a odesílání SMS nelze pokračovat.")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFFF7F5F2.toInt())
        }
        val title = TextView(this).apply {
            text = "SMS"
            textSize = 30f
            setTextColor(0xFF542B36.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Příprava a odeslání hromadné SMS přes O2 – SIM 2"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 22)
        }
        val loadButton = Button(this).apply {
            text = "Načíst soubor SMS.text"
            setOnClickListener { openFile.launch(arrayOf("*/*")) }
        }
        summary = TextView(this).apply {
            text = "Nejprve načti soubor SMS.text vytvořený na webové stránce."
            textSize = 16f
            setPadding(4, 18, 4, 18)
        }
        sendButton = Button(this).apply {
            text = "Pokračovat k odeslání"
            isEnabled = false
            setOnClickListener { requestSendPermissions() }
        }
        val warning = TextView(this).apply {
            text = "Aplikace odešle zprávy pouze tehdy, když bezpečně rozpozná O2 v SIM slotu 2. Pokud SIM nelze ověřit, odeslání zastaví. Před odesláním se vždy zobrazí potvrzení."
            textSize = 14f
            setPadding(4, 20, 4, 8)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title, matchWrap())
            addView(subtitle, matchWrap())
            addView(loadButton, matchWrap())
            addView(summary, matchWrap())
            addView(sendButton, matchWrap())
            addView(warning, matchWrap())
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun loadBatch(uri: Uri) {
        try {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: throw IllegalArgumentException("Soubor se nepodařilo otevřít.")
            val json = JSONObject(raw)
            if (json.optInt("version") != 1) throw IllegalArgumentException("Nepodporovaná verze souboru.")
            val text = json.optString("message").trim()
            if (text.isEmpty()) throw IllegalArgumentException("V souboru chybí text SMS.")
            val array = json.optJSONArray("recipients") ?: throw IllegalArgumentException("V souboru chybí příjemci.")
            val parsed = mutableListOf<Recipient>()
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val phone = item.optString("phone").trim()
                val name = item.optString("name", "Bez jména").trim()
                if (!phone.matches(Regex("^\\+420[0-9]{9}$"))) {
                    throw IllegalArgumentException("Neplatné číslo u příjemce: $name ($phone)")
                }
                parsed.add(Recipient(name.ifEmpty { "Bez jména" }, phone))
            }
            if (parsed.isEmpty()) throw IllegalArgumentException("Soubor neobsahuje žádné příjemce.")
            messageText = text
            recipients = parsed
            summary.text = "Načteno příjemců: ${recipients.size}\n\nText zprávy:\n$messageText\n\nPrvní příjemci:\n" +
                recipients.take(8).joinToString("\n") { "• ${it.name} – ${it.phone}" } +
                if (recipients.size > 8) "\n… a dalších ${recipients.size - 8}" else ""
            sendButton.isEnabled = true
            status("Soubor byl načten. Zkontroluj počet příjemců a text.")
        } catch (e: Exception) {
            recipients = emptyList()
            messageText = ""
            sendButton.isEnabled = false
            status("Chyba při načítání: ${e.message ?: "neznámá chyba"}")
        }
    }

    private fun requestSendPermissions() {
        val needed = listOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.SEND_SMS)
            .filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) {
            permissions.launch(needed.toTypedArray())
        } else {
            showSimAndConfirm()
        }
    }

    @Suppress("MissingPermission")
    private fun findO2InPhysicalSlotTwo(): Int? {
        val manager = getSystemService(SubscriptionManager::class.java)
        val active = manager.activeSubscriptionInfoList ?: return null
        val slotTwo = active.filter { it.simSlotIndex == 1 }
        if (slotTwo.size != 1) return null
        val sim = slotTwo.single()
        val carrier = sim.carrierName?.toString()?.uppercase() ?: ""
        val isO2 = carrier.contains("O2") || (sim.mcc == 230 && sim.mnc == "02")
        return if (isO2) sim.subscriptionId else null
    }

    private fun showSimAndConfirm() {
        if (recipients.isEmpty() || messageText.isBlank()) {
            status("Nejprve načti platný soubor SMS.text.")
            return
        }
        val subscriptionId = try {
            findO2InPhysicalSlotTwo()
        } catch (e: SecurityException) {
            null
        }
        if (subscriptionId == null) {
            AlertDialog.Builder(this)
                .setTitle("SIM 2 nebyla ověřena")
                .setMessage("V SIM slotu 2 nebyla bezpečně rozpoznána karta O2. Zprávy nebyly odeslány. Zkontroluj, zda je O2 vložena ve slotu 2 a zda telefon SIM zobrazuje jako aktivní.")
                .setPositiveButton("Rozumím", null)
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Potvrdit odeslání SMS")
            .setMessage("Ověřeno: O2 v SIM slotu 2.\n\nPočet příjemců: ${recipients.size}\n\nText zprávy:\n$messageText\n\nOdeslat nyní všem uvedeným příjemcům?")
            .setNegativeButton("Zrušit", null)
            .setPositiveButton("Odeslat") { _, _ -> sendAll(subscriptionId) }
            .show()
    }

    @Suppress("DEPRECATION", "MissingPermission")
    private fun sendAll(subscriptionId: Int) {
        try {
            val smsManager = SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            recipients.forEach { recipient ->
                val parts = smsManager.divideMessage(messageText)
                if (parts.size > 1) {
                    smsManager.sendMultipartTextMessage(recipient.phone, null, parts, null, null)
                } else {
                    smsManager.sendTextMessage(recipient.phone, null, messageText, null, null)
                }
            }
            status("Požadavky na odeslání ${recipients.size} SMS byly předány telefonu přes O2 – SIM 2. Skutečné doručení závisí na síti a operátorovi.")
        } catch (e: Exception) {
            status("Odesílání se nepodařilo dokončit: ${e.message ?: "zkontroluj oprávnění a signál"}.")
        }
    }

    private fun status(text: String) {
        if (::summary.isInitialized) summary.append("\n\n$text")
    }
}
