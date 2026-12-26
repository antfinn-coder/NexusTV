package com.lite.tvlauncher.ui.companion

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.lite.tvlauncher.LauncherApp
import com.lite.tvlauncher.data.repository.BackupRepository
import com.lite.tvlauncher.databinding.DialogCompanionBinding
import com.lite.tvlauncher.util.NetworkUtils
import com.lite.tvlauncher.util.QrGenerator
import kotlinx.coroutines.launch

object CompanionDialog {

    fun show(activity: AppCompatActivity, onRestored: () -> Unit) {
        val binding = DialogCompanionBinding.inflate(LayoutInflater.from(activity))
        val settings = (activity.application as LauncherApp).settings
        val backupRepo = BackupRepository(activity, settings)

        val dialog = Dialog(activity).apply {
            setContentView(binding.root)
            window?.apply {
                setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    attributes = attributes.apply { blurBehindRadius = 24 }
                } else {
                    setDimAmount(0.65f)
                }
            }
        }

        activity.lifecycleScope.launch {
            val port = settings.getWebPort()
            val pin = settings.getOrCreatePin()
            val ip = NetworkUtils.getLocalIpAddress() ?: "Offline"
            val url = "http://$ip:$port"
            binding.tvServerUrl.text = url
            binding.tvPinBadge.text = "PIN: $pin"
            binding.ivQrCode.setImageBitmap(QrGenerator.generate(url))
        }

        binding.btnExportBackup.setOnClickListener {
            activity.lifecycleScope.launch {
                val file = backupRepo.exportCurrentConfig()
                binding.tvBackupNote.text = "Tersimpan di: ${file.name} (unduh via browser HP/PC)"
            }
        }

        binding.btnImportBackup.setOnClickListener {
            activity.lifecycleScope.launch {
                val file = backupRepo.getBackupFile()
                if (!file.exists()) {
                    binding.tvBackupNote.text = "Belum ada file backup lokal."
                    return@launch
                }
                val result = backupRepo.importAndApply(file.readText())
                if (result.isSuccess) {
                    binding.tvBackupNote.text = "Pengaturan berhasil dipulihkan."
                    onRestored()
                } else {
                    binding.tvBackupNote.text = "File backup rusak atau tidak valid."
                }
            }
        }

        binding.btnCloseCompanion.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}
