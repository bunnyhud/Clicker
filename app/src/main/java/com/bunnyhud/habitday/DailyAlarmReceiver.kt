package com.bunnyhud.habitday
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class DailyAlarmReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  val id=intent.getLongExtra("id",System.currentTimeMillis()).toInt()
  val time="%02d:%02d".format(intent.getIntExtra("hour",7),intent.getIntExtra("minute",0))
  val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel("day_alarm","Будильник",NotificationManager.IMPORTANCE_HIGH))
  val open=android.app.PendingIntent.getActivity(context,id,Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
  manager.notify(id,NotificationCompat.Builder(context,"day_alarm")
   .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
   .setContentTitle("Пора просыпаться!")
   .setContentText("Твой будильник на $time")
   .setContentIntent(open)
   .setCategory(NotificationCompat.CATEGORY_ALARM)
   .setPriority(NotificationCompat.PRIORITY_MAX)
   .setAutoCancel(true)
   .build())
 }
}