package com.example.jetbon

import android.content.Context
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract

object PermissionActions {

    fun location(ctx: Context): String {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = try { lm.getProviders(true) } catch (e: Exception) { emptyList() }
        for (p in providers) {
            try {
                @Suppress("MissingPermission")
                val loc = lm.getLastKnownLocation(p) ?: continue
                return "lat=%.6f lon=%.6f acc=%.1fm provider=%s".format(loc.latitude, loc.longitude, loc.accuracy, p)
            } catch (e: SecurityException) { continue }
        }
        return "no_last_known_location providers=${providers.joinToString()}"
    }

    fun contacts(ctx: Context): String {
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val proj = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val names = mutableListOf<String>()
        var total = 0
        ctx.contentResolver.query(uri, proj, null, null, "display_name ASC")?.use { c ->
            total = c.count
            while (c.moveToNext() && names.size < 5) {
                names.add("${c.getString(0) ?: "?"}|${c.getString(1) ?: "?"}")
            }
        }
        return "total=$total samples=${names.joinToString(" ; ")}"
    }

    fun sms(ctx: Context): String {
        val inbox = Uri.parse("content://sms/inbox")
        var total = 0
        ctx.contentResolver.query(inbox, arrayOf("_id"), null, null, null)?.use { c -> total = c.count }
        var last = ""
        ctx.contentResolver.query(inbox, arrayOf("address", "body"), null, null, "date DESC LIMIT 1")?.use { c ->
            if (c.moveToFirst()) {
                last = "${c.getString(0) ?: "?"} : ${(c.getString(1) ?: "").take(80)}"
            }
        }
        return "total_inbox=$total last='$last'"
    }

    fun cameraInfo(ctx: Context): String {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val ids = try { cm.cameraIdList } catch (e: Exception) { emptyArray() }
        return "cameras=${ids.size} ids=${ids.joinToString()}"
    }

    fun micInfo(ctx: Context): String {
        val minBuf = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return if (minBuf <= 0) "mic_unavailable minBuf=$minBuf" else "mic_available=true minBuf=$minBuf"
    }

    fun callLog(ctx: Context): String {
        val uri = CallLog.Calls.CONTENT_URI
        var total = 0
        ctx.contentResolver.query(uri, arrayOf(CallLog.Calls._ID), null, null, null)?.use { c -> total = c.count }
        val items = mutableListOf<String>()
        ctx.contentResolver.query(uri, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE), null, null, "date DESC LIMIT 3")?.use { c ->
            while (c.moveToNext() && items.size < 3) {
                items.add("${c.getString(0)}|type=${c.getInt(1)}")
            }
        }
        return "total=$total last3=${items.joinToString(" ; ")}"
    }
}