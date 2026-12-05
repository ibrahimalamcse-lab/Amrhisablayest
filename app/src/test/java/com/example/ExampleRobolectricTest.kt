package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.PhotoScanAnalyzer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Amar Hishab", appName)
  }

  @Test
  fun `decodeBitmapForScan opens and scales FileProvider image uri`() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
      val photoFile = File(scanDir, "test_receipt.jpg")
      val srcBitmap = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
      FileOutputStream(photoFile).use { out ->
        srcBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
      }
      srcBitmap.recycle()

      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
      val decoded = PhotoScanAnalyzer.decodeBitmapForScan(context, uri, maxDimPx = 400)
      assertTrue(decoded.width in 1..400)
      assertTrue(decoded.height in 1..400)
      decoded.recycle()
      photoFile.delete()
    }
  }
}
