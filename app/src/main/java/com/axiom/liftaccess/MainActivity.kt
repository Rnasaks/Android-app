package com.axiom.liftaccess

import android.app.Activity
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Diagnostics only: no credential extraction, cloning, replay, or access bypass. */
class MainActivity : Activity(), NfcAdapter.ReaderCallback {
    private var nfcAdapter: NfcAdapter? = null
    private lateinit var status: TextView
    private lateinit var scanResult: TextView
    private lateinit var hceResult: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(24))
            setBackgroundColor(Color.rgb(16, 17, 20))
        }
        val scroll = ScrollView(this).apply { addView(root) }
        root.addView(label("AXIOM / LIFT ACCESS", 13, Color.rgb(239, 83, 80), true))
        root.addView(label("Lift Access Companion", 27, Color.WHITE, true))
        root.addView(label("NFC diagnostics for authorized mobile access", 14, Color.LTGRAY, false))
        status = panel(root, "PHONE NFC STATUS", "Checking…")
        hceResult = panel(root, "MOBILE CREDENTIAL PLATFORM", "Checking…")
        scanResult = panel(root, "READER / TAG CHECK", "Ready. Hold a compatible NFC object near the phone while this screen is open.")
        root.addView(label("REFRESH STATUS", 14, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(16), dp(14), dp(16))
            setBackgroundColor(Color.rgb(183, 40, 40))
            setOnClickListener { refreshStatus() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        root.addView(label(
            "IMPORTANT\nA green reader light only indicates that the access system recognized or accepted a credential. Phone NFC does not prove elevator compatibility. Ask management for the reader/controller model and official Android Mobile Credential support.",
            13, Color.LTGRAY, false
        ).apply { setPadding(0, dp(22), 0, dp(10)) })
        root.addView(label("No card data is stored. No credential cloning or access bypass.", 12, Color.GRAY, false))
        setContentView(scroll)
        refreshStatus()
    }

    private fun panel(parent: LinearLayout, heading: String, initial: String): TextView {
        parent.addView(label(heading, 11, Color.rgb(239, 83, 80), true).apply {
            setPadding(0, dp(20), 0, dp(7))
        })
        return label(initial, 14, Color.WHITE, false).apply {
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setBackgroundColor(Color.rgb(31, 33, 38))
            parent.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
    }

    private fun refreshStatus() {
        val adapter = nfcAdapter
        val hasNfc = packageManager.hasSystemFeature(PackageManager.FEATURE_NFC)
        val hasHce = packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)
        status.text = when {
            !hasNfc || adapter == null -> "NFC hardware: not detected."
            adapter.isEnabled -> "NFC hardware: detected\nNFC setting: ON"
            else -> "NFC hardware: detected\nNFC setting: OFF — enable NFC in Android Settings."
        }
        hceResult.text = if (hasHce)
            "Android HCE: supported. This is only a platform capability; it cannot copy arbitrary cards or create an elevator credential."
        else
            "Android HCE: not reported. Ask the system vendor about its supported mobile credential method."
        if (adapter == null || !adapter.isEnabled) scanResult.text = "NFC scan unavailable. Turn on NFC and return here."
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        val adapter = nfcAdapter ?: return
        if (adapter.isEnabled) {
            val flags = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or
                NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or
                NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK
            adapter.enableReaderMode(this, this, flags, null)
        }
    }

    override fun onPause() {
        nfcAdapter?.disableReaderMode(this)
        super.onPause()
    }

    override fun onTagDiscovered(tag: Tag) {
        val tech = tag.techList.map { it.substringAfterLast('.') }.distinct().sorted()
        val families = mutableListOf<String>()
        if ("NfcA" in tech) families.add("NFC-A / ISO 14443-A")
        if ("NfcB" in tech) families.add("NFC-B / ISO 14443-B")
        if ("NfcF" in tech) families.add("NFC-F / FeliCa")
        if ("NfcV" in tech) families.add("NFC-V / ISO 15693")
        if ("IsoDep" in tech) families.add("ISO-DEP / ISO 14443-4")
        val report = "NFC object detected.\nTechnology families: " +
            (if (families.isEmpty()) "Unclassified" else families.joinToString(", ")) +
            "\n\nThis does not identify the elevator credential format or prove compatibility. Secure credentials may require cryptographic authentication and vendor provisioning."
        runOnUiThread { scanResult.text = report }
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setLineSpacing(dp(3).toFloat(), 1.0f)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
