package com.bunnyhud.habitday

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.DownloadManager
import android.os.Build
import androidx.core.app.NotificationCompat

class UpdateCompleteReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  if(intent.action!=DownloadManager.ACTION_DOWNLOAD_COMPLETE)return
  val id=intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID,-1L)
  val saved=context.getSharedPreferences("habits",Context.MODE_PRIVATE).getLong("update_download_id",-2L)
  if(id!=saved)return
  val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel("app_updates","Обновления приложения",NotificationManager.IMPORTANCE_DEFAULT))
  val open=PendingIntent.getActivity(context,811,Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val n=NotificationCompat.Builder(context,"app_updates")
   .setSmallIcon(android.R.drawable.stat_sys_download_done)
   .setContentTitle("Обновление загружено")
   .setContentText("Нажми, чтобы установить новую версию")
   .setContentIntent(open).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_DEFAULT).build()
  manager.notify(811,n)
 }
}
