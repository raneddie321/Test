package com.raneddie.authentication

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.view.Gravity
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.setPadding
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

class MainActivity : ComponentActivity() {
 private lateinit var store: SecretStore
 private lateinit var root: LinearLayout
 private val accounts = mutableListOf<AuthAccount>()
 private var timer: CountDownTimer? = null
 private val scan = registerForActivityResult(ScanContract()) { result -> result.contents?.let(::addOtpAuth) }
 private val pick = registerForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) readQr(uri) }

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  store = SecretStore(this)
  accounts.addAll(store.load())
  showLogin()
 }

 private fun showLogin() {
  timer?.cancel()
  root = layout()
  root.gravity = Gravity.CENTER
  root.addView(label("RanEddie Authentication", 27f, true))
  root.addView(label("Secure verification codes", 15f, false))
  val note = label("RanEddie ID production OIDC settings are required before real sign-in can be enabled.", 13f, false)
  note.gravity = Gravity.CENTER
  root.addView(note)
  root.addView(button("Continue with RanEddie ID") {
   AlertDialog.Builder(this).setTitle("RanEddie ID setup required")
    .setMessage("The production OIDC issuer, Android client ID and redirect URI have not been supplied. Sign-in is disabled rather than simulated.")
    .setPositiveButton("OK", null).show()
  })
  root.addView(button("Open local preview") { showAccounts() })
  setContentView(root)
 }

 private fun showAccounts() {
  timer?.cancel()
  root = layout()
  val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
  head.addView(label("RanEddie Auth", 25f, true), LinearLayout.LayoutParams(0, -2, 1f))
  head.addView(button("+") { addMenu() })
  root.addView(head)
  root.addView(label("Codes refresh every 30 seconds", 13f, false))
  if (accounts.isEmpty()) {
   val empty = label("No accounts yet. Tap + to add one.", 16f, false)
   empty.gravity = Gravity.CENTER
   root.addView(empty)
  }
  accounts.toList().forEachIndexed { index, account ->
   val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16); setBackgroundColor(Color.rgb(31, 34, 42)) }
   card.addView(label(account.issuer, 17f, true))
   card.addView(label(account.label, 13f, false))
   card.addView(label("------", 31f, true).apply { tag = "code_$index"; letterSpacing = 0.12f })
   val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
   row.addView(button("Copy") {
    val value = Totp.generate(account.secret)
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Authentication code", value))
    Toast.makeText(this@MainActivity, "Code copied", Toast.LENGTH_SHORT).show()
   })
   row.addView(button("Remove") {
    AlertDialog.Builder(this@MainActivity).setMessage("Remove this account?")
     .setNegativeButton("Cancel", null).setPositiveButton("Remove") { _, _ ->
      accounts.remove(account); save(); showAccounts()
     }.show()
   })
   card.addView(row)
   root.addView(card, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 10, 0, 4) })
  }
  root.addView(button("Add account") { addMenu() })
  root.addView(button("Sign out") { showLogin() })
  setContentView(root)
  updateCodes()
  timer = object : CountDownTimer(30_000, 500) {
   override fun onTick(millisUntilFinished: Long) { updateCodes() }
   override fun onFinish() { showAccounts() }
  }.start()
 }

 private fun addMenu() {
  AlertDialog.Builder(this).setTitle("Add account")
   .setItems(arrayOf("Scan QR code", "Choose QR image", "Enter setup key")) { _, which ->
    when (which) {
     0 -> scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Scan setup QR code").setBeepEnabled(false).setOrientationLocked(false))
     1 -> pick.launch("image/*")
     2 -> manualEntry()
    }
   }.show()
 }

 private fun manualEntry() {
  val issuer = EditText(this).apply { hint = "Service (e.g. GitHub)" }
  val account = EditText(this).apply { hint = "Account name" }
  val secret = EditText(this).apply { hint = "Base32 setup key"; isSingleLine = true }
  val form = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(20); addView(issuer); addView(account); addView(secret) }
  AlertDialog.Builder(this).setTitle("Enter setup key").setView(form)
   .setNegativeButton("Cancel", null).setPositiveButton("Add") { _, _ ->
    runCatching {
     val value = secret.text.toString().uppercase().replace(" ", "")
     Totp.decodeBase32(value)
     require(value.length >= 16)
     accounts.add(AuthAccount(issuer.text.toString().ifBlank { "Authenticator" }, account.text.toString().ifBlank { "Account" }, value))
     save(); showAccounts()
    }.onFailure { Toast.makeText(this, "Invalid Base32 setup key", Toast.LENGTH_LONG).show() }
   }.show()
 }

 private fun addOtpAuth(raw: String) {
  runCatching {
   val account = Totp.parseOtpAuth(raw)
   require(accounts.none { it.secret == account.secret && it.label == account.label })
   accounts.add(account); save(); showAccounts()
  }.onFailure { Toast.makeText(this, "Unsupported or invalid TOTP QR code", Toast.LENGTH_LONG).show() }
 }

 private fun readQr(uri: Uri) {
  runCatching {
   val bitmap = if (android.os.Build.VERSION.SDK_INT >= 28) {
    android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(contentResolver, uri))
   } else {
    @Suppress("DEPRECATION")
    android.provider.MediaStore.Images.Media.getBitmap(contentResolver, uri)
   }
   val pixels = IntArray(bitmap.width * bitmap.height)
   bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
   MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))).text
  }.onSuccess(::addOtpAuth).onFailure {
   Toast.makeText(this, "Could not read QR code from image", Toast.LENGTH_LONG).show()
  }
 }

 private fun updateCodes() {
  accounts.forEachIndexed { index, account ->
   root.findViewWithTag<TextView>("code_$index")?.text =
    runCatching { Totp.generate(account.secret).chunked(3).joinToString(" ") }.getOrDefault("------")
  }
 }

 private fun save() { store.save(accounts) }
 private fun layout() = LinearLayout(this).apply {
  orientation = LinearLayout.VERTICAL
  setPadding(22)
  setBackgroundColor(Color.rgb(17, 19, 24))
 }
 private fun label(value: String, size: Float, bold: Boolean) = TextView(this).apply {
  text = value; textSize = size; setTextColor(Color.WHITE)
  if (bold) setTypeface(typeface, Typeface.BOLD)
  setPadding(4, 8, 4, 8)
 }
 private fun button(value: String, action: () -> Unit) = Button(this).apply {
  text = value; isAllCaps = false; setOnClickListener { action() }
 }
 override fun onDestroy() { timer?.cancel(); super.onDestroy() }
}
