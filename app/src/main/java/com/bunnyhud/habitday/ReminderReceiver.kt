package com.bunnyhud.habitday
import android.app.*
import android.content.*
import androidx.core.app.NotificationCompat
import java.util.*
class ReminderReceiver:BroadcastReceiver(){
 override fun onReceive(c:Context,i:Intent){
  val id=i.getLongExtra("id",0);val title=i.getStringExtra("title")?:"Привычка";val start=i.getLongExtra("start",System.currentTimeMillis());val end=i.getLongExtra("end",0);val test=i.getBooleanExtra("test",false)
  if(!test&&System.currentTimeMillis()>end)return
  val day=((System.currentTimeMillis()-start).coerceAtLeast(0)/86400000L)+1
  val nm=c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
  if(android.os.Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(NotificationChannel("daily_habits","Ежедневные напоминания",NotificationManager.IMPORTANCE_DEFAULT))
  val open=PendingIntent.getActivity(c,id.toInt(),Intent(c,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val heading=if(test)"Тест уведомления" else "$title — День $day"
  val detail=if(test)"Отлично! Уведомления приложения работают. Это тестовое сообщение." else "Сегодня день $day. Продолжай двигаться к своей цели — маленький шаг тоже важен!"
  nm.notify(id.toInt(),NotificationCompat.Builder(c,"daily_habits").setSmallIcon(android.R.drawable.ic_popup_reminder).setContentTitle(heading).setContentText(detail).setStyle(NotificationCompat.BigTextStyle().bigText(detail)).setContentIntent(open).setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(NotificationCompat.PRIORITY_DEFAULT).setAutoCancel(true).setOnlyAlertOnce(false).build())
  if(test)return
  val next=Intent(c,ReminderReceiver::class.java).putExtra("id",id).putExtra("title",title).putExtra("start",start).putExtra("end",end).putExtra("hour",i.getIntExtra("hour",9)).putExtra("minute",i.getIntExtra("minute",0))
  val p=PendingIntent.getBroadcast(c,id.toInt(),next,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val now=System.currentTimeMillis()
  val cal=Calendar.getInstance().apply{timeInMillis=now;set(Calendar.HOUR_OF_DAY,i.getIntExtra("hour",9));set(Calendar.MINUTE,i.getIntExtra("minute",0));set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0);if(timeInMillis<=now)add(Calendar.DAY_OF_YEAR,1)}
  if(cal.timeInMillis>end)return
  val a=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
  if(android.os.Build.VERSION.SDK_INT>=31&&!a.canScheduleExactAlarms())a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,p) else a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,cal.timeInMillis,p)
 }
}