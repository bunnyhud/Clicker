package com.bunnyhud.habitday
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import android.app.AlarmManager
import android.app.PendingIntent
import java.util.Calendar

class BootReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  if(intent.action!=Intent.ACTION_BOOT_COMPLETED)return
  val a=JSONArray(context.getSharedPreferences("habits",Context.MODE_PRIVATE).getString("items","[]"))
  val manager=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
  for(n in 0 until a.length()){
   val o=a.getJSONObject(n);val end=o.getLong("end");if(System.currentTimeMillis()>end)continue
   val id=o.getLong("id");val h=o.getInt("hour");val m=o.getInt("minute")
   val i=Intent(context,ReminderReceiver::class.java).putExtra("id",id).putExtra("title",o.getString("title")).putExtra("start",o.getLong("start")).putExtra("end",end).putExtra("hour",h).putExtra("minute",m)
   val p=PendingIntent.getBroadcast(context,id.toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   val now=System.currentTimeMillis()
   val c=Calendar.getInstance().apply{timeInMillis=maxOf(now,o.getLong("start"));set(Calendar.HOUR_OF_DAY,h);set(Calendar.MINUTE,m);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0);if(timeInMillis<=now)add(Calendar.DAY_OF_YEAR,1)}
   if(c.timeInMillis>end)continue
   if(android.os.Build.VERSION.SDK_INT>=31&&!manager.canScheduleExactAlarms())manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,p) else manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,p)
  }
 }
}