package com.bunnyhud.habitday

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val versionCode:Int,val versionName:String,val notes:String,val apkUrl:String)

object UpdateHelper {
    private const val META_URL = "https://raw.githubusercontent.com/bunnyhud/Clicker/main/latest-version.json"
    fun check(context:Context,currentCode:Int,onResult:(UpdateInfo?)->Unit) {
        Thread {
            var info:UpdateInfo?=null
            try {
                val connection=URL(META_URL).openConnection() as HttpURLConnection
                connection.connectTimeout=7000
                connection.readTimeout=7000
                connection.requestMethod="GET"
                connection.setRequestProperty("Cache-Control","no-cache")
                val json=connection.inputStream.bufferedReader().use{it.readText()}
                connection.disconnect()
                val o=JSONObject(json)
                val code=o.getInt("versionCode")
                if(code>currentCode) info=UpdateInfo(code,o.optString("versionName","Новая версия"),o.optString("notes","Исправления и улучшения"),o.getString("apkUrl"))
            } catch (_:Exception) {}
            android.os.Handler(context.mainLooper).post{onResult(info)}
        }.start()
    }

    fun download(context:Context,info:UpdateInfo):Long {
        val request=DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("День за днём · ${info.versionName}")
            .setDescription("Загружаем обновление приложения")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context,Environment.DIRECTORY_DOWNLOADS,"habit-day-update.apk")
        val id=(context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
        context.getSharedPreferences("habits",Context.MODE_PRIVATE).edit().putLong("update_download_id",id).apply()
        return id
    }
}
