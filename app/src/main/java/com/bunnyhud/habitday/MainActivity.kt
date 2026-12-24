package com.bunnyhud.habitday
import android.app.*
import android.content.*
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class Habit(val id:Long,val title:String,val start:Long,val end:Long,val hour:Int,val minute:Int)
class MainActivity:AppCompatActivity(){
 private val prefs by lazy{getSharedPreferences("habits",MODE_PRIVATE)}
 private val items=mutableListOf<Habit>()
 private lateinit var list:LinearLayout
 private val fmt=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault())
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContentView(R.layout.activity_main);list=findViewById(R.id.list);load();findViewById<View>(R.id.addButton).setOnClickListener{edit(null)};if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),4);render()}
 override fun onResume(){super.onResume();if(::list.isInitialized)items.filter{it.end>=System.currentTimeMillis()}.forEach{schedule(it)}}
 private fun load(){items.clear();val a=JSONArray(prefs.getString("items","[]"));for(i in 0 until a.length()){val o=a.getJSONObject(i);items.add(Habit(o.getLong("id"),o.getString("title"),o.getLong("start"),o.getLong("end"),o.optInt("hour",9),o.optInt("minute",0)))}}
 private fun save(){val a=JSONArray();items.forEach{h->a.put(JSONObject().put("id",h.id).put("title",h.title).put("start",h.start).put("end",h.end).put("hour",h.hour).put("minute",h.minute))};prefs.edit().putString("items",a.toString()).apply()}
 private fun render(){list.removeAllViews();findViewById<View>(R.id.empty).visibility=if(items.isEmpty())View.VISIBLE else View.GONE;items.sortedByDescending{it.id}.forEach{h->
  val card=LinearLayout(this).apply{orientation=1;setPadding(18,16,18,14);background=getDrawable(R.drawable.card_bg)}
  val now=System.currentTimeMillis();val day=((now-h.start).coerceAtLeast(0)/86400000L)+1;val left=((h.end-now).coerceAtLeast(0)/86400000L);val pct=(((now-h.start).coerceAtLeast(0).toDouble()/(h.end-h.start).coerceAtLeast(1))*100).toInt().coerceIn(0,100)
  card.addView(txt(h.title,20,true));card.addView(txt("День "+day+"  ·  осталось "+left+" дн.",15,false))
  card.addView(ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct;progressTintList=android.content.res.ColorStateList.valueOf(0xFF007AFF.toInt())},LinearLayout.LayoutParams(-1,10))
  card.addView(txt(pct.toString()+"%  ·  "+fmt.format(Date(h.start))+" — "+fmt.format(Date(h.end)),12,false))
  val row=LinearLayout(this).apply{gravity=Gravity.END};row.addView(btn("Изменить"){edit(h)});row.addView(btn("Удалить"){items.removeAll{it.id==h.id};cancel(h.id);save();render()});card.addView(row)
  list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=12})
 }}
 private fun txt(s:String,z:Float,b:Boolean)=TextView(this).apply{text=s;textSize=z;setTextColor(if(b)0xFF007AFF.toInt() else 0xFF777777.toInt());if(b)setTypeface(typeface,1);setPadding(0,4,0,4)}
 private fun btn(s:String,f:()->Unit)=Button(this).apply{text=s;textSize=12f;setOnClickListener{f()}}
 private fun edit(old:Habit?){
  val name=EditText(this).apply{hint="Например: Не пить пиво";setText(old?.title?:"")}
  val st=Calendar.getInstance().apply{timeInMillis=old?.start?:System.currentTimeMillis()}
  val en=Calendar.getInstance().apply{timeInMillis=old?.end?:System.currentTimeMillis()+7*86400000L}
  val tm=Calendar.getInstance().apply{set(Calendar.HOUR_OF_DAY,old?.hour?:9);set(Calendar.MINUTE,old?.minute?:0)}
  val info=TextView(this).apply{setPadding(0,12,0,12)}
  fun update(){info.text="Начало: "+fmt.format(st.time)+"\nОкончание: "+fmt.format(en.time)+"\nНапоминание: "+String.format("%02d:%02d",tm.get(Calendar.HOUR_OF_DAY),tm.get(Calendar.MINUTE))}
  update()
  val box=LinearLayout(this).apply{orientation=1;setPadding(24,8,24,0);addView(name);addView(info);addView(Button(this@MainActivity).apply{text="Время напоминания";setOnClickListener{TimePickerDialog(this@MainActivity,{_,h,m->tm.set(Calendar.HOUR_OF_DAY,h);tm.set(Calendar.MINUTE,m);update()},tm.get(Calendar.HOUR_OF_DAY),tm.get(Calendar.MINUTE),true).show()}})}
  val d=AlertDialog.Builder(this).setTitle(if(old==null)"Новая привычка" else "Изменить").setView(box).setNeutralButton("Дата начала"){_,_->date(st,"Начало",::update)}.setNegativeButton("Дата окончания"){_,_->date(en,"Конец",::update)}.setPositiveButton("Сохранить",null).create()
  d.setOnShowListener{d.getButton(-1).setOnClickListener{val t=name.text.toString().trim();if(t.isEmpty()){name.error="Введите название";return@setOnClickListener};if(en.timeInMillis<=st.timeInMillis){Toast.makeText(this,"Дата окончания должна быть позже начала",0).show();return@setOnClickListener};val h=Habit(old?.id?:System.currentTimeMillis(),t,st.timeInMillis,en.timeInMillis,tm.get(Calendar.HOUR_OF_DAY),tm.get(Calendar.MINUTE));if(old!=null)items.removeAll{it.id==old.id};items.add(h);save();schedule(h);render();d.dismiss()}}
  d.show()
 }
 private fun date(c:Calendar,title:String,done:()->Unit){DatePickerDialog(this,{_,y,m,d->c.set(y,m,d);done()},c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).setTitle(title).show()}
 private fun schedule(h:Habit){val i=Intent(this,ReminderReceiver::class.java).putExtra("id",h.id).putExtra("title",h.title).putExtra("start",h.start).putExtra("end",h.end).putExtra("hour",h.hour).putExtra("minute",h.minute);val p=PendingIntent.getBroadcast(this,h.id.toInt(),i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);val c=Calendar.getInstance().apply{timeInMillis=System.currentTimeMillis();set(Calendar.HOUR_OF_DAY,h.hour);set(Calendar.MINUTE,h.minute);set(Calendar.SECOND,0);if(timeInMillis<=System.currentTimeMillis())add(Calendar.DAY_OF_YEAR,1)};val a=getSystemService(ALARM_SERVICE) as AlarmManager;if(android.os.Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,c.timeInMillis,p)else startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))}
 private fun cancel(id:Long){val p=PendingIntent.getBroadcast(this,id.toInt(),Intent(this,ReminderReceiver::class.java),PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE);if(p!=null)(getSystemService(ALARM_SERVICE) as AlarmManager).cancel(p)}
}