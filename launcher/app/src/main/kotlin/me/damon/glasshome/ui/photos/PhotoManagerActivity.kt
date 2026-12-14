package me.damon.glasshome.ui.photos

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import me.damon.glasshome.GlassHomeApplication
import me.damon.glasshome.R

/** Shows the short-lived pairing link while the management server is running. */
class PhotoManagerActivity : ComponentActivity()
{
    private val server by lazy(LazyThreadSafetyMode.NONE) {
        PhotoManagerServer(this, (application as GlassHomeApplication).container.b2PhotoService)
    }

    override fun onCreate(savedInstanceState: Bundle?)
    {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_photo_manager)
        findViewById<TextView>(R.id.photoManagerDone).setOnClickListener { finish() }
    }

    override fun onStart()
    {
        super.onStart()
        server.start()
        Log.d(TAG, "photo manager listening at ${server.pairUrl}")
        findViewById<ImageView>(R.id.pairingQr).setImageBitmap(qr(server.pairUrl))
        findViewById<TextView>(R.id.pairingAddress).text = server.pairUrl.substringBefore("/pair")
    }

    override fun onStop()
    {
        server.stop()
        super.onStop()
    }

    private fun qr(value: String): Bitmap
    {
        val matrix = QRCodeWriter().encode(value, BarcodeFormat.QR_CODE, QR_SIZE, QR_SIZE)
        return Bitmap.createBitmap(QR_SIZE, QR_SIZE, Bitmap.Config.ARGB_8888).apply {
            for (x in 0 until QR_SIZE)
            {
                for (y in 0 until QR_SIZE)
                {
                    setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
        }
    }

    private companion object
    {
        private const val TAG = "GlassHome"
        private const val QR_SIZE = 480
    }
}
