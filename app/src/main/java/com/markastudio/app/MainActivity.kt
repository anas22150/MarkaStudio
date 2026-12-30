package com.markastudio.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore

class MainActivity : Activity() {
    private val pickInput = 10
    private val pickLogo = 11
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("markastudio_secure", MODE_PRIVATE) }
    private var inputUri: Uri? = null
    private var logoUri: Uri? = null
    private var generatedLogo: Bitmap? = null
    private lateinit var status: TextView
    private lateinit var watermark: EditText
    private lateinit var aiPrompt: EditText
    private lateinit var opacity: SeekBar
    private lateinit var scale: SeekBar
    private lateinit var position: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 24)
            setBackgroundColor(Color.rgb(247, 248, 252))
        }
        page.addView(TextView(this).apply {
            text = "Marka Studio"
            textSize = 29f
            setTextColor(Color.rgb(25, 43, 74))
            gravity = Gravity.CENTER_HORIZONTAL
        })
        page.addView(TextView(this).apply {
            text = "أضف علامتك المائية إلى ملفاتك"
            textSize = 16f
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, 8, 0, 16)
        })
        page.addView(makeButton("إعداد مفتاح OpenAI") { showApiSettings() })
        page.addView(makeButton("اختيار ملف PDF أو صورة") { choose(pickInput, "*/*") })
        page.addView(makeButton("رفع شعار PNG أو JPG (اختياري)") { choose(pickLogo, "image/*") })
        page.addView(label("وصف الشعار لإنشائه بالذكاء الاصطناعي"))
        aiPrompt = EditText(this).apply {
            hint = "مثال: شعار بسيط باسم Marka Studio باللون الأزرق"
            minLines = 2
            gravity = Gravity.TOP
        }
        page.addView(aiPrompt)
        page.addView(makeButton("إنشاء شعار بالذكاء الاصطناعي") { generateAiLogo() })
        page.addView(label("نص العلامة المائية"))
        watermark = EditText(this).apply { hint = "اكتب اسمك أو علامتك"; setSingleLine(true) }
        page.addView(watermark)
        page.addView(label("الشفافية"))
        opacity = SeekBar(this).apply { max = 100; progress = 28 }
        page.addView(opacity)
        page.addView(label("حجم العلامة"))
        scale = SeekBar(this).apply { max = 100; progress = 35 }
        page.addView(scale)
        page.addView(label("موضع العلامة"))
        position = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("منتصف الصفحة", "أعلى اليمين", "أعلى اليسار", "أسفل اليمين", "أسفل اليسار"))
        }
        page.addView(position)
        page.addView(makeButton("تصدير نسخة بعلامتي") { exportFile() })
        status = TextView(this).apply {
            text = "اختر ملفاً للبدء."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, 18, 0, 0)
        }
        page.addView(status)
        page.addView(TextView(this).apply {
            text = "يتم حفظ نسخة جديدة ولا يتم تعديل الملف الأصلي. استخدم البرنامج مع الملفات التي تملك حق تعديلها."
            textSize = 12f
            setTextColor(Color.GRAY)
            setPadding(0, 24, 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        setPadding(0, 14, 0, 4)
    }

    private fun makeButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        isAllCaps = false
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 7 }
    }

    private fun showApiSettings() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 8, 20, 0)
        }
        val keyInput = EditText(this).apply {
            hint = "الصق مفتاح API هنا"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        box.addView(keyInput)
        box.addView(TextView(this).apply {
            text = if (readApiKey() == null) "لا يوجد مفتاح محفوظ على هذا الجهاز." else "يوجد مفتاح محفوظ مشفّراً على هذا الجهاز."
            textSize = 12f
            setPadding(0, 8, 0, 0)
        })
        val dialog = AlertDialog.Builder(this)
            .setTitle("إعداد مفتاح OpenAI")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                val key = keyInput.text.toString().trim()
                if (key.isBlank()) {
                    status.text = "أدخل المفتاح أولاً."
                } else try {
                    saveApiKey(key)
                    keyInput.text.clear()
                    status.text = "تم حفظ المفتاح مشفّراً على الجهاز."
                } catch (e: Exception) {
                    status.text = "تعذر حفظ المفتاح: ${e.localizedMessage}"
                }
            }
            .setNeutralButton("اختبار الاتصال") { _, _ ->
                val typed = keyInput.text.toString().trim()
                val key = typed.ifBlank { readApiKey() }
                if (key.isNullOrBlank()) status.text = "أدخل المفتاح أو احفظه أولاً."
                else testApiKey(key)
            }
            .setNegativeButton("حذف المفتاح") { _, _ ->\n                prefs.edit().remove("openai_key").apply()\n                status.text = "تم حذف المفتاح المحفوظ من هذا الجهاز."\n            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val typed = keyInput.text.toString().trim()
                val key = typed.ifBlank { readApiKey() }
                if (key.isNullOrBlank()) status.text = "أدخل المفتاح أو احفظه أولاً."
                else testApiKey(key)
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val key = keyInput.text.toString().trim()
                if (key.isBlank()) {
                    status.text = "أدخل المفتاح أولاً."
                } else try {
                    saveApiKey(key)
                    keyInput.text.clear()
                    status.text = "تم حفظ المفتاح مشفّراً على الجهاز."
                    dialog.dismiss()
                } catch (e: Exception) {
                    status.text = "تعذر حفظ المفتاح: ${e.localizedMessage}"
                }
            }
        }
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).text = "حفظ"
    }

    private fun getSecretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "MarkaStudio_OpenAI_AES"
        val existing = store.getKey(alias, null)
        if (existing is SecretKey) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(
            alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build())
        return generator.generateKey()
    }

    private fun saveApiKey(value: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val encoded = Base64.getEncoder().encodeToString(cipher.iv) + ":" +
            Base64.getEncoder().encodeToString(encrypted)
        prefs.edit().putString("openai_key", encoded).apply()
    }

    private fun readApiKey(): String? {
        return try {
            val saved = prefs.getString("openai_key", null) ?: return null
            val parts = saved.split(":")
            if (parts.size != 2) return null
            val iv = Base64.getDecoder().decode(parts[0])
            val encrypted = Base64.getDecoder().decode(parts[1])
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) { null }
    }

    private fun testApiKey(key: String) {
        status.text = "جارٍ اختبار الاتصال..."
        executor.execute {
            val result = try {
                val conn = (URL("https://api.openai.com/v1/models").openConnection() as HttpURLConnection)
                conn.requestMethod = "GET"
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                conn.setRequestProperty("Authorization", "Bearer $key")
                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..299) "نجح الاتصال. المفتاح صالح للوصول إلى واجهة النماذج."
                else "فشل الاختبار (HTTP $code). راجع المفتاح وصلاحيات الحساب."
            } catch (e: Exception) {
                "تعذر الاتصال: ${e.localizedMessage ?: "تحقق من الإنترنت"}"
            }
            mainHandler.post { status.text = result }
        }
    }

    private fun generateAiLogo() {
        val prompt = aiPrompt.text.toString().trim()
        if (prompt.isBlank()) { status.text = "اكتب وصف الشعار أولاً."; return }
        val key = readApiKey()
        if (key.isNullOrBlank()) { status.text = "احفظ مفتاح OpenAI من زر إعداد المفتاح أولاً."; return }
        status.text = "جارٍ إنشاء الشعار بالذكاء الاصطناعي..."
        executor.execute {
            try {
                val conn = (URL("https://api.openai.com/v1/images/generations").openConnection() as HttpURLConnection)
                conn.requestMethod = "POST"
                conn.connectTimeout = 30000
                conn.readTimeout = 120000
                conn.doOutput = true
                conn.setRequestProperty("Authorization", "Bearer $key")
                conn.setRequestProperty("Content-Type", "application/json")
                val body = JSONObject()
                    .put("model", "gpt-image-1")
                    .put("prompt", "Create a clean, professional watermark logo. $prompt. Centered composition, crisp edges, no mockup.")
                    .put("size", "1024x1024")
                    .toString()
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val response = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() } ?: ""
                conn.disconnect()
                if (code !in 200..299) {
                    val message = try { JSONObject(response).optJSONObject("error")?.optString("message") } catch (_: Exception) { null }
                    throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "HTTP $code")
                }
                val encoded = JSONObject(response).getJSONArray("data").getJSONObject(0).getString("b64_json")
                val bytes = Base64.getDecoder().decode(encoded)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: throw IllegalStateException("تعذر قراءة الصورة الناتجة")
                mainHandler.post {
                    generatedLogo?.recycle()
                    generatedLogo = bitmap
                    logoUri = null
                    status.text = "تم إنشاء الشعار. سيُستخدم عند تصدير العلامة المائية."
                }
            } catch (e: Exception) {
                mainHandler.post { status.text = "تعذر إنشاء الشعار: ${e.localizedMessage ?: "خطأ غير معروف"}" }
            }
        }
    }

    private fun choose(code: Int, mime: String) {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = mime
            putExtra(Intent.EXTRA_MIME_TYPES, if (code == pickInput) arrayOf("application/pdf", "image/png", "image/jpeg") else arrayOf("image/png", "image/jpeg"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(i, code)
    }

    @Deprecated("Legacy result handler")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        if (requestCode == pickInput) {
            inputUri = uri
            status.text = "تم اختيار الملف: ${uri.lastPathSegment ?: "ملف"}"
        } else if (requestCode == pickLogo) {
            logoUri = uri
            generatedLogo?.recycle()
            generatedLogo = null
            status.text = "تم اختيار الشعار."
        }
    }

    private fun exportFile() {
        val source = inputUri ?: run { status.text = "اختر ملفاً أولاً."; return }
        val name = watermark.text.toString().trim()
        if (logoUri == null && generatedLogo == null && name.isEmpty()) { status.text = "اكتب نص العلامة أو ارفع/أنشئ صورة شعار."; return }
        try {
            val mime = contentResolver.getType(source) ?: ""
            val output = if (mime == "application/pdf" || source.toString().lowercase().endsWith(".pdf")) {
                exportPdf(source, name)
            } else {
                exportImage(source, name)
            }
            status.text = "تم إنشاء الملف: ${output.name}\nالمسار: ${output.absolutePath}"
        } catch (e: Exception) {
            status.text = "تعذر التصدير: ${e.localizedMessage ?: "خطأ غير معروف"}"
        }
    }

    private fun drawMark(canvas: Canvas, width: Float, height: Float, text: String) {
        val alpha = (opacity.progress * 2.55f).toInt().coerceIn(0, 255)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; this.alpha = alpha; textSize = (width * (0.025f + scale.progress / 2500f)).coerceAtLeast(18f); typeface = Typeface.create("sans-serif", Typeface.BOLD) }
        val logo = generatedLogo?.let { it } ?: logoUri?.let { contentResolver.openInputStream(it)?.use { stream -> BitmapFactory.decodeStream(stream) } }
        val x = when (position.selectedItemPosition) { 1,3 -> width * .68f; 2,4 -> width * .05f; else -> (width * .5f) }
        val y = when (position.selectedItemPosition) { 1,2 -> height * .12f; 3,4 -> height * .92f; else -> height * .52f }
        if (logo != null) {
            val maxW = width * (.12f + scale.progress / 125f)
            val ratio = maxW / logo.width
            val dst = RectF(x - maxW/2, y - logo.height*ratio/2, x + maxW/2, y + logo.height*ratio/2)
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.alpha = alpha }
            canvas.drawBitmap(logo, null, dst, lp)
            if (logo !== generatedLogo) logo.recycle()
        } else {
            paint.textAlign = when (position.selectedItemPosition) { 1,3 -> Paint.Align.RIGHT; 2,4 -> Paint.Align.LEFT; else -> Paint.Align.CENTER }
            canvas.drawText(text, x, y, paint)
        }
    }

    private fun exportImage(uri: Uri, text: String): File {
        val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: error("تعذرت قراءة الصورة")
        val mutable = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        bitmap.recycle()
        drawMark(Canvas(mutable), mutable.width.toFloat(), mutable.height.toFloat(), text)
        val out = File(getExternalFilesDir(null), "MarkaStudio_${System.currentTimeMillis()}.png")
        FileOutputStream(out).use { mutable.compress(Bitmap.CompressFormat.PNG, 100, it) }
        mutable.recycle()
        return out
    }

    private fun exportPdf(uri: Uri, text: String): File {
        val pfd = contentResolver.openFileDescriptor(uri, "r") ?: error("تعذر فتح PDF")
        val renderer = android.graphics.pdf.PdfRenderer(pfd)
        val pdf = PdfDocument()
        try {
            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                page.close()
                val info = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, i + 1).create()
                val outPage = pdf.startPage(info)
                outPage.canvas.drawBitmap(bitmap, 0f, 0f, null)
                drawMark(outPage.canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), text)
                pdf.finishPage(outPage)
                bitmap.recycle()
            }
        } finally {
            renderer.close()
            pfd.close()
        }
        val out = File(getExternalFilesDir(null), "MarkaStudio_${System.currentTimeMillis()}.pdf")
        FileOutputStream(out).use { pdf.writeTo(it) }
        pdf.close()
        return out
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
