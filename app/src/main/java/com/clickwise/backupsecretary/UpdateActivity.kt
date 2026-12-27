package com.clickwise.backupsecretary

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.clickwise.backupsecretary.databinding.ActivityUpdateBinding
import com.clickwise.backupsecretary.util.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Descarga la versión nueva y abre el instalador de Android. Con Atrás se sigue usando la versión actual. */
class UpdateActivity : AppCompatActivity() {

    companion object {
        private const val VERSION = "version"

        // Para no volver a abrirse nada más salir con Atrás; al volver a la app se ofrece de nuevo
        private var dismissed = false

        /** Llamar en onStart: si hay una versión más nueva que la instalada, abre esta pantalla. */
        fun openIfNeeded(from: AppCompatActivity) {
            if (dismissed) {
                dismissed = false
                return
            }
            from.lifecycleScope.launch {
                val latest = withContext(Dispatchers.IO) { Updater().latestVersion() } ?: return@launch
                if (latest > BuildConfig.VERSION_CODE) {
                    from.startActivity(Intent(from, UpdateActivity::class.java).putExtra(VERSION, latest))
                }
            }
        }
    }

    private lateinit var binding: ActivityUpdateBinding
    private val version by lazy { intent.getIntExtra(VERSION, 0) }
    private val apk by lazy { File(cacheDir, "updates/backup-secretary-$version.apk") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateBinding.inflate(layoutInflater)
        setContentView(binding.root)
        onBackPressedDispatcher.addCallback(this) {
            dismissed = true
            finish()
        }
        binding.btnUpdate.setOnClickListener { download() }
        download()
    }

    private fun download() {
        binding.tvUpdate.setText(R.string.update_downloading)
        binding.btnUpdate.visibility = View.GONE
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            val ready = try {
                withContext(Dispatchers.IO) {
                    Updater().download(version, apk) { percent ->
                        ensureActive()
                        if (percent != null) runOnUiThread { binding.progress.setProgressCompat(percent, false) }
                    }
                }
                true
            } catch (_: IOException) {
                false
            }
            binding.progress.visibility = View.GONE
            binding.btnUpdate.visibility = View.VISIBLE
            binding.btnUpdate.setText(if (ready) R.string.update_install else R.string.update_retry)
            binding.tvUpdate.setText(if (ready) R.string.update_ready else R.string.update_failed)
            if (ready) install()
        }
    }

    // Obsoleta, pero con ACTION_VIEW Android pregunta con qué abrir el APK si hay otra app que los acepte
    @Suppress("DEPRECATION")
    private fun install() {
        val uri = FileProvider.getUriForFile(this, "$packageName.files", apk)
        try {
            startActivity(
                Intent(Intent.ACTION_INSTALL_PACKAGE)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (_: ActivityNotFoundException) {
            binding.tvUpdate.setText(R.string.update_no_installer)
        }
    }
}
